import { foldName } from "./keeperAliases";

/**
 * Persistent, local-only memory for the Keeper: verified tracks heard and
 * recent station/place visits. Derived context is strictly factual so the
 * Keeper can notice a return visit or a detour without inventing anything.
 */
export type KeeperRecentTrack = {
  stationId: string;
  stationName: string;
  artist: string | null;
  title: string | null;
  raw: string;
  at: number;
};

export type KeeperVisit = {
  stationId: string;
  stationName: string;
  place: string;
  country: string;
  language: string;
  at: number;
  count: number;
};

export type KeeperMemory = {
  recentTracks: KeeperRecentTrack[];
  visits: KeeperVisit[];
};

export type MemoryContext = {
  /** Visits to this exact station including the current landing (>= 1). */
  stationVisits: number;
  /** Visits to this place (city or country) including the current landing (>= 1). */
  placeVisits: number;
  /** Whole days since the previous visit to this station or place, if at least 1. */
  daysSinceLast: number | null;
  /** Immediately preceding different station heard within the detour window. */
  previousStop: {
    stationName: string;
    place: string;
    country: string;
    language: string;
  } | null;
  /** Up to 3 distinct artists heard before the current one, newest first. */
  recentArtists: string[];
};

export const MEMORY_KEY = "elsewhere.keeper.memory";
export const MEMORY_MAX_TRACKS = 12;
export const MEMORY_MAX_VISITS = 24;
export const DETOUR_WINDOW_MS = 2 * 60 * 60 * 1000;
const DAY_MS = 86_400_000;

export function primaryLang(language: string | null | undefined): string {
  return foldName((language ?? "").split(/[,/;]/)[0] ?? "");
}

/** Derive verified memory context from prior visits/tracks before recording the current visit. */
export function describeMemory(
  memory: KeeperMemory,
  current: {
    stationId: string;
    place?: string | null;
    country?: string | null;
    language?: string | null;
    artist?: string | null;
  },
  now = Date.now(),
): MemoryContext {
  const placeKey = foldName(current.place || current.country || "");
  let priorStation = 0;
  let priorPlace = 0;
  let lastMatchedAt: number | null = null;
  let previousStop: MemoryContext["previousStop"] = null;

  for (let i = memory.visits.length - 1; i >= 0; i -= 1) {
    const v = memory.visits[i]!;
    const count = Math.max(1, Math.floor(v.count || 1));
    const sameStation = v.stationId === current.stationId;
    const visitPlaceKey = foldName(v.place || v.country || "");
    const samePlace = Boolean(placeKey && visitPlaceKey && visitPlaceKey === placeKey);

    if (sameStation) priorStation += count;
    if (samePlace) priorPlace += count;
    if ((sameStation || samePlace) && (lastMatchedAt === null || v.at > lastMatchedAt)) {
      lastMatchedAt = v.at;
    }
    if (!previousStop && !sameStation && now - v.at <= DETOUR_WINDOW_MS && now >= v.at) {
      if (v.place || v.country || v.stationName) {
        previousStop = {
          stationName: v.stationName,
          place: v.place,
          country: v.country,
          language: v.language,
        };
      }
    }
  }

  const daysSinceLast =
    lastMatchedAt !== null && now - lastMatchedAt >= DAY_MS
      ? Math.floor((now - lastMatchedAt) / DAY_MS)
      : null;

  const currentArtistKey = foldName(current.artist ?? "");
  const seenArtists = new Set<string>(currentArtistKey ? [currentArtistKey] : []);
  const recentArtists: string[] = [];
  for (let i = memory.recentTracks.length - 1; i >= 0 && recentArtists.length < 3; i -= 1) {
    const artist = memory.recentTracks[i]?.artist?.trim();
    if (!artist) continue;
    const key = foldName(artist);
    if (!key || seenArtists.has(key)) continue;
    seenArtists.add(key);
    recentArtists.push(artist);
  }

  return {
    stationVisits: priorStation + 1,
    placeVisits: priorPlace + 1,
    daysSinceLast,
    previousStop,
    recentArtists,
  };
}
