import type { Station } from "~/types/radio";
import type { PassportStamp } from "~/state/journeyStore";
import type { useHomeOverlays } from "~/hooks/home/useHomeOverlays";
import {
  findCityFromPassport,
  resolveStampReplay,
} from "./productFlow";
import { AtlasOverlay, CountryOverlay, PassportOverlay } from "./Overlays";
import { TrailWhisper } from "./TrailWhisper";
import { Sheet } from "~/components/ui/Sheet";
import { Eyebrow } from "~/components/ui/Eyebrow";
import { VOICE } from "~/components/keeper/keeperVoice";


type Props = {
  overlays: ReturnType<typeof useHomeOverlays>;
  countries: React.ComponentProps<typeof AtlasOverlay>["countries"];
  stations: Station[];
  catalog: Station[];
  favorites: string[];
  favoriteStations: Station[];
  stamps: PassportStamp[];
  playedCount: number;
  memberSince: React.ComponentProps<typeof PassportOverlay>["memberSince"];
  travelerNumber: React.ComponentProps<typeof PassportOverlay>["travelerNumber"];
  selectedPool: Station[];
  play: (
    station: Station,
    pool?: Station[],
    label?: string,
  ) => void;
  playAtlas: (station: Station, pool: Station[], label: string) => void;
  toggleFavorite: (id: string, station?: Station) => void;
  /** The Hall is open as a Book Spread: Atlas and a country share one sheet. */
  spread?: boolean;
};

/** Atlas, country drilldown and Passport: the layers above the home. */
export function HomeOverlays({
  overlays,
  countries,
  stations,
  catalog,
  favorites,
  favoriteStations,
  stamps,
  playedCount,
  memberSince,
  travelerNumber,
  selectedPool,
  play,
  playAtlas,
  toggleFavorite,
  spread = false,
}: Props) {
  const {
    atlas,
    setAtlas,
    atlasQuery,
    setAtlasQuery,
    country,
    countryView,
    closeCountry,
    countryDrilldown,
    countryStations,
    loadCountry,
    chooseCountry,
    passport,
    setPassport,
  } = overlays;
  const openBook = () => {
    setAtlas(false);
    closeCountry();
    setPassport(true);
  };
  const countryPage = (page: boolean) =>
    country ? (
      <CountryOverlay
        key={country}
        page={page}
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
  // On a Book Spread the Atlas and the chosen country are two pages of one
  // sheet: countries on the left, that country's stations on the right, each
  // scrolling on its own. Unfold or fold and the same choice carries over.
  const atlasSpread = spread && (atlas || Boolean(country)) && !passport;
  return (
    <>
      {atlasSpread && (
        <Sheet
          close={() => {
            closeCountry();
            setAtlas(false);
          }}
          label="Atlas"
          hideClose
          focusContainerOnOpen
          className="ew-atlas-spread"
        >
          <AtlasOverlay
            page
            countries={countries}
            stations={stations}
            query={atlasQuery}
            setQuery={setAtlasQuery}
            close={() => setAtlas(false)}
            openCountry={chooseCountry}
            selectedCountry={country}
            trailFootnote={<TrailWhisper onOpenBook={openBook} />}
          />
          {country ? countryPage(true) : (
            <div className="ew-atlas-page ew-atlas-page-right ew-atlas-pick" role="region" aria-label="Stations" tabIndex={0}>
              <Eyebrow>STATIONS</Eyebrow>
              <p className="ew-atlas-pick-line">{VOICE.atlasSpreadPick}</p>
              <p className="ew-atlas-pick-sub">{VOICE.atlasSpreadPickSub}</p>
            </div>
          )}
        </Sheet>
      )}
      {!atlasSpread && atlas && !country && (
        <AtlasOverlay
          countries={countries}
          stations={stations}
          query={atlasQuery}
          setQuery={setAtlasQuery}
          close={() => setAtlas(false)}
          openCountry={chooseCountry}
          trailFootnote={<TrailWhisper onOpenBook={openBook} />}
        />
      )}
      {!atlasSpread && country ? countryPage(false) : null}
      {passport && (
        <PassportOverlay
          stamps={stamps}
          playedCount={playedCount}
          memberSince={memberSince}
          travelerNumber={travelerNumber}
          favorites={favoriteStations}
          close={() => setPassport(false)}
          onFindCity={() => {
            const next = findCityFromPassport();
            setPassport(next.passport);
            setAtlas(next.atlas);
          }}
          onReplay={(stamp) => {
            const resolved = resolveStampReplay(stamp, [
              ...stations,
              ...catalog,
              ...countryStations,
            ]);
            if (resolved.station) {
              play(resolved.station, selectedPool, stamp.city);
              setPassport(false);
              return;
            }
            setPassport(false);
            if (resolved.fallback === "country" && stamp.country) {
              chooseCountry(stamp.country);
              return;
            }
            setAtlas(true);
          }}
          onPlayFavorite={(station) => {
            play(station, selectedPool, "Favorites");
            setPassport(false);
          }}
          onFavorite={(station) => toggleFavorite(station.uuid, station)}
          trailFootnote={<TrailWhisper onOpenBook={openBook} />}
        />
      )}
      {!atlas && !country && !passport ? <TrailWhisper onOpenBook={openBook} /> : null}
    </>
  );
}
