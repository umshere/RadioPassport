import { Link, useLocation } from "@remix-run/react";
import { useHydrated } from "~/hooks/useHydrated";
import { usePlayerStore } from "~/state/playerStore";
import { useOpenDesk } from "~/hooks/useOpenDesk";

const SLOTS = [
  { id: "elsewhere", label: "Elsewhere", to: "/" },
  { id: "atlas", label: "Atlas" },
  { id: "theater", label: "Desk", to: "/listen" },
] as const;

// About is a quiet link in Settings, not a tab. Route ids stay stable ("theater" is the desk).

// Two mounts, one component. The phone band ("band") is position: fixed and
// must live at the root beside the dock: nested in the sticky site bar (inside
// the overflow-hidden 100dvh frame) WebKit composites it against the header's
// layer and drops its paint the moment another fixed scroll layer — the Atlas
// veil — stands beside it. Taps still land, pixels don't. The desktop rail
// ("rail") rides inside the header where it is plain flow layout.
export default function BandNav({ variant }: { variant: "band" | "rail" }) {
  const location = useLocation();
  const openDesk = useOpenDesk();
  const mounted = useHydrated();
  const nowPlaying = usePlayerStore((state) => state.nowPlaying);
  const theaterEmpty = mounted && !nowPlaying;

  const current =
    location.pathname === "/listen"
        ? "theater"
        : location.pathname === "/atlas"
          ? "atlas"
          : location.pathname === "/"
            ? "elsewhere"
            : null;

  return (
    <nav className={`ew-band-nav is-${variant}`} aria-label="Elsewhere">
      {SLOTS.map((slot) => {
        const isCurrent = current === slot.id;
        const className = `ew-band-nav-slot${isCurrent ? " is-current" : ""}`;

        if (slot.id === "atlas") {
          return (
            <Link
              key={slot.id}
              to="/atlas"
              className={className}
              aria-current={isCurrent ? "page" : undefined}
              prefetch="intent"
              preventScrollReset
            >
              {slot.label}
            </Link>
          );
        }

        // Current wins over empty: standing on /listen with a quiet room must
        // still show Theater as the page you are on, not as an inert label.
        if (slot.id === "theater" && theaterEmpty && !isCurrent) {
          return (
            <span
              key={slot.id}
              className={`${className} is-disabled`}
              aria-disabled="true"
            >
              {slot.label}
            </span>
          );
        }

        return (
          <Link
            key={slot.id}
            // The Elsewhere tab is the Hall itself, never "wherever I was":
            // the back arrow carries the Atlas or country sheet you came from.
            to={slot.to}
            className={className}
            aria-current={isCurrent ? "page" : undefined}
            prefetch="intent"
            preventScrollReset
            onClick={(event) => {
              if (slot.id === "theater") openDesk(event);
            }}
          >
            {slot.label}
          </Link>
        );
      })}
    </nav>
  );
}
