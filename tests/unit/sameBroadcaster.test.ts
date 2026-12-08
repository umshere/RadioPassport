import { describe, expect, it } from "vitest";
import type { Station } from "~/types/radio";
import { nearbyStations, sameBroadcaster } from "~/utils/stationRanking";

const station = (uuid: string, name: string, extra: Partial<Station> = {}) =>
  ({
    uuid,
    name,
    url: `https://example.com/${uuid}`,
    streamUrl: `https://example.com/${uuid}`,
    country: "United States",
    countryCode: "US",
    city: null,
    state: "Washington",
    latitude: 47.62,
    longitude: -122.35,
    ...extra,
  }) as Station;

const kexp = station("a", "KEXP 90.3 FM", { city: "Seattle" });

describe("sameBroadcaster", () => {
  it("sees through dial position, codec and trailing place", () => {
    for (const name of ["KEXP", "KEXP 90.3 FM Seattle, WA", "KEXP (128k MP3)"]) {
      expect(sameBroadcaster(kexp, station("b", name))).toBe(true);
    }
  });

  it("keeps sister channels and far-away namesakes", () => {
    expect(
      sameBroadcaster(station("c", "Classical King FM"), station("d", "Classical King FM - Evergreen Channel"))
    ).toBe(false);
    expect(sameBroadcaster(kexp, station("e", "KEXP", { latitude: 29.7, longitude: -95.3 }))).toBe(false);
  });

  it("leaves the current station and repeats off the nearby shelf", () => {
    const pool = [station("b", "KEXP"), station("c", "Classical KING FM"), station("d", "Classical King FM 98.1")];
    expect(nearbyStations(kexp, pool).map((s) => s.name)).toHaveLength(1);
  });
});
