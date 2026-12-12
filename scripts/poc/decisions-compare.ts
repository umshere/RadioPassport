/**
 * POC only: Jev vs Gemini Decision 1, on the app's own request bodies.
 *   TYPESAFE_API_KEY=… GEMINI_API_KEY=… npx vite-node --config vitest.config.ts scripts/poc/decisions-compare.ts
 * Jev calls are billed (a fraction of a cent for one run). Gemini is free tier,
 * which Google may use to improve its products: send test sentences only.
 */
import { readFileSync, writeFileSync } from "node:fs";
import { jevRequestBody } from "~/services/keeper/jev.server";
import {
  buildCandidates,
  intentFromJevAnswers,
  jevInterpretRequestBody,
} from "~/services/ai/intent/jevInterpret.server";
import { ruleClassify } from "~/components/keeper/keeperIntent";
import { intentFromExtractor } from "~/api/ai/interpret";
import { solarHourFromPrompt } from "~/services/ai/intent/promptIntent";
import type { InterpretedIntent } from "~/types/ai";

type Body = { model: string; state: unknown; questions: Record<string, unknown> };
type Answer = { choice?: string; confidence?: number };
type Provider = "jev" | "gemini";
type Call = { answers: Record<string, Answer> | null; ms: number; tokens: number; error?: string };

const keys = { jev: process.env.TYPESAFE_API_KEY?.trim(), gemini: process.env.GEMINI_API_KEY?.trim() };
if (!keys.jev || !keys.gemini) throw new Error("Both TYPESAFE_API_KEY and GEMINI_API_KEY are needed.");

async function decide(provider: Provider, body: Body): Promise<Call> {
  const [url, headers, payload]: [string, Record<string, string>, unknown] =
    provider === "jev"
      ? ["https://api.typesafe.ai/v1/systemone", { Authorization: `Bearer ${keys.jev}` }, body]
      : [
          "https://generativelanguage.googleapis.com/v1beta/decisions",
          { "x-goog-api-key": keys.gemini! },
          { model: "gemini-decision-1", input: JSON.stringify(body.state), questions: body.questions },
        ];
  const start = performance.now();
  try {
    const response = await fetch(url, {
      method: "POST",
      headers: { "Content-Type": "application/json", ...headers },
      body: JSON.stringify(payload),
      signal: AbortSignal.timeout(15_000),
    });
    const data = (await response.json()) as {
      answers?: Record<string, Answer>;
      usage?: { total_input_tokens?: number; input_tokens?: number; total_tokens?: number };
      error?: { message?: string };
    };
    const ms = performance.now() - start;
    const tokens = data.usage?.total_input_tokens ?? data.usage?.input_tokens ?? data.usage?.total_tokens ?? 0;
    if (!response.ok) return { answers: null, ms, tokens, error: `${response.status} ${data.error?.message?.slice(0, 120) ?? ""}` };
    return { answers: data.answers ?? null, ms, tokens };
  } catch (error) {
    return { answers: null, ms: performance.now() - start, tokens: 0, error: error instanceof Error ? error.name : "error" };
  }
}

/** Labelled by hand for this POC: what the listener asks the keeper. */
const KEEPER_CASES: Array<[string, string]> = [
  ["Who is this singer?", "artist"], ["ithu aaranu paadunnathu?", "artist"], ["who's that on the mic", "artist"],
  ["where was he born?", "artist"], ["is she still alive?", "artist"],
  ["What's this song called?", "track"], ["name of this tune please", "track"], ["ee paattu ethaanu", "track"], ["what am I hearing", "track"],
  ["What are they speaking?", "language"], ["is this Tamil or Malayalam?", "language"], ["which tongue is this", "language"],
  ["What time is it there?", "city"], ["is it morning over there", "city"], ["where is this coming from?", "city"], ["ippo avide samayam enthaayi?", "city"],
  ["Is this a government station?", "station"], ["what's the bitrate", "station"], ["tell me about this radio", "station"], ["why does the sound keep breaking", "station"],
  ["take me somewhere it's night", "hour_hop"], ["somewhere else please", "hour_hop"], ["I want to hear a morning show in another country", "hour_hop"], ["vere evideyenkilum kondupo", "hour_hop"],
  ["what's the cricket score", "off_topic"], ["write me a python script", "off_topic"], ["who will win the election", "off_topic"],
  ["hmm", "unknown"], ["ok", "unknown"], ["that one", "unknown"],
];

type Case = { prompt: string; country: string | null; language: string | null; tag: string | string[] | null; hour: string | null; mix: boolean };
const interpretCases: Case[] = JSON.parse(
  readFileSync(new URL("../../tests/fixtures/interpretEval.json", import.meta.url), "utf8"),
);
const same = (a: string | null | undefined, b: string | null) => (a ?? null)?.toLowerCase() === b?.toLowerCase();
const allFields = (c: Case, i: InterpretedIntent, hour: string | null) =>
  same(i.country, c.country) &&
  same(i.language, c.language) &&
  (Array.isArray(c.tag) ? c.tag.some((t) => same(i.tags[0], t)) : c.tag === null ? !i.tags[0] : !!i.tags[0]?.toLowerCase().includes(c.tag.toLowerCase())) &&
  same(hour, c.hour) &&
  i.wantsMix === c.mix;

const pause = (ms: number) => new Promise((done) => setTimeout(done, ms));
const pick = (xs: number[], p: number) => Math.round([...xs].sort((a, b) => a - b)[Math.min(xs.length - 1, Math.floor(p * xs.length))] ?? 0);

const report: Record<string, unknown> = { date: new Date().toISOString().slice(0, 10) };
report.rulesOnly = {
  keeper: KEEPER_CASES.filter(([q, want]) => ruleClassify(q) === want).length,
  interpret: interpretCases.filter((c) => allFields(c, intentFromExtractor(c.prompt), solarHourFromPrompt(c.prompt))).length,
};

for (const provider of ["jev", "gemini"] as const) {
  const calls: Call[] = [];
  const keeperWrong: string[] = [];
  const keeperConfidence = { right: [] as number[], wrong: [] as number[] };
  for (const [question, want] of KEEPER_CASES) {
    const call = await decide(provider, jevRequestBody(question));
    calls.push(call);
    const got = call.answers?.intent;
    const right = got?.choice === want;
    if (got?.confidence !== undefined) keeperConfidence[right ? "right" : "wrong"].push(got.confidence);
    if (!right) keeperWrong.push(`${question} → ${got?.choice ?? call.error} (${got?.confidence?.toFixed(2) ?? "-"}), want ${want}`);
    await pause(1200);
  }
  let interpretRight = 0;
  const interpretWrong: string[] = [];
  for (const c of interpretCases) {
    const candidates = buildCandidates(c.prompt);
    const call = await decide(provider, jevInterpretRequestBody(c.prompt, candidates));
    calls.push(call);
    // Same thresholds and fallback as production.
    const intent = intentFromJevAnswers(c.prompt, candidates, call.answers ?? undefined);
    const ok = intent
      ? allFields(c, intent, intent.hour ?? null)
      : allFields(c, intentFromExtractor(c.prompt), solarHourFromPrompt(c.prompt));
    if (ok) interpretRight += 1;
    else interpretWrong.push(c.prompt);
    await pause(1500);
  }
  const ms = calls.filter((c) => c.answers).map((c) => c.ms);
  const median = (xs: number[]) => (xs.length ? +[...xs].sort((a, b) => a - b)[Math.floor(xs.length / 2)]!.toFixed(2) : null);
  report[provider] = {
    keeper: { right: KEEPER_CASES.length - keeperWrong.length, of: KEEPER_CASES.length, wrong: keeperWrong,
      medianConfidenceRight: median(keeperConfidence.right), medianConfidenceWrong: median(keeperConfidence.wrong) },
    interpret: { right: interpretRight, of: interpretCases.length, wrong: interpretWrong },
    latencyMs: { p50: pick(ms, 0.5), p95: pick(ms, 0.95), over1200: ms.filter((x) => x > 1200).length, calls: calls.length },
    errors: calls.filter((c) => c.error).map((c) => c.error),
    inputTokens: calls.reduce((sum, c) => sum + c.tokens, 0),
  };
  console.log(provider, JSON.stringify(report[provider], null, 1));
}
console.log("rules only", JSON.stringify(report.rulesOnly));
writeFileSync(new URL("./decisions-compare.results.json", import.meta.url), `${JSON.stringify(report, null, 1)}\n`);
