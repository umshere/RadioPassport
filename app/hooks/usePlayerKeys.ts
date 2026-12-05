import { useEffect, useState } from "react";
import { usePlayerStore } from "~/state/playerStore";

/** Keys the player answers, anywhere on the page. */
export type PlayerKeyAction = "toggle" | "next" | "previous" | "mute";

const TYPING = "input, textarea, select, [contenteditable=''], [contenteditable='true']";
/** Widgets that use these keys themselves: leave them alone. */
const OWNS_KEYS = "[role='slider'], [role='listbox'], [role='tablist'], [role='radiogroup'], [role='menu'], [role='grid'], [role='dialog'] *";
const PRESSABLE = "button, a, summary, [role='button'], [role='link']";

type KeyLike = Pick<KeyboardEvent, "key" | "altKey" | "ctrlKey" | "metaKey" | "shiftKey" | "defaultPrevented" | "repeat"> & {
  target: EventTarget | null;
};

function closest(target: EventTarget | null, selector: string): boolean {
  const el = target as Element | null;
  return !!el && typeof el.closest === "function" && el.closest(selector) !== null;
}

/**
 * Which player action a key press means, or null. Space plays or pauses,
 * the side arrows change station, M mutes. Nothing fires while typing, with
 * a modifier held, inside a widget that uses arrows, or (for Space) on a
 * button or link, where Space already presses it.
 */
export function playerKeyAction(event: KeyLike): PlayerKeyAction | null {
  if (event.defaultPrevented || event.altKey || event.ctrlKey || event.metaKey) return null;
  if (closest(event.target, TYPING) || closest(event.target, OWNS_KEYS)) return null;
  switch (event.key) {
    case " ":
    case "Spacebar":
      if (event.repeat || closest(event.target, PRESSABLE)) return null;
      return "toggle";
    case "ArrowRight":
      return event.shiftKey ? null : "next";
    case "ArrowLeft":
      return event.shiftKey ? null : "previous";
    case "m":
    case "M":
      return event.repeat ? null : "mute";
    default:
      return null;
  }
}

/** Steps the queue the way the dock's arrows do. */
function stepStation(direction: number) {
  const { queue, currentStationIndex, startStation } = usePlayerStore.getState();
  if (!queue.length) return;
  const next = queue[(currentStationIndex + direction + queue.length) % queue.length];
  if (next) startStation(next, { preserveQueue: true, autoPlay: true });
}

/** Wires the keys to the one audio element while a station is on. */
export function usePlayerKeys(enabled: boolean) {
  useEffect(() => {
    if (!enabled) return;
    const onKey = (event: KeyboardEvent) => {
      const action = playerKeyAction(event);
      if (!action) return;
      const { audioElement, togglePlay } = usePlayerStore.getState();
      event.preventDefault();
      if (action === "toggle") togglePlay();
      else if (action === "next") stepStation(1);
      else if (action === "previous") stepStation(-1);
      else if (action === "mute" && audioElement) audioElement.muted = !audioElement.muted;
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [enabled]);
}

/** Follows the element's mute, so the dock can say so. */
export function useMuted(audio: HTMLMediaElement | null): boolean {
  const [muted, setMuted] = useState(false);
  useEffect(() => {
    if (!audio) {
      setMuted(false);
      return;
    }
    const sync = () => setMuted(audio.muted);
    sync();
    audio.addEventListener("volumechange", sync);
    return () => audio.removeEventListener("volumechange", sync);
  }, [audio]);
  return muted;
}
