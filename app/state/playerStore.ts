import { create, persist } from "~/utils/zustand-lite";
import { destroyHlsFor, isHlsPending } from "~/utils/hlsPlayback";
import { isCasting } from "~/state/castStore";
import type { SceneDescriptor } from "~/scenes/types";
import { logUsage } from "~/utils/usage";
import type { NowPlayingTrack } from "~/types/nowPlaying";
import type {
  QueueSession,
  QueueSourceContext,
  QueueSourceType,
  Station,
} from "~/types/radio";

const INVALID_STREAM_TOKENS = new Set([
  "",
  "null",
  "undefined",
  "n/a",
  "na",
  "-",
  "0",
]);

// How many stations keep a last-aired title in storage.
const LAST_TRACK_STATIONS = 20;

function hasValidStreamUrl(url?: string | null): boolean {
  if (!url) return false;
  const trimmed = url.trim();
  if (INVALID_STREAM_TOKENS.has(trimmed.toLowerCase())) return false;
  return /^https?:\/\//i.test(trimmed) || /^\/\//.test(trimmed);
}

function resolveQueueIndex(
  stations: Station[],
  station: Station,
  queueIndex?: number,
) {
  if (
    typeof queueIndex === "number" &&
    queueIndex >= 0 &&
    queueIndex < stations.length
  ) {
    return queueIndex;
  }

  const existingIndex = stations.findIndex(
    (entry) => entry.uuid === station.uuid,
  );
  return existingIndex >= 0 ? existingIndex : 0;
}

type StartStationOptions = {
  autoPlay?: boolean;
  preserveQueue?: boolean;
  queueSession?: QueueSession | null;
  queueIndex?: number;
  /**
   * A return-ticket tune. The player does not count a land until matching
   * audio actually starts; the detour store owns that.
   */
  detour?: boolean;
  /** Legacy auto-skip. The detour keeps its snapshot instead of retiring. */
  automatic?: boolean;
};

type TuneCause = "direct" | "detour" | "automatic";

type PlayerState = {
  audioElement: HTMLAudioElement | null;
  nowPlaying: Station | null;
  queue: Station[];
  queueId: string | null;
  queueSourceType: QueueSourceType;
  queueSourceLabel: string;
  queueSourceContext: QueueSourceContext | null;
  /** Bumps on every queue or station command so a late tune cannot overwrite a newer one. */
  playbackGeneration: number;
  tuneCause: TuneCause;
  crossfadeMs: number;
  isPlaying: boolean;
  isBuffering: boolean;
  audioLevel: number;
  shuffleMode: boolean;
  currentStationIndex: number;
  skippedStationIds: string[];
  volume: number;
  /** Last aired title per station — seeds the theater freeze across remounts. */
  lastTrackByStation: Record<string, { track: NowPlayingTrack; at: number }>;
  recordLastTrack: (stationUuid: string, track: NowPlayingTrack) => void;
  setAudioElement: (element: HTMLAudioElement | null) => void;
  setAudioLevel: (level: number) => void;
  setShuffleMode: (value: boolean | ((prev: boolean) => boolean)) => void;
  setCurrentStationIndex: (index: number) => void;
  setIsPlaying: (value: boolean) => void;
  setIsBuffering: (value: boolean) => void;
  setNowPlaying: (station: Station | null) => void;
  setQueue: (
    stations: Station[],
    metadata?: {
      queueId?: string | null;
      queueSourceType?: QueueSourceType;
      queueSourceLabel?: string;
      queueSourceContext?: QueueSourceContext | null;
    },
  ) => void;
  setQueueSession: (session: QueueSession, currentIndex?: number) => void;
  enqueueStations: (stations: Station[]) => void;
  clearQueue: () => void;
  setCrossfadeMs: (value: number) => void;
  setVolume: (volume: number) => void;
  recordSkippedStation: (stationId: string) => void;
  applySceneDescriptor: (descriptor: SceneDescriptor) => Station | null;
  startStation: (station: Station, options?: StartStationOptions) => void;
  togglePlay: () => void;
  playPause: () => void;
  stop: () => void;
};

const playerStorage = {
  getItem: (name: string) => {
    if (typeof window === "undefined") return null;
    return window.localStorage.getItem(name);
  },
  setItem: (name: string, value: string) => {
    if (typeof window === "undefined") return;
    window.localStorage.setItem(name, value);
  },
  removeItem: (name: string) => {
    if (typeof window === "undefined") return;
    window.localStorage.removeItem(name);
  },
} satisfies {
  getItem: (name: string) => string | null;
  setItem: (name: string, value: string) => void;
  removeItem: (name: string) => void;
};

const mergePersistedState = (
  persisted: unknown,
  current: PlayerState,
): PlayerState => {
  if (!persisted || typeof persisted !== "object") {
    return current;
  }

  const persistedObj = persisted as Record<string, unknown>;

  // Build the merged state only if there are actual differences
  const next: Record<string, unknown> = { ...current };
  let hasChanges = false;

  for (const [key, value] of Object.entries(persistedObj)) {
    // Skip functions and non-existent keys
    if (typeof value === "function" || !(key in next)) continue;

    // Only update if the value actually changed
    const currentValue = next[key];
    if (!Object.is(currentValue, value)) {
      // For objects, do a shallow comparison
      if (
        typeof currentValue === "object" &&
        currentValue !== null &&
        typeof value === "object" &&
        value !== null
      ) {
        const currentStr = JSON.stringify(currentValue);
        const valueStr = JSON.stringify(value);
        if (currentStr !== valueStr) {
          next[key] = value;
          hasChanges = true;
        }
      } else {
        next[key] = value;
        hasChanges = true;
      }
    }
  }

  // Return the same object reference if nothing changed
  return hasChanges ? (next as PlayerState) : current;
};

export const usePlayerStore = create<PlayerState>(
  persist(
    (set, get) => ({
      audioElement: null,
      nowPlaying: null,
      queue: [],
      queueId: null,
      queueSourceType: "direct",
      queueSourceLabel: "Direct Tune",
      queueSourceContext: null,
      playbackGeneration: 0,
      tuneCause: "direct",
      crossfadeMs: 0,
      isPlaying: false,
      isBuffering: false,
      audioLevel: 0,
      shuffleMode: false,
      currentStationIndex: 0,
      skippedStationIds: [],
      volume: 1,
      lastTrackByStation: {},
      setAudioElement: (element: HTMLAudioElement | null) => {
        set({ audioElement: element });
      },
      setAudioLevel: (level: number) => {
        if (get().audioLevel === level) return;
        set({ audioLevel: level });
      },
      setShuffleMode: (value: boolean | ((prev: boolean) => boolean)) =>
        set((state) => ({
          shuffleMode:
            typeof value === "function" ? value(state.shuffleMode) : value,
        })),
      setCurrentStationIndex: (index: number) =>
        set({ currentStationIndex: index }),
      setIsPlaying: (value: boolean) => set({ isPlaying: value }),
      setIsBuffering: (value: boolean) => {
        if (get().isBuffering === value) return;
        set({ isBuffering: value });
      },
      setNowPlaying: (station: Station | null) => {
        const previous = get().nowPlaying?.uuid ?? null;
        const next = station?.uuid ?? null;
        set({
          nowPlaying: station,
          ...(previous === next
            ? {}
            : {
                playbackGeneration: get().playbackGeneration + 1,
                tuneCause: "direct" as const,
              }),
        });
        if (!station) {
          const audio = get().audioElement;
          if (audio) {
            destroyHlsFor(audio);
            audio.pause();
            audio.removeAttribute("src");
            audio.load();
          }
          set({ isPlaying: false, isBuffering: false });
        }
      },
      setQueue: (stations: Station[], metadata) => {
        set({
          queue: [...stations],
          currentStationIndex: 0,
          queueId: metadata?.queueId ?? get().queueId,
          queueSourceType: metadata?.queueSourceType ?? get().queueSourceType,
          queueSourceLabel:
            metadata?.queueSourceLabel ?? get().queueSourceLabel,
          queueSourceContext:
            metadata?.queueSourceContext ?? get().queueSourceContext,
          playbackGeneration: get().playbackGeneration + 1,
          tuneCause: "direct",
        });
      },
      setQueueSession: (session: QueueSession, currentIndex = 0) => {
        const nextIndex = Math.max(
          0,
          Math.min(currentIndex, session.stations.length - 1),
        );
        set({
          queue: [...session.stations],
          currentStationIndex: nextIndex,
          queueId: session.queueId,
          queueSourceType: session.queueSourceType,
          queueSourceLabel: session.queueSourceLabel,
          queueSourceContext: session.queueSourceContext ?? null,
          playbackGeneration: get().playbackGeneration + 1,
          tuneCause: "direct",
        });
      },
      enqueueStations: (stations: Station[]) => {
        set((state) => ({
          queue: [...state.queue, ...stations],
          playbackGeneration: state.playbackGeneration + 1,
          tuneCause: "direct" as const,
        }));
      },
      clearQueue: () => {
        set({
          queue: [],
          currentStationIndex: 0,
          queueId: null,
          queueSourceType: "direct",
          queueSourceLabel: "Direct Tune",
          queueSourceContext: null,
          playbackGeneration: get().playbackGeneration + 1,
          tuneCause: "direct",
        });
      },
      setCrossfadeMs: (value: number) => {
        const normalized = Math.max(0, Math.round(value));
        set({ crossfadeMs: normalized });
      },
      setVolume: (volume: number) => {
        const newVolume = Math.max(0, Math.min(1, volume));
        set({ volume: newVolume });
        const audio = get().audioElement;
        if (audio) {
          audio.volume = newVolume;
        }
      },
      recordSkippedStation: (stationId: string) => {
        if (!stationId) return;
        set((state) => ({
          skippedStationIds: [
            stationId,
            ...state.skippedStationIds.filter((id) => id !== stationId),
          ].slice(0, 20),
        }));
      },
      recordLastTrack: (stationUuid: string, track: NowPlayingTrack) => {
        if (!stationUuid) return;
        const current = get().lastTrackByStation[stationUuid];
        // Same title on repeat polls: no write, no render, no storage churn.
        if (
          current &&
          current.track.artist === track.artist &&
          current.track.title === track.title
        ) {
          return;
        }
        set((state) => {
          const next = {
            ...state.lastTrackByStation,
            [stationUuid]: { track, at: Date.now() },
          };
          const keys = Object.keys(next);
          // LocalStorage is not an archive — keep the freshest stations.
          if (keys.length > LAST_TRACK_STATIONS) {
            const ordered = keys.sort(
              (a, b) => next[a]!.at - next[b]!.at,
            );
            for (
              const key of ordered.slice(0, keys.length - LAST_TRACK_STATIONS)
            ) {
              delete next[key];
            }
          }
          return { lastTrackByStation: next };
        });
      },
      applySceneDescriptor: (descriptor: SceneDescriptor) => {
        const stations = Array.isArray(descriptor.stations)
          ? descriptor.stations
          : [];
        const strategy = descriptor.play?.strategy ?? "autoplay_first";
        const crossfade = descriptor.play?.crossfadeMs ?? 0;

        set({
          queue: stations,
          currentStationIndex: 0,
          queueId: `ai-mix:${descriptor.visual ?? "scene"}`,
          queueSourceType: "ai_mix",
          queueSourceLabel: "AI Mix",
          queueSourceContext: {
            description: descriptor.mood ?? null,
            view: descriptor.visual,
          },
          playbackGeneration: get().playbackGeneration + 1,
          tuneCause: "direct",
          crossfadeMs: Math.max(0, Math.round(crossfade)),
        });

        if (strategy === "autoplay_first" && stations[0]) {
          return stations[0];
        }

        return null;
      },
      startStation: (station: Station, options?: StartStationOptions) => {
        const rawStreamUrl = station.streamUrl ?? station.url ?? "";
        const hasStream = hasValidStreamUrl(rawStreamUrl);
        const preserveQueue = options?.preserveQueue ?? false;
        const shouldAutoplay = options?.autoPlay ?? true;
        const tuneCause: TuneCause = options?.automatic
          ? "automatic"
          : options?.detour
            ? "detour"
            : "direct";
        const currentQueue = get().queue;
        const nextSession = options?.queueSession ?? null;
        // A detour tune is counted only after matching audio starts.
        if (hasStream && shouldAutoplay && !options?.detour) logUsage("land");

        // Determine the new queue and index
        let nextQueue: Station[];
        let nextIndex: number;
        let queueId = get().queueId;
        let queueSourceType = get().queueSourceType;
        let queueSourceLabel = get().queueSourceLabel;
        let queueSourceContext = get().queueSourceContext;

        if (nextSession && nextSession.stations.length > 0) {
          nextQueue = [...nextSession.stations];
          nextIndex = resolveQueueIndex(
            nextQueue,
            station,
            options?.queueIndex,
          );
          queueId = nextSession.queueId;
          queueSourceType = nextSession.queueSourceType;
          queueSourceLabel = nextSession.queueSourceLabel;
          queueSourceContext = nextSession.queueSourceContext ?? null;
        } else if (preserveQueue) {
          // Keep the existing queue and find the station's index
          nextQueue = currentQueue;
          nextIndex = currentQueue.findIndex((s) => s.uuid === station.uuid);

          // If station not found in queue, add it and use that index
          if (nextIndex === -1) {
            nextQueue = [...currentQueue, station];
            nextIndex = nextQueue.length - 1;
          }
        } else {
          nextQueue = [station];
          nextIndex = 0;
          queueId = `direct:${station.uuid}`;
          queueSourceType = "direct";
          queueSourceLabel = "Direct Tune";
          queueSourceContext = {
            country: station.country,
            description: station.name,
          };
        }

        const switchingStation = get().nowPlaying?.uuid !== station.uuid;
        set({
          nowPlaying: station,
          queue: nextQueue,
          currentStationIndex: nextIndex,
          queueId,
          queueSourceType,
          queueSourceLabel,
          queueSourceContext,
          isPlaying: shouldAutoplay && hasStream,
          isBuffering: shouldAutoplay && hasStream && switchingStation,
          playbackGeneration: get().playbackGeneration + 1,
          tuneCause,
        });

        if (!hasStream) {
          const audio = get().audioElement;
          if (audio) {
            destroyHlsFor(audio);
            audio.pause();
            audio.removeAttribute("src");
            audio.load();
          }
        }
      },
      togglePlay: () => {
        // A speaker has the room: the intent drives it, the page stays silent.
        if (isCasting()) {
          set({ isPlaying: !get().isPlaying });
          return;
        }
        const audio = get().audioElement;
        if (!audio) return;

        if (audio.paused) {
          // Record the listener's intent before the browser emits `playing`.
          // GlobalAudioBridge uses this state to distinguish an explicit Play
          // from an unsolicited media-session resume.
          set({ isPlaying: true });
          // hls.js starts playback from MANIFEST_PARSED once the MediaSource
          // is attached; play() before that would reject and drop the intent.
          if (isHlsPending(audio)) return;
          void audio
            .play()
            .catch(() => set({ isPlaying: false }));
        } else {
          audio.pause();
          set({ isPlaying: false, isBuffering: false });
        }
      },
      playPause: () => {
        // A speaker has the room: the intent drives it, the page stays silent.
        if (isCasting()) {
          set({ isPlaying: !get().isPlaying });
          return;
        }
        const audio = get().audioElement;
        if (!audio) return;

        if (audio.paused) {
          // Keep the explicit Play intent synchronous with the user action.
          set({ isPlaying: true });
          // hls.js starts playback from MANIFEST_PARSED once the MediaSource
          // is attached; play() before that would reject and drop the intent.
          if (isHlsPending(audio)) return;
          void audio
            .play()
            .catch(() => set({ isPlaying: false }));
        } else {
          audio.pause();
          set({ isPlaying: false, isBuffering: false });
        }
      },
      stop: () => {
        const audio = get().audioElement;
        if (audio) {
          destroyHlsFor(audio);
          audio.pause();
          audio.removeAttribute("src");
          audio.load();
        }
        set({ nowPlaying: null, isPlaying: false, isBuffering: false });
      },
    }),
    {
      name: "player-store",
      storage: playerStorage,
      merge: mergePersistedState,
      partialize: (state) => ({
        nowPlaying: state.nowPlaying,
        queue: state.queue,
        queueId: state.queueId,
        queueSourceType: state.queueSourceType,
        queueSourceLabel: state.queueSourceLabel,
        queueSourceContext: state.queueSourceContext,
        shuffleMode: state.shuffleMode,
        currentStationIndex: state.currentStationIndex,
        volume: state.volume,
        lastTrackByStation: state.lastTrackByStation,
      }),
    },
  ),
);
