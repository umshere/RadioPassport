import { json } from "@remix-run/node";
import type { LoaderFunctionArgs } from "@remix-run/node";
import { fetchRadioBrowserCatalogSnapshot } from "~/services/radioBrowser/catalogSnapshot";
import { rbFetchJson } from "~/utils/radioBrowser";
import { normalizeStations } from "~/utils/stations";
import { applyLiveCatalog } from "~/utils/stationMeta";
import { curatedStationsMatchingQuery } from "~/utils/curatedStations";
import { expandSearchTerms, fuzzyRankSearchResults } from "~/utils/searchAliases";
import { rankAndMergeStations } from "~/utils/stationRanking";
import type { Station } from "~/types/radio";

async function searchStationsByQuery(query: string, limit: number) {
  const terms = expandSearchTerms(query, 2);
  const searchLimit = Math.min(Math.max(limit, 24), 250);
  const paths: string[] = [];

  terms.forEach((term, index) => {
    const encoded = encodeURIComponent(term);
    if (index === 0) {
      paths.push(
        `/json/stations/search?name=${encoded}&limit=${searchLimit}&hidebroken=true&order=clickcount&reverse=true`,
        `/json/stations/bytag/${encoded}?limit=${searchLimit}&hidebroken=true&order=clickcount&reverse=true`,
        `/json/stations/bylanguage/${encoded}?limit=${searchLimit}&hidebroken=true&order=clickcount&reverse=true`,
        `/json/stations/bycountry/${encoded}?limit=${searchLimit}&hidebroken=true&order=clickcount&reverse=true`,
        `/json/stations/bystate/${encoded}?limit=${searchLimit}&hidebroken=true&order=clickcount&reverse=true`
      );
    } else {
      paths.push(
        `/json/stations/search?name=${encoded}&limit=120&hidebroken=true&order=clickcount&reverse=true`,
        `/json/stations/bystate/${encoded}?limit=100&hidebroken=true&order=clickcount&reverse=true`,
        `/json/stations/bylanguage/${encoded}?limit=100&hidebroken=true&order=clickcount&reverse=true`
      );
    }
  });

  const settled = await Promise.allSettled(
    paths.map((path) => rbFetchJson<unknown>(path, undefined, { softFail: true }))
  );

  const remoteStations = settled.flatMap((result) => {
    if (result.status !== "fulfilled" || !Array.isArray(result.value)) return [];
    return normalizeStations(result.value);
  });

  const curated = curatedStationsMatchingQuery(terms);
  const merged = applyLiveCatalog(rankAndMergeStations([remoteStations, curated]));
  return fuzzyRankSearchResults(query, merged).slice(0, searchLimit);
}

// Focused queries fan out mirror calls across expanded terms — cache non-empty
// responses for 5 minutes so retypes and back-navigation stay fast.
const QUERY_CACHE_TTL_MS = 5 * 60 * 1000;
const QUERY_CACHE_MAX = 60;
const queryCache = new Map<string, { at: number; stations: Station[] }>();

function readQueryCache(query: string): Station[] | null {
  const hit = queryCache.get(query.toLowerCase());
  if (!hit) return null;
  if (Date.now() - hit.at >= QUERY_CACHE_TTL_MS) {
    queryCache.delete(query.toLowerCase());
    return null;
  }
  return hit.stations;
}

function writeQueryCache(query: string, stations: Station[]) {
  if (stations.length === 0) return;
  const key = query.toLowerCase();
  if (!queryCache.has(key) && queryCache.size >= QUERY_CACHE_MAX) {
    const oldest = queryCache.keys().next();
    if (!oldest.done) queryCache.delete(oldest.value);
  }
  queryCache.set(key, { at: Date.now(), stations });
}

export async function loader({ request }: LoaderFunctionArgs) {
  const url = new URL(request.url);
  const limitParam = url.searchParams.get("stations");
  const force = url.searchParams.get("refresh") === "true";
  const query = url.searchParams.get("q")?.trim() ?? "";
  const isFocusedQuery = query.length >= 2;
  const stationLimit = limitParam
    ? Math.min(Math.max(100, Number(limitParam)), isFocusedQuery ? 250 : 8000)
    : isFocusedQuery
      ? 100
      : undefined;

  let snapshot: Awaited<ReturnType<typeof fetchRadioBrowserCatalogSnapshot>>;
  try {
    snapshot = await fetchRadioBrowserCatalogSnapshot({
      stationLimit,
      forceRefresh: force,
    });
  } catch {
    // An outage is not an empty catalog. Name it so the cover can say
    // "Signal lost" instead of lying "No signal".
    return json(
      {
        error: "snapshot-unavailable",
        stations: [],
        fetchedAt: null,
        countries: [],
        languages: [],
        tags: [],
      },
      { status: 503, headers: { "Cache-Control": "no-store" } }
    );
  }

  if (!query || query.length < 2) {
    return json(snapshot, {
      headers: {
        "Cache-Control": "no-store",
      },
    });
  }

  const searchedStations =
    readQueryCache(query) ?? (await searchStationsByQuery(query, 200));
  writeQueryCache(query, searchedStations);

  // A focused query already returns bounded, relevant candidates — do not
  // re-attach the full multi-thousand-station snapshot to the response.
  return json({ ...snapshot, stations: searchedStations }, {
    headers: {
      "Cache-Control": "no-store",
    },
  });
}

export const action = loader;
