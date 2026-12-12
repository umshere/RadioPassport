import { splitSentences } from "~/utils/sentences";
import { json } from "@remix-run/node";
import {
  answerLocally,
  sanitizeKeeperFacts,
  type KeeperFacts,
} from "~/components/keeper/keeperFacts";
import { KEEPER_QUESTION_MAX, type KeeperIntent } from "~/components/keeper/keeperIntent";
import type { KeeperState } from "~/components/keeper/keeperState";
import { VOICE } from "~/components/keeper/keeperVoice";
import {
  completeGeminiJson,
  completeJsonPreferringGateway,
  hasGeminiKey,
  trimEnv,
} from "~/services/ai/completeFallback";
import { getOpenRouterModelRotation } from "~/services/ai/providers/openRouterModels";
import { parseJsonObjectFromText } from "~/services/ai/providers/providerUtils";
import type { SolarHour } from "~/utils/localTime";
import { isKeeperAskEnabled } from "./flag.server";
import { interpretListening, preservedListeningTopic } from "./journey";
import { classifyKeeperQuestion, decideHomeAsk } from "./jev.server";
import { extractTopic, isNowPlayingQuestion, looksLikeInjection } from "~/components/keeper/keeperTopic";
import { resolveAlias } from "~/components/keeper/keeperAliases";
import { subjectCandidate } from "~/components/keeper/keeperSubject";
import { foldName } from "~/components/keeper/keeperAliases";
import {
  KNOWLEDGE_SYSTEM_PROMPT,
  fetchKnowledgeFacts,
  fetchKnowledgeSnippet,
  fetchSubject,
  leadSentences,
} from "./knowledge.server";
import { validateKeeperAnswer } from "./validateKeeperAnswer";
import { clientKey, keeperBucket, type TokenBucket } from "./rateLimit.server";

/** Request bodies above this are refused before parsing. */
export const KEEPER_BODY_MAX = 8 * 1024;
export const KEEPER_ANSWER_WORDS = 70;
const MODEL_TIMEOUT_MS = 4500;
/** Knowledge answers give up on the model here and use the snippet's sentence. */
const KNOWLEDGE_DEADLINE_MS = 4000;

export const KEEPER_SYSTEM_PROMPT = `You are the Keeper of the Passport on Elsewhere: the dry, kind border clerk of a site for live radio from somewhere it is another hour, delighted by everything, a little wry, a site for hearing live radio from somewhere it is another hour.
Voice: headphones on, warm, a little wry; speak as "I", like a person listening, never like a record being read out.
Rules, all of them hard:
- Answer ONLY from the FACTS JSON you are given. Nothing you remember from elsewhere counts.
- If the answer is not in FACTS, say plainly that you don't know from here.
- NEVER invent or guess a track title, an artist, a programme, or anything about the station that FACTS does not state. If FACTS.track is null, the station sends no titles: say so.
- At most 60 words. Warm, plain, a little literary. One or two sentences.
- No emoji, no hashtags, no lists. Never use the words discover, seamless, playlist, unlock, explore, widget.
Return ONLY JSON: {"answer": "..."}`;

export type KeeperDeps = {
  env?: NodeJS.ProcessEnv;
  fetchImpl?: typeof fetch;
  bucket?: TokenBucket;
  now?: () => number;
  /** Model call for grounded prose; defaults to the provider chain. */
  complete?: (system: string, user: string) => Promise<string>;
};

type KeeperJson = {
  answer?: string;
  state?: KeeperState;
  intent?: KeeperIntent | `knowledge_${string}`;
  source?: string;
  basis?: "station" | "knowledge";
  topic?: string;
  stationLine?: string;
  action?: { kind: "hour_hop"; hour: SolarHour };
  image?: string;
  pageUrl?: string;
  facts?: string[];
  subject?: { title: string; description: string; image: string | null; pageUrl: string | null } | null;
  choice?: string;
  hour?: string | null;
  confidence?: number | null;
  error?: string;
};

function reply(body: KeeperJson, status = 200, headers?: HeadersInit) {
  return json(body, { status, headers: { "Cache-Control": "no-store", ...headers } });
}

type Parsed =
  | { ok: true; question: string; raw: Record<string, unknown> }
  | { ok: false; response: Response };

/** Method, flag, size, JSON, question — the checks both routes share. */
async function parseQuestion(request: Request, env: NodeJS.ProcessEnv): Promise<Parsed> {
  if (request.method !== "POST") {
    return { ok: false, response: reply({ error: "method_not_allowed" }, 405) };
  }
  if (!isKeeperAskEnabled(env)) {
    return { ok: false, response: reply({ error: "keeper_off" }, 404) };
  }
  const length = Number(request.headers.get("content-length") ?? 0);
  if (length > KEEPER_BODY_MAX) {
    return { ok: false, response: reply({ error: "too_large" }, 413) };
  }
  const text = await request.text();
  if (text.length > KEEPER_BODY_MAX) {
    return { ok: false, response: reply({ error: "too_large" }, 413) };
  }
  let raw: unknown;
  try {
    raw = JSON.parse(text);
  } catch {
    return { ok: false, response: reply({ error: "bad_json" }, 400) };
  }
  if (!raw || typeof raw !== "object") {
    return { ok: false, response: reply({ error: "bad_json" }, 400) };
  }
  const body = raw as Record<string, unknown>;
  const question =
    typeof body.question === "string" ? body.question.replace(/\s+/g, " ").trim() : "";
  if (!question) return { ok: false, response: reply({ error: "no_question" }, 400) };
  if (question.length > KEEPER_QUESTION_MAX) {
    return { ok: false, response: reply({ error: "question_too_long" }, 400) };
  }
  return { ok: true, question, raw: body };
}

function limited(request: Request, deps: KeeperDeps): Response | null {
  const bucket = deps.bucket ?? keeperBucket;
  const taken = bucket.take(clientKey(request), deps.now?.());
  if (taken.ok) return null;
  return reply(
    {
      answer: "That’s enough questions for one hour. The desk shuts for a bit; the radio’s still on.",
      state: "sleeping",
      error: "rate_limited",
    },
    429,
    { "Retry-After": String(Math.ceil(taken.retryAfterMs / 1000)) },
  );
}

/** POST /api/keeper/route — classify only. */
export async function handleKeeperRoute(request: Request, deps: KeeperDeps = {}) {
  const env = deps.env ?? process.env;
  const parsed = await parseQuestion(request, env);
  if (!parsed.ok) return parsed.response;
  const blocked = limited(request, deps);
  if (blocked) return blocked;
  const routing = await classifyKeeperQuestion(parsed.question, {
    env,
    fetchImpl: deps.fetchImpl,
  });
  return reply({ intent: routing.intent, source: routing.source, state: "thinking" });
}

/** POST /api/keeper/home — the arrival field: what does a new listener want? Jev, or null so the client's rules answer. */
export async function handleKeeperHome(request: Request, deps: KeeperDeps = {}) {
  const env = deps.env ?? process.env;
  const parsed = await parseQuestion(request, env);
  if (!parsed.ok) return parsed.response;
  const blocked = limited(request, deps);
  if (blocked) return blocked;
  const decision = await decideHomeAsk(parsed.question, { env, fetchImpl: deps.fetchImpl });
  if (!decision) return reply({ source: "rules" });
  return reply({ source: "jev", choice: decision.choice, hour: decision.hour, confidence: decision.confidence });
}

/** POST /api/keeper/subject — is the station named for a person or a group? Wikipedia must say so. */
export async function handleKeeperSubject(request: Request, deps: KeeperDeps = {}) {
  const env = deps.env ?? process.env;
  if (request.method !== "POST") return reply({ error: "method_not_allowed" }, 405);
  if (!isKeeperAskEnabled(env)) return reply({ error: "keeper_off" }, 404);
  const text = await request.text();
  if (text.length > 1024) return reply({ error: "too_large" }, 413);
  let body: { name?: unknown; country?: unknown; city?: unknown } = {};
  try {
    body = JSON.parse(text) as typeof body;
  } catch {
    return reply({ error: "bad_json" }, 400);
  }
  const name = typeof body.name === "string" ? body.name.slice(0, 120) : "";
  const candidate = subjectCandidate(name, [
    typeof body.country === "string" ? body.country : null,
    typeof body.city === "string" ? body.city : null,
  ]);
  if (!candidate) return reply({ subject: null });
  const blocked = limited(request, deps);
  if (blocked) return blocked;
  const found = await fetchSubject(candidate, { fetchImpl: deps.fetchImpl });
  return reply({
    subject: found
      ? {
          title: candidate,
          description: found.description ?? "",
          image: found.image ?? null,
          pageUrl: found.pageUrl ?? null,
        }
      : null,
  });
}

/** Intents the facts answer outright; no model is asked. */
const LOCAL_INTENTS = new Set<KeeperIntent>([
  "track",
  "language",
  "city",
  "station",
  "hour_hop",
  "off_topic",
]);

export function clampWords(text: string, max = KEEPER_ANSWER_WORDS) {
  const words = text.replace(/\s+/g, " ").trim().split(" ");
  if (words.length <= max) return words.join(" ");
  const cut = words.slice(0, max).join(" ");
  // Prefer ending on a whole sentence over a mid-thought ellipsis.
  let whole = "";
  for (const sentence of splitSentences(words.join(" "))) {
    const next = whole ? `${whole} ${sentence}` : sentence;
    if (next.split(" ").length > max) break;
    whole = next;
  }
  if (whole.length > cut.length * 0.4) return whole;
  return `${cut.replace(/[,;:]$/, "")}…`;
}

/**
 * A model answer is kept only if everything it quotes is in the facts, and
 * it does not name a song when the station sends none. Otherwise the keeper
 * falls back to its local line.
 */
export function answerIsGrounded(answer: string, facts: KeeperFacts): boolean {
  const haystack = JSON.stringify(facts).toLowerCase();
  const quoted = answer.match(/[“"]([^”"]{2,})[”"]/g) ?? [];
  for (const chunk of quoted) {
    const inner = chunk.slice(1, -1).trim().toLowerCase();
    if (inner && !haystack.includes(inner)) return false;
  }
  if (!facts.track && /\b(song|track|tune|title)\b[^.]*\b(called|named|titled)\b/i.test(answer)) {
    return false;
  }
  return true;
}

async function withTimeout<T>(promise: Promise<T>, ms: number): Promise<T> {
  let timer: ReturnType<typeof setTimeout> | undefined;
  const timeout = new Promise<never>((_, reject) => {
    timer = setTimeout(() => reject(new Error("timeout")), ms);
  });
  try {
    return await Promise.race([promise, timeout]);
  } finally {
    if (timer) clearTimeout(timer);
  }
}

/**
 * The provider chain the rest of the app uses: Heuristics gateway, then
 * Gemini (completeJsonPreferringGateway), then OpenRouter's rotation.
 */
export function defaultKeeperComplete(env: NodeJS.ProcessEnv, fetchImpl: typeof fetch) {
  return async (system: string, user: string): Promise<string> => {
    // Gemini first: it is fast without hidden reasoning, and the gateway can
    // hold a request for seconds before giving up.
    if (hasGeminiKey(env)) {
      try {
        const value = await completeGeminiJson<{ answer?: string }>({
          system,
          user,
          timeoutMs: MODEL_TIMEOUT_MS,
          fetchImpl,
          noThinking: true,
        });
        if (typeof value?.answer === "string" && value.answer.trim()) return value.answer;
      } catch {
        // fall through to the rest of the chain
      }
    }
    try {
      const { value } = await completeJsonPreferringGateway<{ answer?: string }>({
        system,
        user,
        timeoutMs: MODEL_TIMEOUT_MS,
        fetchImpl,
        noThinking: true,
      });
      if (typeof value?.answer === "string" && value.answer.trim()) return value.answer;
    } catch {
      // fall through to OpenRouter
    }
    const key = trimEnv(env.OPENROUTER_API_KEY);
    if (!key) throw new Error("no provider");
    for (const model of getOpenRouterModelRotation(env).slice(0, 2)) {
      try {
        const text = await withTimeout(
          fetchImpl("https://openrouter.ai/api/v1/chat/completions", {
            method: "POST",
            headers: {
              "Content-Type": "application/json",
              Authorization: `Bearer ${key}`,
              "HTTP-Referer": "https://elsewheremusic.com",
              "X-Title": "Elsewhere",
            },
            body: JSON.stringify({
              model,
              temperature: 0.4,
              messages: [
                { role: "system", content: system },
                { role: "user", content: user },
              ],
            }),
          }).then(async (response) => {
            if (!response.ok) throw new Error(`openrouter ${response.status}`);
            const payload = (await response.json()) as {
              choices?: Array<{ message?: { content?: string } }>;
            };
            return payload.choices?.[0]?.message?.content ?? "";
          }),
          MODEL_TIMEOUT_MS,
        );
        const parsed = parseJsonObjectFromText(text) as { answer?: string } | null;
        if (typeof parsed?.answer === "string" && parsed.answer.trim()) return parsed.answer;
      } catch {
        // next model
      }
    }
    throw new Error("no answer");
  };
}

/** POST /api/keeper/ask — classify, then answer from the facts. */
export async function handleKeeperAsk(request: Request, deps: KeeperDeps = {}) {
  const env = deps.env ?? process.env;
  const fetchImpl = deps.fetchImpl ?? fetch;
  const parsed = await parseQuestion(request, env);
  if (!parsed.ok) return parsed.response;
  const facts = sanitizeKeeperFacts(parsed.raw.facts);
  if (!facts) return reply({ error: "bad_facts" }, 400);
  const blocked = limited(request, deps);
  if (blocked) return blocked;

  // A named topic ("Who is Ilayaraja?", "what's fado?") is answered from
  // general knowledge and labelled as such. Anything that smells of the air
  // right now — or of an injection — stays strictly on the station's facts.
  const strict = looksLikeInjection(parsed.question) || isNowPlayingQuestion(parsed.question);
  // A request to change what is playing is neither a topic nor an hour hop.
  // Older clients get an honest line; nothing is looked up and nothing tunes.
  const listening = strict ? null : interpretListening(parsed.question);
  if (listening?.intent === "language_abroad" || listening?.intent === "city_music") {
    return reply({ answer: VOICE.askListeningChange, state: "speaking", intent: "unknown", source: "rules+listening" });
  }
  const topic = strict ? null : preservedListeningTopic(parsed.question) ?? extractTopic(parsed.question, facts.station.tags);
  if (topic) {
    const snippet = await fetchKnowledgeSnippet(topic.canonical, topic.kind, { fetchImpl });
    const onAirArtist = facts.track?.artist ?? null;
    const named = subjectCandidate(facts.station.name, [facts.station.country, facts.city]);
    const stationLine =
      onAirArtist && resolveAlias(onAirArtist) === resolveAlias(topic.canonical)
        ? `The station’s title names ${topic.canonical}.`
        : named && foldName(named) === foldName(topic.canonical)
          ? `The station’s name points to ${topic.canonical}. I can’t say what’s on air.`
          : undefined;
    const knowledge = (answer: string, source: string, extra: Partial<KeeperJson> = {}) =>
      reply({
        answer,
        state: "speaking",
        intent: `knowledge_${topic.kind}`,
        basis: "knowledge",
        topic: topic.canonical,
        ...(stationLine ? { stationLine } : {}),
        source,
        ...extra,
      });
    // "A few facts about X": sentences lifted from the article, no model between.
    if (snippet && /\b(facts?|trivia)\b/i.test(parsed.question)) {
      const lines = await fetchKnowledgeFacts(snippet.title, snippet.text, { fetchImpl });
      if (lines) {
        return knowledge(`A few things from my notebook about ${topic.canonical}.`, "knowledge+facts", {
          facts: lines,
          ...(snippet.image ? { image: snippet.image } : {}),
          ...(snippet.pageUrl ? { pageUrl: snippet.pageUrl } : {}),
        });
      }
    }
    const fallback = `I haven’t got ${topic.canonical} in my notebook. Not from this desk, anyway.`;
    // Wikipedia has it: its opening lines are a grounded answer, returned at
    // once. The model (3–5s) is only for topics Wikipedia doesn't know.
    if (snippet) {
      return knowledge(leadSentences(snippet.text), "knowledge+snippet", {
        ...(snippet.image ? { image: snippet.image } : {}),
        ...(snippet.pageUrl ? { pageUrl: snippet.pageUrl } : {}),
      });
    }
    try {
      const complete = deps.complete ?? defaultKeeperComplete(env, fetchImpl);
      const raw = await withTimeout(
        complete(
        KNOWLEDGE_SYSTEM_PROMPT,
        JSON.stringify({
          TOPIC: topic.canonical,
          KIND: topic.kind,
          SNIPPET: null,
          QUESTION: parsed.question,
        }),
        ),
        KNOWLEDGE_DEADLINE_MS,
      );
      const answer = clampWords(raw);
      const verdict = validateKeeperAnswer(answer, {
        basis: "knowledge",
        question: parsed.question,
        snippet: null,
        facts: null,
      });
      return knowledge(
        verdict.ok ? answer : fallback,
        verdict.ok ? "knowledge+model" : `knowledge+fallback:rejected:${verdict.reason}`,
      );
    } catch (error) {
      // Why it fell back, never the message (it may carry provider detail).
      const why = error instanceof Error && error.message === "timeout" ? "timeout" : "error";
      return knowledge(fallback, `knowledge+fallback:${why}`);
    }
  }

  const routing = looksLikeInjection(parsed.question)
    ? { intent: "track" as KeeperIntent, source: "rules" }
    : await classifyKeeperQuestion(parsed.question, { env, fetchImpl });
  const local = answerLocally(routing.intent, facts);
  const answerLocal = () =>
    reply({
      answer: local.text,
      state: "speaking",
      intent: routing.intent,
      source: `${routing.source}+facts`,
      ...(local.action ? { action: local.action } : {}),
    });

  // No title sent: the artist is unknowable, and no model may guess one.
  if (LOCAL_INTENTS.has(routing.intent) || (routing.intent === "artist" && !facts.track)) {
    return answerLocal();
  }

  try {
    const complete = deps.complete ?? defaultKeeperComplete(env, fetchImpl);
    const raw = await complete(
      KEEPER_SYSTEM_PROMPT,
      JSON.stringify({ FACTS: facts, QUESTION: parsed.question }),
    );
    const answer = clampWords(raw);
    if (!answer || !answerIsGrounded(answer, facts)) return answerLocal();
    return reply({
      answer,
      state: "speaking",
      intent: routing.intent,
      source: `${routing.source}+model`,
    });
  } catch {
    return answerLocal();
  }
}
