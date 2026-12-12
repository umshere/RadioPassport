import { json } from "@remix-run/node";
import { isNowPlayingQuestion, looksLikeInjection } from "~/components/keeper/keeperTopic";
import { CURATED_FORMATS } from "~/data/curatedFormats";
import { stationLabelsFor, STATION_LABEL_MIN_CONFIDENCE } from "~/services/catalog/stationLabels.server";
import { trimEnv } from "~/services/ai/completeFallback";
import { CURATED_STATIONS } from "~/utils/curatedStations";
import type { Station } from "~/types/radio";
import { isKeeperJourneyEnabled } from "./flag.server";
import {
  interpretListening,
  isAmbiguousChange,
  matchJourney,
  mergeListeningChoice,
  preservedListeningTopic,
  toJourneyStation,
  type JourneyChoice,
  type JourneyFormat,
  type ListeningIntent,
} from "./journey";
import { languageCodes } from "./journey/station";
import { JEV_MODEL, JEV_TIMEOUT_MS, JEV_URL } from "./jev.server";
import { reservePaidCall, type BudgetStore } from "./journeyBudget.server";
import { clientKey, keeperBucket, type TokenBucket } from "./rateLimit.server";

/** POST /api/keeper/journey, contract version 1. It names a station; it never plays one. */

const BODY_MAX = 8 * 1024;
const QUESTION_MAX = 200;
const EXCLUDED_MAX = 8;
const KEYS = new Set(["v", "originId", "question", "choice", "language", "excludedIds"]);
const CHOICES = new Set<string>(["language_abroad", "city_music"]);

export type JourneyDeps = {
  env?: NodeJS.ProcessEnv;
  fetchImpl?: typeof fetch;
  bucket?: TokenBucket;
  now?: () => number;
  /** No store, no paid call. Production wires none in the pilot. */
  budget?: BudgetStore | null;
  catalog?: readonly Station[];
  formats?: Readonly<Record<string, JourneyFormat | undefined>>;
  timeoutMs?: number;
};

function reply(body: object, status = 200, headers?: HeadersInit) {
  return json(body, { status, headers: { "Cache-Control": "no-store", ...headers } });
}

const bad = () => reply({ error: "bad_request" }, 400);

function labelFormats(catalog: readonly Station[]): Record<string, JourneyFormat> {
  const formats: Record<string, JourneyFormat> = {};
  for (const station of catalog) {
    // The reader already drops anything under its confidence floor.
    const format = CURATED_FORMATS[station.uuid] ?? stationLabelsFor(station.uuid)?.format;
    if (format) formats[station.uuid] = { format, confidence: STATION_LABEL_MIN_CONFIDENCE };
  }
  return formats;
}

/** A raced, never aborted, choice between the two journeys. Null on anything unusual. */
async function askModel(question: string, apiKey: string, fetchImpl: typeof fetch, timeoutMs: number) {
  let timer: ReturnType<typeof setTimeout> | undefined;
  const timeout = new Promise<null>((resolve) => {
    timer = setTimeout(() => resolve(null), timeoutMs);
  });
  const call = (async () => {
    const response = await fetchImpl(JEV_URL, {
      method: "POST",
      headers: { "Content-Type": "application/json", Authorization: `Bearer ${apiKey}` },
      body: JSON.stringify({
        model: JEV_MODEL,
        state: { setting: "A radio listener asks to change what they hear.", question },
        questions: {
          choice: {
            type: "choice",
            instructions: "What change does the listener want?",
            criteria: {
              language_abroad: "The same language from another country",
              city_music: "A music station in the same city",
              neither: "Anything else, or unclear",
            },
          },
        },
      }),
    });
    if (!response.ok) return null;
    const payload = (await response.json()) as { answers?: { choice?: { choice?: unknown; confidence?: unknown } } };
    const answer = payload.answers?.choice;
    return answer ? { choice: answer.choice, confidence: answer.confidence } : null;
  })().catch(() => null);
  try {
    return await Promise.race([call, timeout]);
  } finally {
    if (timer) clearTimeout(timer);
  }
}

export async function handleKeeperJourney(request: Request, deps: JourneyDeps = {}) {
  const env = deps.env ?? process.env;
  if (request.method !== "POST") return reply({ error: "method_not_allowed" }, 405);
  if (!isKeeperJourneyEnabled(env)) return reply({ error: "keeper_off" }, 404);
  if (Number(request.headers.get("content-length") ?? 0) > BODY_MAX) return bad();

  let body: Record<string, unknown>;
  try {
    const text = await request.text();
    if (text.length > BODY_MAX) return bad();
    const raw = JSON.parse(text) as unknown;
    if (!raw || typeof raw !== "object" || Array.isArray(raw)) return bad();
    body = raw as Record<string, unknown>;
  } catch {
    return bad();
  }

  // Anything outside the contract (a URL, history, an id of the listener) is refused.
  if (Object.keys(body).some((key) => !KEYS.has(key)) || body.v !== 1) return bad();
  const catalog = deps.catalog ?? CURATED_STATIONS;
  const known = new Map(catalog.map((station) => [station.uuid, station]));
  const origin = typeof body.originId === "string" ? known.get(body.originId) : undefined;
  if (!origin) return bad();
  if ((body.question === undefined) === (body.choice === undefined)) return bad();

  let question = "";
  if (body.question !== undefined) {
    if (typeof body.question !== "string") return bad();
    if (body.question.trim().length > QUESTION_MAX) return bad();
    question = body.question.replace(/\s+/g, " ").trim();
    if (!question) return bad();
  } else if (typeof body.choice !== "string" || !CHOICES.has(body.choice)) {
    return bad();
  }
  const language = body.language;
  if (language !== undefined && (typeof language !== "string" || languageCodes([language])[0] !== language)) return bad();
  const excluded = body.excludedIds === undefined ? [] : body.excludedIds;
  if (
    !Array.isArray(excluded) ||
    excluded.length > EXCLUDED_MAX ||
    new Set(excluded).size !== excluded.length ||
    !excluded.every((id): id is string => typeof id === "string" && known.has(id))
  ) {
    return bad();
  }

  const taken = (deps.bucket ?? keeperBucket).take(clientKey(request), deps.now?.());
  if (!taken.ok) {
    return reply({ error: "rate_limited" }, 429, { "Retry-After": String(Math.ceil(taken.retryAfterMs / 1000)) });
  }

  const from = toJourneyStation(origin);
  const pass = () => reply({ v: 1, originId: origin.uuid, status: "pass_through", intent: "existing_answer" });

  let listening: ListeningIntent;
  if (question) {
    // The air right now, an injection or a named topic belong to Ask.
    if (looksLikeInjection(question) || isNowPlayingQuestion(question) || preservedListeningTopic(question)) return pass();
    listening = interpretListening(question, { originLanguages: from.languages });
    const apiKey = trimEnv(env.TYPESAFE_API_KEY);
    // Only a plainly ambiguous change can be decided by a model; everything else never pays.
    if (listening.intent === "pass_through" && isAmbiguousChange(question)) {
      // A rematch (excludedIds) was already interpreted once; it never pays again.
      if (apiKey && language === undefined && !excluded.length && (await reservePaidCall(deps.budget))) {
        const model = await askModel(question, apiKey, deps.fetchImpl ?? fetch, deps.timeoutMs ?? JEV_TIMEOUT_MS);
        listening = mergeListeningChoice(listening, model, question);
      }
      // A language sent back is the listener's answer to that question; it settles it.
      if (listening.intent === "pass_through" && typeof language === "string" && from.languages.includes(language)) {
        listening = { ...listening, intent: "language_abroad" };
      }
      // Unpaid or still unsure: ask the listener. Handing this on to Ask would let
      // Ask pay for it outside this route's budget.
      if (listening.intent === "pass_through") {
        return from.languages.length
          ? reply({ v: 1, originId: origin.uuid, status: "clarify", intent: "language_abroad", options: from.languages })
          : pass();
      }
    }
  } else {
    listening = { intent: body.choice as JourneyChoice };
  }
  if (listening.intent !== "language_abroad" && listening.intent !== "city_music") return pass();
  // The words and the field must agree; neither silently wins.
  if (language !== undefined && listening.language && language !== listening.language) return bad();

  return reply(
    matchJourney({
      origin: from,
      choice: listening.intent,
      language: (language as string | undefined) ?? listening.language,
      excludeCountry: listening.excludeCountry,
      catalog: catalog.map(toJourneyStation),
      excludedIds: excluded,
      formats: deps.formats ?? labelFormats(catalog),
    }),
  );
}
