import { existsSync, readFileSync, statSync } from "node:fs";
import { resolve } from "node:path";
import { describe, expect, it } from "vitest";
import { artistChips } from "~/components/home/HomeArtistChips";
import { ARTIST_PHOTOS } from "~/components/home/artistPhotos";
import { KEEPER_ROUTES } from "~/components/home/keeperRoute";
import { LOCAL_SOUND_COVER_IDS, localSoundCoverSrc } from "~/data/localSoundCovers";
import { REGIONAL_TRADITIONS, homeLocalSounds } from "~/data/regionalTraditions";
import type { Station } from "~/types/radio";

const NEW_MODERN_IDS = [
  "taylor-swift",
  "the-weeknd",
  "dua-lipa",
  "bruno-mars",
  "adele",
  "lana-del-rey",
  "rihanna",
  "lady-gaga",
  "ariana-grande",
  "daft-punk",
  "linkin-park",
  "amy-winehouse",
  "imagine-dragons",
  "green-day",
  "shreya-ghoshal",
] as const;

function makeStation(overrides: Partial<Station> & { uuid: string; name: string }): Station {
  return {
    url: `https://example.com/${overrides.uuid}.mp3`,
    streamUrl: `https://example.com/${overrides.uuid}.mp3`,
    favicon: "",
    country: "India",
    countryCode: "IN",
    state: null,
    city: null,
    language: "hindi",
    tags: "",
    tagList: [],
    bitrate: 128,
    codec: "MP3",
    ...overrides,
  };
}

describe("Home modern global & Indian artists", () => {
  it("registers every new modern artist with a valid local free-licence portrait", () => {
    const routeIds = new Set(KEEPER_ROUTES.map((route) => route.id));
    for (const id of NEW_MODERN_IDS) {
      expect(routeIds.has(id), id).toBe(true);
      const photo = ARTIST_PHOTOS[id];
      expect(photo, id).toBeDefined();
      expect(photo!.license).not.toMatch(/fair use|non-?free/i);
      const filePath = resolve(__dirname, "../../public", photo!.src.replace(/^\//, ""));
      expect(existsSync(filePath), filePath).toBe(true);
      expect(statSync(filePath).size).toBeGreaterThan(2000);
    }
  });

  it("places modern artists prominently inside the first 12 Home artist chips", () => {
    const top12 = artistChips(KEEPER_ROUTES).slice(0, 12).map((chip) => chip.id);
    expect(top12[0]).toBe("beatles");
    expect(top12).toEqual(
      expect.arrayContaining([
        "taylor-swift",
        "the-weeknd",
        "dua-lipa",
        "bruno-mars",
        "adele",
        "lana-del-rey",
        "rihanna",
        "lady-gaga",
        "ariana-grande",
      ]),
    );
  });
});

describe("homeLocalSounds", () => {
  it("returns only live-backed regional traditions, excludes generic Western genres, and diversifies countries", () => {
    const stations: Station[] = [
      makeStation({ uuid: "b1", name: "Bollywood Hits", country: "India", tags: "bollywood,hindi" }),
      makeStation({ uuid: "b2", name: "Bollywood Gold", country: "India", tags: "bollywood,filmi" }),
      makeStation({ uuid: "b1", name: "Bollywood Hits", country: "India", tags: "bollywood,hindi" }), // dup uuid
      makeStation({ uuid: "k1", name: "Madras Kuthu", country: "India", tags: "kuthu,tamil" }),
      makeStation({ uuid: "j1", name: "Tokyo City Pop", country: "Japan", tags: "city pop,jpop" }),
      makeStation({ uuid: "f1", name: "Alfama Fado", country: "Portugal", tags: "fado,portuguese" }),
      makeStation({ uuid: "a1", name: "Soweto Amapiano", country: "South Africa", tags: "amapiano" }),
      // Broad Western top-level genres should be skipped (already in By sound).
      makeStation({ uuid: "g1", name: "House FM", country: "USA", tags: "house,electronic,techno" }),
      makeStation({ uuid: "g2", name: "Jazz FM", country: "USA", tags: "jazz,blues,classical" }),
      makeStation({ uuid: "bg1", name: "Nashville Bluegrass", country: "USA", tags: "bluegrass" }),
    ];

    const sounds = homeLocalSounds(stations, 10);
    expect(sounds.length).toBeGreaterThanOrEqual(4);
    expect(sounds.every((s) => s.count > 0)).toBe(true);
    const ids = new Set(sounds.map((s) => s.id));
    expect(ids.has("electronic")).toBe(false);
    expect(ids.has("house")).toBe(false);
    expect(ids.has("jazz")).toBe(false);
    expect(ids.has("classical")).toBe(false);
    expect(ids.has("bollywood")).toBe(true);
    expect(ids.has("city-pop")).toBe(true);
    expect(ids.has("fado")).toBe(true);
    expect(ids.has("amapiano")).toBe(true);
    expect(sounds.find((s) => s.id === "bollywood")?.count).toBe(2);
    expect(sounds.find((s) => s.id === "bluegrass")?.country).toBe("USA");
    // Country diversification: first 4 cards cover 4 different countries.
    expect(new Set(sounds.slice(0, 4).map((s) => s.country)).size).toBe(4);
  });

  it("ships a valid WebP sleeve for every LOCAL_SOUND_COVER_IDS entry and maps all traditions", () => {
    for (const id of LOCAL_SOUND_COVER_IDS) {
      const filePath = resolve(__dirname, "../../public/local-sound-covers", `${id}.webp`);
      expect(existsSync(filePath), filePath).toBe(true);
      const size = statSync(filePath).size;
      expect(size, id).toBeGreaterThanOrEqual(5_000);
      expect(size, id).toBeLessThanOrEqual(80_000);
    }
    for (const tradition of REGIONAL_TRADITIONS) {
      const src = localSoundCoverSrc(tradition.id);
      expect(src).toMatch(/^\/local-sound-covers\/[a-z0-9-]+\.webp$/);
      const filePath = resolve(__dirname, "../../public", src.replace(/^\//, ""));
      expect(existsSync(filePath), `${tradition.id} -> ${src}`).toBe(true);
    }
  });

  it("renders HomeLocalSounds as /sound/$id links with custom sleeve covers, switcher support, and no misleading board count", () => {
    const src = readFileSync(
      resolve(__dirname, "../../app/components/home/HomeLocalSounds.tsx"),
      "utf8",
    );
    expect(src).toContain('to={`/sound/${sound.id}`}');
    expect(src).toContain("ew-sleeve-cover");
    expect(src).toContain("ew-sleeve-img");
    expect(src).toContain("localSoundCoverSrc");
    expect(src).toContain("sleeveTicks");
    expect(src).toContain("data-switcher");
    expect(src).not.toContain("homeGenreCount");

    const skySrc = readFileSync(
      resolve(__dirname, "../../app/components/genre/GenreSky.tsx"),
      "utf8",
    );
    expect(skySrc).toContain("genreCoverSrc");
    expect(skySrc).toContain("ew-genre-head-sleeve");
    expect(skySrc).toContain("switcherNode");

    const soundRoute = readFileSync(
      resolve(__dirname, "../../app/routes/sound.$id.tsx"),
      "utf8",
    );
    expect(soundRoute).toContain("localSoundCoverSrc");
    expect(soundRoute).toContain("GenreSkyView");
    expect(soundRoute).toContain("VOICE.soundPageOthers");
  });
});
