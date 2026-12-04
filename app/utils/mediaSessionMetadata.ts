import { cleanTrack } from "~/services/keeper/cleanTitle";
import type { NowPlayingTrack } from "~/types/nowPlaying";
import type { Station } from "~/types/radio";

export type MediaArtwork = { src: string; sizes?: string; type?: string };

export type MediaSessionFields = {
  title: string;
  artist: string;
  album: string;
  artwork: MediaArtwork[];
};

/** The round mark, opaque, for when the station sent no song or no cover was found. */
export const FALLBACK_ARTWORK: MediaArtwork = {
  src: "/icons/artwork-512.png",
  sizes: "512x512",
  type: "image/png",
};

function httpsCover(url: string | null | undefined): string | null {
  if (!url) return null;
  try {
    return new URL(url).protocol === "https:" ? url : null;
  } catch {
    return null;
  }
}

/**
 * What the lock screen, notification, watch and car show. The song comes only
 * from the station's own feed (cleaned, never invented); a jingle, ad or news
 * line falls back to the station. The cover is the track's, found by the free
 * trivia pass, and only while that track is on.
 */
export function mediaSessionFieldsFor(input: {
  station: Pick<Station, "name" | "country">;
  track: NowPlayingTrack | null;
  cover: string | null;
}): MediaSessionFields {
  const stationName = input.station.name?.trim() || "Elsewhere";
  const cleaned = input.track
    ? cleanTrack(input.track.artist, input.track.title, stationName)
    : null;
  const song = cleaned?.kind === "track" ? cleaned : null;
  const songTitle = song?.title || song?.artist || null;

  if (!song || !songTitle) {
    return {
      title: stationName,
      artist: input.station.country || "Live radio",
      album: "Elsewhere",
      artwork: [FALLBACK_ARTWORK],
    };
  }

  const cover = httpsCover(input.cover);
  return {
    title: songTitle,
    artist: song.title && song.artist ? song.artist : stationName,
    album: stationName,
    // One image only: a sized fallback beside an unsized cover can win the
    // browser's size match and hide the cover.
    artwork: cover ? [{ src: cover }] : [FALLBACK_ARTWORK],
  };
}
