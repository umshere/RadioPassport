import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { PlayGlyph } from "~/components/PlayGlyph";
import { StationMark } from "~/components/home/HomeDepartures";
import { stationLocation } from "~/components/radio-passport/StationRow";
import { cleanTrackLine } from "~/services/keeper/cleanTitle";
import type { NowPlayingResponse } from "~/types/nowPlaying";
import type { Station } from "~/types/radio";
import { canPlayNativeHls, isHlsStreamUrl } from "~/utils/hlsPlayback";
import { upgradeHttpToHttps } from "~/utils/streamHeuristics";

const NOW_PLAYING_POLL_MS = 25_000;

type EmbedState = "idle" | "connecting" | "live" | "error";

export function embedStatusText(state: EmbedState, place: string): string {
  if (state === "connecting") return place ? `${place} · Connecting…` : "Connecting…";
  if (state === "error") return "Stream unavailable right now";
  if (state === "live") return place ? `${place} · Live` : "Live";
  return place || "Live radio";
}

function normalizeEmbedStreamUrl(raw: string): string {
  const trimmed = raw.trim();
  if (!trimmed) return "";
  try {
    const parsed = new URL(trimmed);
    if (parsed.protocol !== "http:" && parsed.protocol !== "https:") return "";
    return upgradeHttpToHttps(parsed.toString());
  } catch {
    return "";
  }
}

/**
 * Self-contained station player for iframe embeds (/embed/<uuid>).
 * Owns its own <audio> element, polls ICY metadata only while live, and never
 * invents song titles.
 */
export function EmbedPlayer({
  station,
  elsewhereHref,
}: {
  station: Station;
  elsewhereHref: string;
}) {
  const audioRef = useRef<HTMLAudioElement | null>(null);
  const hlsRef = useRef<{ destroy: () => void } | null>(null);
  const attemptRef = useRef(0);
  const [state, setState] = useState<EmbedState>("idle");
  const [trackLine, setTrackLine] = useState<string | null>(null);

  const streamUrl = useMemo(
    () => normalizeEmbedStreamUrl(station.streamUrl ?? station.url ?? ""),
    [station.streamUrl, station.url]
  );
  const place = stationLocation(station);

  const teardownHls = useCallback(() => {
    hlsRef.current?.destroy();
    hlsRef.current = null;
  }, []);

  const stopPlayback = useCallback(() => {
    attemptRef.current += 1;
    teardownHls();
    const audio = audioRef.current;
    if (audio) {
      audio.pause();
      audio.removeAttribute("src");
      audio.load();
    }
    setTrackLine(null);
    setState("idle");
  }, [teardownHls]);

  const startPlayback = useCallback(async () => {
    const audio = audioRef.current;
    if (!audio || !streamUrl) {
      setTrackLine(null);
      setState("error");
      return;
    }

    const attempt = ++attemptRef.current;
    teardownHls();
    setTrackLine(null);
    setState("connecting");

    try {
      if (isHlsStreamUrl(streamUrl) && !canPlayNativeHls(audio)) {
        const mod = await import("hls.js");
        if (attempt !== attemptRef.current) return;
        const Hls = mod.default;
        if (!Hls.isSupported()) {
          setState("error");
          return;
        }
        const instance = new Hls({ enableWorker: true, lowLatencyMode: true });
        hlsRef.current = instance;
        instance.on(Hls.Events.MANIFEST_PARSED, () => {
          if (attempt !== attemptRef.current) return;
          void audio.play().catch((err: unknown) => {
            if (attempt !== attemptRef.current) return;
            if ((err as { name?: string } | null)?.name === "AbortError") return;
            setState("error");
          });
        });
        instance.on(Hls.Events.ERROR, (_evt, data) => {
          if (attempt !== attemptRef.current) return;
          if (data.fatal) {
            teardownHls();
            setTrackLine(null);
            setState("error");
          }
        });
        instance.attachMedia(audio);
        instance.loadSource(streamUrl);
        return;
      }

      audio.src = streamUrl;
      await audio.play();
    } catch (err: unknown) {
      if (attempt !== attemptRef.current) return;
      if ((err as { name?: string } | null)?.name === "AbortError") return;
      setTrackLine(null);
      setState("error");
    }
  }, [streamUrl, teardownHls]);

  const togglePlay = () => {
    if (state === "live" || state === "connecting") {
      stopPlayback();
    } else {
      void startPlayback();
    }
  };

  useEffect(() => {
    return () => {
      stopPlayback();
    };
  }, [stopPlayback]);

  // Poll ICY track title only while playing. Never invent a title.
  useEffect(() => {
    if (state !== "live" || !streamUrl) return;
    let alive = true;

    const poll = async () => {
      try {
        const res = await fetch(`/api/now-playing?url=${encodeURIComponent(streamUrl)}`);
        if (!res.ok || !alive) return;
        const data = (await res.json()) as NowPlayingResponse;
        if (!alive) return;
        if (data.status === "ok" && data.track) {
          const clean = cleanTrackLine(data.track);
          setTrackLine(clean || null);
        } else {
          setTrackLine(null);
        }
      } catch {
        // Leave last known state quiet on transient poll failure.
      }
    };

    void poll();
    const timer = window.setInterval(poll, NOW_PLAYING_POLL_MS);
    return () => {
      alive = false;
      window.clearInterval(timer);
    };
  }, [state, streamUrl]);

  const isPlaying = state === "live" || state === "connecting";
  const statusLine = embedStatusText(state, place);
  const activeTrack = state === "live" ? trackLine : null;

  return (
    <main className="ew-embed" aria-label={`${station.name} live radio player`}>
      <audio
        ref={audioRef}
        preload="none"
        playsInline
        onPlaying={() => setState("live")}
        onPause={() => setState((prev) => (prev === "error" ? prev : "idle"))}
        onError={() => {
          setTrackLine(null);
          setState("error");
        }}
      />
      <div className="ew-embed-card">
        <button
          type="button"
          className={`ew-embed-play${state === "live" ? " is-live" : ""}`}
          onClick={togglePlay}
          aria-label={isPlaying ? `Pause ${station.name}` : `Play ${station.name}`}
          aria-pressed={isPlaying}
        >
          <PlayGlyph paused={isPlaying} />
        </button>

        <StationMark station={station} name={station.name} />

        <div className="ew-embed-meta">
          <p className="ew-embed-name" title={station.name}>
            {station.name}
          </p>
          <p className="ew-embed-sub" title={activeTrack || statusLine} data-track={activeTrack ? "true" : undefined}>
            {activeTrack || statusLine}
          </p>
        </div>

        <a
          className="ew-embed-link"
          href={elsewhereHref}
          target="_blank"
          rel="noopener noreferrer"
          aria-label={`Open ${station.name} on Elsewhere`}
        >
          {"Elsewhere \u2197\uFE0E"}
        </a>
      </div>
    </main>
  );
}
