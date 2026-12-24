import { createElement } from "react";
import { renderToStaticMarkup } from "react-dom/server";
import { describe, expect, it } from "vitest";
import { buildQrMatrix, TicketQr } from "~/components/share/TicketQr";

const SAMPLE_URL = "https://elsewheremusic.com/t/8a1b2c3d-1111-2222-3333-444455556666";

function expectFinderPattern(rows: boolean[][], top: number, left: number) {
  for (let r = 0; r < 7; r += 1) {
    const row = rows[top + r];
    expect(row, `missing row ${top + r}`).toBeDefined();
    for (let c = 0; c < 7; c += 1) {
      const value = row?.[left + c];
      const onOuterRing = r === 0 || r === 6 || c === 0 || c === 6;
      const inCenterSquare = r >= 2 && r <= 4 && c >= 2 && c <= 4;
      const expected = onOuterRing || inCenterSquare;
      expect(value, `finder module mismatch at (${top + r}, ${left + c})`).toBe(expected);
    }
  }
}

describe("buildQrMatrix", () => {
  it("returns null for empty or whitespace URLs", () => {
    expect(buildQrMatrix("")).toBeNull();
    expect(buildQrMatrix("   ")).toBeNull();
  });

  it("builds a square QR matrix with valid finder patterns", () => {
    const matrix = buildQrMatrix(SAMPLE_URL);
    expect(matrix).not.toBeNull();
    if (!matrix) return;

    expect(matrix.size).toBeGreaterThanOrEqual(21);
    expect(matrix.rows).toHaveLength(matrix.size);
    for (const row of matrix.rows) {
      expect(row).toHaveLength(matrix.size);
    }

    expectFinderPattern(matrix.rows, 0, 0);
    expectFinderPattern(matrix.rows, 0, matrix.size - 7);
    expectFinderPattern(matrix.rows, matrix.size - 7, 0);
  });
});

describe("TicketQr", () => {
  it("renders an accessible SVG using design tokens and no hex colors", () => {
    const html = renderToStaticMarkup(
      createElement(TicketQr, {
        url: SAMPLE_URL,
        stationName: "KEXP",
      }),
    );

    expect(html).toContain("<svg");
    expect(html).toContain('role="img"');
    expect(html).toContain("KEXP");
    expect(html).toContain("var(--ew-bone)");
    expect(html).toContain("var(--ew-ink)");
    expect(html).not.toMatch(/#[0-9a-fA-F]{3,8}/);
  });

  it("renders empty string for blank URLs", () => {
    expect(
      renderToStaticMarkup(
        createElement(TicketQr, {
          url: "   ",
          stationName: "KEXP",
        }),
      ),
    ).toBe("");
  });
});
