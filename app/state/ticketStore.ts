import { create } from "~/utils/zustand-lite";
import type { ShareableStation } from "~/components/share/shareStation";

export type TicketSheetMode = "card" | "story" | "qr" | "room";

/**
 * The one ticket sheet. Any share control (header, desk pass stub, the
 * Keeper's sheet) asks for it here; TicketSheet renders it.
 */
type TicketState = {
  station: ShareableStation | null;
  /** The hour there, as the caller would say it ("9:47 at night" or "21:47"). */
  clock: string | null;
  initialMode: TicketSheetMode;
  open: (station: ShareableStation, clock?: string | null, initialMode?: TicketSheetMode) => void;
  close: () => void;
};

export const useTicketStore = create<TicketState>((set) => ({
  station: null,
  clock: null,
  initialMode: "card",
  open: (station, clock = null, initialMode = "card") => set({ station, clock, initialMode }),
  close: () => set({ station: null, clock: null, initialMode: "card" }),
}));
