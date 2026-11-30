import { createHash } from "node:crypto";
import { ARTIST_PHOTOS } from "~/components/home/artistPhotos";
import { KEEPER_ROUTES, type KeeperRoute } from "~/components/home/keeperRoute";
import { artistChips } from "~/components/home/HomeArtistChips";
import {
  commonsFileName,
  commonsThumbUrl,
  GROUP_FAMILIES,
  hasArtistPage,
  notebookCards,
} from "~/components/artist/artistPage";
import { loadHomeBoard } from "~/services/home/homeBoard.server";
import { stationLabelsFor } from "~/services/catalog/stationLabels.server";
import type { Station } from "~/types/radio";

export type ArtistNotebook = {
  cards: string[];
  pageUrl: string;
};

export type ArtistPageData = {
  route: KeeperRoute;
  photo: { small: string; large: string | null; page: string; license: string; author: string } | null;
  notebook: ArtistNotebook | null;
  /** Live stations of the same sound, from the home pool joined to the offline labels. */
  sound: Station[];
  /** Other faces in the same chip group, ids and labels only. */
  others: Array<{ id: string; label: string; photo: string | null }>;
};

export function findArtistRoute(id: string): KeeperRoute | null {
  const route = KEEPER_ROUTES.find((r) => r.id === id);
  return route && hasArtistPage(route) ? route : null;
}

const WIKI_HEADERS = {
  "User-Agent": "Elsewhere/1.0 (https://elsewheremusic.com; artist page)",
  "Api-User-Agent": "Elsewhere/1.0 (https://elsewheremusic.com; artist page)",
  Accept: "application/json",
};
const WIKI_TIMEOUT_MS = 1500;
const WIKI_TTL_MS = 6 * 60 * 60 * 1000;
const notebookCache = new Map<string, { at: number; value: ArtistNotebook | null }>();

/** The route's Wikipedia page title, from its stable source link. */
export function wikiTitle(route: KeeperRoute): string | null {
  for (const stop of route.stops) {
    const match = stop.sourceUrl.match(/^https:\/\/en\.wikipedia\.org\/wiki\/(.+)$/);
    if (match) return match[1]!;
  }
  return null;
}

async function fetchSummary(title: string): Promise<ArtistNotebook | null> {
  const response = await fetch(`https://en.wikipedia.org/api/rest_v1/page/summary/${title}`, {
    headers: WIKI_HEADERS,
  });
  if (!response.ok) return null;
  const data = (await response.json()) as {
    type?: string;
    extract?: string;
    content_urls?: { desktop?: { page?: string } };
  };
  if (data.type === "disambiguation") return null;
  const cards = notebookCards(data.extract);
  if (cards.length === 0) return null;
  return { cards, pageUrl: data.content_urls?.desktop?.page ?? `https://en.wikipedia.org/wiki/${title}` };
}

/** The Keeper's notebook for an artist: raced, cached, never thrown. */
export async function loadNotebook(route: KeeperRoute): Promise<ArtistNotebook | null> {
  const title = wikiTitle(route);
  if (!title) return null;
  const cached = notebookCache.get(title);
  if (cached && Date.now() - cached.at < WIKI_TTL_MS) return cached.value;
  let timer: ReturnType<typeof setTimeout> | undefined;
  const timeout = new Promise<null>((resolve) => {
    timer = setTimeout(() => resolve(null), WIKI_TIMEOUT_MS);
  });
  try {
    const value = await Promise.race([fetchSummary(title).catch(() => null), timeout]);
    // Only a real hit is kept; a slow or failed lookup is tried again next visit.
    if (value) notebookCache.set(title, { at: Date.now(), value });
    return value;
  } finally {
    if (timer) clearTimeout(timer);
  }
}

function photoFor(id: string): ArtistPageData["photo"] {
  const photo = ARTIST_PHOTOS[id];
  if (!photo) return null;
  const file = commonsFileName(photo.page);
  const large = file ? commonsThumbUrl(file, createHash("md5").update(file).digest("hex")) : null;
  return { small: photo.src, large, page: photo.page, license: photo.license, author: photo.author };
}

/** Live stations of the artist's sound, from the home pool. */
export async function loadSound(route: KeeperRoute): Promise<Station[]> {
  const families = new Set(GROUP_FAMILIES[route.group]);
  if (families.size === 0) return [];
  const own = new Set(route.stops.map((stop) => stop.station.uuid));
  const board = await loadHomeBoard();
  return board.stations.filter((station) => {
    if (own.has(station.uuid)) return false;
    const labels = stationLabelsFor(station.uuid);
    return Boolean(labels?.family && families.has(labels.family) && labels.format !== "mostly_talk_or_news");
  });
}

export async function loadArtistPage(route: KeeperRoute): Promise<ArtistPageData> {
  const [notebook, sound] = await Promise.all([loadNotebook(route), loadSound(route).catch(() => [])]);
  // Chip order: the best known first, as on Home.
  const others = artistChips(KEEPER_ROUTES).filter((r) => r.group === route.group && r.id !== route.id && hasArtistPage(r))
    .slice(0, 6)
    .map((r) => ({ id: r.id, label: r.label, photo: ARTIST_PHOTOS[r.id]?.src ?? null }));
  return { route, photo: photoFor(route.id), notebook, sound, others };
}
