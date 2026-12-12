import { createElement } from "react";
import { renderToStaticMarkup } from "react-dom/server";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { TicketStatus } from "~/components/desk/DeskTicket";
import { tidyStationName } from "~/components/keeper/keeperFacts";
import { VOICE } from "~/components/keeper/keeperVoice";
import { stampForContinuousSession } from "~/components/radio-passport/JourneyBridge";
import { stationOnTheDesk, ticketFromDetour } from "~/components/desk/useTicketTransport";
import { requestJourney } from "~/services/keeper/journeyClient";
import { claimDetourFailure, recoveryAlternate, useDetourStore } from "~/state/detourStore";
import { stationStampId, useJourneyStore, type PassportStamp } from "~/state/journeyStore";
import { usePlayerStore } from "~/state/playerStore";
import { useStationAvailabilityStore } from "~/state/stationAvailabilityStore";
import type { QueueSession, Station } from "~/types/radio";
import { CURATED_STATIONS } from "~/utils/curatedStations";
import { nearbyStations } from "~/utils/stationRanking";
import * as usage from "~/utils/usage";

const station = (id: string) => CURATED_STATIONS.find((item) => item.uuid === `ew-curated-${id}`)!;
const mango = station("radio-mango");
const kochi = station("akashvani-kochi");
const rainbow = station("fm-rainbow-kochi");
const suno = station("radio-suno-917");
const olive = station("radio-olive-1063");

const shelf: QueueSession = {
  queueId: "shelf:kochi-night",
  queueSourceType: "country",
  queueSourceLabel: "Kerala shelf",
  queueSourceContext: { country: "India", description: "ordered departure" },
  stations: [kochi, mango, rainbow],
};

type FakeAudio = EventTarget & {
  currentSrc: string;
  currentTime: number;
  paused: boolean;
  error: { code: number } | null;
  canPlayType: (type: string) => string;
  pause: ReturnType<typeof vi.fn>;
  play: ReturnType<typeof vi.fn>;
  load: ReturnType<typeof vi.fn>;
  removeAttribute: ReturnType<typeof vi.fn>;
};

function fakeAudio(src: string, canPlay = true): FakeAudio {
  const audio = Object.assign(new EventTarget(), {
    currentSrc: src,
    currentTime: 0,
    paused: false,
    error: null as { code: number } | null,
    canPlayType: (type: string) => canPlay && /mpeg|aac|mp4|ogg|flac/i.test(type) ? "probably" : "",
    pause: vi.fn(),
    play: vi.fn(() => Promise.resolve()),
    load: vi.fn(),
    removeAttribute: vi.fn(),
  });
  return audio as unknown as FakeAudio;
}

function hear(audio: FakeAudio, playing: Station) {
  audio.error = null;
  audio.currentSrc = playing.streamUrl ?? playing.url;
  audio.dispatchEvent(new Event("playing"));
}

function fail(audio: FakeAudio) {
  audio.error = { code: 2 };
  audio.dispatchEvent(new Event("error"));
}

function ids(list: Station[]) {
  return list.map((item) => item.uuid);
}

function pressNext() {
  const state = usePlayerStore.getState();
  const next = state.queue[(state.currentStationIndex + 1) % state.queue.length];
  if (!next) throw new Error("The restored queue has no following station");
  state.startStation(next, { preserveQueue: true, autoPlay: true });
  return next;
}

function board(audio = fakeAudio(mango.streamUrl!)) {
  usePlayerStore.getState().setAudioElement(audio as unknown as HTMLAudioElement);
  usePlayerStore.getState().setQueueSession(shelf, 1);
  usePlayerStore.setState({ nowPlaying: mango, isPlaying: true });
  return audio;
}

function priorStamp(): PassportStamp {
  return {
    id: stationStampId(mango.uuid, "Kochi", "India"),
    stationId: mango.uuid,
    stationName: mango.name,
    city: "Kochi",
    country: "India",
    countryCode: "IN",
    language: "Malayalam",
    telemetry: "128k",
    stampedAt: 1_700_000_000_000,
  };
}

beforeEach(() => {
  useDetourStore.getState().reset();
  useStationAvailabilityStore.setState({ failuresById: {} });
  useJourneyStore.setState({ stamps: [], playedStationIds: [], hydrated: true });
  const player = usePlayerStore.getState();
  player.setAudioElement(null);
  player.clearQueue();
  player.setNowPlaying(null);
  player.setIsPlaying(false);
});

describe("K07 · Confirm before switching and restore the original list", () => {
  it("sends one tune, marks the destination live only after its audio, then restores the queue", () => {
    const land = vi.spyOn(usage, "logUsage");
    const audio = board();
    const stamp = priorStamp();
    useJourneyStore.setState({ stamps: [stamp] });
    const liveQueue = usePlayerStore.getState().queue;
    const before = usePlayerStore.getState().playbackGeneration;
    const trip = useDetourStore.getState();

    trip.confirm(suno, "language_abroad");
    trip.confirm(suno, "language_abroad");

    const connecting = useDetourStore.getState();
    const player = usePlayerStore.getState();
    expect(player.playbackGeneration).toBe(before + 1);
    expect(player.nowPlaying?.uuid).toBe(suno.uuid);
    expect(connecting.phase).toBe("connecting");
    expect(connecting.countedListen).toBe(false);
    expect(connecting.snapshot?.generation).toBe(before);
    expect(connecting.ownedGeneration).toBe(before + 1);
    expect(ids(connecting.snapshot?.queue ?? [])).toEqual(ids(shelf.stations));
    expect(connecting.snapshot?.index).toBe(1);
    expect(connecting.snapshot?.queueId).toBe(shelf.queueId);
    expect(connecting.snapshot?.queueSourceLabel).toBe("Kerala shelf");
    liveQueue.push({ ...olive });
    expect(connecting.snapshot?.queue).toHaveLength(3);
    expect(stationOnTheDesk(ticketFromDetour(), player.nowPlaying)?.uuid).toBe(mango.uuid);
    expect(renderToStaticMarkup(createElement(TicketStatus, { transport: ticketFromDetour() as Exclude<ReturnType<typeof ticketFromDetour>, { state: "idle" }> })))
      .toContain("Connecting to Radio Suno");

    hear(audio, suno);
    audio.currentTime = 45;
    const away = useDetourStore.getState();
    expect(away.phase).toBe("away");
    expect(away.countedListen).toBe(true);
    expect(away.heardTarget).toBe(true);
    expect(stationOnTheDesk(ticketFromDetour(), usePlayerStore.getState().nowPlaying)?.uuid).toBe(suno.uuid);
    expect(renderToStaticMarkup(createElement(TicketStatus, { transport: ticketFromDetour() as Exclude<ReturnType<typeof ticketFromDetour>, { state: "idle" }> })))
      .toContain("Back to Radio Mango");
    expect(land).toHaveBeenCalledWith("land");
    expect(useJourneyStore.getState().stamps).toEqual([stamp]);

    const generation = usePlayerStore.getState().playbackGeneration;
    useDetourStore.getState().returnToOrigin();
    useDetourStore.getState().returnToOrigin();
    expect(usePlayerStore.getState().playbackGeneration).toBe(generation + 1);
    expect(useDetourStore.getState().phase).toBe("returning");
    expect(stationOnTheDesk(ticketFromDetour(), usePlayerStore.getState().nowPlaying)?.uuid).toBe(suno.uuid);

    const returnedAt = 5_000_000;
    hear(audio, mango);
    const restored = usePlayerStore.getState();
    expect(useDetourStore.getState().phase).toBe("idle");
    expect(useDetourStore.getState().snapshot).toBeNull();
    expect(restored.nowPlaying?.uuid).toBe(mango.uuid);
    expect(ids(restored.queue)).toEqual(ids(shelf.stations));
    expect(restored.currentStationIndex).toBe(1);
    expect(restored.queueId).toBe(shelf.queueId);
    expect(restored.queueSourceType).toBe(shelf.queueSourceType);
    expect(restored.queueSourceLabel).toBe(shelf.queueSourceLabel);
    expect(restored.queueSourceContext).toEqual(shelf.queueSourceContext);
    expect(useJourneyStore.getState().stamps).toEqual([stamp]);
    expect(useJourneyStore.getState().playedStationIds).not.toContain(suno.uuid);
    expect(stampForContinuousSession(mango, returnedAt, returnedAt + 45_000, true)).toBeNull();

    expect(pressNext().uuid).toBe(rainbow.uuid);
    const afterNext = usePlayerStore.getState();
    expect(ids(afterNext.queue)).toEqual(ids(shelf.stations));
    expect(afterNext.queueId).toBe(shelf.queueId);
    expect(afterNext.currentStationIndex).toBe(2);
    land.mockRestore();
  });

  it("keeps the trip in session memory and out of storage when the Desk unmounts", () => {
    const saved = new Map<string, string>();
    vi.stubGlobal("window", {
      localStorage: {
        getItem: (key: string) => saved.get(key) ?? null,
        setItem: (key: string, value: string) => { saved.set(key, value); },
        removeItem: (key: string) => { saved.delete(key); },
      },
      location: { protocol: "https:", origin: "https://elsewheremusic.com" },
    });
    try {
      const audio = board();
      useDetourStore.getState().confirm(suno, "language_abroad");
      hear(audio, suno);
      expect(useDetourStore.getState().phase).toBe("away");
      expect(ticketFromDetour().state).toBe("away");
      const stored = [...saved.values()].join("\n");
      expect(stored).not.toContain("Kerala shelf");
      expect(stored).not.toContain("ownedGeneration");
      expect([...saved.keys()].join(" ")).not.toContain("detour");
      expect(useDetourStore.getState().snapshot?.queueId).toBe(shelf.queueId);
      useDetourStore.getState().reset();
      expect(useDetourStore.getState().phase).toBe("idle");
      expect(useDetourStore.getState().snapshot).toBeNull();
    } finally {
      vi.unstubAllGlobals();
    }
  });
});

describe("K07 · An unrelated tune supersedes the detour", () => {
  it("retires the way back and ignores a late playback callback", () => {
    const audio = board();
    useDetourStore.getState().confirm(suno, "language_abroad");
    hear(audio, suno);
    expect(useDetourStore.getState().phase).toBe("away");

    usePlayerStore.getState().startStation(olive, { autoPlay: true });
    expect(useDetourStore.getState().phase).toBe("idle");
    expect(useDetourStore.getState().snapshot).toBeNull();

    hear(audio, suno);
    fail(audio);
    useDetourStore.getState().returnToOrigin();
    const player = usePlayerStore.getState();
    expect(player.nowPlaying?.uuid).toBe(olive.uuid);
    expect(ids(player.queue)).toEqual([olive.uuid]);
    expect(player.queueId).toBe(`direct:${olive.uuid}`);
  });

  it("keeps the way back when Next only re-tunes the destination", () => {
    const audio = board();
    useDetourStore.getState().confirm(suno, "language_abroad");
    hear(audio, suno);

    expect(pressNext().uuid).toBe(suno.uuid);
    expect(useDetourStore.getState().phase).toBe("away");

    useDetourStore.getState().returnToOrigin();
    hear(audio, mango);
    expect(ids(usePlayerStore.getState().queue)).toEqual(ids(shelf.stations));
    expect(pressNext().uuid).toBe(rainbow.uuid);
  });

  it("drops a return that loses to a newer tune before its callback", () => {
    const audio = board();
    useDetourStore.getState().confirm(suno, "language_abroad");
    hear(audio, suno);
    useDetourStore.getState().returnToOrigin();
    expect(useDetourStore.getState().phase).toBe("returning");

    usePlayerStore.getState().startStation(olive, { autoPlay: true });
    fail(audio);
    hear(audio, mango);
    const player = usePlayerStore.getState();
    expect(useDetourStore.getState().phase).toBe("idle");
    expect(player.nowPlaying?.uuid).toBe(olive.uuid);
    expect(ids(player.queue)).toEqual([olive.uuid]);
  });
});

describe("K07 · Unsupported stream on this browser", () => {
  it("leaves the current audio source untouched when the destination cannot play", async () => {
    const audio = board(fakeAudio(mango.streamUrl!, false));
    const generation = usePlayerStore.getState().playbackGeneration;
    const source = audio.currentSrc;
    useDetourStore.getState().confirm(suno, "language_abroad");
    expect(useDetourStore.getState().phase).toBe("idle");
    expect(usePlayerStore.getState().nowPlaying?.uuid).toBe(mango.uuid);
    expect(usePlayerStore.getState().playbackGeneration).toBe(generation);
    expect(audio.currentSrc).toBe(source);

    const base = { v: 1, originId: mango.uuid };
    const wire = {
      ...base, status: "proposal", intent: "language_abroad", targetId: suno.uuid,
      reason: "same_language_other_country", language: "ml",
    };
    let fetches = 0;
    const fetchImpl: typeof fetch = async () => {
      fetches += 1;
      const body = fetches === 1
        ? wire
        : { ...base, status: "no_match", intent: "language_abroad", reason: "insufficient_evidence" };
      return Response.json(body);
    };
    const result = await requestJourney(mango, { choice: "language_abroad", language: "ml" }, {
      fetchImpl,
      compatible: () => false,
      current: () => true,
    });
    expect(result?.status).toBe("no_match");
    expect(usePlayerStore.getState().nowPlaying?.uuid).toBe(mango.uuid);
    expect(usePlayerStore.getState().playbackGeneration).toBe(generation);
    expect(audio.currentSrc).toBe(source);
    expect(audio.pause).not.toHaveBeenCalled();
  });
});

describe("K08 · A destination fails after confirmation", () => {
  it("does not stamp or count the failure, and retry or return keeps the original queue", () => {
    const land = vi.spyOn(usage, "logUsage");
    const audio = board();
    const stamp = priorStamp();
    useJourneyStore.setState({ stamps: [stamp], playedStationIds: [mango.uuid] });
    useDetourStore.getState().confirm(suno, "language_abroad");
    const generation = usePlayerStore.getState().playbackGeneration;

    fail(audio);
    const failed = useDetourStore.getState();
    expect(failed.phase).toBe("failed");
    expect(failed.countedListen).toBe(false);
    expect(failed.heardTarget).toBe(false);
    expect(usePlayerStore.getState().isPlaying).toBe(false);
    expect(usePlayerStore.getState().playbackGeneration).toBe(generation);
    expect(claimDetourFailure(suno.uuid)).toBe(true);
    expect(usePlayerStore.getState().playbackGeneration).toBe(generation);
    expect(useJourneyStore.getState().stamps).toEqual([stamp]);
    expect(useJourneyStore.getState().playedStationIds).toEqual([mango.uuid]);
    expect(land.mock.calls.some((call) => call[0] === "land")).toBe(false);
    expect(stationOnTheDesk(ticketFromDetour(), usePlayerStore.getState().nowPlaying)?.uuid).toBe(mango.uuid);

    const status = renderToStaticMarkup(createElement(TicketStatus, {
      transport: ticketFromDetour() as Exclude<ReturnType<typeof ticketFromDetour>, { state: "idle" }>,
    }));
    expect(status).toContain("Radio Suno didn’t connect");
    expect(status).toContain("Try Radio Suno again");
    expect(status).toContain("Back to Radio Mango");

    const retryFrom = usePlayerStore.getState().playbackGeneration;
    useDetourStore.getState().retry();
    useDetourStore.getState().retry();
    expect(usePlayerStore.getState().playbackGeneration).toBe(retryFrom + 1);
    expect(useDetourStore.getState().phase).toBe("connecting");
    expect(useDetourStore.getState().snapshot?.queue).toHaveLength(3);
    expect(useDetourStore.getState().countedListen).toBe(false);
    fail(audio);

    useDetourStore.getState().returnToOrigin();
    hear(audio, mango);
    const restored = usePlayerStore.getState();
    expect(useDetourStore.getState().phase).toBe("idle");
    expect(restored.nowPlaying?.uuid).toBe(mango.uuid);
    expect(ids(restored.queue)).toEqual(ids(shelf.stations));
    expect(restored.currentStationIndex).toBe(1);
    expect(restored.queueId).toBe(shelf.queueId);
    expect(useJourneyStore.getState().stamps).toEqual([stamp]);
    land.mockRestore();
  });

  it("refuses to skip to another station, and a skip that happens anyway stays honest", () => {
    const audio = board();
    useDetourStore.getState().confirm(suno, "language_abroad");
    const generation = usePlayerStore.getState().playbackGeneration;
    expect(claimDetourFailure(suno.uuid)).toBe(true);
    expect(useDetourStore.getState().phase).toBe("failed");
    expect(useDetourStore.getState().countedListen).toBe(false);
    expect(usePlayerStore.getState().playbackGeneration).toBe(generation);
    expect(usePlayerStore.getState().nowPlaying?.uuid).toBe(suno.uuid);

    useDetourStore.getState().reset();
    board(audio);
    useDetourStore.getState().confirm(suno, "language_abroad");
    usePlayerStore.getState().startStation(rainbow, { preserveQueue: true, autoPlay: true, automatic: true });
    const slipped = useDetourStore.getState();
    expect(slipped.phase).toBe("failed");
    expect(slipped.countedListen).toBe(false);
    expect(slipped.actual?.uuid).toBe(rainbow.uuid);
    expect(slipped.snapshot?.queueId).toBe(shelf.queueId);
    expect(stationOnTheDesk(ticketFromDetour(), usePlayerStore.getState().nowPlaying)?.uuid).toBe(rainbow.uuid);
    const shown = renderToStaticMarkup(createElement(TicketStatus, {
      transport: ticketFromDetour() as Exclude<ReturnType<typeof ticketFromDetour>, { state: "idle" }>,
    }));
    expect(shown).toContain(tidyStationName(rainbow.name));
    expect(shown).toContain("Back to Radio Mango");
    expect(shown).not.toContain("Another shore");

    hear(audio, suno);
    expect(useDetourStore.getState().phase).toBe("failed");
    expect(usePlayerStore.getState().nowPlaying?.uuid).toBe(rainbow.uuid);

    useDetourStore.getState().returnToOrigin();
    hear(audio, mango);
    expect(ids(usePlayerStore.getState().queue)).toEqual(ids(shelf.stations));
    expect(usePlayerStore.getState().currentStationIndex).toBe(1);
    expect(usePlayerStore.getState().queueId).toBe(shelf.queueId);
  });
});

describe("K08 · The return stream has gone away", () => {
  it("says the origin is down, offers one real alternate, and leaves the destination playing", () => {
    const audio = board();
    const stop = vi.fn();
    const originalStop = usePlayerStore.getState().stop;
    usePlayerStore.setState({ stop });
    try {
      useDetourStore.getState().confirm(suno, "language_abroad");
      hear(audio, suno);
      useStationAvailabilityStore.getState().markFailed(mango.uuid, "audio_error");
      const generation = usePlayerStore.getState().playbackGeneration;
      const queue = ids(usePlayerStore.getState().queue);

      useDetourStore.getState().returnToOrigin();

      const trip = useDetourStore.getState();
      const player = usePlayerStore.getState();
      expect(trip.phase).toBe("returnFailed");
      expect(player.nowPlaying?.uuid).toBe(suno.uuid);
      expect(player.isPlaying).toBe(true);
      expect(player.playbackGeneration).toBe(generation);
      expect(ids(player.queue)).toEqual(queue);
      expect(audio.currentSrc).toBe(suno.streamUrl);
      expect(audio.pause).not.toHaveBeenCalled();
      expect(stop).not.toHaveBeenCalled();
      expect(trip.alternate?.language).toBe("Malayalam");
      expect(trip.alternate?.station.uuid).not.toBe(mango.uuid);
      expect(trip.alternate?.station.uuid).not.toBe(suno.uuid);
      expect(stationOnTheDesk(ticketFromDetour(), player.nowPlaying)?.uuid).toBe(suno.uuid);

      const html = renderToStaticMarkup(createElement(TicketStatus, {
        transport: ticketFromDetour() as Exclude<ReturnType<typeof ticketFromDetour>, { state: "idle" }>,
      }));
      expect(html).toContain(VOICE.journey.originDown("Radio Mango", "Radio Suno"));
      expect(html).toContain(tidyStationName(trip.alternate!.station.name));
      expect(html).toContain(VOICE.similarLanguage("Malayalam"));
      expect(html).toContain("Back to Radio Mango");
    } finally {
      usePlayerStore.setState({ stop: originalStop });
    }
  });

  it("keeps the destination when the return itself fails, and does not stop it", () => {
    const audio = board();
    const stop = vi.fn();
    const originalStop = usePlayerStore.getState().stop;
    usePlayerStore.setState({ stop });
    try {
      useDetourStore.getState().confirm(suno, "language_abroad");
      hear(audio, suno);
      useDetourStore.getState().returnToOrigin();
      expect(usePlayerStore.getState().nowPlaying?.uuid).toBe(mango.uuid);

      fail(audio);
      const trip = useDetourStore.getState();
      const player = usePlayerStore.getState();
      expect(trip.phase).toBe("returnFailed");
      expect(player.nowPlaying?.uuid).toBe(suno.uuid);
      expect(trip.snapshot?.queueId).toBe(shelf.queueId);
      expect(ids(trip.snapshot?.queue ?? [])).toEqual(ids(shelf.stations));
      expect(stop).not.toHaveBeenCalled();
      expect(audio.pause).not.toHaveBeenCalled();
      expect(trip.alternate).not.toBeNull();
      expect(renderToStaticMarkup(createElement(TicketStatus, {
        transport: ticketFromDetour() as Exclude<ReturnType<typeof ticketFromDetour>, { state: "idle" }>,
      }))).toContain(VOICE.journey.originDown("Radio Mango", "Radio Suno"));
    } finally {
      usePlayerStore.setState({ stop: originalStop });
    }
  });
});

describe("K08 · Restore a useful signal after failure", () => {
  it("offers one same-language alternate, skips recent failures, and leaves retry and nearby in place", () => {
    const fetchSpy = vi.fn(() => {
      throw new Error("recovery must not call the network");
    });
    vi.stubGlobal("fetch", fetchSpy);
    try {
      useStationAvailabilityStore.getState().markFailed(kochi.uuid, "audio_error");
      const choice = recoveryAlternate({
        failed: suno,
        pool: [suno, kochi, olive, rainbow],
        currentId: suno.uuid,
      });
      expect(fetchSpy).not.toHaveBeenCalled();
      expect(choice?.station.uuid).toBe(rainbow.uuid);
      expect(choice?.language).toBe("Malayalam");
      expect(choice?.station.language).toContain("Malayalam");

      const nearby = nearbyStations(suno, [suno, kochi, olive, rainbow], 6, new Set([kochi.uuid]));
      expect(nearby.map((item) => item.uuid)).not.toContain(kochi.uuid);
      expect(nearby.length).toBeGreaterThan(0);

      const audio = board();
      useDetourStore.getState().confirm(suno, "language_abroad");
      fail(audio);
      const transport = ticketFromDetour();
      if (transport.state === "idle") throw new Error("expected a failed ticket");
      const html = renderToStaticMarkup(createElement(TicketStatus, { transport }));
      expect(html).toContain("Try Radio Suno again");
      expect(html).toContain("Back to Radio Mango");
      expect(transport.alternate?.station.uuid).not.toBe(suno.uuid);
      expect(transport.alternate?.station.uuid).not.toBe(kochi.uuid);
      expect(transport.alternate?.language).toBe("Malayalam");
      expect(html).toContain(tidyStationName(transport.alternate!.station.name));
    } finally {
      vi.unstubAllGlobals();
    }
  });
});
