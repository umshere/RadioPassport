import type { Station } from "~/types/radio";
import { rbFetchJson } from "~/utils/radioBrowser";
import { normalizeStations } from "~/utils/stations";
import { applyLiveCatalog } from "~/utils/stationMeta";
import curated from "~/data/curatedStations.json";

/** A Radio Browser station id. Anything else never reaches the directory. */
export const STATION_UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

/** The Android app's own curated stations ("ew-curated-kexp-seattle"): answered here, never sent to the directory. */
export const CURATED_ID = /^ew-curated-[a-z0-9-]{1,80}$/;

const CURATED_BY_ID = new Map<string, Station>(
  (curated as Array<Partial<Station> & { uuid: string }>).map((entry) => [
    entry.uuid,
    { favicon: "", ...entry } as Station,
  ]),
);

export function isCuratedId(value: unknown): value is string {
  return typeof value === "string" && CURATED_ID.test(value);
}

export function isStationUuid(value: unknown): value is string {
  return typeof value === "string" && (STATION_UUID.test(value) || CURATED_ID.test(value));
}

/** One station by its directory id, normalised like every other record. Null when unknown. */
export async function lookupStation(uuid: string): Promise<Station | null> {
  if (!isStationUuid(uuid)) return null;
  if (isCuratedId(uuid)) return CURATED_BY_ID.get(uuid) ?? null;
  const raw = await rbFetchJson<unknown>(`/json/stations/byuuid/${uuid}`, undefined, { softFail: true });
  return Array.isArray(raw) ? applyLiveCatalog(normalizeStations(raw))[0] ?? null : null;
}
