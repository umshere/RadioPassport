type AudioSession = { type: string };

type NavigatorWithAudioSession = Navigator & {
  audioSession?: AudioSession;
};

let applied = false;

export function setPlaybackAudioSession(): void {
  if (applied) return;
  if (typeof navigator === "undefined") return;
  applied = true;
  if (!("audioSession" in navigator)) return;
  try {
    (navigator as NavigatorWithAudioSession).audioSession!.type = "playback";
  } catch {
    // Older WebKit exposes the slot but rejects the assignment.
  }
}

function setType(type: string): void {
  if (typeof navigator === "undefined" || !("audioSession" in navigator)) return;
  try {
    (navigator as NavigatorWithAudioSession).audioSession!.type = type;
  } catch {
    // Older WebKit rejects the assignment.
  }
}

/**
 * In the "playback" session an iPhone gives the microphone nothing, so speech
 * input hangs once a station has played. Open the session for the mic, then put
 * it back the way the radio had it.
 */
export function openMicSession(): void {
  setType("play-and-record");
}

export function closeMicSession(): void {
  setType(applied ? "playback" : "auto");
}

export function isIosDevice(userAgent?: string): boolean {
  const ua =
    userAgent ?? (typeof navigator !== "undefined" ? navigator.userAgent : "");
  if (!ua) return false;
  if (/iPhone|iPad|iPod/i.test(ua)) return true;
  const maxTouchPoints =
    typeof navigator !== "undefined" ? navigator.maxTouchPoints ?? 0 : 0;
  return /Macintosh/i.test(ua) && maxTouchPoints > 1;
}
