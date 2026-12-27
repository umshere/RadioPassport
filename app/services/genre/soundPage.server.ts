import {
  REGIONAL_TRADITIONS,
  homeLocalSounds,
  stationMatchesTradition,
  type HomeLocalSound,
  type RegionalTradition,
} from "~/data/regionalTraditions";
import { loadHomeBoard } from "~/services/home/homeBoard.server";
import { loadCuratedStations, passedLastCheck } from "~/services/genre/curatedSounds.server";
import { rbFetchJson } from "~/utils/radioBrowser";
import { applyLiveCatalog } from "~/utils/stationMeta";
import { normalizeStations } from "~/utils/stations";
import type { Station } from "~/types/radio";

export type SoundPageData = {
  tradition: RegionalTradition;
  stations: Station[];
  others: HomeLocalSound[];
};

const TTL_MS = 5 * 60 * 1000;
const LOOKUP_BUDGET_MS = 3000;
const byTag = new Map<string, { expires: number; result: Promise<Station[]> }>();

function stationsByExactTag(tag: string): Promise<Station[]> {
  const key = tag.trim().toLowerCase();
  const cached = byTag.get(key);
  if (cached && cached.expires > Date.now()) return cached.result;

  const path = `/json/stations/search?tag=${encodeURIComponent(key)}&tagExact=true&hidebroken=true&order=clickcount&reverse=true&limit=40`;
  const result = rbFetchJson<unknown>(path, undefined, { softFail: true, timeoutMs: 2000 })
    .then((raw) => {
      if (!Array.isArray(raw)) throw new Error("Local sound catalog unavailable");
      return applyLiveCatalog(
        normalizeStations(passedLastCheck(raw) as Parameters<typeof normalizeStations>[0]),
      );
    })
    .catch(() => {
      if (byTag.get(key)?.result === result) byTag.delete(key);
      return [];
    });
  byTag.set(key, { expires: Date.now() + TTL_MS, result });
  return result;
}

export function findLocalSoundById(id: string): RegionalTradition | null {
  const key = id.trim().toLowerCase();
  return REGIONAL_TRADITIONS.find((item) => item.id === key) ?? null;
}

export async function loadSoundPage(tradition: RegionalTradition): Promise<SoundPageData> {
  const exactTags = [...new Set([tradition.label.toLowerCase(), ...tradition.aliases.map((a) => a.toLowerCase())])];
  const tagLookups = exactTags.map((tag) => stationsByExactTag(tag));

  const [board, curated] = await Promise.all([
    loadHomeBoard().catch(() => ({ stations: [] as Station[] })),
    loadCuratedStations().catch(() => [] as Station[]),
  ]);

  let fetched: Station[][] = [];
  let timer: ReturnType<typeof setTimeout> | undefined;
  try {
    await Promise.race([
      Promise.all(tagLookups).then((rows) => {
        fetched = rows;
      }),
      new Promise<void>((resolve) => {
        timer = setTimeout(resolve, LOOKUP_BUDGET_MS);
      }),
    ]);
  } finally {
    if (timer) clearTimeout(timer);
  }

  const stationsById = new Map<string, Station>();
  for (const station of [...board.stations, ...curated]) {
    if (station?.uuid && stationMatchesTradition(station, tradition)) {
      stationsById.set(station.uuid, station);
    }
  }
  for (const list of fetched) {
    for (const station of list) {
      if (station?.uuid) stationsById.set(station.uuid, station);
    }
  }

  const stations = [...stationsById.values()];
  const others = homeLocalSounds([...board.stations, ...curated], 18).filter(
    (item) => item.id !== tradition.id,
  );
  return { tradition, stations, others };
}
