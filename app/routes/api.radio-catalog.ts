import { createHash, timingSafeEqual } from "node:crypto";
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
  if (!curated.length && !settled.some((result) => result.status === "fulfilled" && Array.isArray(result.value))) {
    return null;
  }
  const merged = applyLiveCatalog(rankAndMergeStations([remoteStations, curated]));
  return fuzzyRankSearchResults(query, merged).slice(0, searchLimit);
}

// Focused queries fan out mirror calls across expanded terms — cache non-empty
// responses for 5 minutes so retypes and back-navigation stay fast.
const QUERY_CACHE_TTL_MS = 5 * 60 * 1000;
const QUERY_CACHE_MAX = 60;
const PUBLIC_STATION_LIMIT = 1000;
const ADMIN_STATION_LIMIT = 8000;
const SNAPSHOT_SIZES = [100, 250, 500, PUBLIC_STATION_LIMIT, ADMIN_STATION_LIMIT];
const NO_STORE = { "Cache-Control": "no-store" };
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

function unavailableCatalog() {
  return json({
    error: "snapshot-unavailable",
    stations: [],
    fetchedAt: null,
    countries: [],
    languages: [],
    tags: [],
  }, { status: 503, headers: NO_STORE });
}

export async function loader({ request }: LoaderFunctionArgs) {
  const url = new URL(request.url);
  const force = url.searchParams.get("refresh") === "true";
  if (force && !isAdminRefresh(request)) {
    return json({ error: "forbidden" }, { status: 403, headers: NO_STORE });
  }
  const query = url.searchParams.get("q")?.trim() ?? "";
  if (query.length > 160) {
    return json({ error: "bad-request" }, { status: 400, headers: NO_STORE });
  }
  if (query.length >= 2) {
    const cached = readQueryCache(query);
    const stations = cached ?? await searchStationsByQuery(query, 200);
    if (!stations) return unavailableCatalog();
    if (!cached) writeQueryCache(query, stations);
    return json({ fetchedAt: new Date().toISOString(), stations, countries: [], languages: [], tags: [] }, {
      headers: NO_STORE,
    });
  }

  const limit = Number(url.searchParams.get("stations") ?? PUBLIC_STATION_LIMIT);
  const maxLimit = force ? ADMIN_STATION_LIMIT : PUBLIC_STATION_LIMIT;
  const stationLimit = Number.isSafeInteger(limit) ? Math.min(Math.max(100, limit), maxLimit) : PUBLIC_STATION_LIMIT;
  // Use a few upstream sizes so changing the exact result count cannot force
  // a new mirror request for every distinct query parameter value.
  const snapshotLimit = SNAPSHOT_SIZES.find((size) => size >= stationLimit) ?? maxLimit;

  let snapshot: Awaited<ReturnType<typeof fetchRadioBrowserCatalogSnapshot>>;
  try {
    snapshot = await fetchRadioBrowserCatalogSnapshot({
      stationLimit: snapshotLimit,
      forceRefresh: force,
    });
  } catch {
    // An outage is not an empty catalog. Name it so the cover can say
    // "Signal lost" instead of lying "No signal".
    return unavailableCatalog();
  }

  return json({ ...snapshot, stations: snapshot.stations.slice(0, stationLimit) }, {
    headers: NO_STORE,
  });
}

function isAdminRefresh(request: Request): boolean {
  const key = process.env.ADMIN_KEY?.trim();
  const match = request.headers.get("authorization")?.match(/^Bearer (.+)$/i);
  if (!key || !match?.[1]) return false;
  const digest = (value: string) => createHash("sha256").update(value).digest();
  return timingSafeEqual(digest(key), digest(match[1]));
}
