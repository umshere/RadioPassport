import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { bindPilotMinute, fractionAboveDock, notePilotTune, pilotAudioMeasurable, recordImpression, registerPilotOpportunity, reportWebPilot, resetPilotMeasure, shouldShowInvitation, unpinDeskVisit } from "~/utils/pilotMeasure";
import { useCastStore } from "~/state/castStore";
import { useDetourStore } from "~/state/detourStore";
import { usePlayerStore } from "~/state/playerStore";
import { useStationAvailabilityStore } from "~/state/stationAvailabilityStore";
import { CURATED_STATIONS } from "~/utils/curatedStations";

/* features/04-evidence.feature @K10, web scenarios. */

const station = (id: string) => CURATED_STATIONS.find((item) => item.uuid === `ew-curated-${id}`)!;
const mango = station("radio-mango");
const suno = station("radio-suno-917");

type Sent = { url: string; body: Promise<string> };
const sent: Sent[] = [];

function installNavigator(extra: Record<string, unknown> = {}) {
  sent.length = 0;
  vi.stubGlobal("navigator", {
    doNotTrack: null,
    sendBeacon: (url: string, data: Blob) => {
      sent.push({ url, body: data.text() });
      return true;
    },
    ...extra,
  });
}

async function payloads() {
  const read = await Promise.all(sent.map(async (item) => ({ url: item.url, raw: await item.body })));
  return read.map((item) => ({ ...item, json: JSON.parse(item.raw) as Record<string, unknown> }));
}

function pilotSteps(rows: { json: Record<string, unknown> }[]) {
  return rows.filter((row) => row.json.event === "pilot").map((row) => String(row.json.step));
}

type FakeAudio = EventTarget & {
  currentSrc: string;
  currentTime: number;
  readyState: number;
  paused: boolean;
  seeking: boolean;
  ended: boolean;
  error: { code: number } | null;
  played: { length: number; start: () => number; end: () => number };
};

function fakeAudio(src = mango.streamUrl!): FakeAudio {
  return Object.assign(new EventTarget(), {
    currentSrc: src,
    currentTime: 0,
    readyState: 4,
    paused: false,
    seeking: false,
    ended: false,
    error: null,
    played: { length: 0, start: () => 0, end: () => 0 },
    canPlayType: (type: string) => /mpeg|aac|mp4|ogg|flac/i.test(type) ? "probably" : "",
  }) as FakeAudio;
}

function advance(audio: FakeAudio, seconds: number) {
  for (let i = 0; i < seconds; i += 1) {
    audio.currentTime += 1;
    audio.dispatchEvent(new Event("timeupdate"));
  }
}

function mount(audio: FakeAudio) {
  usePlayerStore.getState().setAudioElement(audio as unknown as HTMLAudioElement);
}

function accept(audio: FakeAudio, target = suno) {
  notePilotTune(target.uuid, () => {
    audio.currentSrc = target.streamUrl ?? target.url;
    usePlayerStore.setState({ nowPlaying: target, tuneCause: "direct", isPlaying: true });
  });
  audio.dispatchEvent(new Event("playing"));
}

function spoil(audio: FakeAudio, other = mango) {
  audio.currentSrc = other.streamUrl ?? other.url;
  audio.paused = false;
  audio.error = null;
  audio.readyState = 4;
  usePlayerStore.setState({ nowPlaying: other, tuneCause: "automatic", isPlaying: true });
  audio.dispatchEvent(new Event("playing"));
  advance(audio, 30);
}

beforeEach(() => {
  resetPilotMeasure();
  useDetourStore.getState().reset();
  useCastStore.setState({ status: "off", device: null, requestSession: null });
  useStationAvailabilityStore.setState({ failuresById: {} });
  const player = usePlayerStore.getState();
  player.setAudioElement(null);
  player.clearQueue();
  player.setNowPlaying(null);
  player.setIsPlaying(false);
  usePlayerStore.setState({ tuneCause: "direct" });
  vi.useFakeTimers();
  vi.stubGlobal("window", {});
  installNavigator();
});

afterEach(() => {
  resetPilotMeasure();
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

describe("Measure actual listening", () => {
  it("Measure actual listening", async () => {
    const audio = fakeAudio();
    const shown = vi.fn();
    bindPilotMinute(audio as unknown as HTMLAudioElement, false, () => true, () => false, shown, () => {}, () => "treatment");
    advance(audio, 59);
    expect(shown).not.toHaveBeenCalled();
    expect(pilotSteps(await payloads())).toEqual([]);
    advance(audio, 1);
    expect(shown).not.toHaveBeenCalled();
    expect(pilotSteps(await payloads())).toEqual(["eligible"]);

    const half = fractionAboveDock({ top: 400, bottom: 500 }, 450, 800);
    const short = fractionAboveDock({ top: 400, bottom: 500 }, 440, 800);
    expect(half).toBe(0.5);
    expect(short).toBeLessThan(0.5);
    recordImpression({ foreground: false, ratio: half });
    recordImpression({ foreground: true, ratio: short });
    expect(pilotSteps(await payloads())).toEqual(["eligible"]);
    recordImpression({ foreground: true, ratio: half });
    recordImpression({ foreground: true, ratio: 1 });
    registerPilotOpportunity({ enabled: true, choose: () => "control" });
    expect(pilotSteps(await payloads())).toEqual(["eligible", "impression"]);

    mount(audio);
    accept(audio);
    notePilotTune(suno.uuid);
    expect(pilotSteps(await payloads())).toEqual(["eligible", "impression", "tune", "audio_started"]);

    unpinDeskVisit();
    await Promise.resolve();
    advance(audio, 30);
    notePilotTune(suno.uuid);
    recordImpression({ foreground: true, ratio: 1 });
    const rows = await payloads();
    expect(pilotSteps(rows)).toEqual(["eligible", "impression", "tune", "audio_started", "listened_30s"]);
    expect(rows.every((row) => row.url === "/api/usage")).toBe(true);
    for (const row of rows) {
      expect(Object.keys(row.json).sort()).toEqual(["event", "platform", "step", "variant"]);
      expect(row.json).toMatchObject({ event: "pilot", platform: "web", variant: "treatment" });
      expect(row.raw).not.toMatch(/ew-curated|Kochi|Doha|Malayalam|Asia\/|Keep Malayalam|history/i);
    }
    expect(shouldShowInvitation("treatment")).toBe(true);
    expect(shouldShowInvitation("control")).toBe(false);

    resetPilotMeasure();
    vi.clearAllTimers();
    sent.length = 0;
    installNavigator();
    const early = fakeAudio();
    mount(early);
    registerPilotOpportunity({ enabled: true, choose: () => "treatment" });
    accept(early);
    await vi.advanceTimersByTimeAsync(119_000);
    advance(early, 30);
    expect(pilotSteps(await payloads())).toContain("listened_30s");

    resetPilotMeasure();
    vi.clearAllTimers();
    sent.length = 0;
    installNavigator();
    const late = fakeAudio();
    mount(late);
    registerPilotOpportunity({ enabled: true, choose: () => "treatment" });
    accept(late);
    expect(pilotSteps(await payloads())).toContain("audio_started");
    await vi.advanceTimersByTimeAsync(120_000);
    advance(late, 30);
    expect(pilotSteps(await payloads())).not.toContain("listened_30s");

    resetPilotMeasure();
    vi.clearAllTimers();
    sent.length = 0;
    installNavigator();
    const held = fakeAudio();
    held.currentTime = 60;
    held.played = { length: 1, start: () => 0, end: () => 60 };
    const product = vi.fn();
    bindPilotMinute(held as unknown as HTMLAudioElement, true, () => true, () => true, product, () => {}, () => "control");
    expect(product).not.toHaveBeenCalled();
    const control = await payloads();
    expect(pilotSteps(control)).toEqual(["eligible"]);
    expect(control[0]?.json.variant).toBe("control");
    registerPilotOpportunity({ enabled: true, choose: () => "treatment" });
    expect(pilotSteps(await payloads())).toEqual(["eligible"]);
  });
});

describe("No credit for an interrupted listen", () => {
  async function reach29() {
    const audio = fakeAudio();
    mount(audio);
    registerPilotOpportunity({ enabled: true, choose: () => "treatment" });
    accept(audio);
    advance(audio, 29);
    const steps = pilotSteps(await payloads());
    expect(steps).toContain("audio_started");
    expect(steps).not.toContain("listened_30s");
    return audio;
  }

  it.each(["pause", "buffering", "switch station", "stream error"] as const)(
    "No credit for an interrupted listen",
    async (interruption) => {
      const audio = await reach29();
      if (interruption === "pause") {
        audio.paused = true;
        audio.dispatchEvent(new Event("pause"));
        audio.paused = false;
        advance(audio, 5);
      } else if (interruption === "buffering") {
        audio.readyState = 1;
        audio.dispatchEvent(new Event("waiting"));
        audio.readyState = 4;
        advance(audio, 5);
      } else if (interruption === "switch station") {
        audio.currentSrc = mango.streamUrl!;
        usePlayerStore.setState({ nowPlaying: mango, tuneCause: "direct" });
        audio.dispatchEvent(new Event("playing"));
        advance(audio, 30);
      } else {
        audio.error = { code: 2 };
        audio.dispatchEvent(new Event("error"));
        audio.error = null;
        advance(audio, 5);
      }
      spoil(audio);
      expect(pilotSteps(await payloads()), interruption).not.toContain("listened_30s");
    },
  );
});

describe("Opt out and missing evidence", () => {
  it("Opt out and missing evidence", async () => {
    const ran = vi.fn();
    expect(registerPilotOpportunity({ enabled: false })).toBeNull();
    notePilotTune(suno.uuid, ran);
    expect(ran).toHaveBeenCalledOnce();
    expect(await payloads()).toEqual([]);

    installNavigator({ doNotTrack: "1" });
    const audio = fakeAudio();
    mount(audio);
    usePlayerStore.setState({ nowPlaying: mango, isPlaying: true, tuneCause: "direct" });
    registerPilotOpportunity({ enabled: true, choose: () => "treatment" });
    recordImpression({ foreground: true, ratio: 1 });
    notePilotTune(suno.uuid, () => useDetourStore.getState().confirm(suno, "language_abroad"));
    audio.currentSrc = suno.streamUrl!;
    audio.dispatchEvent(new Event("playing"));
    expect(useDetourStore.getState().phase).toBe("away");
    useDetourStore.getState().returnToOrigin();
    expect(useDetourStore.getState().phase).toBe("returning");
    audio.currentSrc = mango.streamUrl!;
    audio.dispatchEvent(new Event("playing"));
    expect(useDetourStore.getState().phase).toBe("idle");
    const duringOptOut = await payloads();
    expect(duringOptOut.filter((row) => row.json.event === "pilot")).toEqual([]);

    resetPilotMeasure();
    sent.length = 0;
    installNavigator({ doNotTrack: null, globalPrivacyControl: true });
    const again = vi.fn();
    registerPilotOpportunity({ enabled: true, choose: () => "treatment" });
    recordImpression({ foreground: true, ratio: 1 });
    notePilotTune(suno.uuid, again);
    expect(again).toHaveBeenCalledOnce();
    expect(await payloads()).toEqual([]);

    resetPilotMeasure();
    sent.length = 0;
    installNavigator();
    useCastStore.setState({ status: "connected" });
    const casted = fakeAudio();
    mount(casted);
    registerPilotOpportunity({ enabled: true, choose: () => "treatment" });
    accept(casted);
    advance(casted, 30);
    const castSteps = pilotSteps(await payloads());
    expect(castSteps).toContain("tune");
    expect(castSteps).not.toContain("audio_started");
    expect(castSteps).not.toContain("listened_30s");
    expect(pilotAudioMeasurable()).toBe(false);
    const unknown = reportWebPilot([{
      counts: { "pilot:web:treatment:eligible": 1, "pilot:web:treatment:tune": 1 },
    }], false);
    const web = unknown.find((row) => row.platform === "web" && row.variant === "treatment");
    const android = unknown.find((row) => row.platform === "android" && row.variant === "treatment");
    expect(web?.rates.listened).toBeNull();
    expect(web?.rates.started).toBeNull();
    expect(android?.rates.listened).toBeNull();
    const empty = reportWebPilot([{ counts: {} }], true);
    expect(empty.find((row) => row.platform === "web" && row.variant === "treatment")?.rates.listened).toBeNull();
  });
});
