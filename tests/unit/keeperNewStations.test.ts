import { describe, expect, it } from "vitest";
import { CURATED_FORMATS } from "~/data/curatedFormats";
import { matchJourney } from "~/services/keeper/journey/match";
import { toJourneyStation } from "~/services/keeper/journey/station";
import { ADDED_AFTER_ANDROID_1_6, CURATED_STATIONS } from "~/utils/curatedStations";

const catalog = CURATED_STATIONS.map(toJourneyStation);
const formats = Object.fromEntries(
  Object.entries(CURATED_FORMATS).map(([id, format]) => [id, { format, confidence: 1 }]),
);
const from = (id: string) => catalog.find((s) => s.id === `ew-curated-${id}`)!;

describe("stations added after Android 1.6.0", () => {
  it("never displaces a station the installed app can show", () => {
    for (const origin of catalog) {
      for (const choice of ["language_abroad", "city_music"] as const) {
        const older = catalog.filter((s) => !ADDED_AFTER_ANDROID_1_6.has(s.id) || s.id === origin.id);
        const ask = (list: typeof catalog) =>
          matchJourney({ origin, choice, language: undefined, catalog: list, formats: formats as never });
        const before = ask(older);
        if (before.status === "proposal") expect(ask(catalog)).toEqual(before);
      }
    }
  });

  it("fills a city that had no music station", () => {
    const answer = matchJourney({
      origin: from("akashvani-thrissur"), choice: "city_music", catalog, formats: formats as never,
    });
    expect(answer).toMatchObject({ status: "proposal", targetId: "ew-curated-aural-radio-kerala-thrissur" });
  });
});
