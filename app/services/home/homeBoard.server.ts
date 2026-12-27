import { rbFetchJson } from "~/utils/radioBrowser";
import { normalizeStations } from "~/utils/stations";
import { applyLiveCatalog } from "~/utils/stationMeta";
import type { Country, Station } from "~/types/radio";

/** Headers for the home document: browsers never keep the board. */
export const HOME_NO_STORE = { "Cache-Control": "private, no-store" } as const;
const RB_NO_STORE = { cache: "no-store" as RequestCache };

export type HomeBoard = {
  stations: Station[];
};

// The board seed stays fresh per request. Within an isolate, repeat visits
// reuse the last good station list and cold requests share one mirror fetch.
const HOME_CATALOG_TTL_MS = 5 * 60 * 1000;
let homeCatalogCache: { board: HomeBoard; at: number } | null = null;
let homeBoardInFlight: Promise<HomeBoard> | null = null;

/** The home board: cached if fresh, else fetched; on outage, the last good board. */
export async function loadHomeBoard(): Promise<HomeBoard> {
  if (homeCatalogCache && Date.now() - homeCatalogCache.at < HOME_CATALOG_TTL_MS) {
    return homeCatalogCache.board;
  }
  if (homeBoardInFlight) return homeBoardInFlight;

  homeBoardInFlight = refreshHomeBoard().finally(() => { homeBoardInFlight = null; });
  return homeBoardInFlight;
}

async function refreshHomeBoard(): Promise<HomeBoard> {
  try {
    const stationsRaw = await rbFetchJson<unknown>(
      "/json/stations/search?limit=240&hidebroken=true&order=clickcount&reverse=true&has_geo_info=true",
      RB_NO_STORE,
      { softFail: true },
    );
    const stations = applyLiveCatalog(
      normalizeStations(Array.isArray(stationsRaw) ? stationsRaw : []),
    );
    if (stations.length > 0) {
      const board = { stations };
      homeCatalogCache = { at: Date.now(), board };
      return board;
    }
  } catch {
    // The last good board remains available during a mirror outage.
  }
  return homeCatalogCache?.board ?? { stations: [] };
}

// The Atlas still needs the country directory, independently of the Hall.
let countriesCache: { at: number; countries: Country[] } | null = null;
let countriesInFlight: Promise<Country[]> | null = null;

export async function loadAtlasCountries(): Promise<Country[]> {
  if (countriesCache && Date.now() - countriesCache.at < HOME_CATALOG_TTL_MS) {
    return countriesCache.countries;
  }
  if (countriesInFlight) return countriesInFlight;

  countriesInFlight = rbFetchJson<Country[]>("/json/countries", RB_NO_STORE, { softFail: true })
    .then((countries) => {
      if (!Array.isArray(countries) || !countries.length) return countriesCache?.countries ?? [];
      countriesCache = { at: Date.now(), countries };
      return countries;
    })
    .catch(() => countriesCache?.countries ?? [])
    .finally(() => { countriesInFlight = null; });
  return countriesInFlight;
}
