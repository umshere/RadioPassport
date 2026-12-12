import { useCallback, useEffect, useState } from "react";
import { useNavigate } from "@remix-run/react";
import { useSecretTrail } from "~/state/secretTrail";
import type { HallReturnContext } from "~/utils/hallReturn";
import type { Station } from "~/types/radio";
import {
  countryCacheKey,
  countryCacheWith,
  fetchCountryDrilldown,
  type CountryDrilldownState,
} from "~/components/radio-passport/countryData";
import {
  OPEN_ATLAS_EVENT,
  OPEN_PASSPORT_EVENT,
  atlasRequested,
  passportRequested,
} from "~/components/radio-passport/productFlow";

const EMPTY_STATIONS: Station[] = [];

/**
 * The layers above the home: the Passport, and a country drilldown opened
 * from a stamp. The Atlas is a page of its own (/atlas): every door to it,
 * here, is a navigation. Owns the open state, the window events, the drilldown
 * cache and the secret-trail visits.
 */
export function useHomeOverlays(search: string, returnContext?: HallReturnContext | null) {
  const navigate = useNavigate();
  const goAtlas = useCallback(
    (open: boolean, countryName?: string) => {
      if (!open) return;
      navigate(countryName ? `/atlas?country=${encodeURIComponent(countryName)}` : "/atlas");
    },
    [navigate],
  );
  const setAtlas = useCallback((open: boolean) => goAtlas(open), [goAtlas]);
  const atlas = false;
  const [atlasQuery, setAtlasQuery] = useState("");
  const [countryView, setCountryView] = useState(() => returnContext?.country ? {
    country: returnContext.country,
    language: returnContext.language,
    scrollTop: returnContext.overlayScrollTop,
  } : null);
  const country = countryView?.country ?? null;
  const [countryCache, setCountryCache] = useState<
    Record<string, CountryDrilldownState>
  >({});
  const [passport, setPassport] = useState(false);

  const trailStage = useSecretTrail((state) => state.stage);
  const trailHydrate = useSecretTrail((state) => state.hydrate);
  const trailVisitPassport = useSecretTrail((state) => state.visitPassport);
  useEffect(() => trailHydrate(), [trailHydrate]);
  useEffect(() => {
    if (passport && trailStage === "passport") trailVisitPassport();
  }, [passport, trailStage, trailVisitPassport]);

  const loadCountry = useCallback(
    async (next: string, force = false) => {
      const key = countryCacheKey(next);
      if (!force && countryCache[key]) return;
      setCountryCache((current) =>
        countryCacheWith(current, next, { status: "loading", stations: [] })
      );
      try {
        const stations = await fetchCountryDrilldown(next);
        setCountryCache((current) =>
          countryCacheWith(current, next, { status: "ready", stations })
        );
      } catch (error) {
        setCountryCache((current) =>
          countryCacheWith(current, next, {
            status: "error",
            stations: [],
            message:
              error instanceof Error
                ? error.message
                : "We could not load this live country catalog.",
          })
        );
      }
    },
    [countryCache]
  );

  useEffect(() => {
    if (!country) return;
    const state = countryCache[countryCacheKey(country)];
    if (state) return;
    void loadCountry(country);
  }, [country, countryCache, loadCountry]);

  const chooseCountry = useCallback(
    (next: string) => goAtlas(true, next),
    [goAtlas]
  );
  const closeCountry = useCallback(() => setCountryView(null), []);

  const countryDrilldown = country
    ? countryCache[countryCacheKey(country)] ?? null
    : null;
  const countryStations = countryDrilldown?.stations ?? EMPTY_STATIONS;

  useEffect(() => {
    if (passportRequested(search)) setPassport(true);
    // An old ?atlas=1 link: the Atlas is its own page now.
    if (atlasRequested(search)) navigate("/atlas", { replace: true });
  }, [search, navigate]);

  useEffect(() => {
    const open = () => setPassport(true);
    window.addEventListener(OPEN_PASSPORT_EVENT, open);
    return () => window.removeEventListener(OPEN_PASSPORT_EVENT, open);
  }, []);

  useEffect(() => {
    const open = () => navigate("/atlas");
    window.addEventListener(OPEN_ATLAS_EVENT, open);
    return () => window.removeEventListener(OPEN_ATLAS_EVENT, open);
  }, [navigate]);

  return {
    countryView,
    atlas,
    setAtlas,
    atlasQuery,
    setAtlasQuery,
    country,
    closeCountry,
    countryCache,
    countryDrilldown,
    countryStations,
    loadCountry,
    chooseCountry,
    passport,
    setPassport,
  };
}
