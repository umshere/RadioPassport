import { PlayGlyph } from "~/components/PlayGlyph";
import { LikeBurstGlyph } from "~/components/ui/LikeBurstGlyph";
import { LiveLevelBars } from "~/components/ui/LiveLevelBars";
import { useBurstTrigger } from "~/hooks/useBurstTrigger";
import { useEffect, useRef, useState } from "react";
import { Link, useLoaderData } from "@remix-run/react";
import type { loader } from "~/routes/artist.$id";
import type { Station } from "~/types/radio";
import { VOICE } from "~/components/keeper/keeperVoice";
import { HourIcon } from "~/components/radio-passport/HourRail";
import { StationMark } from "~/components/home/HomeDepartures";
import { tidyStationName } from "~/components/keeper/keeperFacts";
import { shortCountry } from "~/components/radio-passport/StationRow";
import { homeDepartures } from "~/components/home/homeModel";
import { useHydrated } from "~/hooks/useHydrated";
import { usePlayerStore } from "~/state/playerStore";
import { useJourneyStore } from "~/state/journeyStore";
import { useRoomStore } from "~/state/roomStore";
import { createQueueSession } from "~/utils/playerQueue";
import { solarHourFromLocal, stationLocalDate } from "~/utils/localTime";
import { genreByFamily, genrePath, soundTickets } from "~/components/genre/genrePage";
import { SoundTicketLink } from "~/components/genre/SoundTicketLink";
import {
  artistInitial,
  artistPath,
  displayTags,
  GROUP_FAMILIES,
  heroPhotoFallBack,
  heroPhotoFor,
  heroPhotoStart,
} from "./artistPage";

/** A minute clock for the station’s local time. */
function useMinute(enabled: boolean): Date {
  const [now, setNow] = useState(() => new Date());
  useEffect(() => {
    if (!enabled) return;
    setNow(new Date());
    const id = window.setInterval(() => setNow(new Date()), 60_000);
    return () => window.clearInterval(id);
  }, [enabled]);
  return now;
}

function Hero({ small, large, label }: { small: string | null; large: string | null; label: string }) {
  const [stored, setStored] = useState(() => heroPhotoStart(small, large));
  // Another artist reached by a link keeps this component: start its photo fresh.
  const shown = heroPhotoFor(stored, small, large);
  if (shown !== stored) setStored(shown);
  const { src, failed } = shown;
  const ref = useRef<HTMLImageElement>(null);
  const fallBack = () => {
    // The large Commons thumb can fail for small originals; the local copy is always there.
    setStored((current) => heroPhotoFallBack(heroPhotoFor(current, small, large), small));
  };
  // An image that failed before hydration fired its error with no one listening.
  useEffect(() => {
    const img = ref.current;
    if (img && img.complete && img.naturalWidth === 0) fallBack();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [src]);
  if (!src || failed) {
    return (
      <div className="ew-artist-page-letter" aria-hidden="true">
        {artistInitial(label)}
      </div>
    );
  }
  return (
    <img
      className="ew-artist-page-photo"
      key={src}
      src={src}
      alt=""
      decoding="async"
      ref={ref}
      onError={fallBack}
    />
  );
}

/**
 * The artist page pairs a portrait with the dedicated stream and the
 * listening controls. Around it, only what is true:
 * the station's own clock, tags and title, the Keeper's labelled notebook,
 * and how much of their sound is live right now.
 */
export function ArtistPoster() {
  const { route, photo, notebook, sound, others } = useLoaderData<typeof loader>();
  const hydrated = useHydrated();
  const now = useMinute(hydrated);

  const stations = route.stops.map((stop) => stop.station) as unknown as Station[];
  const station = stations[0]!;
  const stationName = route.stops[0]!.name || station.name;
  const group = VOICE.artistPageGroup[route.group] ?? "";

  const startStation = usePlayerStore((s) => s.startStation);
  const togglePlay = usePlayerStore((s) => s.togglePlay);
  const nowPlaying = usePlayerStore((s) => s.nowPlaying);
  const isPlaying = usePlayerStore((s) => s.isPlaying);
  const recordPlayed = useJourneyStore((s) => s.recordPlayed);
  const toggleFavorite = useJourneyStore((s) => s.toggleFavorite);
  const kept = useJourneyStore((s) => s.favoriteStationIds.includes(station.uuid));
  const keepBurst = useBurstTrigger(hydrated && kept, station.uuid);
  const room = useRoomStore((s) => s.room);

  const ours = stations.some((s) => s.uuid === nowPlaying?.uuid);
  const playing = hydrated && ours && isPlaying;
  const track = room.stationId && stations.some((s) => s.uuid === room.stationId) ? room.signal.track : null;
  const onAir = hydrated && track?.title ? [track.title, track.artist].filter(Boolean).join(" · ") : null;

  const there = hydrated ? homeDepartures([station], now)[0] : null;
  const tags = displayTags(station.tagList ?? (station.tags ? station.tags.split(",") : []), route.label);

  const soundName = group || route.label;
  const skies = (GROUP_FAMILIES[route.group] ?? []).flatMap((family) => genreByFamily(family) ?? []);
  // Each style word is a ticket to its sky; a word with no sky of its own
  // goes to this artist's own sound.
  const tickets = soundTickets(tags, skies[0] ?? null);
  const related: Station[] = sound;
  const hasSound = related.length > 0;
  const hasListening = tickets.length > 0 || hasSound;

  const play = () => {
    if (ours) {
      togglePlay();
      return;
    }
    startStation(station, {
      autoPlay: true,
      queueSession: createQueueSession({
        sourceType: "keeper_route",
        sourceLabel: route.label,
        stations,
        seed: route.id,
      }),
    });
    recordPlayed(station.uuid);
  };

  const playRelated = (pick: Station) => {
    if (pick.uuid === nowPlaying?.uuid) {
      togglePlay();
      return;
    }
    startStation(pick, {
      autoPlay: true,
      queueSession: createQueueSession({
        sourceType: "direct",
        sourceLabel: soundName,
        stations: [pick, ...related.filter((item) => item.uuid !== pick.uuid)],
      }),
    });
    recordPlayed(pick.uuid);
  };

  return (
    <main className="rp-home ew-artist-page" data-listening={hasListening || undefined}>
      <div className="ew-artist-pane-left">
      <header className="ew-artist-page-hero">
        <div className="ew-artist-page-head">
          {group ? <p className="ew-artist-page-eyebrow">{VOICE.artistPageEyebrow(group)}</p> : null}
          <h1 className="ew-artist-page-name">{route.label}</h1>
          <p className="ew-artist-page-telemetry">
            {playing ? <span className="ew-artist-page-signal" aria-hidden="true"><i /><i /><i /><i /><i /></span> : null}
            {there?.solar ? <HourIcon hour={there.solar} /> : null}
            {there?.solar && there.clock ? <span>{VOICE.artistPageThere(there.solar, there.clock)}</span> : null}
            <span className="ew-artist-page-station">{stationName}</span>
          </p>
          <div className="ew-artist-page-actions">
            <button
              type="button"
              className="ew-artist-page-play"
              aria-pressed={playing}
              onClick={play}
            >
              <PlayGlyph className="ew-play-glyph" paused={playing} />
              {playing ? VOICE.artistPagePlaying : VOICE.artistPagePlay}
            </button>
            <button
              type="button"
              className="ew-artist-page-keep"
              aria-pressed={hydrated && kept}
              onClick={() => toggleFavorite(station.uuid, station)}
            >
              <LikeBurstGlyph on={hydrated && kept} bursting={keepBurst} size={16} />
              {hydrated && kept ? VOICE.artistPageKept : VOICE.artistPageKeep}
            </button>
          </div>
          {onAir ? (
            <p className="ew-artist-page-onair">
              <span className="ew-artist-page-onair-label">{VOICE.artistPageOnAir}</span> {onAir}
            </p>
          ) : null}
        </div>
        <div className="ew-artist-page-portrait">
          <Hero key={route.id} small={photo?.small ?? null} large={photo?.large ?? null} label={route.label} />
          <div className="ew-artist-page-tint" aria-hidden="true" />
        </div>
      </header>

      {hasListening ? (
        <div className="ew-artist-page-listening">
            {tickets.length > 0 ? (
              <nav className="ew-artist-page-tickets" aria-label={VOICE.artistPageTags}>
                <ul>
                  {tickets.map((ticket) => (
                    <li key={ticket.text}>
                      <SoundTicketLink ticket={ticket} />
                    </li>
                  ))}
                </ul>
              </nav>
            ) : null}

            {hasSound ? (
              <section className="ew-artist-page-sound" aria-label={VOICE.artistPageSoundTitle(soundName, sound.length)}>
                <h2>{VOICE.artistPageSoundTitle(soundName, sound.length)}</h2>
                {skies.length > 0 ? (
                  <p className="ew-artist-page-skies">
                    {skies.map((sky) => (
                      <Link key={sky.slug} to={genrePath(sky.slug)} prefetch="intent">
                        {VOICE.artistPageSoundLink(sky.name)} →
                      </Link>
                    ))}
                  </p>
                ) : null}
                <ul className="ew-artist-station-list" tabIndex={0} aria-label={VOICE.artistPageRelatedStations}>
                  {related.map((item) => {
                    const name = tidyStationName(item.name) || item.name;
                    const active = hydrated && isPlaying && nowPlaying?.uuid === item.uuid;
                    const rowDate = hydrated ? stationLocalDate(item) : null;
                    const rowHour = rowDate
                      ? solarHourFromLocal(rowDate).toLowerCase()
                      : there?.solar?.toLowerCase();
                    return (
                      <li key={item.uuid}>
                        <button
                          type="button"
                          className="ew-artist-station-row"
                          data-hour={rowHour ?? undefined}
                          aria-label={active ? `Pause ${name}` : `Play ${name}`}
                          aria-pressed={active}
                          onClick={() => playRelated(item)}
                        >
                          <span className="ew-artist-station-play" aria-hidden="true">
                            {active ? <LiveLevelBars /> : <PlayGlyph paused={active} />}
                          </span>
                          <StationMark station={item} name={name} />
                          <span className="ew-artist-station-name">{name}</span>
                          {item.country ? <span className="ew-artist-station-place">{shortCountry(item.country)}</span> : null}
                        </button>
                      </li>
                    );
                  })}
                </ul>
              </section>
            ) : null}
        </div>
      ) : null}
      </div>
      <div className="ew-artist-pane-right">
        <div className="ew-artist-page-editorial">
          <section className="ew-artist-page-keeper" aria-label={VOICE.artistPageKeeperTitle}>
            <img src="/keeper/idle.webp" alt="" width={96} height={96} loading="lazy" decoding="async" />
            <p>{VOICE.artistPageKeeper(route.label)}</p>
          </section>

          {notebook ? (
            <section className="ew-artist-page-notebook" aria-label={VOICE.artistPageNotebook}>
              <h2>{VOICE.artistPageNotebook}</h2>
              <div className="ew-artist-page-cards">
                {notebook.cards.map((card, index) => (
                  <blockquote key={index} className="ew-artist-page-card" data-tilt={index % 3}>
                    <p>{card}</p>
                  </blockquote>
                ))}
              </div>
              <a className="ew-artist-page-source" href={notebook.pageUrl} target="_blank" rel="noreferrer">
                {VOICE.artistPageNotebookSource} {"\u2197\uFE0E"}
              </a>
            </section>
          ) : null}
        </div>

      {others.length > 0 ? (
        <section className="ew-artist-page-faces" aria-label={VOICE.artistPageFaces}>
          <h2>{VOICE.artistPageFaces}</h2>
          <ul className="ew-artist-page-collage">
            {others.map((other) => (
              <li key={other.id}>
                <Link to={artistPath(other.id)} prefetch="intent">
                  {other.photo ? (
                    <img src={other.photo} alt="" width={120} height={120} loading="lazy" decoding="async" />
                  ) : (
                    <b aria-hidden="true">{artistInitial(other.label)}</b>
                  )}
                  <span>{other.label}</span>
                </Link>
              </li>
            ))}
          </ul>
        </section>
      ) : null}

      <footer className="ew-artist-page-credits">
        {photo ? (
          <a href={photo.page} target="_blank" rel="noreferrer">
            {VOICE.artistPagePhoto(photo.author, photo.license)}
          </a>
        ) : null}
        {notebook ? <span>{VOICE.artistPageWords}</span> : null}
        <Link to="/">{VOICE.artistPageBack} →</Link>
      </footer>
      </div>
    </main>
  );
}
