import { PlayGlyph } from "~/components/PlayGlyph";
import { useEffect, useRef, useState } from "react";
import { Link, useLocation, useNavigate } from "@remix-run/react";
import {
  freshlyInkedStampIds,
  homeWithPassportHref,
  openPassportNow,
  stampMatchesCity,
  theaterTransportCopy,
} from "~/components/radio-passport/productFlow";
import { useHydrated } from "~/hooks/useHydrated";
import { usePlayerStore } from "~/state/playerStore";
import { canMutateJourney, useJourneyStore } from "~/state/journeyStore";
import { useRoom } from "~/hooks/useRoom";
import { dispatchRequestFor, roomForStation, useRoomStore } from "~/state/roomStore";
import type { DispatchResponse } from "~/types/ai";
import { stationLocation } from "~/components/radio-passport/StationRow";
import { cleanTrackLine } from "~/services/keeper/cleanTitle";
import { useOpenDesk } from "~/hooks/useOpenDesk";
import { CastButton } from "~/components/CastButton";
import { MiniPlayerButton } from "~/components/MiniPlayerButton";
import { useCastStore } from "~/state/castStore";
import { dockSubLine } from "~/utils/castMedia";
import { useAirPlay } from "~/hooks/useAirPlay";
import { useSleepTimer } from "~/hooks/useSleepTimer";
import { useMuted, usePlayerKeys } from "~/hooks/usePlayerKeys";
import { SLEEP_CHOICES, useSleepTimerStore } from "~/state/sleepTimerStore";
import { QrStampIcon, SignalTableIcon } from "~/components/share/RoomIcons";
import { useListenRoomStore } from "~/state/listenRoomStore";
import { useTicketStore } from "~/state/ticketStore";
import { formatClock, solarHourFromLocal, stationLocalDate } from "~/utils/localTime";
import { LikeBurstGlyph } from "~/components/ui/LikeBurstGlyph";
import { PaperPlaneGlyph, useSendPulse } from "~/components/ui/PaperPlaneGlyph";
import { useBurstTrigger } from "~/hooks/useBurstTrigger";

const DOCK_ART_FALLBACK = "/elsewhere-mark.webp";

export function shouldAnimateDock(isPlaying: boolean, reducedMotion: boolean) {
  return isPlaying && !reducedMotion;
}


export default function PlayerDock() {
  const location = useLocation();
  const navigate = useNavigate();
  const openDesk = useOpenDesk(true);
  const mounted = useHydrated();
  const nowPlaying = usePlayerStore((state) => state.nowPlaying);
  const isPlaying = usePlayerStore((state) => state.isPlaying);
  const isBuffering = usePlayerStore((state) => state.isBuffering);
  const queue = usePlayerStore((state) => state.queue);
  const index = usePlayerStore((state) => state.currentStationIndex);
  const startStation = usePlayerStore((state) => state.startStation);
  const togglePlay = usePlayerStore((state) => state.togglePlay);
  const favorites = useJourneyStore((state) => state.favoriteStationIds);
  const hydrated = useJourneyStore((state) => state.hydrated);
  const toggleFavorite = useJourneyStore((state) => state.toggleFavorite);
  const stamps = useJourneyStore((state) => state.stamps);
  const castDevice = useCastStore((state) =>
    state.status === "connected" ? state.device ?? "a speaker" : null
  );
  const castStatus = useCastStore((state) => state.status);
  const requestCast = useCastStore((state) => state.requestSession);
  const roomCode = useListenRoomStore((state) => state.code);
  const roomStatus = useListenRoomStore((state) => state.status);
  const roomListeners = useListenRoomStore((state) => state.listeners);
  const roomActive = Boolean(roomCode && (roomStatus === "live" || roomStatus === "connecting"));
  const [roomBusy, setRoomBusy] = useState(false);
  const audioElement = usePlayerStore((state) => state.audioElement);
  const airplay = useAirPlay(audioElement);
  const sleep = useSleepTimer();
  // Space, the side arrows and M work anywhere while a station is on.
  usePlayerKeys(Boolean(nowPlaying));
  const muted = useMuted(audioElement);
  const startSleep = useSleepTimerStore((state) => state.start);
  const cancelSleep = useSleepTimerStore((state) => state.cancel);
  useRoom(nowPlaying, isPlaying);
  const storedRoom = useRoomStore((state) => state.room);
  const room = roomForStation(storedRoom, nowPlaying?.uuid);
  const deckRef = useRef<HTMLDivElement>(null);
  // The deck is the dock expanded: labeled transport cells (Back / Keep /
  // Play / Next / Passport) that used to live a second life in the theater
  // letter. One transport, one object — the row stays the compact face.
  const [deckOpen, setDeckOpen] = useState(false);
  const [ink, setInk] = useState<number | null>(null);

  useEffect(() => {
    if (!nowPlaying) return;
    const apply = () => {
      const mobile = window.matchMedia("(max-width: 960px)").matches;
      document.documentElement.style.setProperty(
        "--player-dock-clearance",
        mobile ? "108px" : "88px"
      );
    };
    apply();
    const media = window.matchMedia("(max-width: 960px)");
    media.addEventListener("change", apply);
    return () => {
      media.removeEventListener("change", apply);
      document.documentElement.style.removeProperty("--player-dock-clearance");
    };
  }, [nowPlaying]);

  useEffect(() => {
    if (deckRef.current)
      deckRef.current.toggleAttribute("inert", !deckOpen);
  }, [deckOpen ]);

  const city = nowPlaying ? stationLocation(nowPlaying) : "";
  const dockArt = nowPlaying?.favicon?.trim().replace(/^http:\/\//i, "https://") || DOCK_ART_FALLBACK;
  const stamped = nowPlaying
    ? stamps.some((stamp) =>
        stampMatchesCity(stamp, city, nowPlaying.country || "")
      )
    : false;

  // Stamp countdown for the deck ring — read from the ink JourneyBridge
  // writes. The deck stays mounted (one object), inert while closed.
  useEffect(() => {
    if (!nowPlaying || !isPlaying || stamped) {
      setInk(null);
      return;
    }
    const read = () => {
      const raw = getComputedStyle(document.documentElement)
        .getPropertyValue("--stamp-ink")
        .trim();
      if (!raw) {
        setInk(null);
        return;
      }
      const next = Number(raw);
      setInk(Number.isFinite(next) ? Math.min(1, Math.max(0, next)) : null);
    };
    read();
    const timer = window.setInterval(read, 1000);
    return () => window.clearInterval(timer);
  }, [nowPlaying?.uuid, isPlaying, stamped]);

  // Fresh-stamp slam: celebrate only a stamp id that actually appeared while
  // this city is on the dial. A station switch onto an old stamp adds no id,
  // so the beat can never fire for a stay that already happened.
  const seenStampIds = useRef<string[] | null>(null);
  const [freshCity, setFreshCity] = useState<string | null>(null);
  useEffect(() => {
    const ids = stamps.map((stamp) => stamp.id);
    const seen = seenStampIds.current;
    seenStampIds.current = ids;
    if (!seen) return;
    const added = new Set(freshlyInkedStampIds(seen, stamps));
    if (!added.size) return;
    const hit = stamps.some(
      (stamp) => added.has(stamp.id) && stampMatchesCity(stamp, city, nowPlaying?.country || "")
    );
    if (!hit) return;
    setFreshCity(city);
    const timer = window.setTimeout(() => setFreshCity(null), 2600);
    return () => window.clearTimeout(timer);
  }, [stamps, city, nowPlaying?.country]);
  const fresh = freshCity !== null && freshCity === city;
  const keptNow = nowPlaying ? favorites.includes(nowPlaying.uuid) : false;
  const keepBurst = useBurstTrigger(keptNow, nowPlaying?.uuid ?? null);
  const { launched: shareLaunched, launchThen: launchShareThen } = useSendPulse();

  useEffect(() => {
    if (!deckOpen) return;
    const onKey = (event: KeyboardEvent) => {
      if (event.key === "Escape") setDeckOpen(false);
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [deckOpen ]);

  if (!mounted || !nowPlaying) return null;

  const go = (direction: number) => {
    if (!queue.length) return;
    const next = queue[(index + direction + queue.length) % queue.length];
    if (next) startStation(next, { preserveQueue: true, autoPlay: true });
  };

  const track = room.signal.track;
  const trackLine = cleanTrackLine(track);
  const kept = keptNow;
  const buffering = isPlaying && isBuffering && !castDevice;
  const secondsLeft =
    ink === null ? null : Math.max(0, Math.ceil((1 - ink) * 60));
  const stampTitle = fresh
    ? "Freshly inked — this city just stamped itself"
    : stamped
      ? "Stamped"
      : "Stay 60 seconds to ink this city";
  const deckCopy = theaterTransportCopy({
    isPlaying,
    kept,
    stamped,
    secondsLeft,
  });
  const stationDate = stationLocalDate(nowPlaying);
  const stationClock = stationDate ? formatClock(stationDate) : null;
  const dockHour = stationDate ? solarHourFromLocal(stationDate).toLowerCase() : null;

  const openLiveRoom = () => {
    if (roomActive && roomCode && typeof window !== "undefined") {
      const url = `${window.location.origin}/r/${encodeURIComponent(roomCode)}`;
      void navigator.clipboard?.writeText(url).catch(() => undefined);
      useTicketStore.getState().open(nowPlaying, stationClock, "room");
      return;
    }
    setRoomBusy(true);
    void useListenRoomStore
      .getState()
      .startHostRoom(nowPlaying)
      .then((created) => {
        setRoomBusy(false);
        if (!created) return;
        void navigator.clipboard?.writeText(created.url).catch(() => undefined);
        useTicketStore.getState().open(nowPlaying, stationClock, "room");
      })
      .catch(() => setRoomBusy(false));
  };

  const openTicketMode = (mode: "card" | "qr") => {
    useTicketStore.getState().open(nowPlaying, stationClock, mode);
  };

  return (
    <aside
      className={`rp-dock${deckOpen ? " is-open" : ""}`}
      data-buffering={buffering ? "true" : undefined}
      data-hour={dockHour ?? undefined}
      aria-label="Now playing"
    >
      <div className="ew-signal-return" data-active={buffering ? "true" : undefined} aria-hidden="true">
        <svg viewBox="0 0 240 8" preserveAspectRatio="none">
          <defs>
            <linearGradient id="ew-signal-grad" x1="0%" y1="0%" x2="100%" y2="0%">
              <stop offset="0%" stopColor="var(--ew-sig-a)" />
              <stop offset="50%" stopColor="var(--ew-sig-b)" />
              <stop offset="100%" stopColor="var(--ew-sig-a)" />
            </linearGradient>
          </defs>
          <path className="ew-signal-return-track" d="M0 4H240" />
          <path className="ew-signal-return-pulse" d="M0 4H92L98 1L104 7L110 2.2L115 4H240" pathLength={1} />
        </svg>
      </div>
      <span className="sr-only" role="status" aria-live="polite">
        {buffering ? "Tuning station" : ""}
      </span>
      <div ref={deckRef} className="rp-dock-deck" aria-hidden={!deckOpen}>
        <div className="rp-dock-deck-clip">
          <div className="rp-dock-deck-row" role="group" aria-label="Room controls">
            <span className="rp-dock-cell">
              <button
                type="button"
                className="rp-dock-tbtn"
                onClick={() => go(-1)}
                aria-label="Previous station"
                tabIndex={deckOpen ? undefined : -1}
              >
                <svg width="22" height="22" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
                  <path d="M18 5.5v13L9 12l9-6.5Z" />
                  <rect x="5.5" y="5.5" width="2.4" height="13" rx="1" />
                </svg>
              </button>
              <span className="rp-dock-clabel" aria-hidden="true">{deckCopy.back}</span>
            </span>
            <span className={`rp-dock-cell${kept ? " is-on" : ""}`}>
              <button
                type="button"
                className={`rp-dock-tbtn${kept ? " is-on" : ""}`}
                onClick={() =>
                  canMutateJourney(hydrated) && toggleFavorite(nowPlaying.uuid, nowPlaying)
                }
                disabled={!canMutateJourney(hydrated)}
                aria-label={kept ? "Kept — this signal is in your passport" : "Keep this signal"}
                tabIndex={deckOpen ? undefined : -1}
              >
                <LikeBurstGlyph on={kept} bursting={keepBurst} size={20} />
              </button>
              <span className="rp-dock-clabel" aria-hidden="true">{deckCopy.keep}</span>
            </span>
            <span className="rp-dock-cell">
              <button
                type="button"
                className="rp-dock-tplay"
                onClick={togglePlay}
                aria-label={isPlaying ? "Pause" : "Play"}
                tabIndex={deckOpen ? undefined : -1}
              >
                {isPlaying ? (
                  <svg width="17" height="17" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
                    <rect x="6.5" y="4.5" width="4" height="15" rx="1" />
                    <rect x="13.5" y="4.5" width="4" height="15" rx="1" />
                  </svg>
                ) : (
                  <svg width="17" height="17" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
                    <path d="M8 5.5v13L19 12 8 5.5Z" />
                  </svg>
                )}
              </button>
              <span className="rp-dock-clabel" aria-hidden="true">{deckCopy.play}</span>
            </span>
            <span className="rp-dock-cell">
              <button
                type="button"
                className="rp-dock-tbtn"
                onClick={() => go(1)}
                aria-label="Next station"
                tabIndex={deckOpen ? undefined : -1}
              >
                <svg width="22" height="22" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
                  <path d="M6 5.5v13L15 12 6 5.5Z" />
                  <rect x="16.1" y="5.5" width="2.4" height="13" rx="1" />
                </svg>
              </button>
              <span className="rp-dock-clabel" aria-hidden="true">{deckCopy.next}</span>
            </span>
            <span className={`rp-dock-cell${stamped ? " is-on" : ""}`}>
              <button
                type="button"
                className={`rp-dock-ring${stamped ? " is-stamped" : ""}`}
                onClick={() =>
                  openPassportNow(location.pathname, () =>
                    navigate(homeWithPassportHref())
                  )
                }
                aria-label={`Passport — ${deckCopy.passportHint}`}
                title={deckCopy.passportHint}
                tabIndex={deckOpen ? undefined : -1}
              >
                <span>
                  {stamped ? (
                    <i className="rp-dock-ring-dot" aria-hidden="true" />
                  ) : secondsLeft === null ? (
                    ""
                  ) : (
                    `${secondsLeft}s`
                  )}
                </span>
              </button>
              <span className="rp-dock-clabel" aria-hidden="true">{deckCopy.passport}</span>
            </span>
          </div>
          <div className="ew-dock-extras">
            <div className="ew-dock-sleep" role="group" aria-label="Sleep timer">
              <span className="rp-dock-clabel" aria-hidden="true">
                {sleep.minutes && sleep.minutesLeft !== null ? `Sleep · ${sleep.minutesLeft}m` : "Sleep"}
              </span>
              <button
                type="button"
                className="ew-dock-chip"
                aria-pressed={sleep.minutes === null}
                aria-label="Sleep timer off"
                onClick={cancelSleep}
                tabIndex={deckOpen ? undefined : -1}
              >
                Off
              </button>
              {SLEEP_CHOICES.map((minutes) => (
                <button
                  key={minutes}
                  type="button"
                  className="ew-dock-chip"
                  aria-pressed={sleep.minutes === minutes}
                  aria-label={`Fade out and pause in ${minutes} minutes`}
                  disabled={!isPlaying}
                  onClick={() => startSleep(minutes)}
                  tabIndex={deckOpen ? undefined : -1}
                >
                  {minutes}m
                </button>
              ))}
            </div>
            <div className="ew-dock-share-group" role="group" aria-label="Share and listen together">
              <button
                type="button"
                className={`ew-dock-chip ew-dock-action-chip${roomActive ? " is-live" : ""}`}
                disabled={roomBusy}
                onClick={openLiveRoom}
                tabIndex={deckOpen ? undefined : -1}
              >
                <SignalTableIcon size={13} live={roomActive} />
                <span>
                  {roomActive
                    ? roomListeners > 1
                      ? `Open line · ${roomListeners}`
                      : "Open line"
                    : "Listen together"}
                </span>
              </button>
              <button
                type="button"
                className="ew-dock-chip ew-dock-action-chip"
                onClick={() => openTicketMode("qr")}
                tabIndex={deckOpen ? undefined : -1}
              >
                <QrStampIcon size={13} />
                <span>QR</span>
              </button>
              <button
                type="button"
                className="ew-dock-chip ew-dock-action-chip ew-send-moment"
                data-sent={shareLaunched ? "true" : undefined}
                onClick={() => {
                  launchShareThen(() => openTicketMode("card"));
                }}
                tabIndex={deckOpen ? undefined : -1}
              >
                <PaperPlaneGlyph size={14} />
                <span>Share</span>
              </button>
              {castStatus !== "off" && requestCast ? (
                <button
                  type="button"
                  className="ew-dock-chip ew-dock-action-chip"
                  aria-pressed={castStatus === "connected"}
                  onClick={() => requestCast()}
                  tabIndex={deckOpen ? undefined : -1}
                >
                  <span>{castDevice ? `Cast · ${castDevice}` : "Cast"}</span>
                </button>
              ) : null}
            </div>
          </div>
        </div>
      </div>
      <div className="rp-dock-row">
      <Link to="/listen" onClick={openDesk} prefetch="intent" viewTransition aria-label="Open the desk">
        <img
          className="rp-dock-art"
          src={dockArt}
          alt=""
          width={44}
          height={44}
          onError={(event) => {
            if (!event.currentTarget.src.endsWith(DOCK_ART_FALLBACK)) event.currentTarget.src = DOCK_ART_FALLBACK;
          }}
        />
      </Link>
      <Link
        to="/listen"
        onClick={openDesk}
        prefetch="intent"
        viewTransition
        className="rp-dock-title min-w-0 flex-1"
        aria-label={`${nowPlaying.name}: open the desk`}
      >
        <strong className="block truncate">{nowPlaying.name}</strong>
        <span className="ew-dock-sub rp-telemetry mt-0.5 block truncate">
          {isPlaying && !buffering ? <i className="ew-dock-breath" aria-hidden="true" /> : null}
          {dockSubLine(city, castDevice, isPlaying)}
          {sleep.minutes && sleep.minutesLeft !== null ? ` · SLEEP ${sleep.minutesLeft}M` : ""}
          {muted ? " · MUTED" : ""}
        </span>
        <span className="ew-dock-track mt-0.5 block truncate text-[13px] text-dust">
          {trackLine ||
            room.caption?.localLabel ||
            `Live from ${city}. No track title from this station.`}
        </span>
      </Link>
      <button
        type="button"
        onClick={() =>
          canMutateJourney(hydrated) &&
          toggleFavorite(nowPlaying.uuid, nowPlaying)
        }
        disabled={!canMutateJourney(hydrated)}
        className={`rp-dock-heart grid h-11 w-11 place-items-center rounded-full text-lg ${favorites.includes(nowPlaying.uuid) ? "text-foil" : "text-dust"
          }`}
        aria-label="Toggle favorite"
      >
        <LikeBurstGlyph on={kept} bursting={keepBurst} size={20} />
      </button>
      <CastButton />
      {/* AirPlay: only when Safari sees a speaker on the network. Sits with
          the Cast button, the same quiet 44px icon. */}
      {airplay.available ? (
        <button
          type="button"
          className={`rp-dock-airplay${airplay.active ? " is-on" : ""}`}
          onClick={airplay.choose}
          aria-label={airplay.active ? "Playing on AirPlay: choose a speaker" : "Play on an AirPlay speaker"}
          title="AirPlay"
        >
          <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.5" aria-hidden="true">
            <path d="M7 17H5.5A1.5 1.5 0 0 1 4 15.5v-9A1.5 1.5 0 0 1 5.5 5h13A1.5 1.5 0 0 1 20 6.5v9a1.5 1.5 0 0 1-1.5 1.5H17" strokeLinecap="round" />
            <path d="M12 14.5 16.5 20h-9L12 14.5Z" fill="currentColor" stroke="none" />
          </svg>
        </button>
      ) : null}
      <MiniPlayerButton />
      <button
        type="button"
        className={`rp-dock-room${roomActive ? " is-on" : ""}`}
        disabled={roomBusy}
        onClick={openLiveRoom}
        aria-label={roomActive ? "Open live room pass" : "Listen together — open a live room"}
        title={roomActive ? "Open live room pass" : "Listen together"}
      >
        <SignalTableIcon size={19} live={roomActive} />
      </button>
      <button
        type="button"
        className="rp-dock-control rp-dock-prev"
        onClick={() => go(-1)}
        aria-label="Previous station"
      >
        ‹
      </button>
      {/* The play disc is also the stamp: while this city is unstamped a
          lacquer heart grows inside it over the minute (--stamp-ink, from
          JourneyBridge), the ink slams when it lands (data-fresh), and a
          stamped city rests as a full lacquer disc. Passport lives in the
          site bar and the stamp toast. */}
      <button
        type="button"
        className={`rp-dock-play ew-stamp-disc${isPlaying ? " is-live" : ""}`}
        onClick={togglePlay}
        aria-label={isPlaying ? "Pause" : "Play"}
        aria-describedby="ew-dock-stamp-state"
        title={stampTitle}
        data-stamped={stamped || undefined}
        data-fresh={fresh || undefined}
      >
        <i className="ew-stamp-heart" aria-hidden="true" />
        <span className="ew-stamp-glyph" aria-hidden="true">
          <PlayGlyph paused={isPlaying} />
        </span>
      </button>
      <span id="ew-dock-stamp-state" className="sr-only">
        {stampTitle}
      </span>
      <button
        type="button"
        className="rp-dock-control rp-dock-next"
        onClick={() => go(1)}
        aria-label="Next station"
      >
        ›
      </button>
      <Link
        to="/listen"
        onClick={openDesk}
        className="rp-theater-link"
        prefetch="intent"
        viewTransition
      >
        Desk
      </Link>
      <button
        type="button"
        className="rp-dock-more"
        aria-expanded={deckOpen}
        aria-label={deckOpen ? "Fewer controls" : "More controls"}
        onClick={() => setDeckOpen((value) => !value)}
      >
        <svg
          width="18"
          height="18"
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          strokeWidth="1.5"
          strokeLinecap="round"
          aria-hidden="true"
        >
          <path d="M6 14.5 12 8.5 18 14.5" />
        </svg>
      </button>
      </div>
    </aside>
  );
}
