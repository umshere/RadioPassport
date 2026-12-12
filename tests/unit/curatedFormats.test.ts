import { describe, expect, it } from "vitest";
import { CURATED_FORMATS } from "~/data/curatedFormats";
import { CURATED_STATIONS } from "~/utils/curatedStations";
import { handleKeeperJourney } from "~/services/keeper/journey.server";

describe("hand-picked station formats", () => {
  it("labels every hand-picked station and nothing else", () => {
    expect(Object.keys(CURATED_FORMATS).sort()).toEqual(CURATED_STATIONS.map((s) => s.uuid).sort());
  });

  it("finds another Kochi music station from Radio Mango", async () => {
    const response = await handleKeeperJourney(
      new Request("http://localhost/api/keeper/journey", {
        method: "POST",
        headers: { "content-type": "application/json", "x-forwarded-for": "203.0.113.50" },
        body: JSON.stringify({ v: 1, originId: "ew-curated-radio-mango", choice: "city_music" }),
      }),
      { env: { KEEPER_JOURNEY_ENABLED: "true" } as unknown as NodeJS.ProcessEnv },
    );
    expect(await response.json()).toMatchObject({ status: "proposal", targetId: "ew-curated-radio-kochi" });
  });
});
