import { hasArtistPage } from "~/components/artist/artistPage";
import { GENRES, type Genre } from "~/components/genre/genrePage";
import { KEEPER_ROUTES, type KeeperRoute } from "~/components/home/keeperRoute";
import type { Station } from "~/types/radio";

export const QUICK_SOUND_SLUGS = [
  "jazz",
  "electronic",
  "trance",
  "classical",
  "rock",
  "folk",
] as const;

export const QUICK_SOUNDS: readonly Genre[] = QUICK_SOUND_SLUGS.flatMap((slug) => {
  const found = GENRES.find((genre) => genre.slug === slug);
  return found ? [found] : [];
});

const ARTIST_ROUTES: readonly KeeperRoute[] = KEEPER_ROUTES.filter((route) =>
  hasArtistPage(route)
);

function normalize(value: string | null | undefined): string {
  return (value ?? "").trim().toLowerCase();
}

export function tokenizeSearchQuery(query: string): string[] {
  return normalize(query)
    .split(/\s+/)
    .filter(Boolean);
}

export function matchGenres(query: string, limit = 6): Genre[] {
  const tokens = tokenizeSearchQuery(query);
  if (tokens.length === 0) return [];

  const scored: Array<{ genre: Genre; score: number }> = [];
  for (const genre of GENRES) {
    const name = normalize(genre.name);
    const slug = normalize(genre.slug);
    const combined = `${name} ${slug}`;
    if (!tokens.every((token) => combined.includes(token))) continue;

    let score = 1;
    if (name.startsWith(tokens[0]!) || slug.startsWith(tokens[0]!)) score += 3;
    if (name === tokens.join(" ") || slug === tokens.join("-")) score += 4;
    scored.push({ genre, score });
  }

  return scored
    .sort((a, b) => b.score - a.score || a.genre.name.localeCompare(b.genre.name))
    .slice(0, limit)
    .map((entry) => entry.genre);
}

export function matchArtists(query: string, limit = 6): KeeperRoute[] {
  const tokens = tokenizeSearchQuery(query);
  if (tokens.length === 0) return [];

  const scored: Array<{ route: KeeperRoute; score: number }> = [];
  for (const route of ARTIST_ROUTES) {
    const label = normalize(route.label);
    const id = normalize(route.id);
    const group = normalize(route.group);
    const combined = `${label} ${id} ${group}`;
    if (!tokens.every((token) => combined.includes(token))) continue;

    let score = 1;
    if (label.startsWith(tokens[0]!)) score += 3;
    if (label === tokens.join(" ")) score += 4;
    scored.push({ route, score });
  }

  return scored
    .sort((a, b) => b.score - a.score || a.route.label.localeCompare(b.route.label))
    .slice(0, limit)
    .map((entry) => entry.route);
}

export function matchStations(
  query: string,
  stations: readonly Station[],
  limit = 30
): Station[] {
  const tokens = tokenizeSearchQuery(query);
  if (tokens.length === 0 || stations.length === 0) return [];

  const scored: Array<{ station: Station; score: number }> = [];
  const full = tokens.join(" ");

  for (const station of stations) {
    const name = normalize(station.name);
    const city = normalize(station.city);
    const state = normalize(station.state);
    const country = normalize(station.country);
    const language = normalize(station.language);
    const tags = normalize(station.tags);
    const haystack = `${name} ${city} ${state} ${country} ${language} ${tags}`;

    if (!tokens.every((token) => haystack.includes(token))) continue;

    let score = 1;
    if (name === full) score += 10;
    else if (name.startsWith(full)) score += 6;
    else if (name.includes(full)) score += 4;
    if (city && city.startsWith(tokens[0]!)) score += 4;
    if (country && country.startsWith(tokens[0]!)) score += 3;
    if (tags.includes(full)) score += 2;
    if (station.favicon) score += 0.5;
    scored.push({ station, score });
  }

  return scored
    .sort((a, b) => b.score - a.score || a.station.name.localeCompare(b.station.name))
    .slice(0, limit)
    .map((entry) => entry.station);
}
