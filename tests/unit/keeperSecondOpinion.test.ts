import { describe, expect, it, vi } from "vitest";
import { classifyKeeperQuestion, GEMINI_DECIDE_URL } from "~/services/keeper/jev.server";

const env = (extra: Record<string, string> = {}) =>
  ({ TYPESAFE_API_KEY: "t", GEMINI_API_KEY: "g", ...extra }) as unknown as NodeJS.ProcessEnv;

function fakeFetch(jev: number, gemini: number | "fail" = 0.9) {
  return vi.fn(async (url: string | URL | Request) => {
    if (String(url) !== GEMINI_DECIDE_URL) {
      return Response.json({ answers: { intent: { choice: "city", confidence: jev } } });
    }
    if (gemini === "fail") return new Response("no", { status: 429 });
    return Response.json({ answers: { intent: { choice: "track", confidence: gemini } } });
  });
}

const ask = (fetchImpl: ReturnType<typeof fakeFetch>, vars = env({ KEEPER_SECOND_OPINION: "1" })) =>
  classifyKeeperQuestion("ee paattu ethaanu", { env: vars, fetchImpl: fetchImpl as unknown as typeof fetch });

describe("Gemini second opinion", () => {
  it("is off unless switched on", async () => {
    const fetchImpl = fakeFetch(0.4);
    expect(await ask(fetchImpl, env())).toMatchObject({ intent: "city", source: "jev" });
    expect(fetchImpl).toHaveBeenCalledTimes(1);
  });

  it("asks Gemini only when Jev is unsure", async () => {
    const sure = fakeFetch(0.9);
    expect(await ask(sure)).toMatchObject({ intent: "city", source: "jev" });
    expect(sure).toHaveBeenCalledTimes(1);
    expect(await ask(fakeFetch(0.4))).toMatchObject({ intent: "track", source: "gemini" });
  });

  it("keeps Jev's answer when Gemini fails or is unsure too", async () => {
    expect(await ask(fakeFetch(0.4, "fail"))).toMatchObject({ intent: "city", source: "jev" });
    expect(await ask(fakeFetch(0.4, 0.3))).toMatchObject({ intent: "city", source: "jev" });
  });
});
