/**
 * Web measurement for the return-ticket pilot. One Desk entry is one visit.
 * A sheet, rerender or rotation keeps that visit; leaving the Desk does not
 * stop a listen already being timed. Each step is sent at most once, and only
 * as { event, platform, variant, step }. Nothing is sent when the pilot flag
 * is off, or when Do Not Track / Global Privacy Control is set.
 */
import { matchesStationAudio, watchTicketMinute } from "~/components/desk/ticketInvitation";
import { advanceRecommendationPlayback } from "~/hooks/useDeskRecommendationMetrics";
import { isCasting } from "~/state/castStore";
import { usePlayerStore } from "~/state/playerStore";
import { pilotReport, type PilotStep, type PilotVariant } from "~/utils/pilot";

/** Steps this web build reports. Audio progress needs the page's own element. */
export const WEB_INSTRUMENTED_STEPS: readonly PilotStep[] = [
  "eligible",
  "impression",
  "tune",
  "audio_started",
  "listened_30s",
  "return_requested",
  "return_started",
  "tune_failed",
];

const AUDIO_STEPS = new Set<PilotStep>(["audio_started", "listened_30s"]);
const LISTEN_LIMIT_MS = 120_000;
const HAVE_CURRENT_DATA = 2;

type Visit = {
  holds: number;
  enabled: boolean;
  variant: PilotVariant | null;
  eligible: boolean;
  openedTune: boolean;
  audioMeasurable: boolean;
  sent: Set<PilotStep>;
};

let pilotEnabled = false;
let stay: Visit | null = null;
let measuredVisit: Visit | null = null;
let stopListen: (() => void) | null = null;
let unbindOffer: (() => void) | null = null;

function isBrowser() {
  return typeof window !== "undefined";
}

function createVisit(): Visit {
  return {
    holds: 0,
    enabled: false,
    variant: null,
    eligible: false,
    openedTune: false,
    audioMeasurable: true,
    sent: new Set(),
  };
}

function ensureStay(): Visit | null {
  if (!isBrowser()) return null;
  if (!stay) stay = createVisit();
  return stay;
}

/** Do Not Track and the platform privacy signal, read before any send. */
function trackingAllowed() {
  if (typeof navigator === "undefined") return false;
  const nav = navigator as Navigator & { globalPrivacyControl?: boolean; msDoNotTrack?: string };
  if (nav.doNotTrack === "1" || nav.doNotTrack === "yes" || nav.msDoNotTrack === "1") return false;
  if (nav.globalPrivacyControl === true) return false;
  return typeof navigator.sendBeacon === "function";
}

function emit(visit: Visit, step: PilotStep) {
  if (!pilotEnabled || !visit.enabled || !visit.variant || visit.sent.has(step)) return;
  if (!trackingAllowed() || !visit.variant) return;
  const variant = visit.variant;
  const body = JSON.stringify({ event: "pilot", platform: "web", variant, step });
  try {
    const queued = navigator.sendBeacon("/api/usage", new Blob([body], { type: "application/json" }));
    if (queued !== false) visit.sent.add(step);
  } catch {
    // Counting never gets in the way of the trip.
  }
}

export function setPilotEnabled(enabled: boolean) {
  pilotEnabled = enabled;
}

export function pinDeskVisit() {
  const visit = ensureStay();
  if (!visit) return;
  visit.holds += 1;
}

export function unpinDeskVisit() {
  const visit = stay;
  if (!visit) return;
  visit.holds -= 1;
  queueMicrotask(() => {
    if (stay === visit && visit.holds <= 0) stay = null;
  });
}

export function resetPilotMeasure() {
  stopListen?.();
  stopListen = null;
  unbindOffer?.();
  unbindOffer = null;
  stay = null;
  measuredVisit = null;
  pilotEnabled = false;
}

function chooseArm(choose?: () => PilotVariant): PilotVariant {
  const picked = choose ? choose() : (Math.random() < 0.5 ? "treatment" : "control");
  return picked === "treatment" ? "treatment" : "control";
}

/** Assign once, at the 60-second opportunity, before either offer is shown. */
export function registerPilotOpportunity(input: { enabled: boolean; choose?: () => PilotVariant }) {
  if (!input.enabled || !isBrowser()) {
    if (!input.enabled) pilotEnabled = false;
    return null;
  }
  const visit = ensureStay();
  if (!visit) return null;
  pilotEnabled = true;
  visit.enabled = true;
  if (!visit.variant) visit.variant = chooseArm(input.choose);
  if (!visit.eligible) {
    visit.eligible = true;
    emit(visit, "eligible");
  }
  return visit.variant;
}

export function shouldShowInvitation(arm: PilotVariant | null) {
  return arm === "treatment";
}

/**
 * The minute and the pilot share one threshold. Eligibility is recorded even
 * when attention keeps the offer hidden; only treatment invites.
 */
export function bindPilotMinute(
  audio: HTMLAudioElement,
  seedOnEntry: boolean,
  matches: () => boolean,
  free: () => boolean,
  productInvite: () => void,
  onArm: (arm: PilotVariant | null) => void,
  choose?: () => PilotVariant,
) {
  let arm: PilotVariant | null = null;
  return watchTicketMinute(audio, seedOnEntry, matches, free, () => {
    if (shouldShowInvitation(arm)) productInvite();
  }, () => {
    arm = registerPilotOpportunity({ enabled: true, choose });
    onArm(arm);
  });
}

/** Share of the offer that is on screen and above the dock. */
export function fractionAboveDock(
  rect: { top: number; bottom: number },
  dockTop: number,
  viewportHeight: number,
) {
  const height = rect.bottom - rect.top;
  if (height <= 0) return 0;
  const top = Math.max(rect.top, 0);
  const bottom = Math.min(rect.bottom, dockTop, viewportHeight);
  return Math.max(0, bottom - top) / height;
}

export function recordImpression(reading: { foreground: boolean; ratio: number }) {
  const visit = stay;
  if (!visit?.eligible || !visit.variant) return;
  if (!reading.foreground || !(reading.ratio >= 0.5)) return;
  emit(visit, "impression");
}

/** Watch the offer that this arm actually shows. Replaces any earlier binding. */
export function bindPilotOffer(element: HTMLElement | null) {
  unbindOffer?.();
  unbindOffer = null;
  if (!element || typeof document === "undefined" || typeof window === "undefined") return;
  const measure = () => {
    const dockTop = document.querySelector(".rp-dock")?.getBoundingClientRect().top ?? window.innerHeight;
    const rect = element.getBoundingClientRect();
    recordImpression({
      foreground: document.visibilityState === "visible",
      ratio: fractionAboveDock({ top: rect.top, bottom: rect.bottom }, dockTop, window.innerHeight),
    });
  };
  measure();
  document.addEventListener("visibilitychange", measure);
  window.addEventListener("resize", measure);
  window.addEventListener("scroll", measure, true);
  const observers: { disconnect(): void }[] = [];
  if (typeof IntersectionObserver !== "undefined") {
    const observer = new IntersectionObserver(measure, { threshold: [0, 0.5, 1] });
    observer.observe(element);
    observers.push(observer);
  }
  if (typeof ResizeObserver !== "undefined") {
    const observer = new ResizeObserver(measure);
    observer.observe(element);
    observers.push(observer);
  }
  unbindOffer = () => {
    for (const observer of observers) observer.disconnect();
    document.removeEventListener("visibilitychange", measure);
    window.removeEventListener("resize", measure);
    window.removeEventListener("scroll", measure, true);
  };
}

function startWatcher(visit: Visit, stationId: string) {
  stopListen?.();
  const audio = usePlayerStore.getState().audioElement;
  // Cast progress is not on this element. Leave those rates unknown.
  if (!audio || isCasting()) {
    visit.audioMeasurable = false;
    return;
  }
  visit.audioMeasurable = true;
  const progress = { played: 0, lastTime: null as number | null };
  let hearing = false;
  let seenTarget = false;
  let stopped = false;
  const matches = () => {
    const player = usePlayerStore.getState();
    if (player.tuneCause === "automatic" || isCasting()) return false;
    if (player.nowPlaying?.uuid !== stationId) return false;
    return matchesStationAudio(audio, player.nowPlaying);
  };
  const stop = () => {
    if (stopped) return;
    stopped = true;
    globalThis.clearTimeout(timer);
    for (const [event, handle] of events) audio.removeEventListener(event, handle);
    unsub();
    if (stopListen === stop) stopListen = null;
  };
  const onPlaying = () => {
    if (stopped) return;
    if (!matches()) {
      if (hearing) stop();
      return;
    }
    if (hearing) return;
    hearing = true;
    seenTarget = true;
    progress.lastTime = audio.currentTime;
    emit(visit, "audio_started");
  };
  const onProgress = () => {
    if (stopped || !hearing) return;
    if (!matches()) {
      stop();
      return;
    }
    const reached = advanceRecommendationPlayback(progress, {
      matches: true,
      playing: !audio.paused && !audio.ended && !audio.error,
      seeking: audio.seeking,
      ready: audio.readyState >= HAVE_CURRENT_DATA,
      currentTime: audio.currentTime,
    });
    if (reached) {
      emit(visit, "listened_30s");
      stop();
    }
  };
  const onBreak = () => {
    progress.played = 0;
    progress.lastTime = null;
    if (hearing && !matches()) stop();
  };
  const events = [
    ["playing", onPlaying],
    ["timeupdate", onProgress],
    ["pause", onBreak],
    ["waiting", onBreak],
    ["stalled", onBreak],
    ["seeking", onBreak],
    ["error", onBreak],
    ["ended", onBreak],
  ] as const;
  const unsub = usePlayerStore.subscribe(() => {
    if (stopped) return;
    const player = usePlayerStore.getState();
    if (player.nowPlaying?.uuid === stationId) {
      seenTarget = true;
      return;
    }
    if (player.tuneCause === "automatic" || isCasting()) {
      if (isCasting()) visit.audioMeasurable = false;
      stop();
      return;
    }
    if (player.audioElement && player.audioElement !== audio) stop();
    else if (seenTarget || hearing) stop();
  });
  const timer = globalThis.setTimeout(stop, LISTEN_LIMIT_MS);
  stopListen = stop;
  for (const [event, handle] of events) audio.addEventListener(event, handle);
  if (matches() && !audio.paused && !audio.ended && !audio.error) onPlaying();
}

/** The explicit accept. `tune` still runs when nothing is measured. */
export function notePilotTune(stationId: string, tune?: () => void) {
  try {
    const visit = stay;
    if (visit?.enabled && visit.eligible && visit.variant && pilotEnabled && !visit.openedTune) {
      visit.openedTune = true;
      measuredVisit = visit;
      emit(visit, "tune");
      startWatcher(visit, stationId);
    }
  } catch {
    // Measurement never blocks the tune.
  }
  tune?.();
}

function measured() {
  return measuredVisit;
}

export function notePilotReturnRequested() {
  const visit = measured();
  if (visit) emit(visit, "return_requested");
}

export function notePilotReturnStarted() {
  const visit = measured();
  if (visit) emit(visit, "return_started");
}

export function notePilotTuneFailed() {
  const visit = measured();
  if (!visit) return;
  emit(visit, "tune_failed");
  stopListen?.();
}

export function pilotAudioMeasurable() {
  return (measuredVisit ?? stay)?.audioMeasurable ?? true;
}

/** Steps the page element can actually time. Cast, or no element, leaves the audio rates unknown. */
export function webInstrumentedSteps(audioMeasurable: boolean): readonly PilotStep[] {
  return audioMeasurable ? WEB_INSTRUMENTED_STEPS : WEB_INSTRUMENTED_STEPS.filter((step) => !AUDIO_STEPS.has(step));
}

export function reportWebPilot(
  days: ReadonlyArray<{ counts: Record<string, number> }>,
  audioMeasurable: boolean,
) {
  return pilotReport(days, { web: webInstrumentedSteps(audioMeasurable) });
}
