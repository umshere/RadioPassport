import { namedCountry } from "~/services/keeper/journey/station";
import type { Station } from "~/types/radio";
import type { StationQuery } from "./keeperFind";

export const FOUND_PAGE = 3;

const fold = (value?: string | null) => (value ?? "").toLowerCase().replace(/^the /, "").trim();

function sameCountry(station: Station, country: string): boolean {
  const wanted = namedCountry(fold(country));
  const own = fold(station.country);
  if (wanted && namedCountry(own) === wanted) return true;
  return own.includes(fold(country));
}

/** Playable, asked-for stations, best first, one per name, never the one already on. */
export function shortlist(stations: Station[], find: StationQuery, currentName: string): Station[] {
  const seen = new Set([fold(currentName)]);
  const usable = stations.filter((station) => {
    const name = fold(station.name);
    // Plain-http streams cannot play on the https page.
    if (!station.uuid || !name || seen.has(name) || !station.url?.startsWith("https:")) return false;
    if (station.healthStatus === "error") return false;
    if (find.country && !sameCountry(station, find.country)) return false;
    if (find.excludeCountry && sameCountry(station, find.excludeCountry)) return false;
    seen.add(name);
    return true;
  });
  // "From Tokyo": a station elsewhere with Tokyo in its name goes after the ones there.
  if (find.local) {
    const counts = new Map<string, number>();
    for (const station of usable) counts.set(station.country, (counts.get(station.country) ?? 0) + 1);
    const home = [...counts].sort((a, b) => b[1] - a[1])[0]?.[0];
    return [...usable.filter((s) => s.country === home), ...usable.filter((s) => s.country !== home)];
  }
  if (!find.place) return usable;
  const place = fold(find.place);
  return usable.filter((station) =>
    [station.name, station.state, station.country, station.tags].some((field) => fold(field).includes(place)),
  );
}

/** Null when the catalog could not be read; empty when it has nothing. */
async function fetchCatalogStations(
  query: string,
  fetchImpl: typeof fetch = fetch,
): Promise<Station[] | null> {
  try {
    const response = await fetchImpl(`/api/radio-catalog?stations=120&q=${encodeURIComponent(query)}`);
    if (!response.ok) return null;
    const data = (await response.json()) as { stations?: Station[] };
    return data.stations ?? [];
  } catch {
    return null;
  }
}

export async function findStations(
  find: StationQuery,
  currentName: string,
  fetchImpl: typeof fetch = fetch,
): Promise<Station[] | null> {
  const raw = await fetchCatalogStations(find.query, fetchImpl);
  if (raw === null) return null;
  return shortlist(raw, find, currentName);
}

export type FallbackFindResult = {
  status: "ok" | "already_playing" | "empty";
  stations: Station[];
  matchedLabel: string;
  steppedFrom?: string;
  isBroaderFallback?: boolean;
};

function containsCurrentStation(raw: Station[], currentName: string): boolean {
  const target = fold(currentName);
  if (!target) return false;
  return raw.some(
    (station) =>
      Boolean(station.uuid) &&
      station.url?.startsWith("https:") &&
      station.healthStatus !== "error" &&
      fold(station.name) === target,
  );
}

/**
 * 1) Search the exact query first.
 * 2) Try true spelling aliases (equivalent match — no misleading fallback copy).
 * 3) If the only exact/alias match is already playing, report `already_playing`.
 * 4) Try genuinely broader fallbacks (e.g. regional language) flagged with
 *    `isBroaderFallback: true` so the caller never silently auto-plays them.
 * 5) Return `null` if any fallback lookup errored and no station was found.
 */
export async function findStationsWithFallback(
  find: StationQuery,
  currentName: string,
  fetchImpl: typeof fetch = fetch,
): Promise<FallbackFindResult | null> {
  const tried = new Set<string>();
  let sawCurrent = false;
  let hadError = false;

  const tryQuery = async (query: string) => {
    const key = fold(query);
    if (!key || tried.has(key)) return { skipped: true as const };
    tried.add(key);
    const raw = await fetchCatalogStations(query, fetchImpl);
    if (raw === null) {
      hadError = true;
      return { skipped: false as const, error: true as const, stations: [] as Station[] };
    }
    if (containsCurrentStation(raw, currentName)) sawCurrent = true;
    const filtered = shortlist(raw, { ...find, query, aliases: undefined, fallbacks: undefined }, currentName);
    return { skipped: false as const, error: false as const, stations: filtered };
  };

  // Step 1: exact requested query
  const primary = await tryQuery(find.query);
  if (!primary.skipped && primary.error) return null;
  if (!primary.skipped && primary.stations.length > 0) {
    return { status: "ok", stations: primary.stations, matchedLabel: find.label, isBroaderFallback: false };
  }

  // Step 2: spelling aliases (true equivalents)
  for (const alias of find.aliases ?? []) {
    const attempt = await tryQuery(alias);
    if (!attempt.skipped && !attempt.error && attempt.stations.length > 0) {
      return { status: "ok", stations: attempt.stations, matchedLabel: find.label, isBroaderFallback: false };
    }
  }

  // If the only exact/alias station is the one already playing, say so honestly.
  if (sawCurrent) {
    return { status: "already_playing", stations: [], matchedLabel: find.label };
  }

  // Step 3: genuinely broader fallbacks (e.g. regional language)
  for (const fallback of find.fallbacks ?? []) {
    const attempt = await tryQuery(fallback);
    if (!attempt.skipped && !attempt.error && attempt.stations.length > 0) {
      return {
        status: "ok",
        stations: attempt.stations,
        matchedLabel: fallback,
        steppedFrom: find.label,
        isBroaderFallback: true,
      };
    }
  }

  if (hadError) return null;
  return { status: "empty", stations: [], matchedLabel: find.label };
}
