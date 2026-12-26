import { shortCountry } from "~/components/radio-passport/StationRow";
import type { KeeperFacts } from "./keeperFacts";

export type KeeperSpark = {
  id: string;
  label: string;
  prompt: string;
  kind: "artist" | "sound" | "place" | "mood" | "action";
  subtitle?: string;
};

const BANNED = /\b(discover|seamless|ai-powered|widget|playlist|unlock|explore)\w*/i;

function moodSpark(solar?: "Dawn" | "Midday" | "Dusk" | "Night"): KeeperSpark {
  switch (solar) {
    case "Dawn":
      return {
        id: "mood:morning",
        label: "Something calm for morning",
        prompt: "Play something calm for the morning",
        kind: "mood",
      };
    case "Midday":
      return {
        id: "mood:warm",
        label: "Something warmer right now",
        prompt: "Play something warmer right now",
        kind: "mood",
      };
    case "Dusk":
      return {
        id: "mood:dusk",
        label: "Something mellow for dusk",
        prompt: "Play something mellow for dusk",
        kind: "mood",
      };
    case "Night":
    default:
      return {
        id: "mood:night",
        label: "Something for late night",
        prompt: "Play something for late night",
        kind: "mood",
      };
  }
}

function cleanSparkList(items: KeeperSpark[], limit: number): KeeperSpark[] {
  const out: KeeperSpark[] = [];
  const seenIds = new Set<string>();
  const seenLabels = new Set<string>();
  for (const item of items) {
    const label = item.label.trim();
    const prompt = item.prompt.trim();
    if (!label || !prompt) continue;
    if (BANNED.test(label) || BANNED.test(prompt)) continue;
    const labelKey = label.toLowerCase();
    if (seenIds.has(item.id) || seenLabels.has(labelKey)) continue;
    seenIds.add(item.id);
    seenLabels.add(labelKey);
    out.push({ ...item, label, prompt });
    if (out.length >= limit) break;
  }
  return out;
}

export function buildOpeningSparks(input: {
  facts: KeeperFacts;
  artist?: string | null;
  subject?: string | null;
  localSounds?: Array<{ id: string; label: string; count: number }>;
  hasSimilar?: boolean;
  askEnabled: boolean;
  offline: boolean;
}): { localSounds: KeeperSpark[]; prompts: KeeperSpark[] } {
  const { facts, artist, subject, hasSimilar, askEnabled, offline } = input;
  const notebookOpen = askEnabled && !offline;

  const localSounds: KeeperSpark[] = notebookOpen
    ? cleanSparkList(
        (input.localSounds ?? []).map((sound) => ({
          id: `local:${sound.id}`,
          label: sound.label,
          subtitle: `${sound.count} live`,
          prompt: `Tell me about ${sound.label}`,
          kind: "sound" as const,
        })),
        4,
      )
    : [];

  if (!notebookOpen) {
    const offlinePrompts: KeeperSpark[] = [];
    if (hasSimilar) {
      offlinePrompts.push({
        id: "action:similar",
        label: "More stations like this",
        prompt: "More like this",
        kind: "action",
      });
    }
    return { localSounds: [], prompts: offlinePrompts };
  }

  const place = facts.city || shortCountry(facts.station.country);
  const firstTag = facts.station.tags
    .map((tag) => tag.trim())
    .find(
      (tag) =>
        tag.length >= 3 &&
        tag.length <= 24 &&
        !/^\d{4}s?$/i.test(tag) &&
        !/^(?:music|radio|hits|live|mostly music|talk)$/i.test(tag) &&
        !BANNED.test(tag),
    );

  const candidates: KeeperSpark[] = [];

  // 1. Confirmed artist / station subject / primary genre tag.
  if (artist?.trim()) {
    const name = artist.trim();
    candidates.push({
      id: `artist:${name.toLowerCase()}`,
      label: `Who is ${name}?`,
      prompt: `Tell me about ${name}`,
      kind: "artist",
    });
  } else if (subject?.trim()) {
    const name = subject.trim();
    candidates.push({
      id: `subject:${name.toLowerCase()}`,
      label: `Story of ${name}`,
      prompt: `Tell me about ${name}`,
      kind: "artist",
    });
  } else if (firstTag) {
    candidates.push({
      id: `tag:${firstTag.toLowerCase()}`,
      label: `What defines ${firstTag}?`,
      prompt: `What defines ${firstTag} music?`,
      kind: "sound",
    });
  }

  // 2. Place & local hour vibe spark.
  if (place) {
    if (facts.hour) {
      candidates.push({
        id: `place:${place.toLowerCase()}`,
        label: `${facts.hour.solar} radio in ${place}`,
        prompt: `What’s the ${facts.hour.solar.toLowerCase()} music vibe in ${place}?`,
        kind: "place",
      });
    } else {
      candidates.push({
        id: `place:${place.toLowerCase()}`,
        label: `Music scene in ${place}`,
        prompt: `What music is ${place} known for?`,
        kind: "place",
      });
    }
  }

  // 3. Mood / dial-turn spark tuned to the solar hour.
  candidates.push(moodSpark(facts.hour?.solar));

  // 4. Similar or surprise spark.
  if (hasSimilar) {
    candidates.push({
      id: "action:similar",
      label: "More stations like this",
      prompt: "More like this",
      kind: "action",
    });
  } else {
    candidates.push({
      id: "action:surprise",
      label: "Surprise me somewhere else",
      prompt: "Take me somewhere it’s dawn",
      kind: "action",
    });
  }

  return {
    localSounds,
    prompts: cleanSparkList(candidates, 4),
  };
}
