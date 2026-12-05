import { readFileSync } from "node:fs";
import { resolve } from "node:path";
import { describe, expect, it } from "vitest";
import type { Station } from "~/types/radio";
import {
  matchArtists,
  matchGenres,
  matchStations,
  QUICK_SOUNDS,
} from "~/utils/globalSearch";
import { readAppCss } from "./appCss";

const read = (path: string) => readFileSync(resolve(process.cwd(), path), "utf8");

const STATIONS: Station[] = [
  {
    uuid: "s1",
    name: "FIP Paris",
    url: "https://example.com/fip.mp3",
    streamUrl: "https://example.com/fip.mp3",
    favicon: "https://example.com/fip.png",
    country: "France",
    city: "Paris",
    state: null,
    language: "French",
    tags: "eclectic,jazz",
    bitrate: 128,
    codec: "MP3",
  },
  {
    uuid: "s2",
    name: "Tokyo Night FM",
    url: "https://example.com/tokyo.mp3",
    streamUrl: "https://example.com/tokyo.mp3",
    favicon: "",
    country: "Japan",
    city: "Tokyo",
    state: null,
    language: "Japanese",
    tags: "ambient,chillout",
    bitrate: 128,
    codec: "MP3",
  },
];

describe("global header search", () => {
  it("matches genre skies, artist channels, and live stations cleanly", () => {
    expect(QUICK_SOUNDS.length).toBeGreaterThanOrEqual(4);
    expect(matchGenres("trance")[0]?.slug).toBe("trance");
    expect(matchGenres("jazz")[0]?.slug).toBe("jazz");
    expect(matchGenres("")).toEqual([]);

    expect(matchArtists("beatles").length).toBeGreaterThan(0);
    expect(matchArtists("")).toEqual([]);

    expect(matchStations("paris jazz", STATIONS).map((s) => s.uuid)).toEqual(["s1"]);
    expect(matchStations("tokyo", STATIONS).map((s) => s.uuid)).toEqual(["s2"]);
    expect(matchStations("no-match-xyz", STATIONS)).toEqual([]);
  });

  it("mounts GlobalSearch in SiteBar with typed buttons and never interrupts audio", () => {
    const bar = read("app/components/SiteBar.tsx");
    expect(bar).toContain("<GlobalSearch />");

    const search = read("app/components/GlobalSearch.tsx");
    const buttons = search.match(/<button\b[^>]*/g) ?? [];
    expect(buttons.length).toBeGreaterThan(0);
    for (const button of buttons) expect(button).toContain('type="button"');
    expect(search).toContain("/api/radio-catalog");
    expect(search).toContain('role="dialog"');
    expect(search).not.toMatch(/\.stop\(/);
    expect(search).not.toMatch(/\b(discover|seamless|unlock|explore|playlist|widget)\b/i);
  });

  it("styles the header trigger and iOS-safe overlay with tokens only", () => {
    const css = read("app/styles/19-search.css");
    expect(css).not.toMatch(/#[0-9a-fA-F]{3,6}\b/);
    expect(css).not.toMatch(/box-shadow/);
    expect(css).toContain("min-height: 0;");
    expect(css).toContain("flex-direction: column;");
    expect(readAppCss()).toContain(".ew-search-overlay");
  });
});
