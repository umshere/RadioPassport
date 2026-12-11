import type { GenreFamily } from "~/components/genre/genrePage";
import type { Station } from "~/types/radio";
import { rbFetchJson } from "~/utils/radioBrowser";
import { applyLiveCatalog } from "~/utils/stationMeta";
import { normalizeStations } from "~/utils/stations";
import { passedLastCheck } from "./curatedSounds.server";
import vocabulary from "~/data/vocabulary.json";

// Friendly names mapped to exact Radio Browser tags. Membership comes from
// station tags, and a choice is only shown when it has an eligible station.
const SUBGENRES = Object.fromEntries(vocabulary.sounds.map((sound) => [sound.family, sound.subgenres])) as unknown as Record<GenreFamily, Record<string, readonly string[]>>;

export type Subgenre = { name: string; stationIds: string[] };

function tagKey(tag: string): string {
  return tag.trim().toLowerCase().replace(/[\s-]+/g, "");
}

export function subgenresFor(family: GenreFamily, stations: readonly Pick<Station, "uuid" | "tagList" | "lastCheckOk">[]): Subgenre[] {
  const tagsByStation = new Map(stations
    .filter((station) => station.lastCheckOk === true)
    .map((station) => [station.uuid, new Set(station.tagList?.map(tagKey))]));

  return Object.entries(SUBGENRES[family] ?? {}).flatMap(([name, tags]) => {
    const keys = tags.map(tagKey);
    const stationIds = [...tagsByStation]
      .filter(([, stationTags]) => keys.some((key) => stationTags.has(key)))
      .map(([id]) => id);
    return stationIds.length ? [{ name, stationIds }] : [];
  });
}

const TTL_MS = 5 * 60 * 1000;
const LOOKUP_BUDGET_MS = 3000;
const byTag = new Map<string, { expires: number; result: Promise<Station[]> }>();

function stationsByTag(tag: string): Promise<Station[]> {
  const cached = byTag.get(tag);
  if (cached && cached.expires > Date.now()) return cached.result;

  const path = `/json/stations/search?tag=${encodeURIComponent(tag)}&tagExact=true&hidebroken=true&order=clickcount&reverse=true&limit=16`;
  const result = rbFetchJson<unknown>(path, undefined, { softFail: true, timeoutMs: 1800 })
    .then((raw) => {
      if (!Array.isArray(raw)) throw new Error("Subgenre catalog unavailable");
      return applyLiveCatalog(normalizeStations(passedLastCheck(raw) as Parameters<typeof normalizeStations>[0]));
    })
    .catch(() => {
      if (byTag.get(tag)?.result === result) byTag.delete(tag);
      return [];
    });
  byTag.set(tag, { expires: Date.now() + TTL_MS, result });
  return result;
}

export async function loadSubgenreStations(family: GenreFamily): Promise<Station[]> {
  const tags = [...new Set(Object.values(SUBGENRES[family] ?? {}).flat())];
  const stationsById = new Map<string, Station>();
  const requests = tags.map(async (tag) => {
    for (const station of await stationsByTag(tag)) {
      if (station.tagList?.some((listed) => tagKey(listed) === tagKey(tag))) {
        stationsById.set(station.uuid, station);
      }
    }
  });

  // Use completed lookups plus the page's existing stations if a mirror is slow.
  let timer: ReturnType<typeof setTimeout> | undefined;
  try {
    await Promise.race([
      Promise.all(requests),
      new Promise<void>((resolve) => { timer = setTimeout(resolve, LOOKUP_BUDGET_MS); }),
    ]);
    return [...stationsById.values()];
  } finally {
    clearTimeout(timer);
  }
}
