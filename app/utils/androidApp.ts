import { ticketPagePath } from "~/components/share/ticketModel";
import { TICKET_VOICE } from "~/components/share/ticketVoice";

export const ANDROID_PACKAGE_ID = "com.elsewheremusic.app";
export const ANDROID_PLAY_URL = TICKET_VOICE.androidAppUrl;
export const ANDROID_BANNER_DISMISS_KEY = "elsewhere.android-banner.dismissed";
export const ANDROID_BANNER_DISMISS_DAYS = 14;

export function isAndroidBrowser(userAgent: string): boolean {
  return /android/i.test(userAgent);
}

export function isAndroidChrome(userAgent: string): boolean {
  return (
    isAndroidBrowser(userAgent) &&
    /chrome\//i.test(userAgent) &&
    !/firefox|fxios|samsungbrowser|opr\/|edga\//i.test(userAgent)
  );
}

/**
 * Only HTTPS path prefixes registered in Android's AndroidManifest.xml.
 * Unregistered routes (/, /listen, /atlas, /passport, /r/*) bounce back to Play.
 */
export function isSupportedAndroidAppPath(pathname: string): boolean {
  return /^\/(?:t|artist|genre)\/.+/.test(pathname || "");
}

export type AndroidOpenTarget = {
  href: string;
  canOpenInApp: boolean;
};

/**
 * Build the safest Android target link:
 * - Supported path (/t/*, /artist/*, /genre/*) or current playing station's /t/<uuid>:
 *   - Chrome on Android → intent:// with Play Store fallback
 *   - Other Android browsers (Firefox, Samsung Internet, in-app) → verified HTTPS App Link
 * - Everything else (desktop, iOS, or unsupported route with no station) → direct Play Store URL.
 */
export function buildAndroidOpenHref({
  pathname,
  search,
  userAgent,
  stationUuid,
}: {
  pathname: string;
  search: string;
  userAgent: string;
  stationUuid?: string | null;
}): AndroidOpenTarget {
  const targetPath = isSupportedAndroidAppPath(pathname)
    ? `${pathname}${search || ""}`
    : stationUuid
      ? ticketPagePath(stationUuid)
      : null;

  if (!targetPath || !isAndroidBrowser(userAgent)) {
    return { href: ANDROID_PLAY_URL, canOpenInApp: false };
  }

  if (isAndroidChrome(userAgent)) {
    const cleanTarget = targetPath.replace(/^\/+/, "");
    const fallback = encodeURIComponent(ANDROID_PLAY_URL);
    return {
      href: `intent://elsewheremusic.com/${cleanTarget}#Intent;scheme=https;package=${ANDROID_PACKAGE_ID};S.browser_fallback_url=${fallback};end`,
      canOpenInApp: true,
    };
  }

  return {
    href: `https://elsewheremusic.com${targetPath}`,
    canOpenInApp: true,
  };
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
