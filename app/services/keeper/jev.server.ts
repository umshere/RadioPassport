import {
  isKeeperIntent,
  KEEPER_INTENT_CRITERIA,
  ruleClassify,
  type KeeperIntent,
} from "~/components/keeper/keeperIntent";
import { hasGeminiKey, trimEnv } from "~/services/ai/completeFallback";
import { createGeminiDecision } from "~/services/ai/geminiDecision.server";

/**
 * TypeSafe System One — Jev — as the keeper's router. Wire format per
 * https://docs.typesafe.ai/api.md (checked 2026-09-28):
 *
 *   POST https://api.typesafe.ai/v1/systemone
 *   Authorization: Bearer <TYPESAFE_API_KEY>
 *   { "model": "jev-latest", "state": <string|object>,
 *     "questions": { "<id>": { "type": "choice", "instructions": "…",
 *                               "criteria": { "<option>": "<description>" } } } }
 *   → { "model": "jev-1.x", "answers": { "<id>": { "type": "choice",
 *        "choice": "<option>", "probabilities": {…}, "confidence": 0.82 } },
 *       "usage": {…} }
 *
 * Everything Jev-specific lives in `jevDecide()`; if the wire format moves,
 * that is the one function to change. The key is read server-side only and
 * never logged or echoed.
 */
export const JEV_URL = "https://api.typesafe.ai/v1/systemone";
export const JEV_MODEL = "jev-latest";
export const JEV_TIMEOUT_MS = 1200;
/** Below this, Jev's pick yields to the keyword rules when they have one. */
export const JEV_MIN_CONFIDENCE = 0.35;

export type JevDecision = {
  intent: KeeperIntent;
  confidence: number | null;
};

export function jevRequestBody(question: string) {
  return {
    model: JEV_MODEL,
    state: {
      setting:
        "A listener is hearing a live radio station in another city and asks the station's keeper a question.",
      question,
    },
    questions: {
      intent: {
        type: "choice",
        instructions:
          "What is the listener asking the keeper about? Pick the closest option.",
        criteria: KEEPER_INTENT_CRITERIA,
      },
    },
  };
}

/** One Jev call. Throws on any failure; the caller decides the fallback. */
export async function jevDecide(
  question: string,
  options: { apiKey: string; fetchImpl?: typeof fetch },
): Promise<JevDecision> {
  const fetchImpl = options.fetchImpl ?? fetch;
  const response = await fetchImpl(JEV_URL, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      Authorization: `Bearer ${options.apiKey}`,
    },
    body: JSON.stringify(jevRequestBody(question)),
  });
  if (!response.ok) {
    // Status only: the body may echo request details.
    throw new Error(`jev ${response.status}`);
  }
  const payload = (await response.json()) as {
    answers?: { intent?: { choice?: unknown; confidence?: unknown } };
  };
  const answer = payload.answers?.intent;
  if (!answer || !isKeeperIntent(answer.choice)) {
    throw new Error("jev returned no usable choice");
  }
  const confidence =
    typeof answer.confidence === "number" && Number.isFinite(answer.confidence)
      ? answer.confidence
      : null;
  return { intent: answer.choice, confidence };
}

/* ---- Trial: a second opinion from Gemini Decision 1 when Jev is unsure ---- */

export const GEMINI_DECIDE_URL = "https://generativelanguage.googleapis.com/v1beta/decisions";
/** Jev's misses in the trial all sat below this (scripts/poc/decisions-compare.md). */
export const SECOND_OPINION_BELOW = 0.5;
export const SECOND_OPINION_TIMEOUT_MS = 800;

/**
 * Off by default. Gemini's free tier may use what it is sent to improve Google's
 * products, so turning this on sends some listeners' questions there.
 */
export function isSecondOpinionEnabled(env: NodeJS.ProcessEnv = process.env): boolean {
  return ["1", "true", "on", "yes"].includes((env.KEEPER_SECOND_OPINION ?? "").trim().toLowerCase());
}

/** Gemini's pick, or null when it is unsure, slow or unusable. Raced, never aborted. */
async function geminiSecondOpinion(
  question: string,
  options: { apiKey: string; fetchImpl?: typeof fetch },
): Promise<JevDecision | null> {
  const { state, questions } = jevRequestBody(question);
  const call = (async () => {
    const response = await (options.fetchImpl ?? fetch)(GEMINI_DECIDE_URL, {
      method: "POST",
      headers: { "Content-Type": "application/json", "x-goog-api-key": options.apiKey },
      body: JSON.stringify({ model: "gemini-decision-1", input: JSON.stringify(state), questions }),
    });
    if (!response.ok) return null;
    const payload = (await response.json()) as {
      answers?: { intent?: { choice?: unknown; confidence?: unknown } };
    };
    const { choice, confidence } = payload.answers?.intent ?? {};
    if (!isKeeperIntent(choice) || typeof confidence !== "number") return null;
    return confidence >= SECOND_OPINION_BELOW ? { intent: choice, confidence } : null;
  })().catch(() => null);
  let timer: ReturnType<typeof setTimeout> | undefined;
  const timeout = new Promise<null>((resolve) => {
    timer = setTimeout(() => resolve(null), SECOND_OPINION_TIMEOUT_MS);
  });
  try {
    return await Promise.race([call, timeout]);
  } finally {
    clearTimeout(timer);
  }
}

export type KeeperRouting = {
  intent: KeeperIntent;
  source: "jev" | "rules" | "gemini";
  confidence: number | null;
};

/**
 * Classify a question: Jev when a key is set and it answers within
 * JEV_TIMEOUT_MS, else the keyword rules. The Jev request is raced, never
 * aborted — a late reply is simply ignored.
 */
export async function classifyKeeperQuestion(
  question: string,
  options: {
    env?: NodeJS.ProcessEnv;
    fetchImpl?: typeof fetch;
    timeoutMs?: number;
  } = {},
): Promise<KeeperRouting> {
  const env = options.env ?? process.env;
  const rules: KeeperRouting = {
    intent: ruleClassify(question),
    source: "rules",
    confidence: null,
  };
  const apiKey = trimEnv(env.TYPESAFE_API_KEY);
  if (!apiKey) {
    if (!hasGeminiKey(env)) return rules;
    const answers = await createGeminiDecision({
      input: JSON.stringify({
        setting:
          "A listener is hearing a live radio station in another city and asks the station's keeper a question.",
        question,
      }),
      questions: {
        intent: {
          type: "choice",
          instructions:
            "What is the listener asking the keeper about? Pick the closest option.",
          criteria: KEEPER_INTENT_CRITERIA,
        },
      },
      env,
      fetchImpl: options.fetchImpl,
      timeoutMs: options.timeoutMs ?? JEV_TIMEOUT_MS,
    });
    const choiceAns = answers?.intent;
    if (choiceAns?.type !== "choice" || !isKeeperIntent(choiceAns.choice)) return rules;
    if (choiceAns.confidence < JEV_MIN_CONFIDENCE && rules.intent !== "unknown") {
      return rules;
    }
    return { intent: choiceAns.choice, source: "gemini", confidence: choiceAns.confidence };
  }
  let timer: ReturnType<typeof setTimeout> | undefined;
  const timeout = new Promise<null>((resolve) => {
    timer = setTimeout(() => resolve(null), options.timeoutMs ?? JEV_TIMEOUT_MS);
  });
  try {
    const decision = await Promise.race([
      jevDecide(question, { apiKey, fetchImpl: options.fetchImpl }).catch(() => null),
      timeout,
    ]);
    if (!decision) return rules;
    const geminiKey = trimEnv(env.GEMINI_API_KEY);
    if (
      decision.confidence !== null &&
      decision.confidence < SECOND_OPINION_BELOW &&
      geminiKey &&
      isSecondOpinionEnabled(env)
    ) {
      const second = await geminiSecondOpinion(question, { apiKey: geminiKey, fetchImpl: options.fetchImpl });
      if (second) return { intent: second.intent, source: "gemini", confidence: second.confidence };
    }
    if (
      decision.confidence !== null &&
      decision.confidence < JEV_MIN_CONFIDENCE &&
      rules.intent !== "unknown"
    ) {
      return rules;
    }
    return { intent: decision.intent, source: "jev", confidence: decision.confidence };
  } finally {
    if (timer) clearTimeout(timer);
  }
}

/* ---- The home's "Ask me anything": what does a new arrival want? ---- */

export const HOME_ASK_CRITERIA = {
  how_it_works: "Asks what Elsewhere is or how it works or where to start",
  passport: "Asks about the passport, stamps or what they are for",
  free: "Asks about price, cost, subscription or whether it is free",
  knowledge: "Asks who an artist, singer or composer is, or what a music genre, instrument or song is",
  hour_hop: "Wants to hear somewhere at a time of day (morning, evening, night) with no named place, language or genre",
  surprise: "Wants the keeper to choose for them, a random or surprise pick",
  search: "Names a place, language, genre, mood or station to look for",
} as const;
export type HomeAskChoice = keyof typeof HOME_ASK_CRITERIA;
export const HOME_ASK_HOURS = ["Dawn", "Midday", "Dusk", "Night", "none"] as const;

export type HomeAskDecision = {
  choice: HomeAskChoice;
  hour: "Dawn" | "Midday" | "Dusk" | "Night" | null;
  confidence: number | null;
};

export function jevHomeRequestBody(question: string) {
  return {
    model: JEV_MODEL,
    state: {
      setting:
        "A new listener has just arrived at a live radio site and asks the keeper, a clerk at the desk, one thing before anything is playing.",
      question,
    },
    questions: {
      choice: {
        type: "choice",
        instructions: "What does the listener want? Pick the closest option.",
        criteria: HOME_ASK_CRITERIA,
      },
      hour: {
        type: "choice",
        instructions:
          "If they want a time of day, which one (Dawn is morning, Midday is daytime, Dusk is evening)? Otherwise none.",
        criteria: {
          Dawn: "Morning, sunrise, early",
          Midday: "Afternoon, noon, daytime",
          Dusk: "Evening, sunset",
          Night: "Night, late, midnight",
          none: "No time of day asked",
        },
      },
    },
  };
}

/** Jev for the home ask; null on a missing key, a timeout or any failure (the rules answer then). */
export async function decideHomeAsk(
  question: string,
  options: { env?: NodeJS.ProcessEnv; fetchImpl?: typeof fetch; timeoutMs?: number } = {},
): Promise<HomeAskDecision | null> {
  const env = options.env ?? process.env;
  const apiKey = trimEnv(env.TYPESAFE_API_KEY);
  if (!apiKey) {
    if (!hasGeminiKey(env)) return null;
    const answers = await createGeminiDecision({
      input: JSON.stringify({
        setting:
          "A new listener has just arrived at a live radio site and asks the keeper, a clerk at the desk, one thing before anything is playing.",
        question,
      }),
      questions: {
        choice: {
          type: "choice",
          instructions: "What does the listener want? Pick the closest option.",
          criteria: HOME_ASK_CRITERIA,
        },
        hour: {
          type: "choice",
          instructions:
            "If they want a time of day, which one (Dawn is morning, Midday is daytime, Dusk is evening)? Otherwise none.",
          criteria: {
            Dawn: "Morning, sunrise, early",
            Midday: "Afternoon, noon, daytime",
            Dusk: "Evening, sunset",
            Night: "Night, late, midnight",
            none: "No time of day asked",
          },
        },
      },
      env,
      fetchImpl: options.fetchImpl,
      timeoutMs: options.timeoutMs ?? JEV_TIMEOUT_MS,
    });
    const choiceAns = answers?.choice;
    const hourAns = answers?.hour;
    if (choiceAns?.type !== "choice" || !(choiceAns.choice in HOME_ASK_CRITERIA)) return null;
    const hour = hourAns?.type === "choice" ? hourAns.choice : null;
    return {
      choice: choiceAns.choice as HomeAskChoice,
      hour: hour === "Dawn" || hour === "Midday" || hour === "Dusk" || hour === "Night" ? hour : null,
      confidence: typeof choiceAns.confidence === "number" && Number.isFinite(choiceAns.confidence) ? choiceAns.confidence : null,
    };
  }
  const fetchImpl = options.fetchImpl ?? fetch;
  let timer: ReturnType<typeof setTimeout> | undefined;
  const timeout = new Promise<null>((resolve) => {
    timer = setTimeout(() => resolve(null), options.timeoutMs ?? JEV_TIMEOUT_MS);
  });
  const call = (async () => {
    const response = await fetchImpl(JEV_URL, {
      method: "POST",
      headers: { "Content-Type": "application/json", Authorization: `Bearer ${apiKey}` },
      body: JSON.stringify(jevHomeRequestBody(question)),
    });
    if (!response.ok) throw new Error(`jev ${response.status}`);
    const payload = (await response.json()) as {
      answers?: Record<string, { choice?: unknown; confidence?: unknown } | undefined>;
    };
    const choice = payload.answers?.choice?.choice;
    if (typeof choice !== "string" || !(choice in HOME_ASK_CRITERIA)) throw new Error("no choice");
    const hour = payload.answers?.hour?.choice;
    const confidence = payload.answers?.choice?.confidence;
    return {
      choice: choice as HomeAskChoice,
      hour: hour === "Dawn" || hour === "Midday" || hour === "Dusk" || hour === "Night" ? hour : null,
      confidence: typeof confidence === "number" && Number.isFinite(confidence) ? confidence : null,
    } satisfies HomeAskDecision;
  })().catch(() => null);
  try {
    return await Promise.race([call, timeout]);
  } finally {
    if (timer) clearTimeout(timer);
  }
}
