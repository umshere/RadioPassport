import { useEffect, useState } from "react";
import { usePlayerStore } from "~/state/playerStore";
import type { Station } from "~/types/radio";
import { matchesStationAudio } from "./ticketInvitation";
import type { TicketTransport } from "./DeskTicket";

type Trip = Omit<Exclude<TicketTransport, { state: "idle" }>, "onReturn" | "onRetry">;

/** Temporary bridge for the existing player. K07 will own the session and queue snapshot. */
export function useTicketTransport(injected?: TicketTransport): TicketTransport {
  const [trip, setTrip] = useState<Trip | null>(null);
  const selected = usePlayerStore((s) => s.nowPlaying);
  const audio = usePlayerStore((s) => s.audioElement);
  const startStation = usePlayerStore((s) => s.startStation);
  useEffect(() => {
    if (!trip) return;
    if (selected?.uuid !== trip.target.uuid) {
      setTrip(null);
      return;
    }
    if (trip.state !== "connecting" || !audio) return;
    const update = (state: "away" | "failed") => {
      if (usePlayerStore.getState().nowPlaying?.uuid !== trip.target.uuid) return;
      if (!matchesStationAudio(audio, trip.target)) return;
      setTrip({ ...trip, state });
    };
    const playing = () => update("away");
    const failed = () => update("failed");
    audio.addEventListener("playing", playing);
    audio.addEventListener("error", failed);
    return () => {
      audio.removeEventListener("playing", playing);
      audio.removeEventListener("error", failed);
    };
  }, [audio, selected, trip]);

  if (injected) return injected;
  const tune = (target: Station) => startStation(target, { preserveQueue: true, autoPlay: true });
  if (trip && trip.target.uuid === selected?.uuid) {
    return {
      ...trip,
      onReturn: () => { setTrip(null); tune(trip.origin); },
      onRetry: () => { setTrip({ ...trip, state: "connecting" }); tune(trip.target); },
    };
  }
  return {
    state: "idle",
    onSwitch: (target) => {
      if (!selected) return;
      const intent = selected.countryCode === target.countryCode ? "city_music" : "language_abroad";
      setTrip({ state: "connecting", origin: selected, target, intent });
      tune(target);
    },
  };
}
