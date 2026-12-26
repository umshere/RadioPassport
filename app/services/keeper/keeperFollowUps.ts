import type { KeeperFacts } from "~/components/keeper/keeperFacts";
import { hourWord } from "~/components/keeper/keeperVoice";

const BANNED = /\b(discover|seamless|ai-powered|widget|playlist|unlock|explore)\w*/i;
const URL_LIKE = /https?:\/\/|www\./i;
const EMOJI = /\p{Extended_Pictographic}/u;

export function sanitizeFollowUps(raw: unknown, max = 3): string[] {
  if (!Array.isArray(raw)) return [];
  const out: string[] = [];
  const seen = new Set<string>();
  for (const item of raw) {
    if (typeof item !== "string") continue;
    const cleaned = item.replace(/\s+/g, " ").trim();
    if (!cleaned || cleaned.length > 60) continue;
    if (BANNED.test(cleaned) || URL_LIKE.test(cleaned) || EMOJI.test(cleaned)) continue;
    const key = cleaned.toLowerCase();
    if (seen.has(key)) continue;
    seen.add(key);
    out.push(cleaned);
    if (out.length >= max) break;
  }
  return out;
}

const PLAYABLE_ACTION = /^(?:play|board|more like this|take me)\b/i;

export function buildFollowUps(input: {
  kind: "knowledge" | "followup" | "station" | "companion";
  topic?: string;
  topicKind?: string;
  facts: KeeperFacts;
  question?: string;
  modelFollowUps?: unknown;
  max?: number;
}): string[] {
  const max = input.max ?? 3;
  const asked = (input.question ?? "").replace(/\s+/g, " ").trim().toLowerCase();
  const candidates: string[] = [...sanitizeFollowUps(input.modelFollowUps, max)];
  const playableFallbacks: string[] = [];

  const topic = input.topic?.trim();
  const askedFacts = /\b(facts?|trivia)\b/i.test(asked);
  const askedMore = /\b(tell me more|what else|go on)\b/i.test(asked);

  if ((input.kind === "knowledge" || input.kind === "followup") && topic) {
    if (input.topicKind === "artist") {
      if (!askedFacts) candidates.push(`A few facts about ${topic}`);
      candidates.push(`Play ${topic} stations`);
      playableFallbacks.push(`Play ${topic} stations`);
      if (!askedMore) candidates.push("Tell me more");
    } else if (input.topicKind === "genre") {
      candidates.push(`Play ${topic} stations`);
      playableFallbacks.push(`Play ${topic} stations`);
      candidates.push(`What instruments define ${topic}?`);
      candidates.push("More like this");
    } else {
      candidates.push(`Play radio from ${topic}`);
      playableFallbacks.push(`Play radio from ${topic}`);
      candidates.push(`What music is ${topic} known for?`);
      if (!askedMore) candidates.push("Tell me more");
    }
  } else {
    const place = input.facts.city || input.facts.station.country;
    const lang = input.facts.station.language?.split(",")[0]?.trim();
    const hop = input.facts.hour?.solar === "Dawn" ? "Night" : "Dawn";
    if (place) {
      candidates.push(`What music is ${place} known for?`);
    }
    if (lang) {
      candidates.push(`Play something in ${lang}`);
      playableFallbacks.push(`Play something in ${lang}`);
    }
    if (place) {
      playableFallbacks.push(`Play radio from ${place}`);
    }
    candidates.push("More like this");
    playableFallbacks.push("More like this");
    candidates.push(`Take me somewhere it’s ${hourWord(hop)}`);
  }

  const out: string[] = [];
  const seen = new Set<string>();
  for (const item of sanitizeFollowUps(candidates, 12)) {
    const key = item.toLowerCase();
    if (key === asked || seen.has(key)) continue;
    seen.add(key);
    out.push(item);
    if (out.length >= max) break;
  }

  // Ensure companion and station turns always include at least one playable action chip.
  if (
    max >= 2 &&
    (input.kind === "companion" || input.kind === "station") &&
    !out.some((item) => PLAYABLE_ACTION.test(item))
  ) {
    const action = sanitizeFollowUps(playableFallbacks, 6).find(
      (item) => item.toLowerCase() !== asked && !seen.has(item.toLowerCase()),
    );
    if (action) {
      if (out.length >= max) out[out.length - 1] = action;
      else out.push(action);
    }
  }

  return out;
}
