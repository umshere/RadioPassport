import { describe, expect, it, vi } from "vitest";
import { handleKeeperAsk } from "~/services/keeper/keeper.server";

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
});
