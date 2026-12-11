import { describe, expect, it } from "vitest";
import type { Station } from "~/types/radio";
import { findStations, parseFindInput } from "~/services/catalog/findStations.server";

const stations: Station[] = [
  { uuid: "a-uuid", name: "Morning Jazz", url: "https://stream.example/a", streamUrl: null, favicon: "", city: "Chicago", country: "United States", countryCode: "US", state: null, latitude: 41.88, longitude: -87.63, language: "English", tags: "jazz,smooth jazz", tagList: ["jazz", "smooth jazz"], bitrate: 128, codec: "MP3", lastCheckOk: true },
  { uuid: "b-uuid", name: "Old Jazz", url: "https://stream.example/b", streamUrl: null, favicon: "", city: "Paris", country: "France", countryCode: "FR", state: null, longitude: 2.35, language: "French", tags: "jazz", tagList: ["jazz"], bitrate: 128, codec: "MP3", lastCheckOk: false },
];

describe("station finder", () => {
  it("resolves sound aliases and validates optional filters", () => {
    expect(parseFindInput(new URLSearchParams("sound=blues&place=Chicago&hour=Lunch&limit=50"))).toEqual({ sound: "jazz", place: "Chicago", hour: "Midday", limit: 10 });
    expect(parseFindInput(new URLSearchParams("sound=unknown"))).toEqual({ error: "sound was not recognized" });
    expect(parseFindInput(new URLSearchParams("sound=jazz&hour=tomorrow"))).toEqual({ error: "hour was not recognized" });
  });

  it("returns only live matching stations in the public response shape", () => {
    const input = parseFindInput(new URLSearchParams("sound=jazz&place=chicago&limit=1"));
    if ("error" in input) throw new Error(input.error);
    expect(findStations(stations, input, new Date("2026-12-10T18:00:00Z"))).toEqual([{
      name: "Morning Jazz", city: "Chicago", country: "United States", sound: "Jazz and blues", localTime: "12:00", url: "https://elsewheremusic.com/t/a-uuid",
    }]);
  });
});
