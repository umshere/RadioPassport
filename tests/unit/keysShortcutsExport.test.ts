import { readFileSync } from "node:fs";
import { describe, expect, it } from "vitest";
import { playerKeyAction } from "~/hooks/usePlayerKeys";
import { KEPT_FILE_NAME, keptStationsM3u } from "~/utils/keptStationsFile";
import { readAppCss } from "./appCss";

const read = (path: string) => readFileSync(path, "utf8");

function fakeTarget(matches: string[] = []) {
  return {
    closest: (selector: string) =>
      matches.some((m) => selector.split(",").map((s) => s.trim()).includes(m)) ? {} : null,
  } as unknown as EventTarget;
}

const press = (key: string, extra: Partial<KeyboardEvent> & { on?: string[] } = {}) =>
  playerKeyAction({
    key,
    altKey: false,
    ctrlKey: false,
    metaKey: false,
    shiftKey: false,
    defaultPrevented: false,
    repeat: false,
    ...extra,
    target: fakeTarget(extra.on),
  });

describe("player keys", () => {
  it("maps Space, the side arrows and M", () => {
    expect(press(" ")).toBe("toggle");
    expect(press("ArrowRight")).toBe("next");
    expect(press("ArrowLeft")).toBe("previous");
    expect(press("m")).toBe("mute");
    expect(press("M")).toBe("mute");
    expect(press("k")).toBeNull();
  });

  it("stays out of the way while typing, with modifiers, or in arrow widgets", () => {
    expect(press(" ", { on: ["input"] })).toBeNull();
    expect(press("m", { on: ["textarea"] })).toBeNull();
    expect(press("ArrowRight", { on: ["[role='slider']"] })).toBeNull();
    expect(press("ArrowRight", { metaKey: true })).toBeNull();
    expect(press("ArrowLeft", { altKey: true })).toBeNull();
    expect(press(" ", { defaultPrevented: true })).toBeNull();
  });

  it("lets Space press a focused button instead of toggling play", () => {
    expect(press(" ", { on: ["button"] })).toBeNull();
    expect(press("ArrowRight", { on: ["button"] })).toBe("next");
  });

  it("is wired in the dock and the dock says when it is muted", () => {
    const dock = read("app/components/PlayerDock.tsx");
    expect(dock).toContain("usePlayerKeys(Boolean(nowPlaying))");
    expect(dock).toContain('{muted ? " · MUTED" : ""}');
  });
});

describe("app icon shortcuts", () => {
  it("offers Surprise me, Last station and Passport inside the app's scope", () => {
    const manifest = JSON.parse(read("public/manifest.json"));
    const shortcuts = manifest.shortcuts as Array<{ name: string; url: string }>;
    expect(shortcuts.map((s) => s.name)).toEqual(["Surprise me", "Last station", "Passport"]);
    expect(shortcuts.map((s) => s.url)).toEqual(["/?surprise=1", "/listen", "/?passport=1"]);
  });

  it("takes the surprise turn once on arrival and clears the address", () => {
    const home = read("app/pages/HomeRedesign.tsx");
    expect(home).toContain('searchParams.get("surprise") === "1"');
    expect(home).toMatch(/surpriseTakenRef\.current = true;[\s\S]*void requestAiWorld\(\);/);
  });
});

describe("kept signals file", () => {
  it("writes an extended M3U with name, place and stream", () => {
    const text = keptStationsM3u([
      { name: "Radio Lagos", streamUrl: "https://stream.example/lagos", url: "", city: "Lagos", country: "Nigeria" },
      { name: "No Place FM", streamUrl: null, url: "https://example.org/live.mp3", city: null, country: "" },
    ]);
    expect(text).toBe(
      "#EXTM3U\n#EXTINF:-1,Radio Lagos (Lagos, Nigeria)\nhttps://stream.example/lagos\n#EXTINF:-1,No Place FM\nhttps://example.org/live.mp3\n",
    );
  });

  it("skips anything that is not a web stream and keeps each entry on one line", () => {
    const text = keptStationsM3u([
      { name: "Bad\nName, FM", streamUrl: "javascript:alert(1)", url: "", city: null, country: "X" },
      { name: "Two\nLines, FM", streamUrl: "https://ok.example/a", url: "", city: null, country: "" },
    ]);
    expect(text).not.toContain("javascript:");
    expect(text).toContain("#EXTINF:-1,Two Lines FM\n");
  });

  it("names the file for Elsewhere and offers it beside the kept signals", () => {
    expect(KEPT_FILE_NAME).toBe("elsewhere-kept-stations.m3u");
    const overlays = read("app/components/radio-passport/Overlays.tsx");
    expect(overlays).toContain("saveKeptStations(favorites)");
    expect(overlays).not.toMatch(/>[^<]*playlist/i);
    expect(readAppCss()).toMatch(/\.ew-kept-head \{[^}]*display: flex/);
  });
});
