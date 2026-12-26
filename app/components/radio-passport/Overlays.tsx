import { useEffect, useMemo, useRef, useState } from "react";
import { localSoundsForCountry, stationMatchesTradition } from "~/data/regionalTraditions";
import { Eyebrow } from "~/components/ui/Eyebrow";
import type { Country, Station } from "~/types/radio";
import { ATLAS_PAGE, atlasSearch, atlasTabCountries, atlasTabs, POPULAR } from "./atlasModel";
import type { PassportStamp } from "~/state/journeyStore";
import type { CountryDrilldownState } from "./countryData";
import {
  countryCacheKey,
  fetchStationsByCountryLanguage,
  groupCountryStations,
  languageChipsFromStations,
  languageCounts,
  mergeStationLists,
  regionChipsFromStations,
  stationMatchesRegion,
  stationSpeaksLanguage,
} from "./countryData";
import { curatedStationsForCountry, curatedStationsForCountryAndLanguage } from "~/utils/curatedStations";
import { rankAndMergeStations } from "~/utils/stationRanking";
import { CountryFlag } from "~/components/CountryFlag";
import { FlipBoard } from "~/components/radio-passport/FlipBoard";
import { StationRow } from "./StationRow";
import { describeAtlasEmpty, passportGhostSlots, stampReplayLabel } from "./productFlow";
import { useShelfProbe } from "~/hooks/useShelfProbe";
import { applyLiveCatalog } from "~/utils/stationMeta";
import { Button, Chip } from "~/components/ui/Button";
import { saveKeptStations } from "~/utils/keptStationsFile";
import { Row, RowText } from "~/components/ui/Row";
import { Sheet } from "~/components/ui/Sheet";
import { usePlayerStore } from "~/state/playerStore";
import { useStationAvailabilityStore } from "~/state/stationAvailabilityStore";
import { VOICE } from "~/components/keeper/keeperVoice";

export function AtlasOverlay({
  countries,
  stations,
  query,
  setQuery,
  close,
  openCountry,
  trailFootnote,
  page = false,
  selectedCountry = null,
}: {
  countries: Country[];
  stations: Station[];
  query: string;
  setQuery: (value: string) => void;
  close: () => void;
  openCountry: (country: string) => void;
  trailFootnote?: React.ReactNode;
  /** On a Book Spread the Atlas is the left page, not a sheet of its own. */
  page?: boolean;
  /** The country open on the right page, marked in the list. */
  selectedCountry?: string | null;
}) {
  const normalized = query.trim();
  const [tab, setTab] = useState(POPULAR);
  const [showAll, setShowAll] = useState(false);
  const languagesByCountry = new Map<string, string>();
  stations.forEach((station) => {
    if (
      station.country &&
      !languagesByCountry.has(station.country) &&
      station.language
    )
      languagesByCountry.set(station.country, station.language);
  });
  const tabs = atlasTabs(countries);
  const inTab = normalized
    ? atlasSearch(countries, (country) => languagesByCountry.get(country.name) ?? "", normalized)
    : atlasTabCountries(countries, tab);
  const capped = !normalized && tab !== POPULAR && !showAll && inTab.length > ATLAS_PAGE;
  const visible = capped ? inTab.slice(0, ATLAS_PAGE) : inTab;
  const pick = (id: string) => {
    setTab(id);
    setShowAll(false);
  };
  const body = (
    <>
      <header className="rp-overlay-head">
        <div>
          <h2>
            <FlipBoard text="Atlas" />
            <span className="sr-only">Atlas</span>
          </h2>
          <Eyebrow>
            {countries.length} COUNTRIES · LIVE CATALOG
          </Eyebrow>
        </div>
        <input
          value={query}
          onChange={(event) => setQuery(event.target.value)}
          placeholder="Country or language…"
          aria-label="Search countries or languages"
        />
      </header>
      {normalized ? null : (
        <div className="ew-atlas-tabs" role="group" aria-label="Browse by region">
          {tabs.map((item) => (
            <Chip
              key={item.id}
              selected={item.id === tab}
              onClick={(event) => {
                pick(item.id);
                event.currentTarget.scrollIntoView({ inline: "nearest", block: "nearest", behavior: "smooth" });
              }}
            >
              {item.label}
              {item.id === POPULAR ? "" : ` ${item.count}`}
            </Chip>
          ))}
        </div>
      )}
      <div>
        {visible.length === 0 ? (
          <div className="mt-8" role="status">
            <p className="text-sm text-dust">{describeAtlasEmpty(query).message}</p>
            {describeAtlasEmpty(query).actions.map((action) => (
              <Button
                key={action.id}
                className="mt-3"
                onClick={() => setQuery("")}
              >
                {action.label} →
              </Button>
            ))}
          </div>
        ) : (
          <div className="rp-country-grid">
            {visible.map((country) => (
              <Row
                as="button"
                variant="tile"
                key={country.name}
                onClick={() => openCountry(country.name)}
                className={country.name === selectedCountry ? "is-selected" : undefined}
                aria-current={country.name === selectedCountry ? "true" : undefined}
                unavailable={!country.stationcount}
                disabled={!country.stationcount}
              >
                {/^[A-Za-z]{2}$/.test(country.iso_3166_1 || "") ? (
                  <CountryFlag
                    iso={country.iso_3166_1}
                    size={30}
                    title={country.name}
                    className="shrink-0"
                  />
                ) : null}
                <span className="rp-telemetry">
                  {country.iso_3166_1 || "--"}
                </span>
                <RowText
                  variant="tile"
                  title={country.name}
                  sub={
                    languagesByCountry.get(country.name) ||
                    "Language unavailable"
                  }
                />
                <span className="rp-telemetry">
                  {country.stationcount.toLocaleString()}
                </span>
              </Row>
            ))}
          </div>
        )}
        {capped ? (
          <Button className="ew-atlas-more" onClick={() => setShowAll(true)}>
            Show all {inTab.length} in {tab} →
          </Button>
        ) : null}
        {!normalized && tab === POPULAR ? (
          <p className="ew-atlas-hint">The busiest first. Pick a region, or search, for the rest.</p>
        ) : null}
      </div>
      {trailFootnote}
    </>
  );
  if (page) {
    return (
      <div className="ew-atlas-page ew-atlas-page-left" role="region" aria-label={VOICE.atlasSpreadLeft} tabIndex={0}>
        {body}
      </div>
    );
  }
  return (
    <Sheet close={close} label="Atlas" hideClose focusContainerOnOpen>
      {body}
    </Sheet>
  );
}

export function CountryOverlay({
  country,
  initialLanguageFilter = null,
  returnScrollTop = 0,
  stations,
  favorites,
  onBack,
  close,
  onPlay,
  onFavorite,
  drilldown,
  onRetry,
  page = false,
}: {
  /** On a Book Spread the country is the right page beside the Atlas. */
  page?: boolean;
  country: string;
  initialLanguageFilter?: string | null;
  returnScrollTop?: number;
  stations: Station[];
  favorites: string[];
  onBack: () => void;
  close: () => void;
  onPlay: (station: Station, pool: Station[], label: string) => void;
  onFavorite: (id: string, station?: Station) => void;
  drilldown: CountryDrilldownState | null;
  onRetry: () => void;
}) {
  const nowPlaying = usePlayerStore((state) => state.nowPlaying);
  const isPlaying = usePlayerStore((state) => state.isPlaying);
  const audioElement = usePlayerStore((state) => state.audioElement);
  const failuresById = useStationAvailabilityStore((state) => state.failuresById);
  const [attempt, setAttempt] = useState<{ id: string; previousFailureAt: number } | null>(null);
  const [confirmedId, setConfirmedId] = useState<string | null>(null);
  useEffect(() => {
    if (!audioElement) return;
    const confirm = () => {
      const current = usePlayerStore.getState().nowPlaying;
      if (!current) return;
      setConfirmedId(current.uuid);
    };
    const uncertain = () => setConfirmedId(null);
    audioElement.addEventListener("playing", confirm);
    audioElement.addEventListener("waiting", uncertain);
    audioElement.addEventListener("emptied", uncertain);
    audioElement.addEventListener("pause", uncertain);
    if (!audioElement.paused && audioElement.readyState >= 2) confirm();
    return () => {
      audioElement.removeEventListener("playing", confirm);
      audioElement.removeEventListener("waiting", uncertain);
      audioElement.removeEventListener("emptied", uncertain);
      audioElement.removeEventListener("pause", uncertain);
    };
  }, [audioElement]);
  const [languageFilter, setLanguageFilter] = useState<string | null>(initialLanguageFilter);
  const [regionFilter, setRegionFilter] = useState<string | null>(null);
  const [soundFilter, setSoundFilter] = useState<string | null>(null);
  const scrollRestored = useRef(false);
  const [languageStations, setLanguageStations] = useState<Station[] | null>(
    null
  );
  const [languageResultsKey, setLanguageResultsKey] = useState<string | null>(null);
  const [languageStatus, setLanguageStatus] = useState<
    "idle" | "loading" | "ready"
  >("idle");
  const failedIds = new Set(Object.keys(failuresById));
  const mergedCountryStations = rankAndMergeStations(
    [stations, curatedStationsForCountry(country)],
    failedIds
  );
  const languages = languageChipsFromStations(mergedCountryStations);
  useEffect(() => {
    if (!returnScrollTop || scrollRestored.current || drilldown?.status !== "ready" ||
      (languageFilter && languageStatus !== "ready")) return;
    const frame = window.requestAnimationFrame(() => {
      const overlay = document.querySelector<HTMLElement>("[data-hall-country]");
      if (!overlay) return;
      overlay.scrollTop = returnScrollTop;
      scrollRestored.current = true;
    });
    return () => window.cancelAnimationFrame(frame);
  }, [drilldown?.status, languageFilter, languageStatus, returnScrollTop]);
  useEffect(() => {
    setRegionFilter(null);
    setSoundFilter(null);
  }, [country]);
  useEffect(() => {
    if (!languageFilter) {
      setLanguageStations(null);
      setLanguageResultsKey(null);
      setLanguageStatus("idle");
      return;
    }
    const curatedLang = curatedStationsForCountryAndLanguage(country, languageFilter);
    const local = rankAndMergeStations(
      [
        mergedCountryStations.filter((station) =>
          stationSpeaksLanguage(station, languageFilter)
        ),
        curatedLang,
      ],
      failedIds
    );
    const key = `${countryCacheKey(country)}:${languageFilter.toLocaleLowerCase()}`;
    let cancelled = false;
    setLanguageStations(null);
    setLanguageResultsKey(null);
    setLanguageStatus("loading");
    void fetchStationsByCountryLanguage(country, languageFilter)
      .then((found) => {
        if (cancelled) return;
        setLanguageStations(
          rankAndMergeStations(
            [
              found.filter((station) => stationSpeaksLanguage(station, languageFilter)),
              local,
            ],
            failedIds
          )
        );
        setLanguageResultsKey(key);
        setLanguageStatus("ready");
      })
      .catch(() => {
        if (cancelled) return;
        setLanguageStations(local);
        setLanguageResultsKey(key);
        setLanguageStatus("ready");
      });
    return () => {
      cancelled = true;
    };
  }, [country, languageFilter, stations]);
  const activeLanguageKey = languageFilter
    ? `${countryCacheKey(country)}:${languageFilter.toLocaleLowerCase()}`
    : null;
  const languageScopedStations = languageFilter
    ? languageResultsKey === activeLanguageKey && languageStations
      ? languageStations
      : mergedCountryStations.filter((station) =>
          stationSpeaksLanguage(station, languageFilter)
        )
    : mergedCountryStations;
  const regions = regionChipsFromStations(languageScopedStations);
  const regionScopedStations = useMemo(
    () =>
      regionFilter
        ? languageScopedStations.filter((station) =>
            stationMatchesRegion(station, regionFilter)
          )
        : languageScopedStations,
    [languageScopedStations, regionFilter],
  );
  const localSounds = useMemo(
    () => localSoundsForCountry(country, applyLiveCatalog(regionScopedStations)),
    [country, regionScopedStations],
  );
  useEffect(() => {
    if (soundFilter && !localSounds.some((sound) => sound.id === soundFilter)) {
      setSoundFilter(null);
    }
  }, [localSounds, soundFilter]);
  const activeSound = soundFilter
    ? localSounds.find((sound) => sound.id === soundFilter) ?? null
    : null;
  const visibleStations = activeSound
    ? regionScopedStations.filter((station) =>
        stationMatchesTradition(station, activeSound.tradition)
      )
    : regionScopedStations;
  const catalogLive = rankAndMergeStations([applyLiveCatalog(visibleStations)], failedIds);
  const liveStations = useShelfProbe(
    catalogLive,
    `${country}:${languageFilter ?? "all"}:${regionFilter ?? "all"}:${soundFilter ?? "all"}`
  );
  // Each language ticket's count: its live stations among those loaded, and
  // for the language picked, the full list the sheet now shows (independent of sound filter).
  const languageCount = languageCounts(applyLiveCatalog(mergedCountryStations), languages);
  if (languageFilter && !regionFilter && !soundFilter && languageStatus !== "loading") {
    languageCount[languageFilter] = liveStations.length;
  }
  const maxGroups = languageFilter ? Number.POSITIVE_INFINITY : 16;
  const maxPerGroup = languageFilter ? Number.POSITIVE_INFINITY : 8;
  // The flag rides the place it names — from a real ISO code, never invented.
  const countryFlagIso =
    stations
      .map((station) => station.countryCode)
      .find(
        (code): code is string =>
          Boolean(code && code.trim().length === 2)
      )
      ?.trim()
      .toUpperCase() ?? null;
  const displayedGroups = groupCountryStations(liveStations, {
    showTopPicks: !languageFilter && !regionFilter && !soundFilter && liveStations.length > 24,
    maxGroups,
    maxPerGroup,
  });
  const queueStations = displayedGroups.flatMap((group) => group.stations);
  const queueLabel = `Atlas · ${country}${languageFilter ? ` · ${languageFilter}` : ""}${activeSound ? ` · ${activeSound.label}` : ""}`;
  const failedAttemptId = attempt && (failuresById[attempt.id]?.lastFailedAt ?? 0) > attempt.previousFailureAt
    ? attempt.id
    : null;
  const body = (
    <>
      {page ? null : <Button onClick={onBack}>← Atlas</Button>}
      <header className={page ? undefined : "mt-6"}>
        <h2>
          {countryFlagIso ? (
            <CountryFlag
              iso={countryFlagIso}
              em={0.72}
              title={country}
              className="mr-2"
            />
          ) : null}
          <FlipBoard text={country} key={country} />
          <span className="sr-only">{country}</span>
        </h2>
        <Eyebrow>
          {drilldown?.status === "loading" || languageStatus === "loading"
            ? "LOADING LIVE STATIONS"
            : `${liveStations.length.toLocaleString()} LIVE`}
          {languageFilter ? ` · ${languageFilter.toUpperCase()}` : ""}
          {regionFilter ? ` · ${regionFilter.toUpperCase()}` : ""}
          {activeSound ? ` · ${activeSound.label.toUpperCase()}` : ""}
        </Eyebrow>
      </header>
      {!drilldown || drilldown.status === "loading" ? (
        <p className="mt-8 text-sm text-muted" role="status">
          Loading the live catalog for {country}…
        </p>
      ) : drilldown?.status === "error" ? (
        <div className="mt-8" role="alert">
          <p className="text-sm text-muted">{drilldown.message}</p>
          <Button className="mt-2" onClick={onRetry}>
            Retry live catalog →
          </Button>
        </div>
      ) : mergedCountryStations.length === 0 && !languageFilter ? (
        <p className="mt-8 text-sm text-muted" role="status">
          No currently playable stations are available for this country.
        </p>
      ) : (
        <>
          {(languages.length > 1 || languageFilter) && (
            <div className="ew-atlas-filter-group">
              <span className="ew-atlas-filter-label">Languages</span>
              <div className="ew-lang-row" role="group" aria-label="Language">
                {(languageFilter && !languages.includes(languageFilter) ? [...languages, languageFilter] : languages).map((language) => (
                  <button
                    type="button"
                    className="ew-lang-ticket"
                    aria-pressed={languageFilter === language}
                    onClick={() =>
                      setLanguageFilter((current) =>
                        current === language ? null : language
                      )
                    }
                    key={language}
                  >
                    {language}
                    {languageCount[language] ? <b>{languageCount[language]}</b> : null}
                  </button>
                ))}
              </div>
            </div>
          )}
          {(regions.length > 1 || regionFilter) && (
            <div className="ew-atlas-filter-group">
              <span className="ew-atlas-filter-label">Regions</span>
              <div className="ew-lang-row ew-region-row" role="group" aria-label="Region">
                {regions.map(({ label, count }) => (
                  <button
                    type="button"
                    className="ew-lang-ticket"
                    aria-pressed={regionFilter === label}
                    onClick={() =>
                      setRegionFilter((current) =>
                        current === label ? null : label
                      )
                    }
                    key={label}
                  >
                    {label}
                    <b>{count}</b>
                  </button>
                ))}
              </div>
            </div>
          )}
          {localSounds.length > 0 && (
            <div className="ew-local-sounds" role="region" aria-label={`Local sounds in ${country}`}>
              <span className="ew-local-sounds-label">Local sounds</span>
              <div className="ew-sound-row" role="group" aria-label="Local sound">
                {localSounds.map((sound) => (
                  <button
                    type="button"
                    key={sound.id}
                    className="ew-local-sound-ticket"
                    aria-pressed={soundFilter === sound.id}
                    onClick={() =>
                      setSoundFilter((current) =>
                        current === sound.id ? null : sound.id
                      )
                    }
                  >
                    {sound.label}
                    <b>{sound.count}</b>
                  </button>
                ))}
              </div>
            </div>
          )}
          <div className="mt-8 space-y-7">
            {displayedGroups.length === 0 ? (
              <p className="text-sm text-muted" role="status">
                {languageStatus === "loading" ? "Loading stations…" : "No playable stations in this selection."}
              </p>
            ) : null}
            {displayedGroups.map((group) => (
                <section key={group.key}>
                  <Eyebrow tone="foil">
                    {group.label}
                  </Eyebrow>
                  <div className="mt-2 space-y-2">
                    {group.stations.map((station) => {
                      const isCurrent = nowPlaying?.uuid === station.uuid;
                      const isActive = isCurrent && confirmedId === station.uuid && isPlaying;
                      const failed = failedAttemptId === station.uuid;
                      const status = failed ? "Signal failed. Try another station." :
                        isActive ? "On air" : isPlaying ? "Connecting" : "Paused";
                      return (
                        <div key={station.uuid}>
                          <StationRow
                            station={station}
                            active={isActive}
                            favorite={favorites.includes(station.uuid)}
                            onPlay={() => {
                              setAttempt({ id: station.uuid, previousFailureAt: failuresById[station.uuid]?.lastFailedAt ?? 0 });
                              onPlay(station, queueStations, queueLabel);
                            }}
                            onFavorite={() => onFavorite(station.uuid, station)}
                          />
                          {isCurrent || failed ? (
                            <p className="mt-1 text-sm text-muted" role={failed ? "alert" : "status"}>{status}</p>
                          ) : null}
                        </div>
                      );
                    })}
                  </div>
                </section>
              ))}
          </div>
        </>
      )}
    </>
  );
  if (page) {
    return (
      <div
        className="ew-atlas-page ew-atlas-page-right"
        role="region"
        aria-label={`${country} stations`}
        tabIndex={0}
        data-hall-country={country}
        data-hall-language={languageFilter ?? undefined}
      >
        {body}
      </div>
    );
  }
  return (
    <Sheet close={close} label={`${country} stations`} hideClose dataHallCountry={country} dataHallLanguage={languageFilter}>
      {body}
    </Sheet>
  );
}

export function PassportOverlay({
  stamps,
  playedCount,
  memberSince,
  travelerNumber,
  favorites = [],
  close,
  onReplay,
  onPlayFavorite,
  onFavorite,
  onFindCity,
  trailFootnote,
  page = false,
}: {
  /** The book stands on its own page (/passport), not in a sheet. */
  page?: boolean;
  stamps: PassportStamp[];
  playedCount: number;
  memberSince: number;
  travelerNumber?: string;
  favorites?: Station[];
  close: () => void;
  onReplay?: (stamp: PassportStamp) => void;
  onPlayFavorite?: (station: Station) => void;
  onFavorite?: (station: Station) => void;
  onFindCity?: () => void;
  trailFootnote?: React.ReactNode;
}) {
  const countries = new Set(stamps.map((stamp) => stamp.country));
  const languages = new Set(
    stamps.map((stamp) => stamp.language).filter(Boolean)
  );
  const ghosts = passportGhostSlots(stamps.length);
  const book = (
    <>
      <div className="ew-passport-book">
      <header className="ew-passport-head">
        <p className="ew-passport-edition"><span />Elsewhere<span /></p>
        <div>
          <h2>Passport</h2>
          <Eyebrow>
            TRAVELER Nº {travelerNumber || "000 001"} · MEMBER SINCE{" "}
            {new Date(memberSince)
              .toLocaleDateString(undefined, {
                month: "short",
                year: "numeric",
              })
              .toUpperCase()}
          </Eyebrow>
        </div>
      </header>
      <p className="ew-passport-lede">
        {stamps.length ? "You stayed." : "Your next hour is unwritten."}
      </p>
      <div className="ew-book">
        <div>
          <div className="rp-stats" role="list" aria-label="Lands on record">
            <Stat value={stamps.length} label="PLACES STAMPED" />
            <Stat value={countries.size} label="COUNTRIES" />
            <Stat value={playedCount} label="SIGNALS PLAYED" />
            <Stat value={languages.size} label="LANGUAGES HEARD" />
          </div>
          {favorites.length > 0 ? (
            <div className="mt-6">
              <div className="ew-kept-head">
                <Eyebrow tone="foil">KEPT SIGNALS</Eyebrow>
                {/* An .m3u file: the kept stations open in VLC and most radio players. */}
                <Button
                  variant="text"
                  className="ew-kept-save"
                  onClick={() => saveKeptStations(favorites)}
                  aria-label="Save kept signals as an .m3u file for other players"
                >
                  Save .m3u ↓
                </Button>
              </div>
              <div className="mt-3 space-y-1">
                {favorites.map((station) => (
                  <StationRow
                    key={station.uuid}
                    station={station}
                    active={false}
                    favorite
                    onPlay={() => onPlayFavorite?.(station)}
                    onFavorite={
                      onFavorite ? () => onFavorite(station) : undefined
                    }
                  />
                ))}
              </div>
            </div>
          ) : null}
        </div>
        <div>
          <Eyebrow tone="foil">
            STAMPS{stamps.length > 0 ? ` · ${stamps.length}` : ""}
          </Eyebrow>
          {stamps.length === 0 ? (
            <div className="ew-passport-empty" role="status">
              <p className="ew-passport-empty-rule">The first page is blank.</p>
              <p>
                Stay with a station for 60 seconds and the city stamps itself
                here.
              </p>
              {onFindCity ? (
                <Button className="mt-3" onClick={onFindCity}>
                  Find a city →
                </Button>
              ) : null}
            </div>
          ) : null}
            <>
              {stamps.length > 0 ? <p className="ew-passport-hint">
                Tap a stamp to land there again.
              </p> : null}
              <div className="rp-stamp-grid">
                {stamps.map((stamp, index) => {
                  const replay = stampReplayLabel(stamp);
                  return (
                    <button
                      type="button"
                      className="rp-stamp rp-stamp-ticket text-left"
                      data-ink={index % 3}
                      key={stamp.id}
                      onClick={() => onReplay?.(stamp)}
                      aria-label={replay}
                      title={replay}
                    >
                      <span className="ew-passport-postmark" aria-hidden="true">
                        <svg viewBox="0 0 140 140" fill="none">
                          <circle cx="66" cy="68" r="47" stroke="currentColor" strokeWidth="1.2" />
                          <circle cx="66" cy="68" r="40" stroke="currentColor" strokeDasharray="2 5" />
                          <circle cx="66" cy="68" r="13" fill="currentColor" opacity=".8" />
                          <path d="M8 68h116M66 10v116M20 22h92M20 114h92" stroke="currentColor" opacity=".6" />
                          <path d="M81 84c20-18 30 16 52-2M81 93c20-18 30 16 52-2M81 102c20-18 30 16 52-2" stroke="currentColor" />
                        </svg>
                        <span>{String(index + 1).padStart(2, "0")} / ELSEWHERE</span>
                      </span>
                      <span className="rp-stamp-main">
                        <Eyebrow tone="foil">
                          {stamp.countryCode || "--"} · {stamp.country}
                        </Eyebrow>
                        <h3>{stamp.city}</h3>
                        <p>{stamp.stationName}</p>
                        {stamp.language ? (
                          <p className="rp-stamp-lang">
                            {stamp.language.toUpperCase()}
                          </p>
                        ) : null}
                        <span className="rp-stamp-replay" aria-hidden="true">
                          Land again →
                        </span>
                      </span>
                      <span className="rp-stamp-stub">
                        <strong>
                          {new Date(stamp.stampedAt).toLocaleTimeString(undefined, {
                            hour: "2-digit",
                            minute: "2-digit",
                            hour12: false,
                          })}
                        </strong>
                        <em>
                          {new Date(stamp.stampedAt)
                            .toLocaleDateString(undefined, {
                              month: "short",
                              day: "numeric",
                            })
                            .toUpperCase()}
                        </em>
                        <small>{stamp.telemetry}</small>
                      </span>
                    </button>
                  );
                })}
                {Array.from({ length: ghosts }).map(
                  (_, index) =>
                    onFindCity ? (
                      <button
                        type="button"
                        className="rp-stamp rp-stamp-empty"
                        key={`empty-${index}`}
                        onClick={onFindCity}
                        aria-label="Find a city to stamp"
                      >
                        {String(stamps.length + index + 1).padStart(2, "0")}
                      </button>
                    ) : (
                      <div className="rp-stamp rp-stamp-empty" key={`empty-${index}`}>
                        {String(stamps.length + index + 1).padStart(2, "0")}
                      </div>
                    )
                )}
              </div>
              <p className="mt-6 rp-telemetry text-dust">
                Stay 60 seconds in a new city to ink the next page.
              </p>
            </>
        </div>
      </div>
      {trailFootnote}
      </div>
    </>
  );
  if (page) return <div className="ew-passport-page">{book}</div>;
  return (
    <Sheet close={close} label="Your Passport" className="ew-passport-overlay">
      {book}
    </Sheet>
  );
}
function Stat({ value, label }: { value: number; label: string }) {
  return (
    <div className="rp-stat" role="listitem">
      <strong>{value}</strong>
      <Eyebrow as="span">{label}</Eyebrow>
    </div>
  );
}
