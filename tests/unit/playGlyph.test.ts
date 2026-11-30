import { readFileSync, readdirSync, statSync } from "node:fs";
import { join, resolve } from "node:path";
import { createElement } from "react";
import { renderToStaticMarkup } from "react-dom/server";
import { describe, expect, it } from "vitest";
import { PlayGlyph } from "~/components/PlayGlyph";

const files = (dir: string): string[] =>
  readdirSync(dir).flatMap((name) => {
    const path = join(dir, name);
    return statSync(path).isDirectory() ? files(path) : /\.(tsx?|css)$/.test(name) ? [path] : [];
  });

describe("play marks are drawn, never emoji", () => {
  it("draws play and pause as SVG that follows the text size and colour", () => {
    const play = renderToStaticMarkup(createElement(PlayGlyph));
    expect(play).toContain('width="1em"');
    expect(play).toContain('fill="currentColor"');
    expect(play).toContain("<path");
    expect(renderToStaticMarkup(createElement(PlayGlyph, { paused: true }))).toContain("<rect");
  });

  it("keeps characters that iPhones turn into colour emoji out of the app", () => {
    const banned = /[▶◀⏸⏯⏹⏭⏮⏺❚Ⅱ❤✔✖⭐]/;
    const offenders = files(resolve(process.cwd(), "app")).filter((f) => banned.test(readFileSync(f, "utf8")));
    expect(offenders).toEqual([]);
  });

  it("pins the hearts and outward arrows to plain text", () => {
    const loose = /[♥↗](?!︎|\\uFE0E)/;
    const ui = files(resolve(process.cwd(), "app/components")).filter((f) => loose.test(readFileSync(f, "utf8")));
    expect(ui).toEqual([]);
  });
});
