import { describe, expect, it, vi } from "vitest";
import { createGeminiDecision, getGeminiDecisionModel } from "~/services/ai/geminiDecision.server";
import { classifyIcyStreamTitle } from "~/services/keeper/icyClassifier.server";

const GEMINI_ENV = { GEMINI_API_KEY: "test-gemini-key" } as unknown as NodeJS.ProcessEnv;

describe("Gemini Decisions API client", () => {
  it("defaults to gemini-decision-2 and sends calibrated decision questions", async () => {
    expect(getGeminiDecisionModel({} as NodeJS.ProcessEnv)).toBe("gemini-decision-2");

    let capturedUrl = "";
    let capturedBody: Record<string, unknown> | undefined;
    const fetchMock = (async (url: string | URL | Request, init?: RequestInit) => {
      capturedUrl = String(url);
      capturedBody = JSON.parse(String(init?.body ?? "{}")) as Record<string, unknown>;
      return new Response(
        JSON.stringify({
          answers: {
            is_real_song: { type: "noul", noul: 0.92, confidence: 0.92 },
            shape: {
              type: "choice",
              choice: "title_dash_artist",
              probabilities: { artist_dash_title: 0.1, title_dash_artist: 0.9 },
              confidence: 0.9,
            },
          },
        }),
        { status: 200 },
      );
    }) as unknown as typeof fetch;

    const answers = await createGeminiDecision({
      input: "Harivarasanam - K.J. Yesudas",
      questions: {
        is_real_song: { type: "noul", instructions: "Is this a song?" },
        shape: {
          type: "choice",
          instructions: "Order?",
          criteria: { artist_dash_title: "Artist first", title_dash_artist: "Title first" },
        },
      },
      env: GEMINI_ENV,
      fetchImpl: fetchMock,
    });

    expect(capturedUrl).toContain("https://generativelanguage.googleapis.com/v1beta/decisions?key=test-gemini-key");
    expect(capturedBody?.model).toBe("gemini-decision-2");
    expect(answers?.is_real_song).toEqual({ type: "noul", noul: 0.92, confidence: 0.92 });
    expect(answers?.shape).toMatchObject({ type: "choice", choice: "title_dash_artist" });
  });

  it("returns null on missing key, non-200 status, or timeout", async () => {
    expect(
      await createGeminiDecision({
        input: "x",
        questions: { ok: { type: "noul", instructions: "ok?" } },
        env: {} as NodeJS.ProcessEnv,
      }),
    ).toBeNull();

    expect(
      await createGeminiDecision({
        input: "x",
        questions: { ok: { type: "noul", instructions: "ok?" } },
        env: GEMINI_ENV,
        fetchImpl: (async () => new Response("err", { status: 500 })) as unknown as typeof fetch,
      }),
    ).toBeNull();

    expect(
      await createGeminiDecision({
        input: "x",
        questions: { ok: { type: "noul", instructions: "ok?" } },
        env: GEMINI_ENV,
        timeoutMs: 10,
        fetchImpl: (() => new Promise<Response>(() => {})) as unknown as typeof fetch,
      }),
    ).toBeNull();
  });
});

describe("classifyIcyStreamTitle", () => {
  it("accepts a real song and swaps reversed Title - Artist when Decision 2 indicates title_dash_artist", async () => {
    const fetchMock = (async () =>
      new Response(
        JSON.stringify({
          answers: {
            is_real_song: { type: "noul", noul: 0.95, confidence: 0.95 },
            is_new_song: { type: "noul", noul: 0.91, confidence: 0.91 },
            shape: { type: "choice", choice: "title_dash_artist", probabilities: {}, confidence: 0.88 },
            worth_note: { type: "noul", noul: 0.9, confidence: 0.9 },
          },
        }),
        { status: 200 },
      )) as unknown as typeof fetch;

    const out = await classifyIcyStreamTitle(
      {
        raw: "Harivarasanam - K.J. Yesudas",
        previousRaw: "Oru Pushpam - K.J. Yesudas",
        stationName: "Radio Kerala",
        country: "India",
        language: "malayalam",
        parsedArtist: "Harivarasanam",
        parsedTitle: "K.J. Yesudas",
      },
      { env: GEMINI_ENV, fetchImpl: fetchMock },
    );

    expect(out).toEqual({
      isRealSong: true,
      isNewSong: true,
      artist: "K.J. Yesudas",
      title: "Harivarasanam",
      worthNote: true,
      source: "decision",
    });
  });

  it("rejects station noise classified by Decision 2", async () => {
    const fetchMock = (async () =>
      new Response(
        JSON.stringify({
          answers: {
            is_real_song: { type: "noul", noul: 0.12, confidence: 0.88 },
            is_new_song: { type: "noul", noul: 0.5, confidence: 0.5 },
            shape: { type: "choice", choice: "noise", probabilities: {}, confidence: 0.9 },
            worth_note: { type: "noul", noul: 0.05, confidence: 0.95 },
          },
        }),
        { status: 200 },
      )) as unknown as typeof fetch;

    const out = await classifyIcyStreamTitle(
      {
        raw: "Studio Line 0484-2345678",
        stationName: "Kochi FM",
        parsedArtist: null,
        parsedTitle: "Studio Line 0484-2345678",
      },
      { env: GEMINI_ENV, fetchImpl: fetchMock },
    );

    expect(out.isRealSong).toBe(false);
    expect(out.source).toBe("decision");
  });

  it("skips the Decision API when previousRaw matches raw", async () => {
    const fetchMock = vi.fn();
    const out = await classifyIcyStreamTitle(
      {
        raw: "K.J. Yesudas - Harivarasanam",
        previousRaw: "k.j. yesudas - harivarasanam",
        stationName: "Radio Kerala",
        parsedArtist: "K.J. Yesudas",
        parsedTitle: "Harivarasanam",
      },
      { env: GEMINI_ENV, fetchImpl: fetchMock as unknown as typeof fetch },
    );

    expect(fetchMock).not.toHaveBeenCalled();
    expect(out.isRealSong).toBe(true);
    expect(out.isNewSong).toBe(false);
    expect(out.source).toBe("rules");
  });

  it("falls back to local cleanTrack rules when no Gemini key is set", async () => {
    const out = await classifyIcyStreamTitle(
      {
        raw: "Mariza - Chuva",
        stationName: "Radio Alfama",
        parsedArtist: "Mariza",
        parsedTitle: "Chuva",
      },
      { env: {} as NodeJS.ProcessEnv },
    );

    expect(out).toEqual({
      isRealSong: true,
      isNewSong: true,
      artist: "Mariza",
      title: "Chuva",
      worthNote: true,
      source: "rules",
    });
  });
});
