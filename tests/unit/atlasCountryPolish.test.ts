import { describe, expect, it } from "vitest";
import { stationTelemetry } from "~/components/radio-passport/StationRow";
import { groupCountryStations } from "~/components/radio-passport/countryData";
import type { Station } from "~/types/radio";

function makeStation(overrides: Partial<Station> & { uuid: string; name: string }): Station {
  return {
    url: `https://example.com/${overrides.uuid}.mp3`,
    streamUrl: `https://example.com/${overrides.uuid}.mp3`,
    favicon: "",
    country: "India",
    countryCode: "IN",
    state: "Maharashtra",
    city: "Mumbai",
    language: "hindi",
    tags: "bollywood",
    tagList: ["bollywood"],
    bitrate: 128,
    codec: "MP3",
    ...overrides,
  };
}

describe("stationTelemetry", () => {
  it("formats known bitrate and codec and suppresses UNKNOWN", () => {
    expect(stationTelemetry(makeStation({ uuid: "1", name: "A", bitrate: 128, codec: "mp3" }))).toBe("128K MP3");
    expect(stationTelemetry(makeStation({ uuid: "2", name: "B", bitrate: 128, codec: "UNKNOWN" }))).toBe("128K");
    expect(stationTelemetry(makeStation({ uuid: "3", name: "C", bitrate: 128, codec: "" }))).toBe("128K");
    expect(stationTelemetry(makeStation({ uuid: "4", name: "D", bitrate: 0, codec: "aac" }))).toBe("AAC");
    expect(stationTelemetry(makeStation({ uuid: "5", name: "E", bitrate: 0, codec: "UNKNOWN" }))).toBe("LIVE");
    expect(stationTelemetry(makeStation({ uuid: "6", name: "F", bitrate: 0, codec: "" }))).toBe("LIVE");
  });
});

describe("groupCountryStations", () => {
  it("builds a cross-country TOP PICKS section preferring known signal and max 2 per place", () => {
    const stations: Station[] = [
      makeStation({ uuid: "u1", name: "Akashvani One", city: "", state: "Jammu and Kashmir", bitrate: 0, codec: "UNKNOWN" }),
      makeStation({ uuid: "u2", name: "Akashvani Two", city: "", state: "Jammu and Kashmir", bitrate: 0, codec: "UNKNOWN" }),
      makeStation({ uuid: "m1", name: "Radio Mirchi", city: "Mumbai", state: "Maharashtra", bitrate: 128, codec: "MP3" }),
      makeStation({ uuid: "m2", name: "Radio City", city: "Mumbai", state: "Maharashtra", bitrate: 128, codec: "MP3" }),
      makeStation({ uuid: "m3", name: "Mumbai Extra", city: "Mumbai", state: "Maharashtra", bitrate: 128, codec: "MP3" }),
      makeStation({ uuid: "k1", name: "Club FM", city: "Kochi", state: "Kerala", bitrate: 96, codec: "AAC" }),
      makeStation({ uuid: "c1", name: "Radio Hello", city: "Chennai", state: "Tamil Nadu", bitrate: 128, codec: "MP3" }),
      makeStation({ uuid: "d1", name: "Delhi Beat", city: "Delhi", state: "Delhi", bitrate: 128, codec: "MP3" }),
      makeStation({ uuid: "f1", name: "Air Telugu", city: "", state: "", bitrate: 64, codec: "MP3" }),
      // Duplicate broadcaster should be skipped in TOP PICKS.
      makeStation({ uuid: "m1-dup", name: "Radio Mirchi 98.3 FM", city: "Delhi", state: "Delhi", bitrate: 128, codec: "MP3" }),
    ];

    const groups = groupCountryStations(stations, { showTopPicks: true, maxGroups: 16, maxPerGroup: 8 });
    expect(groups[0]?.key).toBe("__top_picks__");
    expect(groups[0]?.label).toBe("TOP PICKS");
    expect(groups[0]?.stations.map((s) => s.uuid)).toEqual(["m1", "m2", "k1", "c1", "d1"]);

    // None of the TOP PICKS stations repeat in the place groups below.
    const topIds = new Set(groups[0]!.stations.map((s) => s.uuid));
    for (const group of groups.slice(1)) {
      expect(group.label).not.toContain("TOP PICKS");
      for (const st of group.stations) {
        expect(topIds.has(st.uuid)).toBe(false);
      }
    }

    // Bare country fallback ("INDIA") sorts after named cities/states.
    expect(groups[groups.length - 1]?.label).toBe("INDIA");
  });

  it("skips TOP PICKS when showTopPicks is false", () => {
    const stations: Station[] = [
      makeStation({ uuid: "m1", name: "Radio Mirchi", city: "Mumbai", bitrate: 128, codec: "MP3" }),
      makeStation({ uuid: "k1", name: "Club FM", city: "Kochi", bitrate: 96, codec: "AAC" }),
    ];
    const groups = groupCountryStations(stations, { showTopPicks: false, maxGroups: 16, maxPerGroup: 8 });
    expect(groups.some((g) => g.isTopPicks)).toBe(false);
    expect(groups.map((g) => g.label)).toEqual(["MUMBAI", "KOCHI"]);
  });
});
