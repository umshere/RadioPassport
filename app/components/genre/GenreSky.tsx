import { PlayGlyph } from "~/components/PlayGlyph";
import { LiveLevelBars } from "~/components/ui/LiveLevelBars";
import { type ReactNode, useEffect, useMemo, useState, type CSSProperties } from "react";
import { Link, useLoaderData } from "@remix-run/react";
import type { loader } from "~/routes/genre.$slug";
import type { Station } from "~/types/radio";
import type { SolarHour } from "~/utils/localTime";
import { VOICE } from "~/components/keeper/keeperVoice";
import { tidyStationName } from "~/components/keeper/keeperFacts";
import { HourIcon } from "~/components/radio-passport/HourRail";
import { shortCountry } from "~/components/radio-passport/StationRow";
import { homeDepartures, type HomeDeparture } from "~/components/home/homeModel";
import { hourCounts } from "~/components/home/homeShelves";
import { HomeGenreStrip } from "~/components/home/HomeGenreStrip";
import { StationMark } from "~/components/home/HomeDepartures";
import { useHydrated } from "~/hooks/useHydrated";
import { usePlayerStore } from "~/state/playerStore";
import { useJourneyStore } from "~/state/journeyStore";
import { createQueueSession } from "~/utils/playerQueue";
import {
  clockMinutes,
  countryCount,
  genreCoverSrc,
  leadingHour,
  SKY_BANDS,
  skyX,
  skyY,
  spreadLights,
} from "./genrePage";

const AXIS = ["00", "06", "12", "18"];

/** A minute clock, so the lights move along the sky while the page is open. */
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

function stationName(station: Station): string {
  return tidyStationName(station.name ?? "") || station.name || "";
}

/**
 * The genre page, "Sky": every live station of one sound is a light, placed
 * across the sky at its own local hour. The hour labels on the sky filter it
 * and the list. Subgenres filter both as well. Clock-based
 * parts appear once the page knows the visitor's time.
 */
export function GenreSky() {
  const data = useLoaderData<typeof loader>();
  const { genre, stations: raw, subgenres, others } = data;
  const stations = raw as unknown as Station[];
  return (
    <GenreSkyView
      key={genre.slug}
      title={genre.name}
      family={genre.family}
      coverSrc={genreCoverSrc(genre.slug)}
      stations={stations}
      subgenres={subgenres}
      hasOthers={others.length > 0}
      switcherNode={
        others.length > 0 ? (
          <HomeGenreStrip genres={others} title={VOICE.genrePageOthers} switcher />
        ) : null
      }
    />
  );
}

export function GenreSkyView({
  title: baseTitle,
  family,
  coverSrc,
  stations,
  subgenres,
  hasOthers,
  switcherNode,
}: {
  title: string;
  family: string;
  coverSrc?: string;
  stations: Station[];
  subgenres: Array<{ name: string; stationIds: string[] }>;
  hasOthers: boolean;
  switcherNode: ReactNode;
}) {
  const hydrated = useHydrated();
  const now = useMinute(hydrated);
  const [hour, setHour] = useState<SolarHour | null>(null);
  const [subgenre, setSubgenre] = useState<string | null>(null);
  const selected = subgenres.find((item) => item.name === subgenre);
  const filtered = useMemo(() => {
    if (!selected) return stations;
    const ids = new Set(selected.stationIds);
    return stations.filter((station) => ids.has(station.uuid));
  }, [selected, stations]);
  const title = selected?.name ?? baseTitle;

  const selectSubgenre = (name: string | null) => {
    setSubgenre(name);
    setHour(null);
  };

  const startStation = usePlayerStore((s) => s.startStation);
  const nowPlaying = usePlayerStore((s) => s.nowPlaying);
  const isPlaying = usePlayerStore((s) => s.isPlaying);
  const recordPlayed = useJourneyStore((s) => s.recordPlayed);

  const rows = useMemo(() => (hydrated ? homeDepartures(filtered, now) : []), [hydrated, filtered, now]);
  const counts = useMemo(() => (hydrated ? hourCounts(filtered, now) : null), [hydrated, filtered, now]);
  const countries = filtered.map((s) => s.country ?? "");
  const lead = counts ? leadingHour(counts) : null;

  const matches = (row: HomeDeparture) => !hour || row.solar === hour;
  const listed = rows
    .filter(matches)
    .sort((a, b) => (clockMinutes(a.clock) ?? 9999) - (clockMinutes(b.clock) ?? 9999));

  const play = (pick: Station, pool: Station[]) => {
    startStation(pick, {
      autoPlay: true,
      queueSession: createQueueSession({
        sourceType: "direct",
        sourceLabel: hour ? `${title} · ${hour}` : title,
        stations: [pick, ...pool.filter((s) => s.uuid !== pick.uuid)],
      }),
    });
    recordPlayed(pick.uuid);
  };
  const pool = hydrated ? listed.map((row) => row.station) : filtered;
  const playFirst = () => pool[0] && play(pool[0], pool);
  const surprise = () => {
    if (pool.length === 0) return;
    play(pool[Math.floor(Math.random() * pool.length)]!, pool);
  };

  const placedLights = useMemo(() => {
    const spotted = rows.flatMap((row) => {
      if (row.station.latitude == null || row.station.longitude == null) return [];
      const x = skyX(row.clock);
      return x === null ? [] : [{ row, x, y: skyY(row.station.uuid) }];
    });
    const spots = spreadLights(spotted);
    return spotted.map((r, i) => ({ row: r.row, x: spots[i]!.x, y: spots[i]!.y }));
  }, [rows]);

  const playingUuid = hydrated && isPlaying ? nowPlaying?.uuid ?? null : null;

  return (
    <main className="rp-home ew-genre-page" data-family={family} data-others={hasOthers || undefined}>
      <div className="ew-genre-pane-left">
      <div className="ew-genre-masthead">
        <header className="ew-genre-title">
          <div className="ew-genre-head-row">
            {coverSrc ? (
              <img
                className="ew-genre-head-sleeve"
                src={coverSrc}
                alt=""
                width={512}
                height={512}
                decoding="async"
              />
            ) : null}
            <div className="ew-genre-head-text">
              <p className="ew-genre-eyebrow">
                {VOICE.genrePageEyebrow(filtered.length, countryCount(countries))}
                {lead && counts && counts[lead] > 0 ? ` · ${VOICE.genrePageMostly(lead)}` : null}
              </p>
              <h1 className="ew-genre-name" data-long={baseTitle.length > 12 ? "true" : undefined}>
                {baseTitle}
              </h1>
            </div>
          </div>
        </header>
        <section className="ew-genre-sky" aria-label={VOICE.genrePageSkyLabel(title, filtered.length)}>
          <div className="ew-genre-field">
            {SKY_BANDS.map((band, index) => (
              <span
                key={`band-${index}`}
                className="ew-genre-band"
                data-hour={band.hour.toLowerCase()}
                data-empty={counts?.[band.hour] === 0 ? "true" : undefined}
                style={{ left: `${band.from}%`, width: `${band.to - band.from}%` }}
                aria-hidden="true"
              />
            ))}
            {/* Each band's own label is the hour filter: its name, icon and count
                sit at the top of the sky, so the page needs no second set of hour tiles. */}
            <div className="ew-genre-keys" role="group" aria-label={VOICE.genrePageHours}>
              {SKY_BANDS.map((band, index) => {
                // Night wraps the sky's two ends; its count and its name for
                // screen readers sit on the first.
                const first = SKY_BANDS.findIndex((b) => b.hour === band.hour) === index;
                const count = counts?.[band.hour] ?? null;
                return (
                  <button
                    type="button"
                    key={`key-${index}`}
                    className="ew-genre-band-label"
                    data-hour={band.hour.toLowerCase()}
                    data-empty={count === 0 ? "true" : undefined}
                    style={{ left: `${band.from}%`, width: `${band.to - band.from}%` }}
                    aria-pressed={hour === band.hour}
                    disabled={count === 0 || stations.length === 0}
                    aria-hidden={first ? undefined : true}
                    tabIndex={first ? undefined : -1}
                    aria-label={first ? (count === null ? band.hour : VOICE.genrePageHour(band.hour, count)) : undefined}
                    onClick={() => setHour(hour === band.hour ? null : band.hour)}
                  >
                    <HourIcon hour={band.hour} />
                    <span className="ew-genre-band-name">{band.hour}</span>
                    {first && count !== null ? <b>{count}</b> : null}
                  </button>
                );
              })}
            </div>
            <span className="ew-genre-grid" aria-hidden="true" />
            <div className="ew-genre-lights">
              {placedLights.map(({ row, x, y }) => {
                const name = stationName(row.station);
                return (
                  <button
                    type="button"
                    key={row.station.uuid}
                    className="ew-genre-light"
                    data-hour={row.solar?.toLowerCase()}
                    data-dim={matches(row) ? undefined : "true"}
                    aria-pressed={playingUuid === row.station.uuid}
                    aria-label={VOICE.genrePageLight(name, row.clock ?? "", shortCountry(row.station.country ?? ""))}
                    title={VOICE.genrePageLight(name, row.clock ?? "", shortCountry(row.station.country ?? ""))}
                    style={
                      {
                        left: `${x}%`,
                        top: `${y}%`,
                        "--delay": (Math.round(skyY(row.station.uuid) * 7) % 48) / 10,
                      } as CSSProperties
                    }
                    onClick={() => play(row.station, listed.map((r) => r.station))}
                  >
                    <span aria-hidden="true" />
                  </button>
                );
              })}
            </div>
            <div className="ew-genre-axis" aria-hidden="true">
              {AXIS.map((tick) => (
                <span key={tick} style={{ left: `${(Number(tick) / 24) * 100}%` }}>
                  {tick}
                </span>
              ))}
            </div>
          </div>
        </section>
        <div className="ew-genre-deck">
          {stations.length > 0 ? (
            <>
              <button type="button" className="ew-genre-play" disabled={pool.length === 0} onClick={playFirst}>
                <PlayGlyph className="ew-play-glyph" />
                {VOICE.genrePagePlay}
              </button>
              <button type="button" className="ew-genre-surprise" disabled={pool.length === 0} onClick={surprise}>
                {VOICE.genrePageSurprise}
              </button>
            </>
          ) : null}
        </div>
      </div>

      {switcherNode ? <div className="ew-genre-others">{switcherNode}</div> : null}
      </div>

      <div className="ew-genre-pane-right">
      <div className="ew-genre-content" data-others={hasOthers || undefined}>

        {stations.length === 0 ? (
          <div className="ew-genre-head">
            <p className="ew-genre-summary">{VOICE.genrePageQuiet}</p>
          </div>
        ) : null}

        {stations.length > 0 ? (
          <>
            {subgenres.length > 0 ? (
              <section className="ew-genre-inside" aria-label={VOICE.genrePageInside}>
                <h2>{VOICE.genrePageInside}</h2>
                <div className="ew-genre-chips">
                  <button type="button" className="ew-genre-chip" aria-pressed={!selected} onClick={() => selectSubgenre(null)}>
                    {VOICE.genrePageAll}
                    <b>{stations.length}</b>
                  </button>
                  {subgenres.map((item) => (
                    <button
                      type="button"
                      key={item.name}
                      className="ew-genre-chip"
                      aria-pressed={selected?.name === item.name}
                      onClick={() => selectSubgenre(selected?.name === item.name ? null : item.name)}
                    >
                      {item.name}
                      <b>{item.stationIds.length}</b>
                    </button>
                  ))}
                </div>
              </section>
            ) : null}

            <section className="ew-genre-list" aria-label={VOICE.genrePageList}>
              <h2>{selected ? `${selected.name} · ${VOICE.genrePageList}` : VOICE.genrePageList}</h2>
              <ul tabIndex={0} aria-label={VOICE.genrePageList}>
                {(hydrated ? listed : filtered.map((station) => ({ station, clock: null, solar: null }))).map((row) => (
                  <li key={row.station.uuid}>
                    <button
                      type="button"
                      className="ew-genre-row"
                      data-hour={row.solar?.toLowerCase()}
                      aria-pressed={playingUuid === row.station.uuid}
                      onClick={() => play(row.station, pool)}
                    >
                      <span className="ew-genre-row-play" aria-hidden="true">
                        {playingUuid === row.station.uuid ? <LiveLevelBars /> : <PlayGlyph />}
                      </span>
                      <span className="ew-genre-clock">
                        {row.solar ? <HourIcon hour={row.solar} /> : null}
                        {row.clock ?? "··:··"}
                      </span>
                      <StationMark station={row.station} name={stationName(row.station)} />
                      <span className="ew-genre-station">{stationName(row.station)}</span>
                      <span className="ew-genre-country">{shortCountry(row.station.country ?? "")}</span>
                    </button>
                  </li>
                ))}
              </ul>
            </section>
          </>
        ) : null}

      </div>

      <footer className="ew-genre-foot">
        <Link to="/">{VOICE.artistPageBack} →</Link>
      </footer>
      </div>
    </main>
  );
}
