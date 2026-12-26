import { applyLiveCatalog } from "~/utils/stationMeta";
import { rbFetchJson } from "~/utils/radioBrowser";
import { normalizeStations } from "~/utils/stations";
import { normalizeLanguages } from "~/utils/languages";
import {
  curatedStationsForCountry,
  curatedStationsForCountryAndLanguage,
} from "~/utils/curatedStations";
import {
  rankAndMergeStations,
  regionChipsFromStations,
  sameBroadcaster,
  stationMatchesRegion,
} from "~/utils/stationRanking";
import { stationLocation } from "./StationRow";
import type { Station } from "~/types/radio";

export { regionChipsFromStations, stationMatchesRegion };

export const COUNTRY_CATALOG_LIMIT = 1000;
export const COUNTRY_LANGUAGE_LIMIT = 400;

export type CountryDrilldownState =
  | { status: "loading"; stations: Station[] }
  | { status: "ready"; stations: Station[] }
  | { status: "error"; stations: Station[]; message: string };

export function countryCacheKey(country: string) {
  return country.trim().toLocaleLowerCase();
}

export async function fetchCountryDrilldown(
  country: string
): Promise<Station[]> {
  const raw = await rbFetchJson<unknown>(
    `/json/stations/bycountry/${encodeURIComponent(
      country
    )}?limit=${COUNTRY_CATALOG_LIMIT}&hidebroken=true&order=clickcount&reverse=true`,
    undefined,
    { softFail: true }
  );
  if (!Array.isArray(raw)) {
    throw new Error("Radio Browser did not return a country catalog.");
  }
  const remote = applyLiveCatalog(normalizeStations(raw));
  const curated = curatedStationsForCountry(country);
  return rankAndMergeStations([remote, curated]).slice(0, COUNTRY_CATALOG_LIMIT);
}

export function stationSpeaksLanguage(station: Station, language: string) {
  const wanted = language.trim().toLowerCase();
  if (!wanted) return true;
  return normalizeLanguages(station.language).some(
    (item) => item.toLowerCase() === wanted
  );
}

export function languageChipsFromStations(stations: Station[], limit = 12) {
  return rankedValues(
    stations.flatMap((station) => normalizeLanguages(station.language))
  ).slice(0, limit);
}

/** How many of the loaded stations speak each language, for the counts on the language tickets. */
export function languageCounts(stations: Station[], languages: readonly string[]): Record<string, number> {
  return Object.fromEntries(
    languages.map((language) => [language, stations.filter((station) => stationSpeaksLanguage(station, language)).length]),
  );
}

export function mergeStationLists(...lists: Station[][]) {
  const seen = new Set<string>();
  const merged: Station[] = [];
  for (const list of lists) {
    for (const station of list) {
      if (!station?.uuid || seen.has(station.uuid)) continue;
      seen.add(station.uuid);
      merged.push(station);
    }
  }
  return applyLiveCatalog(merged);
}

export async function fetchStationsByCountryLanguage(
  country: string,
  language: string
): Promise<Station[]> {
  const params = new URLSearchParams({
    country,
    language: language.trim().toLowerCase(),
    hidebroken: "true",
    order: "clickcount",
    reverse: "true",
    limit: String(COUNTRY_LANGUAGE_LIMIT),
  });
  const raw = await rbFetchJson<unknown>(
    `/json/stations/search?${params.toString()}`,
    undefined,
    { softFail: true }
  );
  if (!Array.isArray(raw)) {
    throw new Error("Radio Browser did not return a language catalog.");
  }
  const remote = applyLiveCatalog(normalizeStations(raw));
  const curated = curatedStationsForCountryAndLanguage(country, language);
  return rankAndMergeStations([remote, curated]).slice(0, COUNTRY_LANGUAGE_LIMIT);
}

export type CountryStationGroup = {
  key: string;
  label: string;
  isTopPicks?: boolean;
  stations: Station[];
};

function hasKnownSignal(station: Station): boolean {
  const codec = (station.codec ?? "").trim().toUpperCase();
  return station.bitrate > 0 || (codec.length > 0 && codec !== "UNKNOWN");
}

/**
 * Groups a country's live stations for display. When unfiltered and above 24
 * stations, builds a cross-country TOP PICKS section (max 5, max 2 per
 * city/state, preferring known bitrate/codec and avoiding duplicate
 * broadcasters) before grouping the remaining stations by place.
 */
export function groupCountryStations(
  liveStations: Station[],
  options: { showTopPicks: boolean; maxGroups: number; maxPerGroup: number },
): CountryStationGroup[] {
  const { showTopPicks, maxGroups, maxPerGroup } = options;
  const groups: CountryStationGroup[] = [];
  const pickedIds = new Set<string>();

  if (showTopPicks && liveStations.length > 0) {
    const topPicks: Station[] = [];
    const locationCounts = new Map<string, number>();

    const tryPick = (station: Station) => {
      if (topPicks.length >= 5 || pickedIds.has(station.uuid)) return;
      const loc = stationLocation(station);
      if ((locationCounts.get(loc) ?? 0) >= 2) return;
      if (topPicks.some((existing) => sameBroadcaster(existing, station))) return;
      topPicks.push(station);
      pickedIds.add(station.uuid);
      locationCounts.set(loc, (locationCounts.get(loc) ?? 0) + 1);
    };

    for (const station of liveStations) {
      if (hasKnownSignal(station)) tryPick(station);
      if (topPicks.length >= 5) break;
    }
    if (topPicks.length < 5) {
      for (const station of liveStations) {
        tryPick(station);
        if (topPicks.length >= 5) break;
      }
    }

    if (topPicks.length > 0) {
      groups.push({
        key: "__top_picks__",
        label: "TOP PICKS",
        isTopPicks: true,
        stations: topPicks,
      });
    }
  }

  const byPlace = new Map<string, Station[]>();
  const order: string[] = [];
  for (const station of liveStations) {
    if (pickedIds.has(station.uuid)) continue;
    const key = stationLocation(station);
    const current = byPlace.get(key);
    if (!current) {
      byPlace.set(key, [station]);
      order.push(key);
    } else if (current.length < maxPerGroup) {
      current.push(station);
    }
  }

  // Keep named cities/states ahead of the bare country fallback group when both exist.
  const countryNames = new Set(
    liveStations.map((station) => station.country.trim().toLowerCase()).filter(Boolean),
  );
  const placeGroups = order
    .map((key, index) => ({
      key,
      label: key.toUpperCase(),
      stations: byPlace.get(key)!,
      isCountryFallback: countryNames.has(key.trim().toLowerCase()),
      index,
    }))
    .sort((a, b) => {
      if (a.isCountryFallback !== b.isCountryFallback) return a.isCountryFallback ? 1 : -1;
      if (b.stations.length !== a.stations.length) return b.stations.length - a.stations.length;
      return a.index - b.index;
    })
    .slice(0, maxGroups);

  for (const group of placeGroups) {
    groups.push({ key: group.key, label: group.label, stations: group.stations });
  }

  return groups;
}

export function countryCacheWith(
  cache: Record<string, CountryDrilldownState>,
  country: string,
  entry: CountryDrilldownState
) {
  return { ...cache, [countryCacheKey(country)]: entry };
}

export type CountryStationContext = {
  playableCount: number;
  languages: string[];
  tags: string[];
};

function rankedValues(values: Array<string | null | undefined>) {
  const counts = new Map<string, { label: string; count: number }>();
  values.forEach((value) => {
    if (!value?.trim()) return;
    const label = value.trim();
    const key = label.toLocaleLowerCase();
    const prior = counts.get(key);
    counts.set(key, {
      label: prior?.label ?? label,
      count: (prior?.count ?? 0) + 1,
    });
  });
  return [...counts.values()]
    .sort((a, b) => b.count - a.count || a.label.localeCompare(b.label))
    .map((entry) => entry.label);
}

export function aggregateCountryStationContext(
  stations: Station[]
): CountryStationContext {
  return {
    playableCount: stations.filter((station) =>
      Boolean(station.streamUrl || station.url)
    ).length,
    languages: rankedValues(
      stations.flatMap((station) => normalizeLanguages(station.language))
    ).slice(0, 4),
    tags: rankedValues(
      stations.flatMap((station) =>
        station.tagList?.length ? station.tagList : (station.tags ?? "").split(",")
      )
    ).slice(0, 5),
  };
}
