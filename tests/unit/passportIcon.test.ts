import { readFileSync } from "node:fs";
import { describe, expect, it } from "vitest";
import { readAppCss } from "./appCss";

describe("header passport on phones", () => {
  it("carries a book icon and keeps the word for wider screens", () => {
    const bar = readFileSync("app/components/SiteBar.tsx", "utf8");
    expect(bar).toContain('className="ew-passport-glyph"');
    expect(bar).toContain('<span className="ew-passport-word">Passport</span>');
    expect(bar).toMatch(/aria-label=\{`Open passport \$\{String\(count\)\.padStart\(2, "0"\)\}/);
  });

  it("is a 44px square with the count in its corner at phone width", () => {
    const css = readAppCss();
    expect(css).toMatch(/\.ew-site-bar \.ew-passport-glyph \{ display: none; \}/);
    const phone = css.slice(css.lastIndexOf("@media (max-width: 560px) {\n  .ew-site-bar .rp-passport-button { position: relative"));
    expect(phone).toMatch(/\.rp-passport-button \{[^}]*width: 44px; height: 44px/);
    expect(phone).toMatch(/\.ew-passport-word \{ display: none; \}/);
    expect(phone).toMatch(/\.ew-passport-glyph \{ display: block/);
  });
});
