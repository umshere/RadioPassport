import { usePlayerStore } from "~/state/playerStore";
import { useDetourStore, type DetourState } from "~/state/detourStore";
import type { Station } from "~/types/radio";
import type { TicketTransport } from "./DeskTicket";

function project(trip: DetourState): TicketTransport {
  const snapshot = trip.snapshot;
  const target = trip.target;
  if (trip.phase === "idle" || !snapshot || !target) {
    return {
      state: "idle",
      onSwitch: (station, intent) => useDetourStore.getState().confirm(station, intent),
    };
  }
  const origin = snapshot.origin;
  const audible = trip.phase === "returning" || trip.phase === "returnFailed" || trip.phase === "away"
    ? target
    : origin;
  return {
    state: trip.phase,
    origin,
    target,
    intent: trip.intent,
    actual: trip.actual,
    alternate: trip.alternate,
    audible,
    onReturn: () => useDetourStore.getState().returnToOrigin(),
    onRetry: () => {
      const live = useDetourStore.getState();
      if (live.phase === "returnFailed") live.returnToOrigin();
      else live.retry();
    },
    onAlternate: (station) => {
      // A chosen recovery station is a deliberate tune, so the saved trip steps aside.
      usePlayerStore.getState().startStation(station, { autoPlay: true });
    },
  };
}

/** The station the Desk should show. The scene waits until the commanded audio is real. */
export function stationOnTheDesk(transport: TicketTransport, stored: Station | null): Station | null {
  if (transport.state === "idle") return stored;
  if (transport.actual) return transport.actual;
  if (transport.state === "away" || transport.state === "returnFailed") return stored ?? transport.target;
  return transport.audible ?? transport.origin;
}

/** Hold the previous scene while a tune has been asked for and its audio has not started. */
export function deskHoldsPreviousScene(transport: TicketTransport): boolean {
  return transport.state === "connecting"
    || transport.state === "returning"
    || (transport.state === "failed" && !transport.actual);
}

export function ticketFromDetour(): TicketTransport {
  return project(useDetourStore.getState());
}

/** Session trip, shared with every visit to the Desk. An injected transport wins in tests. */
export function useTicketTransport(injected?: TicketTransport): TicketTransport {
  const trip = useDetourStore();
  if (injected) return injected;
  return project(trip);
}
