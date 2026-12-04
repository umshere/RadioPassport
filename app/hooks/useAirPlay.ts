import { useEffect, useState } from "react";

/** Safari's own AirPlay calls on a media element; nothing else has them. */
type AirPlayElement = HTMLMediaElement & {
  webkitShowPlaybackTargetPicker?: () => void;
  webkitCurrentPlaybackTargetIsWireless?: boolean;
};

type AvailabilityEvent = Event & { availability?: string };

export function canAskForAirPlay(audio: HTMLMediaElement | null): boolean {
  return (
    !!audio &&
    typeof window !== "undefined" &&
    "WebKitPlaybackTargetAvailabilityEvent" in window &&
    typeof (audio as AirPlayElement).webkitShowPlaybackTargetPicker === "function"
  );
}

/**
 * AirPlay speakers for the one audio element. `available` is true only when
 * Safari says a speaker is on the network, so other browsers never see a
 * button that does nothing. `active` is true while the sound is on a speaker.
 */
export function useAirPlay(audio: HTMLMediaElement | null) {
  const [available, setAvailable] = useState(false);
  const [active, setActive] = useState(false);

  useEffect(() => {
    if (!audio || !canAskForAirPlay(audio)) {
      setAvailable(false);
      setActive(false);
      return;
    }
    const element = audio as AirPlayElement;
    const onAvailability = (event: Event) =>
      setAvailable((event as AvailabilityEvent).availability === "available");
    const onWireless = () => setActive(Boolean(element.webkitCurrentPlaybackTargetIsWireless));
    // Adding the listener is what starts Safari watching for speakers.
    element.addEventListener("webkitplaybacktargetavailabilitychanged", onAvailability);
    element.addEventListener("webkitcurrentplaybacktargetiswirelesschanged", onWireless);
    onWireless();
    return () => {
      element.removeEventListener("webkitplaybacktargetavailabilitychanged", onAvailability);
      element.removeEventListener("webkitcurrentplaybacktargetiswirelesschanged", onWireless);
    };
  }, [audio]);

  const choose = () => {
    if (!audio || !canAskForAirPlay(audio)) return;
    // Must run inside the tap; Safari opens its own speaker list.
    (audio as AirPlayElement).webkitShowPlaybackTargetPicker?.();
  };

  return { available, active, choose };
}
