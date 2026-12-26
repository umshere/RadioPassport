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

describe("world regional traditions catalog (Astra 6.3 M1–M3 regressions)", () => {
  it("covers 110+ distinct traditions and keeps distinct genres separate", () => {
    expect(REGIONAL_TRADITIONS.length).toBeGreaterThanOrEqual(110);
    expect(ALL_GENRE_TERMS.size).toBeGreaterThanOrEqual(140);
    expect(findTraditionByTerm("dappankuthu")?.id).toBe("kuthu");
    expect(findTraditionByTerm("Rebetiko")?.id).toBe("rebetiko");
    expect(findTraditionByTerm("Forró")?.id).toBe("forro");
    expect(findTraditionByTerm("rabindra sangeet")?.id).toBe("rabindra-sangeet");
    // M1: distinct genres must NOT be collapsed into another genre.
    expect(findTraditionByTerm("indie")?.id).toBe("indie");
    expect(findTraditionByTerm("funk")?.id).toBe("funk");
    expect(findTraditionByTerm("house")?.id).toBe("house");
    expect(findTraditionByTerm("techno")?.id).toBe("techno");
    expect(findTraditionByTerm("opera")?.id).toBe("opera");
    expect(findTraditionByTerm("afrobeats")?.id).toBe("afrobeats");
    expect(findTraditionByTerm("giddha")?.id).toBe("giddha");
    expect(findTraditionByTerm("oppana")?.id).toBe("oppana");
    expect(findTraditionByTerm("gaana")?.id).toBe("gaana");
  });

  it("matches tags independently from names and blocks ambiguous name false positives (M2)", () => {
    const cityPop = findTraditionByTerm("city pop")!;
    const electronic = findTraditionByTerm("electronic")!;
    const rai = findTraditionByTerm("rai")!;
    const ska = findTraditionByTerm("ska")!;
    const indie = findTraditionByTerm("indie")!;
    const shoegaze = findTraditionByTerm("shoegaze")!;

    expect(stationMatchesTradition(makeStation({ uuid: "c1", name: "Pop FM", tags: "city,pop" }), cityPop)).toBe(false);
    expect(stationMatchesTradition(makeStation({ uuid: "c2", name: "Tokyo Pop", tags: "city pop,japanese" }), cityPop)).toBe(true);
    expect(stationMatchesTradition(makeStation({ uuid: "h1", name: "House of Congress", tags: "news,talk" }), electronic)).toBe(false);
    expect(stationMatchesTradition(makeStation({ uuid: "h2", name: "House of Congress", tags: "news,talk" }), findTraditionByTerm("house")!)).toBe(false);
    expect(stationMatchesTradition(makeStation({ uuid: "e1", name: "Berlin Radio", tags: "electronic" }), electronic)).toBe(true);
    expect(stationMatchesTradition(makeStation({ uuid: "i1", name: "UK Radio", tags: "indie" }), indie)).toBe(true);
    expect(stationMatchesTradition(makeStation({ uuid: "i2", name: "UK Radio", tags: "indie" }), shoegaze)).toBe(false);
    expect(stationMatchesTradition(makeStation({ uuid: "r1", name: "Train FM", tags: "news,talk" }), rai)).toBe(false);
    expect(stationMatchesTradition(makeStation({ uuid: "r2", name: "Algerie Rai", tags: "rai,arabic" }), rai)).toBe(true);
    expect(stationMatchesTradition(makeStation({ uuid: "s1", name: "Alaska Rock", tags: "rock" }), ska)).toBe(false);
    expect(stationMatchesTradition(makeStation({ uuid: "s2", name: "Kingston Radio", tags: "ska,reggae" }), ska)).toBe(true);
  });

  it("normalizes punctuation-heavy country aliases like Korea, Republic of (M3)", () => {
    const stations: Station[] = [
      makeStation({ uuid: "kr1", name: "Seoul Beats", country: "Korea, Republic of", tags: "k-pop" }),
    ];
    const sounds = localSoundsForCountry("Korea, Republic of", stations);
    expect(sounds.map((s) => s.id)).toContain("k-pop");

    const hk = localSoundsForCountry("Hong Kong, China", [
      makeStation({ uuid: "hk1", name: "HK Gold", country: "Hong Kong, China", tags: "cantopop" }),
    ]);
    expect(hk.map((s) => s.id)).toContain("cantopop");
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
    expect(sounds.find((s) => s.id === "gaana")?.count).toBe(1);
    expect(sounds.find((s) => s.id === "kuthu")?.count).toBe(1);
    expect(sounds.find((s) => s.id === "lavani")).toBeUndefined();
    expect(sounds.find((s) => s.id === "fado")).toBeUndefined();
  });
});

describe("Keeper Phase 1 precedence & fallback honesty (Astra 6.3 C1, M4–M7 regressions)", () => {
  it("resolves native-script artists before genres and strips trailing 'music' (M4)", () => {
    expect(extractTopic("இளையராஜா jazz")).toMatchObject({ kind: "artist", canonical: "Ilaiyaraaja" });
    expect(extractTopic("What is Kuthu music?")).toMatchObject({ kind: "genre", canonical: "kuthu" });
    expect(extractTopic("What is Bossa Nova music?")).toMatchObject({ kind: "genre", canonical: "bossa nova" });
    expect(extractTopic("What is Persian classical music?")).toMatchObject({ kind: "genre", canonical: "persian classical" });
    expect(extractTopic("J Pop")).toMatchObject({ kind: "genre", canonical: "j-pop" });
    expect(extractTopic("what country is this station in?")?.kind).not.toBe("genre");
  });

  it("plans aliases and broader fallbacks separately on play requests (M5)", () => {
    const plan = planKeeper("play dappankuthu");
    expect(plan).toMatchObject({
      kind: "find",
      play: true,
      find: {
        query: "dappankuthu",
        label: "Kuthu",
        aliases: ["kuthu", "dappankuthu"],
        fallbacks: ["tamil"],
      },
    });
    if (plan?.kind === "find") {
      expect(plan.find.local).toBeUndefined();
    }
  });

  it("treats spelling aliases as equivalent matches without contradictory fallback copy (M5)", async () => {
    const fetchMock = vi.fn()
      .mockResolvedValueOnce(new Response(JSON.stringify({ stations: [] }), { status: 200 }))
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify({
            stations: [makeStation({ uuid: "k1", name: "Madras Kuthu", tags: "kuthu,tamil" })],
          }),
          { status: 200 },
        ),
      );

    const result = await findStationsWithFallback(
      { query: "dappankuthu", label: "Kuthu", aliases: ["kuthu", "dappankuthu"], fallbacks: ["tamil"] },
      "",
      fetchMock as unknown as typeof fetch,
    );
    expect(result?.status).toBe("ok");
    expect(result?.isBroaderFallback).toBe(false);
    expect(result?.steppedFrom).toBeUndefined();
    expect(result?.matchedLabel).toBe("Kuthu");
  });

  it("flags broader fallbacks so useKeeperTalk never silently auto-plays Tamil News (C1)", async () => {
    const fetchMock = vi.fn()
      .mockResolvedValueOnce(new Response(JSON.stringify({ stations: [] }), { status: 200 }))
      .mockResolvedValueOnce(new Response(JSON.stringify({ stations: [] }), { status: 200 }))
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify({
            stations: [makeStation({ uuid: "t1", name: "Tamil News", tags: "news,tamil" })],
          }),
          { status: 200 },
        ),
      );

    const result = await findStationsWithFallback(
      { query: "dappankuthu", label: "Kuthu", aliases: ["kuthu", "dappankuthu"], fallbacks: ["tamil"] },
      "Lisbon Fado",
      fetchMock as unknown as typeof fetch,
    );
    expect(result?.status).toBe("ok");
    expect(result?.isBroaderFallback).toBe(true);
    expect(result?.matchedLabel).toBe("tamil");
    expect(result?.steppedFrom).toBe("Kuthu");

    const talkSrc = read("app/components/keeper/useKeeperTalk.ts");
    expect(talkSrc).toContain("const shouldPlay = play && !result.isBroaderFallback;");
  });

  it("reports already_playing when the only exact match is the current station (M6)", async () => {
    const fetchMock = vi.fn()
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify({
            stations: [makeStation({ uuid: "k1", name: "Madras Kuthu", tags: "kuthu,tamil" })],
          }),
          { status: 200 },
        ),
      )
      .mockResolvedValueOnce(new Response(JSON.stringify({ stations: [] }), { status: 200 }));

    const result = await findStationsWithFallback(
      { query: "dappankuthu", label: "Kuthu", aliases: ["kuthu", "dappankuthu"], fallbacks: ["tamil"] },
      "Madras Kuthu",
      fetchMock as unknown as typeof fetch,
    );
    expect(result?.status).toBe("already_playing");
  });

  it("returns null (offline) when a secondary catalog fetch fails (M6)", async () => {
    const fetchMock = vi.fn()
      .mockResolvedValueOnce(new Response(JSON.stringify({ stations: [] }), { status: 200 }))
      .mockResolvedValueOnce(new Response("boom", { status: 500 }));

    const result = await findStationsWithFallback(
      { query: "dappankuthu", label: "Kuthu", aliases: [], fallbacks: ["tamil"] },
      "",
      fetchMock as unknown as typeof fetch,
    );
    expect(result).toBeNull();
  });

  it("keeps Home search resolution specific before falling back (M7)", async () => {
    expect(await resolvePlayableSearchQuery({ topic: "kollywood", kind: "other" })).toBe("kollywood");
    expect(await resolvePlayableSearchQuery({ topic: "Rabindra Sangeet", kind: "other" })).toBe("rabindra sangeet");
    expect(await resolvePlayableSearchQuery({ topic: "baul", kind: "other" })).toBe("baul");
  });

  it("speaks honest stepped-fallback and already-playing lines with zero banned words", () => {
    const line = VOICE.foundStepped("Kuthu", "tamil", 3);
    expect(line).toContain("Kuthu");
    expect(line).toContain("tamil");
    expect(line).toContain("Shall we try one?");
    expect(VOICE.alreadyPlaying("Kuthu")).toContain("Kuthu");
    expect(line).not.toMatch(/\b(discover|seamless|AI-powered|widget|playlist|unlock|explore)\b/i);
  });
});

describe("Atlas Local Sounds UI & CSS collision guard (M8 & M9)", () => {
  it("uses .ew-local-sound-ticket so it never collides with artist .ew-sound-ticket CSS", () => {
    const css = read("app/styles/03-hours-atlas.css");
    const marker = "/* Atlas country view: live-backed regional musical traditions";
    const start = css.indexOf(marker);
    expect(start).toBeGreaterThan(-1);
    const section = css.slice(start);
    expect(section).toContain(".ew-local-sounds");
    expect(section).toContain(".ew-local-sound-ticket");
    expect(section).not.toContain(".ew-sound-ticket");
    expect(section).toContain(":focus-visible");
    expect(section).toContain("border-radius: 0;");
    expect(section).not.toMatch(/box-shadow/);
    expect(section).not.toMatch(/#[0-9a-fA-F]{3,6}\b/);

    const overlaysSrc = read("app/components/radio-passport/Overlays.tsx");
    expect(overlaysSrc).toContain("ew-local-sound-ticket");
    expect(overlaysSrc).not.toContain('"ew-sound-ticket"');
    expect(overlaysSrc).toContain('type="button"');
  });

  it("uses zero banned words in regionalTraditions.ts", () => {
    const dataSrc = read("app/data/regionalTraditions.ts");
    expect(dataSrc).not.toMatch(/\b(discover|seamless|AI-powered|widget|playlist|unlock|explore)\b/i);
  });
});
