import { useEffect, useMemo, useRef, type CSSProperties } from "react";
import { useLoaderData, useNavigate } from "@remix-run/react";
import type { loader } from "~/routes/passport";
import { PassportOverlay } from "~/components/radio-passport/Overlays";
import { TrailWhisper } from "~/components/radio-passport/TrailWhisper";
import { homeWithAtlasHref, resolveStampReplay } from "~/components/radio-passport/productFlow";
import { useFloorClearance } from "~/components/desk/deskHooks";
import { useJourneyStore, type PassportStamp } from "~/state/journeyStore";
import { usePlayerStore } from "~/state/playerStore";
import { useSecretTrail } from "~/state/secretTrail";
import { createQueueSession } from "~/utils/playerQueue";
import { resolveKeptSignals } from "~/state/favoriteSnapshot";
import type { Station } from "~/types/radio";

/**
 * The Passport as a page of its own (it used to be a sheet over the Hall).
 * Stamps and saved stations live on this device; a stamp replays its station
 * if the live board still holds it, else opens that country in the Atlas.
 */
export function PassportPage() {
  const { stations } = useLoaderData<typeof loader>();
  const navigate = useNavigate();
  const pageRef = useRef<HTMLElement>(null);
  const pageBox = useFloorClearance(pageRef);

  const ready = useJourneyStore((state) => state.hydrated);
  const stamps = useJourneyStore((state) => state.stamps);
  const played = useJourneyStore((state) => state.playedStationIds);
  const memberSince = useJourneyStore((state) => state.memberSince);
  const travelerNumber = useJourneyStore((state) => state.travelerNumber);
  const favorites = useJourneyStore((state) => state.favoriteStationIds);
  const favoriteSnapshots = useJourneyStore((state) => state.favoriteStations);
  const toggleFavorite = useJourneyStore((state) => state.toggleFavorite);
  const recordPlayed = useJourneyStore((state) => state.recordPlayed);
  const startStation = usePlayerStore((state) => state.startStation);

  const trailStage = useSecretTrail((state) => state.stage);
  const trailHydrate = useSecretTrail((state) => state.hydrate);
  const trailVisitPassport = useSecretTrail((state) => state.visitPassport);
  useEffect(() => trailHydrate(), [trailHydrate]);
  useEffect(() => {
    if (trailStage === "passport") trailVisitPassport();
  }, [trailStage, trailVisitPassport]);

  const favoriteStations = useMemo(
    () => resolveKeptSignals(favorites, favoriteSnapshots, stations).slice(0, 8),
    [favoriteSnapshots, favorites, stations],
  );

  const play = (station: Station, pool: Station[], label: string) => {
    const queue = createQueueSession({
      sourceType: "atlas",
      sourceLabel: label,
      stations: pool,
      context: { country: station.country, view: "atlas" },
      seed: `passport:${label}:${station.uuid}`,
    });
    startStation(station, { autoPlay: true, queueSession: queue });
    recordPlayed(station.uuid);
  };

  const replay = (stamp: PassportStamp) => {
    const resolved = resolveStampReplay(stamp, [...favoriteStations, ...stations]);
    if (resolved.station) play(resolved.station, stations, stamp.city);
    else if (resolved.fallback === "country" && stamp.country)
      navigate(`/atlas?country=${encodeURIComponent(stamp.country)}`);
    else navigate(homeWithAtlasHref());
  };

  return (
    <main
      ref={pageRef}
      className="ew-home ew-passport-route"
      style={
        {
          "--home-floor": `${pageBox.floor}px`,
          "--home-h": pageBox.height ? `${pageBox.height}px` : undefined,
        } as CSSProperties
      }
    >
      {ready ? (
        <PassportOverlay
          page
          stamps={stamps}
          playedCount={played.length}
          memberSince={memberSince}
          travelerNumber={travelerNumber}
          favorites={favoriteStations}
          close={() => navigate("/")}
          onFindCity={() => navigate(homeWithAtlasHref())}
          onReplay={replay}
          onPlayFavorite={(station) => play(station, favoriteStations, "Favorites")}
          onFavorite={(station) => toggleFavorite(station.uuid, station)}
          trailFootnote={<TrailWhisper onOpenBook={() => window.scrollTo({ top: 0 })} />}
        />
      ) : null}
    </main>
  );
}
