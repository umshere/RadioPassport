import { TICKET_VOICE } from "~/components/share/ticketVoice";

export const ANDROID_PACKAGE_ID = "com.elsewheremusic.app";
export const ANDROID_PLAY_URL = TICKET_VOICE.androidAppUrl;
export const ANDROID_BANNER_DISMISS_KEY = "elsewhere.android-banner.dismissed";
export const ANDROID_BANNER_DISMISS_DAYS = 14;

export function isAndroidBrowser(userAgent: string): boolean {
  return /android/i.test(userAgent);
}

/**
 * On Android browsers, return an intent:// link that opens the installed
 * Elsewhere app directly on the current route (falling back to Google Play if
 * not installed). Everywhere else, link straight to Google Play.
 */
export function buildAndroidOpenHref({
  pathname,
  search,
  userAgent,
}: {
  pathname: string;
  search: string;
  userAgent: string;
}): string {
  if (!isAndroidBrowser(userAgent)) return ANDROID_PLAY_URL;
  const cleanPath = (pathname || "/").replace(/^\/+/, "");
  const query = search || "";
  const fallback = encodeURIComponent(ANDROID_PLAY_URL);
  return `intent://elsewheremusic.com/${cleanPath}${query}#Intent;scheme=https;package=${ANDROID_PACKAGE_ID};S.browser_fallback_url=${fallback};end`;
}

export function shouldShowAndroidBanner({
  userAgent,
  search,
  standalone,
  dismissedAt,
  now,
}: {
  userAgent: string;
  search: string;
  standalone: boolean;
  dismissedAt: number | null;
  now: number;
}): boolean {
  const params = new URLSearchParams(search);
  if (params.get("androidBanner") === "1") return true;
  if (standalone) return false;
  if (!isAndroidBrowser(userAgent)) return false;
  if (
    typeof dismissedAt === "number" &&
    Number.isFinite(dismissedAt) &&
    now - dismissedAt < ANDROID_BANNER_DISMISS_DAYS * 86_400_000
  ) {
    return false;
  }
  return true;
}
