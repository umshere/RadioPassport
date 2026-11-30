import { readFileSync } from "node:fs";
import { resolve } from "node:path";
import { createElement } from "react";
import { renderToStaticMarkup } from "react-dom/server";
import { describe, expect, it } from "vitest";
import { AtlasOverlay } from "~/components/radio-passport/Overlays";
import { VOICE } from "~/components/keeper/keeperVoice";
import { HALL_SPREAD_QUERY } from "~/utils/hallSpread";

const homeCss = () => readFileSync(resolve(__dirname, "../..", "app/styles/14-home.css"), "utf8");
const atlasBlock = () => {
  const css = homeCss();
  const start = css.indexOf("/* ---- The Atlas as a Book Spread");
  return css.slice(css.indexOf(`@media ${HALL_SPREAD_QUERY} {`, start));
};

const countries = [
  { name: "Germany", iso_3166_1: "DE", stationcount: 5665 },
  { name: "France", iso_3166_1: "FR", stationcount: 2840 },
] as never[];

describe("Atlas sheets above the Hall", () => {
  it("start under the site bar and are opaque, so nothing ghosts through", () => {
    const css = homeCss();
    expect(css).toMatch(/\.rp-overlay \{ top: calc\(52px \+ env\(safe-area-inset-top, 0px\)\); background: var\(--ew-ink\); \}/);
    expect(css).toMatch(/\.rp-overlay \.ew-atlas-tabs \{ background: var\(--ew-ink\); \}/);
  });
});

describe("Atlas as a Book Spread", () => {
  it("uses the Hall's spread query and scrolls each page on its own, as flex columns", () => {
    const block = atlasBlock();
    expect(block.length).toBeGreaterThan(0);
    expect(block).toMatch(/\.ew-atlas-page \{ display: flex; flex-direction: column; min-width: 0; min-height: 0; overflow-x: hidden; overflow-y: auto;/);
    expect(block).toMatch(/\.rp-overlay\.ew-atlas-spread \{ overflow: hidden;/);
    expect(block).toMatch(/\.ew-atlas-page-left \{[^}]*border-right: 1px solid var\(--ew-rule\)/);
    expect(block).not.toMatch(/\.ew-atlas-page[^{]*\{[^}]*display: grid/);
  });

  it("renders the Atlas as the left page with the chosen country marked", () => {
    const html = renderToStaticMarkup(
      createElement(AtlasOverlay, {
        page: true,
        countries,
        stations: [],
        query: "",
        setQuery: () => {},
        close: () => {},
        openCountry: () => {},
        selectedCountry: "France",
      }),
    );
    expect(html).toContain('class="ew-atlas-page ew-atlas-page-left"');
    expect(html).toContain(`aria-label="${VOICE.atlasSpreadLeft}"`);
    expect(html).not.toContain('role="dialog"');
    expect(html).toMatch(/class="rp-country is-selected"[^>]*aria-current="true"|aria-current="true"[^>]*class="rp-country is-selected"/);
  });

  it("keeps the Atlas a sheet of its own on phones", () => {
    const html = renderToStaticMarkup(
      createElement(AtlasOverlay, {
        countries,
        stations: [],
        query: "",
        setQuery: () => {},
        close: () => {},
        openCountry: () => {},
      }),
    );
    expect(html).toContain('role="dialog"');
    expect(html).not.toContain("ew-atlas-page");
  });
});
