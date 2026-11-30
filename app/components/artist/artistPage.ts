import type { KeeperGroup, KeeperRoute } from "~/components/home/keeperRoute";

/**
 * The artist page: one page per artist chip, the same template for every
 * artist. Pure helpers here so the tests hold the rules; the page itself is
 * `ArtistPoster.tsx` and the data is loaded in `routes/artist.$id.tsx`.
 *
 * Everything on the page is either the station's own data (its name, tags,
 * clock, whatever title it sends) or the Keeper's notebook (Wikipedia), and
 * the notebook is labelled. Nothing is guessed.
 */

/** Themes (old melodies, 90s hits) have no face, so they get no artist page. */
export function hasArtistPage(route: Pick<KeeperRoute, "id">): boolean {
  return !route.id.startsWith("malayalam-");
}

export function artistPath(id: string): string {
  return `/artist/${encodeURIComponent(id)}`;
}

/** The music families that make up "their sound", by chip group. Latin has no family of its own. */
export const GROUP_FAMILIES: Record<KeeperGroup, readonly string[]> = {
  "rock-pop": ["rock", "pop"],
  "jazz-soul": ["jazz", "hiphop_rnb"],
  latin: [],
  "roots-world": ["folk_traditional"],
  "indian-film": ["film_soundtrack"],
  malayalam: ["film_soundtrack"],
};

/** Fewer live stations than this and the "their sound" band is left out. */
export const SOUND_MIN = 4;

/** Station tags worth showing: not the artist's own name, not "exclusive", spelled right, deduped. */
export function displayTags(tags: readonly string[], artist: string, max = 8): string[] {
  const fold = (value: string) => value.toLowerCase().replace(/[^\p{L}\p{N}]+/gu, " ").trim();
  const own = fold(artist).replace(/^the /, "");
  const seen = new Set<string>();
  const out: string[] = [];
  for (const raw of tags) {
    const tag = raw.trim().replace(/\bclasic\b/i, "classic");
    const key = fold(tag);
    if (!key || key === "exclusive" || key.replace(/^the /, "") === own || seen.has(key)) continue;
    seen.add(key);
    out.push(tag.charAt(0).toLocaleUpperCase() + tag.slice(1));
    if (out.length >= max) break;
  }
  return out;
}

/**
 * The notebook's postcards: whole sentences from the Wikipedia summary, at
 * most `max` cards, each short enough to read at a glance. Never cut a
 * sentence in half.
 */
export function notebookCards(extract: string | null | undefined, max = 3, maxWords = 40): string[] {
  if (!extract) return [];
  const sentences = (extract.replace(/\s+/g, " ").match(/[^.!?]+[.!?]+(?=\s|$)/g) ?? [])
    .map((s) => s.trim())
    .filter((s) => s.split(" ").length >= 5 && s.split(" ").length <= maxWords);
  return sentences.slice(0, max);
}

/** The Commons file name from a Commons file page URL. */
export function commonsFileName(page: string): string | null {
  const match = page.match(/\/wiki\/File:(.+)$/);
  if (!match) return null;
  try {
    return decodeURIComponent(match[1]!).replace(/ /g, "_");
  } catch {
    return null;
  }
}

/**
 * A larger Commons thumbnail for the poster. Commons serves thumbnails at
 * standard widths only; the page falls back to the 200px local copy when a
 * file is smaller than this or the thumb fails.
 */
export const POSTER_PHOTO_WIDTH = 960;

export function commonsThumbUrl(fileName: string, md5Hex: string, width = POSTER_PHOTO_WIDTH): string {
  const name = encodeURIComponent(fileName).replace(/%2C/g, ",").replace(/%28/g, "(").replace(/%29/g, ")");
  const ext = fileName.split(".").pop()?.toLowerCase();
  // Commons renders thumbnails of these as PNG or JPEG with the same name, except SVG/TIFF, which we don't use.
  const thumb = ext === "tif" || ext === "tiff" ? `${name}.jpg` : name;
  return `https://upload.wikimedia.org/wikipedia/commons/thumb/${md5Hex[0]}/${md5Hex.slice(0, 2)}/${name}/${width}px-${thumb}`;
}

/** The letter for an artist with no photo. */
export function artistInitial(label: string): string {
  return (label.replace(/^the\s+/i, "").match(/[\p{L}\p{N}]/u)?.[0] ?? "·").toUpperCase();
}

/** The hero photo as shown: which pair of copies it is for, the copy showing, and whether both failed. */
export type HeroPhotoState = { for: string; src: string | null; failed: boolean };

function heroPhotoKey(small: string | null, large: string | null): string {
  return `${large ?? ""}|${small ?? ""}`;
}

/** A fresh hero: the large copy first, the local small one behind it. */
export function heroPhotoStart(small: string | null, large: string | null): HeroPhotoState {
  return { for: heroPhotoKey(small, large), src: large ?? small, failed: false };
}

/**
 * The hero to show for these copies. Moving to another artist inside the app
 * keeps the page mounted, so the last artist's photo (or its fallback) must
 * not carry over: a different pair of copies always starts fresh.
 */
export function heroPhotoFor(state: HeroPhotoState, small: string | null, large: string | null): HeroPhotoState {
  return state.for === heroPhotoKey(small, large) ? state : heroPhotoStart(small, large);
}

/** The large copy failed: try the small one, then give up for the letter. */
export function heroPhotoFallBack(state: HeroPhotoState, small: string | null): HeroPhotoState {
  if (small && state.src !== small) return { ...state, src: small };
  return { ...state, failed: true };
}
