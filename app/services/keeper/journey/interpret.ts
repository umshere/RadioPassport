import { isNowPlayingQuestion, looksLikeInjection, type KeeperTopic } from "~/components/keeper/keeperTopic";
import { languageCodes, namedCountry } from "./station";

export type JourneyChoice = "language_abroad" | "city_music";
export type ListeningIntent = {
  intent: JourneyChoice | "return" | "existing_answer" | "pass_through";
  language?: string;
  excludeCountry?: string;
};

export function confident(value: unknown): boolean {
  return typeof value === "number" && value >= 0.6 && value <= 1;
}

function phrase(question: string): string {
  return question.toLowerCase().replace(/[’`]/g, "'").replace(/[,.!?]+/g, " ")
    .replace(/\s+/g, " ").trim().replace(/^(?:please |can you |could you )/, "").replace(/ please$/, "");
}

/** For the receiving Ask path, before its single-word genre fallback. */
export function preservedListeningTopic(question: string): KeeperTopic | null {
  const text = phrase(question);
  return /^(?:tell me (?:more )?about |what(?:'s| is) |about )?city pop$/.test(text)
    ? { text: "city pop", canonical: "city pop", kind: "genre" }
    : null;
}

const sameCity = "(?:(?:stay in |keep )?(?:the )?same city|stay in this city)";
const music = "(?:less (?:talk|talking|speech)|more music|mostly music)";
const localMusic = new RegExp(`^(?:${sameCity} (?:but )?${music}|${music} in (?:the same|this) city)$`);

// Match the whole request. An extra place, negation, format or second
// language is a condition we cannot discard to make a single pilot choice.
const abroad = /^(?:keep |play |find |give me )?(?:the )?([\p{L} -]+?) (?:but )?(?:take me |from )?(?:abroad|overseas|(?:in |to )?(?:another|a different) country|(?:outside|not in|except) (?:the )?([\p{L} ]+))$/u;

export function interpretListening(
  question: string,
  { originLanguages = [] }: { originLanguages?: readonly string[] } = {},
): ListeningIntent {
  const text = phrase(question);
  if (looksLikeInjection(question) || isNowPlayingQuestion(text)) return { intent: "existing_answer" };
  if (/^(?:take me back|go back|return)(?: to (?:my |the )?(?:original|previous) station)?$/.test(text)) {
    return { intent: "return" };
  }
  if (localMusic.test(text)) return { intent: "city_music" };

  const parts = text.match(abroad);
  if (parts) {
    const [, requested = "", country] = parts;
    const same = /^(?:same|this|current) language$/.test(requested);
    const options = languageCodes(same ? originLanguages : [requested]);
    const excludeCountry = country && namedCountry(country);
    if ((same || options.length === 1) && (!country || excludeCountry)) {
      return {
        intent: "language_abroad",
        ...(options.length === 1 ? { language: options[0] } : {}),
        ...(excludeCountry ? { excludeCountry } : {}),
      };
    }
  }
  return { intent: "pass_through" };
}

const AMBIGUOUS = /^(?:take me somewhere (?:different|else)|(?:play |try |give me )?something (?:different|else)|change (?:the )?station|switch stations?)$/;

/** A plain "something else": the only request a model may decide. */
export function isAmbiguousChange(question: string): boolean {
  return AMBIGUOUS.test(phrase(question));
}

/** Only ambiguous, unconstrained changes are eligible for a model decision.
 * Pass the unmodified question so facts, topics and unsupported adjustments
 * stay on their existing path. A model cannot supply destinations or slots. */
export function mergeListeningChoice(
  rules: ListeningIntent,
  model: { choice: unknown; confidence: unknown } | null = null,
  question = "",
): ListeningIntent {
  if (rules.intent !== "pass_through" || rules.language || rules.excludeCountry) return rules;
  if (!model || !confident(model.confidence)) return rules;
  if (model.choice !== "language_abroad" && model.choice !== "city_music") return rules;
  return isAmbiguousChange(question) ? { intent: model.choice } : rules;
}
