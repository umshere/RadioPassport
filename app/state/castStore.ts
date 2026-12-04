import { create } from "~/utils/zustand-lite";

/**
 * Where the sound is going. "off": this browser can't cast, or no speaker is
 * on the network, so no button shows. "idle": a speaker is in reach.
 * "connecting" / "connected": a Google speaker or Chromecast has the room.
 *
 * While connected the page's own <audio> stays silent and empty; the dock's
 * play intent (playerStore.isPlaying) drives the speaker instead. CastBridge
 * is the only writer.
 */
export type CastStatus = "off" | "idle" | "connecting" | "connected";

type CastState = {
  status: CastStatus;
  /** The speaker's own name, e.g. "Kitchen speaker". */
  device: string | null;
  /** Opens Chrome's speaker picker (or its Stop casting sheet). */
  requestSession: (() => void) | null;
  setCast: (next: Partial<Omit<CastState, "setCast">>) => void;
};

export const useCastStore = create<CastState>((set) => ({
  status: "off",
  device: null,
  requestSession: null,
  setCast: (next) => set(next),
}));

/** True while a speaker, not this page, is playing the station. */
export function isCasting(): boolean {
  return useCastStore.getState().status === "connected";
}
