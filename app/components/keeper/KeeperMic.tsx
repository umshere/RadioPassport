import { useEffect, useRef, useState } from "react";
import { closeMicSession, openMicSession } from "~/utils/audioSession";
import { VOICE } from "./keeperVoice";
import { listen, type Recognition } from "./keeperListen";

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

function audioSnapshot(): string {
  if (typeof navigator === "undefined") return "";
  const nav = navigator as Navigator & { audioSession?: { type?: string } };
  const session = nav.audioSession?.type ?? "n/a";
  const audio = typeof document !== "undefined" ? document.querySelector<HTMLAudioElement>("audio") : null;
  const paused = audio ? String(audio.paused) : "none";
  const ready = audio ? String(audio.readyState) : "-";
  return `sess=${session} paused=${paused} rs=${ready}`;
}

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
  const [debug, setDebug] = useState(false);
  const [logs, setLogs] = useState<string[]>([]);
  const active = useRef<ReturnType<typeof listen> | null>(null);
  const pressedAt = useRef(0);
  const handlers = useRef({ onStart, onWords, onEnd });
  handlers.current = { onStart, onWords, onEnd };

  useEffect(() => {
    setDebug(new URLSearchParams(window.location.search).get("micdebug") === "1");
  }, []);

  const trace = (msg: string) => {
    if (!debug) return;
    const t = new Date().toISOString().slice(14, 23);
    setLogs((prev) => [...prev.slice(-11), `${t} ${msg} (${audioSnapshot()})`]);
  };

  // Closing the sheet or leaving the page lets go of the microphone.
  useEffect(() => {
    const away = () => {
      if (document.visibilityState === "hidden") active.current?.cancel();
    };
    document.addEventListener("visibilitychange", away);
    return () => {
      document.removeEventListener("visibilitychange", away);
      active.current?.cancel();
    };
  }, []);

  const start = () => {
    const Ctor = recognitionCtor();
    if (!Ctor || active.current) return;
    trace("press");
    handlers.current.onStart();
    openMicSession();
    trace("after_openMicSession");
    const session = listen(new Ctor(), navigator.language || "en-US", {
      onTrace: trace,
      onWords: (words) => handlers.current.onWords(words),
      onDone: (heard, denied) => {
        active.current = null;
        setLive(false);
        closeMicSession();
        trace(`done heard=${heard.length} denied=${denied}`);
        handlers.current.onEnd(heard, denied);
      },
    });
    if (!session) return;
    active.current = session;
    setLive(true);
  };

  const stop = () => active.current?.stop();

  return (
    <>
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
      {debug && logs.length > 0 ? (
        <pre
          style={{
            position: "fixed",
            left: 8,
            right: 8,
            top: 8,
            zIndex: 9999,
            maxHeight: 160,
            overflow: "auto",
            margin: 0,
            padding: 8,
            fontSize: 10,
            lineHeight: 1.3,
            background: "rgba(0,0,0,0.9)",
            color: "#9ef0a7",
            border: "1px solid #444",
            pointerEvents: "none",
            whiteSpace: "pre-wrap",
          }}
        >
          {logs.join("\n")}
        </pre>
      ) : null}
    </>
  );
}
