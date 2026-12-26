import { foldName, resolveAlias } from "./keeperAliases";
import { ALL_GENRE_TERMS, extractTraditionFromText, findTraditionByTerm } from "~/data/regionalTraditions";

/** Pure and isomorphic: the server routes with it, the client fallback too. */

export type KeeperTopicKind = "artist" | "genre" | "place" | "other";
export type KeeperTopic = { text: string; canonical: string; kind: KeeperTopicKind };

const INJECTION =
  /\b(ignore|disregard|forget)\b.{0,30}\b(rules|instructions|above|previous)\b|system prompt|\bpretend\b|\bsay (that )?(the )?(song|track|artist)\b|you are now/i;

export function looksLikeInjection(question: string): boolean {
  return INJECTION.test(question);
}

/** "What song is this?", "who is singing", "is this X?" — about the air, not a topic. */
const NOW_PLAYING =
  /\b(this|that|it|now|on air|playing|right now)\b.*\b(song|track|singing|sings|artist|singer|playing)\b|\b(song|track|artist|singer|singing|sings)\b.*\b(this|that|now|on air|playing|right now)\b|^\s*(who|what)('s| is| are)?\s+(this|that|playing|on)\b|\bis (this|that) [A-Z]/i;

export function isNowPlayingQuestion(question: string): boolean {
  return NOW_PLAYING.test(question);
}

const GENRES = new Set([
  ...(
    "fado qawwali carnatic hindustani ghazal bhangra ska reggae reggaeton dub dubstep techno house trance jazz blues " +
    "soul funk disco afrobeat afrobeats highlife gospel folk country bluegrass flamenco tango samba bossa nova " +
    "salsa cumbia merengue bachata kpop k-pop jpop city pop lofi synthwave shoegaze ambient classical opera " +
    "baroque gamelan raga sufi mappila kuthu filmi bollywood rai chaabi mbalax soukous amapiano gqom kizomba"
  ).split(/\s+/),
  ...ALL_GENRE_TERMS,
]);

const DEICTIC =
  /^(this|that|it|the station|the song|the track|here|there|the hour|this station|this song|elsewhere|this site|the passport|passport|free|playing|the radio|radio|language|hour|city|country|station|artist|singer|music)$/i;

/** Text after "who is / tell me about / what's a …" (including common typos like "whc is"), cleaned. */
const AFTER =
  /(?:wh[oc](?:'s| is| was| were)|what(?:'s| is| was)(?: an?)?|tell me (?:more )?about|know (?:anything )?about|heard of|about)\s+(.+?)\s*[?.!]*$/i;

function tidy(raw: string): string {
  return raw
    .replace(/^["“‘'«「]+|["”’'»」]+$/g, "")
    .replace(/[?.!]+$/g, "")
    .trim()
    .slice(0, 60);
}

/**
 * The one named thing the listener asks about, or null. Deictics ("this",
 * "the station") are never topics. Order: a quoted span, then the phrase
 * after who-is / tell-me-about, then a known genre word in the question.
 */
export function extractTopic(
  question: string,
  stationTags: string[] = [],
): KeeperTopic | null {
  const q = question.replace(/\s+/g, " ").trim();
  if (!q) return null;
  const candidates: Array<{ raw: string; fromAfter: boolean; whoAsk: boolean }> = [];
  const quoted = q.match(/["“‘«「]([^"”’»」]{2,60})["”’»」]/);
  if (quoted) candidates.push({ raw: quoted[1]!, fromAfter: false, whoAsk: false });
  const after = q.match(AFTER);
  if (after) {
    const whoAsk = /^\s*wh[oc](?:'s|\s+is|\s+was|\s+were)\b/i.test(after[0]);
    candidates.push({ raw: after[1]!, fromAfter: true, whoAsk });
  }
  // Non-Latin runs (Tamil, Malayalam, Devanagari, Arabic…) name people directly.
  // Check native-script artist aliases BEFORE any genre shortcut ("இளையராஜா jazz").
  // eslint-disable-next-line no-misleading-character-class
  const script = q.match(/[؀-ۿऀ-ॿ஀-௿ഀ-ൿ]+(?:\s+[؀-ۿऀ-ॿ஀-௿ഀ-ൿ]+)*/);
  const scriptWords = script ? script[0]!.split(/\s+/) : [];
  for (let i = 0; i < scriptWords.length; i++) {
    for (const piece of [scriptWords.slice(i, i + 2).join(" "), scriptWords[i]!]) {
      const canonical = resolveAlias(piece);
      if (canonical) return { text: piece, canonical, kind: "artist" };
    }
  }
  if (script) candidates.push({ raw: script[0]!, fromAfter: false, whoAsk: false });

  // Guard against non-genre question nouns ("what country is this station in?").
  const asksAboutCountryNoun = /\b(?:what|which)\s+country\b/i.test(q);
  if (!quoted && !after && !asksAboutCountryNoun) {
    const phraseTradition = extractTraditionFromText(q);
    if (phraseTradition) {
      const bare = phraseTradition.label.toLowerCase();
      return { text: bare, canonical: bare, kind: "genre" };
    }
  }
  for (const word of q.toLowerCase().split(/[^a-z-]+/)) {
    if (asksAboutCountryNoun && word === "country") continue;
    if (GENRES.has(word) || findTraditionByTerm(word)) {
      candidates.push({ raw: word, fromAfter: false, whoAsk: false });
    }
  }
  for (const candidate of candidates) {
    const text = tidy(candidate.raw);
    if (text.length < 2 || DEICTIC.test(text)) continue;
    if (/^(a|an|the)\s/i.test(text) && text.split(" ").length <= 2 && !GENRES.has(text.toLowerCase().replace(/^(a|an|the)\s/, ""))) continue;
    const canonical = resolveAlias(text);
    if (canonical) return { text, canonical, kind: "artist" };
    const bare = text.toLowerCase().replace(/^(a|an|the)\s+/, "");
    const strippedGenre = bare.replace(/\s+(?:music|songs?|genre)$/i, "").trim();
    if (asksAboutCountryNoun && strippedGenre === "country") continue;
    const matched = findTraditionByTerm(strippedGenre);
    if (matched) return { text: strippedGenre, canonical: strippedGenre, kind: "genre" };
    if (GENRES.has(strippedGenre)) return { text: strippedGenre, canonical: strippedGenre, kind: "genre" };
    // A capitalised run or an explicit "who is / tell me about" lowercase name is a topic.
    // eslint-disable-next-line no-misleading-character-class
    if (/^[A-ZÀ-Ý؀-ۿऀ-ॿ஀-௿ഀ-ൿ]/.test(text)) {
      return { text, canonical: text, kind: candidate.whoAsk ? "artist" : "other" };
    }
    if (
      candidate.fromAfter &&
      /^[a-zà-ÿ]{3,}(?:\s+[a-zà-ÿ.]{1,}){0,4}$/i.test(text) &&
      !/\b(this|that|there|here|station|hour|language|his|her|their|its|my|your|our|him|them|she|he|they|someone|anyone)\b/i.test(text)
    ) {
      return { text, canonical: text, kind: candidate.whoAsk ? "artist" : "other" };
    }
  }
  return null;
}

export { foldName };
