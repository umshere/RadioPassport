import { readFileSync } from "node:fs";
import { describe, expect, it } from "vitest";
import {
  artistInitial,
  artistPath,
  commonsFileName,
  commonsThumbUrl,
  displayTags,
  hasArtistPage,
  heroPhotoFallBack,
  heroPhotoFor,
  heroPhotoStart,
  notebookCards,
} from "~/components/artist/artistPage";
import { ARTIST_PHOTOS } from "~/components/home/artistPhotos";
import { KEEPER_ROUTES } from "~/components/home/keeperRoute";
import { readAppCss } from "./appCss";

const read = (path: string) => readFileSync(new URL(`../../${path}`, import.meta.url), "utf8");

describe("artist page: who gets one", () => {
  it("gives every face a page and listening themes none", () => {
    expect(hasArtistPage({ id: "beatles" })).toBe(true);
    expect(hasArtistPage({ id: "malayalam-old-melodies" })).toBe(false);
    expect(KEEPER_ROUTES.filter(hasArtistPage).length).toBeGreaterThan(20);
  });

  it("builds a safe path", () => {
    expect(artistPath("beatles")).toBe("/artist/beatles");
    expect(artistPath("a b/c")).toBe("/artist/a%20b%2Fc");
  });

  it("falls back to a letter, skipping a leading The", () => {
    expect(artistInitial("The Beatles")).toBe("B");
    expect(artistInitial("ABBA")).toBe("A");
    expect(artistInitial("···")).toBe("·");
  });
});

describe("artist page: only true things", () => {
  it("shows the station's tags without the artist's own name or filler", () => {
    expect(displayTags(["beatles", "the beatles", "exclusive", "60s", "clasic rock", "60s", "british"], "The Beatles"))
      .toEqual(["60s", "Classic rock", "British"]);
    expect(displayTags(["a", "b", "c"], "X", 2)).toEqual(["A", "B"]);
  });

  it("cuts the notebook into whole sentences, never half of one", () => {
    const extract =
      "The Beatles were an English rock band formed in Liverpool in 1960. Short one. " +
      "They are widely regarded as the most influential band of all time and were integral to the development of 1960s counterculture. " +
      "The core lineup featured John Lennon, Paul McCartney, George Harrison and Ringo Starr. " +
      "A fourth sentence that would be one too many for the notebook cards.";
    const cards = notebookCards(extract);
    expect(cards).toHaveLength(3);
    expect(cards[0]).toBe("The Beatles were an English rock band formed in Liverpool in 1960.");
    expect(cards.every((card) => /[.!?]$/.test(card))).toBe(true);
    expect(notebookCards(null)).toEqual([]);
    expect(notebookCards("word ".repeat(60) + ".")).toEqual([]);
  });

  it("reads the Commons file behind each local photo and builds a larger thumb", () => {
    const beatles = ARTIST_PHOTOS["beatles"];
    expect(beatles).toBeDefined();
    const file = commonsFileName(beatles!.page);
    expect(file).toBeTruthy();
    expect(file).not.toContain(" ");
    expect(commonsFileName("https://example.com/not-a-file")).toBeNull();
    expect(commonsThumbUrl("The_Beatles.jpg", "abcdef0123")).toBe(
      "https://upload.wikimedia.org/wikipedia/commons/thumb/a/ab/The_Beatles.jpg/960px-The_Beatles.jpg",
    );
  });
});

describe("artist page: the build", () => {
  const poster = read("app/components/artist/ArtistPoster.tsx");
  const server = read("app/services/artist/artistPage.server.ts");

  it("labels the notebook and says where it came from", () => {
    expect(poster).toContain("VOICE.artistPageNotebook");
    expect(poster).toContain("VOICE.artistPageNotebookSource");
    expect(poster).toContain("VOICE.artistPageWords");
    expect(server).toContain("WIKI_TIMEOUT_MS");
  });

  it("shows the station's title only when it is this station that sent it", () => {
    expect(poster).toContain("room.stationId");
    expect(poster).toContain("track?.title");
  });

  it("opens the page from a chip after the stream starts", () => {
    const chips = read("app/components/home/HomeArtistChips.tsx");
    expect(chips.indexOf("onPlay(station)")).toBeLessThan(chips.indexOf("navigate(artistPath(route.id))"));
  });

  it("stays square and token-coloured, with motion only on request", () => {
    expect(readAppCss()).toContain("/* ---- artist page");
    const page = read("app/styles/16-artist.css");
    expect(page).not.toMatch(/box-shadow/);
    expect(page).not.toMatch(/#[0-9a-fA-F]{3,6}\b/);
    expect(page).not.toMatch(/border-radius:(?!\s*(0|2px);)/);
    const still = page.slice(0, page.indexOf("prefers-reduced-motion: no-preference"));
    expect(still).not.toContain("@keyframes");
    expect(still).not.toContain("animation:");
  });

  it("keeps the words over the photo light on a dark scrim in both atmospheres", () => {
    const page = read("app/styles/16-artist.css");
    const rule = (selector: string) => {
      const start = page.indexOf(`${selector} {`);
      return page.slice(start, page.indexOf("}", start));
    };
    // On day paper --ew-ink turns cream and --ew-bone turns dark: neither may colour the hero.
    for (const selector of [".ew-artist-page-eyebrow", ".ew-artist-page-name", ".ew-artist-page-telemetry", ".ew-artist-page-station", ".ew-artist-page-onair"]) {
      expect(rule(selector)).not.toMatch(/var\(--ew-(bone|dust|foil|ink)\)/);
    }
    expect(rule(".ew-artist-page-tint::after")).toContain("var(--ew-artist-stage)");
    expect(rule(".ew-artist-page-eyebrow")).toContain("text-shadow");
  });
});

describe("artist page: moving from one artist to another", () => {
  const jackson = { small: "/artists/michael-jackson.jpg", large: "https://upload.wikimedia.org/mj-1280.jpg" };
  const zeppelin = { small: "/artists/led-zeppelin.jpg", large: "https://upload.wikimedia.org/lz-1280.jpg" };

  it("shows the new artist's photo after a link from another artist's page", () => {
    const onJackson = heroPhotoStart(jackson.small, jackson.large);
    expect(onJackson.src).toBe(jackson.large);
    const onZeppelin = heroPhotoFor(onJackson, zeppelin.small, zeppelin.large);
    expect(onZeppelin.src).toBe(zeppelin.large);
    expect(onZeppelin.failed).toBe(false);
  });

  it("does not carry the last artist's fallback or letter over", () => {
    const smallCopy = heroPhotoFallBack(heroPhotoStart(jackson.small, jackson.large), jackson.small);
    expect(smallCopy.src).toBe(jackson.small);
    expect(heroPhotoFor(smallCopy, zeppelin.small, zeppelin.large).src).toBe(zeppelin.large);
    const letter = heroPhotoFallBack(smallCopy, jackson.small);
    expect(letter.failed).toBe(true);
    const next = heroPhotoFor(letter, zeppelin.small, zeppelin.large);
    expect(next).toEqual({ ...next, src: zeppelin.large, failed: false });
  });

  it("keeps its own fallback while staying on the same artist", () => {
    const smallCopy = heroPhotoFallBack(heroPhotoStart(jackson.small, jackson.large), jackson.small);
    expect(heroPhotoFor(smallCopy, jackson.small, jackson.large)).toBe(smallCopy);
  });

  it("an artist with no photo after one with a photo shows the letter, not the old photo", () => {
    const onJackson = heroPhotoStart(jackson.small, jackson.large);
    expect(heroPhotoFor(onJackson, null, null).src).toBeNull();
  });

  it("gives each artist a fresh page and a fresh hero", () => {
    const route = readFileSync("app/routes/artist.$id.tsx", "utf8");
    expect(route).toMatch(/<ArtistPoster key=\{route\.id\} \/>/);
    const poster = readFileSync("app/components/artist/ArtistPoster.tsx", "utf8");
    expect(poster).toMatch(/<Hero key=\{route\.id\}/);
    expect(poster).toMatch(/heroPhotoFor\(stored, small, large\)/);
  });
});
