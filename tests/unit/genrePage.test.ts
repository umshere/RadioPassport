import { readFileSync } from "node:fs";
import { resolve } from "node:path";
import { createElement } from "react";
import { renderToStaticMarkup } from "react-dom/server";
import { StaticRouter } from "react-router-dom/server";
import { describe, expect, it } from "vitest";
import { HomeGenreStrip } from "~/components/home/HomeGenreStrip";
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
  genreTiles,
  genreArt,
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

describe("home: the genre strip under the artists", () => {
  const counts = { rock: 7, pop: 11, electronic_dance: 12, jazz: 2, classical: 2, talk: 40 };

  it("offers only sounds live now, busiest first, ties in shelf order", () => {
    expect(genreTiles(counts)).toEqual([
      { slug: "electronic", name: "Electronic and dance", count: 12 },
      { slug: "pop", name: "Pop", count: 11 },
      { slug: "rock", name: "Rock", count: 7 },
      { slug: "jazz", name: "Jazz and blues", count: 2 },
      { slug: "classical", name: "Classical", count: 2 },
    ]);
  });

  it("leaves out the sound you are on, and a family that is not a sound", () => {
    const slugs = genreTiles(counts, "electronic").map((tile) => tile.slug);
    expect(slugs).not.toContain("electronic");
    expect(slugs).toHaveLength(4);
    expect(genreTiles({})).toEqual([]);
  });

  const render = (genres: Parameters<typeof HomeGenreStrip>[0]["genres"]) =>
    renderToStaticMarkup(createElement(StaticRouter, { location: "/" }, createElement(HomeGenreStrip, { genres })));

  it("links each tile to its sky with a count that reads aloud", () => {
    const html = render([
      { slug: "electronic", name: "Electronic and dance", count: 12 },
      { slug: "jazz", name: "Jazz and blues", count: 1 },
    ]);
    expect(html).toContain('href="/genre/electronic"');
    expect(html).toContain('href="/genre/jazz"');
    expect(html).toContain("12 live");
    expect(html).toContain('aria-label="Electronic and dance: 12 stations live now. Open its sky"');
    expect(html).toContain('aria-label="Jazz and blues: 1 station live now. Open its sky"');
    expect(html).toContain(">By sound<");
  });

  it("shows nothing when no sound is live", () => {
    expect(render([])).toBe("");
  });

  it("sits under the artists on the home page, fed by the home loader", () => {
    const home = readFileSync(resolve("app/pages/HomeRedesign.tsx"), "utf8");
    const artists = home.indexOf("<HomeArtistChips");
    const strip = home.indexOf("<HomeGenreStrip genres={genres} />");
    expect(artists).toBeGreaterThan(-1);
    expect(strip).toBeGreaterThan(artists);
    expect(strip).toBeLessThan(home.indexOf("<HomeDepartures"));
    expect(readFileSync(resolve("app/routes/_index.tsx"), "utf8")).toMatch(/genres = homeGenreTiles\(board\.stations\)/);
  });
});

describe("home: each sound is a ticket", () => {
  it("draws a stub beside the name and count", async () => {
    const { readFileSync } = await import("node:fs");
    const strip = readFileSync(new URL("../../app/components/home/HomeGenreStrip.tsx", import.meta.url), "utf8");
    expect(strip).toContain('className="ew-genre-tile-stub"');
    const css = readFileSync(new URL("../../app/styles/14-home.css", import.meta.url), "utf8");
    expect(css).toMatch(/\.ew-genre-tile-stub \{[^}]*border-left: 1px dashed/);
  });
});

describe("home: each sound ticket carries Elsewhere's own art", () => {
  it("gives every sound a Keeper pose that exists in /public/keeper", () => {
    for (const genre of GENRES) {
      const src = genreArt(genre.slug);
      expect(src).toMatch(/^\/keeper\/[a-z]+\.webp$/);
      expect(() => readFileSync(resolve(process.cwd(), "public" + src))).not.toThrow();
    }
    expect(new Set(GENRES.map((g) => genreArt(g.slug))).size).toBe(GENRES.length);
  });

  it("draws the art on each home ticket, decorative only", () => {
    const html = renderToStaticMarkup(
      createElement(StaticRouter, { location: "/" }, createElement(HomeGenreStrip, { genres: [{ slug: "jazz", name: "Jazz and blues", count: 3 }] })),
    );
    expect(html).toContain('class="ew-genre-tile-art" src="/keeper/chill.webp" alt=""');
  });

  it("keeps the tickets slim: one row, no taller than the old stub", () => {
    const home = read("app/styles/14-home.css");
    expect(home).toMatch(/\.ew-genre-tile \{[^}]*min-height: 52px/);
    const artist = read("app/styles/16-artist.css");
    expect(artist).toMatch(/\.ew-sound-ticket \{[^}]*flex-direction: row;[^}]*min-height: 34px/);
  });
});
