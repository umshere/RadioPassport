import { useCallback, useEffect, useRef, useState, type CSSProperties } from "react";
import { useLoaderData, useNavigate, useSearchParams } from "@remix-run/react";
import type { loader } from "~/routes/atlas";
import { Eyebrow } from "~/components/ui/Eyebrow";
import { AtlasSectionTabs } from "~/components/atlas/AtlasSectionTabs";
import { VOICE } from "~/components/keeper/keeperVoice";
import { AtlasOverlay, CountryOverlay } from "~/components/radio-passport/Overlays";
import { TrailWhisper } from "~/components/radio-passport/TrailWhisper";
import { homeWithPassportHref } from "~/components/radio-passport/productFlow";
import {
  countryCacheKey,
  countryCacheWith,
  fetchCountryDrilldown,
  type CountryDrilldownState,
} from "~/components/radio-passport/countryData";
import { useFloorClearance } from "~/components/desk/deskHooks";
import { useJourneyStore } from "~/state/journeyStore";
import { usePlayerStore } from "~/state/playerStore";
import { useSecretTrail } from "~/state/secretTrail";
import { createQueueSession } from "~/utils/playerQueue";
import type { Station } from "~/types/radio";

const NO_STATIONS: Station[] = [];

/**
 * The Atlas as a page of its own (it used to be a sheet over the Hall). Countries
 * on the left, the chosen country's stations on the right; on a phone one at a
 * time. The chosen country lives in the address (?country=) so Back steps from a
 * country to the list, then out of the Atlas. The stage light is the page behind.
 */
export function AtlasPage() {
  const { countries, stations } = useLoaderData<typeof loader>();
  const navigate = useNavigate();
  const [params, setParams] = useSearchParams();
  const country = params.get("country");
  const language = params.get("language");
  const pageRef = useRef<HTMLElement>(null);
  const pageBox = useFloorClearance(pageRef);
  const [query, setQuery] = useState("");
  const [cache, setCache] = useState<Record<string, CountryDrilldownState>>({});

  const favorites = useJourneyStore((state) => state.favoriteStationIds);
  const toggleFavorite = useJourneyStore((state) => state.toggleFavorite);
  const recordPlayed = useJourneyStore((state) => state.recordPlayed);
  const startStation = usePlayerStore((state) => state.startStation);

  const trailStage = useSecretTrail((state) => state.stage);
  const trailHydrate = useSecretTrail((state) => state.hydrate);
  const trailVisitAtlas = useSecretTrail((state) => state.visitAtlas);
  useEffect(() => trailHydrate(), [trailHydrate]);
  useEffect(() => {
    if (trailStage === "atlas") trailVisitAtlas();
  }, [trailStage, trailVisitAtlas]);

  const load = useCallback(async (name: string) => {
    setCache((current) => countryCacheWith(current, name, { status: "loading", stations: [] }));
    try {
      const list = await fetchCountryDrilldown(name);
      setCache((current) => countryCacheWith(current, name, { status: "ready", stations: list }));
    } catch (error) {
      setCache((current) =>
        countryCacheWith(current, name, {
          status: "error",
          stations: [],
          message: error instanceof Error ? error.message : "We could not load this live country catalog.",
        }),
      );
    }
  }, []);

  useEffect(() => {
    if (!country || cache[countryCacheKey(country)]) return;
    void load(country);
  }, [country, cache, load]);

  const chooseCountry = useCallback(
    (name: string) => setParams({ country: name }, { preventScrollReset: true }),
    [setParams],
  );
  const closeCountry = useCallback(
    () => setParams({}, { preventScrollReset: true }),
    [setParams],
  );

  const playAtlas = useCallback(
    (station: Station, pool: Station[], label: string) => {
      const queue = createQueueSession({
        sourceType: "atlas",
        sourceLabel: label,
        stations: pool,
        context: { country: station.country, view: "atlas" },
        seed: `atlas:${label}:${station.uuid}`,
      });
      startStation(station, { autoPlay: true, queueSession: queue });
      recordPlayed(station.uuid);
    },
    [recordPlayed, startStation],
  );

  const drilldown = country ? cache[countryCacheKey(country)] ?? null : null;
  const footnote = <TrailWhisper onOpenBook={() => navigate(homeWithPassportHref())} />;

  return (
    <main
      ref={pageRef}
      className="ew-home ew-atlas-route"
      data-country={country ? "open" : "none"}
      style={
        {
          "--home-floor": `${pageBox.floor}px`,
          "--home-h": pageBox.height ? `${pageBox.height}px` : undefined,
        } as CSSProperties
      }
    >
      <AtlasSectionTabs active="places" />
      <div className="ew-atlas-route-inner">
        <AtlasOverlay
          page
          countries={countries}
          stations={stations}
          query={query}
          setQuery={setQuery}
          close={closeCountry}
          openCountry={chooseCountry}
          selectedCountry={country}
          trailFootnote={footnote}
        />
        {country ? (
          <CountryOverlay
            key={`${country}:${language ?? ""}`}
            page
            country={country}
            initialLanguageFilter={language}
            stations={drilldown?.stations ?? NO_STATIONS}
            drilldown={drilldown}
            onRetry={() => void load(country)}
            favorites={favorites}
            onBack={closeCountry}
            close={closeCountry}
            onPlay={playAtlas}
            onFavorite={toggleFavorite}
          />
        ) : (
          <div
            className="ew-atlas-page ew-atlas-page-right ew-atlas-pick"
            role="region"
            aria-label="Stations"
            tabIndex={0}
          >
            <Eyebrow>STATIONS</Eyebrow>
            <p className="ew-atlas-pick-line">{VOICE.atlasSpreadPick}</p>
            <p className="ew-atlas-pick-sub">{VOICE.atlasSpreadPickSub}</p>
          </div>
        )}
      </div>
    </main>
  );
}
