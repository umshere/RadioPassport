import { useEffect, useRef } from "react";
import { PlayGlyph } from "~/components/PlayGlyph";
import { useBlocker } from "@remix-run/react";
import { tidyStationName } from "~/components/keeper/keeperFacts";
import { VOICE } from "~/components/keeper/keeperVoice";
import { languageLabel, type JourneyChoice, type Proposal } from "~/services/keeper/journeyClient";
import type { RecoveryChoice } from "~/state/detourStore";
import type { Station } from "~/types/radio";
import { countryLocalDate } from "~/utils/countryClock";
import { formatClock } from "~/utils/localTime";

const words = VOICE.journey;

export type TicketTransport =
  | { state: "idle"; onSwitch: (target: Station, intent?: JourneyChoice) => void }
  | {
      state: "connecting" | "returning" | "away" | "failed" | "returnFailed";
      origin: Station;
      target: Station;
      intent: JourneyChoice;
      onReturn: () => void;
      onRetry: () => void;
      /** Set when a substitute is actually on the dial. The ticket does not call that success. */
      actual?: Station | null;
      /** Last station whose audio we are willing to show while a tune is still unresolved. */
      audible?: Station;
      alternate?: RecoveryChoice | null;
      onAlternate?: (station: Station) => void;
    };

export function ticketPlace(station: Station) {
  return station.city?.trim() || station.country.trim();
}

// Keep the full dial name on the route, shorten only the spoken action.
function actionName(station: Station) {
  const name = tidyStationName(station.name);
  return name.replace(/\s+\d{2,3}(?:\.\d+)?\s+FM$/i, "") || name;
}

export function ticketLocalDate(station: Station, now: Date) {
  const { latitude, longitude } = station;
  const reliable = latitude != null && longitude != null && Math.abs(latitude) <= 90 && Math.abs(longitude) <= 180;
  return reliable ? countryLocalDate(station.countryCode, now) : null;
}

function TicketStop({ station, now }: { station: Station; now: Date }) {
  const local = ticketLocalDate(station, now);
  const place = ticketPlace(station);
  return (
    <div>
      <b>{place}</b>
      <small>{[place !== station.country && station.country, local && formatClock(local)].filter(Boolean).join(" · ")}</small>
      <span>{tidyStationName(station.name)}</span>
    </div>
  );
}

export function TicketPaper({ proposal, now, onSwitch, onStay }: {
  proposal: Proposal;
  now: Date;
  onSwitch: (target: Station) => void;
  onStay: () => void;
}) {
  const { origin, target } = proposal;
  const sent = useRef(false);
  const from = ticketPlace(origin);
  const name = actionName(target);
  return (
    <>
      <h3 className="ew-journey-label">{words.ticketEyebrow}</h3>
      <div className="ew-journey-route">
        <TicketStop station={origin} now={now} />
        <i aria-hidden="true">→</i>
        <TicketStop station={target} now={now} />
      </div>
      <p>{proposal.intent === "language_abroad"
        ? words.reasonLanguage(name, ticketPlace(target), languageLabel(proposal.language)!, from)
        : words.reasonCityMusic(name, from)}</p>
      <button type="button" className="ew-journey-switch" onClick={() => {
        if (sent.current) return;
        sent.current = true;
        onSwitch(target);
      }}>
        <PlayGlyph />{words.switch(name)}
      </button>
      <button type="button" onClick={onStay}>{words.stay(from)}</button>
    </>
  );
}

/** Inline, non-modal. The dock stays reachable, including by keyboard. */
export function TicketPanel({ children, onStay, paper = false }: {
  children: React.ReactNode;
  onStay: () => void;
  paper?: boolean;
}) {
  const ref = useRef<HTMLElement>(null);
  const blocker = useBlocker(({ historyAction }) => historyAction === "POP");
  useEffect(() => {
    if (blocker.state === "blocked") {
      blocker.reset();
      onStay();
    }
  }, [blocker, onStay]);
  useEffect(() => {
    ref.current?.focus({ preventScroll: true });
    ref.current?.scrollIntoView({ block: "nearest" });
  }, []);
  return (
    <section className={paper ? "ew-journey is-paper" : "ew-journey"}
      aria-label={paper ? words.ticketEyebrow : VOICE.notebook} ref={ref} tabIndex={-1}>
      {children}
    </section>
  );
}

export function TicketStatus({ transport }: { transport: Exclude<TicketTransport, { state: "idle" }> }) {
  const { state, target, origin, intent, onReturn, onRetry, actual, alternate, onAlternate } = transport;
  const name = actionName(target);
  if (state === "connecting" || state === "returning") {
    const pending = state === "returning" ? origin : target;
    return <div className="ew-journey" role="status"><button type="button" disabled>{words.connecting(actionName(pending))}</button></div>;
  }
  const here = actual ?? target;
  const tone = state === "returnFailed" ? "failed" : state;
  return (
    <aside className={`ew-journey is-${tone}`} aria-live="polite">
      <p>{state === "returnFailed" ? words.originDown(actionName(origin), actionName(here)) :
        state === "failed" ? words.failed(name) :
        intent === "language_abroad" ? words.awayLanguage : words.awayCity}</p>
      {state === "failed" && actual && actual.uuid !== target.uuid ? <p>{tidyStationName(actual.name)}</p> : null}
      {state === "failed" ? <button type="button" onClick={onRetry}>{words.retry(name)}</button> : null}
      {alternate ? (
        <button type="button" onClick={() => onAlternate?.(alternate.station)}>
          {tidyStationName(alternate.station.name)}
          <small>{VOICE.similarLanguage(alternate.language)}</small>
        </button>
      ) : null}
      <button type="button" onClick={onReturn}><span aria-hidden="true">↩ </span>{words.returnAction(actionName(origin))}</button>
    </aside>
  );
}
