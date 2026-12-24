/**
 * Anonymous usage counters. A name only (plus, for a few, where it came
 * from) — no id, no station, no text. The server writes one log line per
 * beacon; counting happens in the log drain.
 */
export const USAGE_EVENTS = [
  "keeper_open",
  "keeper_ask",
  "desk_view",
  "station_share",
  "tune_join",
  "ticket_open",
  "ticket_share",
  "ticket_copy",
  "ticket_save",
  "visit",
  "pageview",
  "land",
  "stamp",
  "desk_rec_eligible",
  "desk_rec_impression",
  "desk_rec_tune",
  "desk_rec_audio_started",
  "desk_rec_listened_30s",
  "desk_rec_see_all",
  "room_create",
  "room_join",
] as const;
export type UsageEvent = (typeof USAGE_EVENTS)[number];

/** Where an event came from, when that is the whole point of counting it. */
export const USAGE_SOURCES = ["ticket", "link"] as const;
export type UsageSource = (typeof USAGE_SOURCES)[number];

/** Which page a pageview was: a bucket, never the URL (no station, no text). */
export const USAGE_PAGES = ["home", "desk", "artist", "genre", "about", "ticket", "other"] as const;
export type UsagePage = (typeof USAGE_PAGES)[number];

export function usagePage(pathname: string): UsagePage {
  if (pathname === "/") return "home";
  if (pathname === "/listen") return "desk";
  if (pathname === "/artists" || pathname.startsWith("/artist/")) return "artist";
  if (pathname === "/genres" || pathname.startsWith("/genre/")) return "genre";
  if (pathname === "/about") return "about";
  if (pathname.startsWith("/t/")) return "ticket";
  return "other";
}

/** Coarse traffic source bucket for a visit (never a raw URL or campaign text). */
export const USAGE_REFERRERS = [
  "instagram",
  "facebook",
  "threads",
  "whatsapp",
  "x",
  "reddit",
  "youtube",
  "tiktok",
  "google",
  "search",
  "other",
  "direct",
] as const;
export type UsageReferrer = (typeof USAGE_REFERRERS)[number];

const UTM_MAP: Record<string, UsageReferrer> = {
  ig: "instagram",
  instagram: "instagram",
  fb: "facebook",
  facebook: "facebook",
  meta: "facebook",
  threads: "threads",
  wa: "whatsapp",
  whatsapp: "whatsapp",
  x: "x",
  twitter: "x",
  "t.co": "x",
  reddit: "reddit",
  yt: "youtube",
  youtube: "youtube",
  tt: "tiktok",
  tiktok: "tiktok",
  google: "google",
  bing: "search",
  duckduckgo: "search",
  ddg: "search",
  yahoo: "search",
  ecosia: "search",
  kagi: "search",
  brave: "search",
};

function hostMatches(host: string, domain: string): boolean {
  return host === domain || host.endsWith(`.${domain}`);
}

/** Bucket a visit's traffic source from query params and document.referrer without storing URLs. */
export function classifyReferrer(search: string, referrer: string, ownHost = ""): UsageReferrer {
  try {
    const params = new URLSearchParams(search);
    const utm = params.get("utm_source")?.trim().toLowerCase();
    if (utm && UTM_MAP[utm]) return UTM_MAP[utm];
    if (referrer) {
      const host = new URL(referrer).hostname.toLowerCase().replace(/^(www|l|m|lm)\./, "");
      const self = ownHost.toLowerCase().split(":")[0]?.replace(/^www\./, "") ?? "";
      if (self && host === self) return "direct";
      if (hostMatches(host, "elsewheremusic.com") || hostMatches(host, "radiopassport.art")) return "direct";
      if (hostMatches(host, "instagram.com")) return "instagram";
      if (hostMatches(host, "facebook.com") || hostMatches(host, "fb.com")) return "facebook";
      if (hostMatches(host, "threads.net") || hostMatches(host, "threads.com")) return "threads";
      if (hostMatches(host, "whatsapp.com") || hostMatches(host, "wa.me")) return "whatsapp";
      if (hostMatches(host, "t.co") || hostMatches(host, "x.com") || hostMatches(host, "twitter.com")) return "x";
      if (hostMatches(host, "reddit.com") || hostMatches(host, "redd.it")) return "reddit";
      if (hostMatches(host, "youtube.com") || hostMatches(host, "youtu.be")) return "youtube";
      if (hostMatches(host, "tiktok.com")) return "tiktok";
      if (/(^|\.)google\.[a-z.]+$/.test(host)) return "google";
      if (
        hostMatches(host, "bing.com") ||
        hostMatches(host, "duckduckgo.com") ||
        hostMatches(host, "yahoo.com") ||
        hostMatches(host, "ecosia.org") ||
        hostMatches(host, "kagi.com") ||
        host === "search.brave.com"
      ) {
        return "search";
      }
      if (host) return "other";
    }
    if (params.has("igshid") || params.has("ig_id")) return "instagram";
    if (params.has("fbclid")) return "facebook";
  } catch {
    // Malformed referrer URL: fall through to direct.
  }
  return "direct";
}

export function logUsage(event: UsageEvent, source?: UsageSource, page?: UsagePage, ref?: UsageReferrer) {
  try {
    if (typeof navigator === "undefined") return;
    const payload: Record<string, string> = { event };
    if (source) payload.source = source;
    if (page) payload.page = page;
    if (ref) payload.ref = ref;
    const body = JSON.stringify(payload);
    if (navigator.sendBeacon) {
      navigator.sendBeacon("/api/usage", new Blob([body], { type: "application/json" }));
    }
  } catch {
    // Counting never gets in the way.
  }
}
