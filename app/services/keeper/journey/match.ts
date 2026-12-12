import { confident, type JourneyChoice } from "./interpret";
import { countryCode, languageCodes, type JourneyStation } from "./station";

export type JourneyFormat = { format: string | null; confidence: number | null };
export type JourneyRequest = {
  origin: JourneyStation;
  choice: JourneyChoice;
  language?: string;
  /** Additional explicit constraint from typed text, never a replacement for the origin. */
  excludeCountry?: string;
  catalog: readonly JourneyStation[];
  excludedIds?: readonly string[] | ReadonlySet<string>;
  failedIds?: readonly string[] | ReadonlySet<string>;
  formats?: Readonly<Record<string, JourneyFormat | undefined>>;
};

export type JourneyResponse = { v: 1; originId: string } & (
  | { status: "proposal"; intent: "language_abroad"; targetId: string; reason: "same_language_other_country"; language: string }
  | { status: "proposal"; intent: "city_music"; targetId: string; reason: "same_city_music_format"; language?: string }
  | { status: "clarify"; intent: "language_abroad"; options: string[] }
  | { status: "no_match"; intent: JourneyChoice; reason: "insufficient_evidence" }
);

// Mirror stationRanking's stream identity rules using only string operations.
// This is for catalog streams, never a way to accept a URL from a request.
const volatile = /^(?:icy|nocache|_|cb|cachebuster|rand|random|t|ts|timestamp|zs|zt|listenerid|awparams|uuid)$|^utm_/i;
function streamKey(stream: string): string {
  if (!stream) return "";
  const parts = /^(https?):\/\/([a-z\d.-]+)(?::(\d{1,5}))?(\/[^?#\s\\]*)?(?:\?([^#\s\\]*))?(?:#\S*)?$/i.exec(stream.trim());
  if (!parts) return "";
  const [, scheme, host, port, path = "", query = ""] = parts;
  if (!host || !host.split(".").every(label => /^[a-z\d](?:[a-z\d-]*[a-z\d])?$/i.test(label))) return "";
  if (port && (+port === 0 || +port > 65535)) return "";
  const standardPort = scheme!.toLowerCase() === "https" ? 443 : 80;
  const authority = host.toLowerCase() + (port && +port !== standardPort ? ":" + Number(port) : "");
  const params = query.split("&").filter(Boolean).filter(pair => !volatile.test(pair.split("=")[0]!)).sort();
  return authority + path.toLowerCase().replace(/\/+$/, "") + (params.length ? "?" + params.join("&") : "");
}

function key(text: string): string {
  return text.trim().replace(/\s+/g, " ").toLowerCase();
}

function shortlist(request: JourneyRequest, eligible: (station: JourneyStation) => boolean): string[] {
  const { origin, catalog, failedIds = [], excludedIds = [] } = request;
  const blocked = new Set([origin.id, ...failedIds, ...excludedIds]);
  const streams = new Set([streamKey(origin.streamUrl)]);
  const rows = catalog.map(station => ({ station, stream: streamKey(station.streamUrl) }));
  // An ID must resolve unambiguously when the client looks it up again.
  const byId = new Map<string, string>();
  for (const { station, stream } of rows) {
    const previous = byId.get(station.id);
    if (station.supported === false || (previous !== undefined && stream !== previous)) blocked.add(station.id);
    byId.set(station.id, stream);
  }
  // Block mirrors of failed or excluded signals even when they occur first.
  for (const { station, stream } of rows) {
    if (blocked.has(station.id)) streams.add(stream);
  }

  const tags = new Set(origin.tags.map(key).filter(Boolean));
  const ranked = [];
  for (const { station, stream } of rows) {
    const { id, healthAt } = station;
    if (!id.trim() || !station.name.trim() || !stream || blocked.has(id) || streams.has(stream) || !eligible(station)) continue;
    const overlap = [...new Set(station.tags.map(key))].filter(tag => tags.has(tag)).length;
    const health = healthAt && Number.isFinite(healthAt) && healthAt > 0 ? healthAt : 0;
    ranked.push({ id, stream, overlap, health, newer: Number(station.newer ?? false) });
  }
  ranked.sort((a, b) => a.newer - b.newer || b.health - a.health || b.overlap - a.overlap || (a.id < b.id ? -1 : a.id > b.id ? 1 : 0));

  const ids: string[] = [];
  for (const { id, stream } of ranked) {
    if (blocked.has(id) || streams.has(stream)) continue;
    blocked.add(id);
    streams.add(stream);
    ids.push(id);
  }
  return ids;
}

export function matchJourney(request: JourneyRequest): JourneyResponse {
  const { origin, choice, formats, excludeCountry } = request;
  const base = { v: 1, originId: origin.id } as const;
  const miss = { ...base, status: "no_match", intent: choice, reason: "insufficient_evidence" } as const;
  const home = countryCode(origin.countryCode);
  const excluded = countryCode(excludeCountry);
  if (!origin.id.trim() || !home || !streamKey(origin.streamUrl) || (excludeCountry !== undefined && !excluded)) return miss;

  if (request.language !== undefined && languageCodes([request.language])[0] !== request.language) return miss;
  if (choice === "language_abroad") {
    const options = languageCodes(origin.languages);
    if (!request.language && options.length > 1) return { ...base, status: "clarify", intent: choice, options };
    const language = request.language ?? options[0];
    if (!language || !options.includes(language)) return miss;
    const [targetId] = shortlist(request, station => {
      const destination = countryCode(station.countryCode);
      return !!destination && destination !== home && destination !== excluded && station.languages.includes(language);
    });
    if (!targetId) return miss;
    return { ...base, status: "proposal", intent: choice, targetId, reason: "same_language_other_country", language };
  }

  const { language } = request;
  const city = key(origin.city ?? "");
  if (choice !== "city_music" || !city || home === excluded) return miss;
  const [targetId] = shortlist(request, station => {
    const evidence = formats?.[station.id];
    return countryCode(station.countryCode) === home && key(station.city ?? "") === city &&
      (!language || station.languages.includes(language)) &&
      evidence?.format === "mostly_music" && confident(evidence.confidence);
  });
  if (!targetId) return miss;
  return {
    ...base, status: "proposal", intent: choice, targetId, reason: "same_city_music_format",
    ...(language ? { language } : {}),
  };
}
