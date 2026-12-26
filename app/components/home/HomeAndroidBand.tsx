import { useEffect, useState } from "react";
import { useLocation } from "@remix-run/react";
import { GooglePlayGlyph } from "~/components/settings/SettingsIcons";
import { TICKET_VOICE } from "~/components/share/ticketVoice";
import { usePlayerStore } from "~/state/playerStore";
import { buildAndroidOpenHref } from "~/utils/androidApp";

export function HomeAndroidBand() {
  const location = useLocation();
  const stationUuid = usePlayerStore((state) => state.nowPlaying?.uuid ?? null);
  const [ua, setUa] = useState("");

  useEffect(() => {
    setUa(navigator.userAgent || "");
  }, []);

  const target = ua
    ? buildAndroidOpenHref({
        pathname: location.pathname,
        search: location.search,
        userAgent: ua,
        stationUuid,
      })
    : { href: TICKET_VOICE.androidAppUrl, canOpenInApp: false };

  return (
    <section
      className="ew-home-android"
      aria-labelledby="ew-home-android-title"
    >
      <div className="ew-home-android-body">
        <span className="ew-home-android-seal" aria-hidden="true">
          <img
            src="/icons/artwork-512.png"
            alt=""
            width={52}
            height={52}
            decoding="async"
            loading="lazy"
          />
        </span>
        <div className="ew-home-android-copy">
          <span className="ew-home-android-eyebrow">
            NOW ON ANDROID · GOOGLE PLAY
          </span>
          <h2 id="ew-home-android-title" className="ew-home-android-title">
            Take Elsewhere in your pocket.
          </h2>
          <p className="ew-home-android-desc">
            Background radio, Google Cast, Listen Together rooms, and your stamped Passport — always free.
          </p>
        </div>
      </div>
      <div className="ew-home-android-cta-col">
        <a
          href={target.href}
          target={target.canOpenInApp ? undefined : "_blank"}
          rel="noopener noreferrer"
          className="ew-home-android-btn"
        >
          <GooglePlayGlyph size={20} />
          <span className="ew-home-android-btn-text">
            <small>{target.canOpenInApp ? "OPEN OR INSTALL ON" : "GET IT ON"}</small>
            <strong>Google Play</strong>
          </span>
        </a>
        <span className="ew-home-android-note">Free · No account needed</span>
      </div>
    </section>
  );
}
