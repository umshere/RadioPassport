import { Link, useRouteLoaderData } from "@remix-run/react";
import { useCallback, useEffect, useRef, useState } from "react";
import { useIsomorphicLayoutEffect } from "~/hooks/useIsomorphicLayoutEffect";
import { snapRest } from "./sheetSnap";
import { shortCountry } from "~/components/radio-passport/StationRow";
import { KeeperQuietGlyph } from "~/components/settings/SettingsIcons";
import { useKeeperStore } from "~/state/keeperStore";
import { usePlayerStore } from "~/state/playerStore";
import { Keeper } from "./Keeper";
import { KeeperCounter } from "./KeeperCounter";
import { readKeeperFact } from "./keeperFactClient";
import { planMurmurs } from "./keeperMurmur";
import { VOICE } from "./keeperVoice";
import type { KeeperFacts } from "./keeperFacts";
import { skyHour } from "~/components/desk/deskModel";
import type { KeeperView } from "./useKeeper";
import { useOpenDesk } from "~/hooks/useOpenDesk";

/** Root loader data: the one public flag the keeper reads. */
export function useKeeperAskEnabled(): boolean {
  const data = useRouteLoaderData("root") as { keeperAskEnabled?: boolean } | undefined;
  return Boolean(data?.keeperAskEnabled);
}

const FOCUSABLE =
  'button:not([disabled]), input:not([disabled]), a[href], [tabindex]:not([tabindex="-1"])';

/** Where the dock (or band) begins, as px from the viewport bottom. */
function dockFloor(): number {
  const dock = document.querySelector<HTMLElement>(".rp-dock");
  if (!dock) return 0;
  return Math.max(0, window.innerHeight - dock.getBoundingClientRect().top);
}

/**
 * The keeper's counter: a bottom sheet over the page on the phone that stops
 * at the top of the dock (the transport stays in reach), a quiet side panel on
 * desktop. It is as tall as what he is saying; drag the header up for all the
 * room, down to put it away. Dialog semantics: focus moves in and is trapped,
 * Esc closes, focus returns to the keeper.
 */
export function KeeperSheet({ view }: { view: KeeperView & { facts: KeeperFacts } }) {
  const openDesk = useOpenDesk();
  const { facts } = view;
  const askEnabled = useKeeperAskEnabled();
  const closeSheet = useKeeperStore((state) => state.closeSheet);
  const hushed = useKeeperStore((state) => state.hushed);
  const setHushed = useKeeperStore((state) => state.setHushed);
  const factLog = useKeeperStore((state) => state.factLog);
  const nowStation = usePlayerStore((state) => state.nowPlaying);
  const stationId = nowStation?.uuid ?? null;
  const hasDock = Boolean(nowStation);
  const entries = stationId && factLog.stationId === stationId ? factLog.entries : [];
  const sheetRef = useRef<HTMLElement>(null);
  const [floor, setFloor] = useState(0);
  const [rest, setRest] = useState<"open" | "tall">("open");
  const [typing, setTyping] = useState(false);
  const [dragY, setDragY] = useState<number | null>(null);
  const drag = useRef<{ startY: number; startT: number; moved: boolean } | null>(null);
  const paused = view.hasStation && !view.present;
  const trackLabel = facts.track?.title || facts.track?.artist || null;

  // The sheet stands on the dock, never over it; also track visualViewport for keyboards.
  useIsomorphicLayoutEffect(() => {
    const update = () => setFloor(dockFloor());
    update();
    window.addEventListener("resize", update);
    window.visualViewport?.addEventListener("resize", update);
    const dock = document.querySelector(".rp-dock");
    const resize = dock && typeof ResizeObserver !== "undefined" ? new ResizeObserver(update) : null;
    if (dock) resize?.observe(dock);
    return () => {
      window.removeEventListener("resize", update);
      window.visualViewport?.removeEventListener("resize", update);
      resize?.disconnect();
    };
  }, [hasDock]);

  // Opened with nothing read yet? Read up on the place and the country now,
  // so the topic moves have something to say at once.
  useEffect(() => {
    if (!askEnabled || !stationId) return;
    const held = useKeeperStore.getState().factLog;
    if (held.stationId === stationId && held.entries.length >= 2) return;
    for (const step of planMurmurs(facts)) {
      if (step.type === "fact") void readKeeperFact(stationId, step.kind, step.name);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [askEnabled, stationId]);

  const close = useCallback(() => {
    closeSheet();
  }, [closeSheet]);

  // Focus in, trap, Esc, focus back to the keeper.
  useEffect(() => {
    const sheet = sheetRef.current;
    if (!sheet) return;
    const previous = document.activeElement as HTMLElement | null;
    const first =
      // Not the input: focusing a text field would raise the phone keyboard
      // the moment the sheet opens.
      sheet.querySelector<HTMLElement>(".ew-keeper-close") ?? sheet.querySelector<HTMLElement>(FOCUSABLE);
    first?.focus({ preventScroll: true });
    const onKey = (event: KeyboardEvent) => {
      if (event.key === "Escape") {
        event.preventDefault();
        close();
        return;
      }
      if (event.key !== "Tab") return;
      const items = Array.from(sheet.querySelectorAll<HTMLElement>(FOCUSABLE)).filter(
        (node) => node.offsetParent !== null,
      );
      const head = items[0];
      const tail = items[items.length - 1];
      if (!head || !tail) return;
      const active = document.activeElement;
      if (event.shiftKey && (active === head || !sheet.contains(active))) {
        event.preventDefault();
        tail.focus();
      } else if (!event.shiftKey && (active === tail || !sheet.contains(active))) {
        event.preventDefault();
        head.focus();
      }
    };
    document.addEventListener("keydown", onKey);
    return () => {
      document.removeEventListener("keydown", onKey);
      window.requestAnimationFrame(() => {
        // Only a real close hands focus back (a dev StrictMode re-run of
        // this effect must not pull focus out of an open sheet).
        if (useKeeperStore.getState().sheetOpen) return;
        const keeper = document.querySelector<HTMLElement>(".ew-keeper-float button");
        (keeper ?? previous)?.focus?.({ preventScroll: true });
      });
    };
  }, [close]);

  // One quiet line under the name: where the station is and its hour, never the headline.
  const place = facts.city || shortCountry(facts.station.country);
  const when = paused ? VOICE.headerPaused : facts.hour ? facts.hour.clock : VOICE.hourUnknownShort;
  const where = [place, when].filter(Boolean).join(" · ");
  const title = `${VOICE.keeperTitle} · ${where}`;

  return (
    <div className="ew-keeper-layer" style={{ ["--keeper-floor" as string]: `${floor}px` }}>
      <div className="ew-keeper-scrim" aria-hidden="true" onClick={close} />
      <section
        ref={sheetRef}
        className="ew-keeper-sheet"
        role="dialog"
        aria-modal="true"
        aria-labelledby="ew-keeper-title"
        aria-describedby="ew-keeper-line"
        data-state={view.state}
        data-rest={rest}
        data-typing={typing ? "true" : undefined}
        style={
          dragY !== null
            ? { transform: `translateY(${dragY}px)`, transition: "none", animation: "none" }
            : undefined
        }
        // A field in focus means a keyboard: give the counter all the room.
        onFocus={(event) => {
          if (event.target instanceof HTMLInputElement) {
            setRest("tall");
            setTyping(true);
          }
        }}
        onBlur={(event) => {
          if (event.target instanceof HTMLInputElement) setTyping(false);
        }}
      >
        <header
          className="ew-keeper-top"
          data-hour={skyHour(facts.hour?.solar)}
          onPointerDown={(event) => {
            if ((event.target as HTMLElement).closest("a, button, input")) return;
            event.currentTarget.setPointerCapture(event.pointerId);
            drag.current = { startY: event.clientY, startT: performance.now(), moved: false };
          }}
          onPointerMove={(event) => {
            const start = drag.current;
            if (!start) return;
            const travel = event.clientY - start.startY;
            if (Math.abs(travel) > 4) start.moved = true;
            setDragY(Math.max(0, travel));
          }}
          onPointerUp={(event) => {
            const start = drag.current;
            drag.current = null;
            setDragY(null);
            if (!start?.moved) return;
            const travel = event.clientY - start.startY;
            const velocity = travel / Math.max(1, performance.now() - start.startT);
            const next = snapRest(travel, velocity, rest);
            if (next === "closed") close();
            else setRest(next);
          }}
          onPointerCancel={() => {
            drag.current = null;
            setDragY(null);
          }}
        >
          <i className="ew-keeper-grip-bar" aria-hidden="true" />
          <span className="ew-keeper-badge" aria-hidden="true">
            <Keeper state={view.state} mood={view.mood} size="sheet" />
          </span>
          <h2 id="ew-keeper-title" className="ew-keeper-eyebrow">
            <span className="sr-only">{title}</span>
            <span className="ew-keeper-name" aria-hidden="true">{VOICE.keeperTitle}</span>
            {where ? (
              <span className="ew-keeper-where" aria-hidden="true">
                <i
                  className="ew-keeper-dot"
                  data-live={!paused && !hushed ? "true" : undefined}
                  data-hushed={hushed ? "true" : undefined}
                />
                <span>{where}</span>
              </span>
            ) : null}
          </h2>
          <div className="ew-keeper-actions">
            {/* SPA link: the audio bridge in root keeps playing. */}
            <Link to="/listen" className="ew-keeper-door" onClick={(event) => {
              close();
              openDesk(event);
            }}>
              {VOICE.deskDoor}
            </Link>
            <button
              type="button"
              className="ew-keeper-expand"
              aria-label={rest === "tall" ? VOICE.sheetCompactAria : VOICE.sheetExpandAria}
              aria-pressed={rest === "tall"}
              onClick={() => setRest((prev) => (prev === "tall" ? "open" : "tall"))}
            >
              {rest === "tall" ? (
                <svg width={14} height={14} viewBox="0 0 16 16" fill="none" aria-hidden="true">
                  <path d="M5 10.5L8 13.5L11 10.5M5 5.5L8 2.5L11 5.5" stroke="currentColor" strokeWidth="1.4" strokeLinecap="square" />
                </svg>
              ) : (
                <svg width={14} height={14} viewBox="0 0 16 16" fill="none" aria-hidden="true">
                  <path d="M5 5.5L8 2.5L11 5.5M5 10.5L8 13.5L11 10.5" stroke="currentColor" strokeWidth="1.4" strokeLinecap="square" />
                </svg>
              )}
            </button>
            <button type="button" className="ew-keeper-close" aria-label="Close" onClick={close}>
              <span aria-hidden="true">×</span>
            </button>
          </div>
        </header>
        <div className="ew-keeper-context">
          <div className="ew-keeper-context-station">
            <i className="ew-keeper-context-pip" data-live={!paused ? "true" : undefined} aria-hidden="true" />
            <span className="ew-keeper-context-name">{facts.station.name}</span>
            {trackLabel ? (
              <span className="ew-keeper-context-track">· {trackLabel}</span>
            ) : null}
          </div>
          <button
            type="button"
            className="ew-keeper-quiet-toggle"
            aria-label={VOICE.quietToggleAria}
            aria-pressed={hushed}
            onClick={() => setHushed(!hushed)}
          >
            <KeeperQuietGlyph hushed={hushed} size={13} />
            <span>{hushed ? VOICE.quietLabel : VOICE.activeLabel}</span>
          </button>
        </div>
        <KeeperCounter
          facts={facts}
          askEnabled={askEnabled}
          surface="sheet"
          plate={view.plate}
          paused={paused}
          entries={entries}
          onLeave={close}
          idPrefix="ew-keeper"
        />
      </section>
    </div>
  );
}
