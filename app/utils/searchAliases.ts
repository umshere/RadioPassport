import type { Station } from "~/types/radio";

/**
 * Bidirectional spelling variants and one-way typo/broadcaster shortcuts
 * for Radio Browser queries and local search ranking.
 */
const BIDIRECTIONAL_ALIAS_GROUPS: readonly (readonly string[])[] = [
  // Kerala & South India
  ["thiruvananthapuram", "trivandrum"],
  ["kochi", "cochin", "ernakulam"],
  ["kozhikode", "calicut"],
  ["thrissur", "trichur"],
  ["alappuzha", "alleppey"],
  ["kollam", "quilon"],
  ["palakkad", "palghat"],
  ["kannur", "cannanore"],
  // Major Indian cities & states
  ["mumbai", "bombay"],
  ["chennai", "madras"],
  ["bengaluru", "bangalore"],
  ["kolkata", "calcutta"],
  ["pune", "poona"],
  ["vadodara", "baroda"],
  ["varanasi", "benares", "banaras"],
  ["mysuru", "mysore"],
  ["mangaluru", "mangalore"],
  ["puducherry", "pondicherry"],
  ["odisha", "orissa"],
  // Global cities, countries & common transcriptions
  ["new york", "nyc", "new york city"],
  ["los angeles", "la"],
  ["san francisco", "sf"],
  ["united kingdom", "uk", "britain", "great britain"],
  ["united states", "usa", "us"],
  ["united arab emirates", "uae"],
  ["brazil", "brasil"],
  ["germany", "deutschland"],
  ["japan", "nippon", "nihon"],
  ["spain", "espana", "españa"],
  ["italy", "italia"],
  ["sao paulo", "são paulo"],
  ["cologne", "koln", "köln"],
  ["munich", "munchen", "münchen"],
  ["vienna", "wien"],
  ["prague", "praha"],
  ["beijing", "peking"],
  ["ho chi minh", "saigon"],
];

const ONE_WAY_ALIAS_MAP: Record<string, readonly string[]> = {
  malaylam: ["malayalam"],
  malyalam: ["malayalam"],
  malayalm: ["malayalam"],
  air: ["all india radio", "akashvani"],
  tvm: ["thiruvananthapuram", "trivandrum"],
  blr: ["bengaluru", "bangalore"],
  blore: ["bengaluru", "bangalore"],
  bom: ["mumbai"],
  del: ["new delhi", "delhi"],
  hyd: ["hyderabad"],
  chn: ["chennai"],
};

const ALIAS_LOOKUP: Map<string, string[]> = (() => {
  const map = new Map<string, Set<string>>();
  const add = (from: string, to: string) => {
    const f = normalizeTerm(from);
    const t = normalizeTerm(to);
    if (!f || !t || f === t) return;
    let set = map.get(f);
    if (!set) {
      set = new Set<string>();
      map.set(f, set);
    }
    set.add(t);
  };

  for (const group of BIDIRECTIONAL_ALIAS_GROUPS) {
    for (const a of group) {
      for (const b of group) add(a, b);
    }
  }
  for (const [typo, targets] of Object.entries(ONE_WAY_ALIAS_MAP)) {
    for (const target of targets) add(typo, target);
  }
  return new Map([...map.entries()].map(([k, v]) => [k, [...v]]));
})();

function normalizeTerm(raw: string): string {
  return raw
    .trim()
    .toLowerCase()
    .replace(/\s+/g, " ");
}

function foldDiacritics(raw: string): string {
  return raw
    .normalize("NFD")
    .replace(/\p{M}+/gu, "")
    .normalize("NFC");
}

function addCandidate(
  candidates: string[],
  seen: Set<string>,
  value: string,
  maxTerms: number
) {
  if (candidates.length >= maxTerms) return;
  const cleaned = value.trim();
  const key = normalizeTerm(cleaned);
  if (!key || seen.has(key)) return;
  seen.add(key);
  candidates.push(cleaned);
}

/**
 * Expands a listener query with regional/global aliases and common typos,
 * always keeping the original trimmed query first and capping at `maxTerms`.
 */
export function expandSearchTerms(rawQuery: string, maxTerms = 3): string[] {
  const trimmed = rawQuery.trim().replace(/\s+/g, " ");
  if (!trimmed || maxTerms <= 0) return [];

  const result: string[] = [];
  const seen = new Set<string>();
  addCandidate(result, seen, trimmed, maxTerms);

  const normalized = normalizeTerm(trimmed);
  const folded = foldDiacritics(normalized);

  for (const lookupKey of [normalized, folded]) {
    if (result.length >= maxTerms) break;
    for (const alias of ALIAS_LOOKUP.get(lookupKey) ?? []) {
      addCandidate(result, seen, alias, maxTerms);
      if (result.length >= maxTerms) break;
    }
  }

  // Multi-word partial substitution (e.g. "trivandrum fm" -> "thiruvananthapuram fm").
  if (result.length < maxTerms && normalized.includes(" ")) {
    const tokens = normalized.split(" ").filter(Boolean);
    for (let i = 0; i < tokens.length && result.length < maxTerms; i++) {
      const token = tokens[i];
      if (!token) continue;
      const replacements =
        ALIAS_LOOKUP.get(token) ?? ALIAS_LOOKUP.get(foldDiacritics(token)) ?? [];
      for (const replacement of replacements) {
        const rebuilt = [...tokens];
        rebuilt[i] = replacement;
        addCandidate(result, seen, rebuilt.join(" "), maxTerms);
        if (result.length >= maxTerms) break;
      }
    }
  }

  return result;
}

function matchTierScore(station: Station, term: string): number {
  const name = station.name.trim().toLowerCase();
  const city = (station.city ?? "").trim().toLowerCase();
  const state = (station.state ?? "").trim().toLowerCase();
  const language = (station.language ?? "").trim().toLowerCase();
  const country = station.country.trim().toLowerCase();
  const tags = [station.tags ?? "", ...(station.tagList ?? [])].join(" ").toLowerCase();

  if (name === term) return 700;
  if (name.startsWith(term)) return 600;
  if (name.includes(term)) return 500;
  if (city === term || state === term) return 440;
  if (city.includes(term) || state.includes(term)) return 390;
  if (language.includes(term)) return 300;
  if (country.includes(term)) return 220;
  if (tags.includes(term)) return 140;

  if (term.includes(" ")) {
    const tokens = term.split(" ").filter(Boolean);
    const haystack = `${name} ${city} ${state} ${language} ${country} ${tags}`;
    if (tokens.length > 0 && tokens.every((token) => haystack.includes(token))) {
      return 110;
    }
  }
  return 0;
}

function qualityTieBreaker(station: Station): number {
  let score = 0;
  const url = (station.streamUrl || station.url || "").toLowerCase();
  if (url.startsWith("https://")) score += 20;
  if (station.bitrate > 0) score += Math.min(Math.floor(station.bitrate / 16), 24);
  if ((station.clickCount ?? 0) > 0) {
    score += Math.min(Math.floor(Math.log10((station.clickCount ?? 0) + 1) * 10), 30);
  }
  if (station.city?.trim() || station.state?.trim()) score += 5;
  return score;
}

/**
 * Ranks search results cleanly across expanded alias terms, keeping strongest
 * name/city/state/language matches first and pushing failed streams to the end.
 */
export function fuzzyRankSearchResults(
  query: string,
  stations: Station[],
  failedIds: ReadonlySet<string> = new Set()
): Station[] {
  const terms = expandSearchTerms(query).map(normalizeTerm).filter(Boolean);
  if (terms.length === 0) return stations;

  return stations
    .map((station, index) => {
      let bestScore = 0;
      terms.forEach((term, termIdx) => {
        const rawTier = matchTierScore(station, term);
        if (rawTier > 0) {
          const discounted = termIdx === 0 ? rawTier : Math.floor((rawTier * 9) / 10);
          if (discounted > bestScore) bestScore = discounted;
        }
      });
      const failedPenalty = failedIds.has(station.uuid) ? -1_000_000 : 0;
      const total = failedPenalty + bestScore * 100 + qualityTieBreaker(station);
      return { station, total, index };
    })
    .sort((a, b) => b.total - a.total || a.index - b.index)
    .map((entry) => entry.station);
}
