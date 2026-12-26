import { useEffect, useState } from "react";
import { useLocation } from "@remix-run/react";
import { GooglePlayGlyph } from "~/components/settings/SettingsIcons";
import { usePlayerStore } from "~/state/playerStore";
import {
  ANDROID_BANNER_DISMISS_KEY,
  buildAndroidOpenHref,
  shouldShowAndroidBanner,
} from "~/utils/androidApp";

function readDismissedAt(): number | null {
  try {
    const raw = window.localStorage.getItem(ANDROID_BANNER_DISMISS_KEY);
    if (!raw) return null;
    const parsed = Number(raw);
    return Number.isFinite(parsed) ? parsed : null;
  } catch {
    return null;
  }
}

export function AndroidAppBanner() {
  const location = useLocation();
  const stationUuid = usePlayerStore((state) => state.nowPlaying?.uuid ?? null);
  const [visible, setVisible] = useState(false);
  const [ua, setUa] = useState("");

  useEffect(() => {
    const userAgent = navigator.userAgent || "";
    setUa(userAgent);
    const standalone =
      window.matchMedia?.("(display-mode: standalone)").matches === true;
    const show = shouldShowAndroidBanner({
      userAgent,
      search: window.location.search,
      standalone,
      dismissedAt: readDismissedAt(),
      now: Date.now(),
    });
    setVisible(show);
  }, []);

  if (!visible) return null;

  const { href, canOpenInApp } = buildAndroidOpenHref({
    pathname: location.pathname,
    search: location.search,
    userAgent: ua,
    stationUuid,
  });

  const dismiss = () => {
    try {
      window.localStorage.setItem(ANDROID_BANNER_DISMISS_KEY, String(Date.now()));
    } catch {
      /* Dismiss for this session even if storage is unavailable. */
    }
    setVisible(false);
  };

  return (
    <div
      className="ew-android-bar"
      role="region"
      aria-label="Elsewhere for Android"
    >
      <button
        type="button"
        className="ew-android-bar-close"
        aria-label="Dismiss Android app banner"
        onClick={dismiss}
      >
        <span aria-hidden="true">×</span>
      </button>
      <img
        src="/icons/icon-192.png"
        alt=""
        width={28}
        height={28}
        className="ew-android-bar-icon"
      />
      <div className="ew-android-bar-copy">
        <strong>Elsewhere for Android</strong>
        <span>{canOpenInApp ? "Free on Google Play · open in app" : "Free on Google Play"}</span>
      </div>
      <a
        href={href}
        className="ew-android-bar-cta"
        rel="noopener noreferrer"
      >
        <GooglePlayGlyph size={13} />
        <span>{canOpenInApp ? "Open app" : "Get app"}</span>
      </a>
    </div>
  );
}
