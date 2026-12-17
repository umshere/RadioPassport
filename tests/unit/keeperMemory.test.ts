import { describe, expect, it } from "vitest";
import { buildKeeperFacts } from "~/components/keeper/keeperFacts";
import {
  describeMemory,
  DETOUR_WINDOW_MS,
  type KeeperMemory,
} from "~/components/keeper/keeperMemory";
import { localMurmur } from "~/components/keeper/keeperMurmur";
import { boostByTrail } from "~/components/keeper/keeperSimilarClient";
import { EMPTY_ROOM } from "~/state/roomStore";
import type { Station } from "~/types/radio";

function st(uuid: string, overrides: Partial<Station> = {}): Station {
  return {
    uuid,
    name: `Station ${uuid}`,
    url: `https://example.com/${uuid}.mp3`,
    streamUrl: null,
    favicon: "",
    country: "India",
    countryCode: "IN",
    state: null,
    city: "Kochi",
    longitude: 76.26,
    language: "malayalam",
    tags: "film,melody",
    tagList: ["film", "melody"],
    bitrate: 128,
    codec: "MP3",
    ...overrides,
  };
}

const NOW = Date.UTC(2026, 11, 17, 12, 0, 0);
const DAY = 86_400_000;

describe("describeMemory", () => {
  it("returns first-visit defaults for empty memory", () => {
    const empty: KeeperMemory = { recentTracks: [], visits: [] };
    const ctx = describeMemory(empty, { stationId: "a", place: "Kochi", country: "India", language: "malayalam" }, NOW);
    expect(ctx).toEqual({
      stationVisits: 1,
      placeVisits: 1,
      daysSinceLast: null,
      previousStop: null,
      recentArtists: [],
    });
  });

  it("counts repeat visits to the same station and place and computes daysSinceLast", () => {
    const memory: KeeperMemory = {
      recentTracks: [],
      visits: [
        { stationId: "a", stationName: "Mango", place: "Kochi", country: "India", language: "malayalam", at: NOW - 5 * DAY, count: 2 },
        { stationId: "b", stationName: "Club", place: "Kochi", country: "India", language: "malayalam", at: NOW - 3 * DAY, count: 1 },
      ],
    };
    const ctx = describeMemory(memory, { stationId: "a", place: "Kochi", country: "India", language: "malayalam" }, NOW);
    expect(ctx.stationVisits).toBe(3);
    expect(ctx.placeVisits).toBe(4);
    expect(ctx.daysSinceLast).toBe(3);
    expect(ctx.previousStop).toBeNull();
  });

  it("captures previousStop only within the detour window", () => {
    const recent: KeeperMemory = {
      recentTracks: [],
      visits: [
        { stationId: "lisbon", stationName: "Amalia", place: "Lisbon", country: "Portugal", language: "portuguese", at: NOW - 15 * 60_000, count: 1 },
      ],
    };
    const ctx = describeMemory(recent, { stationId: "kochi", place: "Kochi", country: "India", language: "malayalam" }, NOW);
    expect(ctx.previousStop).toEqual({
      stationName: "Amalia",
      place: "Lisbon",
      country: "Portugal",
      language: "portuguese",
    });

    const stale: KeeperMemory = {
      recentTracks: [],
      visits: [
        { stationId: "lisbon", stationName: "Amalia", place: "Lisbon", country: "Portugal", language: "portuguese", at: NOW - DETOUR_WINDOW_MS - 1000, count: 1 },
      ],
    };
    expect(describeMemory(stale, { stationId: "kochi", place: "Kochi" }, NOW).previousStop).toBeNull();
  });

  it("returns up to 3 distinct recent artists excluding the current artist", () => {
    const memory: KeeperMemory = {
      visits: [],
      recentTracks: [
        { stationId: "a", stationName: "A", artist: "Artist 1", title: "T1", raw: "Artist 1 - T1", at: 1 },
        { stationId: "a", stationName: "A", artist: "Artist 2", title: "T2", raw: "Artist 2 - T2", at: 2 },
        { stationId: "a", stationName: "A", artist: "artist 2", title: "T3", raw: "artist 2 - T3", at: 3 },
        { stationId: "a", stationName: "A", artist: "Artist 3", title: "T4", raw: "Artist 3 - T4", at: 4 },
        { stationId: "a", stationName: "A", artist: "Artist 4", title: "T5", raw: "Artist 4 - T5", at: 5 },
      ],
    };
    const ctx = describeMemory(memory, { stationId: "a", artist: "Artist 4" }, NOW);
    expect(ctx.recentArtists).toEqual(["Artist 3", "artist 2", "Artist 1"]);
  });
});

describe("localMurmur arrive with memory", () => {
  const kochi = st("kochi");
  const facts = buildKeeperFacts(kochi, { signal: { status: "empty", track: null, message: null }, dossier: EMPTY_ROOM.dossier }, new Date(NOW));

  it("keeps standard arrive line when no memory is passed or first visit", () => {
    expect(localMurmur({ type: "local", id: "arrive" }, facts, { listenerHour: 14, minutesHere: 0 })).toBe(
      "Landed in Kochi. Papers in order.",
    );
  });

  it("greets repeat visitors warmly and notes late-night or multi-day returns", () => {
    expect(
      localMurmur({ type: "local", id: "arrive" }, facts, {
        listenerHour: 14,
        minutesHere: 0,
        memory: { stationVisits: 2, placeVisits: 2, daysSinceLast: null, previousStop: null, recentArtists: [] },
      }),
    ).toBe("Back in Kochi. I kept your seat warm.");

    expect(
      localMurmur({ type: "local", id: "arrive" }, facts, {
        listenerHour: 14,
        minutesHere: 0,
        memory: { stationVisits: 4, placeVisits: 4, daysSinceLast: null, previousStop: null, recentArtists: [] },
      }),
    ).toBe("Back in Kochi — stop number 4. Some habits are worth keeping.");

    expect(
      localMurmur({ type: "local", id: "arrive" }, facts, {
        listenerHour: 1,
        minutesHere: 0,
        memory: { stationVisits: 2, placeVisits: 2, daysSinceLast: 5, previousStop: null, recentArtists: [] },
      }),
    ).toBe("Late-night Kochi again. The desk lamp was already on for you.");

    expect(
      localMurmur({ type: "local", id: "arrive" }, facts, {
        listenerHour: 14,
        minutesHere: 0,
        memory: { stationVisits: 2, placeVisits: 2, daysSinceLast: 4, previousStop: null, recentArtists: [] },
      }),
    ).toBe("Back in Kochi after 4 days. It kept the dial warm without you.");
  });

  it("notices cross-country or cross-language detours on first visit", () => {
    expect(
      localMurmur({ type: "local", id: "arrive" }, facts, {
        listenerHour: 14,
        minutesHere: 0,
        memory: {
          stationVisits: 1,
          placeVisits: 1,
          daysSinceLast: null,
          previousStop: { stationName: "Amalia", place: "Lisbon", country: "Portugal", language: "portuguese" },
          recentArtists: [],
        },
      }),
    ).toBe("From Lisbon straight to Kochi. I respect the detour.");
  });
});

describe("boostByTrail", () => {
  const current = st("a");
  const b = st("b");
  const c = st("c");
  const d = st("d");
  const dead = st("dead", { lastCheckOk: false });

  it("promotes followed trail stations to the front without duplicates and skips dead ones", () => {
    const base = { reason: "language" as const, label: "More in Malayalam", stations: [b, c] };
    const out = boostByTrail(base, current, [b, c, d, dead], ["dead", "d", "b"], 3);
    expect(out?.stations.map((s) => s.uuid)).toEqual(["d", "b", "c"]);
    expect(out?.label).toBe("More in Malayalam");
  });

  it("builds a trail result when no base similar list exists", () => {
    const out = boostByTrail(null, current, [b, c], ["c"], 3);
    expect(out?.stations.map((s) => s.uuid)).toEqual(["c"]);
    expect(out?.label).toBe("Where listeners went next");
  });
});
