import { useEffect } from "react";
import { useCastStore } from "~/state/castStore";
import { usePlayerNoticeStore } from "~/state/playerNoticeStore";
import { usePlayerStore } from "~/state/playerStore";
import type { Station } from "~/types/radio";
import {
  CAST_ART_WARM_MS,
  CAST_SDK_URL,
  CAST_START_TIMEOUT_MS,
  castNoticeCopy,
  castPlan,
  isCastCapableBrowser,
} from "~/utils/castMedia";

/* The Cast sender SDK is a global script from gstatic; it ships no types we
   can import, so its surface is read loosely here and nowhere else. */
type Any = any;

declare global {
  interface Window {
    __onGCastApiAvailable?: (isAvailable: boolean) => void;
    cast?: Any;
    chrome?: Any;
  }
}

let sdkPromise: Promise<boolean> | null = null;

/** Fetch the SDK once, only in a browser that can use it. */
function loadCastSdk(): Promise<boolean> {
  if (sdkPromise) return sdkPromise;
  sdkPromise = new Promise<boolean>((resolve) => {
    if (window.cast?.framework) {
      resolve(true);
      return;
    }
    window.__onGCastApiAvailable = (isAvailable) => resolve(Boolean(isAvailable));
    const script = document.createElement("script");
    script.src = CAST_SDK_URL;
    script.async = true;
    script.onerror = () => resolve(false);
    document.head.appendChild(script);
  });
  return sdkPromise;
}

/**
 * Sends the station to a Google speaker or Chromecast (Default Media
 * Receiver: no app of our own on the speaker) and keeps the dock and the
 * speaker in step. The dock's play intent stays the one source of truth:
 * Play, Pause, Next and Stop drive the speaker; a pause or stop from the
 * speaker (the Google Home app, a voice command) comes back into the dock.
 * While a speaker has the room the page's own <audio> stays empty
 * (GlobalAudioBridge reads isCasting()).
 */
export function CastBridge() {
  useEffect(() => {
    if (typeof window === "undefined") return;
    if (!isCastCapableBrowser(navigator.userAgent, Boolean(window.chrome))) return;

    let disposed = false;
    const cleanups: Array<() => void> = [];
    const setCast = useCastStore.getState().setCast;
    const notify = (message: string, kind: "info" | "warning" = "warning") =>
      usePlayerNoticeStore.getState().setNotice({ kind, message, durationMs: 6000 });

    void loadCastSdk().then((available) => {
      if (disposed || !available) return;
      const cast = window.cast;
      const chrome = window.chrome;
      if (!cast?.framework || !chrome?.cast?.media) return;

      const framework = cast.framework;
      const context = framework.CastContext.getInstance();
      context.setOptions({
        receiverApplicationId: chrome.cast.media.DEFAULT_MEDIA_RECEIVER_APP_ID,
        autoJoinPolicy: chrome.cast.AutoJoinPolicy.ORIGIN_SCOPED,
      });

      const player = new framework.RemotePlayer();
      const controller = new framework.RemotePlayerController(player);

      /** The station the speaker was last told to play. */
      let loadedUuid: string | null = null;
      /** A load in flight: its station, so stale answers are dropped. */
      let loadingUuid: string | null = null;
      let startTimer: number | undefined;

      const device = () =>
        context.getCurrentSession()?.getCastDevice?.()?.friendlyName ?? null;
      const mediaSession = () => context.getCurrentSession()?.getMediaSession?.() ?? null;

      const clearStartTimer = () => {
        window.clearTimeout(startTimer);
        startTimer = undefined;
      };

      const failed = (message: string) => {
        clearStartTimer();
        loadingUuid = null;
        loadedUuid = null;
        if (usePlayerStore.getState().isPlaying) usePlayerStore.getState().setIsPlaying(false);
        notify(message);
      };

      const stopRemote = () => {
        clearStartTimer();
        loadingUuid = null;
        loadedUuid = null;
        const media = mediaSession();
        if (media) media.stop(new chrome.cast.media.StopRequest(), () => undefined, () => undefined);
      };

      const load = (station: Station) => {
        const session = context.getCurrentSession();
        if (!session) return;
        const plan = castPlan(station, window.location.origin);
        if (!plan.ok) {
          stopRemote();
          failed(castNoticeCopy(plan.reason, device()));
          return;
        }
        const info = new chrome.cast.media.MediaInfo(plan.url, plan.contentType);
        info.contentUrl = plan.url;
        info.streamType = chrome.cast.media.StreamType.LIVE;
        info.customData = { uuid: plan.uuid };
        const metadata = new chrome.cast.media.GenericMediaMetadata();
        metadata.title = plan.title;
        metadata.subtitle = plan.subtitle;
        metadata.images = [new chrome.cast.Image(plan.image)];
        info.metadata = metadata;
        const request = new chrome.cast.media.LoadRequest(info);
        request.autoplay = true;

        loadingUuid = plan.uuid;
        clearStartTimer();
        // Some streams load but never start on a speaker (codec, CORS on HLS).
        startTimer = window.setTimeout(() => {
          if (loadingUuid !== plan.uuid && loadedUuid !== plan.uuid) return;
          if (player.playerState === "PLAYING") return;
          stopRemote();
          failed(castNoticeCopy("failed", device()));
        }, CAST_START_TIMEOUT_MS);

        // Draw the TV card first (it is cached for a day once drawn), so the
        // speaker finds it ready instead of a cold render it may give up on.
        const warm = Promise.race([
          fetch(plan.image).then(
            () => undefined,
            () => undefined,
          ),
          new Promise<void>((resolve) => window.setTimeout(resolve, CAST_ART_WARM_MS)),
        ]);
        warm
          .then(() => {
            if (loadingUuid !== plan.uuid) return null;
            return Promise.resolve(session.loadMedia(request)).then(() => true);
          })
          .then((sent) => {
            if (!sent) return;
            if (loadingUuid !== plan.uuid) return;
            loadingUuid = null;
            loadedUuid = plan.uuid;
          })
          .catch(() => {
            if (loadingUuid !== plan.uuid) return;
            failed(castNoticeCopy("failed", device()));
          });
      };

      /** The dock intent the speaker was last brought in line with. */
      let syncedIntent: string | null = null;

      /**
       * Bring the speaker in line with the dock's intent. The player store
       * changes for many reasons (levels, titles); only a new station or a
       * new play/pause intent moves the speaker.
       */
      const sync = (force = false) => {
        if (useCastStore.getState().status !== "connected") {
          syncedIntent = null;
          return;
        }
        const { nowPlaying, isPlaying } = usePlayerStore.getState();
        const intent = `${nowPlaying?.uuid ?? ""}|${isPlaying}`;
        if (!force && intent === syncedIntent) return;
        syncedIntent = intent;
        if (!nowPlaying) {
          if (loadedUuid || loadingUuid) stopRemote();
          return;
        }
        const current = loadingUuid ?? loadedUuid;
        if (current !== nowPlaying.uuid) {
          if (isPlaying) load(nowPlaying);
          else if (current) stopRemote();
          return;
        }
        if (loadingUuid) return;
        const state = player.playerState;
        if (isPlaying && (state === "PAUSED" || state === "IDLE" || !state)) {
          // Live radio resumes at the live edge, not where it paused.
          load(nowPlaying);
        } else if (!isPlaying && (state === "PLAYING" || state === "BUFFERING")) {
          mediaSession()?.pause(
            new chrome.cast.media.PauseRequest(),
            () => undefined,
            () => undefined,
          );
        }
      };

      const onPlayerState = () => {
        const state = player.playerState;
        const intent = usePlayerStore.getState();
        if (state === "PLAYING") {
          clearStartTimer();
          // Resumed from the speaker or the Google Home app.
          if (!intent.isPlaying && loadedUuid === intent.nowPlaying?.uuid) {
            intent.setIsPlaying(true);
          }
          return;
        }
        if (loadingUuid) return;
        if (state === "PAUSED") {
          if (intent.isPlaying) intent.setIsPlaying(false);
          return;
        }
        if (state === "IDLE" && loadedUuid) {
          const reason = mediaSession()?.idleReason ?? null;
          if (reason === "ERROR") {
            failed(castNoticeCopy("failed", device()));
          } else if (reason === "FINISHED" || reason === "CANCELLED") {
            loadedUuid = null;
            clearStartTimer();
            if (intent.isPlaying) intent.setIsPlaying(false);
          }
        }
      };
      controller.addEventListener(
        framework.RemotePlayerEventType.PLAYER_STATE_CHANGED,
        onPlayerState,
      );
      cleanups.push(() =>
        controller.removeEventListener(
          framework.RemotePlayerEventType.PLAYER_STATE_CHANGED,
          onPlayerState,
        ),
      );

      const statusFor = (castState: string) => {
        if (castState === framework.CastState.CONNECTED) return "connected" as const;
        if (castState === framework.CastState.CONNECTING) return "connecting" as const;
        if (castState === framework.CastState.NOT_CONNECTED) return "idle" as const;
        return "off" as const;
      };

      const onCastState = (event: Any) => {
        const next = statusFor(event.castState);
        const before = useCastStore.getState().status;
        if (before === "connected" && next !== "connected") {
          // The speaker let go. Stay on the station, paused: the listener
          // chooses whether it carries on from this device.
          clearStartTimer();
          loadedUuid = null;
          loadingUuid = null;
          if (usePlayerStore.getState().isPlaying) usePlayerStore.getState().setIsPlaying(false);
        }
        setCast({ status: next, device: next === "connected" ? device() : null });
        if (before !== "connected" && next === "connected") {
          const media = mediaSession();
          const { nowPlaying } = usePlayerStore.getState();
          // Rejoining a speaker already playing this station (page reload).
          if (nowPlaying && media?.media?.customData?.uuid === nowPlaying.uuid) {
            loadedUuid = nowPlaying.uuid;
            if (media.playerState === "PLAYING" && !usePlayerStore.getState().isPlaying) {
              usePlayerStore.getState().setIsPlaying(true);
            }
          } else {
            notify(castNoticeCopy("connected", device()), "info");
          }
          sync(true);
        }
      };
      context.addEventListener(framework.CastContextEventType.CAST_STATE_CHANGED, onCastState);
      cleanups.push(() =>
        context.removeEventListener(framework.CastContextEventType.CAST_STATE_CHANGED, onCastState),
      );

      cleanups.push(usePlayerStore.subscribe(() => sync()));

      setCast({
        requestSession: () => {
          Promise.resolve(context.requestSession()).catch((error: unknown) => {
            // Closing the picker is not a failure.
            if (error === "cancel" || error === chrome.cast.ErrorCode?.CANCEL) return;
            notify(castNoticeCopy("no-speaker"));
          });
        },
      });
      onCastState({ castState: context.getCastState() });
    });

    return () => {
      disposed = true;
      for (const cleanup of cleanups) cleanup();
      useCastStore.getState().setCast({ status: "off", device: null, requestSession: null });
    };
  }, []);

  return null;
}
