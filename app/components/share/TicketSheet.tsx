import { useCallback, useEffect, useId, useRef, useState } from "react";
import { createPortal } from "react-dom";
import { useTicketStore, type TicketSheetMode } from "~/state/ticketStore";
import { logUsage } from "~/utils/usage";
import { InstagramGlyph } from "~/components/ui/InstagramGlyph";
import { INSTAGRAM_HANDLE, INSTAGRAM_URL } from "~/utils/social";
import { VOICE } from "~/components/keeper/keeperVoice";
import { copyTicketAndLink, copyTicketLink, sendTicket, shareCopy, tuneLink, type ShareableStation } from "./shareStation";
import { ticketImagePath, ticketPlace, type TicketFormat } from "./ticketModel";
import { TicketQr } from "./TicketQr";
import {
  CardFrameIcon,
  LinkChainIcon,
  QrStampIcon,
  SaveDownloadIcon,
  SignalTableIcon,
  StoryFrameIcon,
} from "./RoomIcons";
import { TICKET_VOICE } from "./ticketVoice";
import { useListenRoomStore } from "~/state/listenRoomStore";
import { CopyMomentButton } from "~/components/ui/CopyMomentButton";
import { PaperPlaneGlyph, useSendPulse } from "~/components/ui/PaperPlaneGlyph";

type SheetMode = TicketSheetMode;
type Printed = { format: TicketFormat; file: File | null; failed: boolean };

function slug(value: string) {
  return value.toLowerCase().replace(/[^a-z0-9]+/g, "-").replace(/^-|-$/g, "").slice(0, 40) || "station";
}

/** Fetch the printed ticket as a File, ready before the tap that sends it. */
async function printTicket(station: ShareableStation, format: TicketFormat): Promise<File | null> {
  try {
    const res = await fetch(ticketImagePath(station.uuid, format));
    if (!res.ok) return null;
    const blob = await res.blob();
    if (!blob.type.startsWith("image/")) return null;
    const ext = blob.type === "image/png" ? "png" : "jpg";
    return new File([blob], `elsewhere-ticket-${slug(station.city || station.name)}.${ext}`, { type: blob.type });
  } catch {
    return null;
  }
}

const FOCUSABLE = 'button:not([disabled]), a[href], input:not([disabled]), [tabindex]:not([tabindex="-1"])';

/**
 * "Your ticket": the listener sees the ticket before it goes anywhere, then
 * sends it (the phone's sheet, with the picture where the phone allows),
 * copies the link, or saves the picture. One sheet for the whole app; any
 * share control opens it through the ticket store.
 */
export function TicketSheet() {
  const station = useTicketStore((state) => state.station);
  const clock = useTicketStore((state) => state.clock);
  const initialMode = useTicketStore((state) => state.initialMode);
  const close = useTicketStore((state) => state.close);
  const [mounted, setMounted] = useState(false);
  useEffect(() => setMounted(true), []);
  if (!mounted || !station) return null;
  return createPortal(
    <TicketDialog
      key={`${station.uuid}:${initialMode}`}
      station={station}
      clock={clock}
      initialMode={initialMode}
      onClose={close}
    />,
    document.body,
  );
}

function TicketDialog({
  station,
  clock,
  initialMode,
  onClose,
}: {
  station: ShareableStation;
  clock: string | null;
  initialMode: SheetMode;
  onClose: () => void;
}) {
  const titleId = useId();
  const leadId = useId();
  const dialogRef = useRef<HTMLElement>(null);
  const sendRef = useRef<HTMLButtonElement>(null);
  const [mode, setMode] = useState<SheetMode>(initialMode);
  const [printed, setPrinted] = useState<Printed | null>(null);
  const [imageReady, setImageReady] = useState(false);
  const [status, setStatus] = useState("");
  const [busy, setBusy] = useState(false);
  const [roomBusy, setRoomBusy] = useState(false);
  const [copiedKey, setCopiedKey] = useState<"link" | "both" | "save" | "room" | null>(null);
  const copyTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const { launched: sendLaunched, trigger: launchSend } = useSendPulse(740);

  useEffect(() => {
    return () => {
      if (copyTimerRef.current !== null) clearTimeout(copyTimerRef.current);
    };
  }, []);

  const flashCopied = useCallback((key: "link" | "both" | "save" | "room") => {
    setCopiedKey(key);
    if (copyTimerRef.current !== null) clearTimeout(copyTimerRef.current);
    copyTimerRef.current = setTimeout(() => {
      setCopiedKey(null);
      copyTimerRef.current = null;
    }, 2000);
  }, []);

  const roomCode = useListenRoomStore((state) => state.code);
  const roomStatus = useListenRoomStore((state) => state.status);
  const roomListeners = useListenRoomStore((state) => state.listeners);
  const roomActive = Boolean(roomCode && (roomStatus === "live" || roomStatus === "connecting"));
  const roomUrl =
    roomActive && roomCode && typeof window !== "undefined"
      ? `${window.location.origin}/r/${encodeURIComponent(roomCode)}`
      : null;

  const place = ticketPlace(station);
  const link = tuneLink(station, typeof window !== "undefined" ? window.location.origin : undefined);
  const activeFormat: TicketFormat = mode === "story" ? "story" : "card";
  const src = ticketImagePath(station.uuid, activeFormat);

  // Print the chosen shape as soon as it is asked for, so Send has the picture in hand.
  useEffect(() => {
    if (mode !== "card" && mode !== "story") return;
    let alive = true;
    setImageReady(false);
    setPrinted(null);
    void printTicket(station, activeFormat).then((file) => {
      if (alive) setPrinted({ format: activeFormat, file, failed: !file });
    });
    return () => {
      alive = false;
    };
  }, [station, mode, activeFormat]);

  // Focus moves into the sheet and back to whatever opened it.
  useEffect(() => {
    const opener = document.activeElement instanceof HTMLElement ? document.activeElement : null;
    sendRef.current?.focus({ preventScroll: true });
    return () => opener?.focus?.({ preventScroll: true });
  }, []);

  const onKeyDown = useCallback(
    (event: React.KeyboardEvent) => {
      if (event.key === "Escape") {
        event.stopPropagation();
        onClose();
        return;
      }
      if (event.key !== "Tab" || !dialogRef.current) return;
      const items = Array.from(dialogRef.current.querySelectorAll<HTMLElement>(FOCUSABLE));
      if (!items.length) return;
      const first = items[0]!;
      const last = items[items.length - 1]!;
      if (event.shiftKey && document.activeElement === first) {
        event.preventDefault();
        last.focus();
      } else if (!event.shiftKey && document.activeElement === last) {
        event.preventDefault();
        first.focus();
      }
    },
    [onClose],
  );

  const file = (mode === "card" || mode === "story") && printed?.format === activeFormat ? printed.file : null;

  const onSend = async () => {
    launchSend();
    setBusy(true);
    const result = await sendTicket(station, clock, file);
    setBusy(false);
    if (result === "shared") setStatus(TICKET_VOICE.sent);
    else if (result === "copied") setStatus(TICKET_VOICE.copied);
    else if (result === "failed") setStatus(TICKET_VOICE.copyFailed);
  };

  const onCopy = async () => {
    const result = await copyTicketLink(station, clock);
    if (result === "copied") flashCopied("link");
    setStatus(result === "copied" ? TICKET_VOICE.copied : TICKET_VOICE.copyFailed);
  };

  const onCopyBoth = async () => {
    const result = await copyTicketAndLink(station, clock, file);
    if (result === "copied") flashCopied("both");
    setStatus(result === "copied" ? TICKET_VOICE.copiedBoth : TICKET_VOICE.copyFailed);
  };

  const onSave = async () => {
    const saved = file ?? (await printTicket(station, activeFormat));
    if (!saved) {
      setStatus(TICKET_VOICE.saveFailed);
      return;
    }
    const href = URL.createObjectURL(saved);
    const anchor = document.createElement("a");
    anchor.href = href;
    anchor.download = saved.name;
    document.body.appendChild(anchor);
    anchor.click();
    anchor.remove();
    window.setTimeout(() => URL.revokeObjectURL(href), 4000);
    logUsage("ticket_save");
    flashCopied("save");
    setStatus(TICKET_VOICE.saved);
  };

  const onListenTogether = async () => {
    if (roomActive && roomUrl) {
      setMode("room");
      try {
        await navigator.clipboard?.writeText(roomUrl);
        setStatus(TICKET_VOICE.copied);
      } catch {
        // Clipboard unavailable; QR and link stay visible.
      }
      return;
    }
    setRoomBusy(true);
    const created = await useListenRoomStore.getState().startHostRoom(station);
    setRoomBusy(false);
    if (!created) {
      setStatus(TICKET_VOICE.roomFailed);
      return;
    }
    try {
      await navigator.clipboard?.writeText(created.url);
    } catch {
      // Clipboard may be unavailable; the room bar still offers Copy link.
    }
    setMode("room");
    setStatus(TICKET_VOICE.roomCreated);
  };

  const onShareRoom = async () => {
    if (!roomUrl) return;
    launchSend();
    if (typeof navigator !== "undefined" && typeof navigator.share === "function") {
      try {
        await navigator.share({
          title: `${station.name} · Elsewhere`,
          text: `Come listen live in ${place} with me on Elsewhere.`,
          url: roomUrl,
        });
        setStatus(TICKET_VOICE.sent);
        return;
      } catch (error) {
        if (error instanceof DOMException && error.name === "AbortError") return;
      }
    }
    try {
      await navigator.clipboard?.writeText(roomUrl);
      setStatus(TICKET_VOICE.copied);
    } catch {
      setStatus(TICKET_VOICE.copyFailed);
    }
  };

  const onCopyRoomLink = async () => {
    if (!roomUrl) return;
    try {
      await navigator.clipboard?.writeText(roomUrl);
      flashCopied("room");
      setStatus(TICKET_VOICE.copied);
    } catch {
      setStatus(TICKET_VOICE.copyFailed);
    }
  };

  const { text } = shareCopy(station, clock);

  return (
    <div className="ew-ticket-layer">
      <div className="ew-ticket-scrim" aria-hidden="true" onClick={onClose} />
      <section
        ref={dialogRef}
        className="ew-ticket"
        role="dialog"
        aria-modal="true"
        aria-labelledby={titleId}
        aria-describedby={leadId}
        onKeyDown={onKeyDown}
      >
        <header className="ew-ticket-head">
          <h2 id={titleId} className="ew-ticket-title">
            {TICKET_VOICE.sheetTitle}
          </h2>
          <button type="button" className="ew-ticket-close" aria-label={TICKET_VOICE.close} onClick={onClose}>
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" strokeWidth="1.6" strokeLinecap="square" aria-hidden="true">
              <path d="M6 6l12 12M18 6 6 18" />
            </svg>
          </button>
        </header>
        <p id={leadId} className="ew-ticket-lead">
          {TICKET_VOICE.sheetLead(place)}
        </p>
        <div className="ew-ticket-shapes" role="group" aria-label={TICKET_VOICE.shapeLabel}>
          {(["card", "story", "qr", "room"] as const).map((shape) => (
            <button
              key={shape}
              type="button"
              className="ew-ticket-shape"
              aria-pressed={mode === shape}
              onClick={() => setMode(shape)}
            >
              {shape === "card" ? (
                <>
                  <CardFrameIcon size={13} />
                  <span>{TICKET_VOICE.shapeCard}</span>
                </>
              ) : shape === "story" ? (
                <>
                  <StoryFrameIcon size={13} />
                  <span>{TICKET_VOICE.shapeStory}</span>
                </>
              ) : shape === "qr" ? (
                <>
                  <QrStampIcon size={13} />
                  <span>{TICKET_VOICE.shapeQr}</span>
                </>
              ) : (
                <>
                  <SignalTableIcon size={13} live={roomActive} />
                  <span>{TICKET_VOICE.shapeRoom}</span>
                </>
              )}
            </button>
          ))}
        </div>
        {mode === "room" ? (
          <figure className="ew-ticket-figure" data-format="room" data-ready="true">
            {roomActive && roomUrl && roomCode ? (
              <>
                <div className="ew-room-qr-frame">
                  <TicketQr
                    url={roomUrl}
                    stationName={station.name}
                    label={`QR code for live room on ${station.name}`}
                  />
                </div>
                <figcaption className="ew-ticket-qr-cap">
                  <strong>{TICKET_VOICE.roomAlreadyLive}</strong>
                  {" · "}
                  {TICKET_VOICE.roomCount(roomListeners)}
                </figcaption>
                <span className="ew-ticket-link">{`elsewheremusic.com/r/${roomCode}`}</span>
              </>
            ) : (
              <div className="ew-ticket-room-pitch">
                <SignalTableIcon size={24} live />
                <p className="ew-ticket-room-title">{TICKET_VOICE.roomTitle}</p>
                <p className="ew-ticket-room-lead">{TICKET_VOICE.roomLead(place)}</p>
                <p className="ew-ticket-room-sub">{TICKET_VOICE.roomSub}</p>
              </div>
            )}
          </figure>
        ) : mode === "qr" ? (
          <figure className="ew-ticket-figure" data-format="qr" data-ready="true">
            <div className="ew-room-qr-frame">
              <TicketQr url={link} stationName={station.name} />
            </div>
            <figcaption className="ew-ticket-qr-cap">{TICKET_VOICE.qrCaption}</figcaption>
          </figure>
        ) : (
          <figure className="ew-ticket-figure" data-format={activeFormat} data-ready={imageReady || undefined}>
            <img
              key={src}
              src={src}
              alt={TICKET_VOICE.alt(station.name, place)}
              onLoad={() => setImageReady(true)}
              onError={() => setImageReady(true)}
            />
            {!imageReady ? (
              <figcaption className="ew-ticket-printing" aria-hidden="true">
                {TICKET_VOICE.printing}
              </figcaption>
            ) : null}
          </figure>
        )}
        {mode === "room" ? (
          <div className="ew-ticket-actions">
            {roomActive && roomUrl ? (
              <>
                <button
                  ref={sendRef}
                  type="button"
                  className="ew-ticket-send ew-send-moment"
                  data-sent={sendLaunched ? "true" : undefined}
                  onClick={() => void onShareRoom()}
                >
                  <PaperPlaneGlyph size={15} />
                  <span>{TICKET_VOICE.roomShareCta}</span>
                </button>
                <div className="ew-ticket-row">
                  <CopyMomentButton
                    className="ew-ticket-act"
                    copied={copiedKey === "room"}
                    icon={<LinkChainIcon size={14} />}
                    label={TICKET_VOICE.copy}
                    copiedLabel="Copied"
                    onClick={() => void onCopyRoomLink()}
                  />
                </div>
              </>
            ) : (
              <button
                ref={sendRef}
                type="button"
                className="ew-ticket-send"
                onClick={() => void onListenTogether()}
                disabled={roomBusy}
              >
                <SignalTableIcon size={15} live />
                <span>{TICKET_VOICE.roomOpenCta}</span>
              </button>
            )}
          </div>
        ) : (
          <>
            <p className="ew-ticket-message">
              <span>{text}</span> <span className="ew-ticket-link">{link}</span>
            </p>
            <div className="ew-ticket-actions">
              <button
                ref={sendRef}
                type="button"
                className="ew-ticket-send ew-send-moment"
                data-sent={sendLaunched ? "true" : undefined}
                onClick={() => void onSend()}
                disabled={busy}
              >
                <PaperPlaneGlyph size={15} />
                <span>{TICKET_VOICE.send}</span>
              </button>
              <div className="ew-ticket-row">
                <CopyMomentButton
                  className="ew-ticket-act"
                  copied={copiedKey === "both"}
                  icon={<CardFrameIcon size={14} />}
                  label={TICKET_VOICE.copyBoth}
                  copiedLabel="Copied"
                  onClick={() => void onCopyBoth()}
                />
                <CopyMomentButton
                  className="ew-ticket-act"
                  copied={copiedKey === "link"}
                  icon={<LinkChainIcon size={14} />}
                  label={TICKET_VOICE.copy}
                  copiedLabel="Copied"
                  onClick={() => void onCopy()}
                />
                <CopyMomentButton
                  className="ew-ticket-act"
                  copied={copiedKey === "save"}
                  icon={<SaveDownloadIcon size={14} />}
                  label={TICKET_VOICE.save}
                  copiedLabel="Saved"
                  onClick={() => void onSave()}
                />
              </div>
              <button
                type="button"
                className="ew-ticket-act ew-ticket-room-btn"
                onClick={() => void onListenTogether()}
                disabled={roomBusy}
              >
                <SignalTableIcon size={14} live={roomActive} />
                <span>{roomActive ? TICKET_VOICE.roomAlreadyLive : `${TICKET_VOICE.listenTogether} — ${TICKET_VOICE.roomOpenCta.toLowerCase()}`}</span>
              </button>
            </div>
          </>
        )}
        <p className="ew-ticket-pass">
          <span>{VOICE.spreadSheet}</span>
          <a href={INSTAGRAM_URL} target="_blank" rel="noopener noreferrer">
            <InstagramGlyph size={14} /> {INSTAGRAM_HANDLE}
          </a>
          <a href={TICKET_VOICE.androidAppUrl} target="_blank" rel="noopener noreferrer">
            {TICKET_VOICE.androidPlayShort}
          </a>
        </p>
        <p className="ew-ticket-status" role="status" aria-live="polite">
          {status || ((mode === "card" || mode === "story") && printed?.failed && printed.format === activeFormat ? TICKET_VOICE.unprinted : "")}
        </p>
      </section>
    </div>
  );
}
