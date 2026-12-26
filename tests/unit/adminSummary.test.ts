import { describe, expect, it } from "vitest";
import { buildSummary, dayLabel } from "~/utils/adminSummary";

const days = (visits: number[], start = "2026-11-27") =>
  visits.map((n, i) => {
    const d = new Date(`${start}T00:00:00Z`);
    d.setUTCDate(d.getUTCDate() + i);
    return { day: d.toISOString().slice(0, 10), counts: n ? { visit: n, stamp: Math.round(n / 3) } : {} };
  });

describe("/admin plain-English summary", () => {
  it("compares this week with last and names the best day once", () => {
    const month = days([20, 25, 30, 18, 22, 21, 30, 24, 437, 40, 35, 30, 28, 33, 26, 31, 29, 27, 30, 25, 28, 40, 42, 38, 45, 41, 39, 44, 40, 36]);
    const summary = buildSummary({
      rangeDays: 30,
      rangeLabel: "30 days",
      days: month,
      lastTwoWeeks: month.slice(-14),
      countries: [
        { name: "United States", n: 745 },
        { name: "India", n: 588 },
        { name: "Germany", n: 40 },
      ],
      referrers: [],
    });
    expect(summary.headline).toBe("283 visits in the last 7 days, up 28% from 221 the week before.");
    expect(summary.rangeTitle).toBe("Last 30 days");
    expect(summary.facts.map((f) => f.label)).toEqual(["Visits", "Where", "Best day", "Stayed to listen"]);
    expect(summary.facts[1]!.text).toBe("3 countries. Most from United States (54%) and India (43%).");
    expect(summary.facts[2]!.text).toBe(`${dayLabel(month[8]!.day)}, with 437 visits.`);
    expect(summary.suggests).toHaveLength(2);
    expect(summary.suggests[0]).toMatch(/times a normal day/);
    expect(summary.suggests.join(" ")).not.toMatch(/437/);
  });

  it("says which visits a source share is out of when few have a source", () => {
    const week = days([100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100]);
    const summary = buildSummary({
      rangeDays: 7,
      rangeLabel: "7 days",
      days: week.slice(-7),
      lastTwoWeeks: week,
      countries: [],
      referrers: [
        { name: "Instagram", n: 220 },
        { name: "Google", n: 158 },
      ],
    });
    expect(summary.facts.find((f) => f.label === "Found us via")!.text).toBe(
      "Of the 378 visits with a known source: Instagram (58%) and Google (42%).",
    );
  });

  it("stays calm when there is nothing yet", () => {
    const empty = days(new Array(14).fill(0));
    const summary = buildSummary({ rangeDays: 7, rangeLabel: "7 days", days: empty.slice(-7), lastTwoWeeks: empty, countries: [], referrers: [] });
    expect(summary.headline).toBe("No visits in the last 7 days.");
    expect(summary.rangeTitle).toBeNull();
    expect(summary.facts).toEqual([]);
    expect(summary.suggests[0]).toMatch(/Too few visits/);
  });

  it("formats stored UTC days as short dates", () => {
    expect(dayLabel("2026-12-06")).toBe("Sun, Dec 6");
  });
});
