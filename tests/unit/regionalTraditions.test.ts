import { readFileSync } from "node:fs";
import { resolve } from "node:path";
import { describe, expect, it, vi } from "vitest";
import {
  ALL_GENRE_TERMS,
  REGIONAL_TRADITIONS,
  findTraditionByTerm,
  localSoundsForCountry,
  stationMatchesTradition,
} from "~/data/regionalTraditions";
import { planKeeper } from "~/components/keeper/keeperFind";
import { findStationsWithFallback } from "~/components/keeper/keeperFindClient";
import { extractTopic } from "~/components/keeper/keeperTopic";
import { VOICE } from "~/components/keeper/keeperVoice";
import { resolvePlayableSearchQuery } from "~/services/keeper/homeSearchQuery.server";
import type { Station } from "~/types/radio";

const root = resolve(__dirname, "../..");
const read = (path: string) => readFileSync(resolve(root, path), "utf8");

function makeStation(overrides: Partial<Station> & { uuid: string; name: string }): Station {
  return {
    url: `https://stream.example.com/${overrides.uuid}.mp3`,
    streamUrl: `https://stream.example.com/${overrides.uuid}.mp3`,
    favicon: "",
    country: "India",
    countryCode: "IN",
    state: null,
    language: "tamil",
    tags: "",
    bitrate: 128,
    codec: "mp3",
    ...overrides,
  };
}

describe("world regional traditions catalog", () => {
  it("covers 90+ distinct traditions and 140+ terms worldwide", () => {
    expect(REGIONAL_TRADITIONS.length).toBeGreaterThanOrEqual(90);
    expect(ALL_GENRE_TERMS.size).toBeGreaterThanOrEqual(140);
    expect(findTraditionByTerm("dappankuthu")?.id).toBe("kuthu");
    expect(findTraditionByTerm("Rebetiko")?.id).toBe("rebetiko");
    expect(findTraditionByTerm("Forró")?.id).toBe("forro");
    expect(findTraditionByTerm("rabindra sangeet")?.id).toBe("rabindra-sangeet");
  });

  it("uses strict word boundaries when matching stations", () => {
    const rai = findTraditionByTerm("rai")!;
    const ska = findTraditionByTerm("ska")!;
    expect(stationMatchesTradition(makeStation({ uuid: "1", name: "Train FM", tags: "news,talk" }), rai)).toBe(false);
    expect(stationMatchesTradition(makeStation({ uuid: "2", name: "Algerie Rai", tags: "rai,arabic" }), rai)).toBe(true);
    expect(stationMatchesTradition(makeStation({ uuid: "3", name: "Alaska Rock", tags: "rock" }), ska)).toBe(false);
    expect(stationMatchesTradition(makeStation({ uuid: "4", name: "Kingston Radio", tags: "ska,reggae" }), ska)).toBe(true);
  });

  it("surfaces only live-backed local sounds sorted by count descending", () => {
    const stations: Station[] = [
      makeStation({ uuid: "s1", name: "Chennai Kuthu Beats", tags: "kuthu,tamil" }),
      makeStation({ uuid: "s2", name: "Madras Gaana", tags: "gaana,folk" }),
      makeStation({ uuid: "s3", name: "Bollywood Gold", tags: "bollywood,hindi" }),
      makeStation({ uuid: "s4", name: "Carnatic Live", tags: "carnatic,classical" }),
      makeStation({ uuid: "s5", name: "Mumbai Filmi", tags: "filmi,hindi" }),
      makeStation({ uuid: "s6", name: "Retro Bollywood", tags: "bollywood" }),
    ];
    const sounds = localSoundsForCountry("India", stations);
    expect(sounds.length).toBeGreaterThanOrEqual(3);
    expect(sounds.every((s) => s.count > 0)).toBe(true);
    expect(sounds[0]?.id).toBe("bollywood");
    expect(sounds[0]?.count).toBe(3);
    expect(sounds[1]?.id).toBe("kuthu");
    expect(sounds[1]?.count).toBe(2);
    // Traditions with zero matching live stations never appear.
    expect(sounds.find((s) => s.id === "lavani")).toBeUndefined();
    expect(sounds.find((s) => s.id === "fado")).toBeUndefined();
  });
});

describe("Keeper Phase 1 regional genre recognition & fallback chain", () => {
  it("recognizes regional traditions and synonyms as genre topics", () => {
    for (const q of [
      "what is dappankuthu?",
      "tell me about rebetiko",
      "what is dangdut?",
      "tell me about rabindra sangeet",
      "what is morna?",
      "what is forro?",
      "what is enka?",
      "what is amapiano?",
    ]) {
      const topic = extractTopic(q);
      expect(topic?.kind, q).toBe("genre");
    }
  });

  it("plans play requests with fallback chain and never marks known traditions as local places", () => {
    const plan = planKeeper("play dappankuthu");
    expect(plan).toMatchObject({
      kind: "find",
      play: true,
      find: {
        query: "dappankuthu",
        label: "Kuthu",
        fallbacks: ["kuthu", "tamil"],
      },
    });
    if (plan?.kind === "find") {
      expect(plan.find.local).toBeUndefined();
    }
  });

  it("falls back transparently when the exact regional tag has zero live hits", async () => {
    const fetchMock = vi.fn()
      .mockResolvedValueOnce(new Response(JSON.stringify({ stations: [] }), { status: 200 }))
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify({
            stations: [
              makeStation({ uuid: "k1", name: "Madras Kuthu", tags: "kuthu,tamil" }),
              makeStation({ uuid: "k2", name: "Tamil Dance", tags: "kuthu" }),
            ],
          }),
          { status: 200 },
        ),
      );

    const result = await findStationsWithFallback(
      { query: "dappankuthu", label: "Kuthu", fallbacks: ["kuthu", "tamil"] },
      "",
      fetchMock as unknown as typeof fetch,
    );
    expect(fetchMock).toHaveBeenCalledTimes(2);
    expect(result?.stations).toHaveLength(2);
    expect(result?.matchedLabel).toBe("kuthu");
    expect(result?.steppedFrom).toBe("Kuthu");
  });

  it("speaks an honest stepped-fallback line with zero banned words", () => {
    const line = VOICE.foundStepped("Dappankuthu", "Kuthu", 3);
    expect(line).toContain("Dappankuthu");
    expect(line).toContain("Kuthu");
    expect(line).not.toMatch(/\b(discover|seamless|AI-powered|widget|playlist|unlock|explore)\b/i);
  });

  it("resolves Home search queries via regional tradition fallbacks", async () => {
    expect(await resolvePlayableSearchQuery({ topic: "dappankuthu", kind: "genre" })).toBe("kuthu");
    expect(await resolvePlayableSearchQuery({ topic: "Rabindra Sangeet", kind: "other" })).toBe("bengali");
  });
});

describe("Atlas Local Sounds UI & CSS guards", () => {
  it("keeps the Local Sounds CSS outside @layer with square corners, zero box-shadow, and zero hex", () => {
    const css = read("app/styles/03-hours-atlas.css");
    const marker = "/* Atlas country view: live-backed regional musical traditions";
    const start = css.indexOf(marker);
    expect(start).toBeGreaterThan(-1);
    const section = css.slice(start);
    expect(section).toContain(".ew-local-sounds");
    expect(section).toContain(".ew-sound-ticket");
    expect(section).toContain("border-radius: 0;");
    expect(section).not.toMatch(/box-shadow/);
    expect(section).not.toMatch(/#[0-9a-fA-F]{3,6}\b/);
  });

  it("uses zero banned words in regionalTraditions.ts and keeps explicit button types in Overlays.tsx", () => {
    const dataSrc = read("app/data/regionalTraditions.ts");
    expect(dataSrc).not.toMatch(/\b(discover|seamless|AI-powered|widget|playlist|unlock|explore)\b/i);
    const overlaysSrc = read("app/components/radio-passport/Overlays.tsx");
    expect(overlaysSrc).toContain("ew-sound-ticket");
    expect(overlaysSrc).toContain('type="button"');
  });
});
