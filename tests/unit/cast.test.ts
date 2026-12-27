import { readFileSync } from "node:fs";
import { afterEach, describe, expect, it } from "vitest";

import { useCastStore } from "~/state/castStore";
import { usePlayerStore } from "~/state/playerStore";
import type { Station } from "~/types/radio";
import {
  castContentType,
  castNoticeCopy,
  castPlan,
  dockSubLine,
  isCastCapableBrowser,
} from "~/utils/castMedia";
import { readAppCss } from "./appCss";

const read = (path: string) => readFileSync(new URL(`../../${path}`, import.meta.url), "utf8");

const ORIGIN = "https://elsewheremusic.com";

const station = (overrides: Partial<Station> = {}): Station => ({
  uuid: "s-1",
  name: "Radio Paradise",
  url: "https://stream.radioparadise.com/aac-320",
  streamUrl: "https://stream.radioparadise.com/aac-320",
  favicon: "https://radioparadise.com/apple-touch-icon.png",
  country: "United States",
  state: "California",
  city: "Paradise",
  language: "english",
  tags: null,
  bitrate: 320,
  codec: "AAC",
  ...overrides,
});

describe("cast: what the speaker gets", () => {
  it("sends the stream, the station's name, Elsewhere with the place, and Elsewhere's TV card", () => {
    const plan = castPlan(station(), ORIGIN);
    expect(plan).toEqual({
      ok: true,
      uuid: "s-1",
      url: "https://stream.radioparadise.com/aac-320",
      contentType: "audio/aac",
      title: "Radio Paradise",
      subtitle: "Elsewhere · Paradise, United States",
      image: "https://elsewheremusic.com/cast-art/s-1.png",
    });
  });

  it("upgrades plain HTTP to HTTPS like the page does", () => {
    const plan = castPlan(
      station({ streamUrl: "http://icecast.radiofrance.fr/franceinfo-hifi.aac" }),
      ORIGIN,
    );
    expect(plan.ok && plan.url).toBe("https://icecast.radiofrance.fr/franceinfo-hifi.aac");
  });

  it("refuses a bare-IP HTTP stream, which has no HTTPS twin", () => {
    expect(castPlan(station({ streamUrl: "http://37.247.98.8/stream/166/" }), ORIGIN)).toEqual({
      ok: false,
      reason: "http-only",
    });
  });

  it("refuses list files but keeps HLS", () => {
    expect(castPlan(station({ streamUrl: "https://somafm.com/groovesalad.pls" }), ORIGIN)).toEqual({
      ok: false,
      reason: "list-file",
    });
    expect(castPlan(station({ streamUrl: "http://x.example/play.m3u" }), ORIGIN)).toEqual({
      ok: false,
      reason: "list-file",
    });
    const hls = castPlan(
      station({ streamUrl: "https://live.example/audio/index.m3u8", codec: "UNKNOWN", hls: true }),
      ORIGIN,
    );
    expect(hls.ok && hls.contentType).toBe("application/x-mpegURL");
  });

  it("refuses a station with no stream", () => {
    expect(castPlan(station({ streamUrl: null, url: "" }), ORIGIN)).toEqual({ ok: false, reason: "no-stream" });
    expect(castPlan(station({ streamUrl: "null", url: "null" }), ORIGIN)).toEqual({
      ok: false,
      reason: "no-stream",
    });
  });

  it("names the codec for the receiver", () => {
    expect(castContentType("https://a/x", "MP3")).toBe("audio/mpeg");
    expect(castContentType("https://a/x", "AAC+")).toBe("audio/aac");
    expect(castContentType("https://a/x", "OGG")).toBe("audio/ogg");
    expect(castContentType("https://a/x", "FLAC")).toBe("audio/flac");
    expect(castContentType("https://a/x", null)).toBe("audio/mpeg");
    expect(castContentType("https://a/live.m3u8?t=1", "AAC")).toBe("application/x-mpegURL");
  });

  it("names Elsewhere over the title even when the place is unknown", () => {
    const plan = castPlan(station({ city: null, state: null, country: "" }), ORIGIN);
    expect(plan.ok && plan.subtitle).toBe("Elsewhere");
  });
});

describe("cast: which browsers get the button", () => {
  const chromeDesktop =
    "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";
  const chromeAndroid =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36";
  const chromeIos =
    "Mozilla/5.0 (iPhone; CPU iPhone OS 18_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) CriOS/131.0 Mobile/15E148 Safari/604.1";
  const safari =
    "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.0 Safari/605.1.15";

  it("loads the SDK only in Chrome off iOS", () => {
    expect(isCastCapableBrowser(chromeDesktop, true)).toBe(true);
    expect(isCastCapableBrowser(chromeAndroid, true)).toBe(true);
    expect(isCastCapableBrowser(chromeIos, true)).toBe(false);
    expect(isCastCapableBrowser(safari, false)).toBe(false);
    expect(isCastCapableBrowser(chromeDesktop, false)).toBe(false);
  });
});

describe("cast: words", () => {
  it("says plainly why a station won't go to the speaker", () => {
    expect(castNoticeCopy("http-only")).toMatch(/HTTP/);
    expect(castNoticeCopy("failed", "Kitchen speaker")).toBe(
      "Kitchen speaker couldn't play this station. Try another, or play it here.",
    );
    expect(castNoticeCopy("connected", "Den TV")).toBe("Now playing on Den TV.");
    for (const kind of ["http-only", "list-file", "no-stream", "no-speaker", "failed", "connected"] as const) {
      expect(castNoticeCopy(kind)).not.toMatch(/\b(discover|seamless|unlock|explore|playlist|widget)\b/i);
    }
  });

  it("puts the speaker's name in the dock's place line", () => {
    expect(dockSubLine("Lisbon", null)).toBe("LIVE · Lisbon");
    expect(dockSubLine("Lisbon", "Kitchen speaker")).toBe("ON Kitchen speaker · Lisbon");
    expect(dockSubLine("Lisbon", null, false)).toBe("PAUSED · Lisbon");
    expect(dockSubLine("Lisbon", "Kitchen speaker", false)).toBe("PAUSED ON Kitchen speaker · Lisbon");
  });
});

describe("cast: one sound at a time", () => {
  afterEach(() => {
    useCastStore.getState().setCast({ status: "off", device: null });
    usePlayerStore.getState().setIsPlaying(false);
  });

  it("Play and Pause move the intent, not the page's audio, while a speaker has the room", () => {
    let played = 0;
    const fake = { paused: true, play: () => { played += 1; return Promise.resolve(); }, pause: () => undefined };
    usePlayerStore.getState().setAudioElement(fake as unknown as HTMLAudioElement);
    useCastStore.getState().setCast({ status: "connected", device: "Kitchen speaker" });

    usePlayerStore.getState().togglePlay();
    expect(usePlayerStore.getState().isPlaying).toBe(true);
    usePlayerStore.getState().playPause();
    expect(usePlayerStore.getState().isPlaying).toBe(false);
    expect(played).toBe(0);
    usePlayerStore.getState().setAudioElement(null);
  });

  it("keeps the page's element empty and its failure handling quiet while casting", () => {
    const root = read("app/root.tsx");
    expect(root).toContain("<CastBridge />");
    expect(root).toMatch(/if \(casting\) \{\s*playedCurrentSourceRef\.current = false;\s*audio\.pause\(\);\s*audio\.removeAttribute\("src"\);/);
    expect(root).toContain("if (!nowPlaying || casting) {");
    expect(root).toMatch(/const handlePause = \(\) => \{\s*(?:\/\/[^\n]*\n\s*)*if \([^\n]*\bisCasting\(\)[^\n]*\) return;/);
    expect(root).toMatch(/const handleError = \(\) => \{\s*if \(isCasting\(\)\) return;/);
  });

  it("uses Google's Default Media Receiver and sends live streams", () => {
    const bridge = read("app/components/CastBridge.tsx");
    expect(bridge).toContain("DEFAULT_MEDIA_RECEIVER_APP_ID");
    expect(bridge).toContain("StreamType.LIVE");
    expect(bridge).toContain("GenericMediaMetadata");
    // The TV card is drawn before the speaker asks for it.
    expect(bridge).toMatch(/fetch\(plan\.image\)[\s\S]*CAST_ART_WARM_MS[\s\S]*session\.loadMedia\(request\)/);
  });
});

describe("cast: the dock's speaker button", () => {
  it("sits in the dock beside play and shows only when a speaker is in reach", () => {
    const dock = read("app/components/PlayerDock.tsx");
    const cast = dock.indexOf("<CastButton />");
    expect(cast).toBeGreaterThan(-1);
    expect(dock.indexOf('className="rp-dock-control rp-dock-prev"')).toBeGreaterThan(cast);
    const button = read("app/components/CastButton.tsx");
    expect(button).toContain('if (status === "off" || !requestSession) return null;');
    expect(button).toContain('type="button"');
  });

  it("is a 44px dust control that turns foil while casting", () => {
    const css = readAppCss();
    expect(css).toMatch(/\.rp-dock-cast \{[^}]*width: 44px; height: 44px;/);
    expect(css).toMatch(/\.rp-dock-cast\.is-on \{ color: var\(--ew-foil\); \}/);
  });
});
