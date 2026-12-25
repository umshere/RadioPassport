import { describe, expect, it, vi } from "vitest";
import { defaultKeeperComplete, handleKeeperAsk } from "~/services/keeper/keeper.server";

const facts = { station: { name: "KISS", country: "United Kingdom", language: "english", tags: ["dance"] }, city: "", hour: null, track: null };
const ask = async (question: string, env: object, fetchImpl: typeof fetch, can: string[] = ["find", "act"]) => {
  const request = new Request("http://x/api/keeper/ask", { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ question, facts, can }) });
  const bucket = { take: () => ({ ok: true, retryAfterMs: 0 }) } as never;
  return (await handleKeeperAsk(request, { env: { KEEPER_ASK_ENABLED: "true", ...env } as never, fetchImpl, bucket })).json() as Promise<Record<string, never>>;
};

describe("a wish the rules cannot place", () => {
  const decision = vi.fn(async () => new Response(JSON.stringify({ answers: { action: { type: "choice", choice: "find", probabilities: {}, confidence: 0.9 }, shelf: { type: "choice", choice: "jazz", probabilities: {}, confidence: 0.9 } } })));

  it("becomes a catalog search, never a station named by the model", async () => {
    const body = await ask("I need something to cook dinner with", { GEMINI_API_KEY: "test" }, decision as never);
    expect(body.find).toEqual({ query: "jazz", label: "jazz" });
  });

  it("asks for a sound or place when nothing can decide", async () => {
    const body = await ask("I need something to cook dinner with", {}, vi.fn() as never);
    expect(body.find).toBeUndefined();
    expect(body.answer).toMatch(/sound, a language or a place/);
  });

  it("turns a loose command into an action the app performs", async () => {
    const hush = vi.fn(async () => new Response(JSON.stringify({ answers: { action: { type: "choice", choice: "pause", probabilities: {}, confidence: 0.9 } } })));
    const body = await ask("give it a rest for a bit", { GEMINI_API_KEY: "test" }, hush as never);
    expect(body.act).toBe("pause");
  });

  it("extracts destination country from 'take me to ... radio station' wishes", async () => {
    const norway = vi.fn(async () =>
      new Response(
        JSON.stringify({
          answers: {
            action: { type: "choice", choice: "find", probabilities: {}, confidence: 0.9 },
            shelf: { type: "choice", choice: "jazz", probabilities: {}, confidence: 0.9 },
          },
        }),
      ),
    );
    const body = await ask("take me to Norway radio station", { GEMINI_API_KEY: "test" }, norway as never);
    expect(body.find).toEqual({ query: "jazz", label: "jazz", country: "norway" });

    const japan = vi.fn(async () =>
      new Response(
        JSON.stringify({
          answers: {
            action: { type: "choice", choice: "find", probabilities: {}, confidence: 0.9 },
            shelf: { type: "choice", choice: "japanese", probabilities: {}, confidence: 0.9 },
          },
        }),
      ),
    );
    const japanBody = await ask("take me to the Japan radio station", { GEMINI_API_KEY: "test" }, japan as never);
    expect(japanBody.find).toEqual({ query: "japanese", label: "japanese", country: "japan" });
  });
});

describe("defaultKeeperComplete prose chain", () => {
  it("prefers gpt-6-luna when OPENAI_API_KEY is set", async () => {
    const calls: Array<{ url: string; model?: string }> = [];
    const fetchImpl = vi.fn(async (url: string | URL | Request, init?: RequestInit) => {
      const target = String(url);
      const body = init?.body ? (JSON.parse(String(init.body)) as { model?: string }) : {};
      calls.push({ url: target, model: body.model });
      return new Response(
        JSON.stringify({
          choices: [{ message: { content: JSON.stringify({ answer: "Warm night on air." }) } }],
        }),
      );
    }) as unknown as typeof fetch;

    const complete = defaultKeeperComplete({ OPENAI_API_KEY: "sk-test", GEMINI_API_KEY: "gem-test" } as never, fetchImpl);
    const out = await complete("sys", "usr");
    expect(out).toBe("Warm night on air.");
    expect(calls).toEqual([{ url: "https://api.openai.com/v1/chat/completions", model: "gpt-6-luna" }]);
  });

  it("falls back to Gemini when OpenAI fails", async () => {
    const origGemini = process.env.GEMINI_API_KEY;
    process.env.GEMINI_API_KEY = "gem-test";
    try {
      const calls: string[] = [];
      const fetchImpl = vi.fn(async (url: string | URL | Request) => {
        const target = String(url);
        calls.push(target);
        if (target.includes("api.openai.com")) {
          return new Response("boom", { status: 500 });
        }
        return new Response(
          JSON.stringify({
            candidates: [{ content: { parts: [{ text: JSON.stringify({ answer: "Gemini stepped in." }) }] } }],
          }),
        );
      }) as unknown as typeof fetch;

      const complete = defaultKeeperComplete({ OPENAI_API_KEY: "sk-test", GEMINI_API_KEY: "gem-test" } as never, fetchImpl);
      const out = await complete("sys", "usr");
      expect(out).toBe("Gemini stepped in.");
      expect(calls[0]).toContain("api.openai.com");
      expect(calls[1]).toContain("generativelanguage.googleapis.com");
    } finally {
      if (origGemini === undefined) delete process.env.GEMINI_API_KEY;
      else process.env.GEMINI_API_KEY = origGemini;
    }
  });
});
