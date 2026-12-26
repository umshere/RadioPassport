/**
 * The keeper's first step with a typed line: is it asking for a station, more
 * of what was offered, one of those, or quiet? Rules only, so it is instant,
 * free and works offline. Anything it cannot place (null) goes on to the
 * notebook and the station facts as before. It never names a station: the
 * catalog does that.
 */
import { namedCountry } from "~/services/keeper/journey/station";
import { interpretListening } from "~/services/keeper/journey/interpret";
import { ALL_GENRE_TERMS, findTraditionByTerm } from "~/data/regionalTraditions";
import { isNowPlayingQuestion, looksLikeInjection } from "./keeperTopic";

export type StationQuery = {
  /** The catalog search. */
  query: string;
  /** How the keeper says it back. */
  label: string;
  /** Original listener wording when normalized to a tradition label. */
  requested?: string;
  /** True spelling equivalents tried before stepping to broader fallbacks. */
  aliases?: readonly string[];
  /** Genuinely broader catalog search queries (never auto-played silently). */
  fallbacks?: readonly string[];
  /** Keep only stations from here (a country name). */
  country?: string;
  /** Drop stations from here. */
  excludeCountry?: string;
  /** A city or region asked for along with a sound or language. */
  place?: string;
  /** The query is itself a place: lead with the country most matches come from. */
  local?: boolean;
};

export type KeeperPage = "passport" | "atlas" | "desk" | "home";

export type KeeperPlan =
  /** play: they asked to hear it, so the first match starts. */
  | { kind: "find"; find: StationQuery; play: boolean }
  | { kind: "more" }
  | { kind: "pick"; index: number }
  | { kind: "pause" }
  | { kind: "resume" }
  | { kind: "next" }
  | { kind: "share" }
  | { kind: "go"; to: KeeperPage };

export type FindContext = {
  language?: string | null;
  tags?: readonly string[];
  city?: string | null;
  country?: string | null;
};

const PAUSE = /^(?:stop|pause|mute|quiet|hush|shut up)(?: (?:the |this )?(?:radio|music|station|playing|it))?$/;
const MORE = /^(?:more|more (?:stations|options|of (?:these|those|that))|another(?: one| three| station)?|something else|next three|others?|show (?:me )?more|any (?:more|others))$/;
const NEXT = /^(?:next(?: (?:one|station|please))?|skip(?: (?:this|it|that)(?: one)?)?|not (?:this|that)(?: one)?|change it)$/;
const RESUME = /^(?:play|resume|continue|unpause|carry on|keep (?:playing|going)|start(?: playing)?)(?: (?:the )?(?:radio|music|it|again))?$/;
const GO = /^(?:(?:show|open|see|view|go to|take me(?: to)?)(?: me)? )(?:my |the )?(passport|stamps|atlas|map|desk|home)(?: page)?$|^(?:my )?(passport|atlas)$/;
const PAGES: Record<string, KeeperPage> = { passport: "passport", stamps: "passport", atlas: "atlas", map: "atlas", desk: "desk", home: "home" };
const SHARE = /^(?:share|send)(?: (?:this|it|that|this station|a ticket|the ticket|this to))?(?: (?:to |with )?(?:a |my )?friend)?(?: a ticket)?$/;
const PLAYS = /^(?:play|put on|tune(?: in)? to|switch to|change to|take me to|(?:i )?(?:want|wanna|would like|'d like) to (?:hear|listen))\b/;
const LIKE_THIS = /^(?:(?:play |find |show )?(?:me )?(?:more|something|stations?) like (?:this|that|it)|similar(?: stations?)?|more of this)$/;
const YES = /^(?:yes|yeah|yep|ok|okay|sure|play it|play that(?: one)?|do it|go on then)$/;
const PICK = /^(?:(?:play|take|board|try|open)(?: me)? )?(?:the )?(first|second|third|1st|2nd|3rd|last|one|two|three|1|2|3)(?: one| station)?$/;
const PICKS: Record<string, number> = { first: 0, "1st": 0, one: 0, "1": 0, second: 1, "2nd": 1, two: 1, "2": 1, third: 2, "3rd": 2, three: 2, "3": 2, last: -1 };

/** "who is…", "what's fado?": the notebook's business, not the dial's. */
const ASKING_ABOUT = /^(?:who|what|whats|why|when|how|tell me|explain|know|heard of|do you know)\b/;

const WISH_LEAD = /^(?:can (?:you|i) |could (?:you|i) |please |hey |ok |okay |i would |i'd |i )*/;
const VERB = /^(?:(?:play|put on|find|show|give|get|try)(?: me)?|take me(?: to)?|go to|tune(?: in)? to|switch to|change to|want(?: to)?(?: listen(?: to)?| hear)?|wanna(?: listen(?: to)?| hear)?|like(?: to)?(?: listen(?: to)?| hear)?|listen(?: to)?|hear|got|do you (?:have|know)|have you got|is there|are there|any|some|looking for)\b\s*/;
const NOUNS = /\b(?:radio stations?|stations?|radios?|channels?|music|songs?|stuff|broadcasts?)\b/g;
const FILLER = /\b(?:an?|the|some|any|good|nice|me|please|now|something|anything|to|listen|hear|of|got|have)\b/g;
/** Words that point at what is already here, or at nothing in particular. */
const DEICTIC = /^(?:|it|this|that|here|there|else|somewhere(?: else| new)?|elsewhere|another(?: (?:one|place|hour|city|country))?|different|new|dawn|dusk|midday|night|morning|evening|somewhere (?:at )?(?:dawn|dusk|night))$/;

const MOODS: Array<[RegExp, string, string]> = [
  [/\b(?:calm|relax(?:ing)?|chill(?:ed)?|study(?:ing)?|focus|sleep(?:ing)?|quiet|peaceful|meditat\w*)\b/, "chillout", "something calm"],
  [/\b(?:party|dance|dancing|upbeat|workout|gym|energetic|happy)\b/, "dance", "something to move to"],
  [/\b(?:sad|melanchol\w*|heartbreak)\b/, "blues", "something blue"],
  [/\b(?:rain(?:y)?|drive|driving|late night|sunset|evening)\b/, "lounge", "lounge"],
  [/\b(?:nostalgic|nostalgia|old(?:ies)?|retro)\b/, "oldies", "the old ones"],
];

/** A home region says which language the listener is after. */
const HOMES: Record<string, string> = {
  kerala: "malayalam", "tamil nadu": "tamil", punjab: "punjabi", bengal: "bengali", "west bengal": "bengali",
  karnataka: "kannada", "andhra pradesh": "telugu", telangana: "telugu", maharashtra: "marathi", gujarat: "gujarati",
};

const SINGLE_GENRE_WORDS = [...ALL_GENRE_TERMS].filter((t) => !t.includes(" "));
const KNOWN = new Set([
  ...(
    "psychedelic psytrance rock pop jazz blues soul funk disco reggae dub ska dancehall metal punk hip-hop rap trap indie " +
    "alternative electronic house techno trance ambient chillout lounge classical opera folk country bluegrass gospel " +
    "salsa cumbia tango samba bossa fado flamenco afrobeat afrobeats highlife qawwali ghazal carnatic hindustani " +
    "bollywood k-pop kpop j-pop jpop oldies 60s 70s 80s 90s news talk sports latin dance " +
    "malayalam tamil hindi telugu kannada punjabi bengali marathi urdu arabic spanish french portuguese italian german " +
    "greek turkish japanese korean chinese persian hebrew swahili russian polish dutch swedish english"
  ).split(" "),
  ...SINGLE_GENRE_WORDS,
]);

const clean = (value: string) =>
  value.toLowerCase().replace(/[’`]/g, "'").replace(/[?.!,;:]+/g, " ").replace(/\s+/g, " ").trim();

const SPOKEN: Record<string, string> = { jazzy: "jazz", bluesy: "blues", rocky: "rock", poppy: "pop", funky: "funk", soulful: "soul", folky: "folk" };

const squeeze = (value: string) =>
  value.replace(NOUNS, " ").replace(FILLER, " ").replace(/\s+/g, " ").trim().split(" ").map((word) => SPOKEN[word] ?? word).join(" ");

const titled = (value: string) => value.replace(/(^|[\s-])\p{L}/gu, (letter) => letter.toUpperCase());

function search(subject: string): StationQuery {
  const home = HOMES[subject];
  if (home) return { query: home, label: titled(home) };
  const country = namedCountry(subject);
  if (country) return { query: subject, label: titled(subject), country: subject };
  const tradition = findTraditionByTerm(subject);
  if (tradition) {
    return {
      query: subject,
      label: tradition.label,
      requested: subject,
      aliases: tradition.aliases,
      fallbacks: tradition.fallbacks,
    };
  }
  return KNOWN.has(subject) ? { query: subject, label: subject } : { query: subject, label: titled(subject), local: true };
}

/** "tamil in singapore" is a sound and a place; "any station in psychedelic" is only a sound. */
function fromSubject(subject: string): StationQuery | null {
  const [, what = "", where = ""] = subject.match(/^(.*?)\b(?:in|from|out of)\b(.*)$/) ?? [];
  if (!where.trim()) {
    const bare = squeeze(subject);
    return DEICTIC.test(bare) || bare.split(" ").length > 3 ? null : search(bare);
  }
  const sound = squeeze(what);
  const place = squeeze(where);
  if (DEICTIC.test(place) || place.split(" ").length > 3) return null;
  if (DEICTIC.test(sound)) return search(place);
  if (sound.split(" ").length > 3) return null;
  const found = search(sound);
  if (namedCountry(place)) return { ...found, label: `${found.label} in ${titled(place)}`, country: place };
  return { ...found, label: `${found.label} in ${titled(place)}`, place };
}

export function planKeeper(question: string, context: FindContext = {}): KeeperPlan | null {
  if (looksLikeInjection(question) || isNowPlayingQuestion(question)) return null;
  const text = clean(question);
  if (!text) return null;
  if (PAUSE.test(text)) return { kind: "pause" };
  if (RESUME.test(text)) return { kind: "resume" };
  if (NEXT.test(text)) return { kind: "next" };
  if (SHARE.test(text)) return { kind: "share" };
  const go = text.match(GO);
  if (go) return { kind: "go", to: PAGES[(go[1] ?? go[2])!]! };
  if (MORE.test(text)) return { kind: "more" };
  if (YES.test(text)) return { kind: "pick", index: 0 };
  const pick = text.match(PICK);
  if (pick) return { kind: "pick", index: PICKS[pick[1]!]! };

  if (LIKE_THIS.test(text)) {
    const sound = context.tags?.map((tag) => tag.toLowerCase()).find((tag) => KNOWN.has(tag));
    const query = sound ?? context.language?.split(",")[0]?.trim().toLowerCase();
    return query ? { kind: "find", find: { query, label: query }, play: false } : null;
  }

  const listening = interpretListening(question, { originLanguages: context.language ? context.language.split(",") : [] });
  if (listening.intent === "city_music") {
    const here = context.city || context.country;
    return here ? { kind: "find", find: { query: here.toLowerCase(), label: here }, play: false } : null;
  }

  const homesick = text.match(/\b(?:i'?m|i am|we are|we're) from ([a-z ]{3,30}?)(?: and\b|$)/);
  if (homesick) return { kind: "find", find: search(homesick[1]!.trim()), play: false };
  if (ASKING_ABOUT.test(text)) return null;

  const rest = text.replace(WISH_LEAD, "");
  const play = PLAYS.test(rest) || PLAYS.test(text);
  let subject = rest;
  while (VERB.test(subject)) subject = subject.replace(VERB, "");
  const asked =
    subject !== rest ||
    /\b(?:stations?|radio)\b/.test(rest) ||
    /^(?:something|anything|music|songs)\b/.test(rest) ||
    KNOWN.has(rest) ||
    Boolean(findTraditionByTerm(rest)) ||
    Boolean(namedCountry(rest) || HOMES[rest]);
  if (!asked) return null;
  // "this station", "the station's name": about what is on, not a search.
  if (/\b(?:this|that) (?:station|radio)\b/.test(rest)) return null;

  for (const [mood, query, label] of MOODS) {
    if (mood.test(subject) && !/\b(?:in|from)\b/.test(subject) && !KNOWN.has(squeeze(subject))) {
      return { kind: "find", find: { query, label }, play };
    }
  }
  const find = fromSubject(subject);
  return find ? { kind: "find", find, play } : null;
}
