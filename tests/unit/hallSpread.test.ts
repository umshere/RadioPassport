import { readFileSync } from "node:fs";
import { resolve } from "node:path";
import { createElement } from "react";
import { renderToStaticMarkup } from "react-dom/server";
import { describe, expect, it } from "vitest";
import { HomeGates } from "~/components/home/HomeGates";
import { VOICE } from "~/components/keeper/keeperVoice";
import { HALL_SPREAD_QUERY, hallScrollerFor, scrollTopToShow } from "~/utils/hallSpread";

const read = (path: string) => readFileSync(resolve(__dirname, "../..", path), "utf8");
const homeCss = () => read("app/styles/14-home.css");

/** A stand-in element with a fixed box and scroll offset. */
function box(top: number, scrollTop = 0, kids: object[] = []) {
  return {
    scrollTop,
    getBoundingClientRect: () => ({ top }),
    contains: (node: unknown) => kids.includes(node as object),
  } as unknown as HTMLElement;
}

describe("Book Spread: the Hall opened on an unfolded display", () => {
  it("uses one query in code and in the stylesheet", () => {
    expect(homeCss()).toContain(`@media ${HALL_SPREAD_QUERY} {`);
    expect(HALL_SPREAD_QUERY).toContain("(min-width: 700px) and (max-width: 1099px) and (min-height: 480px)");
    expect(HALL_SPREAD_QUERY).toContain("(min-width: 1100px) and (max-width: 1399px) and (min-height: 480px) and (pointer: coarse)");
    expect(HALL_SPREAD_QUERY).toContain("(horizontal-viewport-segments: 2)");
  });

  it("gives each page its own vertical scroll as a flex column, never a grid (iOS WebKit)", () => {
    const css = homeCss();
    const block = css.slice(css.indexOf(`@media ${HALL_SPREAD_QUERY} {`));
    expect(block).toMatch(/\.ew-home \.ew-home-landing,\s*\.ew-home \.ew-home-main \{ display: flex; flex-direction: column; min-width: 0; min-height: 0; overflow-x: hidden; overflow-y: auto;/);
    expect(block).toMatch(/\.ew-home \{[^}]*overflow: hidden;/);
    expect(block).toMatch(/\.ew-home-landing \{[^}]*border-right: 1px solid var\(--ew-rule\)/);
    expect(block).toMatch(/calc\(var\(--home-floor, 0px\) \+ 24px\)/);
    expect(block.slice(0, block.indexOf("@media (horizontal-viewport-segments: 2)"))).not.toMatch(/display: grid/);
  });

  it("keeps the gates in reach on the left page and the Keeper in the sky", () => {
    const css = homeCss();
    expect(css).toMatch(/\.ew-home \.ew-home-landing \.ew-gates \{ position: sticky; top: 0;/);
    expect(css).toContain(".ew-home .ew-home-sky .ew-sky-ground { display: flex; }");
    expect(read("app/components/keeper/KeeperRoam.tsx")).toContain("setWide(query.matches && !spread.matches)");
  });

  it("follows a real hinge where the browser reports two segments", () => {
    const css = homeCss();
    expect(css).toContain("env(viewport-segment-width 0 0, 50%)");
    expect(css).toContain("calc(env(viewport-segment-left 1 0, 0px) - env(viewport-segment-right 0 0, 0px))");
  });

  it("changes layout only: the same components stay mounted, so the stream plays on", () => {
    const page = read("app/pages/HomeRedesign.tsx");
    const uses = page.split("\n").filter((line) => /\bspread \?/.test(line));
    expect(uses.length).toBe(6);
    for (const line of uses) expect(line).toMatch(/^\s*(role|aria-label|tabIndex)=\{spread \?/);
    expect(page).toContain("aria-label={spread ? VOICE.hallSpreadLeft : undefined}");
    expect(page).toContain("aria-label={spread ? VOICE.hallSpreadRight : undefined}");
    expect(page).not.toMatch(/stop\(\)/);
  });

  it("scrolls the departures page, not the tuning page, to bring the board into view", () => {
    const board = {};
    const page = box(0);
    const left = box(56);
    const right = box(56, 0, [board]);
    expect(hallScrollerFor(board as Element, true, { page, left, right })).toBe(right);
    expect(hallScrollerFor(board as Element, false, { page, left, right })).toBe(page);
    const target = box(400);
    expect(scrollTopToShow(box(56, 120), target, 56)).toBe(120 + 400 - 56 - 8);
    expect(scrollTopToShow(box(56, 0), box(10), 56)).toBe(0);
  });

  it("keeps each page's offset for the way back from the Desk", () => {
    const ret = read("app/utils/hallReturn.ts");
    expect(ret).toContain("leftScrollTop: left?.scrollTop ?? 0");
    expect(ret).toContain("rightScrollTop: right?.scrollTop ?? 0");
    const page = read("app/pages/HomeRedesign.tsx");
    expect(page).toContain("leftRef.current.scrollTop = saved.leftScrollTop ?? 0");
    expect(page).toContain("rightRef.current.scrollTop = saved.rightScrollTop ?? 0");
  });

  it("keeps the reader's place across a fold or an unfold", () => {
    const hook = read("app/hooks/home/useHallSpread.ts");
    expect(hook).toContain('root.addEventListener("scroll", onScroll, { capture: true, passive: true })');
    expect(hook).toContain("const kept = anchor.current;");
    expect(hook).toContain("left.current.scrollTop = keptLeft");
  });
});

describe("Search in the spread: focus stays in the field", () => {
  it("offers a way to move focus to the results, and only when there are some", () => {
    const render = (results: { count: number; onShow: () => void } | null) =>
      renderToStaticMarkup(createElement(HomeGates, { hour: null, onHourTap: () => {}, onAtlas: () => {}, results }));
    expect(render({ count: 9, onShow: () => {} })).toContain(VOICE.homeShowResults(9));
    expect(render({ count: 0, onShow: () => {} })).not.toContain("ew-gates-results");
    expect(render(null)).not.toContain("ew-gates-results");
    expect(VOICE.homeShowResults(1)).toBe("Show 1 result");
    expect(read("app/components/home/HomeDepartures.tsx")).toContain('id="ew-home-board-title" className="ew-home-board-title" tabIndex={-1}');
  });
});

describe("Compact hour rail in the gates", () => {
  it("puts the four hours on one fine line with a small marker in each hour's ember", () => {
    const css = homeCss();
    expect(css).toMatch(/\.ew-gates \.ew-hours::after \{[^}]*height: 1px; background: var\(--ew-foil-line\)/);
    expect(css).toMatch(/\.ew-gates \.ew-hour::before \{[^}]*width: 7px; height: 7px; border: 1px solid var\(--stop-hue\)/);
    for (const hour of ["dawn", "midday", "dusk", "night"])
      expect(css).toContain(`.ew-gates .ew-hour[data-hour="${hour}"] { --stop-hue: var(--ew-hour-${hour}); }`);
    expect(css).toMatch(/\.ew-gates \.ew-hour \{[^}]*min-height: 48px/);
    expect(css).toContain(".ew-gates .ew-hour.on::before { width: 9px; height: 9px;");
  });

  it("keeps the labels and the listener's dotted hour, and drops the boxed stops", () => {
    const css = homeCss();
    expect(css).toContain(".ew-gates .ew-hours-cursor, .ew-gates .ew-hour-icon, .ew-gates .ew-hour-dot { display: none; }");
    expect(css).not.toMatch(/\.ew-gates \.ew-hour \{[^}]*border-right: 1px/);
    expect(read("app/styles/08-home-board.css")).toContain(".ew-hour[data-home] .ew-hour-label { text-decoration: underline dotted;");
  });
});
