import { subgenresFor } from "~/services/genre/subgenres.server";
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
  leadingCountry,
  leadingHour,
  SKY_BANDS,
  skyX,
  skyY,
  spreadLights,
  genreTiles,
  genreSleeve,
  sleeveTicks,
  SLEEVE_TICKS_MAX,
} from "~/components/genre/genrePage";
import { soundIconPath } from "~/components/genre/SoundIcon";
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
      expect(y).toBeGreaterThanOrEqual(6);
      expect(y).toBeLessThan(94);
    }
  });

  it("cuts the sky into the same hours as the rest of the app", () => {
    expect(SKY_BANDS[0]!.from).toBe(0);
    expect(SKY_BANDS[SKY_BANDS.length - 1]!.to).toBe(100);
    for (let i = 1; i < SKY_BANDS.length; i++) expect(SKY_BANDS[i]!.from).toBe(SKY_BANDS[i - 1]!.to);
    expect(SKY_BANDS.map((b) => b.hour)).toEqual(["Night", "Dawn", "Midday", "Dusk", "Night"]);
  });

  it("lists only subgenres with checked stations and combines spellings without duplicates", () => {
    const stations = [
      { uuid: "a", tagList: ["psy-trance", "psytrance"], lastCheckOk: true },
      { uuid: "b", tagList: ["goa", "psytrance"], lastCheckOk: true },
      { uuid: "c", tagList: ["vocal trance"], lastCheckOk: false },
      { uuid: "d", tagList: ["hard trance mix"], lastCheckOk: true },
    ];
    expect(subgenresFor("trance", stations)).toEqual([
      { name: "Psytrance", stationIds: ["a", "b"] },
      { name: "Goa trance", stationIds: ["b"] },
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
    expect(readFileSync(resolve("app/routes/_index.tsx"), "utf8")).toMatch(/genres = homeGenreTiles\(board\.stations, curated\)/);
  });
});

describe("home: every sound has a face (the Sleeves design)", () => {
  it("gives every sound its own cover, each drawn in the home styles", () => {
    const css = read("app/styles/14-home.css");
    const kinds = GENRES.map((g) => genreSleeve(g.slug));
    expect(new Set(kinds).size).toBe(GENRES.length);
    for (const kind of kinds) expect(css).toContain(`[data-sleeve="${kind}"]`);
  });

  it("puts each sound's own instrument on top of its cover", () => {
    const paths = GENRES.map((g) => soundIconPath(g.slug));
    for (const d of paths) expect(d).toBeTruthy();
    expect(new Set(paths).size).toBe(GENRES.length);
    const html = renderToStaticMarkup(
      createElement(StaticRouter, { location: "/" }, createElement(HomeGenreStrip, { genres: [{ slug: "jazz", name: "Jazz and blues", count: 3 }] })),
    );
    expect(html).toMatch(/<span class="ew-sleeve-icon"><svg class="ew-sound-icon"[^>]*aria-hidden="true"/);
    expect(html.indexOf("ew-sleeve-art")).toBeLessThan(html.indexOf("ew-sleeve-icon"));
    const css = read("app/styles/14-home.css");
    expect(css).toMatch(/\.ew-sleeve-icon \{[^}]*position: absolute; inset: 0;/);
    expect(css).toMatch(/\.ew-sleeve-ticks \{ z-index: 1; \}/);
  });

  it("ticks the sleeve's edge once per live station, up to a full edge", () => {
    expect(sleeveTicks(0)).toBe(0);
    expect(sleeveTicks(7)).toBe(7);
    expect(sleeveTicks(99)).toBe(SLEEVE_TICKS_MAX);
  });

  it("draws each home sound as a sleeve with its name and count under it", () => {
    const html = renderToStaticMarkup(
      createElement(StaticRouter, { location: "/" }, createElement(HomeGenreStrip, { genres: [{ slug: "jazz", name: "Jazz and blues", count: 3 }] })),
    );
    expect(html).toContain('class="ew-sleeve-cover" data-sleeve="smoke" aria-hidden="true"');
    expect(html).toContain("--ticks:3");
    expect(html).toContain('<span class="ew-sleeve-name">Jazz and blues</span>');
    expect(html).toContain('href="/genre/jazz"');
  });

  it("keeps the shelf compact: small square covers in one sideways row", () => {
    const home = read("app/styles/14-home.css");
    expect(home).toMatch(/\.ew-sleeve-cover \{[^}]*width: 88px; height: 88px/);
    expect(home).not.toMatch(/#[0-9a-fA-F]{3,6}\b/);
    const artist = read("app/styles/16-artist.css");
    expect(artist).toMatch(/\.ew-sound-ticket \{[^}]*flex-direction: row;[^}]*min-height: 34px/);
  });
});

describe("sky: lights fit a phone and are easy to tap", () => {
  const gap = (a: { x: number; y: number }, b: { x: number; y: number }) =>
    Math.hypot(((a.x - b.x) / 100) * 360, ((a.y - b.y) / 100) * 130);

  it("leaves lone lights where they are", () => {
    expect(spreadLights([{ x: 10, y: 40 }, { x: 80, y: 60 }])).toEqual([{ x: 10, y: 40 }, { x: 80, y: 60 }]);
  });

  it("spreads lights that bunch at one hour so each keeps a fair tap area", () => {
    const bunch = Array.from({ length: 7 }, () => ({ x: 0.5, y: 50 }));
    const spread = spreadLights(bunch);
    for (let i = 0; i < spread.length; i++)
      for (let j = i + 1; j < spread.length; j++) expect(gap(spread[i]!, spread[j]!)).toBeGreaterThanOrEqual(28);
    for (const p of spread) {
      expect(p.x).toBeGreaterThanOrEqual(0);
      expect(p.x).toBeLessThanOrEqual(100);
      expect(p.y).toBeGreaterThanOrEqual(0);
      expect(p.y).toBeLessThanOrEqual(100);
    }
  });

  it("keeps the sky short on phones, every light inside the edges, with a 44px tap area", () => {
    const css = read("app/styles/17-genre.css");
    expect(css).toMatch(/\.ew-genre-sky \{[^}]*height: clamp\(112px, 25vw, 166px\)/);
    expect(css).toMatch(/\.ew-genre-field \{ position: absolute; inset: 0 22px; \}/);
    expect(css).toMatch(/\.ew-genre-light \{[^}]*width: 44px; height: 44px; margin: -22px 0 0 -22px/);
    const sky = read("app/components/genre/GenreSky.tsx");
    expect(sky).toContain("spreadLights(spotted)");
  });
});

describe("sky: a compact masthead and station browser", () => {
  it("groups Play and Surprise with the masthead and keeps the leading hour", () => {
    const sky = read("app/components/genre/GenreSky.tsx");
    const skyStart = sky.indexOf('className="ew-genre-sky"');
    const skyEnd = sky.indexOf("</section>", skyStart);
    const deck = sky.indexOf('className="ew-genre-deck"');
    expect(deck).toBeGreaterThan(skyEnd);
    expect(deck).toBeLessThan(sky.indexOf('className="ew-genre-content"'));
    expect(sky.indexOf('className="ew-genre-play"')).toBeGreaterThan(deck);
    expect(sky.indexOf('className="ew-genre-surprise"')).toBeGreaterThan(deck);
    expect(sky).not.toContain("ew-genre-actions");
    expect(sky).not.toContain("ew-genre-note");
    expect(sky).not.toContain("genrePageSkyNote");
    expect(sky).not.toContain("VOICE.genrePageLead(");
    expect("genrePageSkyNote" in VOICE).toBe(false);
    expect(read("app/styles/17-genre.css")).not.toContain("ew-genre-note");
    expect(sky).toContain("VOICE.genrePageMostly(lead)");
    expect(VOICE.genrePageMostly("Night")).toBe("mostly night");
  });

  it("gives every station in the list its logo, or its first letter when it has none", () => {
    const sky = read("app/components/genre/GenreSky.tsx");
    const listAt = sky.indexOf('className="ew-genre-list"');
    const markAt = sky.indexOf("<StationMark station={row.station} name={stationName(row.station)} />");
    expect(markAt).toBeGreaterThan(listAt);
    expect(markAt).toBeLessThan(sky.indexOf('className="ew-genre-station"'));
    const css = read("app/styles/17-genre.css");
    expect(css).toMatch(/\.ew-genre-row \{[^}]*grid-template-columns: 28px 58px 32px minmax\(0, 1fr\) minmax\(0, 24%\)/);
  });

  it("puts other skies above the subgenre and station lists and keeps the cover art", () => {
    const sky = read("app/components/genre/GenreSky.tsx");
    const switcher = sky.indexOf("<HomeGenreStrip genres={others} title={VOICE.genrePageOthers} switcher />");
    expect(switcher).toBeGreaterThan(sky.indexOf('className="ew-genre-sky"'));
    expect(switcher).toBeLessThan(sky.indexOf('className="ew-genre-inside"'));
    expect(switcher).toBeLessThan(sky.indexOf('className="ew-genre-list"'));
    const html = renderToStaticMarkup(
      createElement(StaticRouter, { location: "/" }, createElement(HomeGenreStrip, { genres: [{ slug: "jazz", name: "Jazz and blues", count: 3 }], title: "Other skies" })),
    );
    expect(html).toContain('aria-label="Other skies"');
    expect(html).toContain("ew-sleeve-icon");
  });
});

describe("sky: editorial title and separate frequency dial", () => {
  it("puts the eyebrow and genre name before the dial", () => {
    const sky = read("app/components/genre/GenreSky.tsx");
    const skyAt = sky.indexOf('className="ew-genre-sky"');
    const titleAt = sky.indexOf('className="ew-genre-title"');
    const lightsAt = sky.indexOf('className="ew-genre-lights"');
    expect(skyAt).toBeGreaterThan(-1);
    expect(titleAt).toBeLessThan(skyAt);
    expect(lightsAt).toBeGreaterThan(skyAt);
    expect(sky.match(/<h1 /g)?.length).toBe(1);
    const css = read("app/styles/17-genre.css");
    expect(css).toMatch(/\.ew-genre-masthead \{[^}]*display: grid/);
  });

  it("labels Dawn, Midday, Dusk and Night on the bands, with the count on each hour once", () => {
    const sky = read("app/components/genre/GenreSky.tsx");
    expect(sky).toContain('className="ew-genre-band-label"');
    expect(sky).toContain("findIndex((b) => b.hour === band.hour) === index");
    const hours = SKY_BANDS.map((b) => b.hour);
    expect(new Set(hours)).toEqual(new Set(["Night", "Dawn", "Midday", "Dusk"]));
  });

  it("makes the band labels the hour filter, with no second set of hour tiles below the sky", () => {
    const sky = read("app/components/genre/GenreSky.tsx");
    expect(sky).not.toContain("ew-genre-hours");
    expect(sky).not.toContain('className="ew-genre-hour"');
    expect(sky).toMatch(/<button\s+type="button"\s+key=\{`key-\$\{index\}`\}\s+className="ew-genre-band-label"/);
    expect(sky).toContain("onClick={() => setHour(hour === band.hour ? null : band.hour)}");
    const css = read("app/styles/17-genre.css");
    expect(css).not.toMatch(/\.ew-genre-hours? /);
    expect(css).toMatch(/\.ew-genre-keys \{[^}]*z-index: 1/);
  });
});
