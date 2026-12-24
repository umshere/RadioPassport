import { describe, expect, it } from "vitest";
import { readAppCss } from "./appCss";

const CLAMPED_SELECTORS = [
  ".ew-room-qr-station",
  ".ew-tune-name",
  ".ew-onair-recommendation-name",
  ".ew-onair-station",
  ".ew-card-name",
  ".ew-card-place",
  ".ew-home-stamp-station",
];

function rulesBody(css: string, selector: string): string {
  const plain = css.replace(/\/\*[\s\S]*?\*\//g, "");
  const out: string[] = [];
  for (const match of plain.matchAll(/([^{}]+)\{([^{}]*)\}/g)) {
    const selectors = (match[1] ?? "").split(",").map((s) => s.trim());
    if (selectors.includes(selector)) out.push(match[2] ?? "");
  }
  return out.join(" ");
}

describe("card & popover station-name clamping", () => {
  it("bounds every variable station-name surface with line-clamp or ellipsis", () => {
    const css = readAppCss();
    for (const selector of CLAMPED_SELECTORS) {
      const body = rulesBody(css, selector);
      expect(body, `${selector} should be clamped or ellipsized`).toMatch(
        /-webkit-line-clamp|text-overflow:\s*ellipsis/,
      );
    }
  });
});
