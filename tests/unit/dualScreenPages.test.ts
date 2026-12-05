import { readFileSync } from "node:fs";
import { resolve } from "node:path";
import { describe, expect, it } from "vitest";
import { readAppCss } from "./appCss";

const read = (path: string) => readFileSync(resolve(process.cwd(), path), "utf8");

describe("dual-screen independent pane scrolling on Artist and Genre pages", () => {
  it("locks Artist and Genre into a viewport-height spread frame only on dual-screen displays", () => {
    const root = read("app/root.tsx");
    expect(root).toContain('location.pathname.startsWith("/artist/")');
    expect(root).toContain('location.pathname.startsWith("/genre/")');
    expect(root).toContain("is-spread-frame");
    expect(root).toContain("is-spread-page");

    const componentsCss = read("app/styles/07-components-b.css");
    expect(componentsCss).toContain(
      "@media (horizontal-viewport-segments: 2), (vertical-viewport-segments: 2)"
    );
    expect(componentsCss).toContain(".ew-frame.is-spread-frame");
  });

  it("gives Artist two independent flex scrollers for both side-by-side and dual-landscape Duo modes", () => {
    const artist = read("app/components/artist/ArtistPoster.tsx");
    expect(artist).toContain('className="ew-artist-pane-left"');
    expect(artist).toContain('className="ew-artist-pane-right"');

    const css = read("app/styles/16-artist.css");
    expect(css).toContain(".ew-artist-pane-left, .ew-artist-pane-right { display: contents; }");
    expect(css).toContain("@media (horizontal-viewport-segments: 2)");
    expect(css).toContain("@media (vertical-viewport-segments: 2)");
    expect(css).toContain("viewport-segment-width 0 0");
    expect(css).toContain("viewport-segment-height 0 0");
    expect(css).toContain("overflow-y: auto;");
    expect(css).toContain("overscroll-behavior-y: contain;");
    expect(css).not.toMatch(/#[0-9a-fA-F]{3,6}\b/);
  });

  it("gives Genre two independent flex scrollers for both side-by-side and dual-landscape Duo modes", () => {
    const genre = read("app/components/genre/GenreSky.tsx");
    expect(genre).toContain('className="ew-genre-pane-left"');
    expect(genre).toContain('className="ew-genre-pane-right"');

    const css = read("app/styles/17-genre.css");
    expect(css).toContain(".ew-genre-pane-left, .ew-genre-pane-right { display: contents; }");
    expect(css).toContain("@media (horizontal-viewport-segments: 2)");
    expect(css).toContain("@media (vertical-viewport-segments: 2)");
    expect(css).toContain("viewport-segment-width 0 0");
    expect(css).toContain("viewport-segment-height 0 0");
    expect(css).toContain("overflow-y: auto;");
    expect(css).toContain("overscroll-behavior-y: contain;");
    expect(css).not.toMatch(/#[0-9a-fA-F]{3,6}\b/);
    expect(readAppCss()).toContain(".ew-genre-pane-left");
  });
});
