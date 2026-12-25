import { useEffect, useRef, useState } from "react";
import { useLocation } from "@remix-run/react";
import { stationLocation } from "~/components/radio-passport/StationRow";
import { tidyStationName } from "~/components/keeper/keeperFacts";
import type { ListenRoomSnapshot } from "~/services/room/listenRoomProtocol";
import { useListenRoomStore } from "~/state/listenRoomStore";
import { usePlayerStore } from "~/state/playerStore";
import type { Station } from "~/types/radio";
import {
  CloseCrossIcon,
  InvitePassIcon,
  QrStampIcon,
  SignalTableIcon,
  StepOutIcon,
} from "./RoomIcons";
import { TicketQr } from "./TicketQr";
import { TICKET_VOICE } from "./ticketVoice";
import { CopyMomentContent } from "~/components/ui/CopyMomentButton";
import { useSwipeDismiss } from "~/hooks/useSwipeDismiss";

type RoomLookup = {
  code: string;
  promise: Promise<ListenRoomSnapshot | null>;
  done?: boolean;
};

let pendingLookup: RoomLookup | null = null;

function placeLabel(station: ListenRoomSnapshot["station"] | null | undefined): string {
  if (!station) return "";
  return [stationLocation(station as Station), station.country]
    .filter((part) => part && part !== "Unknown location")
    .join(" · ");
}

/**
 * Handles `?room=<code>` arrivals and renders the handcrafted live room bar
 * and Room Pass QR card while a listener is sharing a dial. Audio starts only
 * on a user tap.
 */
export function ListenRoomBar() {
  const { search } = useLocation();
  const [arrival, setArrival] = useState<ListenRoomSnapshot | null>(null);
  const [copied, setCopied] = useState(false);
  const [urlCopied, setUrlCopied] = useState(false);
  const [qrOpen, setQrOpen] = useState(false);
  const copyTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const urlTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);

  const code = useListenRoomStore((state) => state.code);
  const role = useListenRoomStore((state) => state.role);
  const listeners = useListenRoomStore((state) => state.listeners);
  const roomStation = useListenRoomStore((state) => state.station);
  const status = useListenRoomStore((state) => state.status);
  const joinRoom = useListenRoomStore((state) => state.joinRoom);
  const syncHostStation = useListenRoomStore((state) => state.syncHostStation);
  const leaveRoom = useListenRoomStore((state) => state.leaveRoom);

  const nowPlaying = usePlayerStore((state) => state.nowPlaying);

  useEffect(() => {
    const url = new URL(window.location.href);
    const param = url.searchParams.get("room")?.trim().toLowerCase();
    if (param && param !== pendingLookup?.code) {
      url.searchParams.delete("room");
      window.history.replaceState(
        window.history.state,
        "",
        `${url.pathname}${url.search}${url.hash}`,
      );
      pendingLookup = {
        code: param,
        promise: fetch(`/api/listen-room/${encodeURIComponent(param)}`)
          .then((response) => (response.ok ? response.json() : null))
          .then((payload: { room?: ListenRoomSnapshot | null } | null) => payload?.room ?? null)
          .catch(() => null),
      };
    }
    if (!pendingLookup) return;
    const current = pendingLookup;
    let alive = true;
    void current.promise.then((room) => {
      if (alive && room && pendingLookup === current && !current.done) {
        setArrival(room);
      }
    });
    return () => {
      alive = false;
    };
  }, [search]);

  useEffect(() => {
    if (role !== "host" || !nowPlaying) return;
    if (roomStation && nowPlaying.uuid === roomStation.uuid) return;
    void syncHostStation(nowPlaying);
  }, [role, nowPlaying, roomStation, syncHostStation]);

  useEffect(() => {
    if (role !== "guest" || !roomStation) return;
    const currentUuid = usePlayerStore.getState().nowPlaying?.uuid;
    if (roomStation.uuid === currentUuid) return;
    usePlayerStore.getState().startStation(roomStation as Station, { autoPlay: true });
  }, [role, roomStation]);

  useEffect(() => {
    setQrOpen(false);
  }, [code, status]);

  useEffect(() => {
    return () => {
      if (copyTimerRef.current !== null) clearTimeout(copyTimerRef.current);
      if (urlTimerRef.current !== null) clearTimeout(urlTimerRef.current);
    };
  }, []);

  const shareUrl =
    code && typeof window !== "undefined"
      ? `${window.location.origin}/r/${encodeURIComponent(code)}`
      : "";
  const shortUrl = code ? `elsewheremusic.com/r/${code}` : "";

  const handleCopy = (kind: "bar" | "url" = "bar") => {
    if (!shareUrl) return;
    void navigator.clipboard
      ?.writeText(shareUrl)
      .then(() => {
        if (kind === "url") {
          setUrlCopied(true);
          if (urlTimerRef.current !== null) clearTimeout(urlTimerRef.current);
          urlTimerRef.current = setTimeout(() => {
            setUrlCopied(false);
            urlTimerRef.current = null;
          }, 2000);
          return;
        }
        setCopied(true);
        if (copyTimerRef.current !== null) clearTimeout(copyTimerRef.current);
        copyTimerRef.current = setTimeout(() => {
          setCopied(false);
          copyTimerRef.current = null;
        }, 2000);
      })
      .catch(() => {
        // Clipboard unavailable in this context.
      });
  };

  const handleShare = () => {
    if (!shareUrl) return;
    if (typeof navigator !== "undefined" && typeof navigator.share === "function") {
      void navigator
        .share({
          title: roomStation ? `${roomStation.name} · Elsewhere` : "Elsewhere",
          text:
            role === "host"
              ? TICKET_VOICE.roomQrStoryHost
              : TICKET_VOICE.roomQrStoryGuest,
          url: shareUrl,
        })
        .catch((error: unknown) => {
          if (error instanceof DOMException && error.name === "AbortError") return;
          handleCopy("bar");
        });
      return;
    }
    handleCopy("bar");
  };

  const arrivalPlace = arrival ? placeLabel(arrival.station) : "";
  const roomPlace = placeLabel(roomStation);
  const showBar = Boolean(code && (status === "live" || status === "connecting"));
  const dismissArrival = () => {
    if (pendingLookup) pendingLookup.done = true;
    setArrival(null);
  };
  const arrivalSwipe = useSwipeDismiss({ onDismiss: dismissArrival, disabled: !arrival });
  const qrSwipe = useSwipeDismiss({ onDismiss: () => setQrOpen(false), disabled: !(showBar && qrOpen && shareUrl) });

  if (!arrival && !showBar) return null;

  return (
    <>
      {arrival ? (
        <aside className="ew-tune ew-swipe-card" role="dialog" aria-label={TICKET_VOICE.roomTitle} {...arrivalSwipe.props}>
          <button
            type="button"
            className="ew-tune-close"
            aria-label="Close"
            data-no-swipe="true"
            onClick={dismissArrival}
          >
            ×
          </button>
          <p className="rp-eyebrow text-foil">{TICKET_VOICE.roomGuestEyebrow}</p>
          <strong className="ew-tune-name" title={arrival.station.name}>
            {tidyStationName(arrival.station.name)}
          </strong>
          <span className="ew-tune-place">
            {[
              arrivalPlace,
              arrival.listeners > 1 ? `${arrival.listeners} listening together` : "A seat is open",
            ]
              .filter(Boolean)
              .join(" · ")}
          </span>
          <p className="ew-ticket-room-sub">{TICKET_VOICE.roomGuestStory(arrivalPlace || "another city")}</p>
          <div className="ew-tune-actions" data-no-swipe="true">
            <button
              type="button"
              className="rp-surprise ew-room-inline-btn"
              onClick={() => {
                if (pendingLookup) pendingLookup.done = true;
                const target = arrival;
                setArrival(null);
                usePlayerStore.getState().startStation(target.station as Station, { autoPlay: true });
                void joinRoom(target.code);
              }}
            >
              <SignalTableIcon size={15} live />
              <span>{TICKET_VOICE.roomJoinCta}</span>
            </button>
            <button
              type="button"
              className="rp-text-button"
              onClick={dismissArrival}
            >
              Not now
            </button>
          </div>
        </aside>
      ) : null}

      {showBar && qrOpen && shareUrl ? (
        <aside className="ew-room-qr-pop ew-swipe-card" role="dialog" aria-label="Room pass QR code" {...qrSwipe.props}>
          <div className="ew-room-qr-head">
            <span className="ew-room-qr-eyebrow">
              <SignalTableIcon size={14} live />
              <span>Room pass</span>
            </span>
            <button
              type="button"
              className="ew-room-qr-close"
              aria-label="Close room pass"
              data-no-swipe="true"
              onClick={() => setQrOpen(false)}
            >
              <CloseCrossIcon size={15} />
            </button>
          </div>

          <div className="ew-room-qr-story">
            <strong className="ew-room-qr-station" title={roomStation?.name}>
              {tidyStationName(roomStation?.name ?? "Elsewhere")}
            </strong>
            <span className="ew-room-qr-meta">
              {[roomPlace, listeners > 1 ? `${listeners} together` : "Open line"]
                .filter(Boolean)
                .join(" · ")}
            </span>
            <p className="ew-room-qr-line">
              {role === "host" ? TICKET_VOICE.roomQrStoryHost : TICKET_VOICE.roomQrStoryGuest}
            </p>
          </div>

          <div className="ew-room-qr-frame">
            <TicketQr
              url={shareUrl}
              stationName={roomStation?.name ?? "Elsewhere"}
              label="QR code to join live room"
            />
          </div>

          <button
            type="button"
            className="ew-room-qr-url ew-copy-btn"
            data-copied={urlCopied ? "true" : undefined}
            data-no-swipe="true"
            onClick={() => handleCopy("url")}
            title="Copy room link"
          >
            <CopyMomentContent copied={urlCopied} label={shortUrl} copiedLabel="Link copied" />
          </button>

          <button
            type="button"
            className="ew-room-qr-send ew-copy-btn"
            data-copied={copied ? "true" : undefined}
            data-no-swipe="true"
            onClick={handleShare}
          >
            <CopyMomentContent
              copied={copied}
              label={TICKET_VOICE.roomShareCta}
              copiedLabel="Copied"
              icon={<InvitePassIcon size={15} />}
            />
          </button>
        </aside>
      ) : null}

      {showBar ? (
        <aside className="ew-room-bar" role="region" aria-label="Live listening room">
          <div className="ew-room-bar-meta">
            <SignalTableIcon size={18} live={status === "live"} />
            <div className="ew-room-bar-copy">
              <span className="ew-room-bar-status">
                {role === "host" ? TICKET_VOICE.roomEyebrowHost : TICKET_VOICE.roomEyebrowGuest}
              </span>
              <span className="ew-room-bar-count">
                {status === "connecting" ? "Opening the line…" : TICKET_VOICE.roomCount(listeners)}
              </span>
            </div>
          </div>
          <div className="ew-room-bar-actions">
            <button
              type="button"
              className="ew-room-bar-btn is-primary ew-copy-btn"
              data-copied={copied ? "true" : undefined}
              onClick={handleShare}
            >
              <CopyMomentContent
                copied={copied}
                label={TICKET_VOICE.roomInviteCta}
                copiedLabel="Copied"
                icon={<InvitePassIcon size={14} />}
              />
            </button>
            <button
              type="button"
              className="ew-room-bar-btn"
              aria-pressed={qrOpen}
              onClick={() => setQrOpen((open) => !open)}
            >
              <QrStampIcon size={14} />
              <span>QR</span>
            </button>
            <button
              type="button"
              className="ew-room-bar-btn is-icon"
              aria-label={TICKET_VOICE.roomLeaveLabel}
              title="Step out"
              onClick={() => leaveRoom()}
            >
              <StepOutIcon size={15} />
            </button>
          </div>
        </aside>
      ) : null}
      <span className="sr-only" role="status" aria-live="polite">
        {copied || urlCopied ? "Link copied" : ""}
      </span>
    </>
  );
}
