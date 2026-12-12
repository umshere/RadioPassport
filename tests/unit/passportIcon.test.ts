import { readFileSync } from "node:fs";
import { describe, expect, it } from "vitest";
import { readAppCss } from "./appCss";

describe("header passport", () => {
  it("is an IconButton with the book icon, the word and the count", () => {
    const bar = readFileSync("app/components/SiteBar.tsx", "utf8");
    expect(bar).toContain("<IconButton");
    expect(bar).toContain('label="Passport"');
    expect(bar).toContain("badge={String(count).padStart(2, \"0\")}");
    expect(bar).toMatch(/aria-label=\{`Open passport \$\{String\(count\)\.padStart\(2, "0"\)\}/);
  });

  it("is a 44px square with the count in its corner at phone width", () => {
    const css = readAppCss();
    expect(css).toMatch(/@media \(max-width: 699px\) \{\s*\.ew-iconbtn \{ width: 44px; height: 44px/);
    expect(css).toMatch(/\.ew-iconbtn-label \{ display: none; \}/);
    expect(css).toMatch(/\.ew-iconbtn-badge \{ position: absolute/);
  });
});
