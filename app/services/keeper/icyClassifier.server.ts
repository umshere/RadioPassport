import { foldName } from "~/components/keeper/keeperAliases";
import { hasGeminiKey } from "~/services/ai/completeFallback";
import { createGeminiDecision } from "~/services/ai/geminiDecision.server";
import { cleanField, cleanTrack } from "./cleanTitle";

export type IcyClassifiedTrack = {
  isRealSong: boolean;
  isNewSong: boolean;
  artist: string | null;
  title: string | null;
  worthNote: boolean;
  source: "rules" | "decision";
};

const CACHE_TTL_MS = 15 * 60 * 1000;
const CACHE_MAX = 500;
const cache = new Map<string, { at: number; value: IcyClassifiedTrack }>();

function readCache(key: string): IcyClassifiedTrack | null {
  const hit = cache.get(key);
  if (!hit) return null;
  if (Date.now() - hit.at > CACHE_TTL_MS) {
    cache.delete(key);
    return null;
  }
  return hit.value;
}

function writeCache(key: string, value: IcyClassifiedTrack) {
  if (cache.size >= CACHE_MAX) {
    const oldest = cache.keys().next().value;
    if (oldest !== undefined) cache.delete(oldest);
  }
  cache.set(key, { at: Date.now(), value });
}

function buildInput(input: {
  raw: string;
  previousRaw?: string | null;
  stationName?: string | null;
  country?: string | null;
  language?: string | null;
  parsedArtist: string | null;
  parsedTitle: string | null;
}) {
  return JSON.stringify({
    stationName: input.stationName || null,
    country: input.country || null,
    language: input.language || null,
    previousRaw: input.previousRaw || null,
    currentRaw: input.raw,
    dashSplit: {
      left: input.parsedArtist,
      right: input.parsedTitle,
    },
  });
}

/**
 * Classify a stream's ICY StreamTitle using local rules first, then Gemini
 * Decision 2 (if configured) to filter station noise, detect genuine track
 * transitions, and un-swap reversed `Title - Artist` metadata.
 */
export async function classifyIcyStreamTitle(
  input: {
    raw: string;
    previousRaw?: string | null;
    stationName?: string | null;
    country?: string | null;
    language?: string | null;
    parsedArtist: string | null;
    parsedTitle: string | null;
  },
  deps: {
    env?: NodeJS.ProcessEnv;
    fetchImpl?: typeof fetch;
    timeoutMs?: number;
  } = {},
): Promise<IcyClassifiedTrack> {
  const env = deps.env ?? process.env;
  const rawTrimmed = input.raw.trim();
  const prevTrimmed = (input.previousRaw ?? "").trim();
  const stationName = input.stationName ?? "";
  const cleaned = cleanTrack(input.parsedArtist, input.parsedTitle, stationName);

  const unchanged =
    Boolean(prevTrimmed) &&
    prevTrimmed.toLowerCase() === rawTrimmed.toLowerCase();

  if (unchanged) {
    return {
      isRealSong: cleaned.kind === "track",
      isNewSong: false,
      artist: cleaned.artist,
      title: cleaned.title,
      worthNote: false,
      source: "rules",
    };
  }

  if (cleaned.kind !== "track" && cleaned.confidence >= 0.85) {
    return {
      isRealSong: false,
      isNewSong: false,
      artist: null,
      title: null,
      worthNote: false,
      source: "rules",
    };
  }

  const cacheKey = `${foldName(stationName)}|${rawTrimmed.toLowerCase()}|${prevTrimmed.toLowerCase()}`;
  if (!deps.fetchImpl) {
    const cached = readCache(cacheKey);
    if (cached) return cached;
  }

  const rulesFallback = (): IcyClassifiedTrack => ({
    isRealSong: cleaned.kind === "track",
    isNewSong: cleaned.kind === "track",
    artist: cleaned.artist,
    title: cleaned.title,
    worthNote: cleaned.kind === "track" && Boolean(cleaned.artist),
    source: "rules",
  });

  if (!hasGeminiKey(env)) {
    return rulesFallback();
  }

  const answers = await createGeminiDecision({
    input: buildInput(input),
    questions: {
      is_real_song: {
        type: "noul",
        instructions:
          "True if currentRaw names an actual song, piece, or musical performance; false if it is a station ID, frequency, slogan, DJ/RJ show name, commercial/ad, news/weather, or URL.",
      },
      is_new_song: {
        type: "noul",
        instructions:
          "True if currentRaw represents a different song from previousRaw (or previousRaw is empty); false if it is the same song with minor formatting/suffix differences.",
      },
      shape: {
        type: "choice",
        instructions:
          "How are artist and title arranged in currentRaw (many Indian/regional stations send SongTitle - Artist)?",
        criteria: {
          artist_dash_title: "Left side is the artist/composer/singer and right side is the song title",
          title_dash_artist: "Left side is the song title and right side is the artist/composer/singer",
          title_only: "Only a song title is present without an artist name",
          artist_only: "Only an artist or composer name is present without a song title",
          show_or_promo: "A radio show, programme block, host name, or promo line",
          noise: "Station ID, slogan, frequency, ad break, phone number, or URL",
        },
      },
      worth_note: {
        type: "noul",
        instructions:
          "True if there is a recognizable artist, composer, or song worth surfacing a brief music note about.",
      },
    },
    env,
    fetchImpl: deps.fetchImpl,
    timeoutMs: deps.timeoutMs,
  });

  if (!answers) {
    return rulesFallback();
  }

  const realAns = answers.is_real_song;
  const newAns = answers.is_new_song;
  const shapeAns = answers.shape;
  const worthAns = answers.worth_note;

  const isRealProb = realAns?.type === "noul" ? realAns.noul : 0.8;
  const shapeChoice = shapeAns?.type === "choice" ? shapeAns.choice : null;
  const shapeConf = shapeAns?.type === "choice" ? shapeAns.confidence : 0;

  if (
    isRealProb < 0.45 ||
    ((shapeChoice === "noise" || shapeChoice === "show_or_promo") && shapeConf >= 0.55)
  ) {
    const rejected: IcyClassifiedTrack = {
      isRealSong: false,
      isNewSong: false,
      artist: null,
      title: null,
      worthNote: false,
      source: "decision",
    };
    if (!deps.fetchImpl) writeCache(cacheKey, rejected);
    return rejected;
  }

  let artist = cleaned.artist;
  let title = cleaned.title;

  if (
    shapeChoice === "title_dash_artist" &&
    shapeConf >= 0.6 &&
    input.parsedArtist &&
    input.parsedTitle
  ) {
    artist = cleanField(input.parsedTitle);
    title = cleanField(input.parsedArtist);
  } else if (shapeChoice === "artist_only" && !input.parsedArtist && input.parsedTitle) {
    artist = cleanField(input.parsedTitle);
    title = null;
  }

  const isNewSong =
    !prevTrimmed || (newAns?.type === "noul" ? newAns.noul >= 0.5 : true);
  const worthNote =
    worthAns?.type === "noul" ? worthAns.noul >= 0.55 : Boolean(artist);

  const result: IcyClassifiedTrack = {
    isRealSong: true,
    isNewSong,
    artist,
    title,
    worthNote,
    source: "decision",
  };
  if (!deps.fetchImpl) writeCache(cacheKey, result);
  return result;
}
