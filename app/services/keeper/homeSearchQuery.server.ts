import { KEEPER_ROUTES } from "~/components/home/keeperRoute";
import { foldName } from "~/components/keeper/keeperAliases";
import { findTraditionByTerm } from "~/data/regionalTraditions";
import type { KeeperTopicKind } from "~/components/keeper/keeperTopic";
import { hasGeminiKey } from "~/services/ai/completeFallback";
import { createGeminiDecision } from "~/services/ai/geminiDecision.server";

export const SHELF_CRITERIA: Record<string, string> = {
  malayalam: "Malayalam / Kerala music, playback singers, or radio",
  tamil: "Tamil / Chennai / Tamil Nadu music, film songs, or composers",
  hindi: "Hindi / Mumbai / Bollywood music or singers",
  telugu: "Telugu film music or Tollywood artists",
  kannada: "Kannada film music or Bengaluru / Karnataka artists",
  punjabi: "Punjabi / bhangra music or singers",
  bengali: "Bengali / Kolkata music or Rabindra Sangeet",
  carnatic: "South Indian Carnatic classical music",
  bollywood: "Classic or modern Bollywood film music",
  arabic: "Arabic / Levantine / Egyptian / Lebanese singers and music",
  fado: "Portuguese fado singers or Lisbon music",
  portuguese: "Portuguese or Lusophone music",
  flamenco: "Spanish flamenco music",
  spanish: "Spanish-language music",
  latin: "Latin American salsa, cumbia, tango, bossa nova, or samba",
  french: "French chanson or French-language music",
  japanese: "Japanese city pop, J-pop, anime, or Tokyo music",
  korean: "Korean K-pop or indie music",
  jazz: "Jazz musicians, bands, or scenes",
  classical: "Western classical composers, orchestras, or opera",
  blues: "Blues musicians or Delta/Chicago blues",
  rock: "Rock, indie, alternative, or classic rock bands",
  pop: "Pop singers or synth-pop acts",
  reggae: "Jamaican reggae, dub, or ska",
  afrobeats: "Nigerian / West African Afrobeats or Afrobeat",
  folk: "Traditional, acoustic, or regional folk music",
  country: "Country, Americana, or bluegrass",
  electronic: "Electronic, ambient, house, or techno artists",
  soul: "Soul, R&B, funk, or gospel artists",
  none: "No clear regional language or musical genre applies",
};

const KEYWORD_FALLBACKS: Array<[RegExp, string]> = [
  [/\b(kerala|malayalam|kochi|trivandrum|thiruvananthapuram|mappila)\b/i, "malayalam"],
  [/\b(tamil|chennai|kollywood|madras)\b/i, "tamil"],
  [/\b(hindi|bollywood|mumbai)\b/i, "hindi"],
  [/\b(telugu|tollywood|hyderabad)\b/i, "telugu"],
  [/\b(kannada|bengaluru|bangalore|karnataka)\b/i, "kannada"],
  [/\b(punjabi|bhangra|lahore|chandigarh)\b/i, "punjabi"],
  [/\b(bengali|kolkata|calcutta)\b/i, "bengali"],
  [/\b(carnatic|hindustani|indian playback|indian classical|indian film)\b/i, "india"],
  [/\b(fado|lisbon|alfama)\b/i, "fado"],
  [/\b(portug|cape verde|morna)\b/i, "portuguese"],
  [/\b(leban|egypt|cairo|beirut|arab|fairuz|umm kulthum)\b/i, "arabic"],
  [/\b(jamaica|reggae|dub|marley|ska)\b/i, "reggae"],
  [/\b(brazil|samba|bossa|rio)\b/i, "brazil"],
  [/\b(flamenco|andalus|seville)\b/i, "flamenco"],
  [/\b(afrobeat|lagos|nigeria|ghana|highlife)\b/i, "afrobeats"],
  [/\b(jazz)\b/i, "jazz"],
  [/\b(classical|symphony|orchestra|opera|baroque)\b/i, "classical"],
  [/\b(rock|grunge|metal|punk)\b/i, "rock"],
];

function matchCuratedRouteQuery(topic: string): string | null {
  const wanted = foldName(topic);
  if (!wanted) return null;
  for (const route of KEEPER_ROUTES) {
    const labelKey = foldName(route.label);
    const idKey = foldName(route.id);
    if (
      wanted === labelKey ||
      wanted === idKey ||
      wanted.includes(labelKey) ||
      labelKey.includes(wanted)
    ) {
      if (route.group === "malayalam") return "malayalam";
      const firstStop = route.stops[0]?.station;
      const lang = firstStop?.language?.split(",")[0]?.trim().toLowerCase() ?? "";
      if (lang && lang !== "english") return lang;
      if (route.group === "indian-film") return "hindi";
      const tag = firstStop?.tagList?.[0]?.trim().toLowerCase();
      if (tag) return tag;
      return route.group.split("-")[0]!;
    }
  }
  return null;
}

/**
 * Resolve an artist or music topic into a playable catalog query (language,
 * country, or genre) so asking "who is yesudas" populates the departures board
 * with live stations instead of an empty literal string match.
 */
export async function resolvePlayableSearchQuery(
  input: {
    topic: string;
    kind: KeeperTopicKind;
    snippetText?: string | null;
  },
  deps: {
    env?: NodeJS.ProcessEnv;
    fetchImpl?: typeof fetch;
    timeoutMs?: number;
  } = {},
): Promise<string> {
  const tradition = findTraditionByTerm(input.topic);
  if (tradition) return tradition.fallbacks[0] ?? input.topic.toLowerCase();
  if (input.kind === "genre") return input.topic.toLowerCase();

  const curated = matchCuratedRouteQuery(input.topic);
  if (curated) return curated;

  const env = deps.env ?? process.env;
  if (hasGeminiKey(env)) {
    const answers = await createGeminiDecision({
      input: JSON.stringify({
        topic: input.topic,
        snippet: (input.snippetText ?? "").slice(0, 400),
      }),
      questions: {
        shelf: {
          type: "choice",
          instructions:
            "Which single live radio language or genre keyword best surfaces stations that play or connect to this artist/topic?",
          criteria: SHELF_CRITERIA,
        },
      },
      env,
      fetchImpl: deps.fetchImpl,
      timeoutMs: deps.timeoutMs ?? 1200,
    });
    const shelf = answers?.shelf;
    if (
      shelf?.type === "choice" &&
      shelf.choice !== "none" &&
      shelf.confidence >= 0.45 &&
      shelf.choice in SHELF_CRITERIA
    ) {
      return shelf.choice;
    }
  }

  const combined = `${input.topic} ${input.snippetText ?? ""}`;
  for (const [pattern, query] of KEYWORD_FALLBACKS) {
    if (pattern.test(combined)) return query;
  }

  return input.topic;
}

const ACTION_CRITERIA: Record<string, string> = {
  find: "Wants to hear a kind of music, a language, a mood or a place",
  pause: "Wants the radio to stop or be quiet",
  resume: "Wants the radio to start again",
  next: "Wants a different station from the one playing",
  share: "Wants to send this station to someone",
  passport: "Wants to see their passport or collected stamps",
  atlas: "Wants to see the map or atlas",
  desk: "Wants to open the desk",
  home: "Wants to go to the first page",
  question: "Is asking about something, or saying anything else",
};

export type KeeperDecision = { action: string; shelf: string | null };

/** One call: what to do, and which kind of music. The model never names a station. */
export async function decideKeeperAction(
  said: string,
  deps: { env?: NodeJS.ProcessEnv; fetchImpl?: typeof fetch } = {},
): Promise<KeeperDecision | null> {
  const env = deps.env ?? process.env;
  if (!hasGeminiKey(env)) return null;
  const answers = await createGeminiDecision({
    input: said,
    questions: {
      action: {
        type: "choice",
        instructions: "A listener speaks to a live radio app. What do they want it to do?",
        criteria: ACTION_CRITERIA,
      },
      shelf: {
        type: "choice",
        instructions: "If they want to hear something, which shelf fits best? Otherwise none.",
        criteria: SHELF_CRITERIA,
      },
    },
    env,
    fetchImpl: deps.fetchImpl,
    timeoutMs: 1500,
  });
  const action = answers?.action;
  const shelf = answers?.shelf;
  const sure = (answer: typeof action, floor: number) =>
    answer?.type === "choice" && answer.confidence >= floor ? answer.choice : null;
  const pickedShelf = sure(shelf, 0.45);
  return {
    action: sure(action, 0.6) ?? "question",
    shelf: pickedShelf && pickedShelf !== "none" && pickedShelf in SHELF_CRITERIA ? pickedShelf : null,
  };
}
