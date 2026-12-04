import { genreTiles, type Genre, type GenreTile } from "~/components/genre/genrePage";
import { loadHomeBoard } from "~/services/home/homeBoard.server";
import { stationLabelsFor, stationPrimaryLabel } from "~/services/catalog/stationLabels.server";
import type { Station } from "~/types/radio";
import { curatedGroups, loadCuratedStations } from "~/services/genre/curatedSounds.server";

export type GenrePageData = {
  genre: Genre;
  /** Live stations of the sound, from the home pool joined to the offline labels. */
  stations: Station[];
  /** Each station's first label, the one reliable enough to print (or null). */
  labels: Record<string, string | null>;
  /** Every other sound with how many of its stations are live now, for the links at the foot. */
  others: GenreTile[];
};

function familyOf(station: Station): string | null {
  const labels = stationLabelsFor(station.uuid);
  if (!labels?.family || labels.format === "mostly_talk_or_news") return null;
  return labels.family;
}

/**
 * Live stations of each music family, talk left out. The hand-picked sounds
 * (Country, Metal, Latin, Punk, Christian, Trance) come from their own list, and a
 * station on it is counted only there, never also under Rock or Folk.
 */
export function genreGroups(stations: readonly Station[], curated: readonly Station[] = []): Map<string, Station[]> {
  const byFamily = new Map<string, Station[]>();
  const picked = new Set(curated.map((station) => station.uuid));
  for (const station of stations) {
    if (picked.has(station.uuid)) continue;
    const family = familyOf(station);
    if (!family) continue;
    const list = byFamily.get(family) ?? [];
    list.push(station);
    byFamily.set(family, list);
  }
  for (const [family, list] of curatedGroups(curated)) byFamily.set(family, list);
  return byFamily;
}

function familyCounts(byFamily: Map<string, Station[]>): Record<string, number> {
  return Object.fromEntries([...byFamily].map(([family, list]) => [family, list.length]));
}

/** The sounds live on the home board now, for the strip under the artists. */
export function homeGenreTiles(stations: readonly Station[], curated: readonly Station[] = []): GenreTile[] {
  return genreTiles(familyCounts(genreGroups(stations, curated)));
}

export async function loadGenrePage(genre: Genre): Promise<GenrePageData> {
  const [board, curated] = await Promise.all([
    loadHomeBoard().catch(() => ({ stations: [] as Station[] })),
    loadCuratedStations(),
  ]);
  const byFamily = genreGroups(board.stations, curated);
  const stations = byFamily.get(genre.family) ?? [];
  const labels: Record<string, string | null> = {};
  for (const station of stations) labels[station.uuid] = stationPrimaryLabel(station.uuid);
  const others = genreTiles(familyCounts(byFamily), genre.slug);
  return { genre, stations, labels, others };
}
