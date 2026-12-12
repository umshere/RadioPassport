import type { Station } from "~/types/radio";

/**
 * Casting hands the station's stream URL to a Google speaker or Chromecast,
 * which plays it with Google's Default Media Receiver. The receiver fetches
 * the stream itself, so the same rules the page plays by apply there: HTTPS
 * only (plain HTTP is upgraded, as the page does), a real stream rather than
 * a .pls/.m3u list file, and MP3, AAC, Ogg, FLAC or HLS audio.
 */

export const CAST_SDK_URL =
  "https://www.gstatic.com/cv/js/sender/v1/cast_sender.js?loadCastFramework=1";

/** How long the phone waits for the TV card to be drawn before it sends the station anyway. */
export const CAST_ART_WARM_MS = 4000;

/** How long a speaker gets to start a station before we call it failed. */
export const CAST_START_TIMEOUT_MS = 20_000;

export type CastRefusal = "no-stream" | "http-only" | "list-file";

export type CastMedia = {
  ok: true;
  uuid: string;
  url: string;
  contentType: string;
  title: string;
  subtitle: string;
  image: string;
};

export type CastPlan = CastMedia | { ok: false; reason: CastRefusal };

const INVALID = new Set(["", "null", "undefined", "n/a", "na", "-", "0"]);
const LIST_FILE = /\.(pls|m3u|asx|xspf|ram)(?:$|[?#])/i;
const HLS_FILE = /\.m3u8(?:$|[?#])/i;
const IPV4_HOST = /^\d{1,3}(?:\.\d{1,3}){3}$/;

/**
 * The Cast sender SDK only runs in Chromium browsers off iOS (Chrome on
 * desktop and Android, Edge). Everywhere else the button stays away and the
 * SDK is never fetched.
 */
export function isCastCapableBrowser(
  userAgent: string,
  hasChromeObject: boolean,
): boolean {
  if (!hasChromeObject) return false;
  if (/iPhone|iPad|iPod|CriOS|EdgiOS|FxiOS/i.test(userAgent)) return false;
  if (/Firefox\//i.test(userAgent)) return false;
  return /Chrome\/|Chromium\/|Edg\//i.test(userAgent);
}

function streamFor(station: Station): string {
  const raw = (station.streamUrl ?? station.url ?? "").trim();
  return INVALID.has(raw.toLowerCase()) ? "" : raw;
}

/** The MIME type the receiver needs to pick its player. */
export function castContentType(
  url: string,
  codec?: string | null,
  hls?: boolean,
): string {
  if (hls || HLS_FILE.test(url)) return "application/x-mpegURL";
  const c = (codec ?? "").toUpperCase();
  if (c.startsWith("AAC")) return "audio/aac";
  if (c === "OGG" || c === "VORBIS" || c === "OPUS") return "audio/ogg";
  if (c === "FLAC") return "audio/flac";
  return "audio/mpeg";
}

/**
 * The TV picture: Elsewhere's own card for this station (its logo inside the
 * gold ring and seal), drawn by /cast-art. The Default Media Receiver shows
 * it full-screen and again as the thumbnail; the route falls back to the
 * plain Elsewhere artwork on any trouble.
 */
export function castArtPath(uuid: string): string {
  return `/cast-art/${encodeURIComponent(uuid)}.png`;
}

function castImage(station: Station, origin: string): string {
  return `${origin}${castArtPath(station.uuid)}`;
}

/** The line over the title on a TV: Elsewhere first, then where the station is. */
function castSubtitle(station: Station): string {
  const place = station.city?.trim() || station.state?.trim() || "";
  const where = [place, station.country?.trim()].filter(Boolean).join(", ");
  return where ? `Elsewhere · ${where}` : "Elsewhere";
}

/** What to send the speaker for this station, or why it can't take it. */
export function castPlan(station: Station, origin: string): CastPlan {
  const raw = streamFor(station);
  if (!raw) return { ok: false, reason: "no-stream" };

  let parsed: URL;
  try {
    parsed = new URL(raw.startsWith("//") ? `https:${raw}` : raw);
  } catch {
    return { ok: false, reason: "no-stream" };
  }
  if (parsed.protocol !== "http:" && parsed.protocol !== "https:") {
    return { ok: false, reason: "no-stream" };
  }
  if (LIST_FILE.test(parsed.pathname) && !HLS_FILE.test(parsed.pathname)) {
    return { ok: false, reason: "list-file" };
  }
  if (parsed.protocol === "http:") {
    // A bare IP address never has a certificate, so there is no HTTPS twin.
    if (IPV4_HOST.test(parsed.hostname)) return { ok: false, reason: "http-only" };
    parsed.protocol = "https:";
  }

  const url = parsed.href;
  return {
    ok: true,
    uuid: station.uuid,
    url,
    contentType: castContentType(url, station.codec, station.hls),
    title: station.name?.trim() || "Elsewhere",
    subtitle: castSubtitle(station),
    image: castImage(station, origin),
  };
}

export type CastNoticeKind =
  | CastRefusal
  | "connected"
  | "failed"
  | "no-speaker";

/** Words for the toast channel while casting. Never blames the listener. */
export function castNoticeCopy(kind: CastNoticeKind, device?: string | null) {
  const speaker = device?.trim() || "The speaker";
  if (kind === "connected") return `Now playing on ${speaker}.`;
  if (kind === "http-only")
    return "This signal only speaks HTTP, so the speaker can't take it.";
  if (kind === "list-file")
    return "This station sends a list file, not a stream, so the speaker can't take it.";
  if (kind === "no-stream") return "This station has no stream to send.";
  if (kind === "no-speaker") return "Couldn't reach the speaker. Try again.";
  return `${speaker} couldn't play this station. Try another, or play it here.`;
}

/** The dock's place line, with the speaker's name while casting. Says PAUSED
 *  when the listener has paused, so a loaded station never reads as on air. */
export function dockSubLine(city: string, device: string | null, isPlaying = true): string {
  if (!isPlaying) return device ? `PAUSED ON ${device} · ${city}` : `PAUSED · ${city}`;
  return device ? `ON ${device} · ${city}` : `LIVE · ${city}`;
}
