import { json, type LinkDescriptor, type LinksFunction } from "@remix-run/node";
import type { ShouldRevalidateFunction } from "@remix-run/react";
import { Eyebrow } from "~/components/ui/Eyebrow";
import {
  isRouteErrorResponse,
  Link,
  Links,
  Meta,
  Outlet,
  Scripts,
  ScrollRestoration,
  useLocation,
  useMatches,
  useNavigation,
  useRouteError,
} from "@remix-run/react";
import { type ReactNode, useCallback, useEffect, useRef } from "react";
import { useIsomorphicLayoutEffect } from "~/hooks/useIsomorphicLayoutEffect";
import { usePlayerStore } from "~/state/playerStore";
import { useRoomStore } from "~/state/roomStore";
import { mediaSessionFieldsFor } from "~/utils/mediaSessionMetadata";
import { rehydratePersistedStores } from "~/utils/zustand-lite";
import {
  isStationTemporarilyUnavailable,
  useStationAvailabilityStore,
} from "~/state/stationAvailabilityStore";
import {
  isMixedContentStream,
  prefersLowBitrate,
  upgradeHttpToHttps,
} from "~/utils/streamHeuristics";
import {
  canPlayNativeHls,
  destroyHlsFor,
  HLS_JS_ENABLED,
  hlsFailureReason,
  hlsFor,
  isHlsPending,
  isHlsStreamUrl,
  isVideoOnlyHlsLevels,
  rememberHls,
  setHlsPending,
} from "~/utils/hlsPlayback";
import {
  nextProbeTargets,
  pickSkipCandidate,
  shouldSkipBeforePlay,
} from "~/utils/probeAhead";
import {
  canRetryPlayback,
  classifyPlayRejection,
  getRetryDelayMs,
  isMediaClockStalled,
  isPlaybackStalled,
  MAX_PLAYBACK_RECOVERY_ATTEMPTS,
  RETURN_CHECK_DELAY_MS,
  retryStreamUrl,
  shouldResumeOnReturn,
  STALL_CHECK_INTERVAL_MS,
} from "~/utils/playbackRecovery";
import {
  shouldPauseAfterUnexpectedResume,
  shouldStopAfterAudioInterruption,
} from "~/utils/audioInterruption";
import { playbackNoticeCopy } from "~/utils/playbackNoticeCopy";
import { claimDetourFailure } from "~/state/detourStore";
import { isIosDevice, setPlaybackAudioSession } from "~/utils/audioSession";
import stylesheet from "./tailwind.css?url";
import PlayerDock from "~/components/PlayerDock";
import SiteBar from "~/components/SiteBar";
import BandNav from "~/components/BandNav";
import { SiteSeekProvider } from "~/components/radio-passport/SiteSeek";
import { usePlayerNoticeStore } from "~/state/playerNoticeStore";
import type { Station } from "~/types/radio";
import { JourneyBridge } from "~/components/radio-passport/JourneyBridge";
import { ToastChannel } from "~/components/radio-passport/ToastChannel";
import { CastBridge } from "~/components/CastBridge";
import { isCasting, useCastStore } from "~/state/castStore";
import { useAtmosphereStore } from "~/state/atmosphereStore";
import { ATMOSPHERE_BOOT_SCRIPT, ATMOSPHERE_THEME_COLOR } from "~/utils/atmosphere";
import { STALE_BUILD_SCRIPT } from "~/utils/staleBuild";
import { Button, ButtonLink, Chip } from "~/components/ui/Button";
import { KeeperHost } from "~/components/keeper/KeeperHost";
import { TuneBridge } from "~/components/share/TuneBridge";
import { ListenRoomBar } from "~/components/share/ListenRoomBar";
import { EnvLayer } from "~/components/env/EnvLayer";
import { PageViewBridge } from "~/components/usage/PageViewBridge";
import { isKeeperAskEnabled } from "~/services/keeper/flag.server";
import { MOTION_BOOT_SCRIPT } from "~/state/motionStore";
import { LAUNCH_SHADER_BOOT_SCRIPT } from "~/components/launch/launchShaderModel";
import { LaunchShaderOverlay } from "~/components/launch/LaunchShaderOverlay";
import { AndroidAppBanner } from "~/components/AndroidAppBanner";

/** Public flags only. The keeper's ask flag is not a secret; keys stay server-side. */
export const loader = () => json({ keeperAskEnabled: isKeeperAskEnabled() });

/** Flags are read once per visit; page navigations never re-run this loader. */
export const shouldRevalidate: ShouldRevalidateFunction = () => false;

export const links: LinksFunction = () => [
  { rel: "stylesheet", href: stylesheet },
  // The near sprite is the home's largest paint: start it with the document,
  // not after hydration.
  {
    rel: "preload",
    as: "image",
    type: "image/webp",
    href: "/env/band-near.webp",
    // React 18 has no fetchPriority prop; the lowercase attribute is what ships.
    fetchpriority: "high",
  } as LinkDescriptor,
  // Our own copies of the three typefaces: no request ever leaves for Google.
  { rel: "stylesheet", href: "/fonts/site/fonts.css" },
  ...[
    "Newsreader-italic-400-latin",
    "Newsreader-normal-400-latin",
    "SchibstedGrotesk-normal-400-latin",
    "AzeretMono-normal-400-latin",
  ].map((name) => ({
    rel: "preload",
    as: "font" as const,
    type: "font/woff2",
    href: `/fonts/site/${name}.woff2`,
    crossOrigin: "anonymous" as const,
  })),
  { rel: "icon", type: "image/svg+xml", href: "/elsewhere-favicon.svg" },
  { rel: "icon", type: "image/png", sizes: "48x48", href: "/icons/favicon-48.png" },
  { rel: "icon", type: "image/png", sizes: "32x32", href: "/icons/favicon-32.png" },
  { rel: "apple-touch-icon", sizes: "180x180", href: "/icons/apple-touch-icon.png" },
  { rel: "manifest", href: "/manifest.json" },
];

function Document({
  children,
  title,
}: {
  children: ReactNode;
  title?: string;
}) {
  // A page with its own social card (a ticket, /t/<uuid>) says so in its
  // handle; the house card then stays out of the way, since crawlers read the
  // first og:image they meet.
  const ownCard = useMatches().some(
    (match) => (match.handle as { socialCard?: boolean } | undefined)?.socialCard,
  );
  return (
    <html lang="en" className="min-h-full" suppressHydrationWarning>
      <head>
        <meta charSet="utf-8" />
        <meta
          name="viewport"
          content="width=device-width, initial-scale=1, viewport-fit=cover, interactive-widget=resizes-content"
        />
        <meta name="theme-color" content={ATMOSPHERE_THEME_COLOR.night} />
        <script dangerouslySetInnerHTML={{ __html: STALE_BUILD_SCRIPT }} />
        <script
          dangerouslySetInnerHTML={{ __html: ATMOSPHERE_BOOT_SCRIPT }}
        />
        <script dangerouslySetInnerHTML={{ __html: MOTION_BOOT_SCRIPT }} />
        <script dangerouslySetInnerHTML={{ __html: LAUNCH_SHADER_BOOT_SCRIPT }} />
        <link rel="icon" href="/elsewhere-favicon.svg" type="image/svg+xml" />
        <link rel="apple-touch-icon" href="/icons/apple-touch-icon.png" />
        <meta
          name="description"
          content="Elsewhere: live radio from someone else's now. Land in a city, stay long enough to be stamped."
        />
        {/* Social card defaults; routes override only title/description/url.
            The still is rendered from scripts/og-still.html (render-og.mjs). */}
        <meta property="og:site_name" content="Elsewhere" />
        <meta property="og:type" content="website" />
        {ownCard ? null : (
          <>
            <meta
              property="og:image"
              content="https://elsewheremusic.com/elsewhere-og.jpg"
            />
            <meta property="og:image:width" content="1200" />
            <meta property="og:image:height" content="630" />
            <meta
              property="og:image:alt"
              content="Elsewhere — You are not here. Live radio from cities that are awake without you."
            />
            <meta name="twitter:card" content="summary_large_image" />
          </>
        )}
        {title ? <title>{title}</title> : null}
        <Meta />
        <Links />
      </head>
      <body
        className="min-h-screen text-[var(--ew-bone)] bg-[var(--ew-ink)]"
        style={{ background: "var(--ew-ink)" }}
        suppressHydrationWarning
      >
        {children}
        <ScrollRestoration />
        <Scripts />
      </body>
    </html>
  );
}

/**
 * The standard chrome: site bar, page frame, dock, band, keeper, light and the
 * audio bridge. Every screen, errors and 404s included, renders inside it, so
 * the top bar never vanishes and the music never stops on a bad route.
 */
function Shell({ children, title }: { children: ReactNode; title?: string }) {
  const previousTitleRef = useRef("Elsewhere");
  const navigation = useNavigation();
  const location = useLocation();
  const isNavigating = navigation.state !== "idle";

  // Parent layout effect runs before PlayerDock can persist a null snapshot.
  // Restores nowPlaying + queue; does not autoplay (isPlaying is not persisted).
  useIsomorphicLayoutEffect(() => {
    rehydratePersistedStores();
  }, []);

  useEffect(() => {
    if (typeof document === "undefined") return;

    const DEFAULT_TITLE = "Elsewhere";
    const AWAY_TITLE = "Elsewhere — still elsewhere";
    const establishTitle = document.title || DEFAULT_TITLE;
    previousTitleRef.current = establishTitle;

    if (!document.title) {
      document.title = establishTitle;
    }

    const handleVisibility = () => {
      if (document.hidden) {
        previousTitleRef.current = document.title || DEFAULT_TITLE;
        document.title = AWAY_TITLE;
      } else {
        document.title = previousTitleRef.current || DEFAULT_TITLE;
      }
    };

    document.addEventListener("visibilitychange", handleVisibility);

    return () => {
      document.removeEventListener("visibilitychange", handleVisibility);
      document.title = previousTitleRef.current || DEFAULT_TITLE;
    };
  }, []);

  const onTheater = location.pathname === "/listen";
  const onHome = ["/", "/atlas", "/passport"].includes(location.pathname);
  const onSpread =
    location.pathname.startsWith("/artist/") ||
    location.pathname.startsWith("/genre/");
  const onShell = onTheater || onHome;

  // The home and the desk are fixed-height shells with the site bar on top. On
  // iPhone Safari the keyboard (or a focus jump) can slide the whole shell up and
  // leave the bar out of view. Once nothing is being typed into, put it back.
  useEffect(() => {
    if (!onShell) return;
    const frame = document.querySelector<HTMLElement>(".ew-frame");
    let timer = 0;
    const typing = () => {
      const el = document.activeElement;
      return el instanceof HTMLInputElement || el instanceof HTMLTextAreaElement;
    };
    const restore = () => {
      if (typing()) return;
      if (window.scrollY !== 0) window.scrollTo(0, 0);
      if (frame && frame.scrollTop !== 0) frame.scrollTop = 0;
    };
    const later = () => {
      window.clearTimeout(timer);
      timer = window.setTimeout(restore, 120);
    };
    // Coming back to a shell (a route change, or the browser's back/forward cache)
    // must never land with the bar scrolled away.
    restore();
    window.addEventListener("pageshow", later);
    window.addEventListener("scroll", later, { passive: true });
    frame?.addEventListener("scroll", later, { passive: true });
    document.addEventListener("focusout", later);
    window.visualViewport?.addEventListener("resize", later);
    return () => {
      window.clearTimeout(timer);
      window.removeEventListener("pageshow", later);
      window.removeEventListener("scroll", later);
      frame?.removeEventListener("scroll", later);
      document.removeEventListener("focusout", later);
      window.visualViewport?.removeEventListener("resize", later);
    };
  }, [onShell, location.pathname]);

  return (
    <Document title={title}>
      <>
        <SiteSeekProvider>
        <div
          className={
            onShell
              ? `ew-frame${onTheater ? " is-theater-frame" : " is-home-frame"}`
              : onSpread
                ? "ew-frame is-spread-frame"
                : undefined
          }
        >
        <AndroidAppBanner />
        <SiteBar />
        {isNavigating && (
          <div className="ew-passage-bar" aria-hidden="true">
            <i />
          </div>
        )}

        {/* No key={pathname} here on purpose: keying the Outlet wrapper
            unmounts the whole page on every home/theater crossing, wiping
            globe spin, scroll, and intent state (felt as a page refresh).
            Arrive animations own their own per-element keys instead. */}
        <div
          className={`ew-page w-full${onTheater ? " is-theater" : ""}${onHome ? " is-home" : ""}${onSpread ? " is-spread-page" : ""}`}
          style={{
            paddingBottom: onTheater
              ? "var(--player-dock-clearance, 0px)"
              : onHome
                ? // The home scrolls inside its own column and measures the
                  // dock and band itself (--home-floor), like the desk.
                  "0px"
                : "calc(var(--player-dock-clearance, 0px) + 1.5rem)",
          }}
        >
          {children}
        </div>
        <EnvLayer />
        </div>
        </SiteSeekProvider>

        <PlayerDock />
        {/* The keeper floats above the dock (never in its row) and owns the
            one keeper sheet. It reads the Room and never touches playback. */}
        <KeeperHost />
            <TuneBridge />
            <ListenRoomBar />
        {/* Phone band: fixed at the root beside the dock, outside the sticky
            header and the overflow-hidden frame, so WebKit keeps painting it
            while the Atlas veil stands. */}
        <BandNav variant="band" />
        <JourneyBridge />
        <PageViewBridge />
        <ToastChannel />
        <AtmosphereBridge />
        <GlobalAudioBridge />
        <CastBridge />
        <LaunchShaderOverlay />
      </>
    </Document>
  );
}

export default function App() {
  const matches = useMatches();
  // The embed and the private /admin console stand alone: no site bar, dock,
  // Keeper, app banner or phone band.
  const isBare = matches.some((match) => {
    const handle = match.handle as { embed?: boolean; admin?: boolean } | undefined;
    return handle?.embed === true || handle?.admin === true;
  });
  if (isBare) {
    return (
      <Document>
        <Outlet />
      </Document>
    );
  }
  return (
    <Shell>
      <Outlet />
    </Shell>
  );
}

export function ErrorBoundary() {
  const error = useRouteError();

  let title = "Something went wrong";
  let message =
    "The page hit an unexpected problem. You can jump back home or try reloading this route.";
  let statusLabel = "Application error";
  let details: string | null = null;

  if (isRouteErrorResponse(error)) {
    title = `${error.status} ${error.statusText}`;
    statusLabel = "Request error";
    if (error.status === 404) {
      message =
        "That room is not on the map.";
    } else if (typeof error.data === "string" && error.data.trim()) {
      message = error.data;
    } else {
      message =
        "The route failed to load correctly. Try going back home and re-entering this view.";
    }
  } else if (error instanceof Error) {
    message = error.message || message;
    details = error.stack ?? null;
  }

  if (isRouteErrorResponse(error) && error.status === 404) {
    return (
      <Shell title="404 | Elsewhere">
        <NotFoundEasterEgg title={title} message={message} />
      </Shell>
    );
  }

  return (
    <Shell title={`${title} | Elsewhere`}>
      <div className="min-h-screen bg-ink px-6 py-10 text-bone">
        <div className="mx-auto flex min-h-[calc(100dvh-5rem)] max-w-3xl items-center">
          <div className="w-full">
            <Eyebrow tone="foil">{statusLabel}</Eyebrow>
            <h1 className="ew-coverline mt-6">{title}</h1>
            <p className="rp-lede mt-4">{message}</p>
            <div className="mt-8 flex flex-wrap gap-3">
              <ButtonLink to="/" variant="land" kicker="EW · Return" prefetch="intent">
                Back to Elsewhere
              </ButtonLink>
              <Chip onClick={() => window.location.reload()}>Reload</Chip>
            </div>
            {details ? (
              <details className="mt-8 border border-[var(--ew-rule)] bg-leather p-4 text-sm text-dust">
                <summary className="cursor-pointer text-bone">
                  Technical details
                </summary>
                <pre className="mt-3 overflow-x-auto whitespace-pre-wrap break-words font-mono text-[13px] leading-6">
                  {details}
                </pre>
              </details>
            ) : null}
          </div>
        </div>
      </div>
    </Shell>
  );
}

function NotFoundEasterEgg({
  title,
  message,
}: {
  title: string;
  message: string;
}) {
  return (
    <main className="not-found-easter-egg relative min-h-screen overflow-hidden px-6 py-10 text-bone">
      <div className="not-found-easter-egg__pattern" aria-hidden="true" />
      <section className="relative z-10 mx-auto flex min-h-[calc(100dvh-5rem)] w-full max-w-3xl flex-col items-start justify-center">
        <Eyebrow tone="foil">Lost</Eyebrow>
        <h1 className="ew-coverline mt-4">{title}</h1>
        <p className="rp-lede mt-4 max-w-xl">{message}</p>
        <ButtonLink to="/" variant="land" kicker="EW · Return" className="mt-8" prefetch="intent">
          Back to Elsewhere
        </ButtonLink>
      </section>
    </main>
  );
}

function AtmosphereBridge() {
  const hydrate = useAtmosphereStore((state) => state.hydrate);

  useEffect(() => {
    hydrate();
  }, [hydrate]);

  return null;
}

function GlobalAudioBridge() {
  const audioRef = useRef<HTMLAudioElement | null>(null);
  const expectedSourceChangeRef = useRef(false);
  const interruptionConfirmedRef = useRef(false);
  /** Last time the element made progress; the stall watchdog reads it. */
  const lastProgressAtRef = useRef(0);
  /** True once the current source has actually played, so failure copy stays honest. */
  const playedCurrentSourceRef = useRef(false);
  const nowPlayingRef =
    useRef<ReturnType<typeof usePlayerStore.getState>["nowPlaying"]>(null);
  const retryRef = useRef<{
    stationId: string | null;
    attempts: number;
    timer: number | null;
  }>({
    stationId: null,
    attempts: 0,
    timer: null,
  });
  const autoSkipRef = useRef<{ lastSkipAt: number; recentFailures: number[] }>({
    lastSkipAt: 0,
    recentFailures: [],
  });
  const silentHintRef = useRef(false);
  /**
   * The station the OS stopped while the page was away (screen locked). It is
   * started again when the listener returns, unless they acted in between.
   */
  const parkedStationRef = useRef<string | null>(null);
  const probePatchesRef = useRef<Record<string, Station["probeStatus"]>>({});
  const setAudioElement = usePlayerStore((state) => state.setAudioElement);
  // Lock screen: the Room's song and cover (used only while the Room is the station on).
  const roomStationId = useRoomStore((state) => state.room.stationId);
  const roomTrack = useRoomStore((state) => state.room.signal.track);
  const roomCover = useRoomStore((state) => state.room.plate);
  const setIsPlaying = usePlayerStore((state) => state.setIsPlaying);
  const setIsBuffering = usePlayerStore((state) => state.setIsBuffering);
  const setAudioLevel = usePlayerStore((state) => state.setAudioLevel);
  const isPlaying = usePlayerStore((state) => state.isPlaying);
  const nowPlaying = usePlayerStore((state) => state.nowPlaying);
  /** A speaker has the room (Google Cast): this element stays empty. */
  const casting = useCastStore((state) => state.status === "connected");
  const queue = usePlayerStore((state) => state.queue);
  const currentStationIndex = usePlayerStore(
    (state) => state.currentStationIndex
  );
  const startStation = usePlayerStore((state) => state.startStation);
  const playPause = usePlayerStore((state) => state.playPause);
  const stop = usePlayerStore((state) => state.stop);
  const markFailed = useStationAvailabilityStore((state) => state.markFailed);
  const clearFailure = useStationAvailabilityStore(
    (state) => state.clearFailure
  );
  const setNotice = usePlayerNoticeStore((state) => state.setNotice);
  const recordSkippedStation = usePlayerStore(
    (state) => state.recordSkippedStation
  );

  const clearRetryTimer = useCallback(() => {
    const active = retryRef.current.timer;
    if (active !== null && typeof window !== "undefined") {
      window.clearTimeout(active);
    }
    retryRef.current.timer = null;
  }, []);

  const normalizeStreamUrl = useCallback((url?: string | null) => {
    if (!url) return "";
    const trimmed = url.trim();
    const lower = trimmed.toLowerCase();
    if (
      !trimmed ||
      ["null", "undefined", "n/a", "na", "-", "0"].includes(lower)
    )
      return "";
    try {
      const candidate = trimmed.startsWith("//")
        ? `${window.location.protocol}${trimmed}`
        : trimmed;
      const parsed = new URL(candidate, window.location.origin);
      if (parsed.protocol === "http:" || parsed.protocol === "https:") {
        return window.location.protocol === "https:" && parsed.protocol === "http:"
          ? upgradeHttpToHttps(parsed.href)
          : parsed.href;
      }
      return "";
    } catch {
      return "";
    }
  }, []);

  const noteHttpOnlyStream = useCallback(
    (station: Station | null) => {
      if (!station || playedCurrentSourceRef.current) return;
      const url = station.streamUrl ?? station.url ?? "";
      if (!isMixedContentStream(url, window.location.protocol)) return;
      setNotice({
        kind: "info",
        message: playbackNoticeCopy("http-only"),
        durationMs: 6000,
      });
    },
    [setNotice]
  );

  const autoSkipToNext = useCallback(
    (
      failedStation: Station | null,
      _reason: Parameters<typeof markFailed>[1]
    ) => {
      // This trip explains its own failure and keeps the way back. A skip here
      // would put some other station on the dial and call it the destination.
      if (failedStation && claimDetourFailure(failedStation.uuid)) return;

      const now = Date.now();
      const guard = autoSkipRef.current;
      if (now - guard.lastSkipAt < 800) return;
      guard.lastSkipAt = now;

      // Avoid infinite spin if a bunch of stations fail quickly.
      guard.recentFailures = guard.recentFailures.filter(
        (ts) => now - ts < 20_000
      );
      guard.recentFailures.push(now);
      if (guard.recentFailures.length >= 4) {
        setNotice({
          kind: "error",
          message: playbackNoticeCopy("too-many-failures"),
          durationMs: 6000,
        });
        return;
      }

      const state = usePlayerStore.getState();
      const availability = useStationAvailabilityStore.getState().failuresById;
      const currentQueue = state.queue;

      if (currentQueue.length <= 1) {
        // Keep the current station displayed even if it failed
        state.setIsPlaying(false);
        setNotice({
          kind: "warning",
          message: playbackNoticeCopy("queue-empty"),
        });
        return;
      }

      const startIndex = Math.max(0, state.currentStationIndex);
      const pinnedId = state.nowPlaying?.uuid ?? null;
      const protocol =
        typeof window !== "undefined" ? window.location.protocol : "https:";

      const connection =
        typeof navigator !== "undefined"
          ? (
              navigator as Navigator & {
                connection?: { saveData?: boolean; effectiveType?: string };
              }
            ).connection
          : null;

      const candidate = pickSkipCandidate({
        queue: currentQueue,
        startIndex,
        pinnedId,
        protocol,
        now,
        unavailable: (uuid, at) =>
          isStationTemporarilyUnavailable(availability[uuid], at),
        probes: probePatchesRef.current,
        saveData: prefersLowBitrate(connection),
      });

      if (!candidate) {
        // Keep the current nowPlaying station (even if failed) so player doesn't disappear
        state.setIsPlaying(false);
        setNotice({
          kind: "warning",
          message: playbackNoticeCopy("queue-empty"),
          durationMs: 5000,
        });
        return;
      }

      if (failedStation?.uuid) {
        recordSkippedStation(failedStation.uuid);
      }
      setNotice({
        kind: "warning",
        message: playbackNoticeCopy("skip"),
        durationMs: 4500,
      });

      state.startStation(candidate, { preserveQueue: true, autoPlay: true, automatic: true });
    },
    [recordSkippedStation, setNotice]
  );

  /**
   * Start the current station's stream over. A drained hls.js live buffer
   * resumes loading and jumps to the live edge (the old playhead has fallen
   * out of the window); a plain stream or native HLS reloads its source.
   */
  const restartSource = useCallback(
    (station: Station, token: string): boolean => {
      const audio = audioRef.current;
      if (!audio || isCasting()) return false;
      const streamUrl = normalizeStreamUrl(
        station.streamUrl ?? station.url ?? ""
      );
      if (!streamUrl) return false;
      lastProgressAtRef.current = Date.now();
      const hls = hlsFor(audio);
      if (hls && isHlsStreamUrl(streamUrl)) {
        hls.startLoad();
        const live = hls.liveSyncPosition;
        if (typeof live === "number" && Number.isFinite(live)) {
          try {
            audio.currentTime = live;
          } catch {
            // Not seekable yet; hls.js seeks to the edge once loaded.
          }
        }
        return true;
      }
      // hls.js is still loading the manifest and starts playback itself.
      if (isHlsPending(audio)) return true;
      expectedSourceChangeRef.current = true;
      playedCurrentSourceRef.current = false;
      audio.src = retryStreamUrl(streamUrl, token);
      audio.load();
      return true;
    },
    [normalizeStreamUrl]
  );

  // A screen lock can cut the network for minutes. Park this station and
  // let the visibility handler restart it instead of skipping in silence.
  const parkForReturn = useCallback((station: Station) => {
    parkedStationRef.current = station.uuid;
    clearRetryTimer();
    setIsBuffering(false);
    setIsPlaying(false);
  }, [clearRetryTimer, setIsBuffering, setIsPlaying]);

  const finishPlaybackFailure = useCallback(
    (station: Station, reason: Parameters<typeof markFailed>[1]) => {
      if (claimDetourFailure(station.uuid)) return;
      if (document.hidden && canRetryPlayback(reason)) {
        parkForReturn(station);
        return;
      }
      setIsBuffering(false);
      setIsPlaying(false);
      markFailed(station.uuid, reason);
      autoSkipToNext(station, reason);
    },
    [autoSkipToNext, markFailed, parkForReturn, setIsBuffering, setIsPlaying]
  );

  const playbackBlocked = useCallback(() => {
    setIsBuffering(false);
    setIsPlaying(false);
    setNotice({
      kind: "info",
      message: playbackNoticeCopy("tap-play"),
      durationMs: 4000,
    });
  }, [setIsBuffering, setIsPlaying, setNotice]);

  const tryPlaybackRecovery = useCallback(
    function recover(station: Station, reason: Parameters<typeof markFailed>[1]): boolean {
      const state = usePlayerStore.getState();
      const audio = audioRef.current;
      if (!audio || !state.isPlaying || state.nowPlaying !== station || !canRetryPlayback(reason)) {
        return false;
      }

      const retryState = retryRef.current;
      if (retryState.stationId !== station.uuid) {
        clearRetryTimer();
        retryState.stationId = station.uuid;
        retryState.attempts = 0;
      }
      // A single failure can fire both the element's error and the play
      // promise rejection. Keep the first scheduled retry and its budget.
      if (retryState.timer !== null) return true;
      if (retryState.attempts >= MAX_PLAYBACK_RECOVERY_ATTEMPTS) return false;

      const retryAttempt = ++retryState.attempts;
      const delay = getRetryDelayMs(retryAttempt);
      const stillWanted = () => {
        const current = usePlayerStore.getState();
        return current.isPlaying &&
          current.nowPlaying === station &&
          current.playbackGeneration === state.playbackGeneration &&
          !isCasting();
      };
      setIsBuffering(true);
      setNotice({
        kind: "info",
        message: playbackNoticeCopy("retrying", {
          attempt: retryAttempt,
          maxAttempts: MAX_PLAYBACK_RECOVERY_ATTEMPTS,
        }),
        durationMs: Math.max(2500, delay + 1200),
      });

      retryState.timer = window.setTimeout(() => {
        retryState.timer = null;
        if (!stillWanted()) return;
        if (!restartSource(station, `${Date.now()}-${retryAttempt}`)) {
          finishPlaybackFailure(station, reason);
          return;
        }
        if (isHlsPending(audio)) return;
        const source = audio.src;
        void audio.play().catch((error: unknown) => {
          if (!stillWanted() || audio.src !== source) return;
          const kind = classifyPlayRejection(error);
          if (kind === "blocked") playbackBlocked();
          if (kind === "stream" && !hlsFor(audio) && !recover(station, reason)) {
            finishPlaybackFailure(station, reason);
          }
        });
      }, delay);

      return true;
    },
    [clearRetryTimer, finishPlaybackFailure, playbackBlocked, restartSource, setIsBuffering, setNotice]
  );

  useEffect(() => {
    const element = audioRef.current;
    if (element) {
      element.autoplay = false;
      element.preload = "none";
    }
    setAudioElement(element ?? null);

    return () => {
      clearRetryTimer();
      setAudioElement(null);
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  useEffect(() => {
    const audio = audioRef.current;
    if (!audio) return;

    const handleEnded = () => {
      setIsBuffering(false);
      setIsPlaying(false);
    };
    const handleWaiting = () => {
      if (usePlayerStore.getState().isPlaying) setIsBuffering(true);
    };
    const handleLoadStart = () => {
      if (usePlayerStore.getState().isPlaying) setIsBuffering(true);
    };
    const handleProgress = () => {
      lastProgressAtRef.current = Date.now();
    };
    /** The element's own clock, for stall checks that timers cannot fake. */
    const mediaClock = { time: 0, advanceAt: 0 };
    const resetMediaClock = () => {
      mediaClock.time = audio.currentTime;
      mediaClock.advanceAt = Date.now();
    };
    // A stalled hls.js stream is a drained live buffer, not a missing HLS
    // stack: it is worth a reload before the station counts as failed.
    const stallReason = (url: string): Parameters<typeof markFailed>[1] => {
      if (isMixedContentStream(url, window.location.protocol)) {
        return "mixed_content";
      }
      if (hlsFor(audio)) return "timeout";
      return (
        hlsFailureReason({
          isHls: isHlsStreamUrl(url),
          nativeHls: canPlayNativeHls(audio),
        }) ?? "timeout"
      );
    };
    const maybeShowSilentSwitchHint = () => {
      if (silentHintRef.current || !isIosDevice()) return;
      silentHintRef.current = true;
      try {
        if (window.sessionStorage.getItem("elsewhere.silentHintShown")) return;
        window.sessionStorage.setItem("elsewhere.silentHintShown", "1");
      } catch {
        // No storage: the in-memory guard still keeps it to once per session.
      }
      setNotice({
        kind: "info",
        message: playbackNoticeCopy("silent-switch"),
        durationMs: 6000,
      });
    };
    const handleError = () => {
      if (isCasting()) return;
      // hls.js owns the media element while it is attached; it reports its own
      // fatal errors after its recovery attempts.
      if (hlsFor(audio)) return;
      // MEDIA_ERR_ABORTED is our own pause or source swap, not a dead station.
      if (audio.error?.code === 1) return;
      const { isPlaying: playbackIntent, nowPlaying: current } = usePlayerStore.getState();
      if (!playbackIntent || !current || current !== nowPlayingRef.current) return;
      // A failed detour has its own way back and must never advance the queue.
      if (claimDetourFailure(current.uuid)) return;
      const url = current.streamUrl ?? current.url ?? "";
      const reason = isMixedContentStream(url, window.location.protocol)
        ? "mixed_content"
        : hlsFailureReason({
            isHls: isHlsStreamUrl(url),
            nativeHls: canPlayNativeHls(audio),
          }) ?? "audio_error";
      noteHttpOnlyStream(current);
      if (tryPlaybackRecovery(current, reason)) return;
      finishPlaybackFailure(current, reason);
    };
    const handlePlaying = () => {
      if (!usePlayerStore.getState().isPlaying) return;
      setIsBuffering(false);
      expectedSourceChangeRef.current = false;
      playedCurrentSourceRef.current = true;
      lastProgressAtRef.current = Date.now();
      const current = nowPlayingRef.current;
      if (!current) return;
      clearFailure(current.uuid);
      autoSkipRef.current.recentFailures = [];
      clearRetryTimer();
      retryRef.current.stationId = current.uuid;
      retryRef.current.attempts = 0;
      maybeShowSilentSwitchHint();
    };

    // The system can pause the audio without us asking: a phone call, Siri,
    // another app taking the session, a Bluetooth disconnect. Give deliberate
    // source swaps a moment to finish, then treat a same-station pause as the
    // listener's new playback intent. If iOS resumes that source on its own,
    // handleResumed pauses it again instead of promoting the resume to intent.
    let pauseCheck: number | undefined;
    let previousPlaybackIntent = usePlayerStore.getState().isPlaying;
    const unsubscribeFromPlaybackIntent = usePlayerStore.subscribe(() => {
      const nextPlaybackIntent = usePlayerStore.getState().isPlaying;
      const wasPlaying = previousPlaybackIntent;
      previousPlaybackIntent = nextPlaybackIntent;
      if (wasPlaying && !nextPlaybackIntent) {
        window.clearTimeout(pauseCheck);
        clearRetryTimer();
        setIsBuffering(false);
      }
      if (!wasPlaying && nextPlaybackIntent) {
        window.clearTimeout(pauseCheck);
        interruptionConfirmedRef.current = false;
        lastProgressAtRef.current = Date.now();
        mediaClock.advanceAt = 0;
        // Play on a station the OS stopped: its old source is dead or stale,
        // so start the stream over before the play effect calls play().
        const current = nowPlayingRef.current;
        const parked = parkedStationRef.current;
        parkedStationRef.current = null;
        if (current && parked === current.uuid) {
          retryRef.current.stationId = current.uuid;
          retryRef.current.attempts = 0;
          restartSource(current, `${Date.now()}-resume`);
        }
      }
    });
    const handlePause = () => {
      // Emptying the element for a speaker is not the listener pausing.
      if (audio.ended || audio.error || retryRef.current.timer !== null || isCasting()) return;
      if (expectedSourceChangeRef.current) {
        expectedSourceChangeRef.current = false;
        return;
      }
      const stateAtPause = usePlayerStore.getState();
      if (!stateAtPause.isPlaying) return;
      const stationAtPause = stateAtPause.nowPlaying?.uuid ?? null;
      const sourceAtPause = audio.currentSrc || audio.src;
      window.clearTimeout(pauseCheck);
      pauseCheck = window.setTimeout(() => {
        const stateNow = usePlayerStore.getState();
        if (
          audio.paused && !audio.error && retryRef.current.timer === null &&
          shouldStopAfterAudioInterruption({
            playbackIntent: stateNow.isPlaying,
            stationAtPause,
            stationNow: stateNow.nowPlaying?.uuid ?? null,
            sourceAtPause,
            sourceNow: audio.currentSrc || audio.src,
          })
        ) {
          interruptionConfirmedRef.current = true;
          // Android stops the element behind a locked screen (battery saver,
          // a call, OEM background limits). Remember it, so returning to the
          // page brings the station back. iOS keeps its own interruption rules.
          if (document.hidden && !isIosDevice()) {
            parkedStationRef.current = stationAtPause;
          }
          setIsBuffering(false);
          setIsPlaying(false);
        }
      }, 300);
    };
    const handleResumed = () => {
      if (
        !audio.paused &&
        shouldPauseAfterUnexpectedResume({
          interruptionConfirmed: interruptionConfirmedRef.current,
          playbackIntent: usePlayerStore.getState().isPlaying,
        })
      ) {
        audio.pause();
      }
    };

    // A live stream that dies has no `error`: on mobile a WiFi→LTE switch or a
    // tunnel often leaves the element "playing" but silent. Watch progress and
    // retry once; if the retry budget is spent, skip like any other failure.
    // Behind a locked screen timers throttle, so there the element's own clock
    // decides, and a spent budget parks the station instead of skipping.
    const stallCheck = window.setInterval(() => {
      const current = nowPlayingRef.current;
      const stateNow = usePlayerStore.getState();
      if (!current || !stateNow.isPlaying || audio.paused || isHlsPending(audio) || isCasting()) {
        mediaClock.advanceAt = 0;
        return;
      }
      const now = Date.now();
      if (!mediaClock.advanceAt || audio.currentTime !== mediaClock.time) {
        resetMediaClock();
      }
      const url = current.streamUrl ?? current.url ?? "";

      if (document.hidden) {
        if (
          !isMediaClockStalled({
            isPlaying: stateNow.isPlaying,
            currentTime: audio.currentTime,
            lastCurrentTime: mediaClock.time,
            lastAdvanceAt: mediaClock.advanceAt,
            now,
          })
        ) {
          return;
        }
        resetMediaClock();
        const reason = stallReason(url);
        if (tryPlaybackRecovery(current, reason)) return;
        parkForReturn(current);
        return;
      }

      if (
        !isPlaybackStalled({
          isPlaying: stateNow.isPlaying,
          paused: audio.paused,
          hidden: document.hidden,
          lastProgressAt: lastProgressAtRef.current,
          now,
        })
      ) {
        return;
      }
      lastProgressAtRef.current = now;
      const reason = stallReason(url);
      if (tryPlaybackRecovery(current, reason)) return;
      finishPlaybackFailure(current, reason);
    }, STALL_CHECK_INTERVAL_MS);

    // Coming back onto a network: give the station a fresh retry budget.
    const handleOnline = () => {
      if (isCasting()) return;
      const current = nowPlayingRef.current;
      const stateNow = usePlayerStore.getState();
      if (!current || !stateNow.isPlaying) return;
      lastProgressAtRef.current = Date.now();
      if (!audio.paused && audio.readyState >= 2) return;
      retryRef.current.stationId = current.uuid;
      retryRef.current.attempts = 0;
      const url = current.streamUrl ?? current.url ?? "";
      if (tryPlaybackRecovery(current, stallReason(url))) return;
      void audio.play().catch(() => undefined);
    };
    // The listener is back (screen unlocked, tab shown, page unfrozen).
    // Timers throttled while away, so reset the stall clock rather than read
    // that as a stall. Then make sure the station is really playing: start a
    // parked one again, and restart one that drained while the screen was off,
    // without waiting out the full stall window.
    let returnCheck: number | undefined;
    const handleReturn = () => {
      if (document.hidden || isCasting()) return;
      lastProgressAtRef.current = Date.now();
      mediaClock.advanceAt = 0;
      const current = nowPlayingRef.current;
      if (!current) return;
      const stateNow = usePlayerStore.getState();
      if (
        shouldResumeOnReturn({
          parkedStationId: parkedStationRef.current,
          stationNow: current.uuid,
          playbackIntent: stateNow.isPlaying,
        })
      ) {
        // The intent subscription restarts the source; the play effect plays.
        setIsPlaying(true);
        return;
      }
      parkedStationRef.current = null;
      if (!stateNow.isPlaying) return;
      const timeAtReturn = audio.currentTime;
      window.clearTimeout(returnCheck);
      returnCheck = window.setTimeout(() => {
        if (document.hidden || isHlsPending(audio)) return;
        const stateLater = usePlayerStore.getState();
        if (!stateLater.isPlaying) return;
        if (nowPlayingRef.current?.uuid !== current.uuid) return;
        if (!audio.paused && audio.currentTime !== timeAtReturn) return;
        retryRef.current.stationId = current.uuid;
        retryRef.current.attempts = 0;
        if (!restartSource(current, `${Date.now()}-return`)) return;
        void audio.play().catch(() => undefined);
      }, RETURN_CHECK_DELAY_MS);
    };
    // Safari restores from the back/forward cache with the element paused while
    // our playback intent still says playing. Nudge it once; a blocked gesture
    // is left to the dock's Play button.
    const handlePageShow = (event: PageTransitionEvent) => {
      if (!event.persisted || isCasting()) return;
      lastProgressAtRef.current = Date.now();
      const stateNow = usePlayerStore.getState();
      if (!nowPlayingRef.current || !stateNow.isPlaying) return;
      if (audio.paused) void audio.play().catch(() => undefined);
    };

    audio.addEventListener("ended", handleEnded);
    audio.addEventListener("error", handleError);
    audio.addEventListener("waiting", handleWaiting);
    audio.addEventListener("loadstart", handleLoadStart);
    audio.addEventListener("playing", handlePlaying);
    audio.addEventListener("playing", handleResumed);
    audio.addEventListener("pause", handlePause);
    audio.addEventListener("progress", handleProgress);
    audio.addEventListener("timeupdate", handleProgress);
    audio.addEventListener("loadeddata", handleProgress);
    audio.addEventListener("canplay", handleProgress);
    window.addEventListener("online", handleOnline);
    document.addEventListener("visibilitychange", handleReturn);
    document.addEventListener("resume", handleReturn);
    window.addEventListener("pageshow", handlePageShow);

    return () => {
      audio.removeEventListener("ended", handleEnded);
      audio.removeEventListener("error", handleError);
      audio.removeEventListener("waiting", handleWaiting);
      audio.removeEventListener("loadstart", handleLoadStart);
      audio.removeEventListener("playing", handlePlaying);
      audio.removeEventListener("playing", handleResumed);
      audio.removeEventListener("pause", handlePause);
      audio.removeEventListener("progress", handleProgress);
      audio.removeEventListener("timeupdate", handleProgress);
      audio.removeEventListener("loadeddata", handleProgress);
      audio.removeEventListener("canplay", handleProgress);
      window.removeEventListener("online", handleOnline);
      document.removeEventListener("visibilitychange", handleReturn);
      document.removeEventListener("resume", handleReturn);
      window.removeEventListener("pageshow", handlePageShow);
      window.clearInterval(stallCheck);
      window.clearTimeout(returnCheck);
      window.clearTimeout(pauseCheck);
      unsubscribeFromPlaybackIntent();
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [
    clearFailure,
    clearRetryTimer,
    finishPlaybackFailure,
    noteHttpOnlyStream,
    parkForReturn,
    restartSource,
    setNotice,
    setIsPlaying,
    setIsBuffering,
    tryPlaybackRecovery,
  ]);

  useEffect(() => {
    nowPlayingRef.current = nowPlaying;
    clearRetryTimer();
    retryRef.current.stationId = nowPlaying?.uuid ?? null;
    retryRef.current.attempts = 0;
  }, [clearRetryTimer, nowPlaying]);

  useEffect(() => {
    if (typeof navigator === "undefined") return;
    if (!("mediaSession" in navigator)) return;

    const mediaSession = navigator.mediaSession;

    const safeSetHandler = (
      action: MediaSessionAction,
      handler: MediaSessionActionHandler | null
    ) => {
      try {
        mediaSession.setActionHandler(action, handler);
      } catch {
        // Some browsers throw on unsupported actions; ignore.
      }
    };

    // Explicit, not a toggle: while the OS has the element paused but intent
    // still says playing, a lock-screen Pause must not turn into a play.
    safeSetHandler("play", () => {
      if (!usePlayerStore.getState().isPlaying) playPause();
    });
    safeSetHandler("pause", () => {
      const state = usePlayerStore.getState();
      if (state.isPlaying) playPause();
      else state.audioElement?.pause();
    });
    safeSetHandler("stop", () => stop());
    safeSetHandler("previoustrack", () => {
      if (!queue.length) return;
      const currentIndex = Math.max(0, currentStationIndex);
      const prevIndex = (currentIndex - 1 + queue.length) % queue.length;
      const station = queue[prevIndex];
      if (!station) return;
      startStation(station, { preserveQueue: true, autoPlay: true });
    });
    safeSetHandler("nexttrack", () => {
      if (!queue.length) return;
      const currentIndex = Math.max(0, currentStationIndex);
      const nextIndex = (currentIndex + 1) % queue.length;
      const station = queue[nextIndex];
      if (!station) return;
      startStation(station, { preserveQueue: true, autoPlay: true });
    });

    return () => {
      safeSetHandler("play", null);
      safeSetHandler("pause", null);
      safeSetHandler("stop", null);
      safeSetHandler("previoustrack", null);
      safeSetHandler("nexttrack", null);
    };
  }, [queue, currentStationIndex, startStation, playPause, stop]);

  useEffect(() => {
    if (typeof navigator === "undefined") return;
    if (!("mediaSession" in navigator)) return;
    const mediaSession = navigator.mediaSession;

    if (!nowPlaying) {
      mediaSession.metadata = null;
      mediaSession.playbackState = "none";
      return;
    }

    // The song the station sent and its cover, else the station with the
    // opaque round mark (iOS fills transparent artwork with white). Station
    // favicons are not used: they arrive as square boxes with their own colours.
    const ownRoom = roomStationId === nowPlaying.uuid;
    const fields = mediaSessionFieldsFor({
      station: nowPlaying,
      track: ownRoom ? roomTrack : null,
      cover: ownRoom ? roomCover : null,
    });
    mediaSession.metadata = new MediaMetadata(fields);

    mediaSession.playbackState = isPlaying ? "playing" : "paused";
  }, [nowPlaying, isPlaying, roomStationId, roomTrack, roomCover]);

  useEffect(() => {
    const audio = audioRef.current;
    if (!audio) return;

    destroyHlsFor(audio);
    setHlsPending(audio, false);

    if (!nowPlaying) {
      playedCurrentSourceRef.current = false;
      audio.pause();
      audio.removeAttribute("src");
      audio.load();
      return;
    }

    // A speaker plays the station; the page holds no stream of its own, so
    // two copies never run and the phone's data stays with the speaker.
    if (casting) {
      playedCurrentSourceRef.current = false;
      audio.pause();
      audio.removeAttribute("src");
      audio.load();
      return;
    }

    const streamUrl = normalizeStreamUrl(
      nowPlaying.streamUrl ?? nowPlaying.url ?? ""
    );
    if (!streamUrl) {
      playedCurrentSourceRef.current = false;
      audio.pause();
      audio.removeAttribute("src");
      audio.load();
      return;
    }

    const skipReason = shouldSkipBeforePlay(
      nowPlaying,
      window.location.protocol,
      probePatchesRef.current
    );
    if (skipReason) {
      playedCurrentSourceRef.current = false;
      markFailed(nowPlaying.uuid, skipReason);
      setIsPlaying(false);
      audio.pause();
      audio.removeAttribute("src");
      audio.load();
      autoSkipToNext(nowPlaying, skipReason);
      return;
    }

    const needsHlsJs =
      HLS_JS_ENABLED && isHlsStreamUrl(streamUrl) && !canPlayNativeHls(audio);

    if (needsHlsJs) {
      setHlsPending(audio, true);
      let cancelled = false;
      void import("hls.js")
        .then(({ default: Hls }) => {
          if (cancelled || nowPlayingRef.current?.uuid !== nowPlaying.uuid) return;
          if (!Hls.isSupported()) {
            setHlsPending(audio, false);
            const reason = "hls_unsupported";
            setIsPlaying(false);
            markFailed(nowPlaying.uuid, reason);
            autoSkipToNext(nowPlaying, reason);
            return;
          }

          const instance = new Hls({ enableWorker: true, lowLatencyMode: false });
          let recoveredNetwork = false;
          let recoveredMedia = false;
          let bufferedThrough: number | null = null;
          rememberHls(audio, instance);

          const playHls = () => {
            if (!usePlayerStore.getState().isPlaying) return;
            void audio.play().catch((error: unknown) => {
              if (hlsFor(audio) === instance && classifyPlayRejection(error) === "blocked") {
                playbackBlocked();
              }
            });
          };
          instance.on(Hls.Events.MEDIA_ATTACHED, () => {
            if (recoveredMedia && !isHlsPending(audio)) playHls();
          });
          instance.on(Hls.Events.MANIFEST_PARSED, (_event, data) => {
            if (isVideoOnlyHlsLevels(data.levels)) {
              setHlsPending(audio, false);
              destroyHlsFor(audio);
              setIsPlaying(false);
              markFailed(nowPlaying.uuid, "hls_video");
              autoSkipToNext(nowPlaying, "hls_video");
              return;
            }
            setHlsPending(audio, false);
            lastProgressAtRef.current = Date.now();
            playHls();
          });
          instance.on(Hls.Events.FRAG_BUFFERED, (_event, { frag }) => {
            lastProgressAtRef.current = Date.now();
            if (recoveredNetwork || recoveredMedia) {
              // One fragment can succeed while a stream is still failing.
              // Give it another recovery only after two advancing fragments.
              if (frag.duration <= 0) return;
              const end = frag.start + frag.duration;
              if (bufferedThrough !== null && end > bufferedThrough) {
                recoveredNetwork = false;
                recoveredMedia = false;
              }
              bufferedThrough = end;
            }
          });
          instance.on(Hls.Events.ERROR, (_event, data) => {
            if (!data.fatal || hlsFor(audio) !== instance) return;
            bufferedThrough = null;
            if (
              data.type === Hls.ErrorTypes.NETWORK_ERROR &&
              !recoveredNetwork
            ) {
              recoveredNetwork = true;
              instance.startLoad();
              return;
            }
            if (data.type === Hls.ErrorTypes.MEDIA_ERROR && !recoveredMedia) {
              recoveredMedia = true;
              expectedSourceChangeRef.current = true;
              instance.recoverMediaError();
              return;
            }
            // The network went with the screen (Doze, battery saver). Keep the
            // instance, stop, and load again when the listener returns.
            if (
              data.type === Hls.ErrorTypes.NETWORK_ERROR &&
              document.hidden
            ) {
              recoveredNetwork = false;
              parkedStationRef.current = nowPlaying.uuid;
              setIsPlaying(false);
              return;
            }
            setHlsPending(audio, false);
            destroyHlsFor(audio);
            setIsPlaying(false);
            markFailed(nowPlaying.uuid, "hls_js_error");
            autoSkipToNext(nowPlaying, "hls_js_error");
          });

          instance.attachMedia(audio);
          instance.loadSource(streamUrl);
        })
        .catch(() => {
          if (cancelled) return;
          setHlsPending(audio, false);
          setIsPlaying(false);
          markFailed(nowPlaying.uuid, "hls_js_error");
          autoSkipToNext(nowPlaying, "hls_js_error");
        });

      return () => {
        cancelled = true;
        setHlsPending(audio, false);
        destroyHlsFor(audio);
      };
    }

    if (audio.src !== streamUrl) {
      expectedSourceChangeRef.current = true;
      playedCurrentSourceRef.current = false;
      audio.src = streamUrl;
    }
  }, [nowPlaying, normalizeStreamUrl, casting]);

  useEffect(() => {
    if (!nowPlaying || !isPlaying || !queue.length) return;
    const targets = nextProbeTargets(queue, currentStationIndex);
    if (!targets.length) return;
    let cancelled = false;
    void fetch("/api/stations/probe", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        stations: targets.map((station) => ({
          uuid: station.uuid,
          url: station.url,
          streamUrl: station.streamUrl,
        })),
      }),
    })
      .then(async (response) =>
        response.ok
          ? ((await response.json()) as {
              stations?: Array<{
                uuid: string;
                probeStatus?: Station["probeStatus"];
              }>;
            })
          : { stations: [] }
      )
      .then((payload) => {
        if (cancelled) return;
        for (const patch of payload.stations ?? []) {
          if (patch.uuid && patch.probeStatus) {
            probePatchesRef.current[patch.uuid] = patch.probeStatus;
          }
        }
      })
      .catch(() => undefined);
    return () => {
      cancelled = true;
    };
  }, [currentStationIndex, isPlaying, nowPlaying, queue]);

  useEffect(() => {
    const audio = audioRef.current;
    if (!audio) return;

    if (!nowPlaying || casting) {
      audio.pause();
      return;
    }

    if (isPlaying) {
      let active = true;
      const generation = usePlayerStore.getState().playbackGeneration;
      setPlaybackAudioSession();
      // hls.js starts playback from MANIFEST_PARSED; calling play() before the
      // MediaSource is attached would reject and count as a station failure.
      if (isHlsPending(audio)) return;
      void audio
        .play()
        .then(() => {
          clearFailure(nowPlaying.uuid);
        })
        .catch((error: unknown) => {
          const current = usePlayerStore.getState();
          if (
            !active || !current.isPlaying || current.nowPlaying !== nowPlaying ||
            current.playbackGeneration !== generation || isCasting()
          ) return;
          const kind = classifyPlayRejection(error);
          if (kind === "aborted") return;
          if (kind === "blocked") {
            playbackBlocked();
            return;
          }
          if (hlsFor(audio) || claimDetourFailure(nowPlaying.uuid)) return;
          const url = nowPlaying.streamUrl ?? nowPlaying.url ?? "";
          const reason = isMixedContentStream(url, window.location.protocol)
            ? "mixed_content"
            : hlsFailureReason({
                isHls: isHlsStreamUrl(url),
                nativeHls: canPlayNativeHls(audio),
              }) ?? "play_rejected";
          noteHttpOnlyStream(nowPlaying);
          if (tryPlaybackRecovery(nowPlaying, reason)) return;
          finishPlaybackFailure(nowPlaying, reason);
        });
      return () => { active = false; };
    }
    audio.pause();
  }, [
    casting,
    clearFailure,
    finishPlaybackFailure,
    isPlaying,
    noteHttpOnlyStream,
    nowPlaying,
    playbackBlocked,
    tryPlaybackRecovery,
  ]);

  useEffect(() => {
    if (!isPlaying) {
      setAudioLevel(0);
      return;
    }
    setAudioLevel(0.62);
  }, [isPlaying, nowPlaying?.uuid, setAudioLevel]);

  // x-webkit-airplay: Safari may send this element to an AirPlay speaker (the dock's button).
  return <audio ref={audioRef} className="hidden" x-webkit-airplay="allow" />;
}
