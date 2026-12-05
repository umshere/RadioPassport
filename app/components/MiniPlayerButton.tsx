import { useCallback, useEffect, useRef, useState } from "react";
import { createPortal } from "react-dom";
import { PlayGlyph } from "~/components/PlayGlyph";
import { stationLocation } from "~/components/radio-passport/StationRow";
import { cleanTrackLine } from "~/services/keeper/cleanTitle";
import { usePlayerStore } from "~/state/playerStore";
import { roomForStation, useRoomStore } from "~/state/roomStore";
import {
  buildMiniPlayerStyles,
  canOpenMiniPlayer,
  MINI_PLAYER_SIZE,
  miniPlayerSubtitle,
  miniPlayerTitle,
  readMiniPlayerTokens,
  type WindowWithDocumentPiP,
} from "~/utils/miniPlayer";

/**
 * Floating mini player button in the dock using the Document Picture-in-Picture API.
 * Shown only on desktop browsers that support Document PiP (Chrome, Edge, Firefox 151+).
 */
export function MiniPlayerButton() {
  const nowPlaying = usePlayerStore((state) => state.nowPlaying);
  const isPlaying = usePlayerStore((state) => state.isPlaying);
  const togglePlay = usePlayerStore((state) => state.togglePlay);
  const storedRoom = useRoomStore((state) => state.room);
  const room = roomForStation(storedRoom, nowPlaying?.uuid);

  const [supported, setSupported] = useState(false);
  const [pipWindow, setPipWindow] = useState<Window | null>(null);
  const [mountNode, setMountNode] = useState<HTMLElement | null>(null);
  const styleRef = useRef<HTMLStyleElement | null>(null);
  const pipWindowRef = useRef<Window | null>(null);
  const openingRef = useRef(false);
  const mountedRef = useRef(true);
  const activeStationRef = useRef(Boolean(nowPlaying));
  activeStationRef.current = Boolean(nowPlaying);

  useEffect(() => {
    mountedRef.current = true;
    const update = () => setSupported(canOpenMiniPlayer());
    update();
    if (typeof window === "undefined" || typeof window.matchMedia !== "function") {
      return () => {
        mountedRef.current = false;
      };
    }
    const coarse = window.matchMedia("(pointer: coarse)");
    coarse.addEventListener?.("change", update);
    return () => {
      mountedRef.current = false;
      coarse.removeEventListener?.("change", update);
    };
  }, []);

  const syncStyles = useCallback((target: Window) => {
    const root = document.documentElement;
    const tokens = readMiniPlayerTokens(root);
    const scheme = root.dataset.atmosphere === "day" ? "light" : "dark";
    const css = buildMiniPlayerStyles(tokens, scheme);
    if (styleRef.current) {
      styleRef.current.textContent = css;
      return;
    }
    const style = target.document.createElement("style");
    style.textContent = css;
    target.document.head.appendChild(style);
    styleRef.current = style;
  }, []);

  // Keep the floating window title and atmosphere tokens in sync while open.
  useEffect(() => {
    if (!pipWindow || pipWindow.closed) return;
    pipWindow.document.title = miniPlayerTitle(nowPlaying?.name);
  }, [pipWindow, nowPlaying?.name]);

  useEffect(() => {
    if (!pipWindow || pipWindow.closed) return;
    syncStyles(pipWindow);
    const observer = new MutationObserver(() => {
      if (!pipWindow.closed) syncStyles(pipWindow);
    });
    observer.observe(document.documentElement, {
      attributes: true,
      attributeFilter: ["data-atmosphere", "style", "class"],
    });
    return () => observer.disconnect();
  }, [pipWindow, syncStyles]);

  // Close the floating window if playback clears, PiP becomes unsupported, or dock unmounts.
  useEffect(() => {
    if ((!nowPlaying || !supported) && pipWindowRef.current && !pipWindowRef.current.closed) {
      pipWindowRef.current.close();
    }
  }, [nowPlaying, supported]);

  useEffect(() => {
    return () => {
      if (pipWindowRef.current && !pipWindowRef.current.closed) {
        pipWindowRef.current.close();
      }
    };
  }, []);

  const toggleMiniPlayer = async () => {
    if (pipWindowRef.current && !pipWindowRef.current.closed) {
      pipWindowRef.current.close();
      return;
    }
    if (openingRef.current) return;
    const api = (window as WindowWithDocumentPiP).documentPictureInPicture;
    if (!api || typeof api.requestWindow !== "function") return;
    openingRef.current = true;
    try {
      const win = await api.requestWindow(MINI_PLAYER_SIZE);
      if (!mountedRef.current || !activeStationRef.current || !canOpenMiniPlayer()) {
        win.close();
        return;
      }
      styleRef.current = null;
      win.document.title = miniPlayerTitle(nowPlaying?.name);
      syncStyles(win);
      const container = win.document.createElement("div");
      container.style.height = "100%";
      win.document.body.appendChild(container);

      const handleClose = () => {
        pipWindowRef.current = null;
        styleRef.current = null;
        if (mountedRef.current) {
          setPipWindow(null);
          setMountNode(null);
        }
      };
      win.addEventListener("pagehide", handleClose, { once: true });

      pipWindowRef.current = win;
      setPipWindow(win);
      setMountNode(container);
    } catch {
      // User dismissed or browser declined the PiP window; stay quiet.
    } finally {
      openingRef.current = false;
    }
  };

  if (!supported || !nowPlaying) return null;

  const open = pipWindow !== null && !pipWindow.closed;
  const trackLine = cleanTrackLine(room.signal.track);
  const city = stationLocation(nowPlaying);
  const subtitle = miniPlayerSubtitle(trackLine, city);
  const label = open ? "Close mini player" : "Pop out mini player";

  return (
    <>
      <button
        type="button"
        className={`rp-dock-pip${open ? " is-on" : ""}`}
        onClick={toggleMiniPlayer}
        aria-label={label}
        aria-pressed={open}
        title={label}
      >
        <svg
          width="20"
          height="20"
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          strokeWidth="1.5"
          strokeLinecap="round"
          strokeLinejoin="round"
          aria-hidden="true"
        >
          <rect x="3" y="5" width="18" height="14" rx="1" />
          <rect x="11.5" y="11" width="7.5" height="5.5" fill="currentColor" stroke="none" />
        </svg>
      </button>
      {open && mountNode
        ? createPortal(
            <div className="ew-pip" role="region" aria-label="Elsewhere mini player">
              <div className="ew-pip-meta">
                <p className="ew-pip-station" title={nowPlaying.name}>
                  {nowPlaying.name}
                </p>
                {subtitle ? (
                  <p
                    className="ew-pip-sub"
                    data-track={subtitle.isTrack ? "true" : undefined}
                    title={subtitle.text}
                  >
                    {subtitle.text}
                  </p>
                ) : null}
              </div>
              <button
                type="button"
                className="ew-pip-play"
                onClick={togglePlay}
                aria-label={isPlaying ? "Pause" : "Play"}
              >
                <PlayGlyph paused={isPlaying} />
              </button>
            </div>,
            mountNode
          )
        : null}
    </>
  );
}
