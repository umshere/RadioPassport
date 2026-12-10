import { readFileSync } from "node:fs";
import { resolve } from "node:path";
import { describe, expect, it } from "vitest";
import { readAppCss } from "./appCss";

const read = (path: string) => readFileSync(resolve(process.cwd(), path), "utf8");

describe("Artists (/artists) and Sounds (/genres) directory pages", () => {
  it("links Home artist and genre strips to /artists and /genres via More links", () => {
    const artistStrip = read("app/components/home/HomeArtistChips.tsx");
    expect(artistStrip).toContain('to="/artists"');
    expect(artistStrip).toContain("More →");

    const genreStrip = read("app/components/home/HomeGenreStrip.tsx");
    expect(genreStrip).toContain('to="/genres"');
    expect(genreStrip).toContain("More →");
  });

  it("renders /artists with typed filter buttons, artist portraits, and no banned words", () => {
    const route = read("app/routes/artists.tsx");
    const buttons = route.match(/<button\b[^>]*/g) ?? [];
    expect(buttons.length).toBeGreaterThan(0);
    for (const button of buttons) expect(button).toContain('type="button"');
    expect(route).toContain("ARTIST_PHOTOS");
    expect(route).toContain("artistPath(route.id)");
    expect(route).not.toMatch(/\b(discover|seamless|unlock|explore|playlist|widget)\b/i);
  });

  it("renders /genres with every genre sleeve with its pressed cover", () => {
    const route = read("app/routes/genres.tsx");
    expect(route).toContain("GENRES");
    expect(route).toContain("genreSleeve(genre.slug)");
    expect(route).toContain("genreCoverSrc(genre.slug)");
    expect(route).not.toMatch(/\b(discover|seamless|unlock|explore|playlist|widget)\b/i);
  });

  it("styles the directories with tokens only and imports 20-directory.css before 15-env.css", () => {
    const css = read("app/styles/20-directory.css");
    expect(css).not.toMatch(/#[0-9a-fA-F]{3,6}\b/);
    expect(css).not.toMatch(/box-shadow/);
    const app = read("app/tailwind.css");
    expect(app.indexOf("20-directory.css")).toBeGreaterThan(-1);
    expect(app.indexOf("20-directory.css")).toBeLessThan(app.indexOf("15-env.css"));
    expect(readAppCss()).toContain(".ew-dir-artists");
  });
});
