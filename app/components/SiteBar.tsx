import { Link, useLocation, useNavigate } from "@remix-run/react";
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
import { Button, ButtonLink, Chip } from "~/components/ui/Button";
import { HeaderShare } from "~/components/share/HeaderShare";
import { hallReturnLabel, hallReturnLink, siteBackFor } from "~/utils/hallReturn";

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
        <HeaderShare />
        <Link
          to="/about"
          className="rp-eyebrow text-dust ew-site-room"
          prefetch="intent"
        >
          How it works
        </Link>
        {/* Phones: the text link is hidden, so a square "?" keeps the guide one tap away. */}
        <Link
          to="/about"
          className="ew-site-help"
          prefetch="intent"
          aria-label="How Elsewhere works"
        >
          ?
        </Link>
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
          Passport <b>{String(count).padStart(2, "0")}</b>
        </Button>
      </nav>
    </header>
  );
}
