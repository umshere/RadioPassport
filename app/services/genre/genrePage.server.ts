import { GENRES, type Genre } from "~/components/genre/genrePage";
import { loadHomeBoard } from "~/services/home/homeBoard.server";
import { stationLabelsFor, stationPrimaryLabel } from "~/services/catalog/stationLabels.server";
import type { Station } from "~/types/radio";

export type GenrePageData = {
  genre: Genre;
  /** Live stations of the sound, from the home pool joined to the offline labels. */
  stations: Station[];
  /** Each station's first label, the one reliable enough to print (or null). */
  labels: Record<string, string | null>;
  /** Every other sound with how many of its stations are live now, for the links at the foot. */
  others: Array<{ slug: string; name: string; count: number }>;
};

function familyOf(station: Station): string | null {
  const labels = stationLabelsFor(station.uuid);
  if (!labels?.family || labels.format === "mostly_talk_or_news") return null;
  return labels.family;
}

export async function loadGenrePage(genre: Genre): Promise<GenrePageData> {
  const board = await loadHomeBoard().catch(() => ({ stations: [] as Station[] }));
  const byFamily = new Map<string, Station[]>();
  for (const station of board.stations) {
    const family = familyOf(station);
    if (!family) continue;
    const list = byFamily.get(family) ?? [];
    list.push(station);
    byFamily.set(family, list);
  }
  const stations = byFamily.get(genre.family) ?? [];
  const labels: Record<string, string | null> = {};
  for (const station of stations) labels[station.uuid] = stationPrimaryLabel(station.uuid);
  const others = GENRES.filter((g) => g.slug !== genre.slug)
    .map((g) => ({ slug: g.slug, name: g.name, count: byFamily.get(g.family)?.length ?? 0 }))
    .filter((g) => g.count > 0);
  return { genre, stations, labels, others };
}
