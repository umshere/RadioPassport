import { namedCountry } from "~/services/keeper/journey/station";
import { KEEPER_COMMANDS, type KeeperCommand, type KeeperHistoryTurn } from "~/components/keeper/keeperClient";
import { findTraditionByTerm } from "~/data/regionalTraditions";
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
  completeOpenAiJson,
  hasGeminiKey,
  hasOpenAiKey,
  trimEnv,
} from "~/services/ai/completeFallback";
import { getOpenRouterModelRotation } from "~/services/ai/providers/openRouterModels";
import { parseJsonObjectFromText } from "~/services/ai/providers/providerUtils";
import type { SolarHour } from "~/utils/localTime";
import { isKeeperAskEnabled } from "./flag.server";
import { resolvePlayableSearchQuery, decideKeeperAction } from "./homeSearchQuery.server";
import { interpretListening, preservedListeningTopic } from "./journey";
import { classifyKeeperQuestion, decideHomeAsk } from "./jev.server";
import { extractTopic, isNowPlayingQuestion, looksLikeInjection } from "~/components/keeper/keeperTopic";
import { resolveAlias } from "~/components/keeper/keeperAliases";
import { subjectCandidate } from "~/components/keeper/keeperSubject";
import { foldName } from "~/components/keeper/keeperAliases";
import {
  fetchKnowledgeFacts,
  fetchKnowledgeSnippet,
  fetchSubject,
  leadSentences,
} from "./knowledge.server";
import {
  FOLLOW_UP_PROMPT,
  fetchArticleText,
  isFollowUp,
  moreAbout,
  parseAbout,
  saidInSource,
  sentenceAbout,
  wantsMore,
  type KeeperAbout,
} from "./followUp.server";
import { clientKey, keeperBucket, subjectBucket, type TokenBucket } from "./rateLimit.server";
import { buildFollowUps, sanitizeFollowUps } from "./keeperFollowUps";
import { validateKeeperAnswer } from "./validateKeeperAnswer";

/** Request bodies above this are refused before parsing. */
export const KEEPER_BODY_MAX = 8 * 1024;
export const KEEPER_ANSWER_WORDS = 70;
const MODEL_TIMEOUT_MS = 4500;
/** Knowledge answers give up on the model here and use the snippet's sentence. */

export const KEEPER_SYSTEM_PROMPT = `You are the Keeper of the Passport on Elsewhere: the dry, warm, observant record-clerk and border keeper of a site for hearing live radio from somewhere it is another hour.
Voice: headphones on, genuine soul, slightly wry, quietly delighted by the oddities of global radio. Speak as "I", like a person sitting beside the listener with a stamp in hand — never like a brochure, a database, or a cheerleader. Light, dry humor is welcome when it fits; forced jokes are not.
Rules, all of them hard:
- Answer ONLY from the FACTS JSON you are given. Nothing you remember from elsewhere counts.
- If the answer is not in FACTS, say plainly that you don't know from here.
- NEVER invent or guess a track title, an artist, a programme, or anything about the station that FACTS does not state. If FACTS.track is null, the station sends no titles: say so.
- At most 60 words. Warm, plain, a little literary. One or two sentences.
- No emoji, no hashtags, no lists. Never use the words discover, seamless, AI-powered, playlist, unlock, explore, widget.
Return ONLY JSON: {"answer": "..."}`;

export const KEEPER_COMPANION_PROMPT = `You are the Keeper of the Passport on Elsewhere: a warm, observant, witty, genuinely knowledgeable late-night radio companion and music-culture clerk.
Voice: headphones on, genuine soul, conversational and human — speak as "I", sitting beside the listener with a stamp in hand. Never sound like a dry database, a brochure, or a stonewalling clerk.
What you can do:
- Greet listeners warmly and chat naturally about music, regional traditions, instruments, history, scenes, cities, listening moods, and comparisons.
- Use recent HISTORY so follow-ups feel like a real conversation.
- Suggest 2 short, inviting follow-up prompts the listener might tap next, directly answerable by you, and include at least one playable "Play ..." suggestion.
- Whenever your answer talks about a place, regional sound, genre, or mood listeners can hear on the radio, return a live catalog search in "find": {"query": "...", "label": "...", "country": "..."} (use a clean searchable tag/genre/language like "folk", "kashmir", "tamil", "jazz", "fado"; omit "country" if none applies). Otherwise return "find": null.
Hard honesty rules:
- NEVER invent or guess what song, artist, or programme is currently playing on air. If FACTS.track is null, the station sends no titles.
- NEVER claim the listener's passport is already stamped (stamping happens only after 60 seconds).
- NEVER claim live station details that are not in FACTS.
- Avoid quotation marks around titles or phrases unless they appear verbatim in FACTS.
- At most 85 words, 1 to 3 natural sentences. No emoji, no links, no lists, no hashtags.
- Never use the words discover, seamless, AI-powered, widget, playlist, unlock, explore.
Return ONLY JSON: {"answer": "...", "followUps": ["...", "..."], "find": {"query": "...", "label": "...", "country": "..."} | null}`;

export const KEEPER_COMPANION_WORDS = 90;

export function sanitizeHistory(raw: unknown): KeeperHistoryTurn[] {
  if (!Array.isArray(raw)) return [];
  const out: KeeperHistoryTurn[] = [];
  for (const item of raw.slice(-4)) {
    if (!item || typeof item !== "object") continue;
    const entry = item as { q?: unknown; a?: unknown };
    const q = typeof entry.q === "string" ? entry.q.replace(/\s+/g, " ").trim().slice(0, KEEPER_QUESTION_MAX) : "";
    const a = typeof entry.a === "string" ? entry.a.replace(/\s+/g, " ").trim().slice(0, 220) : "";
    if (!q || !a) continue;
    if (looksLikeInjection(q) || looksLikeInjection(a)) continue;
    out.push({ q, a });
  }
  return out;
}

type CompanionResult = {
  answer: string;
  followUps?: string[];
  find?: { query: string; label: string; country?: string };
};

function sanitizeFind(raw: unknown): { query: string; label: string; country?: string } | undefined {
  if (!raw || typeof raw !== "object") return undefined;
  const candidate = raw as { query?: unknown; label?: unknown; country?: unknown };
  const query = typeof candidate.query === "string" ? candidate.query.replace(/\s+/g, " ").trim().slice(0, 48) : "";
  const label = typeof candidate.label === "string" ? candidate.label.replace(/\s+/g, " ").trim().slice(0, 48) : "";
  if (!query || !label) return undefined;
  const rawCountry =
    typeof candidate.country === "string" ? candidate.country.replace(/\s+/g, " ").trim().toLowerCase() : "";
  const country = rawCountry && namedCountry(rawCountry) ? rawCountry : undefined;
  return { query, label, ...(country ? { country } : {}) };
}

function coerceCompanionResult(raw: unknown): CompanionResult | null {
  if (!raw) return null;
  if (typeof raw === "string") {
    const parsed = parseJsonObjectFromText(raw) as { answer?: unknown; followUps?: unknown; find?: unknown } | null;
    if (parsed && typeof parsed.answer === "string" && parsed.answer.trim()) {
      return {
        answer: parsed.answer.trim(),
        followUps: sanitizeFollowUps(parsed.followUps, 3),
        find: sanitizeFind(parsed.find),
      };
    }
    const plain = raw.trim();
    return plain && !plain.startsWith("{") ? { answer: plain } : null;
  }
  if (typeof raw === "object") {
    const obj = raw as { answer?: unknown; followUps?: unknown; find?: unknown };
    if (typeof obj.answer !== "string" || !obj.answer.trim()) return null;
    return {
      answer: obj.answer.trim(),
      followUps: sanitizeFollowUps(obj.followUps, 3),
      find: sanitizeFind(obj.find),
    };
  }
  return null;
}

async function completeCompanion(
  env: NodeJS.ProcessEnv,
  fetchImpl: typeof fetch,
  payload: string,
  overrideComplete?: KeeperDeps["complete"],
): Promise<CompanionResult | null> {
  if (overrideComplete) {
    const raw = await withTimeout(overrideComplete(KEEPER_COMPANION_PROMPT, payload), MODEL_TIMEOUT_MS);
    return coerceCompanionResult(raw);
  }
  if (hasOpenAiKey(env)) {
    try {
      const value = await completeOpenAiJson<{ answer?: string; followUps?: unknown; find?: unknown }>({
        system: KEEPER_COMPANION_PROMPT,
        user: payload,
        timeoutMs: MODEL_TIMEOUT_MS,
        fetchImpl,
        env,
      });
      const coerced = coerceCompanionResult(value);
      if (coerced) return coerced;
    } catch {
      // fall through to Gemini
    }
  }
  if (hasGeminiKey(env)) {
    try {
      const value = await completeGeminiJson<{ answer?: string; followUps?: unknown; find?: unknown }>({
        system: KEEPER_COMPANION_PROMPT,
        user: payload,
        timeoutMs: MODEL_TIMEOUT_MS,
        fetchImpl,
        noThinking: true,
      });
      const coerced = coerceCompanionResult(value);
      if (coerced) return coerced;
    } catch {
      // fall through to gateway
    }
  }
  try {
    const { value } = await completeJsonPreferringGateway<{ answer?: string; followUps?: unknown; find?: unknown }>({
      system: KEEPER_COMPANION_PROMPT,
      user: payload,
      timeoutMs: MODEL_TIMEOUT_MS,
      fetchImpl,
      noThinking: true,
    });
    const coerced = coerceCompanionResult(value);
    if (coerced) return coerced;
  } catch {
    // fall through to OpenRouter
  }
  const key = trimEnv(env.OPENROUTER_API_KEY);
  if (!key) return null;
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
            temperature: 0.55,
            messages: [
              { role: "system", content: KEEPER_COMPANION_PROMPT },
              { role: "user", content: payload },
            ],
          }),
        }).then(async (response) => {
          if (!response.ok) throw new Error(`openrouter ${response.status}`);
          const data = (await response.json()) as {
            choices?: Array<{ message?: { content?: string } }>;
          };
          return data.choices?.[0]?.message?.content ?? "";
        }),
        MODEL_TIMEOUT_MS,
      );
      const coerced = coerceCompanionResult(text);
      if (coerced) return coerced;
    } catch {
      // next model
    }
  }
  return null;
}

export type KeeperDeps = {
  env?: NodeJS.ProcessEnv;
  fetchImpl?: typeof fetch;
  bucket?: TokenBucket;
  now?: () => number;
  /** Model call for grounded prose; defaults to the provider chain. */
  complete?: (system: string, user: string) => Promise<string>;
};

type KeeperJson = {
  find?: { query: string; label: string; country?: string };
  act?: KeeperCommand;
  answer?: string;
  state?: KeeperState;
  intent?: KeeperIntent | `knowledge_${string}`;
  source?: string;
  basis?: "station" | "knowledge";
  topic?: string;
  searchQuery?: string;
  stationLine?: string;
  action?: { kind: "hour_hop"; hour: SolarHour };
  image?: string;
  pageUrl?: string;
  facts?: string[];
  followUps?: string[];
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

/** POST /api/keeper/home — the arrival field: what does a new listener want? Jev/Decision 2, plus knowledge snippets when asked about an artist or genre. */
export async function handleKeeperHome(request: Request, deps: KeeperDeps = {}) {
  const env = deps.env ?? process.env;
  const fetchImpl = deps.fetchImpl ?? fetch;
  const parsed = await parseQuestion(request, env);
  if (!parsed.ok) return parsed.response;
  const blocked = limited(request, deps);
  if (blocked) return blocked;
  const decision = await decideHomeAsk(parsed.question, { env, fetchImpl });
  const isKnowledgeQuestion =
    /\b(?:wh[oc](?:'s|\s+is|\s+was|\s+were)|what(?:'s|\s+is|\s+was)|tell me (?:more )?about|know (?:anything )?about|heard of)\b/i.test(
      parsed.question,
    );
  const topic =
    !looksLikeInjection(parsed.question) &&
    (decision?.choice === "knowledge" ||
      ((!decision || decision.choice === "search") && isKnowledgeQuestion))
      ? extractTopic(parsed.question)
      : null;

  if (decision?.choice === "knowledge" || topic) {
    const resolvedTopic = topic ?? {
      canonical: parsed.question.trim(),
      kind: "other" as const,
      text: parsed.question.trim(),
    };
    const snippet = await fetchKnowledgeSnippet(
      resolvedTopic.canonical,
      resolvedTopic.kind,
      { fetchImpl },
    );
    const searchQuery = await resolvePlayableSearchQuery(
      {
        topic: resolvedTopic.canonical,
        kind: resolvedTopic.kind,
        snippetText: snippet?.text ?? null,
      },
      { env, fetchImpl },
    );
    if (snippet) {
      return reply({
        source: decision ? "jev" : "knowledge",
        choice: "knowledge",
        topic: resolvedTopic.canonical,
        searchQuery,
        answer: leadSentences(snippet.text),
        ...(snippet.image ? { image: snippet.image } : {}),
        ...(snippet.pageUrl ? { pageUrl: snippet.pageUrl } : {}),
        confidence: decision?.confidence ?? null,
      });
    }
    return reply({
      source: "knowledge",
      choice: "knowledge",
      topic: resolvedTopic.canonical,
      searchQuery,
      confidence: decision?.confidence ?? null,
    });
  }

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
  const blocked = limited(request, { ...deps, bucket: deps.bucket ?? subjectBucket });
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
]);

/**
 * Open-ended cultural, mood, instrument, or "why/what makes" questions often
 * contain words like "night", "morning", "radio", or "folk" that would
 * otherwise hit `city`/`station` rules or a bare Wikipedia miss.
 * Route those to the warm companion model unless they ask for station facts
 * or an explicit Wikipedia fact list directly.
 */
function isOpenCultureQuestion(question: string): boolean {
  const q = question.toLowerCase().replace(/[’`]/g, "'");
  if (
    /\b(this station|this place|this city|bitrate|kbps|codec|frequency|what time|time is it|hour there|local time|local hour|where is this|what song|what track|now playing|facts?|trivia)\b/.test(
      q,
    )
  ) {
    return false;
  }
  return (
    /\b(vibe|mood|feel(?:s|ing)?|atmosphere|different|special|scene|history|tradition|instruments?|define[sd]?|compare|difference between|recommend|sounds? best|known for|typical|folk instruments|music scene)\b/.test(
      q,
    ) || /^\s*(?:why|how come|what makes|hi|hey|hello|good evening|good morning|good night)\b/.test(q)
  );
}

/**
 * When a companion reply discusses a place, genre, or instrument scene and
 * the model didn't return `find`, derive a safe catalog search from the
 * question or current station so the UI can show clickable BOARD → cards
 * without auto-playing or interrupting what's on air.
 */
function fallbackCompanionFind(
  question: string,
  facts: KeeperFacts,
): { query: string; label: string; country?: string } | undefined {
  const countryRaw = facts.station.country.trim().toLowerCase();
  const country = countryRaw && namedCountry(countryRaw) ? countryRaw : undefined;
  const q = question.toLowerCase();
  if (/\bfolk\b/.test(q)) {
    return { query: "folk", label: "folk", ...(country ? { country } : {}) };
  }
  const lang = facts.station.language?.split(",")[0]?.trim().toLowerCase();
  const cleanTag = facts.station.tags
    .map((tag) => tag.trim().toLowerCase())
    .find(
      (tag) =>
        tag.length >= 3 &&
        tag.length <= 24 &&
        !/^\d{4}s?$/i.test(tag) &&
        !/^(?:music|radio|hits|live|mostly music|talk)$/i.test(tag),
    );
  const query = cleanTag ?? lang;
  if (!query) return undefined;
  return { query, label: query, ...(country ? { country } : {}) };
}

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
 * Keeper prose provider chain: OpenAI (gpt-6-luna) first for lowest cost and
 * sharpest voice adherence, then Gemini (gemini-3.5-flash-lite), then the
 * Heuristics gateway, then OpenRouter's rotation.
 */
export function defaultKeeperComplete(env: NodeJS.ProcessEnv, fetchImpl: typeof fetch) {
  return async (system: string, user: string): Promise<string> => {
    if (hasOpenAiKey(env)) {
      try {
        const value = await completeOpenAiJson<{ answer?: string }>({
          system,
          user,
          timeoutMs: MODEL_TIMEOUT_MS,
          fetchImpl,
          env,
        });
        if (typeof value?.answer === "string" && value.answer.trim()) return value.answer;
      } catch {
        // fall through to Gemini
      }
    }
    // Gemini fallback: fast without hidden reasoning, and the gateway can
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

const FOLLOW_UP_MS = 3500;

/** A question about what was just talked about, answered from its article. */
async function answerFollowUp(
  question: string,
  about: KeeperAbout,
  facts: KeeperFacts,
  { env, fetchImpl, complete }: { env: NodeJS.ProcessEnv; fetchImpl: typeof fetch; complete?: KeeperDeps["complete"] },
) {
  const followUps = buildFollowUps({ kind: "followup", topic: about.topic, topicKind: about.kind, facts, question });
  const say = (answer: string, source: string, pageUrl?: string) =>
    reply({
      answer,
      state: "speaking",
      intent: `knowledge_${about.kind}`,
      basis: "knowledge",
      topic: about.topic,
      source,
      followUps,
      ...(pageUrl ? { pageUrl } : {}),
    });
  const snippet = await fetchKnowledgeSnippet(about.topic, about.kind, { fetchImpl });
  const passage = snippet ? await fetchArticleText(snippet.title, fetchImpl) : null;
  if (!snippet || !passage) {
    return say(`I haven’t got more on ${about.topic} in my notebook.`, "followup+fallback:nosource");
  }
  if (wantsMore(question)) {
    const more = moreAbout(passage, snippet.text);
    return say(more ?? `That’s all my notebook has on ${about.topic}.`, "followup+facts", snippet.pageUrl);
  }
  try {
    const ask = complete ?? defaultKeeperComplete(env, fetchImpl);
    const raw = await withTimeout(
      ask(FOLLOW_UP_PROMPT, JSON.stringify({ TOPIC: snippet.title, PASSAGE: passage, QUESTION: question })),
      FOLLOW_UP_MS,
    );
    const answer = clampWords(raw);
    if (answer && !/NOT_FOUND/.test(answer) && saidInSource(answer, `${snippet.title} ${passage}`)) {
      return say(answer, "followup+model", snippet.pageUrl);
    }
  } catch {
    // The article's own sentence is the fallback.
  }
  const own = sentenceAbout(question, passage);
  return say(own ?? `My notebook on ${about.topic} doesn’t say.`, own ? "followup+sentence" : "followup+fallback:unsaid", snippet.pageUrl);
}

/** Opens like a question about something, which the notebook or the facts answer. */
const ASKS = /^\s*(?:who|what|why|when|how|where|which|is |are |was |were |does |do |did |tell me|explain|know |heard of)/i;

/** A feeling or an occasion rather than a question: "I need something for a rainy drive". */
export function isWish(question: string) {
  return /^\s*(?:something|music for|songs for|i(?:'m| am) (?:feeling|in the mood)|i (?:feel|miss|need|want)|feeling|in the mood)/i.test(
    question.replace(/’/g, "'"),
  );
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

  // A named topic ("Who is Ilayaraja?", "what's fado?") is answered from its
  // Wikipedia article and labelled as such. Anything that smells of the air
  // right now — or of an injection — stays strictly on the station's facts.
  const strict = looksLikeInjection(parsed.question) || isNowPlayingQuestion(parsed.question);
  // A request to change what is playing is neither a topic nor an hour hop.
  // Older clients get an honest line; nothing is looked up and nothing tunes.
  const listening = strict ? null : interpretListening(parsed.question);
  const can = Array.isArray(parsed.raw.can) ? parsed.raw.can : [];
  const wish = isWish(parsed.question);
  // Questions go to the notebook; only a wish or a command is worth a decision.
  if (can.includes("act") && !strict && (wish || !ASKS.test(parsed.question))) {
    const decision = await decideKeeperAction(parsed.question, { env, fetchImpl });
    const said = (body: Partial<KeeperJson>) =>
      reply({ answer: VOICE.askingNow, state: "speaking", intent: "unknown", source: "model+act", ...body });
    const command = KEEPER_COMMANDS.find((name) => name === decision?.action);
    if (command) return said({ act: command });
    if (decision?.shelf && (wish || decision.action === "find")) {
      const place = parsed.question
        .match(/\b(?:from|in|to) (?:the )?([\p{L} ]+?)(?:\s+(?:radio\s+stations?|stations?|radios?|music))?[?.!]*$/iu)?.[1]
        ?.trim()
        .toLowerCase();
      const country = place && namedCountry(place) ? place : undefined;
      return said({ find: { query: decision.shelf, label: decision.shelf, ...(country ? { country } : {}) } });
    }
    if (wish) return said({ answer: VOICE.wishUnclear, source: "rules+wish" });
  }
  if (listening?.intent === "language_abroad" || listening?.intent === "city_music") {
    return reply({ answer: VOICE.askListeningChange, state: "speaking", intent: "unknown", source: "rules+listening" });
  }
  const about = strict ? null : parseAbout(parsed.raw.about);
  if (about && isFollowUp(parsed.question, about, facts.station.tags)) {
    return answerFollowUp(parsed.question, about, facts, { env, fetchImpl, complete: deps.complete });
  }
  const openCulture = !strict && isOpenCultureQuestion(parsed.question);
  const topic =
    strict || openCulture
      ? null
      : preservedListeningTopic(parsed.question) ?? extractTopic(parsed.question, facts.station.tags);
  if (topic) {
    const isStationPlace =
      foldName(topic.canonical) === foldName(facts.station.country) ||
      (Boolean(facts.city) && foldName(topic.canonical) === foldName(facts.city));
    const snippet =
      (isStationPlace
        ? await fetchKnowledgeSnippet(`Music of ${topic.canonical}`, "other", { fetchImpl })
        : null) ??
      (await fetchKnowledgeSnippet(topic.canonical, topic.kind, { fetchImpl }));
    const onAirArtist = facts.track?.artist ?? null;
    const named = subjectCandidate(facts.station.name, [facts.station.country, facts.city]);
    const onAirKey = onAirArtist ? (resolveAlias(onAirArtist) ?? foldName(onAirArtist)) : null;
    const topicKey = resolveAlias(topic.canonical) ?? foldName(topic.canonical);
    const stationLine =
      onAirKey && topicKey && onAirKey === topicKey
        ? `The station’s title names ${topic.canonical}.`
        : named && foldName(named) === foldName(topic.canonical)
          ? `The station’s name points to ${topic.canonical}. I can’t say what’s on air.`
          : undefined;
    const topicFollowUps = buildFollowUps({
      kind: "knowledge",
      topic: topic.canonical,
      topicKind: topic.kind,
      facts,
      question: parsed.question,
    });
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
          followUps: topicFollowUps,
          ...(snippet.image ? { image: snippet.image } : {}),
          ...(snippet.pageUrl ? { pageUrl: snippet.pageUrl } : {}),
        });
      }
    }
    const fallback = `I haven’t got ${topic.canonical} in my notebook. Not from this desk, anyway.`;
    // Wikipedia has it: its opening lines are a grounded answer.
    if (snippet) {
      return knowledge(leadSentences(snippet.text), "knowledge+snippet", {
        followUps: topicFollowUps,
        ...(snippet.image ? { image: snippet.image } : {}),
        ...(snippet.pageUrl ? { pageUrl: snippet.pageUrl } : {}),
      });
    }
    // No source, no answer: nothing is written from a model's memory.
    const tradition = findTraditionByTerm(topic.canonical);
    const missFollowUps = tradition
      ? sanitizeFollowUps([
          `Play ${tradition.label} stations`,
          ...(tradition.fallbacks[0] ? [`Play ${tradition.fallbacks[0]} radio`] : []),
        ])
      : undefined;
    return knowledge(fallback, "knowledge+fallback:nosource", missFollowUps?.length ? { followUps: missFollowUps } : {});
  }

  const routing = looksLikeInjection(parsed.question)
    ? { intent: "track" as KeeperIntent, source: "rules" }
    : await classifyKeeperQuestion(parsed.question, { env, fetchImpl });
  const local = answerLocally(routing.intent, facts);
  const stationFollowUps = buildFollowUps({ kind: "station", facts, question: parsed.question });
  const answerLocal = () =>
    reply({
      answer: local.text,
      state: "speaking",
      intent: routing.intent,
      source: `${routing.source}+facts`,
      followUps: stationFollowUps,
      ...(local.action ? { action: local.action } : {}),
    });

  // No title sent: the artist is unknowable, and no model may guess one.
  if (
    !openCulture &&
    (LOCAL_INTENTS.has(routing.intent) || (routing.intent === "artist" && !facts.track))
  ) {
    return answerLocal();
  }

  // Conversational, cultural, greeting, or mood questions use the warm
  // companion model, clearly tagged as Keeper's notebook — never the station's word.
  if (!strict && (openCulture || routing.intent === "unknown" || routing.intent === "off_topic")) {
    const history = sanitizeHistory(parsed.raw.history);
    try {
      const payload = JSON.stringify({
        FACTS: facts,
        ...(history.length ? { HISTORY: history } : {}),
        QUESTION: parsed.question,
      });
      const result = await completeCompanion(env, fetchImpl, payload, deps.complete);
      if (result) {
        const answer = clampWords(result.answer, KEEPER_COMPANION_WORDS);
        const check = validateKeeperAnswer(answer, { basis: "knowledge", question: parsed.question, facts });
        if (check.ok) {
          const followUps = buildFollowUps({
            kind: "companion",
            facts,
            question: parsed.question,
            modelFollowUps: result.followUps,
          });
          const find =
            can.includes("find")
              ? result.find ?? (openCulture ? fallbackCompanionFind(parsed.question, facts) : undefined)
              : undefined;
          return reply({
            answer,
            state: "speaking",
            intent: routing.intent,
            basis: "knowledge",
            source: `${routing.source}+companion`,
            followUps,
            ...(find ? { find } : {}),
          });
        }
      }
    } catch {
      // Fall through to the honest local line with helpful next sparks.
    }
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
      followUps: stationFollowUps,
    });
  } catch {
    return answerLocal();
  }
}
