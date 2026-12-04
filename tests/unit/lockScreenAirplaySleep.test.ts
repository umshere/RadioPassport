import { readFileSync } from "node:fs";
import { describe, expect, it } from "vitest";
import { FALLBACK_ARTWORK, mediaSessionFieldsFor } from "~/utils/mediaSessionMetadata";
import {
  SLEEP_FADE_MS,
  sleepMinutesLeft,
  sleepVolumeShare,
  useSleepTimerStore,
} from "~/state/sleepTimerStore";
import { canAskForAirPlay } from "~/hooks/useAirPlay";
import { readAppCss } from "./appCss";

const read = (path: string) => readFileSync(path, "utf8");
const station = { name: "Radio Lagos", country: "Nigeria" };
const track = (artist: string | null, title: string | null) => ({
  raw: [artist, title].filter(Boolean).join(" - "),
  artist,
  title,
  source: "icy" as const,
  fetchedAt: "2026-12-04T00:00:00Z",
});

describe("lock screen song", () => {
  it("shows the song, artist and station when the station sends a track", () => {
    const fields = mediaSessionFieldsFor({
      station,
      track: track("Fela Kuti", "Water No Get Enemy"),
      cover: "https://coverartarchive.org/release/x/front-500.jpg",
    });
    expect(fields.title).toBe("Water No Get Enemy");
    expect(fields.artist).toBe("Fela Kuti");
    expect(fields.album).toBe("Radio Lagos");
    expect(fields.artwork).toEqual([{ src: "https://coverartarchive.org/release/x/front-500.jpg" }]);
  });

  it("falls back to the station and the round mark with no song", () => {
    const fields = mediaSessionFieldsFor({ station, track: null, cover: null });
    expect(fields).toEqual({
      title: "Radio Lagos",
      artist: "Nigeria",
      album: "Elsewhere",
      artwork: [FALLBACK_ARTWORK],
    });
  });

  it("never shows a jingle or the station's own name as a song", () => {
    const fields = mediaSessionFieldsFor({ station, track: track(null, "Radio Lagos"), cover: null });
    expect(fields.title).toBe("Radio Lagos");
    expect(fields.album).toBe("Elsewhere");
  });

  it("keeps the station as artist when the feed sent a title only", () => {
    const fields = mediaSessionFieldsFor({ station, track: track(null, "Sweet Mother"), cover: null });
    expect(fields.title).toBe("Sweet Mother");
    expect(fields.artist).toBe("Radio Lagos");
    expect(fields.artwork).toEqual([FALLBACK_ARTWORK]);
  });

  it("drops a cover that is not https", () => {
    const fields = mediaSessionFieldsFor({ station, track: track("A", "B"), cover: "http://x.test/a.jpg" });
    expect(fields.artwork).toEqual([FALLBACK_ARTWORK]);
  });

  it("feeds the Room's song and cover into the media session", () => {
    const root = read("app/root.tsx");
    expect(root).toContain("mediaSessionFieldsFor({");
    expect(root).toMatch(/track: ownRoom \? roomTrack : null/);
  });
});

describe("sleep timer", () => {
  it("holds full volume until the fade, then falls to silence", () => {
    expect(sleepVolumeShare(SLEEP_FADE_MS + 1)).toBe(1);
    expect(sleepVolumeShare(SLEEP_FADE_MS / 2)).toBeCloseTo(0.5);
    expect(sleepVolumeShare(0)).toBe(0);
    expect(sleepVolumeShare(-5)).toBe(0);
  });

  it("counts minutes left rounded up", () => {
    expect(sleepMinutesLeft(null, 0)).toBeNull();
    expect(sleepMinutesLeft(60_000 * 15, 0)).toBe(15);
    expect(sleepMinutesLeft(1_000, 0)).toBe(1);
  });

  it("starts and cancels", () => {
    useSleepTimerStore.getState().start(30, 1_000);
    expect(useSleepTimerStore.getState()).toMatchObject({ minutes: 30, endsAt: 1_000 + 30 * 60_000 });
    useSleepTimerStore.getState().cancel();
    expect(useSleepTimerStore.getState()).toMatchObject({ minutes: null, endsAt: null });
  });

  it("never holds the screen awake to do it", () => {
    expect(read("app/hooks/useSleepTimer.ts")).not.toMatch(/wakeLock/);
  });
});

describe("AirPlay", () => {
  it("is not offered outside Safari", () => {
    expect(canAskForAirPlay(null)).toBe(false);
  });

  it("lets Safari send the one audio element to a speaker", () => {
    expect(read("app/root.tsx")).toContain('x-webkit-airplay="allow"');
  });

  it("shows the button only when Safari reports a speaker", () => {
    const dock = read("app/components/PlayerDock.tsx");
    expect(dock).toMatch(/airplay\.available \?/);
    expect(dock).toContain('aria-label="Play on a speaker"');
  });

  it("styles the sleep and speaker row with square corners and tokens", () => {
    const css = readAppCss();
    expect(css).toMatch(/\.ew-dock-chip \{[^}]*border-radius: 0/);
    expect(css).toMatch(/\.ew-dock-speaker \{[^}]*border-radius: 0/);
  });
});
