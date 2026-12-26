import { Link, useLocation, useNavigate } from "@remix-run/react";
import { IconButton } from "~/components/ui/IconButton";
import { PaperPlaneGlyph, useSendPulse } from "~/components/ui/PaperPlaneGlyph";
import { useCallback, useState } from "react";
import { SignalWordmark } from "~/components/radio-passport/SignalMark";
import { keeperAnchor } from "~/components/keeper/keeperRoamModel";
import BandNav from "~/components/BandNav";
import {
  homeWithPassportHref,
  openPassportNow,
  requestCloseAtlas,
} from "~/components/radio-passport/productFlow";
import { useHydrated } from "~/hooks/useHydrated";
import { useJourneyStore } from "~/state/journeyStore";
import { usePlayerStore } from "~/state/playerStore";
import { shareStation } from "~/components/share/shareStation";
import { formatClock, localDateAtLongitude } from "~/utils/localTime";
import { GlobalSearch } from "~/components/GlobalSearch";
import { hallReturnLabel, hallReturnLink, siteBackFor } from "~/utils/hallReturn";
import { SettingsSheet } from "~/components/settings/SettingsSheet";

/** One small arrow left of the wordmark: back on every page but Home. */
function SiteBack() {
  const location = useLocation();
  const navigate = useNavigate();
  const back = siteBackFor(location.pathname, location.key);
  if (back === "none") return null;
  const arrow = (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.5" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d="M15 5 8 12l7 7" />
    </svg>
  );
  if (back === "hall") {
    const label = hallReturnLabel(location.state);
    return (
      <Link
        to={hallReturnLink(location.state)}
        state={location.state}
        preventScrollReset
        className="ew-site-back"
        aria-label={label}
        title={label}
      >
        {arrow}
      </Link>
    );
  }
  return (
    <Link
      to="/"
      className="ew-site-back"
      aria-label="Back"
      title="Back"
      onClick={(event) => {
        if (back !== "history" || event.metaKey || event.ctrlKey || event.shiftKey || event.altKey || event.button !== 0) return;
        event.preventDefault();
        navigate(-1);
      }}
    >
      {arrow}
    </Link>
  );
}

export default function SiteBar() {
  const location = useLocation();
  const navigate = useNavigate();
  const mounted = useHydrated();
  const station = usePlayerStore((state) => state.nowPlaying);
  const stamps = useJourneyStore((state) => state.stamps);
  const count = mounted ? stamps.length : 0;
  const onTheater = location.pathname === "/listen";
  const [settingsOpen, setSettingsOpen] = useState(false);
  const closeSettings = useCallback(() => setSettingsOpen(false), []);
  const { launched: shareLaunched, launchThen: launchShareThen } = useSendPulse();

  return (
    <header className={`ew-site-bar${onTheater ? " is-theater" : ""}`}>
      <div className="ew-site-bar-left">
        <SiteBack />
        {/* On home the wordmark Link to "/" is a no-op while Atlas stands open
            (replaceState URL Remix never hears) — close the overlay and take
            the page to the top instead. */}
        <SignalWordmark
          compact
          onHome={() => {
            requestCloseAtlas();
            window.scrollTo({ top: 0 });
          }}
        />
        {/* The theater pill lives in the letter under the heading now —
            the bar keeps the wordmark and the tabs. */}
      </div>
      {/* Desktop rail only. The phone band mounts at the root (root.tsx)
          beside the dock — a fixed band inside this sticky header loses its
          paint on WebKit once the Atlas veil opens. */}
      <BandNav variant="rail" />
      <nav className="ew-site-bar-side" aria-label="Site">
        {mounted && station ? (
          <IconButton
            className="ew-site-share ew-send-moment"
            data-sent={shareLaunched ? "true" : undefined}
            strong
            label="Share"
            aria-label={`Share ${station.name}`}
            aria-haspopup="dialog"
            onClick={() => {
              launchShareThen(() => {
                const clock = typeof station.longitude === "number"
                  ? formatClock(localDateAtLongitude(station.longitude))
                  : null;
                void shareStation(station, clock);
              });
            }}
            icon={<PaperPlaneGlyph size={17} />}
          />
        ) : null}
        <GlobalSearch />
        <IconButton
          strong
          onClick={() =>
            openPassportNow(location.pathname, () =>
              navigate(homeWithPassportHref())
            )
          }
          aria-label={`Open passport ${String(count).padStart(2, "0")} — ${count} places stamped`}
          {...keeperAnchor("passport")}
          data-keeper-below="true"
          label="Passport"
          badge={String(count).padStart(2, "0")}
          icon={
            <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.4" aria-hidden="true">
              <rect x="5" y="3" width="14" height="18" />
              <circle cx="12" cy="10.5" r="3.2" />
              <path d="M8.8 10.5h6.4M12 7.3c1.3 1.6 1.3 4.8 0 6.4M12 7.3c-1.3 1.6-1.3 4.8 0 6.4M9 17h6" />
            </svg>
          }
        />
        <IconButton aria-label="Settings" title="Settings" onClick={() => setSettingsOpen(true)} icon={
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.6" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
            <path d="M4 7h9M17 7h3M4 17h3M11 17h9" />
            <circle cx="15" cy="7" r="2" />
            <circle cx="9" cy="17" r="2" />
          </svg>
        } />
      </nav>
      <SettingsSheet open={settingsOpen} onClose={closeSettings} />
    </header>
  );
}
