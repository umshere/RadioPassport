import { readFileSync } from "node:fs";
import { describe, expect, it } from "vitest";
import vocabulary from "~/data/vocabulary.json";
import { GENRES, GENRE_FAMILIES, TAG_SOUNDS, tagGenre } from "~/components/genre/genrePage";
import { renderVocabularyKotlin } from "../../scripts/vocabularyKotlin.mjs";

const kotlinPath = "android/app/src/main/kotlin/com/elsewheremusic/app/data";
const read = (file: string) => { try { return readFileSync(`${kotlinPath}/${file}`, "utf8"); } catch { return null; } };

describe("shared vocabulary", () => {
  it("keeps the family type in step with the JSON", () => {
    expect(new Set(vocabulary.sounds.map((s) => s.family))).toEqual(new Set(GENRE_FAMILIES));
    expect(GENRES).toHaveLength(vocabulary.sounds.length);
  });

  it("covers the whole day with no gaps or overlaps", () => {
    const covered = Array.from({ length: 24 }, (_, hour) => vocabulary.hours.filter(({ start, end }) =>
      start < end ? hour >= start && hour < end : hour >= start || hour < end).length);
    expect(covered).toEqual(Array(24).fill(1));
  });

  it("never files a sub-genre tag under a different sound than the classifier does", () => {
    const wrong = vocabulary.sounds.flatMap((sound) => Object.values(sound.subgenres).flat()
      .filter((tag) => { const hit = tagGenre(tag); return hit !== null && hit.family !== sound.family; })
      .map((tag) => `${tag} is in ${sound.family} but classifies as ${tagGenre(tag)?.family}`));
    expect(wrong).toEqual([]);
  });

  it("keeps the generated Android Vocabulary.kt up to date (run npm run generate:vocabulary)", () => {
    const committed = read("Vocabulary.kt");
    if (committed === null) return;
    expect(committed).toBe(renderVocabularyKotlin(vocabulary));
  });

  it("keeps Android's tag rules identical to the web's, in the same order", () => {
    const kotlin = read("ElsewhereModels.kt");
    if (!kotlin?.includes("TAG_SOUND_RULES")) return;
    const block = kotlin.slice(kotlin.indexOf("TAG_SOUND_RULES"), kotlin.indexOf("fun tagGenreSlug"));
    const android = [...block.matchAll(/"([a-z-]+)" to Regex\("(.*)"\)/g)]
      .map(([, slug, pattern]) => [slug, (pattern ?? "").replace(/\\\\/g, "\\")]);
    expect(android).toHaveLength(TAG_SOUNDS.length);
    const slugOf = new Map(GENRES.map((g) => [g.family, g.slug]));
    const web = TAG_SOUNDS.map(([family, regex]) => [slugOf.get(family), regex.source]);
    expect(android).toEqual(web);
  });
});
