import { createGeminiDecision, type DecisionQuestion } from "~/services/ai/geminiDecision.server";

export type QualityGateResult =
  | { ok: true; skipped?: true }
  | { ok: false; reason: "ungrounded" | "off_topic" | "flat_voice" };

const GATE_TIMEOUT_MS = 1800;

const QUALITY_QUESTIONS: Record<string, DecisionQuestion> = {
  grounded: {
    type: "noul",
    instructions:
      "Is every concrete claim, name, number, and date in FACT strictly supported by SNIPPET without inventing anything?",
    criteria: {
      true_description: "Every claim in FACT is clearly supported by SNIPPET.",
      false_description: "FACT adds, exaggerates, or invents something not in SNIPPET.",
    },
  },
  music_or_cultural: {
    type: "noul",
    instructions:
      "Does FACT tell something genuinely interesting about music, song traditions, artists, instruments, cinema music, radio, or distinctive local culture (rather than dry population/geography stats)?",
    criteria: {
      true_description: "Vivid musical, artistic, radio, or distinctive cultural detail.",
      false_description: "Dry administrative, demographic, or generic encyclopedia filler.",
    },
  },
  warm_voice: {
    type: "noul",
    instructions:
      "Does FACT read like a warm, crisp, observant single sentence a friend would repeat — rather than a robotic caption or promotional blurb?",
    criteria: {
      true_description: "Natural, warm, memorable one-sentence note.",
      false_description: "Robotic, overly formal, repetitive, or brochure-like wording.",
    },
  },
};

/**
 * One-shot Gemini Decision 2 quality gate for Keeper facts.
 * Zero output tokens; fails open when no key is set or on timeout/error.
 */
export async function checkFactQuality(options: {
  topic: string;
  kind: string;
  snippet: string;
  fact: string;
  env?: NodeJS.ProcessEnv;
  fetchImpl?: typeof fetch;
}): Promise<QualityGateResult> {
  const answers = await createGeminiDecision({
    input: JSON.stringify({
      TOPIC: options.topic,
      KIND: options.kind,
      SNIPPET: options.snippet.slice(0, 1200),
      FACT: options.fact,
    }),
    questions: QUALITY_QUESTIONS,
    env: options.env,
    fetchImpl: options.fetchImpl,
    timeoutMs: GATE_TIMEOUT_MS,
  });
  if (!answers) return { ok: true, skipped: true };

  const grounded = answers.grounded;
  if (grounded?.type === "noul" && grounded.confidence >= 0.5 && grounded.noul < 0.45) {
    return { ok: false, reason: "ungrounded" };
  }
  const cultural = answers.music_or_cultural;
  if (cultural?.type === "noul" && cultural.confidence >= 0.55 && cultural.noul < 0.35) {
    return { ok: false, reason: "off_topic" };
  }
  const voice = answers.warm_voice;
  if (voice?.type === "noul" && voice.confidence >= 0.55 && voice.noul < 0.35) {
    return { ok: false, reason: "flat_voice" };
  }
  return { ok: true };
}
