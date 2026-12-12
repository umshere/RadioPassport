import type { Station } from "~/types/radio";
import { CURATED_STATIONS } from "~/utils/curatedStations";
import { normalizeLanguages } from "~/utils/languages";
import { normalizeStreamKey } from "~/utils/stationRanking";
import { castContentType, castPlan } from "~/utils/castMedia";
import { canPlayNativeHls, HLS_JS_ENABLED, isHlsStreamUrl } from "~/utils/hlsPlayback";
import { interpretListening, preservedListeningTopic } from "./journey";
import { isAmbiguousChange } from "./journey/interpret";

/** The same reading the server makes, so a shortcut can never disagree with it. */
export function interpretDeskListening(question: string, originLanguages: readonly string[] = []) {
  if (preservedListeningTopic(question)) return { intent: "existing_answer" as const };
  const { intent } = interpretListening(question, { originLanguages });
  return { intent: intent === "pass_through" ? ("existing_answer" as const) : intent };
}

export type JourneyChoice = "language_abroad" | "city_music";
export type JourneyInput =
  | { question: string; language?: string }
  | { choice: "language_abroad"; language?: string }
  | { choice: "city_music" };
export type Proposal = {
  status: "proposal";
  origin: Station;
  target: Station;
} & ({ intent: "language_abroad"; language: string } | { intent: "city_music" });
export type JourneyResult =
  | Proposal
  | { status: "clarify"; options: string[] }
  | { status: "no_match"; intent: JourneyChoice; language?: string }
  | { status: "pass_through" };

// The curated pool currently stores names, not codes. Only send known codes.
const codes = ["ml", "en", "hi", "ta", "te", "fr"];
export function languageLabel(code: string) {
  return normalizeLanguages(code)[0];
}
export function journeyLanguages(station: Station) {
  const names = normalizeLanguages(station.language);
  return codes.filter((code) => names.includes(languageLabel(code)!) || station.languageCodes?.includes(code));
}

export function journeyPlayable(station: Station, audio: Pick<HTMLAudioElement, "canPlayType"> | null, casting: boolean) {
  const url = station.streamUrl ?? station.url;
  if (!/^https:\/\//i.test(url) || station.probeStatus === "down" || station.lastCheckOk === false ||
      station.isLikelyUp === false || !/^(mp3|aac\+?|ogg|opus|vorbis|flac)$/i.test(station.codec ?? "")) return false;
  if (casting) return castPlan(station, window.location.origin).ok;
  if (!audio) return false;
  if (isHlsStreamUrl(url)) {
    return canPlayNativeHls(audio) || (HLS_JS_ENABLED && typeof MediaSource !== "undefined" &&
      MediaSource.isTypeSupported('audio/mp4; codecs="mp4a.40.2"'));
  }
  return Boolean(audio.canPlayType(castContentType(url, station.codec)));
}

type RequestOptions = {
  compatible: (target: Station) => boolean;
  current: () => boolean;
  fetchImpl?: typeof fetch;
  timeoutMs?: number;
};

/** Resolve IDs locally. Never hand a wire URL or server-generated sentence to the Desk. */
export async function requestJourney(
  playing: Station, input: JourneyInput,
  { compatible, current, fetchImpl = fetch, timeoutMs = 4000 }: RequestOptions,
): Promise<JourneyResult | null> {
  // The catalog's record, not the player's copy: a station reached through
  // search can carry no country code or coordinates.
  const origin = CURATED_STATIONS.find((station) => station.uuid === playing.uuid);
  if (!origin) return null;
  const languages = journeyLanguages(origin);
  const question = "question" in input ? input.question.trim() : null;
  if (question !== null && (!question || question.length > 200)) return null;
  const chosen = "language" in input ? input.language : undefined;
  if (chosen && !languages.includes(chosen)) return null;
  const base = { v: 1, originId: origin.uuid };
  const read = async (action: JourneyInput, excluded?: string): Promise<JourneyResult | null> => {
    if (expired || !current()) return null;
    const response = await fetchImpl("/api/keeper/journey", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ ...base, ...action, excludedIds: excluded ? [excluded] : undefined }),
    });
    if (response.status !== 200) return null;
    const data = await response.json();
    if (expired || !current() || data?.v !== 1 || data.originId !== origin.uuid) return null;
    const { intent, status, language, options, targetId, reason } = data;
    if (status === "pass_through" && intent === "existing_answer" && "question" in action) return { status };
    if (intent !== "language_abroad" && intent !== "city_music") return null;
    if ("choice" in action && intent !== action.choice) return null;
    // A rematch never reopens a question; if it cannot be settled, nothing else fits.
    if (status === "clarify" && excluded) return { status: "no_match", intent: "language_abroad", language: languages[0] };
    if (status === "clarify" && intent === "language_abroad" && !chosen) {
      // One option is still a question: the server asks when a paid reading stayed unsure.
      if (!Array.isArray(options) || !options.length || new Set(options).size !== options.length ||
          !options.every((code) => languages.includes(code))) return null;
      return { status, options };
    }
    const requested = "language" in action ? action.language : undefined;
    if (language !== undefined && (!languages.includes(language) || (requested && language !== requested))) return null;
    const miss: JourneyResult = { status: "no_match", intent, language: language ?? requested ?? languages[0] };
    if (status === "no_match") return miss;
    if (status !== "proposal" || typeof targetId !== "string") return null;
    const target = CURATED_STATIONS.find((station) => station.uuid === targetId);
    if (!target || targetId === origin.uuid || targetId === excluded || !origin.countryCode || !target.countryCode ||
        !origin.country || !target.country || normalizeStreamKey(target.streamUrl ?? target.url) ===
        normalizeStreamKey(origin.streamUrl ?? origin.url)) return miss;
    if (intent === "language_abroad") {
      if (reason !== "same_language_other_country" || !language || origin.countryCode === target.countryCode ||
          !journeyLanguages(target).includes(language)) return miss;
    } else if (reason !== "same_city_music_format" || !origin.city?.trim() ||
        origin.city !== target.city || origin.countryCode !== target.countryCode) return miss;
    if (!compatible(target)) {
      if (excluded) return miss;
      // One deterministic rematch. A typed request is repeated word for word so
      // its exclusions ("outside India") survive; a choice keeps its language.
      return read(
        // The language goes along so an ambiguous question is not asked about twice.
        "question" in action ?
          (intent === "language_abroad" && isAmbiguousChange(action.question) ? { ...action, language } : action) :
          intent === "city_music" ? { choice: intent } : { choice: intent, language },
        targetId,
      );
    }
    return intent === "city_music" ? { status, intent, origin, target } : { status, intent, origin, target, language };
  };

  let timer: ReturnType<typeof setTimeout> | undefined;
  let expired = false;
  const timeout = new Promise<null>((resolve) => {
    timer = setTimeout(() => { expired = true; resolve(null); }, timeoutMs);
  });
  try {
    const action = "question" in input ? { question: question!, language: chosen } :
      input.choice === "city_music" ? { choice: input.choice } : { choice: input.choice, language: chosen };
    return await Promise.race([read(action), timeout]);
  } catch {
    return null;
  } finally {
    clearTimeout(timer);
  }
}
