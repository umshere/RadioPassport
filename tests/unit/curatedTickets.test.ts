import { existsSync, readFileSync } from "node:fs";
import { describe, expect, it } from "vitest";
import { isStationUuid, lookupStation } from "~/services/station/lookup.server";
import { ticketFields } from "~/components/share/ticketModel";

const KOTLIN = "android/app/src/main/kotlin/com/elsewheremusic/app/data/CuratedStations.kt";
const androidIds = existsSync(KOTLIN)
  ? [...readFileSync(KOTLIN, "utf8").matchAll(/uuid = "(ew-curated-[^"]+)"/g)].map((m) => m[1]!)
  : [];

describe("curated station tickets", () => {
  it("accepts curated ids and still rejects junk", () => {
    expect(isStationUuid("ew-curated-kexp-seattle")).toBe(true);
    expect(isStationUuid("ew-curated-../etc")).toBe(false);
    expect(isStationUuid("ew-curated-")).toBe(false);
    expect(isStationUuid("not-a-uuid")).toBe(false);
  });

  it.skipIf(androidIds.length === 0)("resolves every Android curated station without the directory (run scripts/gen-curated-stations.py if this fails)", async () => {
    expect(androidIds.length).toBeGreaterThan(20);
    for (const id of androidIds) {
      const station = await lookupStation(id);
      expect(station?.uuid, id).toBe(id);
      expect(station?.name, id).toBeTruthy();
    }
  });

  it("prints a ticket from a curated station", async () => {
    const station = await lookupStation("ew-curated-kexp-seattle");
    expect(station).not.toBeNull();
    expect(ticketFields(station!)).toBeTruthy();
  });

  it("returns null for an unknown curated id", async () => {
    expect(await lookupStation("ew-curated-nowhere-at-all")).toBeNull();
  });
});
