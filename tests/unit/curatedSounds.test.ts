import { readFileSync } from "node:fs";
import { resolve } from "node:path";
import { describe, expect, it } from "vitest";
import { CURATED_SOUNDS, curatedFamilyOf } from "~/data/curatedSounds";
import { genreBySlug, genreByFamily, genreSleeve, genreTiles } from "~/components/genre/genrePage";
import { curatedGroups, passedLastCheck } from "~/services/genre/curatedSounds.server";
import { genreGroups, homeGenreTiles } from "~/services/genre/genrePage.server";
import { languageCounts } from "~/components/radio-passport/countryData";
import type { Station } from "~/types/radio";

const read = (path: string) => readFileSync(resolve(process.cwd(), path), "utf8");
const station = (uuid: string, extra: Partial<Station> = {}) => ({ uuid, name: uuid, ...extra }) as Station;

describe("six more sounds: Country, Metal, Latin, Punk, Christian, Trance", () => {
  it("each has a sky, its own cover and its own colour", () => {
    const css = read("app/styles/17-genre.css");
    for (const slug of ["country", "metal", "latin", "punk", "christian", "trance"]) {
      const genre = genreBySlug(slug);
      expect(genre).not.toBeNull();
      expect(genreByFamily(genre!.family)).toBe(genre);
      expect(css).toContain(`[data-family="${genre!.family}"]`);
      expect(genreSleeve(slug)).not.toBe("mosaic");
    }
  });

  it("picks each sound's stations by hand, none in two sounds", () => {
    const all = Object.values(CURATED_SOUNDS).flat();
    expect(new Set(all).size).toBe(all.length);
    for (const [family, uuids] of Object.entries(CURATED_SOUNDS)) {
      expect(uuids.length).toBeGreaterThanOrEqual(8);
      for (const uuid of uuids) expect(curatedFamilyOf(uuid)).toBe(family);
    }
    expect(curatedFamilyOf("not-a-pick")).toBeNull();
  });

  it("keeps only streams that passed the directory's last check", () => {
    expect(passedLastCheck([{ lastcheckok: 1 }, { lastcheckok: 0 }, null, {}])).toEqual([{ lastcheckok: 1 }]);
  });

  it("counts a picked station in its own sound only, never also under Rock", () => {
    const metal = station(CURATED_SOUNDS.metal[0]!);
    const country = station(CURATED_SOUNDS.country[0]!);
    expect([...curatedGroups([metal, country, station("other")]).keys()].sort()).toEqual(["country", "metal"]);
    const groups = genreGroups([metal], [metal, country]);
    expect(groups.get("metal")).toEqual([metal]);
    expect(groups.get("country")).toEqual([country]);
    for (const [family, list] of groups) if (family !== "metal") expect(list).not.toContain(metal);
    expect(homeGenreTiles([], [metal]).map((t) => t.slug)).toEqual(["metal"]);
  });

  it("shows on the home row only while a station of it is live", () => {
    expect(genreTiles({ punk: 0, latin: 3 }).map((t) => t.slug)).toEqual(["latin"]);
  });

  it("is read on the home page and the sky, from the same five-minute cache", () => {
    expect(read("app/routes/_index.tsx")).toContain("loadCuratedStations()");
    expect(read("app/services/genre/genrePage.server.ts")).toContain("loadCuratedStations()");
    expect(read("app/services/genre/curatedSounds.server.ts")).toContain("/json/stations/byuuid?uuids=");
  });

  it("leaves no scouting route behind", () => {
    expect(() => read("app/routes/api.sound-scout.ts")).toThrow();
  });
});

describe("a country's languages: said once, as slim tickets", () => {
  it("counts each language's stations", () => {
    const stations = [
      { language: "english,hindi" },
      { language: "hindi" },
      { language: "malayalam" },
    ] as Station[];
    expect(languageCounts(stations, ["Hindi", "English", "Malayalam", "Tamil"])).toEqual({
      Hindi: 2,
      English: 1,
      Malayalam: 1,
      Tamil: 0,
    });
  });

  it("keeps the header to the live count, and the languages to the tickets", () => {
    const overlays = read("app/components/radio-passport/Overlays.tsx");
    expect(overlays).not.toContain('languages.join(" · ")');
    expect(overlays).not.toContain("LANGUAGE UNAVAILABLE");
    expect(overlays).toContain('className="ew-lang-ticket"');
    expect(overlays).toContain("aria-pressed={languageFilter === language}");
    const css = read("app/styles/03-hours-atlas.css");
    expect(css).toMatch(/\.ew-lang-row \{[^}]*flex-wrap: nowrap;[^}]*overflow-x: auto;/);
    expect(css).toMatch(/@media \(min-width: 720px\) \{\s*\.ew-lang-row \{ flex-flow: column wrap;[^}]*height: 68px;/);
    expect(css).not.toMatch(/\.ew-lang-row \{[^}]*display: grid/);
  });
});
