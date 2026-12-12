import type { KeeperTopicKind } from "~/components/keeper/keeperTopic";
import { splitSentences } from "~/utils/sentences";
import { foldName } from "~/components/keeper/keeperAliases";

export const KNOWLEDGE_SNIPPET_MS = 3000;
const SNIPPET_MAX = 600;

export type KnowledgeSnippet = {
  text: string;
  title: string;
  source: "wikipedia";
  description?: string;
  /** A small thumbnail from Wikimedia; shown with a link back to the article. */
  image?: string;
  pageUrl?: string;
};

type Fetch = typeof fetch;

/** Wikipedia asks API clients to identify themselves; anonymous ones get throttled. */
export const WIKI_HEADERS = {
  "User-Agent": "Elsewhere/1.0 (https://elsewheremusic.com; keeper)",
  "Api-User-Agent": "Elsewhere/1.0 (https://elsewheremusic.com; keeper)",
  Accept: "application/json",
};

const SNIPPET_TTL_MS = 10 * 60 * 1000;
const snippetCache = new Map<string, { at: number; value: KnowledgeSnippet | null }>();

const PERSON_OR_GROUP =
  /\b(actor|actress|singer|musician|composer|vocalist|playback|band|rapper|songwriter|lyricist|poet|conductor|producer|dj|duo|group|violinist|pianist|guitarist|drummer|artist|performer|director|comedian|filmmaker|saxophonist)\b/i;

type SearchPage = { index?: number; title: string; description?: string; pageprops?: { disambiguation?: string } };

const MUSICAL = /\b(music|musical|genre|songs?|dance|poem|poetry)\b/i;
const INDEX_PAGE = /^(list|glossary|outline|index) of |\bdiscography\b|\((sur|given )?name\)/i;

/** A title or topic without its "(…)" tail, a frequency, or a trailing "music"/"songs". */
function stem(text: string): string {
  return foldName(
    text
      .replace(/\s*\([^)]*\)\s*$/, "")
      .replace(/\b\d{2,3}(\.\d)?\s*(fm)?\s*$/i, (match) => (/fm/i.test(match) ? "FM" : ""))
      .replace(/^\d{2,3}\.\d\s+/, "")
      .trim()
      .replace(/\s+(music|songs?)$/i, ""),
  );
}

/**
 * The one search result that is plainly about the topic, or null. Nothing is
 * guessed: list pages are skipped, and when the bare name means several things
 * only its "… music" or "… songs" article is taken.
 */
export function pickArticle(topic: string, kind: KeeperTopicKind, pages: SearchPage[]): string | null {
  const wanted = stem(topic);
  if (!wanted) return null;
  const ranked = [...pages].sort((a, b) => (a.index ?? 0) - (b.index ?? 0));
  // Only when the bare name itself is the "may refer to" page. A side page such
  // as "Kochi (disambiguation)" means one meaning is the main one.
  const ambiguous = ranked.some(
    (page) => page.pageprops?.disambiguation !== undefined && foldName(page.title) === foldName(topic),
  );
  const articles = ranked.filter(
    (page) =>
      page.pageprops?.disambiguation === undefined &&
      !INDEX_PAGE.test(page.title) &&
      (kind !== "genre" || MUSICAL.test(`${page.title} ${page.description ?? ""}`)),
  );
  const same = articles.find(
    (page) => stem(page.title) === wanted && (!ambiguous || /\s(music|songs?)$/i.test(page.title)),
  );
  if (same) return same.title;
  if (ambiguous) return null;
  // Part of a name ("Tchaikovsky"): only for a person or a group.
  const words = topic.toLowerCase().split(/\s+/).filter(Boolean).map(foldName);
  const person = articles.find((page) => {
    const held = page.title.split(/\s+/).map(foldName);
    return PERSON_OR_GROUP.test(page.description ?? "") && words.every((word) => held.includes(word));
  });
  return person?.title ?? null;
}

async function wikipediaSummary(topic: string, kind: KeeperTopicKind, fetchImpl: Fetch): Promise<KnowledgeSnippet | null> {
  const query = kind === "genre" && !/\b(music|songs?)\b/i.test(topic) ? `${topic} music` : topic;
  const search = await fetchImpl(
    `https://en.wikipedia.org/w/api.php?action=query&generator=search&gsrsearch=${encodeURIComponent(query)}&gsrlimit=6&prop=pageprops%7Cdescription&ppprop=disambiguation&format=json&origin=*`,
    { headers: WIKI_HEADERS },
  );
  if (!search.ok) return null;
  const found = (await search.json()) as { query?: { pages?: Record<string, SearchPage> } };
  const title = pickArticle(topic, kind, Object.values(found.query?.pages ?? {}));
  if (!title) return null;
  const summary = await fetchImpl(
    `https://en.wikipedia.org/api/rest_v1/page/summary/${encodeURIComponent(title.replace(/ /g, "_"))}`,
    { headers: WIKI_HEADERS },
  );
  if (!summary.ok) return null;
  const data = (await summary.json()) as {
    type?: string;
    extract?: string;
    description?: string;
    thumbnail?: { source?: string };
    content_urls?: { desktop?: { page?: string } };
  };
  if (data.type === "disambiguation" || !data.extract?.trim()) return null;
  const image = data.thumbnail?.source?.split("?")[0];
  return {
    text: data.extract.trim().slice(0, SNIPPET_MAX),
    title,
    source: "wikipedia",
    ...(data.description ? { description: data.description } : {}),
    ...(image && /^https:\/\/(?:upload|thumb)\.wikimedia\.org\//.test(image) ? { image } : {}),
    ...(data.content_urls?.desktop?.page ? { pageUrl: data.content_urls.desktop.page } : {}),
  };
}

/**
 * A short factual snippet for the topic, raced against a deadline and never
 * thrown: with no snippet the Keeper says it doesn't know.
 */
export async function fetchKnowledgeSnippet(
  topic: string,
  kind: KeeperTopicKind,
  deps: { fetchImpl?: Fetch; timeoutMs?: number } = {},
): Promise<KnowledgeSnippet | null> {
  const fetchImpl = deps.fetchImpl ?? fetch;
  const cacheKey = `${kind}:${foldName(topic)}`;
  const cached = snippetCache.get(cacheKey);
  if (cached && Date.now() - cached.at < SNIPPET_TTL_MS && !deps.fetchImpl) return cached.value;
  let timer: ReturnType<typeof setTimeout> | undefined;
  const timeout = new Promise<null>((resolve) => {
    timer = setTimeout(() => resolve(null), deps.timeoutMs ?? KNOWLEDGE_SNIPPET_MS);
  });
  try {
    const value = await Promise.race([wikipediaSummary(topic, kind, fetchImpl).catch(() => null), timeout]);
    // Only a real hit is remembered; a slow or empty lookup is retried next time.
    if (value && !deps.fetchImpl) snippetCache.set(cacheKey, { at: Date.now(), value });
    return value;
  } finally {
    if (timer) clearTimeout(timer);
  }
}

/** The opening sentences of a snippet, at most `maxWords` — a grounded answer with no model. */
export function leadSentences(text: string, maxWords = 55): string {
  const sentences = splitSentences(text);
  let out = "";
  for (const sentence of sentences) {
    const next = `${out}${out ? " " : ""}${sentence.trim()}`;
    if (next.split(/\s+/).length > maxWords) break;
    out = next;
    if (out.split(/\s+/).length >= 25) break;
  }
  return out || firstSentence(text);
}

/** First sentence of a snippet — the safe answer when the model's is rejected. */
export function firstSentence(text: string): string {
  return splitSentences(text)[0] ?? text.trim();
}

/**
 * Is this name a person or a group worth a card? Wikipedia must have an
 * article whose title matches and whose one-line description says so.
 */
export async function fetchSubject(
  name: string,
  deps: { fetchImpl?: Fetch; timeoutMs?: number } = {},
): Promise<KnowledgeSnippet | null> {
  const snippet = await fetchKnowledgeSnippet(name, "other", deps);
  if (!snippet?.description || !PERSON_OR_GROUP.test(snippet.description)) return null;
  return snippet;
}

const FACT_WORDS = /\b(award|awards|won|honou?r|honou?red|first|known|born|record|national|breakthrough|debut|hit|decade|career|films?|albums?|songs?|appeared|received|established|nominated)\b/i;

/** Sentences from an article's opening that read like trivia; no model, every word Wikipedia's. */
export function pickFacts(extract: string, lead: string, max = 3): string[] {
  const text = extract.replace(/\s*\([^)]*\)/g, "").replace(/\s+/g, " ");
  const sentences = splitSentences(text);
  const leadKey = lead.slice(0, 40).toLowerCase();
  const scored = sentences
    .map((sentence, index) => ({ sentence: sentence.trim(), index }))
    .filter(({ sentence }) => {
      const words = sentence.split(/\s+/).length;
      return words >= 8 && words <= 38 && !sentence.toLowerCase().startsWith(leadKey);
    })
    .map(({ sentence, index }) => ({
      sentence,
      index,
      score: (/\b(1[89]|20)\d{2}\b|\b\d+\b/.test(sentence) ? 2 : 0) + (FACT_WORDS.test(sentence) ? 1 : 0),
    }))
    .filter((item) => item.score > 0);
  return scored
    .sort((a, b) => b.score - a.score || a.index - b.index)
    .slice(0, max)
    .sort((a, b) => a.index - b.index)
    .map((item) => item.sentence);
}

/** A few facts straight from the article's opening sections. Null when the lookup fails. */
export async function fetchKnowledgeFacts(
  title: string,
  lead: string,
  deps: { fetchImpl?: Fetch } = {},
): Promise<string[] | null> {
  const fetchImpl = deps.fetchImpl ?? fetch;
  try {
    const response = await fetchImpl(
      `https://en.wikipedia.org/w/api.php?action=query&prop=extracts&explaintext=1&exchars=4500&redirects=1&titles=${encodeURIComponent(title)}&format=json&origin=*`,
      { headers: WIKI_HEADERS },
    );
    if (!response.ok) return null;
    const data = (await response.json()) as { query?: { pages?: Record<string, { extract?: string }> } };
    const extract = Object.values(data.query?.pages ?? {})[0]?.extract;
    if (!extract) return null;
    const facts = pickFacts(extract, lead);
    return facts.length ? facts : null;
  } catch {
    return null;
  }
}
