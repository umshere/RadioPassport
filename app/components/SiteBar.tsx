import { Link, useLocation, useNavigate } from "@remix-run/react";
import { IconButton } from "~/components/ui/IconButton";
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
import { Button } from "~/components/ui/Button";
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
  const stamps = useJourneyStore((state) => state.stamps);
  const count = mounted ? stamps.length : 0;
  const onTheater = location.pathname === "/listen";
  const [settingsOpen, setSettingsOpen] = useState(false);
  const closeSettings = useCallback(() => setSettingsOpen(false), []);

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
        <GlobalSearch />
        <Button
          variant="frame"
          onClick={() =>
            openPassportNow(location.pathname, () =>
              navigate(homeWithPassportHref())
            )
          }
          aria-label={`Open passport ${String(count).padStart(2, "0")} — ${count} places stamped`}
          {...keeperAnchor("passport")}
          data-keeper-below="true"
        >
          {/* Phones show the book as an icon with its page count; wider screens keep the word. */}
          <svg className="ew-passport-glyph" viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" strokeWidth="1.4" aria-hidden="true">
            <rect x="5" y="3" width="14" height="18" />
            <circle cx="12" cy="10.5" r="3.2" />
            <path d="M8.8 10.5h6.4M12 7.3c1.3 1.6 1.3 4.8 0 6.4M12 7.3c-1.3 1.6-1.3 4.8 0 6.4M9 17h6" />
          </svg>
          <span className="ew-passport-word">Passport</span> <b>{String(count).padStart(2, "0")}</b>
        </Button>
        <IconButton aria-label="Settings" title="Settings" onClick={() => setSettingsOpen(true)} icon={
          <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" strokeWidth="1.5" aria-hidden="true">
            <path d="M12 8.5a3.5 3.5 0 1 0 0 7 3.5 3.5 0 0 0 0-7Z" />
            <path d="m19.4 15 .1.1a1.7 1.7 0 0 1-2.4 2.4l-.1-.1a1.7 1.7 0 0 0-2.9 1.2v.2a1.7 1.7 0 0 1-3.4 0v-.2a1.7 1.7 0 0 0-2.9-1.2l-.1.1a1.7 1.7 0 0 1-2.4-2.4l.1-.1a1.7 1.7 0 0 0-1.2-2.9H4a1.7 1.7 0 0 1 0-3.4h.2a1.7 1.7 0 0 0 1.2-2.9l-.1-.1a1.7 1.7 0 0 1 2.4-2.4l.1.1a1.7 1.7 0 0 0 2.9-1.2V2a1.7 1.7 0 0 1 3.4 0v.2a1.7 1.7 0 0 0 2.9 1.2l.1-.1a1.7 1.7 0 0 1 2.4 2.4l-.1.1a1.7 1.7 0 0 0 1.2 2.9h.2a1.7 1.7 0 0 1 0 3.4h-.2a1.7 1.7 0 0 0-1.2 2.9Z" transform="translate(1 1) scale(.92)" />
          </svg>
        } />
      </nav>
      <SettingsSheet open={settingsOpen} onClose={closeSettings} />
    </header>
  );
}
