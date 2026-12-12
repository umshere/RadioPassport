import type { Station } from "~/types/radio";
import type { useHomeOverlays } from "~/hooks/home/useHomeOverlays";
import { CountryOverlay } from "./Overlays";
import { TrailWhisper } from "./TrailWhisper";

type Props = {
  overlays: ReturnType<typeof useHomeOverlays>;
  favorites: string[];
  playAtlas: (station: Station, pool: Station[], label: string) => void;
  toggleFavorite: (id: string, station?: Station) => void;
};

/** What is left above the home: a country drilldown and the trail whisper. */
export function HomeOverlays({ overlays, favorites, playAtlas, toggleFavorite }: Props) {
  const {
    setAtlas,
    country,
    countryView,
    closeCountry,
    countryDrilldown,
    countryStations,
    loadCountry,
    setPassport,
  } = overlays;
  const openBook = () => {
    closeCountry();
    setPassport(true);
  };
  const countryPage = () =>
    country ? (
      <CountryOverlay
        key={country}
                country={country}
        initialLanguageFilter={countryView?.language}
        returnScrollTop={countryView?.scrollTop}
        stations={countryStations}
        drilldown={countryDrilldown}
        onRetry={() => void loadCountry(country, true)}
        favorites={favorites}
        onBack={() => {
          closeCountry();
          setAtlas(true);
        }}
        close={closeCountry}
        onPlay={(station, pool, label) => playAtlas(station, pool, label)}
        onFavorite={toggleFavorite}
      />
    ) : null;
  return (
    <>
      {country ? countryPage() : null}
      {!country ? <TrailWhisper onOpenBook={openBook} /> : null}
    </>
  );
}
