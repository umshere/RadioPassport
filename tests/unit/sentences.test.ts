import { describe, expect, it } from "vitest";
import { splitSentences } from "~/utils/sentences";
import { clampWords } from "~/services/keeper/keeper.server";

describe("splitSentences", () => {
  it("does not turn a state's largest city into the country's", () => {
    const text = "Seattle is the most populous city in the U.S. state of Washington. It is a port.";
    expect(splitSentences(text)[0]).toBe("Seattle is the most populous city in the U.S. state of Washington.");
  });

  it("keeps names and abbreviations whole", () => {
    expect(splitSentences("St. Louis lies near Mt. Pleasant. A. R. Rahman played the U.S. Open.")).toEqual([
      "St. Louis lies near Mt. Pleasant.",
      "A. R. Rahman played the U.S. Open.",
    ]);
  });

  it("still ends a sentence that closes on an initialism", () => {
    expect(splitSentences("He moved to the U.S. The band followed!")).toEqual([
      "He moved to the U.S.",
      "The band followed!",
    ]);
  });
});

describe("clampWords", () => {
  it("does not end a long answer on an abbreviation's period", () => {
    const long = "Seattle is the most populous city in the U.S. state of Washington and the largest in the Northwest.";
    expect(clampWords(long, 12)).toBe("Seattle is the most populous city in the U.S. state of Washington…");
  });
});
