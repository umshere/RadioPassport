import type { Station } from "~/types/radio";

const VOLATILE_QUERY_KEYS = new Set([
  "icy",
  "nocache",
  "_",
  "cb",
  "cachebuster",
  "rand",
  "random",
  "t",
  "ts",
  "timestamp",
  "zs",
  "zt",
  "listenerid",
  "awparams",
  "uuid",
]);

function playableStreamUrl(station: Station): string | null {
  const candidate = station.streamUrl?.trim() || station.url?.trim() || "";
  return candidate.length > 0 ? candidate : null;
}

function stationHasCoordinates(station: Station): boolean {
  return (
    typeof station.latitude === "number" &&
    Number.isFinite(station.latitude) &&
    typeof station.longitude === "number" &&
    Number.isFinite(station.longitude)
  );
}

/**
 * Collapses HTTP/HTTPS mirrors, default ports, trailing slashes, and cache-busting
 * query parameters so duplicate station entries merge into one entry.
 */
export function normalizeStreamKey(url: string | null | undefined): string {
  const raw = url?.trim();
  if (!raw) return "";

  try {
    const parsed = new URL(raw.includes("://") ? raw : `https://${raw}`);
    const host = parsed.hostname.toLowerCase();
    const isDefaultPort =
      !parsed.port ||
      (parsed.protocol === "http:" && parsed.port === "80") ||
      (parsed.protocol === "https:" && parsed.port === "443");
    const portSuffix = isDefaultPort ? "" : `:${parsed.port}`;
    const cleanPath = parsed.pathname.replace(/\/+$/, "").toLowerCase();
    const keptParams = [...parsed.searchParams.entries()]
      .filter(([key]) => {
        const lower = key.toLowerCase();
        return !VOLATILE_QUERY_KEYS.has(lower) && !lower.startsWith("utm_");
      })
      .map(([k, v]) => `${k.toLowerCase()}=${v}`)
      .sort()
      .join("&");

    return keptParams ? `${host}${portSuffix}${cleanPath}?${keptParams}` : `${host}${portSuffix}${cleanPath}`;
  } catch {
    return raw
      .replace(/^https?:\/\//i, "")
      .replace(/\/+$/, "")
      .toLowerCase();
  }
}

/**
 * Computes a stream reliability/quality score favoring HTTPS, higher bitrates,
 * modern codecs, and rich place metadata while heavily demoting known failures.
 */
export function stationQualityScore(
  station: Station,
  failedIds: ReadonlySet<string> = new Set()
): number {
  if (failedIds.has(station.uuid)) return -100_000;

  let score = 0;
  const stream = playableStreamUrl(station)?.toLowerCase() ?? "";
  if (stream.startsWith("https://")) score += 40;
  else if (stream.startsWith("http://")) score += 10;

  if (station.bitrate > 0) {
    score += Math.min(Math.floor(station.bitrate / 4), 48);
  }

  const codec = (station.codec ?? "").trim().toLowerCase();
  if (codec === "aac" || codec === "aac+" || codec === "mp3" || codec === "ogg" || station.hls) {
    score += 18;
  }

  const clicks = station.clickCount ?? 0;
  if (clicks > 0) {
    score += Math.min(Math.floor(Math.log10(clicks + 1) * 14), 42);
  }

  if (station.city?.trim()) score += 8;
  if (station.state?.trim()) score += 6;
  if (stationHasCoordinates(station)) score += 6;
  if (station.language?.trim()) score += 4;
  return score;
}

/**
 * Deduplicates stations by UUID and normalized stream key (keeping the higher
 * quality-scored duplicate) and sinks any failed station UUIDs to the bottom.
 */
export function rankAndMergeStations(
  lists: Station[][],
  failedIds: ReadonlySet<string> = new Set()
): Station[] {
  const byStreamKey = new Map<string, { station: Station; order: number; score: number }>();
  const seenUuids = new Set<string>();
  let order = 0;

  for (const list of lists) {
    for (const station of list) {
      if (!station?.uuid) continue;
      if (seenUuids.has(station.uuid)) continue;
      seenUuids.add(station.uuid);

      const streamKey = normalizeStreamKey(playableStreamUrl(station));
      const key = streamKey || `uuid:${station.uuid}`;
      const score = stationQualityScore(station, failedIds);
      const existing = byStreamKey.get(key);
      if (!existing || score > existing.score) {
        byStreamKey.set(key, {
          station,
          order: existing ? existing.order : order++,
          score,
        });
      }
    }
  }

  return [...byStreamKey.values()]
    .sort((a, b) => {
      const aFailed = failedIds.has(a.station.uuid);
      const bFailed = failedIds.has(b.station.uuid);
      if (aFailed !== bFailed) return aFailed ? 1 : -1;
      return a.order - b.order;
    })
    .map((entry) => entry.station);
}

function cleanRegionLabel(raw: string): string {
  const collapsed = raw.trim().replace(/\s+/g, " ");
  if (collapsed.length < 2) return "";
  if (/^\d+$/.test(collapsed)) return "";
  return collapsed
    .split(" ")
    .map((word) => {
      if (!word) return "";
      if (word.length <= 3 && word === word.toUpperCase()) return word;
      return word.charAt(0).toUpperCase() + word.slice(1).toLowerCase();
    })
    .join(" ");
}

/**
 * Extracts clean State/City region chips from a country station pool.
 */
export function regionChipsFromStations(
  stations: Station[],
  minCount = 2,
  maxChips = 12
): Array<{ label: string; count: number }> {
  const countryNames = new Set(
    stations.map((s) => s.country.trim().toLowerCase()).filter(Boolean)
  );
  const counts = new Map<string, { label: string; count: number }>();

  for (const station of stations) {
    const rawRegion = station.state?.trim() || station.city?.trim() || "";
    if (!rawRegion) continue;
    const cleaned = cleanRegionLabel(rawRegion);
    if (!cleaned || countryNames.has(cleaned.toLowerCase())) continue;
    const key = cleaned.toLowerCase();
    const prior = counts.get(key);
    counts.set(key, { label: prior?.label ?? cleaned, count: (prior?.count ?? 0) + 1 });
  }

  const sorted = [...counts.values()].sort(
    (a, b) => b.count - a.count || a.label.localeCompare(b.label)
  );
  const strict = sorted.filter((item) => item.count >= minCount);
  const chosen = strict.length >= 2 ? strict : sorted.filter((item) => item.count >= 1);
  return chosen.slice(0, maxChips);
}

export function stationMatchesRegion(station: Station, region: string): boolean {
  const wanted = region.trim().toLowerCase();
  if (!wanted) return true;
  const state = station.state?.trim().toLowerCase() ?? "";
  const city = station.city?.trim().toLowerCase() ?? "";
  return state === wanted || city === wanted;
}

/**
 * Great-circle Haversine distance in kilometers.
 */
export function distanceKm(lat1: number, lon1: number, lat2: number, lon2: number): number {
  const earthRadiusKm = 6371.0;
  const toRad = (deg: number) => (deg * Math.PI) / 180;
  const dLat = toRad(lat2 - lat1);
  const dLon = toRad(lon2 - lon1);
  const a =
    Math.sin(dLat / 2) * Math.sin(dLat / 2) +
    Math.cos(toRad(lat1)) * Math.cos(toRad(lat2)) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
  const c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
  return earthRadiusKm * c;
}

export function formatDistanceLabel(km: number): string {
  if (!Number.isFinite(km) || km < 5) return "< 5 km";
  return `${Math.round(km)} km`;
}

/** A station's name without its dial position, codec or trailing place. */
function broadcasterName(station: Station, places: string[]): string {
  const words = station.name
    .toLowerCase()
    .replace(/,\s*[a-z]{2}\s*$/, "")
    .replace(/[([][^)\]]*(?:\d+\s*k|aac|mp3|opus|ogg)[^)\]]*[)\]]/g, " ")
    .replace(/\b\d{2,3}[.,]\d\s*(?:fm|mhz)?\b/g, " ")
    .replace(/\bfm\b/g, " ")
    .split(/[^\p{L}\p{M}\p{N}]+/u)
    .filter(Boolean);
  while (words.length > 1 && places.includes(words[words.length - 1]!)) words.pop();
  return words.join(" ");
}

/** The same broadcaster listed twice, usually on another stream address. */
export function sameBroadcaster(a: Station, b: Station): boolean {
  if (a.countryCode && b.countryCode && a.countryCode !== b.countryCode) return false;
  if (
    stationHasCoordinates(a) &&
    stationHasCoordinates(b) &&
    distanceKm(a.latitude!, a.longitude!, b.latitude!, b.longitude!) > 50
  ) {
    return false;
  }
  const places = [a.city, a.state, b.city, b.state].flatMap((place) =>
    (place ?? "").toLowerCase().split(/[^\p{L}\p{M}\p{N}]+/u).filter(Boolean)
  );
  const name = broadcasterName(a, places);
  return name !== "" && name === broadcasterName(b, places);
}

/**
 * Finds working nearby stations around `target`, prioritizing stations with
 * coordinates within 600 km (closest first), then same state/city, same country+language,
 * and same country. Excludes failed stations unless needed as a last resort.
 */
export function nearbyStations(
  target: Station,
  pool: Station[],
  limit = 6,
  failedIds: ReadonlySet<string> = new Set()
): Station[] {
  if (limit <= 0) return [];
  const targetStreamKey = normalizeStreamKey(playableStreamUrl(target));
  const candidates = rankAndMergeStations([pool], failedIds).filter((station) => {
    if (station.uuid === target.uuid || sameBroadcaster(station, target)) return false;
    if (!playableStreamUrl(station)) return false;
    const key = normalizeStreamKey(playableStreamUrl(station));
    return !(targetStreamKey && key === targetStreamKey);
  });

  const nonFailed = candidates.filter((s) => !failedIds.has(s.uuid));
  const sourcePool = nonFailed.length > 0 ? nonFailed : candidates;
  const picked: Station[] = [];
  const pickedIds = new Set<string>();

  const addAll = (items: Station[]) => {
    for (const item of items) {
      if (picked.length >= limit) break;
      if (pickedIds.has(item.uuid) || picked.some((other) => sameBroadcaster(other, item))) continue;
      pickedIds.add(item.uuid);
      picked.push(item);
    }
  };

  if (stationHasCoordinates(target)) {
    const closeByDistance = sourcePool
      .filter((s) => stationHasCoordinates(s))
      .map((s) => ({
        station: s,
        km: distanceKm(target.latitude!, target.longitude!, s.latitude!, s.longitude!),
      }))
      .filter((item) => item.km <= 600)
      .sort(
        (a, b) =>
          a.km - b.km ||
          stationQualityScore(b.station, failedIds) - stationQualityScore(a.station, failedIds)
      )
      .map((item) => item.station);
    addAll(closeByDistance);
  }

  const targetState = target.state?.trim().toLowerCase() ?? "";
  const targetCity = target.city?.trim().toLowerCase() ?? "";
  if (picked.length < limit && (targetState || targetCity)) {
    addAll(
      sourcePool
        .filter((s) => {
          const st = s.state?.trim().toLowerCase() ?? "";
          const ct = s.city?.trim().toLowerCase() ?? "";
          return (targetState && st === targetState) || (targetCity && ct === targetCity);
        })
        .sort((a, b) => stationQualityScore(b, failedIds) - stationQualityScore(a, failedIds))
    );
  }

  const targetCountry = target.country.trim().toLowerCase();
  const targetLang = (target.language ?? "").trim().toLowerCase();
  if (picked.length < limit && targetCountry && targetLang) {
    addAll(
      sourcePool
        .filter(
          (s) =>
            s.country.trim().toLowerCase() === targetCountry &&
            (s.language ?? "").toLowerCase().includes(targetLang)
        )
        .sort((a, b) => stationQualityScore(b, failedIds) - stationQualityScore(a, failedIds))
    );
  }

  if (picked.length < limit && targetCountry) {
    addAll(
      sourcePool
        .filter((s) => s.country.trim().toLowerCase() === targetCountry)
        .sort((a, b) => stationQualityScore(b, failedIds) - stationQualityScore(a, failedIds))
    );
  }

  return picked;
}
