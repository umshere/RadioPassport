import type { Station } from "~/types/radio";
import { primaryLanguage, similarStations, SIMILAR_MAX, type Similar } from "./keeperSimilar";
import { VOICE } from "./keeperVoice";

const catalogByLanguage = new Map<string, Promise<Station[]>>();
const trailByStation = new Map<string, Promise<string[]>>();
const TRAIL_FETCH_TIMEOUT_MS = 1200;

/** One catalog read per language per visit; a failure just means no extras. */
function catalogFor(language: string): Promise<Station[]> {
  const key = language.toLowerCase();
  let held = catalogByLanguage.get(key);
  if (!held) {
    held = fetch(`/api/radio-catalog?stations=8000&q=${encodeURIComponent(language)}`)
      .then((response) => (response.ok ? response.json() : Promise.reject()))
      // The catalog answers already normalized; running it again would lose the health flags.
      .then((data: { stations?: Station[] }) => (data.stations || []).filter((station) => station?.uuid))
      .catch(() => {
        catalogByLanguage.delete(key);
        return [] as Station[];
      });
    catalogByLanguage.set(key, held);
  }
  return held;
}

/** One anonymous trail read per station per visit; fast timeout, never blocks audio. */
function trailFor(stationId: string): Promise<string[]> {
  let held = trailByStation.get(stationId);
  if (!held) {
    held = Promise.race([
      fetch(`/api/trail?from=${encodeURIComponent(stationId)}`)
        .then((response) => (response.ok ? response.json() : { stations: [] }))
        .then((data: { stations?: unknown[] }) =>
          Array.isArray(data.stations)
            ? data.stations.filter((id): id is string => typeof id === "string" && id.length > 0)
            : [],
        ),
      new Promise<string[]>((resolve) => setTimeout(() => resolve([]), TRAIL_FETCH_TIMEOUT_MS)),
    ]).catch(() => {
      trailByStation.delete(stationId);
      return [] as string[];
    });
    trailByStation.set(stationId, held);
  }
  return held;
}

function isUsable(station: Station): boolean {
  if (station.lastCheckOk === false || station.probeStatus === "down") return false;
  if (station.isLikelyUp === false) return false;
  return Boolean(station.streamUrl || station.url);
}

/** Promote stations real listeners actually stayed on next to the front of `Similar`. */
export function boostByTrail(
  similar: Similar | null,
  current: Station,
  pool: Station[],
  trailIds: string[],
  limit = SIMILAR_MAX,
): Similar | null {
  if (!trailIds.length) return similar;
  const byId = new Map<string, Station>();
  for (const station of pool) {
    if (station.uuid && station.uuid !== current.uuid && isUsable(station) && !byId.has(station.uuid)) {
      byId.set(station.uuid, station);
    }
  }
  const followed = trailIds.map((id) => byId.get(id)).filter((s): s is Station => Boolean(s));
  if (!followed.length) return similar;
  if (!similar) {
    return { reason: "tag", label: VOICE.similarTrail, stations: followed.slice(0, limit) };
  }
  const seen = new Set(followed.map((s) => s.uuid));
  const merged = [...followed, ...similar.stations.filter((s) => !seen.has(s.uuid))].slice(0, limit);
  return { ...similar, stations: merged };
}

/**
 * Similar stations from what is already in hand (the queue), widened by one
 * catalog read for the station's language when that is not enough, and ordered
 * with anonymous collective listener trails first when available. Never on
 * the audio path.
 */
export async function findSimilar(current: Station, queue: Station[]): Promise<Similar | null> {
  const trailPromise = current.uuid ? trailFor(current.uuid) : Promise.resolve([]);
  const first = similarStations(current, queue);
  if (first && first.reason === "language" && first.stations.length >= SIMILAR_MAX) {
    return boostByTrail(first, current, queue, await trailPromise);
  }
  const language = primaryLanguage(current);
  if (!language) {
    return boostByTrail(first, current, queue, await trailPromise);
  }
  const [extra, trailIds] = await Promise.all([catalogFor(language), trailPromise]);
  const pool = [...queue, ...extra];
  const base = similarStations(current, pool) ?? first;
  return boostByTrail(base, current, pool, trailIds);
}
