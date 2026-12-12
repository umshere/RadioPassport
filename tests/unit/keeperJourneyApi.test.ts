import { describe, expect, it, vi } from "vitest";
import { handleKeeperJourney, type JourneyDeps } from "~/services/keeper/journey.server";
import { reservePaidCall } from "~/services/keeper/journeyBudget.server";
import { createTokenBucket } from "~/services/keeper/rateLimit.server";
import cases from "../fixtures/keeper/cases.json";
import { CURATED_STATIONS } from "~/utils/curatedStations";

/* features/01-intelligence.feature @K02 @K03 @K04, providers faked. */

const id = (alias: keyof typeof cases.stations) => cases.stations[alias].id;
const ON = { KEEPER_JOURNEY_ENABLED: "true" } as unknown as NodeJS.ProcessEnv;
const KEYED = { ...ON, TYPESAFE_API_KEY: "ts-test-key-not-real" } as unknown as NodeJS.ProcessEnv;
const LANGUAGE = "Keep Malayalam but take me outside India";

async function call(body: unknown, deps: JourneyDeps = {}) {
  const response = await handleKeeperJourney(
    new Request("http://localhost/api/keeper/journey", {
      method: "POST",
      headers: { "Content-Type": "application/json", "x-forwarded-for": "203.0.113.7" },
      body: typeof body === "string" ? body : JSON.stringify(body),
    }),
    { env: ON, bucket: createTokenBucket({ capacity: 50, refillPerHour: 50 }), ...deps },
  );
  return { status: response.status, headers: response.headers, body: (await response.json()) as { status?: string; targetId?: string } };
}
const base = { v: 1, originId: id("mango") };

describe("K02 route a listening request before looking up a topic", () => {
  it("the frozen request example returns the frozen response example", async () => {
    const out = await call(cases.requestExample);
    expect(out.status).toBe(200);
    expect(out.body).toEqual(cases.responseExample);
    expect(out.headers.get("cache-control")).toBe("no-store");
  });
  it("typed: Malayalam outside India proposes Radio Suno", async () => {
    const out = await call({ ...base, question: LANGUAGE });
    expect(out.body).toMatchObject({ status: "proposal", intent: "language_abroad", targetId: id("suno") });
  });
  it("typed: same city, less talk is an honest no-match without format evidence", async () => {
    const out = await call({ ...base, question: "Same city, less talk" }, { formats: {} });
    expect(out.body).toMatchObject({ status: "no_match", intent: "city_music", reason: "insufficient_evidence" });
    expect(out.body.targetId).toBeUndefined();
  });
  it("trusted mostly-music evidence proposes the Kochi station", async () => {
    const out = await call(
      { ...base, question: "Same city, less talk" },
      { formats: { [id("kochi")]: { format: "mostly_music", confidence: 0.94 } } },
    );
    expect(out.body).toMatchObject({ status: "proposal", targetId: id("kochi"), reason: "same_city_music_format" });
  });
  for (const question of ["Tell me about city pop", "What's playing?", "Who founded Radio Mango?"]) {
    it(`"${question}" passes through to Ask`, async () => {
      expect((await call({ ...base, question })).body).toMatchObject({ status: "pass_through", intent: "existing_answer" });
    });
  }
  for (const fault of ["timeout", "402", "malformed choice", "low confidence"]) {
    it(`bad routing response (${fault}) keeps Malayalam and excludes India`, async () => {
      const fetchImpl = vi.fn(async () => new Response("{}", { status: fault === "402" ? 402 : 200 }));
      const out = await call(
        { ...base, question: LANGUAGE },
        { env: KEYED, fetchImpl: fetchImpl as unknown as typeof fetch, budget: { reserve: async () => true }, timeoutMs: 5 },
      );
      expect(out.body).toMatchObject({ status: "proposal", targetId: id("suno"), language: "ml" });
      expect(fetchImpl).not.toHaveBeenCalled();
    });
    it(`bad routing response (${fault}) to an ambiguous request changes nothing`, async () => {
      const fetchImpl = vi.fn(() => {
        if (fault === "timeout") return new Promise<Response>(() => {});
        if (fault === "402") return Promise.resolve(new Response("vendor detail", { status: 402 }));
        const choice = fault === "low confidence" ? { choice: "city_music", confidence: 0.59 } : { choice: "beam_me_up", confidence: 1 };
        return Promise.resolve(Response.json({ answers: { choice } }));
      });
      const out = await call(
        { ...base, question: "Take me somewhere different" },
        { env: KEYED, fetchImpl: fetchImpl as unknown as typeof fetch, budget: { reserve: async () => true }, timeoutMs: 5 },
      );
      // Paid once: ask the listener, never hand on to a second paid reading.
      expect(out.body).toEqual({ v: 1, originId: id("mango"), status: "clarify", intent: "language_abroad", options: ["ml"] });
    });
  }
});

describe("K03 hard conditions at the route", () => {
  it("never returns to an excluded destination", async () => {
    const out = await call({ ...base, choice: "language_abroad", excludedIds: [id("suno")] });
    expect(out.body.targetId).not.toContain("radio-suno-917");
  });
  it("two listed languages ask which one", async () => {
    const out = await call({ v: 1, originId: id("rainbow"), choice: "language_abroad" });
    expect(out.body).toMatchObject({ status: "clarify", options: ["ml", "en"] });
  });
});

describe("K03 a rematch keeps the listener's exclusions", () => {
  it("repeating the question with excludedIds never returns to the excluded country", async () => {
    const question = "Keep English outside the United States";
    const first = await call({ v: 1, originId: id("rainbow"), question });
    expect(first.body.status).toBe("proposal");
    const second = await call({ v: 1, originId: id("rainbow"), question, excludedIds: [first.body.targetId] });
    const target = CURATED_STATIONS.find((s) => s.uuid === second.body.targetId);
    expect(target?.countryCode).not.toBe("US");
  });
  it('"Constructor abroad" does not throw', async () => {
    expect((await call({ ...base, question: "Constructor abroad" })).status).toBe(200);
  });
});

describe("K04 keep existing clients and providers safe", () => {
  it("feature disabled is 404", async () => {
    expect((await call(cases.requestExample, { env: {} as NodeJS.ProcessEnv })).status).toBe(404);
  });
  const refused: Array<[string, unknown]> = [
    ["obsolete request version", { ...cases.requestExample, v: 0 }],
    ["invalid station ID", { ...cases.requestExample, originId: "nope" }],
    ["client-supplied stream URL", { ...cases.requestExample, streamUrl: "https://evil.example/a.mp3" }],
    ["oversized input", { ...base, question: "a".repeat(201) }],
    ["both question and choice", { ...cases.requestExample, question: "hi" }],
    ["neither", base],
    ["unknown language", { ...cases.requestExample, language: "Malayalam" }],
    ["unknown excluded id", { ...cases.requestExample, excludedIds: ["x"] }],
    ["not JSON", "{"],
    ["inherited-property language", { ...cases.requestExample, language: "constructor" }],
    ["null excludedIds", { ...cases.requestExample, excludedIds: null }],
    ["over 200 characters before collapsing space", { ...base, question: "a" + " ".repeat(200) + "a" }],
    ["typed language against the field", { v: 1, originId: id("rainbow"), question: LANGUAGE, language: "en" }],
  ];
  for (const [name, body] of refused) {
    it(`${name} is 400 with no detail`, async () => {
      const out = await call(body);
      expect(out.status).toBe(400);
      expect(out.body).toEqual({ error: "bad_request" });
    });
  }
  it("rate limit exceeded is 429", async () => {
    const bucket = createTokenBucket({ capacity: 1, refillPerHour: 1 });
    await call(cases.requestExample, { bucket });
    expect((await call(cases.requestExample, { bucket })).status).toBe(429);
  });
  it("no Jev key and a known chip still proposes", async () => {
    const fetchImpl = vi.fn();
    const out = await call(cases.requestExample, { fetchImpl: fetchImpl as unknown as typeof fetch });
    expect(out.body.status).toBe("proposal");
    expect(fetchImpl).not.toHaveBeenCalled();
  });
});

describe("K04 a pending request is charged against the cap once", () => {
  const ambiguous = { ...base, question: "Take me somewhere different" };
  const modelReply = () => Promise.resolve(Response.json({ answers: { choice: { choice: "language_abroad", confidence: 0.9 } } }));

  it("one unit left, two workers: at most one paid request", async () => {
    let left = 1;
    const budget = { reserve: async (n: number) => (left >= n ? ((left -= n), true) : false) };
    const fetchImpl = vi.fn(modelReply);
    const deps = { env: KEYED, budget, fetchImpl: fetchImpl as unknown as typeof fetch };
    const [a, b] = await Promise.all([call(ambiguous, deps), call(ambiguous, deps)]);
    expect(fetchImpl).toHaveBeenCalledTimes(1);
    expect([a.body.status, b.body.status].sort()).toEqual(["clarify", "proposal"]);
  });
  it("the listener's language answer settles an ambiguous change without a paid call", async () => {
    const fetchImpl = vi.fn();
    const deps = { env: KEYED, fetchImpl: fetchImpl as unknown as typeof fetch };
    const answered = await call({ ...ambiguous, language: "ml" }, deps);
    expect(answered.body).toMatchObject({ status: "proposal", intent: "language_abroad", targetId: id("suno") });
    const rematch = await call({ ...ambiguous, language: "ml", excludedIds: [id("suno")] }, deps);
    expect(rematch.body).toMatchObject({ intent: "language_abroad" });
    expect(rematch.body.status).not.toBe("clarify");
    expect(fetchImpl).not.toHaveBeenCalled();
  });

  it("an ambiguous change with no budget is asked, never handed to Ask", async () => {
    const out = await call(ambiguous, { env: KEYED });
    expect(out.body).toMatchObject({ status: "clarify", options: ["ml"] });
  });
  it("a rematch never pays for a second interpretation", async () => {
    const fetchImpl = vi.fn(modelReply);
    const deps = { env: KEYED, budget: { reserve: async () => true }, fetchImpl: fetchImpl as unknown as typeof fetch };
    await call(ambiguous, deps);
    await call({ ...ambiguous, excludedIds: [id("suno")] }, deps);
    expect(fetchImpl).toHaveBeenCalledTimes(1);
  });
  it("a timed-out call keeps its reservation", async () => {
    let left = 1;
    const budget = { reserve: async () => (left > 0 ? ((left -= 1), true) : false) };
    await call(ambiguous, { env: KEYED, budget, timeoutMs: 5, fetchImpl: (() => new Promise<Response>(() => {})) as typeof fetch });
    expect(left).toBe(0);
  });
  it("no store, or a broken one, means no provider call", async () => {
    const fetchImpl = vi.fn(modelReply);
    await call(ambiguous, { env: KEYED, fetchImpl: fetchImpl as unknown as typeof fetch });
    await call(ambiguous, {
      env: KEYED,
      fetchImpl: fetchImpl as unknown as typeof fetch,
      budget: { reserve: async () => { throw new Error("down"); } },
    });
    expect(fetchImpl).not.toHaveBeenCalled();
    expect(await reservePaidCall(undefined)).toBe(false);
  });
});
