import { PlayGlyph } from "~/components/PlayGlyph";
import { useEffect, useMemo, useRef, useState } from "react";
import { Link, useLoaderData } from "@remix-run/react";
import type { loader } from "~/routes/artist.$id";
import type { Station } from "~/types/radio";
import type { SolarHour } from "~/utils/localTime";
import { VOICE } from "~/components/keeper/keeperVoice";
import { HourIcon } from "~/components/radio-passport/HourRail";
import { homeDepartures } from "~/components/home/homeModel";
import { hourCounts } from "~/components/home/homeShelves";
import { useHydrated } from "~/hooks/useHydrated";
import { usePlayerStore } from "~/state/playerStore";
import { useJourneyStore } from "~/state/journeyStore";
import { useRoomStore } from "~/state/roomStore";
import { createQueueSession } from "~/utils/playerQueue";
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
  SOUND_MIN,
} from "./artistPage";

const HOURS: readonly SolarHour[] = ["Dawn", "Midday", "Dusk", "Night"];

/** A minute clock, so the hour band and the telemetry stay true while the page is open. */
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
 * The artist page, "Poster": a full-bleed photo with the name large over it,
 * the stream given to them one tap away, and around it only what is true:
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
  const room = useRoomStore((s) => s.room);

  const ours = stations.some((s) => s.uuid === nowPlaying?.uuid);
  const playing = hydrated && ours && isPlaying;
  const track = room.stationId && stations.some((s) => s.uuid === room.stationId) ? room.signal.track : null;
  const onAir = hydrated && track?.title ? [track.title, track.artist].filter(Boolean).join(" · ") : null;

  const there = hydrated ? homeDepartures([station], now)[0] : null;
  const tags = displayTags(station.tagList ?? (station.tags ? station.tags.split(",") : []), route.label);

  const soundRows = useMemo(() => (hydrated ? homeDepartures(sound as unknown as Station[], now) : []), [hydrated, sound, now]);
  const counts = useMemo(() => (hydrated ? hourCounts(sound as unknown as Station[], now) : null), [hydrated, sound, now]);
  const soundName = group || route.label;
  const skies = (GROUP_FAMILIES[route.group] ?? []).flatMap((family) => genreByFamily(family) ?? []);
  // Each style word is a ticket to its sky; a word with no sky of its own
  // goes to this artist's own sound.
  const tickets = soundTickets(tags, skies[0] ?? null);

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

  const playHour = (hour: SolarHour) => {
    const pool = soundRows.filter((row) => row.solar === hour).map((row) => row.station);
    if (pool.length === 0) return;
    const pick = pool[Math.floor(Math.random() * pool.length)]!;
    startStation(pick, {
      autoPlay: true,
      queueSession: createQueueSession({
        sourceType: "direct",
        sourceLabel: `${soundName} · ${hour}`,
        stations: [pick, ...pool.filter((s) => s.uuid !== pick.uuid)],
      }),
    });
    recordPlayed(pick.uuid);
  };

  return (
    <main className="rp-home ew-artist-page">
      <header className="ew-artist-page-hero">
        <Hero key={route.id} small={photo?.small ?? null} large={photo?.large ?? null} label={route.label} />
        <div className="ew-artist-page-tint" aria-hidden="true" />
        <div className="ew-artist-page-head">
          {group ? <p className="ew-artist-page-eyebrow">{VOICE.artistPageEyebrow(group)}</p> : null}
          <h1 className="ew-artist-page-name">{route.label}</h1>
          <p className="ew-artist-page-telemetry">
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
              {hydrated && kept ? VOICE.artistPageKept : VOICE.artistPageKeep}
            </button>
          </div>
          {onAir ? (
            <p className="ew-artist-page-onair">
              <span className="ew-artist-page-onair-label">{VOICE.artistPageOnAir}</span> {onAir}
            </p>
          ) : null}
        </div>
      </header>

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

      <section className="ew-artist-page-keeper" aria-label={VOICE.artistPageKeeperTitle}>
        <img src="/keeper/idle.webp" alt="" width={96} height={96} loading="lazy" decoding="async" />
        <p>{VOICE.artistPageKeeper(route.label)}</p>
      </section>

      {sound.length >= SOUND_MIN ? (
        <section className="ew-artist-page-sound" aria-label={VOICE.artistPageSoundTitle(soundName, sound.length)}>
          <h2>{VOICE.artistPageSoundTitle(soundName, sound.length)}</h2>
          <p className="ew-artist-page-hint">{VOICE.artistPageSoundHint}</p>
          {skies.length > 0 ? (
            <p className="ew-artist-page-skies">
              {skies.map((sky) => (
                <Link key={sky.slug} to={genrePath(sky.slug)} prefetch="intent">
                  {VOICE.artistPageSoundLink(sky.name)} →
                </Link>
              ))}
            </p>
          ) : null}
          <div className="ew-artist-page-hours">
            {HOURS.map((hour) => {
              const count = counts?.[hour] ?? null;
              return (
                <button
                  type="button"
                  key={hour}
                  className="ew-artist-page-hour"
                  data-hour={hour.toLowerCase()}
                  disabled={count === 0}
                  aria-label={count === null ? hour : VOICE.artistPageSoundHour(hour, count)}
                  onClick={() => playHour(hour)}
                >
                  <HourIcon hour={hour} />
                  <b>{count ?? "·"}</b>
                  <span>{hour}</span>
                </button>
              );
            })}
          </div>
        </section>
      ) : null}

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

      {others.length > 0 ? (
        <section className="ew-artist-page-faces" aria-label={VOICE.artistPageFaces}>
          <h2>{VOICE.artistPageFaces}</h2>
          <ul className="ew-artist-page-collage">
            {others.map((other, index) => (
              <li key={other.id} data-tilt={index % 4}>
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
    </main>
  );
}
