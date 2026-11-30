import type { SolarHour } from "~/utils/localTime";

/**
 * The genre page, "Sky": one page per music family. Every live station of the
 * sound is a light placed at its own local hour, so the page shows where in
 * the day the sound is playing right now. Pure helpers here; the page is
 * `GenreSky.tsx` and the data is loaded in `routes/genre.$slug.tsx`.
 *
 * Everything on it comes from the stations themselves (their clock, country,
 * name) and the offline labels; nothing is guessed.
 */

export type GenreFamily =
  | "pop"
  | "rock"
  | "jazz"
  | "classical"
  | "electronic_dance"
  | "hiphop_rnb"
  | "folk_traditional"
  | "film_soundtrack"
  | "oldies_hits"
  | "eclectic";

export type Genre = { slug: string; family: GenreFamily; name: string };

/** Slug, family and the page's name, in shelf order. */
export const GENRES: readonly Genre[] = [
  { slug: "pop", family: "pop", name: "Pop" },
  { slug: "rock", family: "rock", name: "Rock" },
  { slug: "electronic", family: "electronic_dance", name: "Electronic and dance" },
  { slug: "jazz", family: "jazz", name: "Jazz and blues" },
  { slug: "hiphop-rnb", family: "hiphop_rnb", name: "Hip-hop and R&B" },
  { slug: "oldies", family: "oldies_hits", name: "Oldies and past hits" },
  { slug: "classical", family: "classical", name: "Classical" },
  { slug: "folk", family: "folk_traditional", name: "Folk and regional" },
  { slug: "film", family: "film_soundtrack", name: "Film songs and soundtracks" },
  { slug: "eclectic", family: "eclectic", name: "A bit of everything" },
];

export function genreBySlug(slug: string): Genre | null {
  return GENRES.find((g) => g.slug === slug) ?? null;
}

export function genreByFamily(family: string): Genre | null {
  return GENRES.find((g) => g.family === family) ?? null;
}

/** A sound with how many of its stations are live now, as the home strip and the sky's foot list them. */
export type GenreTile = { slug: string; name: string; count: number };

/**
 * The sounds to offer, from live counts per family: only those with a station
 * live now, the busiest first, ties kept in shelf order.
 */
export function genreTiles(counts: Readonly<Record<string, number>>, except: string | null = null): GenreTile[] {
  return GENRES.filter((g) => g.slug !== except && (counts[g.family] ?? 0) > 0)
    .map((g, index) => ({ slug: g.slug, name: g.name, count: counts[g.family]!, index }))
    .sort((a, b) => b.count - a.count || a.index - b.index)
    .map(({ slug, name, count }) => ({ slug, name, count }));
}

export function genrePath(slug: string): string {
  return `/genre/${encodeURIComponent(slug)}`;
}

/** Minutes past midnight from a "HH:MM" clock, or null. */
export function clockMinutes(clock: string | null | undefined): number | null {
  const match = clock?.match(/^(\d{1,2}):(\d{2})$/);
  if (!match) return null;
  const h = Number(match[1]);
  const m = Number(match[2]);
  if (h > 23 || m > 59) return null;
  return h * 60 + m;
}

/** Where a light sits across the sky: its local time of day, 0 to 100. */
export function skyX(clock: string | null | undefined): number | null {
  const minutes = clockMinutes(clock);
  return minutes === null ? null : Math.round((minutes / 1440) * 10000) / 100;
}

/** A steady height for a light, from its id, so it doesn't jump between visits. 14 to 78. */
export function skyY(uuid: string): number {
  let hash = 2166136261;
  for (let i = 0; i < uuid.length; i++) {
    hash ^= uuid.charCodeAt(i);
    hash = Math.imul(hash, 16777619);
  }
  return 14 + ((hash >>> 0) % 6400) / 100;
}

/** The hour bands of the sky, as the solar hours are cut (see localTime). Percent of the day. */
export const SKY_BANDS: ReadonlyArray<{ hour: SolarHour; from: number; to: number }> = [
  { hour: "Night", from: 0, to: (5 / 24) * 100 },
  { hour: "Dawn", from: (5 / 24) * 100, to: (9 / 24) * 100 },
  { hour: "Midday", from: (9 / 24) * 100, to: (17 / 24) * 100 },
  { hour: "Dusk", from: (17 / 24) * 100, to: (21 / 24) * 100 },
  { hour: "Night", from: (21 / 24) * 100, to: 100 },
];

/** The labels inside a sound, most stations first, each with at least `min` stations. */
export function insideTheSound(
  labels: Record<string, string | null>,
  uuids: readonly string[],
  min = 2,
  max = 6,
): Array<{ label: string; count: number }> {
  const counts = new Map<string, number>();
  for (const uuid of uuids) {
    const label = labels[uuid];
    if (label) counts.set(label, (counts.get(label) ?? 0) + 1);
  }
  return [...counts.entries()]
    .filter(([, count]) => count >= min)
    .sort((a, b) => b[1] - a[1] || a[0].localeCompare(b[0]))
    .slice(0, max)
    .map(([label, count]) => ({ label, count }));
}

/** How many countries the stations come from. */
export function countryCount(countries: readonly string[]): number {
  return new Set(countries.map((c) => c.trim().toLowerCase()).filter(Boolean)).size;
}

/** The country with the most stations, when it has at least two and leads alone. */
export function leadingCountry(countries: readonly string[]): { country: string; count: number } | null {
  const counts = new Map<string, { country: string; count: number }>();
  for (const raw of countries) {
    const country = raw.trim();
    if (!country) continue;
    const key = country.toLowerCase();
    const entry = counts.get(key) ?? { country, count: 0 };
    entry.count += 1;
    counts.set(key, entry);
  }
  const sorted = [...counts.values()].sort((a, b) => b.count - a.count);
  const top = sorted[0];
  if (!top || top.count < 2 || (sorted[1] && sorted[1].count === top.count)) return null;
  return top;
}

/** The hour with the most stations, when one leads alone. */
export function leadingHour(counts: Record<SolarHour, number>): SolarHour | null {
  const sorted = (Object.entries(counts) as Array<[SolarHour, number]>).sort((a, b) => b[1] - a[1]);
  const [top, next] = sorted;
  if (!top || top[1] === 0 || (next && next[1] === top[1])) return null;
  return top[0];
}
