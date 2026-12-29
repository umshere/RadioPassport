import { useCallback, useEffect, useMemo, useRef } from "react";
import { useKeeperStore } from "~/state/keeperStore";
import { useKeeperRoamStops, findKeeperAnchor } from "~/components/keeper/KeeperRoam";
import type { RoamAction, RoamBubble, RoamStop } from "~/components/keeper/keeperRoamModel";
import { takeKeeperWelcome } from "~/components/keeper/keeperWelcome";
import { VOICE } from "~/components/keeper/keeperVoice";
import { pickLine, type TourStop } from "~/components/home/homeShelves";
import type { Station } from "~/types/radio";
import type { SolarHour } from "~/utils/localTime";
import { isReducedMotion } from "~/state/motionStore";

export const GUIDE_LANDING = "landing";
export const GUIDE_SEEK = "seek";
export const GUIDE_BOARD = "board";

function reducedMotion(): boolean {
  return isReducedMotion();
}

/** Bring a card into view in its row and its column, without a jump if it is already there. */
function bringIntoView(anchor: string) {
  if (typeof window === "undefined") return;
  window.requestAnimationFrame(() => {
    const node = findKeeperAnchor(anchor);
    node?.scrollIntoView({ behavior: reducedMotion() ? "auto" : "smooth", block: "center", inline: "center" });
  });
}

/** True when the Keeper bubble is still offering to land or board a station. */
export function isStaleGuidePrompt(bubble: RoamBubble | null | undefined): boolean {
  if (!bubble || bubble.actions.length === 0) return false;
  return bubble.actions.some(
    (action) => action.label === VOICE.guideLand || action.label === VOICE.guideBoardIt,
  );
}

/**
 * The keeper as the home's guide (the roaming figure, wider screens). He
 * greets on the landing band with "Show me around" and "Land here"; the tour
 * walks shelf by shelf and points at one pick per shelf, with "Board it" and
 * "Next shelf"; an hour gate sends him to the hour shelf's pick; a typed
 * search sends him to the search box; idle, he wanders between the picks.
 * Every word comes from the data: place, local clock, the station's own label.
 * Below 960px the store still takes the calls, but no figure walks.
 */
export function useHomeGuide({
  stops,
  hourShelfId,
  hour,
  seeking,
  query,
  greetWord,
  canLand,
  playing = false,
  playingUuid = null,
  onLand,
  onBoard,
}: {
  stops: TourStop[];
  hourShelfId: string | null;
  hour: SolarHour | null;
  seeking: boolean;
  query: string;
  /** The listener's own hour word ("evening"), once known. */
  greetWord: string | null;
  canLand: boolean;
  playing?: boolean;
  playingUuid?: string | null;
  onLand: () => void;
  onBoard: (station: Station) => void;
}) {
  const goTo = useKeeperStore((state) => state.goTo);
  const roamSay = useKeeperStore((state) => state.roamSay);
  const latest = useRef({ stops, onLand, onBoard, canLand, greetWord });
  latest.current = { stops, onLand, onBoard, canLand, greetWord };

  const visit = useCallback(
    (index: number) => {
      const all = latest.current.stops;
      if (index >= all.length) {
        goTo(GUIDE_BOARD, {
          pose: "speaking",
          line: VOICE.guideTourDone,
          actions: [{ label: VOICE.guideFirstShelf, onSelect: () => visit(0) }],
        });
        bringIntoView(GUIDE_BOARD);
        return;
      }
      const stop = all[index]!;
      const words = pickLine(stop.card, { saved: stop.saved });
      bringIntoView(stop.anchor);
      goTo(stop.anchor, {
        pose: "found",
        line: words.line,
        sub: words.sub,
        actions: [
          {
            label: VOICE.guideBoardIt,
            onSelect: () => {
              roamSay({ pose: "listening" });
              latest.current.onBoard(stop.card.station);
            },
          },
          { label: VOICE.guideNextShelf, onSelect: () => visit(index + 1) },
        ],
      });
    },
    [goTo, roamSay],
  );

  const greet = useCallback(
    (instant = false) => {
      const { canLand: land, greetWord: word } = latest.current;
      const actions: RoamAction[] = [{ label: VOICE.guideShowAround, onSelect: () => visit(0) }];
      if (land) {
        actions.push({
          label: VOICE.guideLand,
          onSelect: () => {
            roamSay({ pose: "listening" });
            latest.current.onLand();
          },
        });
      }
      // The hello leads his first greeting after landing, and only that one.
      const welcome = takeKeeperWelcome("roam");
      const line = welcome ? `${VOICE.guideHello(welcome)} ${VOICE.guideGreet(word)}` : VOICE.guideGreet(word);
      goTo(GUIDE_LANDING, { pose: "speaking", line, actions, instant });
    },
    [goTo, roamSay, visit],
  );

  // He greets once the page is up.
  useEffect(() => {
    greet(true);
  }, [greet]);

  // Once playback starts from anywhere on Home (hero button, row, card, or
  // the bubble itself), drop any stale "Land here" / "Board it" prompt and
  // switch him to listening.
  useEffect(() => {
    if (!playing) return;
    if (isStaleGuidePrompt(useKeeperStore.getState().roam.bubble)) {
      roamSay({ pose: "listening" });
    }
  }, [playing, playingUuid, roamSay]);

  useEffect(() => {
    const start = () => {
      try { window.sessionStorage.removeItem("elsewhere-start-tour"); } catch { /* tour can still start for this visit */ }
      visit(0);
    };
    try {
      if (window.sessionStorage.getItem("elsewhere-start-tour") === "1") start();
    } catch { /* no queued tour */ }
    window.addEventListener("elsewhere:show-tour", start);
    return () => window.removeEventListener("elsewhere:show-tour", start);
  }, [visit]);

  // An hour gate sends him to that shelf's pick (and the shelf into view).
  const hourIndex = hourShelfId ? stops.findIndex((stop) => stop.shelfId === hourShelfId) : -1;
  const hourAnchor = hourIndex >= 0 ? stops[hourIndex]!.anchor : null;
  const lastHour = useRef<SolarHour | null>(hour);
  useEffect(() => {
    if (hour === lastHour.current) return;
    lastHour.current = hour;
    if (hour && hourIndex >= 0) visit(hourIndex);
    else if (!hour) greet();
    // hourAnchor: a new pick for the same hour is the same visit.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [hour, hourAnchor]);

  // Typing a search sends him to the search box, looking.
  const wasSeeking = useRef(seeking);
  useEffect(() => {
    if (seeking && !wasSeeking.current) {
      goTo(GUIDE_SEEK, { pose: "searching", line: VOICE.guideSearch(query.trim()) });
    } else if (!seeking && wasSeeking.current) {
      greet();
    }
    wasSeeking.current = seeking;
    // The query is read at the moment the search starts.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [seeking, goTo, greet]);

  // Idle, he wanders between the picks (scenery: no buttons, not read out).
  const wander = useMemo<RoamStop[] | null>(() => {
    if (seeking) return null;
    return stops.map((stop) => {
      const words = pickLine(stop.card, { saved: stop.saved });
      return { anchor: stop.anchor, pose: "found", line: words.line, sub: words.sub };
    });
  }, [seeking, stops]);
  useKeeperRoamStops(wander);

  return { startTour: () => visit(0), greet };
}
