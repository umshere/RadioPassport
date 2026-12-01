import { CURATED_SOUNDS, curatedFamilyOf } from "~/data/curatedSounds";
import { rbFetchJson } from "~/utils/radioBrowser";
import { normalizeStations } from "~/utils/stations";
import { applyLiveCatalog } from "~/utils/stationMeta";
import type { Station } from "~/types/radio";

const TTL_MS = 5 * 60 * 1000;
let cache: { at: number; stations: Station[] } | null = null;

/** Keep only stations whose stream passed Radio Browser's last check. */
export function passedLastCheck(raw: unknown[]): unknown[] {
  return raw.filter((row) => (row as { lastcheckok?: unknown } | null)?.lastcheckok === 1);
}

/**
 * The live stations of the hand-picked sounds, read by id from Radio Browser,
 * cached five minutes like the home board. On an outage the last good list is
 * kept, and with none yet, the sounds simply don't show.
 */
export async function loadCuratedStations(): Promise<Station[]> {
  if (cache && Date.now() - cache.at < TTL_MS) return cache.stations;
  const uuids = Object.values(CURATED_SOUNDS).flat();
  try {
    const raw = await rbFetchJson<unknown>(
      `/json/stations/byuuid?uuids=${uuids.join(",")}`,
      { cache: "no-store" as RequestCache },
      { softFail: true },
    );
    const rows = Array.isArray(raw) ? passedLastCheck(raw) : [];
    const stations = applyLiveCatalog(normalizeStations(rows as Parameters<typeof normalizeStations>[0]));
    if (stations.length > 0) cache = { at: Date.now(), stations };
    return stations.length > 0 ? stations : cache?.stations ?? [];
  } catch {
    return cache?.stations ?? [];
  }
}

/** The curated stations grouped by their sound. */
export function curatedGroups(stations: readonly Station[]): Map<string, Station[]> {
  const byFamily = new Map<string, Station[]>();
  for (const station of stations) {
    const family = curatedFamilyOf(station.uuid);
    if (!family) continue;
    const list = byFamily.get(family) ?? [];
    list.push(station);
    byFamily.set(family, list);
  }
  return byFamily;
}
