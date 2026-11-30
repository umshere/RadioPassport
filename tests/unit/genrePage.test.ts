import { readFileSync } from "node:fs";
import { resolve } from "node:path";
import { describe, expect, it } from "vitest";
import {
  clockMinutes,
  countryCount,
  genreByFamily,
  genreBySlug,
  genrePath,
  GENRES,
  insideTheSound,
  leadingCountry,
  leadingHour,
  SKY_BANDS,
  skyX,
  skyY,
} from "~/components/genre/genrePage";
import { GROUP_FAMILIES } from "~/components/artist/artistPage";
import { VOICE } from "~/components/keeper/keeperVoice";

const read = (path: string) => readFileSync(resolve(process.cwd(), path), "utf8");

describe("genre page helpers", () => {
  it("has one page per music family, with unique slugs", () => {
    expect(new Set(GENRES.map((g) => g.slug)).size).toBe(GENRES.length);
    expect(new Set(GENRES.map((g) => g.family)).size).toBe(GENRES.length);
    expect(genreBySlug("electronic")?.family).toBe("electronic_dance");
    expect(genreBySlug("nope")).toBeNull();
    expect(genreByFamily("jazz")?.slug).toBe("jazz");
    expect(genrePath("hiphop-rnb")).toBe("/genre/hiphop-rnb");
  });

  it("every artist group's sound links to a real genre page", () => {
    for (const families of Object.values(GROUP_FAMILIES)) {
      for (const family of families) expect(genreByFamily(family)).not.toBeNull();
    }
  });

  it("places a light by its own local clock", () => {
    expect(clockMinutes("06:30")).toBe(390);
    expect(clockMinutes("24:00")).toBeNull();
    expect(clockMinutes(null)).toBeNull();
    expect(skyX("00:00")).toBe(0);
    expect(skyX("12:00")).toBe(50);
    expect(skyX("18:00")).toBe(75);
    expect(skyX("bad")).toBeNull();
  });

  it("keeps a light at the same height on every visit, inside the sky", () => {
    for (const uuid of ["a", "station-1", "9f0c-11e9", "zzzz"]) {
      const y = skyY(uuid);
      expect(y).toBe(skyY(uuid));
      expect(y).toBeGreaterThanOrEqual(14);
      expect(y).toBeLessThan(78);
    }
  });

  it("cuts the sky into the same hours as the rest of the app", () => {
    expect(SKY_BANDS[0]!.from).toBe(0);
    expect(SKY_BANDS[SKY_BANDS.length - 1]!.to).toBe(100);
    for (let i = 1; i < SKY_BANDS.length; i++) expect(SKY_BANDS[i]!.from).toBe(SKY_BANDS[i - 1]!.to);
    expect(SKY_BANDS.map((b) => b.hour)).toEqual(["Night", "Dawn", "Midday", "Dusk", "Night"]);
  });

  it("lists the labels inside a sound, biggest first, two stations at least", () => {
    const labels = { a: "House and techno", b: "House and techno", c: "Ambient and chill", d: "Ambient and chill", e: "Ambient and chill", f: "Trance and EDM", g: null };
    expect(insideTheSound(labels, ["a", "b", "c", "d", "e", "f", "g"])).toEqual([
      { label: "Ambient and chill", count: 3 },
      { label: "House and techno", count: 2 },
    ]);
  });

  it("says only what the stations show", () => {
    expect(countryCount(["Germany", "germany ", "France", ""])).toBe(2);
    expect(leadingCountry(["Germany", "Germany", "France"])).toEqual({ country: "Germany", count: 2 });
    expect(leadingCountry(["Germany", "France"])).toBeNull();
    expect(leadingCountry(["Germany", "Germany", "France", "France"])).toBeNull();
    expect(leadingHour({ Dawn: 1, Midday: 4, Dusk: 2, Night: 0 })).toBe("Midday");
    expect(leadingHour({ Dawn: 3, Midday: 3, Dusk: 0, Night: 0 })).toBeNull();
    expect(leadingHour({ Dawn: 0, Midday: 0, Dusk: 0, Night: 0 })).toBeNull();
  });

  it("words the page plainly", () => {
    expect(VOICE.genrePageEyebrow(25, 10)).toBe("A sound · 25 stations · 10 countries");
    expect(VOICE.genrePageEyebrow(1, 1)).toBe("A sound · 1 station · 1 country");
    expect(VOICE.genrePageLead("Night", 9, 17)).toBe("Most of it is at night where it plays: 9 of 17.");
    const words = Object.values(VOICE)
      .filter((v) => typeof v === "string")
      .join(" ");
    expect(words).not.toMatch(/\b(discover|seamless|unlock|explore|playlist|widget)\b/i);
  });
});

describe("genre page markup and styles", () => {
  it("is a route that 404s an unknown sound", () => {
    const route = read("app/routes/genre.$slug.tsx");
    expect(route).toContain("genreBySlug");
    expect(route).toContain('status: 404');
  });

  it("gives every button a type", () => {
    const page = read("app/components/genre/GenreSky.tsx");
    const buttons = page.match(/<button\b[^>]*/g) ?? [];
    expect(buttons.length).toBeGreaterThan(0);
    for (const button of buttons) expect(button).toContain('type="button"');
  });

  it("stays square and token-coloured, with motion only on request", () => {
    const css = read("app/styles/17-genre.css");
    expect(css).not.toMatch(/box-shadow/);
    expect(css).not.toMatch(/#[0-9a-fA-F]{3,6}\b/);
    expect(css).not.toMatch(/border-radius:(?!\s*(0|2px);)/);
    const still = css.slice(0, css.indexOf("prefers-reduced-motion: no-preference"));
    expect(still).not.toContain("@keyframes");
    expect(still).not.toContain("animation:");
    const app = read("app/tailwind.css");
    expect(app.indexOf("17-genre.css")).toBeGreaterThan(-1);
    expect(app.indexOf("17-genre.css")).toBeLessThan(app.indexOf("15-env.css"));
  });
});
