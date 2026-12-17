/**
 * One turn of speech input that always ends. Browsers (iPhone Safari above all)
 * can leave recognition open with no result and no end event, so silence, a
 * hard limit and a stop that goes unanswered all finish the turn ourselves.
 */
type Result = { 0?: { transcript?: string } };
export type Recognition = {
  lang: string;
  continuous: boolean;
  interimResults: boolean;
  start: () => void;
  stop: () => void;
  abort: () => void;
  onstart?: (() => void) | null;
  onaudiostart?: (() => void) | null;
  onsoundstart?: (() => void) | null;
  onspeechstart?: (() => void) | null;
  onresult: ((event: { results: ArrayLike<Result> }) => void) | null;
  onerror: ((event: { error?: string }) => void) | null;
  onend: (() => void) | null;
};

export const NO_SPEECH_MS = 7000;
export const PAUSE_MS = 1500;
export const STOP_GRACE_MS = 900;
export const LIMIT_MS = 15000;

export function listen(
  recognition: Recognition,
  lang: string,
  {
    onWords,
    onDone,
    onTrace,
  }: {
    onWords: (soFar: string) => void;
    onDone: (heard: string, denied: boolean) => void;
    onTrace?: (event: string) => void;
  },
) {
  let heard = "";
  let denied = false;
  let done = false;
  let quiet: ReturnType<typeof setTimeout> | undefined;
  let grace: ReturnType<typeof setTimeout> | undefined;
  let limit: ReturnType<typeof setTimeout> | undefined;

  const finish = (words: string, shouldAbort = true) => {
    if (done) return;
    done = true;
    clearTimeout(quiet);
    clearTimeout(grace);
    clearTimeout(limit);
    recognition.onstart =
      recognition.onaudiostart =
      recognition.onsoundstart =
      recognition.onspeechstart =
      recognition.onresult =
      recognition.onerror =
      recognition.onend =
        null;
    if (shouldAbort) {
      onTrace?.("abort_call");
      try {
        recognition.abort();
      } catch {
        // Already gone.
      }
    }
    onDone(words, denied);
  };

  /** Ask it to wrap up; take what we have if it never answers. */
  const stop = () => {
    if (done || grace !== undefined) return;
    onTrace?.("stop_call");
    try {
      recognition.stop();
    } catch {
      // Not started, or already stopping.
    }
    grace = setTimeout(() => {
      onTrace?.("timeout_grace");
      finish(heard, true);
    }, STOP_GRACE_MS);
  };

  recognition.lang = lang;
  recognition.continuous = false;
  recognition.interimResults = true;
  recognition.onstart = () => onTrace?.("onstart");
  recognition.onaudiostart = () => onTrace?.("onaudiostart");
  recognition.onsoundstart = () => onTrace?.("onsoundstart");
  recognition.onspeechstart = () => onTrace?.("onspeechstart");
  recognition.onresult = (event) => {
    heard = Array.from(event.results, (result) => result[0]?.transcript ?? "")
      .join("")
      .trim();
    onTrace?.(`onresult:${heard.length}`);
    onWords(heard);
    clearTimeout(quiet);
    quiet = setTimeout(stop, PAUSE_MS);
  };
  recognition.onerror = (event) => {
    onTrace?.(`onerror:${event.error ?? "unknown"}`);
    denied = event.error === "not-allowed" || event.error === "service-not-allowed";
    finish(heard, false);
  };
  recognition.onend = () => {
    onTrace?.("onend");
    finish(heard, false);
  };
  onTrace?.("start_call");
  try {
    recognition.start();
  } catch (err) {
    onTrace?.(`start_throw:${err instanceof Error ? err.message : String(err)}`);
    finish("", false);
    return null;
  }
  quiet = setTimeout(stop, NO_SPEECH_MS);
  limit = setTimeout(() => {
    onTrace?.("timeout_limit");
    finish(heard, true);
  }, LIMIT_MS);

  return {
    stop,
    /** Let go without acting on anything said. */
    cancel: () => {
      onTrace?.("cancel");
      finish("", true);
    },
  };
}
