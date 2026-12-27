import { useCallback, useEffect, useRef, useState } from "react";
import { createPortal } from "react-dom";
import { Link, useLocation, useNavigate } from "@remix-run/react";
import { useKeeperStore } from "~/state/keeperStore";
import { usePlayerStore } from "~/state/playerStore";
import { KeeperQuietGlyph } from "~/components/settings/SettingsIcons";
import { shareStation } from "~/components/share/shareStation";
import { ticketLocalHour } from "~/components/share/ticketModel";
import { useSwipeDismiss } from "~/hooks/useSwipeDismiss";
import { Provenance } from "./KeeperAttachment";
import { KeeperRadialMenu, type RadialDirection } from "./KeeperRadialMenu";
import {
  anchorInView,
  KEEPER_ANCHOR_ATTR,
  ROAM_BUBBLE_FALLBACK,
  ROAM_MIN_WIDTH,
  ROAM_SIZE,
  roamFacing,
  roamSpot,
  roamSpriteUrl,
  wanderDue,
  type Rect,
  type RoamBubble,
  type RoamPose,
  type RoamSpot,
  type RoamStop,
  type Viewport,
} from "./keeperRoamModel";
import type { KeeperView } from "./useKeeper";
import { VOICE } from "./keeperVoice";
import { HALL_SPREAD_QUERY } from "~/utils/hallSpread";

const WIDE_QUERY = `(min-width: ${ROAM_MIN_WIDTH}px) and (min-height: 700px)`;

function useWide(): boolean {
  const [wide, setWide] = useState(false);
  useEffect(() => {
    const query = window.matchMedia(WIDE_QUERY);
    // In the Book Spread the Keeper stays in the arrival sky; he roams only
    // over the one-column Hall.
    const spread = window.matchMedia(HALL_SPREAD_QUERY);
    const update = () => setWide(query.matches && !spread.matches);
    update();
    query.addEventListener("change", update);
    spread.addEventListener("change", update);
    return () => {
      query.removeEventListener("change", update);
      spread.removeEventListener("change", update);
    };
  }, []);
  return wide;
}

/** The first rendered element registered under `name`. */
export function findKeeperAnchor(name: string): HTMLElement | null {
  const escaped = typeof CSS !== "undefined" && CSS.escape ? CSS.escape(name) : name;
  const nodes = document.querySelectorAll<HTMLElement>(`[${KEEPER_ANCHOR_ATTR}="${escaped}"]`);
  for (const node of nodes) {
    const rect = node.getBoundingClientRect();
    if (rect.width > 0 && rect.height > 0) return node;
  }
  return null;
}

function toRect(rect: DOMRect): Rect {
  return { left: rect.left, top: rect.top, width: rect.width, height: rect.height };
}

/** Header above, dock (and its deck) below: the band he may be seen in. */
function measureViewport(): Viewport {
  const height = window.innerHeight;
  let floorTop = height;
  const dock = document.querySelector<HTMLElement>(".rp-dock");
  if (dock && window.getComputedStyle(dock).position === "fixed") {
    const rect = dock.getBoundingClientRect();
    if (rect.height > 0) floorTop = Math.min(floorTop, rect.top);
  }
  const header = document.querySelector<HTMLElement>(".ew-site-bar");
  const ceiling = header ? Math.max(0, header.getBoundingClientRect().bottom) : 0;
  return {
    width: document.documentElement.clientWidth,
    height,
    ceiling,
    floor: Math.max(0, height - floorTop),
  };
}

/** He walks in the document: absolute from its origin, so he scrolls with the page. */
function measureStage(): Rect {
  const root = document.documentElement;
  return {
    left: -window.scrollX,
    top: -window.scrollY,
    width: root.clientWidth,
    height: root.scrollHeight,
  };
}

function inViewNow(name: string): boolean {
  const node = findKeeperAnchor(name);
  return node ? anchorInView(toRect(node.getBoundingClientRect()), measureViewport()) : false;
}

function sameSpot(a: RoamSpot | null, b: RoamSpot | null) {
  return Boolean(
    a &&
      b &&
      a.x === b.x &&
      a.y === b.y &&
      a.flip === b.flip &&
      a.below === b.below &&
      a.bubbleBelow === b.bubbleBelow,
  );
}

/**
 * Pages hand him the places to wander between while they are mounted; when
 * the page goes, he leaves with it (and the edge float comes back).
 */
export function useKeeperRoamStops(stops: RoamStop[] | null) {
  const setRoamStops = useKeeperStore((state) => state.setRoamStops);
  const roamLeave = useKeeperStore((state) => state.roamLeave);
  const key = stops ? JSON.stringify(stops.map((stop) => [stop.anchor, stop.line, stop.sub])) : "";
  const latest = useRef(stops);
  latest.current = stops;
  useEffect(() => {
    setRoamStops(latest.current ?? []);
  }, [key, setRoamStops]);
  useEffect(
    () => () => {
      setRoamStops([]);
      roamLeave();
    },
    [roamLeave, setRoamStops],
  );
}

function RoamBubbleCard({
  bubble,
  pose,
  onDismiss,
}: {
  bubble: RoamBubble;
  pose: RoamPose;
  onDismiss: () => void;
}) {
  const swipe = useSwipeDismiss({ onDismiss });
  return (
    <div className="ew-roam-bubble ew-swipe-card" {...swipe.props}>
      <p className="ew-roam-doing">{VOICE.roamDoing[pose]}</p>
      <p className="ew-roam-line">{bubble.line}</p>
      {bubble.source ? <Provenance kind={bubble.source} /> : null}
      {bubble.sub ? <p className="ew-roam-sub">{bubble.sub}</p> : null}
      {bubble.actions.length > 0 ? (
        <div className="ew-roam-actions" data-no-swipe="true">
          {bubble.actions.map((action, index) =>
            action.href ? (
              <Link
                key={action.label}
                to={action.href}
                className="ew-roam-act"
                data-primary={index === 0 || undefined}
                onClick={action.onSelect}
              >
                {action.label}
              </Link>
            ) : (
              <button
                key={action.label}
                type="button"
                className="ew-roam-act"
                data-primary={index === 0 || undefined}
                onClick={action.onSelect}
              >
                {action.label}
              </button>
            ),
          )}
        </div>
      ) : null}
      <button
        type="button"
        className="ew-roam-x"
        aria-label={VOICE.roamDismiss}
        data-no-swipe="true"
        onClick={onDismiss}
      >
        ×
      </button>
    </div>
  );
}

/**
 * The keeper as a pet, on wider screens: he walks between anchors on the
 * page (a CSS transform transition, with a walk wiggle), faces the way he
 * walks, bobs at rest, hops when poked, and says a line in a bubble beside
 * him. On narrow or short screens he stays the edge-hugging float. He sits
 * under the header and the dock in the stack, so he can never cover transport.
 */
export function KeeperRoam({ view, askEnabled }: { view: KeeperView; askEnabled: boolean }) {
  const wide = useWide();
  const roam = useKeeperStore((state) => state.roam);
  const stops = useKeeperStore((state) => state.roamStops);
  const hushed = useKeeperStore((state) => state.hushed);
  const setHushed = useKeeperStore((state) => state.setHushed);
  const murmur = useKeeperStore((state) => state.murmur);
  const setMurmur = useKeeperStore((state) => state.setMurmur);
  const openSheet = useKeeperStore((state) => state.openSheet);
  const poke = useKeeperStore((state) => state.poke);
  const roamQuiet = useKeeperStore((state) => state.roamQuiet);
  const roamWander = useKeeperStore((state) => state.roamWander);
  const setRoamShown = useKeeperStore((state) => state.setRoamShown);
  const station = usePlayerStore((state) => state.nowPlaying);
  const hasDock = Boolean(station);
  const { pathname } = useLocation();
  const navigate = useNavigate();
  const [radialOpen, setRadialOpen] = useState(false);
  const bodyRef = useRef<HTMLButtonElement>(null);
  const [spot, setSpot] = useState<RoamSpot | null>(null);
  const [facing, setFacing] = useState<1 | -1>(1);
  const spotRef = useRef<RoamSpot | null>(null);
  const nodeRef = useRef<HTMLElement | null>(null);
  const bubbleNodeRef = useRef<HTMLDivElement | null>(null);
  const bubbleHeightRef = useRef(ROAM_BUBBLE_FALLBACK);
  const bubbleObserverRef = useRef<ResizeObserver | null>(null);

  const anchor = wide ? roam.anchor : null;

  /** Returns false when the anchor is not on the page (yet). */
  const measure = useCallback((): boolean => {
    if (!anchor) {
      setSpot(null);
      return true;
    }
    // One lookup per anchor; look again only if the node left the page.
    let node = nodeRef.current;
    if (!node || !node.isConnected || node.getAttribute(KEEPER_ANCHOR_ATTR) !== anchor) {
      node = findKeeperAnchor(anchor);
      nodeRef.current = node;
    }
    if (!node) {
      setSpot(null);
      return false;
    }
    const measuredBubble = bubbleNodeRef.current?.getBoundingClientRect().height ?? 0;
    if (measuredBubble > 0) bubbleHeightRef.current = measuredBubble;
    const next = roamSpot({
      anchor: toRect(node.getBoundingClientRect()),
      stage: measureStage(),
      viewport: measureViewport(),
      size: ROAM_SIZE,
      bubbleHeight: bubbleHeightRef.current,
      below: node.dataset.keeperBelow === "true" ? true : undefined,
    });
    const previous = spotRef.current;
    if (sameSpot(previous, next)) return true;
    if (previous) setFacing((current) => roamFacing(previous.x, next.x, current));
    spotRef.current = next;
    setSpot(next);
    return true;
  }, [anchor]);

  // Measure on a new anchor, then only when something moves: a resize, any
  // scroll, or the anchor (or the page) changing size. At most once a frame.
  // No poll: an anchor not mounted yet is looked for again a few times.
  useEffect(() => {
    nodeRef.current = null;
    if (!anchor) {
      measure();
      return;
    }
    let frame = 0;
    let retry = 0;
    let tries = 0;
    const attempt = () => {
      if (measure()) return observe();
      if (tries++ < 10) retry = window.setTimeout(attempt, 400);
    };
    const schedule = () => {
      if (frame) return;
      frame = window.requestAnimationFrame(() => {
        frame = 0;
        attempt();
      });
    };
    const resize = typeof ResizeObserver !== "undefined" ? new ResizeObserver(schedule) : null;
    let watched: HTMLElement | null = null;
    const observe = () => {
      if (!resize || watched === nodeRef.current) return;
      resize.disconnect();
      watched = nodeRef.current;
      if (watched) resize.observe(watched);
      // A card above growing moves the anchor without resizing it; its
      // column grows, so watch that too.
      if (watched?.parentElement) resize.observe(watched.parentElement);
      resize.observe(document.documentElement);
      const dock = document.querySelector(".rp-dock");
      if (dock) resize.observe(dock);
    };
    // First measure at once (no frame wait), so he is placed on the commit.
    attempt();
    window.addEventListener("resize", schedule);
    // Capture: the home and desk scroll inside their own columns, not the page.
    window.addEventListener("scroll", schedule, { capture: true, passive: true });
    return () => {
      window.cancelAnimationFrame(frame);
      window.clearTimeout(retry);
      resize?.disconnect();
      window.removeEventListener("resize", schedule);
      window.removeEventListener("scroll", schedule, { capture: true });
    };
  }, [anchor, hasDock, measure]);

  // The bubble's real height decides whether it can sit above him. The
  // callback ref measures it on mount and the observer catches a longer line,
  // a sub-line or actions appearing: re-place with the measured height, not a
  // guess.
  const attachBubble = useCallback(
    (node: HTMLDivElement | null) => {
      bubbleNodeRef.current = node;
      bubbleObserverRef.current?.disconnect();
      bubbleObserverRef.current = null;
      if (!node) return;
      const sync = () => {
        const height = node.getBoundingClientRect().height;
        if (height > 0 && Math.abs(height - bubbleHeightRef.current) > 0.5) {
          bubbleHeightRef.current = height;
          measure();
        }
      };
      sync();
      if (typeof ResizeObserver !== "undefined") {
        bubbleObserverRef.current = new ResizeObserver(sync);
        bubbleObserverRef.current.observe(node);
      }
    },
    [measure],
  );

  const shown = Boolean(anchor && spot);
  useEffect(() => {
    setRoamShown(shown);
  }, [setRoamShown, shown]);
  useEffect(() => () => setRoamShown(false), [setRoamShown]);

  // Dismiss the radial menu whenever he walks, opens his sheet, hides, or changes route.
  useEffect(() => {
    if (!shown || view.sheetOpen || roam.phase === "walking") {
      setRadialOpen(false);
    }
  }, [shown, view.sheetOpen, roam.phase, pathname]);

  // Wander when nothing is happening: not while the sheet is open, the tab
  // is hidden or he has been asked to keep quiet.
  useEffect(() => {
    if (!shown || stops.length === 0 || hushed || view.sheetOpen || radialOpen) return;
    const timer = window.setInterval(() => {
      if (document.hidden) return;
      const state = useKeeperStore.getState();
      if (state.murmur || !wanderDue(state.roam, Date.now())) return;
      roamWander(inViewNow);
    }, 1000);
    return () => window.clearInterval(timer);
  }, [hushed, radialOpen, roamWander, shown, stops.length, view.sheetOpen]);

  if (!shown || !spot) return null;

  const walking = roam.phase === "walking";
  // A murmur from the existing unasked-lines loop speaks through his bubble.
  const murmurBubble: RoamBubble | null =
    murmur && !roam.bubble && !walking
      ? {
          line: murmur.text,
          sub: murmur.topic,
          source: null,
          announce: false,
          actions: [
            {
              label: VOICE.roamMurmurMore,
              onSelect: () => openSheet({ line: { topic: murmur.topic, text: murmur.text } }),
            },
          ],
        }
      : null;
  // Hushed: he still walks and poses, but keeps his words to himself.
  const rawBubble = walking || hushed ? null : (roam.bubble ?? murmurBubble);
  const bubble = radialOpen ? null : rawBubble;
  const announce = Boolean(bubble?.announce);
  const pose: RoamPose = walking ? "travel" : murmurBubble ? "speaking" : roam.pose;

  const onPoke = () => {
    const lines = VOICE.roamPokes;
    poke({
      pose: "found",
      line: lines[roam.pokes % lines.length],
      actions:
        askEnabled && view.facts
          ? [{ label: VOICE.roamAskMe, onSelect: () => openSheet() }]
          : [],
    });
  };

  const radialDirection: RadialDirection = spot.flip
    ? spot.below || spot.bubbleBelow
      ? "left-down"
      : "left"
    : spot.below || spot.bubbleBelow
      ? "right-down"
      : "right";

  return createPortal(
    <div
      className="ew-roam"
      data-walking={walking || undefined}
      data-hop={roam.hopping || undefined}
      data-flip={spot.flip || undefined}
      data-below={spot.below || undefined}
      data-bubble-below={spot.bubbleBelow || undefined}
      data-away={view.sheetOpen || undefined}
      data-hushed={hushed || undefined}
      data-radial={radialOpen || undefined}
      data-pose={pose}
      style={{ transform: `translate(${spot.x}px, ${spot.y}px)` }}
    >
      <div ref={attachBubble} className="ew-roam-say" role={announce ? "status" : undefined} aria-live={announce ? "polite" : "off"}>
        {bubble ? (
          <RoamBubbleCard
            key={bubble.line}
            bubble={bubble}
            pose={pose}
            onDismiss={() => (murmurBubble ? setMurmur(null) : roamQuiet())}
          />
        ) : null}
      </div>
      <button
        ref={bodyRef}
        type="button"
        className="ew-roam-body"
        aria-label={VOICE.roamPoke}
        aria-haspopup="menu"
        aria-expanded={radialOpen}
        onClick={() => setRadialOpen((was) => !was)}
      >
        <img
          key={pose}
          className="ew-roam-sprite"
          src={roamSpriteUrl(pose)}
          alt=""
          width={ROAM_SIZE}
          height={ROAM_SIZE}
          draggable={false}
          style={{ transform: `scaleX(${facing})` }}
        />
        {hushed ? (
          <span className="ew-keeper-hush-badge" aria-hidden="true">
            <KeeperQuietGlyph hushed size={11} />
          </span>
        ) : null}
      </button>
      <KeeperRadialMenu
        open={radialOpen}
        direction={radialDirection}
        hushed={hushed}
        canAsk={Boolean(view.facts)}
        canTicket={Boolean(station)}
        canDesk={pathname !== "/listen"}
        canPoke
        onToggleHush={() => {
          if (hushed) {
            setHushed(false);
            setRadialOpen(false);
            onPoke();
          } else {
            setHushed(true);
            roamQuiet();
            setRadialOpen(false);
          }
        }}
        onAsk={() => {
          setRadialOpen(false);
          openSheet();
        }}
        onTicket={() => {
          setRadialOpen(false);
          if (station) void shareStation(station, ticketLocalHour(station)?.clock);
        }}
        onDesk={() => {
          setRadialOpen(false);
          navigate("/listen");
        }}
        onPoke={() => {
          setRadialOpen(false);
          onPoke();
        }}
        onClose={() => setRadialOpen(false)}
        triggerRef={bodyRef}
      />
      <span className="ew-roam-shadow" aria-hidden="true" />
    </div>,
    document.body,
  );
}
