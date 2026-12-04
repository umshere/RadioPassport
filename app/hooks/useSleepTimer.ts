import { useEffect, useState } from "react";
import { isCasting } from "~/state/castStore";
import { usePlayerStore } from "~/state/playerStore";
import {
  sleepMinutesLeft,
  sleepVolumeShare,
  useSleepTimerStore,
} from "~/state/sleepTimerStore";

/**
 * Runs the sleep timer against the one audio element: fades the last stretch,
 * pauses at the end, then puts the volume back. A pause by the listener ends
 * the timer. Checked once a second against the clock, so a throttled
 * background tab still stops on time. iPhones ignore page volume, so there the
 * sound simply pauses at the end.
 */
export function useSleepTimer() {
  const endsAt = useSleepTimerStore((state) => state.endsAt);
  const minutes = useSleepTimerStore((state) => state.minutes);
  const cancel = useSleepTimerStore((state) => state.cancel);
  const isPlaying = usePlayerStore((state) => state.isPlaying);
  const [now, setNow] = useState(() => Date.now());

  useEffect(() => {
    if (endsAt !== null && !isPlaying) cancel();
  }, [cancel, endsAt, isPlaying]);

  useEffect(() => {
    if (endsAt === null) return;
    const restore = () => {
      const { audioElement, volume } = usePlayerStore.getState();
      if (audioElement) audioElement.volume = volume;
    };
    const tick = () => {
      const at = Date.now();
      setNow(at);
      const { audioElement, volume, playPause } = usePlayerStore.getState();
      const remaining = endsAt - at;
      if (remaining <= 0) {
        // On a speaker the page is silent: the pause goes to the speaker.
        if (isCasting()) usePlayerStore.getState().setIsPlaying(false);
        else if (audioElement && !audioElement.paused) playPause();
        restore();
        cancel();
        return;
      }
      if (audioElement) audioElement.volume = volume * sleepVolumeShare(remaining);
    };
    tick();
    const timer = window.setInterval(tick, 1000);
    return () => {
      window.clearInterval(timer);
      restore();
    };
  }, [cancel, endsAt]);

  return { minutes, minutesLeft: sleepMinutesLeft(endsAt, now) };
}
