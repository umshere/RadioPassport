import { matchesStationAudio } from "~/components/desk/ticketInvitation";
import type { JourneyChoice } from "~/services/keeper/journeyClient";
import { journeyPlayable } from "~/services/keeper/journeyClient";
import { isCasting } from "~/state/castStore";
import { usePlayerStore } from "~/state/playerStore";
import {
  isStationTemporarilyUnavailable,
  useStationAvailabilityStore,
} from "~/state/stationAvailabilityStore";
import type { QueueSourceContext, QueueSourceType, QueueSession, Station } from "~/types/radio";
import { CURATED_STATIONS } from "~/utils/curatedStations";
import { hlsFor } from "~/utils/hlsPlayback";
import { normalizeLanguages } from "~/utils/languages";
import { notePilotReturnRequested, notePilotReturnStarted, notePilotTuneFailed } from "~/utils/pilotMeasure";
import { logUsage } from "~/utils/usage";
import { create } from "~/utils/zustand-lite";

export type DetourPhase =
  | "idle"
  | "connecting"
  | "away"
  | "failed"
  | "returning"
  | "returnFailed";

/** In-memory picture of the station the listener left. Never written to storage. */
export type DetourSnapshot = {
  origin: Station;
  queue: Station[];
  index: number;
  queueId: string | null;
  queueSourceType: QueueSourceType;
  queueSourceLabel: string;
  queueSourceContext: QueueSourceContext | null;
  /** Player generation at the moment of the snapshot, before the detour tune. */
  generation: number;
};

export type RecoveryChoice = {
  station: Station;
  /** A language both stations actually list. */
  language: string;
};

export type DetourState = {
  phase: DetourPhase;
  snapshot: DetourSnapshot | null;
  target: Station | null;
  intent: JourneyChoice;
  /** Player generation that owns the tune this trip last commanded. */
  ownedGeneration: number | null;
  command: number;
  heardTarget: boolean;
  /** True only after the destination's own audio has started. A substitute never sets this. */
  countedListen: boolean;
  actual: Station | null;
  alternate: RecoveryChoice | null;
  confirm: (target: Station, intent?: JourneyChoice) => void;
  retry: () => void;
  returnToOrigin: () => void;
  reset: () => void;
};

const idle = {
  phase: "idle" as const,
  snapshot: null,
  target: null,
  intent: "language_abroad" as const,
  ownedGeneration: null,
  heardTarget: false,
  countedListen: false,
  actual: null,
  alternate: null,
};

function cloneStation(station: Station): Station {
  return { ...station };
}

function capture(player: ReturnType<typeof usePlayerStore.getState>): DetourSnapshot | null {
  const origin = player.nowPlaying;
  if (!origin) return null;
  const queue = (player.queue.length ? player.queue : [origin]).map(cloneStation);
  const pointed = queue[player.currentStationIndex];
  const found = queue.findIndex((station) => station.uuid === origin.uuid);
  const index = pointed?.uuid === origin.uuid ? player.currentStationIndex : Math.max(0, found);
  return {
    origin: cloneStation(origin),
    queue,
    index,
    queueId: player.queueId,
    queueSourceType: player.queueSourceType,
    queueSourceLabel: player.queueSourceLabel,
    queueSourceContext: player.queueSourceContext ? { ...player.queueSourceContext } : null,
    generation: player.playbackGeneration,
  };
}

function sessionFrom(snapshot: DetourSnapshot): QueueSession {
  return {
    queueId: snapshot.queueId ?? `direct:${snapshot.origin.uuid}`,
    queueSourceType: snapshot.queueSourceType,
    queueSourceLabel: snapshot.queueSourceLabel,
    queueSourceContext: snapshot.queueSourceContext,
    stations: snapshot.queue.map(cloneStation),
  };
}

/**
 * One same-language station from the curated pool. Synchronous: no model and no fetch.
 * Recent failures, the station that just failed, and the one already on the dial are out.
 */
export function recoveryAlternate(input: {
  failed: Station;
  pool?: readonly Station[];
  excludeIds?: readonly string[];
  currentId?: string | null;
  now?: number;
}): RecoveryChoice | null {
  const languages = new Set(normalizeLanguages(input.failed.language));
  if (!languages.size) return null;
  const now = input.now ?? Date.now();
  const exclude = new Set(input.excludeIds ?? []);
  exclude.add(input.failed.uuid);
  if (input.currentId) exclude.add(input.currentId);
  const failures = useStationAvailabilityStore.getState().failuresById;
  for (const [id, failure] of Object.entries(failures)) {
    if (isStationTemporarilyUnavailable(failure, now)) exclude.add(id);
  }
  const candidates = (input.pool ?? CURATED_STATIONS).filter((station) => {
    if (exclude.has(station.uuid)) return false;
    if (station.probeStatus === "down" || station.lastCheckOk === false || station.isLikelyUp === false) return false;
    const url = station.streamUrl ?? station.url;
    if (!/^https:\/\//i.test(url)) return false;
    return normalizeLanguages(station.language).some((language) => languages.has(language));
  });
  candidates.sort((a, b) => {
    const left = a.lastCheckOkTime ?? "";
    const right = b.lastCheckOkTime ?? "";
    if (left !== right) return left < right ? 1 : -1;
    if (a.uuid < b.uuid) return -1;
    if (a.uuid > b.uuid) return 1;
    return 0;
  });
  const station = candidates[0];
  if (!station) return null;
  const language = normalizeLanguages(station.language).find((item) => languages.has(item));
  return language ? { station, language } : null;
}

function playableHere(station: Station): boolean {
  if (isCasting()) return true;
  const audio = usePlayerStore.getState().audioElement;
  if (!audio) return true;
  return journeyPlayable(station, audio, false);
}

let writing = false;

function ownTune(tune: () => void): boolean {
  writing = true;
  let owned = false;
  try {
    const before = usePlayerStore.getState().playbackGeneration;
    tune();
    const player = usePlayerStore.getState();
    owned = player.tuneCause === "detour" && player.playbackGeneration !== before;
    if (owned) useDetourStore.setState({ ownedGeneration: player.playbackGeneration });
  } finally {
    writing = false;
  }
  if (!owned) observeExternal();
  return owned;
}

function restoreQueue(snapshot: DetourSnapshot, station: Station) {
  usePlayerStore.getState().startStation(station, {
    autoPlay: true,
    detour: true,
    queueSession: sessionFrom(snapshot),
    queueIndex: snapshot.index,
  });
  if (snapshot.queueId === null) usePlayerStore.setState({ queueId: null });
}

function resumeDestination(command: number, expected: number | null) {
  const trip = useDetourStore.getState();
  const destination = trip.target;
  if (!destination || trip.phase !== "returnFailed" || trip.command !== command) return;
  const player = usePlayerStore.getState();
  if (player.playbackGeneration !== expected) return;
  if (player.nowPlaying?.uuid === destination.uuid) return;
  ownTune(() => {
    const live = usePlayerStore.getState();
    if (live.playbackGeneration !== expected) return;
    live.startStation(destination, { autoPlay: true, detour: true });
  });
}

function failReturn() {
  const trip = useDetourStore.getState();
  const snapshot = trip.snapshot;
  const destination = trip.target;
  if (!snapshot || !destination || trip.phase !== "returning") return;
  const expected = trip.ownedGeneration;
  const command = trip.command;
  useDetourStore.setState({
    phase: "returnFailed",
    actual: null,
    alternate: recoveryAlternate({ failed: snapshot.origin, currentId: destination.uuid }),
  });
  resumeDestination(command, expected);
}

/**
 * True when this failure belongs to the open detour. Callers must not auto-skip.
 * A late call after a newer tune returns false and writes nothing.
 */
export function claimDetourFailure(stationId: string): boolean {
  const trip = useDetourStore.getState();
  const snapshot = trip.snapshot;
  const target = trip.target;
  if (!stationId || trip.phase === "idle" || !snapshot || !target) return false;
  const player = usePlayerStore.getState();
  if (player.playbackGeneration !== trip.ownedGeneration) return false;
  if (stationId === snapshot.origin.uuid && (trip.phase === "returning" || trip.phase === "returnFailed")) {
    if (trip.phase === "returning") failReturn();
    return true;
  }
  const destinationOpen = trip.phase === "connecting" || trip.phase === "away"
    || trip.phase === "failed" || trip.phase === "returnFailed";
  if (stationId !== target.uuid || !destinationOpen) return false;
  if (trip.phase === "connecting" || trip.phase === "away") {
    player.setIsPlaying(false);
    notePilotTuneFailed();
    useDetourStore.setState({
      phase: "failed",
      alternate: recoveryAlternate({
        failed: target,
        currentId: target.uuid,
        excludeIds: [snapshot.origin.uuid],
      }),
    });
  }
  return true;
}

function handlePlaying() {
  const trip = useDetourStore.getState();
  const player = usePlayerStore.getState();
  const audio = player.audioElement;
  const snapshot = trip.snapshot;
  const target = trip.target;
  if (!audio || !snapshot || !target || trip.phase === "idle") return;
  if (player.playbackGeneration !== trip.ownedGeneration) return;
  if (trip.phase === "returning") {
    if (player.nowPlaying?.uuid !== snapshot.origin.uuid) return;
    if (!matchesStationAudio(audio, snapshot.origin)) return;
    // Back on the original station. The stamp clock starts over with this play;
    // nothing heard on the detour is copied across, and no stamp is written here.
    notePilotReturnStarted();
    useDetourStore.setState({ ...idle, command: trip.command + 1 });
    return;
  }
  if (trip.phase !== "connecting") return;
  if (player.nowPlaying?.uuid !== target.uuid) return;
  if (!matchesStationAudio(audio, target)) return;
  logUsage("land");
  useDetourStore.setState({
    phase: "away",
    heardTarget: true,
    countedListen: true,
    actual: null,
    alternate: null,
  });
}

function handleFailure() {
  const audio = usePlayerStore.getState().audioElement;
  // hls.js reports fatal errors itself; an element error while it is attached
  // is part of that recovery, not a failed detour.
  if (audio && hlsFor(audio)) return;
  const code = audio && "error" in audio ? (audio.error as { code?: number } | null)?.code : undefined;
  if (code === 1) return;
  const stationId = usePlayerStore.getState().nowPlaying?.uuid;
  if (!stationId) return;
  claimDetourFailure(stationId);
}

function observeExternal() {
  if (writing) return;
  const trip = useDetourStore.getState();
  if (trip.phase === "idle" || trip.ownedGeneration == null) return;
  const player = usePlayerStore.getState();
  if (player.playbackGeneration === trip.ownedGeneration) return;
  if (player.tuneCause === "detour") return;
  // While away the list is just the destination, so Next or Previous re-tunes
  // it. That is not leaving: keep the way back and follow the new generation.
  if (trip.phase !== "returning" && trip.phase !== "returnFailed"
    && player.nowPlaying?.uuid === trip.target?.uuid && player.queue.length === 1) {
    useDetourStore.setState({ ownedGeneration: player.playbackGeneration });
    return;
  }
  if (player.tuneCause === "automatic") {
    const returning = trip.phase === "returning";
    if (!returning) notePilotTuneFailed();
    const failed = returning ? trip.snapshot?.origin : trip.target;
    const held = returning ? trip.target?.uuid : trip.snapshot?.origin.uuid;
    useDetourStore.setState({
      phase: returning ? "returnFailed" : "failed",
      actual: player.nowPlaying,
      ownedGeneration: player.playbackGeneration,
      alternate: failed ? recoveryAlternate({
        failed,
        currentId: player.nowPlaying?.uuid ?? null,
        excludeIds: held ? [held] : [],
      }) : trip.alternate,
    });
    return;
  }
  useDetourStore.setState({ ...idle, command: trip.command + 1 });
}

let bound: HTMLAudioElement | null = null;

function bind(audio: HTMLAudioElement | null) {
  if (audio === bound) return;
  if (bound) {
    bound.removeEventListener("playing", handlePlaying);
    bound.removeEventListener("error", handleFailure);
  }
  bound = audio;
  if (!audio) return;
  audio.addEventListener("playing", handlePlaying);
  audio.addEventListener("error", handleFailure);
}

export const useDetourStore = create<DetourState>((set, get) => ({
  ...idle,
  command: 0,
  confirm: (target, intent) => {
    const trip = get();
    if (trip.phase === "connecting" || trip.phase === "returning") return;
    if (trip.phase === "away" && trip.target?.uuid === target.uuid) return;
    const player = usePlayerStore.getState();
    const origin = trip.snapshot?.origin ?? player.nowPlaying;
    if (!origin) return;
    if (!playableHere(target)) return;
    const snapshot = trip.snapshot ?? capture(player);
    if (!snapshot) return;
    const command = trip.command + 1;
    set({
      phase: "connecting",
      snapshot,
      target,
      intent: intent ?? (origin.countryCode && origin.countryCode === target.countryCode ? "city_music" : "language_abroad"),
      command,
      actual: null,
      heardTarget: trip.heardTarget && trip.target?.uuid === target.uuid,
      countedListen: trip.countedListen && trip.heardTarget && trip.target?.uuid === target.uuid,
      alternate: null,
    });
    const tuned = ownTune(() => {
      if (useDetourStore.getState().command !== command) return;
      usePlayerStore.getState().startStation(target, { autoPlay: true, detour: true });
    });
    if (!tuned && get().phase === "connecting" && get().command === command) {
      notePilotTuneFailed();
      set({
        phase: "failed",
        alternate: recoveryAlternate({
          failed: target,
          currentId: target.uuid,
          excludeIds: [snapshot.origin.uuid],
        }),
      });
    }
  },
  retry: () => {
    const trip = get();
    if (trip.phase !== "failed" || !trip.target) return;
    get().confirm(trip.target, trip.intent);
  },
  returnToOrigin: () => {
    const trip = get();
    const snapshot = trip.snapshot;
    if (!snapshot || trip.phase === "idle" || trip.phase === "connecting" || trip.phase === "returning") return;
    const player = usePlayerStore.getState();
    if (player.playbackGeneration !== trip.ownedGeneration) return;
    notePilotReturnRequested();
    const failure = useStationAvailabilityStore.getState().failuresById[snapshot.origin.uuid];
    if (isStationTemporarilyUnavailable(failure)) {
      const here = player.nowPlaying ?? trip.target;
      set({
        phase: "returnFailed",
        actual: null,
        alternate: here ? recoveryAlternate({ failed: snapshot.origin, currentId: here.uuid }) : null,
      });
      return;
    }
    const command = trip.command + 1;
    const expected = player.playbackGeneration;
    set({ phase: "returning", command, alternate: null, actual: null });
    const tuned = ownTune(() => {
      const live = usePlayerStore.getState();
      const current = useDetourStore.getState();
      if (current.command !== command || current.phase !== "returning") return;
      if (live.playbackGeneration !== expected) return;
      restoreQueue(snapshot, snapshot.origin);
    });
    if (!tuned && get().command === command && get().phase === "returning") {
      failReturn();
    }
  },
  reset: () => set({ ...idle, command: get().command + 1 }),
}));

bind(usePlayerStore.getState().audioElement);
usePlayerStore.subscribe(() => {
  bind(usePlayerStore.getState().audioElement);
  observeExternal();
});
