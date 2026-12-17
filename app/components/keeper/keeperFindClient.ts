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
export async function findStations(
  find: StationQuery,
  currentName: string,
  fetchImpl: typeof fetch = fetch,
): Promise<Station[] | null> {
  try {
    const response = await fetchImpl(`/api/radio-catalog?stations=120&q=${encodeURIComponent(find.query)}`);
    if (!response.ok) return null;
    const data = (await response.json()) as { stations?: Station[] };
    return shortlist(data.stations ?? [], find, currentName);
  } catch {
    return null;
  }
}
