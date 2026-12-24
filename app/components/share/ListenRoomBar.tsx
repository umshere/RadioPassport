import { useEffect, useRef, useState } from "react";
import { useLocation } from "@remix-run/react";
import { stationLocation } from "~/components/radio-passport/StationRow";
import type { ListenRoomSnapshot } from "~/services/room/listenRoomProtocol";
import { useListenRoomStore } from "~/state/listenRoomStore";
import { usePlayerStore } from "~/state/playerStore";
import type { Station } from "~/types/radio";
import { TicketQr } from "./TicketQr";

type RoomLookup = {
  code: string;
  promise: Promise<ListenRoomSnapshot | null>;
  done?: boolean;
};

let pendingLookup: RoomLookup | null = null;

/**
 * Handles `?room=<code>` arrivals and shows the compact bar while a listener
 * is inside a live listening room. Audio starts only on a user tap.
 */
export function ListenRoomBar() {
  const { search } = useLocation();
  const [arrival, setArrival] = useState<ListenRoomSnapshot | null>(null);
  const [copied, setCopied] = useState(false);
  const [qrOpen, setQrOpen] = useState(false);
  const copyTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);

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
      if (copyTimerRef.current !== null) {
        clearTimeout(copyTimerRef.current);
      }
    };
  }, []);

  const shareUrl =
    code && typeof window !== "undefined"
      ? `${window.location.origin}/r/${encodeURIComponent(code)}`
      : "";

  const handleCopy = () => {
    if (!shareUrl) return;
    void navigator.clipboard
      ?.writeText(shareUrl)
      .then(() => {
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
          text: "Come listen live with me on Elsewhere.",
          url: shareUrl,
        })
        .catch((error: unknown) => {
          if (error instanceof DOMException && error.name === "AbortError") return;
          handleCopy();
        });
      return;
    }
    handleCopy();
  };

  const arrivalPlace = arrival
    ? [stationLocation(arrival.station as Station), arrival.station.country]
        .filter((part) => part && part !== "Unknown location")
        .join(" · ")
    : "";

  const showBar = Boolean(code && (status === "live" || status === "connecting"));

  if (!arrival && !showBar) return null;

  return (
    <>
      {arrival ? (
        <aside className="ew-tune" role="dialog" aria-label="Listen together">
          <p className="rp-eyebrow text-foil">Listen together</p>
          <strong className="ew-tune-name">{arrival.station.name}</strong>
          <span className="ew-tune-place">
            {[
              arrivalPlace,
              arrival.listeners > 0 ? `${arrival.listeners} listening now` : "Room open",
            ]
              .filter(Boolean)
              .join(" · ")}
          </span>
          <div className="ew-tune-actions">
            <button
              type="button"
              className="rp-surprise"
              onClick={() => {
                if (pendingLookup) pendingLookup.done = true;
                const target = arrival;
                setArrival(null);
                usePlayerStore.getState().startStation(target.station as Station, { autoPlay: true });
                void joinRoom(target.code);
              }}
            >
              Join room
            </button>
            <button
              type="button"
              className="rp-text-button"
              onClick={() => {
                if (pendingLookup) pendingLookup.done = true;
                setArrival(null);
              }}
            >
              Not now
            </button>
          </div>
        </aside>
      ) : null}

      {showBar && qrOpen && shareUrl ? (
        <aside className="ew-room-qr-pop" role="dialog" aria-label="Live room QR code">
          <TicketQr
            url={shareUrl}
            stationName={roomStation?.name ?? "Elsewhere"}
            label="QR code to join live room"
          />
          <span className="ew-ticket-link">{shareUrl}</span>
          <button type="button" className="ew-room-bar-btn" onClick={() => setQrOpen(false)}>
            Close
          </button>
        </aside>
      ) : null}

      {showBar ? (
        <aside className="ew-room-bar" role="region" aria-label="Live listening room">
          <div className="ew-room-bar-meta">
            <span className="ew-room-bar-dot" aria-hidden="true" />
            <span className="ew-room-bar-status">
              {role === "host" ? "LIVE ROOM · HOST" : "LIVE ROOM"}
            </span>
            <span className="ew-room-bar-count">
              {listeners > 0 ? `${listeners} listening` : "Connecting…"}
            </span>
          </div>
          <div className="ew-room-bar-actions">
            <button type="button" className="ew-room-bar-btn" onClick={handleShare}>
              {copied ? "Copied" : "Share"}
            </button>
            <button
              type="button"
              className="ew-room-bar-btn"
              aria-pressed={qrOpen}
              onClick={() => setQrOpen((open) => !open)}
            >
              QR
            </button>
            <button type="button" className="ew-room-bar-btn" onClick={() => leaveRoom()}>
              Leave
            </button>
          </div>
        </aside>
      ) : null}
    </>
  );
}
