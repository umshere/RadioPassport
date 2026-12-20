import { useEffect, useRef } from "react";
import { useKeeperStore } from "~/state/keeperStore";
import { usePlayerNoticeStore } from "~/state/playerNoticeStore";
import { usePlayerStore } from "~/state/playerStore";
import { useRoomStore } from "~/state/roomStore";
import { readKeeperFact } from "./keeperFactClient";
import { describeMemory, type MemoryContext } from "./keeperMemory";
import {
  labelFor,
  localMurmur,
  MURMUR_EVERY_MS,
  MURMUR_FIRST_MS,
  MURMUR_MAX_PER_STATION,
  MURMUR_SHOW_MS,
  planMurmurs,
  type MurmurStep,
} from "./keeperMurmur";
import type { KeeperView } from "./useKeeper";

const STAMP_BLACKOUT_START_MS = 45_000;
const STAMP_BLACKOUT_END_MS = 68_000;
const TRACK_CHANGE_DEBOUNCE_MS = 4500;
const LATE_NIGHT_MIN_GAP_MS = 90_000;
const TRAIL_LINGER_MS = 90_000;

/**
 * The keeper does something now and then. While a station plays and nobody is
 * talking to it: a beat of "reading" (the searching pose), then a line beside
 * it — the artist on air (reacting quickly on song changes), a genre, an hour,
 * or a place's music culture — spoken unasked and gone in ten seconds.
 * It stops when the sheet opens, when the tab is hidden, when the listener
 * asks it to be quiet, or after eight lines.
 */
export function useKeeperMurmurs(view: KeeperView, askEnabled: boolean) {
  const stationId = usePlayerStore((state) => state.nowPlaying?.uuid ?? null);
  const stationName = usePlayerStore((state) => state.nowPlaying?.name ?? "");
  const trackArtist = view.facts?.track?.artist ?? null;
  const trackTitle = view.facts?.track?.title ?? null;
  const trackRaw = useRoomStore((state) => state.room.signal.track?.raw ?? null);
  const hushed = useKeeperStore((state) => state.hushed);
  const factsRef = useRef(view.facts);
  factsRef.current = view.facts;
  const plan = useRef<{
    stationId: string | null;
    steps: MurmurStep[];
    at: number;
    count: number;
    since: number;
    artist: string | null;
  }>({ stationId: null, steps: [], at: 0, count: 0, since: 0, artist: null });
  const seq = useRef(0);
  const memoryRef = useRef<MemoryContext | null>(null);
  const visitRef = useRef<{ stationId: string; since: number } | null>(null);
  const active = view.present && !view.sheetOpen && !hushed && Boolean(stationId);

  // Record persistent station visits and anonymous A→B trails after lingering ≥ 90s.
  useEffect(() => {
    if (!stationId) {
      visitRef.current = null;
      memoryRef.current = null;
      return;
    }
    const prev = visitRef.current;
    if (prev && prev.stationId === stationId) return;
    const now = Date.now();
    if (prev && now - prev.since >= TRAIL_LINGER_MS) {
      fetch("/api/trail", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ from: prev.stationId, to: stationId }),
        keepalive: true,
      }).catch(() => {});
    }
    const station = usePlayerStore.getState().nowPlaying;
    const facts = factsRef.current;
    const place = facts?.city || station?.city || station?.country || "";
    const country = facts?.station.country || station?.country || "";
    const language = facts?.station.language || station?.language || "";
    const store = useKeeperStore.getState();
    memoryRef.current = describeMemory(
      { recentTracks: store.recentTracks, visits: store.visits },
      { stationId, place, country, language, artist: facts?.track?.artist ?? null },
      now,
    );
    store.recordVisit({
      stationId,
      stationName: stationName || station?.name || "",
      place,
      country,
      language,
      at: now,
    });
    visitRef.current = { stationId, since: now };
  }, [stationId, stationName]);

  useEffect(() => {
    if (!stationId) return;
    const raw = trackRaw || [trackArtist, trackTitle].filter(Boolean).join(" - ");
    if (!raw) return;
    useKeeperStore.getState().recordTrack({
      stationId,
      stationName,
      artist: trackArtist,
      title: trackTitle,
      raw,
    });
  }, [stationId, stationName, trackArtist, trackTitle, trackRaw]);

  useEffect(() => {
    const store = useKeeperStore.getState();
    if (!active || !stationId) {
      store.setMurmur(null);
      return;
    }
    if (plan.current.stationId !== stationId) {
      const facts = factsRef.current;
      plan.current = {
        stationId,
        steps: facts ? planMurmurs(facts) : [],
        at: 0,
        count: 0,
        since: Date.now(),
        artist: null,
      };
    }
    let cancelled = false;
    let timer: number | undefined;
    let hide: number | undefined;

    const pick = (): MurmurStep | null => {
      const facts = factsRef.current;
      const state = plan.current;
      const artist = facts?.track?.artist ?? null;
      if (artist && askEnabled && state.artist !== artist) {
        state.artist = artist;
        return { type: "fact", kind: "artist", name: artist };
      }
      while (state.at < state.steps.length) {
        const step = state.steps[state.at++]!;
        if (step.type === "fact" && !askEnabled) continue;
        return step;
      }
      return null;
    };

    const say = (topic: string, text: string, basis: "station" | "notebook") => {
      seq.current += 1;
      const id = seq.current;
      useKeeperStore.getState().setMurmur({ id, topic, text, basis });
      plan.current.count += 1;
      hide = window.setTimeout(() => {
        if (useKeeperStore.getState().murmur?.id === id) useKeeperStore.getState().setMurmur(null);
      }, MURMUR_SHOW_MS);
    };

    const nextGap = () => {
      const hour = new Date().getHours();
      return hour < 5 || hour >= 23
        ? Math.max(MURMUR_EVERY_MS, LATE_NIGHT_MIN_GAP_MS)
        : MURMUR_EVERY_MS;
    };

    const tick = async () => {
      if (cancelled) return;
      const elapsed = Date.now() - plan.current.since;
      if (elapsed >= STAMP_BLACKOUT_START_MS && elapsed < STAMP_BLACKOUT_END_MS) {
        timer = window.setTimeout(tick, STAMP_BLACKOUT_END_MS - elapsed + 1000);
        return;
      }
      const facts = factsRef.current;
      const storeNow = useKeeperStore.getState();
      const noticeNow = usePlayerNoticeStore.getState().notice;
      if (document.hidden || !facts || storeNow.murmur || storeNow.scene === "passport" || noticeNow) {
        timer = window.setTimeout(tick, 6000);
        return;
      }
      if (plan.current.count >= MURMUR_MAX_PER_STATION) return;
      // Two tries: a step with nothing to say (or a fact that never came)
      // must not leave the keeper silent for another half minute.
      for (let attempt = 0; attempt < 2; attempt += 1) {
        const step = pick();
        if (!step) return;
        let text: string | null = null;
        if (step.type === "local") {
          text = localMurmur(step, facts, {
            listenerHour: new Date().getHours(),
            minutesHere: Math.round((Date.now() - plan.current.since) / 60000),
            memory: memoryRef.current,
          });
        } else {
          text = await readKeeperFact(stationId, step.kind, step.name);
        }
        if (cancelled) return;
        // Never overwrite a stamp bubble or notice that landed while reading.
        const after = useKeeperStore.getState();
        if (after.murmur || after.scene === "passport" || usePlayerNoticeStore.getState().notice) {
          break;
        }
        if (text) {
          say(labelFor(step, facts), text, step.type === "fact" ? "notebook" : "station");
          break;
        }
      }
      timer = window.setTimeout(tick, nextGap() + Math.round(Math.random() * 8000));
    };

    const hasNewArtist = Boolean(trackArtist && askEnabled && plan.current.artist !== trackArtist);
    const delay = hasNewArtist
      ? TRACK_CHANGE_DEBOUNCE_MS
      : plan.current.count === 0
        ? MURMUR_FIRST_MS
        : nextGap();
    timer = window.setTimeout(tick, delay);
    return () => {
      cancelled = true;
      if (timer) window.clearTimeout(timer);
      if (hide) window.clearTimeout(hide);
      useKeeperStore.getState().setMurmur(null);
    };
  }, [active, askEnabled, stationId, trackArtist, trackTitle]);
}
