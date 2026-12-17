import { hasGeminiKey, trimEnv } from "~/services/ai/completeFallback";

export const GEMINI_DECISION_URL =
  "https://generativelanguage.googleapis.com/v1beta/decisions";
export const DEFAULT_GEMINI_DECISION_MODEL = "gemini-decision-2";
export const GEMINI_DECISION_TIMEOUT_MS = 1500;

export type DecisionQuestion =
  | {
      type: "noul";
      instructions: string;
      criteria?: {
        true_description?: string;
        false_description?: string;
      };
    }
  | {
      type: "choice";
      instructions: string;
      criteria: Record<string, string>;
    }
  | {
      type: "score";
      instructions: string;
      criteria: string[];
    };

export type DecisionAnswer =
  | {
      type: "noul";
      noul: number;
      confidence: number;
    }
  | {
      type: "choice";
      choice: string;
      probabilities: Record<string, number>;
      confidence: number;
    }
  | {
      type: "score";
      score: number;
      probabilities: Record<string, number>;
      confidence: number;
    };

export function getGeminiDecisionModel(env: NodeJS.ProcessEnv = process.env): string {
  return trimEnv(env.GEMINI_DECISION_MODEL) || DEFAULT_GEMINI_DECISION_MODEL;
}

/**
 * Evaluate one or more structured decision questions against a shared input via
 * the Gemini Decisions API. Uses Promise.race (never AbortController.abort) and
 * returns null on missing key, error, or timeout.
 */
export async function createGeminiDecision(options: {
  input: string;
  questions: Record<string, DecisionQuestion>;
  env?: NodeJS.ProcessEnv;
  fetchImpl?: typeof fetch;
  timeoutMs?: number;
  model?: string;
}): Promise<Record<string, DecisionAnswer> | null> {
  const env = options.env ?? process.env;
  if (!hasGeminiKey(env)) return null;
  const apiKey = trimEnv(env.GEMINI_API_KEY);
  if (!apiKey) return null;

  const model = options.model ?? getGeminiDecisionModel(env);
  const fetchImpl = options.fetchImpl ?? fetch;
  const timeoutMs = options.timeoutMs ?? GEMINI_DECISION_TIMEOUT_MS;
  const url = `${GEMINI_DECISION_URL}?key=${encodeURIComponent(apiKey)}`;

  let timer: ReturnType<typeof setTimeout> | undefined;
  const timeout = new Promise<null>((resolve) => {
    timer = setTimeout(() => resolve(null), timeoutMs);
  });

  const call = fetchImpl(url, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      model,
      input: options.input,
      questions: options.questions,
    }),
  })
    .then(async (response) => {
      if (!response.ok) return null;
      const payload = (await response.json().catch(() => null)) as {
        answers?: unknown;
      } | null;
      if (!payload || !payload.answers || typeof payload.answers !== "object" || Array.isArray(payload.answers)) {
        return null;
      }
      return payload.answers as Record<string, DecisionAnswer>;
    })
    .catch(() => null);

  try {
    return await Promise.race([call, timeout]);
  } finally {
    if (timer) clearTimeout(timer);
  }
}
