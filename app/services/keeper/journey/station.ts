import type { Station } from "~/types/radio";
import { ADDED_AFTER_ANDROID_1_6 } from "~/utils/curatedStations";
import { normalizeLanguages } from "~/utils/languages";

export type JourneyStation = {
  id: string;
  name: string;
  city?: string;
  countryCode?: string;
  languages: readonly string[];
  tags: readonly string[];
  streamUrl: string;
  /** A platform or catalog veto, never a promise of successful playback. */
  supported?: boolean;
  /** Timestamp of a verified success in milliseconds. No wall clock lookup. */
  healthAt?: number;
  /** Unknown to an installed app, so ranked after stations it can show. */
  newer?: boolean;
};

// ISO 3166-1 alpha-2. In particular, "ZZ" (unknown) is not evidence.
const countries = new Set((
  "AD AE AF AG AI AL AM AO AQ AR AS AT AU AW AX AZ BA BB BD BE BF BG BH BI BJ BL BM BN BO BQ BR BS BT BV BW BY BZ " +
  "CA CC CD CF CG CH CI CK CL CM CN CO CR CU CV CW CX CY CZ DE DJ DK DM DO DZ EC EE EG EH ER ES ET FI FJ FK FM FO FR " +
  "GA GB GD GE GF GG GH GI GL GM GN GP GQ GR GS GT GU GW GY HK HM HN HR HT HU ID IE IL IM IN IO IQ IR IS IT JE JM JO JP " +
  "KE KG KH KI KM KN KP KR KW KY KZ LA LB LC LI LK LR LS LT LU LV LY MA MC MD ME MF MG MH MK ML MM MN MO MP MQ MR MS MT MU MV MW MX MY MZ " +
  "NA NC NE NF NG NI NL NO NP NR NU NZ OM PA PE PF PG PH PK PL PM PN PR PS PT PW PY QA RE RO RS RU RW " +
  "SA SB SC SD SE SG SH SI SJ SK SL SM SN SO SR SS ST SV SX SY SZ TC TD TF TG TH TJ TK TL TM TN TO TR TT TV TW TZ " +
  "UA UG UM US UY UZ VA VC VE VG VI VN VU WF WS YE YT ZA ZM ZW"
).split(" "));

export function countryCode(value?: string): string | undefined {
  const code = value?.trim().toUpperCase();
  return code && countries.has(code) ? code : undefined;
}

const names = new Map([
  ["india", "IN"], ["qatar", "QA"], ["france", "FR"], ["united kingdom", "GB"], ["united states", "US"],
  ["uk", "GB"], ["britain", "GB"], ["usa", "US"], ["uae", "AE"],
]);
if (typeof Intl.DisplayNames === "function") {
  const display = new Intl.DisplayNames(["en"], { type: "region" });
  for (const code of countries) {
    const name = display.of(code);
    if (name) names.set(name.toLowerCase(), code);
  }
}

export function namedCountry(value: string): string | undefined {
  return countryCode(value) ?? names.get(value);
}

// Invert the app's display-name allowlist so aliases (including ISO 639-2
// inputs) and the curated catalog's comma-separated names use the same codes.
const codes = new Map<string, string>();
for (const code of (
  "en de fr es pt it nl el ru uk pl cs sk hu ro bg sr hr bs sl mk sq tr ar he fa ku hi ur bn pa ta te ml kn mr gu " +
  "ne si zh ja ko vi th km lo my id ms tl sv no da fi is et lv lt ca eu gl cy ga gd sw am so ha yo ig zu af hy ka az kk uz mn mt lb"
).split(" ")) {
  const [name] = normalizeLanguages(code);
  if (name) codes.set(name, code);
}

export function languageCodes(values: readonly string[]): string[] {
  const result = new Set<string>();
  for (const name of normalizeLanguages([...values])) {
    const code = codes.get(name);
    if (code) result.add(code);
  }
  return [...result];
}

// No fallback from station names, tags, region, or coordinates.
type CatalogStation = Pick<Station,
  "uuid" | "name" | "city" | "countryCode" | "language" | "languageCodes" | "tags" | "tagList" |
  "streamUrl" | "probeStatus" | "probeCheckedAt" | "lastCheckOk" | "lastCheckOkTime" |
  "isLikelyUp" | "isStreamHealthy" | "healthStatus"
>;

export function toJourneyStation(station: CatalogStation): JourneyStation {
  const failed = station.probeStatus === "down" || station.lastCheckOk === false ||
    station.isLikelyUp === false || station.isStreamHealthy === false || station.healthStatus === "error";
  const checkedAt = station.probeStatus === "ok" || station.probeStatus === "slow"
    ? station.probeCheckedAt
    : station.lastCheckOk ? station.lastCheckOkTime : null;
  const healthAt = checkedAt && Date.parse(checkedAt);
  return {
    id: station.uuid,
    name: station.name,
    city: station.city?.trim() || undefined,
    countryCode: countryCode(station.countryCode ?? undefined),
    languages: languageCodes([...(station.languageCodes ?? []), station.language ?? ""]),
    tags: station.tagList?.length ? [...station.tagList] : (station.tags ?? "").split(",").map(t => t.trim()).filter(Boolean),
    streamUrl: station.streamUrl?.trim() ?? "",
    ...(failed ? { supported: false } : {}),
    ...(ADDED_AFTER_ANDROID_1_6.has(station.uuid) ? { newer: true } : {}),
    ...(!failed && healthAt && Number.isFinite(healthAt) ? { healthAt } : {}),
  };
}
