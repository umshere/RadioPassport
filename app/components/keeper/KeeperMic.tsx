import { useEffect, useRef, useState } from "react";
import { VOICE } from "./keeperVoice";

type Result = { isFinal?: boolean; 0?: { transcript?: string } };
type Recognition = {
  lang: string;
  continuous: boolean;
  interimResults: boolean;
  start: () => void;
  stop: () => void;
  abort: () => void;
  onresult: ((event: { results: ArrayLike<Result> }) => void) | null;
  onerror: ((event: { error?: string }) => void) | null;
  onend: (() => void) | null;
};

function recognitionCtor(): (new () => Recognition) | null {
  if (typeof window === "undefined") return null;
  const host = window as unknown as {
    SpeechRecognition?: new () => Recognition;
    webkitSpeechRecognition?: new () => Recognition;
  };
  return host.SpeechRecognition ?? host.webkitSpeechRecognition ?? null;
}

/** False on the server and in browsers with no speech input: typing stays. */
export function useCanHear(): boolean {
  const [can, setCan] = useState(false);
  useEffect(() => setCan(Boolean(recognitionCtor())), []);
  return can;
}

const HOLD_MS = 500;

export type MicProps = {
  /** The listener started speaking: quiet the radio. */
  onStart: () => void;
  onWords: (soFar: string) => void;
  /** Listening is over: bring the radio back, then act on what was said. */
  onEnd: (heard: string, denied: boolean) => void;
};

/**
 * Hold to talk; a short tap listens until you stop speaking. Never open unless
 * pressed, and nothing here touches the station's audio.
 */
export function KeeperMic({ onStart, onWords, onEnd }: MicProps) {
  const [live, setLive] = useState(false);
  const active = useRef<Recognition | null>(null);
  const pressedAt = useRef(0);
  const handlers = useRef({ onStart, onWords, onEnd });
  handlers.current = { onStart, onWords, onEnd };

  useEffect(
    () => () => {
      const recognition = active.current;
      if (!recognition) return;
      recognition.onresult = recognition.onerror = recognition.onend = null;
      recognition.abort();
      handlers.current.onEnd("", false);
    },
    [],
  );

  const start = () => {
    const Ctor = recognitionCtor();
    if (!Ctor || active.current) return;
    const recognition = new Ctor();
    recognition.lang = navigator.language || "en-US";
    recognition.continuous = false;
    recognition.interimResults = true;
    let heard = "";
    let denied = false;
    recognition.onresult = (event) => {
      heard = Array.from(event.results, (result) => result[0]?.transcript ?? "")
        .join("")
        .trim();
      handlers.current.onWords(heard);
    };
    recognition.onerror = (event) => {
      denied = event.error === "not-allowed" || event.error === "service-not-allowed";
    };
    recognition.onend = () => {
      active.current = null;
      setLive(false);
      handlers.current.onEnd(heard, denied);
    };
    try {
      handlers.current.onStart();
      recognition.start();
      active.current = recognition;
      setLive(true);
    } catch {
      handlers.current.onEnd("", false);
    }
  };

  const stop = () => active.current?.stop();

  return (
    <button
      type="button"
      className={`ew-counter-mic${live ? " is-live" : ""}`}
      aria-pressed={live}
      aria-label={live ? VOICE.micStop : VOICE.micStart}
      onPointerDown={(event) => {
        if (event.button !== 0) return;
        if (live) {
          stop();
          return;
        }
        pressedAt.current = event.timeStamp;
        start();
      }}
      onPointerUp={(event) => {
        if (pressedAt.current && event.timeStamp - pressedAt.current > HOLD_MS) stop();
        pressedAt.current = 0;
      }}
      // Keyboard and screen readers: no pointer, so the click is the switch.
      onClick={(event) => {
        if (event.detail !== 0) return;
        if (live) stop();
        else start();
      }}
      onContextMenu={(event) => event.preventDefault()}
    >
      <svg viewBox="0 0 24 24" width="20" height="20" aria-hidden="true" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round">
        <rect x="9" y="3.5" width="6" height="10" rx="3" />
        <path d="M6 11a6 6 0 0 0 12 0M12 17v3.5M9 20.5h6" />
      </svg>
    </button>
  );
}
