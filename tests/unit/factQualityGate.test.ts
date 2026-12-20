import { describe, expect, it, vi } from "vitest";
import { checkFactQuality } from "~/services/keeper/factQualityGate.server";

const ENV = { GEMINI_API_KEY: "test-key" } as unknown as NodeJS.ProcessEnv;

function mockDecision(answers: Record<string, { type: "noul"; noul: number; confidence: number }>) {
  return vi.fn(async () => new Response(JSON.stringify({ answers }), { status: 200 })) as unknown as typeof fetch;
}

describe("checkFactQuality", () => {
  it("fails open when no Gemini key is configured", async () => {
    const out = await checkFactQuality({
      topic: "Kochi",
      kind: "place",
      snippet: "Kochi has a rich music tradition.",
      fact: "Kochi keeps a deep playback-music tradition.",
      env: {} as NodeJS.ProcessEnv,
    });
    expect(out).toEqual({ ok: true, skipped: true });
  });

  it("approves grounded, cultural, warm facts", async () => {
    const fetchImpl = mockDecision({
      grounded: { type: "noul", noul: 0.94, confidence: 0.92 },
      music_or_cultural: { type: "noul", noul: 0.88, confidence: 0.85 },
      warm_voice: { type: "noul", noul: 0.82, confidence: 0.8 },
    });
    const out = await checkFactQuality({
      topic: "Kochi",
      kind: "place",
      snippet: "Kochi has a long tradition of Malayalam film music.",
      fact: "Kochi helped shape the golden era of Malayalam film music.",
      env: ENV,
      fetchImpl,
    });
    expect(out).toEqual({ ok: true });
  });

  it("rejects ungrounded, dry, or flat-voice facts", async () => {
    expect(
      await checkFactQuality({
        topic: "Kochi",
        kind: "place",
        snippet: "Kochi is a coastal city.",
        fact: "Kochi invented jazz in 1920.",
        env: ENV,
        fetchImpl: mockDecision({
          grounded: { type: "noul", noul: 0.1, confidence: 0.9 },
          music_or_cultural: { type: "noul", noul: 0.8, confidence: 0.8 },
          warm_voice: { type: "noul", noul: 0.8, confidence: 0.8 },
        }),
      }),
    ).toEqual({ ok: false, reason: "ungrounded" });

    expect(
      await checkFactQuality({
        topic: "Kochi",
        kind: "place",
        snippet: "Kochi spans 94 square kilometres.",
        fact: "Kochi covers 94 square kilometres.",
        env: ENV,
        fetchImpl: mockDecision({
          grounded: { type: "noul", noul: 0.9, confidence: 0.9 },
          music_or_cultural: { type: "noul", noul: 0.15, confidence: 0.85 },
          warm_voice: { type: "noul", noul: 0.6, confidence: 0.7 },
        }),
      }),
    ).toEqual({ ok: false, reason: "off_topic" });

    expect(
      await checkFactQuality({
        topic: "Kochi",
        kind: "place",
        snippet: "Kochi has film music.",
        fact: "Kochi possesses music associated with cinema.",
        env: ENV,
        fetchImpl: mockDecision({
          grounded: { type: "noul", noul: 0.9, confidence: 0.9 },
          music_or_cultural: { type: "noul", noul: 0.8, confidence: 0.8 },
          warm_voice: { type: "noul", noul: 0.2, confidence: 0.8 },
        }),
      }),
    ).toEqual({ ok: false, reason: "flat_voice" });
  });
});
