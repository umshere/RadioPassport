import { useCallback, useEffect, useRef, useState } from "react";
import { useIsomorphicLayoutEffect } from "~/hooks/useIsomorphicLayoutEffect";
import { tidyStationName } from "~/components/keeper/keeperFacts";
import { VOICE } from "~/components/keeper/keeperVoice";
import { bindPilotMinute, bindPilotOffer, notePilotTune } from "~/utils/pilotMeasure";
import type { PilotVariant } from "~/utils/pilot";
import { canInvite, matchesStationAudio } from "./ticketInvitation";
import {
  interpretDeskListening, journeyLanguages, journeyPlayable, languageLabel, requestJourney,
  type JourneyInput, type JourneyResult, type Proposal,
} from "~/services/keeper/journeyClient";
import { useCastStore } from "~/state/castStore";
import { useKeeperStore } from "~/state/keeperStore";
import { usePlayerStore } from "~/state/playerStore";
import { isStationTemporarilyUnavailable, useStationAvailabilityStore } from "~/state/stationAvailabilityStore";
import type { Station } from "~/types/radio";
import { CURATED_STATIONS } from "~/utils/curatedStations";
import { TicketPanel, TicketPaper, TicketStatus, ticketPlace, type TicketTransport } from "./DeskTicket";

const words = VOICE.journey;
type TicketView =
  | { kind: "offer" | "held" | "preview"; proposal: Proposal; fromOffer: boolean; note?: string }
  | { kind: "pending" }
  | { kind: "answer"; result: Extract<JourneyResult, { status: "clarify" | "no_match" }>; input?: JourneyInput };

export type DeskJourneyAsk = {
  question: (text: string, trigger: HTMLElement, passThrough: () => void) => boolean;
  cancel: () => void;
};

function compatible(target: Station) {
  const failure = useStationAvailabilityStore.getState().failuresById[target.uuid];
  const cast = useCastStore.getState().status;
  return !isStationTemporarilyUnavailable(failure) && cast !== "connecting" &&
    journeyPlayable(target, usePlayerStore.getState().audioElement, cast === "connected");
}

function attentionFree(carSurface: boolean) {
  const keeper = useKeeperStore.getState();
  return canInvite({
    quiet: keeper.hushed,
    sheet: keeper.sheetOpen || Boolean(document.querySelector('[role="dialog"], dialog[open]')),
    typing: keeper.typing || Boolean(document.activeElement?.matches(
      'input, textarea, select, [contenteditable="true"], [data-qa="desk-recommendation"] *',
    )),
    visible: document.visibilityState === "visible",
    carSurface,
  });
}

/** The Desk owns a single invitation budget across station changes and resizes. */
export function useDeskTicket(
  enabled: boolean, station: Station | null, now: Date, transport: TicketTransport, carSurface = false,
) {
  const audio = usePlayerStore((s) => s.audioElement);
  const quiet = useKeeperStore((s) => s.hushed);
  const playing = usePlayerStore((s) => s.isPlaying);
  const cast = useCastStore((s) => s.status);
  const origin = enabled && transport.state === "idle" && station &&
    CURATED_STATIONS.some((item) => item.uuid === station.uuid) ? station : null;
  const [view, setView] = useState<TicketView | null>(null);
  const [arm, setArm] = useState<PilotVariant | null>(null);
  const armRef = useRef<PilotVariant | null>(null);
  const offerRef = useCallback((node: HTMLDivElement | null) => {
    if (armRef.current === "treatment") bindPilotOffer(node);
  }, []);
  const attempted = useRef(false);
  const entered = useRef(false);
  const generation = useRef(0);
  const trigger = useRef<HTMLElement | null>(null);
  const showButton = useRef<HTMLButtonElement>(null);
  const chips = useRef<HTMLDivElement>(null);
  const cancel = useCallback(() => {
    generation.current++;
    setView(null);
  }, []);

  useIsomorphicLayoutEffect(() => {
    cancel();
    return () => { generation.current++; };
  }, [origin?.uuid, quiet, cast, cancel]);

  const request = useCallback(async (
    source: Station, input: JourneyInput, invoker: HTMLElement | null, passThrough?: () => void,
  ) => {
    const automatic = !invoker;
    const mine = ++generation.current;
    const current = () => generation.current === mine &&
      usePlayerStore.getState().nowPlaying?.uuid === source.uuid;
    attempted.current = true;
    if (invoker) {
      trigger.current = invoker;
      setView({ kind: "pending" });
    }
    const result = await requestJourney(source, input, { compatible, current });
    if (!current()) return;
    if (automatic && !attentionFree(carSurface)) return;
    if (result?.status === "proposal") {
      setView({ kind: automatic ? "offer" : "preview", proposal: result, fromOffer: automatic });
    } else if (!automatic) {
      if (result?.status === "clarify" || result?.status === "no_match") {
        setView({ kind: "answer", result, input });
      } else {
        setView(null);
        if (result?.status === "pass_through") passThrough?.();
      }
    }
  }, [carSurface]);

  useEffect(() => {
    if (!origin || !audio || attempted.current || cast === "connected" || cast === "connecting") return;
    const languages = journeyLanguages(origin);
    const choice: JourneyInput | null = languages.length === 1
      ? { choice: "language_abroad", language: languages[0] }
      : origin.city ? { choice: "city_music" } : null;
    if (!choice) return;
    let offerGeneration = -1;
    const retire = () => {
      // A manual preview owns a newer generation and survives pause or focus changes.
      if (generation.current === offerGeneration) cancel();
    };
    const check = () => {
      if (generation.current === offerGeneration && !attentionFree(carSurface)) retire();
    };
    const stopWatching = bindPilotMinute(audio, !entered.current, () => {
      const player = usePlayerStore.getState();
      return player.isPlaying && player.nowPlaying?.uuid === origin.uuid && matchesStationAudio(audio, origin);
    }, () => !attempted.current && attentionFree(carSurface), () => {
      void request(origin, choice, null);
      offerGeneration = generation.current;
    }, (next) => {
      if (armRef.current === next) return;
      armRef.current = next;
      setArm(next);
    });
    entered.current = true;
    document.addEventListener("focusin", check);
    document.addEventListener("visibilitychange", check);
    const observer = new MutationObserver(check);
    observer.observe(document.body, { childList: true, subtree: true });
    return () => {
      retire();
      observer.disconnect();
      document.removeEventListener("focusin", check);
      document.removeEventListener("visibilitychange", check);
      stopWatching();
    };
  }, [origin, audio, carSurface, cast, request, cancel]);

  useIsomorphicLayoutEffect(() => {
    if (view?.kind === "offer" && (carSurface || !compatible(view.proposal.target))) cancel();
  }, [view, carSurface, cancel]);

  const close = useCallback(() => {
    const restoreOffer = view?.kind === "preview" && view.fromOffer;
    const invoker = trigger.current;
    const mine = ++generation.current;
    setView(restoreOffer ? { ...view, kind: "held" } : null);
    window.requestAnimationFrame(() => {
      if (generation.current !== mine) return;
      const control = restoreOffer ? showButton.current : invoker;
      control?.focus({ preventScroll: true });
      control?.scrollIntoView({ block: "nearest" });
    });
  }, [view]);

  useEffect(() => {
    if (!view) return;
    const key = (event: KeyboardEvent) => {
      if (event.key !== "Escape" || event.defaultPrevented || document.querySelector('[aria-modal="true"]')) return;
      if (view.kind === "offer" || view.kind === "held") {
        cancel();
        window.requestAnimationFrame(() => chips.current?.querySelector("button")?.focus({ preventScroll: true }));
      } else close();
    };
    window.addEventListener("keydown", key);
    return () => window.removeEventListener("keydown", key);
  }, [view, close, cancel]);

  const ask: DeskJourneyAsk | undefined = origin || transport.state !== "idle" ? {
    cancel,
    question(text, invoker, passThrough) {
      cancel();
      const { intent } = interpretDeskListening(text, station ? journeyLanguages(station) : []);
      if (intent === "return" && transport.state !== "idle" && transport.state !== "connecting" && transport.state !== "returning") {
        transport.onReturn();
        return true;
      }
      if (!origin || (intent !== "language_abroad" && intent !== "city_music")) return false;
      void request(origin, { question: text }, invoker, passThrough);
      return true;
    },
  } : undefined;

  if (transport.state !== "idle") {
    const status = <TicketStatus transport={transport} />;
    const pending = transport.state === "connecting" || transport.state === "returning";
    return { ask, arm, slot: pending ? status : false, bar: pending ? null : status };
  }
  if (!origin) return { arm };
  const controls = (
    <div className="ew-journey-choices" ref={chips}>
      {journeyLanguages(origin).map((language) => (
        <button key={language} type="button"
          onClick={(event) => void request(origin, { choice: "language_abroad", language }, event.currentTarget)}>
          {words.chipLanguage(languageLabel(language)!)}
        </button>
      ))}
      {origin.city && <button type="button"
        onClick={(event) => void request(origin, { choice: "city_music" }, event.currentTarget)}>
        {words.chipCity(origin.city)}
      </button>}
    </div>
  );
  let slot;
  if (view?.kind === "pending") {
    slot = <div className="ew-journey" role="status">{VOICE.askingNow}</div>;
  } else if (view?.kind === "answer") {
    const { result, input } = view;
    slot = (
      <TicketPanel onStay={close}>
        <small className="ew-journey-label">{VOICE.notebook}</small>
        {result.status === "clarify" ? <>
          <p>{words.clarify}</p>
          {result.options.map((language) => (
            <button type="button" key={language} onClick={() =>
              void request(origin, input && "question" in input
                ? { question: input.question, language }
                : { choice: "language_abroad", language }, trigger.current)}>
              {languageLabel(language)}
            </button>
          ))}
        </> : <p>{result.intent === "city_music" && origin.city ? words.noMatchCity(origin.city) :
          result.language ? words.noMatchLanguage(languageLabel(result.language)!, origin.country) : VOICE.similarNone}</p>}
        <button type="button" onClick={close}>{words.stay(ticketPlace(origin))}</button>
      </TicketPanel>
    );
  } else if (view && view.proposal.origin.uuid === origin.uuid) {
    const { proposal } = view;
    // The ticket named this station, so say what is wrong with it; "no station" would be untrue.
    const unavailable = () => setView({ ...view, kind: "preview", note: useCastStore.getState().status === "connected"
      ? words.castUnsupported : words.failed(tidyStationName(proposal.target.name)) });
    slot = (
      <>
        {view.fromOffer && (
          <div className="ew-journey is-offer" hidden={view.kind === "preview" || !playing} ref={offerRef}>
            {view.kind !== "preview" && <>
              <small className="ew-journey-label">{VOICE.notebook}</small>
              <p>{proposal.intent === "language_abroad"
                ? words.inviteLanguage(languageLabel(proposal.language)!, ticketPlace(proposal.target))
                : words.inviteCityMusic(ticketPlace(origin))}</p>
            </>}
            <button ref={showButton} type="button" onClick={() => {
              generation.current++;
              if (!compatible(proposal.target)) return unavailable();
              setView({ ...view, kind: "preview" });
            }}>{words.inviteAction} <span aria-hidden="true">→</span></button>
            <button type="button" onClick={cancel}>{words.inviteDismiss}</button>
          </div>
        )}
        {view.kind === "preview" && (
          <TicketPanel paper onStay={close}>
            <TicketPaper proposal={proposal} now={now} onStay={close}
              onSwitch={(target) => {
                if (usePlayerStore.getState().nowPlaying?.uuid !== origin.uuid) return;
                if (!compatible(target)) return unavailable();
                cancel();
                notePilotTune(target.uuid, () => transport.onSwitch(target, proposal.intent));
              }} />
            {view.note && <p role="status">{view.note}</p>}
          </TicketPanel>
        )}
      </>
    );
  }
  return { ask, arm, controls, slot };
}
