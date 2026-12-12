import { advanceRecommendationPlayback } from "~/hooks/useDeskRecommendationMetrics";
import type { Station } from "~/types/radio";
import { isHlsStreamUrl } from "~/utils/hlsPlayback";
import { normalizeStreamKey } from "~/utils/stationRanking";

export function matchesStationAudio(audio: HTMLAudioElement, station: Station) {
  const url = station.streamUrl ?? station.url;
  return audio.currentSrc.startsWith("blob:")
    ? isHlsStreamUrl(url)
    : Boolean(audio.currentSrc) && normalizeStreamKey(audio.currentSrc) === normalizeStreamKey(url);
}

export function canInvite(input: {
  quiet: boolean; sheet: boolean; typing: boolean; visible: boolean; carSurface: boolean;
}) {
  return input.visible && !input.quiet && !input.sheet && !input.typing && !input.carSurface;
}

/** Observe the existing element only. Seed a late Desk entry from its active
 * played range, never from a stored stamp. A pause or rebuffer restarts the
 * minute; it does not take back an invitation already made (the Desk hides it
 * while nothing is playing). */
export function watchTicketMinute(
  audio: HTMLAudioElement,
  seedOnEntry: boolean,
  matches: () => boolean,
  free: () => boolean,
  invite: () => void,
  /** Fires once the minute is earned, even when the offer stays hidden. */
  opportunity?: () => void,
) {
  const progress = { played: 0, lastTime: null as number | null };
  const ranges = audio.played;
  const end = ranges.length - 1;
  if (seedOnEntry && end >= 0 && !audio.paused && Math.abs(ranges.end(end) - audio.currentTime) < 1) {
    progress.lastTime = audio.currentTime;
    progress.played = Math.max(0, audio.currentTime - ranges.start(end));
  }
  let offered = false;
  let noted = false;
  const reset = () => {
    progress.played = 0;
    progress.lastTime = null;
  };
  const tick = () => {
    if (offered) return;
    advanceRecommendationPlayback(progress, {
      matches: matches(),
      playing: !audio.paused && !audio.ended && !audio.error,
      seeking: audio.seeking, ready: audio.readyState >= 3, currentTime: audio.currentTime,
    });
    if (progress.played >= 60 && !noted) {
      noted = true;
      opportunity?.();
    }
    if (progress.played >= 60 && free()) {
      offered = true;
      invite();
    }
  };
  const resets = ["waiting", "pause", "seeking", "stalled", "emptied", "loadstart", "error", "ended"];
  tick();
  audio.addEventListener("timeupdate", tick);
  for (const event of resets) audio.addEventListener(event, reset);
  return () => {
    audio.removeEventListener("timeupdate", tick);
    for (const event of resets) audio.removeEventListener(event, reset);
  };
}
