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
  | "eclectic"
  | "country"
  | "metal"
  | "latin"
  | "punk"
  | "christian"
  | "trance";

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
  { slug: "country", family: "country", name: "Country" },
  { slug: "metal", family: "metal", name: "Metal" },
  { slug: "latin", family: "latin", name: "Latin" },
  { slug: "punk", family: "punk", name: "Punk" },
  { slug: "christian", family: "christian", name: "Christian and gospel" },
  { slug: "trance", family: "trance", name: "Trance" },
];

export function genreBySlug(slug: string): Genre | null {
  return GENRES.find((g) => g.slug === slug) ?? null;
}

export function genreByFamily(family: string): Genre | null {
  return GENRES.find((g) => g.family === family) ?? null;
}

/** A sound with how many of its stations are live now, as the home strip and the sky's foot list them. */
/**
 * Each sound's sleeve, from the Sleeves design: every sound has a face, like
 * records on a shelf. The kind names the cover drawn in 14-home.css.
 */
export type SleeveKind =
  | "pulse" | "smoke" | "halftone" | "bloom" | "grooves" | "weave" | "marquee" | "staves" | "bars" | "mosaic"
  | "horizon" | "shard" | "papel" | "ransom" | "halo" | "aurora";

const GENRE_SLEEVE: Readonly<Record<string, SleeveKind>> = {
  pop: "bloom",
  rock: "halftone",
  electronic: "pulse",
  jazz: "smoke",
  "hiphop-rnb": "bars",
  oldies: "grooves",
  classical: "staves",
  folk: "weave",
  film: "marquee",
  eclectic: "mosaic",
  country: "horizon",
  metal: "shard",
  latin: "papel",
  punk: "ransom",
  christian: "halo",
  trance: "aurora",
};

export function genreSleeve(slug: string): SleeveKind {
  return GENRE_SLEEVE[slug] ?? "mosaic";
}

/** One tick on the sleeve's edge per live station, up to a full edge. */
export const SLEEVE_TICKS_MAX = 24;
export function sleeveTicks(count: number): number {
  return Math.max(0, Math.min(SLEEVE_TICKS_MAX, Math.floor(count)));
}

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

/** A steady height for a light, from its id, so it doesn't jump between visits. 6 to 94. */
export function skyY(uuid: string): number {
  let hash = 2166136261;
  for (let i = 0; i < uuid.length; i++) {
    hash ^= uuid.charCodeAt(i);
    hash = Math.imul(hash, 16777619);
  }
  return 6 + ((hash >>> 0) % 8800) / 100;
}

/**
 * Spread lights that bunch up, so each keeps a fair tap area. A light keeps its
 * hour (x) where it can and moves up or down first; only when its hour is full
 * does it step a little sideways. Distances are judged on a phone-sized sky
 * (360 by 130), in percent of the sky. Order in, order out.
 */
export type SkyPoint = { x: number; y: number };
export function spreadLights(points: readonly SkyPoint[], minGap = 28, width = 360, height = 130): SkyPoint[] {
  const placed: SkyPoint[] = [];
  const free = (x: number, y: number) =>
    placed.every((p) => Math.hypot(((p.x - x) / 100) * width, ((p.y - y) / 100) * height) >= minGap);
  const ys = (want: number) => {
    const steps: number[] = [];
    for (let y = 0; y <= 100; y += 5) steps.push(y);
    return steps.sort((a, b) => Math.abs(a - want) - Math.abs(b - want));
  };
  const xs = [0, 2, -2, 4, -4, 6, -6, 8, -8];
  for (const point of points) {
    const want = Math.max(0, Math.min(100, point.y));
    let spot: SkyPoint | null = free(point.x, want) ? { x: point.x, y: want } : null;
    for (const dx of xs) {
      if (spot) break;
      const x = Math.max(0, Math.min(100, point.x + dx));
      const y = ys(want).find((candidate) => free(x, candidate));
      if (y !== undefined) spot = { x, y };
    }
    spot ??= { x: point.x, y: want };
    placed.push(spot);
  }
  return placed;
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

/**
 * Which sky a station's style word belongs to: "70s" to Oldies, "Album rock"
 * and "Blues rock" to Rock, "British blues" to Jazz and blues, "Bollywood" to
 * Film songs. Checked in order, so the most telling word wins ("Blues rock" is
 * rock, "Dance pop" is dance). Words that name no sound ("News", "Talk") give
 * null, and the caller decides where they go.
 */
const TAG_SOUNDS: ReadonlyArray<readonly [GenreFamily, RegExp]> = [
  ["film_soundtrack", /\b(soundtracks?|films?|filmi|movies?|cinema|bollywood|tollywood|kollywood|scores?)\b/],
  ["classical", /\b(classical|baroque|opera|symphon\w*|orchestra\w*|chamber|choral)\b/],
  ["hiphop_rnb", /\b(hip ?hop|hiphop|rap|r ?& ?b|rnb|rhythm and blues|new jack( swing)?|trap|urban|neo ?soul|grime|drill)\b/],
  ["christian", /\b(christian|gospel|worship|praise|ccm|religious|catholic|church|hymns?)\b/],
  ["metal", /\b(metal|metalcore|thrash|deathcore|grindcore|doom|nwobhm)\b/],
  ["punk", /\b(punk|ska punk|crust|riot grrrl)\b/],
  ["rock", /\b(rock|rocks|grunge|alternative|indie|progressive|prog|emo|shoegaze|britpop)\b/],
  ["oldies_hits", /\b((19)?[5-9]0s|2000s|00s|oldies|oldie|classic hits|retro|golden|disco|decades|evergreens?|nostalgi\w*)\b/],
  ["trance", /\b(trance|psytrance|goa)\b/],
  ["electronic_dance", /\b(electronic\w*|electro|edm|dance|house|techno|trance|dubstep|drum (and|&|n) bass|dnb|ambient|chill\w*|lounge|downtempo|club|synth\w*|breakbeat)\b/],
  ["jazz", /\b(jazz\w*|blues|soul|motown|swing|bebop|funk\w*)\b/],
  ["country", /\b(country|bluegrass|americana|honky ?tonk|western|outlaw)\b/],
  ["latin", /\b(latin\w*|salsa|cumbia|reggaeton|bachata|merengue|ranchera|banda|norte(n|ñ)o|tropical|vallenato|tango)\b/],
  ["folk_traditional", /\b(folk|traditional|world|celtic|reggae\w*|flamenco|afro\w*|african|regional|carnatic|hindustani|bossa|samba)\b/],
  ["pop", /\b(pop|top ?40|charts?|hits|adult contemporary|easy listening)\b/],
];

export function tagGenre(tag: string): Genre | null {
  const text = tag
    .toLowerCase()
    .replace(/[’'`]/g, "")
    .replace(/[-_/]+/g, " ")
    .replace(/\s+/g, " ")
    .trim();
  if (!text) return null;
  for (const [family, pattern] of TAG_SOUNDS) {
    if (pattern.test(text)) return genreByFamily(family);
  }
  return null;
}

/**
 * A style word as a ticket: where it lands. A word with a sky of its own goes
 * there; any other word goes to the fallback sky (the artist's own sound on an
 * artist page), or nowhere when there is none.
 */
export type SoundTicket = { text: string; genre: Genre | null; own: boolean };

export function soundTickets(tags: readonly string[], fallback: Genre | null = null): SoundTicket[] {
  return tags.map((text) => {
    const genre = tagGenre(text);
    return genre ? { text, genre, own: true } : { text, genre: fallback, own: false };
  });
}
