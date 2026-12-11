import { describe, expect, it } from "vitest";
import vocabulary from "~/data/vocabulary.json";
import { GENRES, GENRE_FAMILIES } from "~/components/genre/genrePage";

describe("shared vocabulary", () => {
  it("keeps the family type in step with the JSON", () => {
    expect(vocabulary.sounds.map((s) => s.family)).toEqual([...GENRE_FAMILIES].sort((a, b) =>
      vocabulary.sounds.findIndex((s) => s.family === a) - vocabulary.sounds.findIndex((s) => s.family === b)));
    expect(GENRES).toHaveLength(vocabulary.sounds.length);
  });

  it("covers the whole day with no gaps or overlaps", () => {
    const covered = Array.from({ length: 24 }, (_, hour) => vocabulary.hours.filter(({ start, end }) =>
      start < end ? hour >= start && hour < end : hour >= start || hour < end).length);
    expect(covered).toEqual(Array(24).fill(1));
  });
});
