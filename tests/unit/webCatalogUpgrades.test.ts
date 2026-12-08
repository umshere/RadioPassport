import { describe, expect, it, vi } from "vitest";
import type { Station } from "~/types/radio";
import {
  CURATED_STATIONS,
  curatedStationsForCountry,
  curatedStationsForCountryAndLanguage,
  curatedStationsMatchingQuery,
} from "~/utils/curatedStations";
import { expandSearchTerms, fuzzyRankSearchResults } from "~/utils/searchAliases";
import {
  distanceKm,
  formatDistanceLabel,
  nearbyStations,
  normalizeStreamKey,
  rankAndMergeStations,
  regionChipsFromStations,
  stationMatchesRegion,
  stationQualityScore,
} from "~/utils/stationRanking";

vi.mock("~/utils/radioBrowser", () => ({
  rbFetchJson: vi.fn(async (path: string) => {
    if (String(path).includes("/json/countries")) {
      return [{ name: "India", iso_3166_1: "IN", stationcount: 736 }];
    }
    return [];
  }),
}));

vi.mock("~/services/radioBrowser/catalogSnapshot", () => ({
  fetchRadioBrowserCatalogSnapshot: vi.fn(async () => ({
    stations: [],
    fetchedAt: "2026-12-07T00:00:00.000Z",
    countries: [{ name: "India", iso_3166_1: "IN", stationcount: 736 }],
    languages: ["Malayalam", "English"],
    tags: [],
  })),
}));

import { loader as catalogLoader } from "~/routes/api.radio-catalog";
import { rbFetchJson } from "~/utils/radioBrowser";

function makeStation(overrides: Partial<Station> & Pick<Station, "uuid" | "name" | "url">): Station {
  return {
    streamUrl: overrides.streamUrl ?? overrides.url,
    favicon: "",
    country: "India",
    state: "Kerala",
    language: "Malayalam",
    tags: "",
    bitrate: 128,
    codec: "MP3",
    ...overrides,
  };
}

describe("curated regional catalog", () => {
  it("keeps live HTTPS streams and strict city-level coordinates", () => {
    expect(CURATED_STATIONS.length).toBeGreaterThanOrEqual(30);
    for (const station of CURATED_STATIONS) {
      expect(station.url.startsWith("https://")).toBe(true);
      expect(station.streamUrl?.startsWith("https://")).toBe(true);
      if (station.latitude != null || station.longitude != null) {
        expect(station.city).toBeTruthy();
      }
    }
    expect(curatedStationsForCountry("India").length).toBeGreaterThanOrEqual(24);
    expect(curatedStationsForCountryAndLanguage("India", "Malayalam").length).toBeGreaterThanOrEqual(18);
    expect(curatedStationsMatchingQuery(["trivandrum", "thiruvananthapuram"])[0]?.city).toBe(
      "Thiruvananthapuram"
    );
    expect(curatedStationsMatchingQuery(["kozhikode"]).some((s) => s.city === "Kozhikode")).toBe(true);
    expect(curatedStationsMatchingQuery(["thrissur"]).some((s) => s.city === "Thrissur")).toBe(true);
    expect(curatedStationsMatchingQuery(["thiruvalla"]).some((s) => s.city === "Thiruvalla")).toBe(true);
    expect(curatedStationsMatchingQuery(["manjeri"]).some((s) => s.city === "Manjeri")).toBe(true);
  });
});

describe("search aliases and fuzzy ranking", () => {
  it("expands Indian and global city/language variants cleanly", () => {
    expect(expandSearchTerms("Trivandrum")).toContain("thiruvananthapuram");
    expect(expandSearchTerms("Cochin")).toContain("kochi");
    expect(expandSearchTerms("malaylam")).toContain("malayalam");
    expect(expandSearchTerms("nyc")).toContain("new york");
  });

  it("ranks exact name matches ahead of state/country and pushes failed streams last", () => {
    const failedId = "bad-1";
    const pool = [
      makeStation({ uuid: "state-hit", name: "Daily News", state: "Thiruvananthapuram", url: "https://a.example/1" }),
      makeStation({ uuid: failedId, name: "Trivandrum Live", url: "https://a.example/2" }),
      makeStation({ uuid: "exact-hit", name: "Trivandrum", url: "https://a.example/3" }),
    ];
    const ranked = fuzzyRankSearchResults("Trivandrum", pool, new Set([failedId]));
    expect(ranked[0]?.uuid).toBe("exact-hit");
    expect(ranked[ranked.length - 1]?.uuid).toBe(failedId);
  });
});

describe("station ranking, region chips, and nearby stations", () => {
  it("normalizes stream URLs, keeps higher quality duplicate, and demotes failed UUIDs", () => {
    expect(normalizeStreamKey("https://radio.example.com:443/stream/?icy=1&nocache=9")).toBe(
      normalizeStreamKey("http://radio.example.com:80/stream")
    );
    const low = makeStation({ uuid: "dup-low", name: "Low", url: "http://stream.example.org:80/live/", bitrate: 64 });
    const high = makeStation({ uuid: "dup-high", name: "High", url: "https://stream.example.org/live?nocache=5", bitrate: 192 });
    const failed = makeStation({ uuid: "failed-one", name: "Failed", url: "https://broken.example.org/live" });

    expect(stationQualityScore(high)).toBeGreaterThan(stationQualityScore(low));
    const merged = rankAndMergeStations([[failed, low], [high]], new Set(["failed-one"]));
    expect(merged.map((s) => s.uuid)).toEqual(["dup-high", "failed-one"]);
  });

  it("extracts region chips and orders nearby stations by Haversine distance", () => {
    const tvm = CURATED_STATIONS.find((s) => s.city === "Thiruvananthapuram")!;
    const kochi = CURATED_STATIONS.find((s) => s.city === "Kochi")!;
    const mumbai = CURATED_STATIONS.find((s) => s.city === "Mumbai")!;

    const km = distanceKm(tvm.latitude!, tvm.longitude!, kochi.latitude!, kochi.longitude!);
    expect(km).toBeGreaterThan(150);
    expect(km).toBeLessThan(220);
    expect(formatDistanceLabel(3.2)).toBe("< 5 km");
    expect(formatDistanceLabel(km)).toBe(`${Math.round(km)} km`);

    const chips = regionChipsFromStations([tvm, kochi, mumbai]);
    expect(chips[0]).toEqual({ label: "Kerala", count: 2 });
    expect(stationMatchesRegion(kochi, "kerala")).toBe(true);

    const picks = nearbyStations(tvm, [kochi, mumbai], 6, new Set([mumbai.uuid]));
    expect(picks[0]?.city).toBe("Kochi");
    expect(picks.map((s) => s.uuid)).not.toContain(mumbai.uuid);
  });
});

describe("/api/radio-catalog alias expansion and curated fallback", () => {
  it("expands query aliases on mirror requests and includes curated regional stations", async () => {
    const req = new Request("https://elsewheremusic.com/api/radio-catalog?stations=250&q=trivandrum");
    const response = await catalogLoader({ request: req, params: {}, context: {} } as never);
    expect(response.status).toBe(200);
    const body = (await response.json()) as { stations: Station[] };
    const calledPaths = vi.mocked(rbFetchJson).mock.calls.map(([p]) => String(p));
    expect(calledPaths.some((p) => p.includes("thiruvananthapuram"))).toBe(true);
    expect(body.stations.some((s) => s.city === "Thiruvananthapuram")).toBe(true);
  });
});
