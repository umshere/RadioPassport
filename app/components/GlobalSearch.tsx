import { useCallback, useEffect, useId, useMemo, useRef, useState } from "react";
import { createPortal } from "react-dom";
import { Link, useLocation, useNavigate } from "@remix-run/react";
import { artistPath } from "~/components/artist/artistPage";
import { genrePath } from "~/components/genre/genrePage";
import { StationMark } from "~/components/home/HomeDepartures";
import { PlayGlyph } from "~/components/PlayGlyph";
import { shortCountry, stationLocation } from "~/components/radio-passport/StationRow";
import { tidyStationName } from "~/components/keeper/keeperFacts";
import { useHydrated } from "~/hooks/useHydrated";
import { useJourneyStore } from "~/state/journeyStore";
import { usePlayerStore } from "~/state/playerStore";
import type { Station } from "~/types/radio";
import {
  matchArtists,
  matchGenres,
  matchStations,
  QUICK_SOUNDS,
} from "~/utils/globalSearch";
import { createQueueSession } from "~/utils/playerQueue";

let cachedStations: Station[] | null = null;
let inflightCatalog: Promise<Station[]> | null = null;

async function loadCatalogStations(): Promise<Station[]> {
  if (cachedStations) return cachedStations;
  if (!inflightCatalog) {
    inflightCatalog = fetch("/api/radio-catalog")
      .then(async (res) => {
        if (!res.ok) throw new Error("catalog_unavailable");
        const data = (await res.json()) as { stations?: Station[] } | Station[];
        const list = Array.isArray(data) ? data : data.stations ?? [];
        cachedStations = list;
        return list;
      })
      .finally(() => {
        inflightCatalog = null;
      });
  }
  return inflightCatalog;
}

/**
 * Header search trigger that opens a full-screen search overlay on every page.
 * Lazy-loads the station catalog on first open and never interrupts live audio.
 */
export function GlobalSearch() {
  const hydrated = useHydrated();
  const location = useLocation();
  const navigate = useNavigate();
  const titleId = useId();
  const triggerRef = useRef<HTMLButtonElement | null>(null);
  const inputRef = useRef<HTMLInputElement | null>(null);

  const [open, setOpen] = useState(false);
  const [query, setQuery] = useState("");
  const [stations, setStations] = useState<Station[]>(() => cachedStations ?? []);
  const [loading, setLoading] = useState(false);
  const [catalogError, setCatalogError] = useState(false);

  const startStation = usePlayerStore((state) => state.startStation);
  const nowPlaying = usePlayerStore((state) => state.nowPlaying);
  const isPlaying = usePlayerStore((state) => state.isPlaying);
  const recordPlayed = useJourneyStore((state) => state.recordPlayed);

  const close = useCallback(() => {
    setOpen(false);
    window.requestAnimationFrame(() => {
      triggerRef.current?.focus({ preventScroll: true });
    });
  }, []);

  // Close cleanly when navigating to another page (e.g. a genre sky or artist page).
  useEffect(() => {
    setOpen(false);
  }, [location.pathname]);

  // Load catalog on first open, focus input, lock body scroll, and handle Escape.
  useEffect(() => {
    if (!open) return;

    const prevOverflow = document.body.style.overflow;
    document.body.style.overflow = "hidden";
    window.requestAnimationFrame(() => {
      inputRef.current?.focus({ preventScroll: true });
    });

    const onKey = (event: KeyboardEvent) => {
      if (event.key === "Escape") {
        event.preventDefault();
        close();
      }
    };
    window.addEventListener("keydown", onKey);

    let alive = true;
    if (!cachedStations) {
      setLoading(true);
      setCatalogError(false);
      void loadCatalogStations()
        .then((list) => {
          if (!alive) return;
          setStations(list);
          setLoading(false);
        })
        .catch(() => {
          if (!alive) return;
          setCatalogError(true);
          setLoading(false);
        });
    } else if (stations.length === 0) {
      setStations(cachedStations);
    }

    return () => {
      alive = false;
      document.body.style.overflow = prevOverflow;
      window.removeEventListener("keydown", onKey);
    };
  }, [open, close, stations.length]);

  const trimmed = query.trim();
  const genres = useMemo(() => matchGenres(trimmed), [trimmed]);
  const artists = useMemo(() => matchArtists(trimmed), [trimmed]);
  const stationHits = useMemo(
    () => matchStations(trimmed, stations),
    [trimmed, stations]
  );

  const playStation = useCallback(
    (station: Station, pool: readonly Station[]) => {
      startStation(station, {
        autoPlay: true,
        queueSession: createQueueSession({
          sourceType: "direct",
          sourceLabel: trimmed || station.name,
          stations: [station, ...pool.filter((item) => item.uuid !== station.uuid)],
        }),
      });
      recordPlayed(station.uuid);
      close();
    },
    [startStation, recordPlayed, trimmed, close]
  );

  const onSubmit = (event: React.FormEvent) => {
    event.preventDefault();
    if (!trimmed) return;
    if (stationHits[0]) {
      playStation(stationHits[0], stationHits);
      return;
    }
    if (genres[0]) {
      setOpen(false);
      navigate(genrePath(genres[0].slug));
      return;
    }
    if (artists[0]) {
      setOpen(false);
      navigate(artistPath(artists[0].id));
    }
  };

  const hasResults = genres.length > 0 || artists.length > 0 || stationHits.length > 0;
  const playingUuid = hydrated && isPlaying ? nowPlaying?.uuid ?? null : null;

  return (
    <>
      <button
        ref={triggerRef}
        type="button"
        className="ew-site-search"
        onClick={() => setOpen(true)}
        aria-label="Search stations, cities, sounds, and artists"
        aria-expanded={open}
        aria-haspopup="dialog"
        title="Search"
      >
        <svg
          width="16"
          height="16"
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          strokeWidth="1.6"
          strokeLinecap="round"
          strokeLinejoin="round"
          aria-hidden="true"
        >
          <circle cx="11" cy="11" r="7" />
          <path d="m20 20-3.8-3.8" />
        </svg>
        <span className="ew-site-search-label">Search</span>
      </button>

      {hydrated && open
        ? createPortal(
            <div
              className="ew-search-overlay"
              role="dialog"
              aria-modal="true"
              aria-labelledby={titleId}
            >
              <span id={titleId} className="sr-only">
                Search Elsewhere
              </span>
              <form className="ew-search-bar" onSubmit={onSubmit}>
                <span className="ew-search-icon" aria-hidden="true">
                  <svg
                    width="18"
                    height="18"
                    viewBox="0 0 24 24"
                    fill="none"
                    stroke="currentColor"
                    strokeWidth="1.6"
                    strokeLinecap="round"
                    strokeLinejoin="round"
                  >
                    <circle cx="11" cy="11" r="7" />
                    <path d="m20 20-3.8-3.8" />
                  </svg>
                </span>
                <input
                  ref={inputRef}
                  type="search"
                  className="ew-search-input"
                  value={query}
                  onChange={(event) => setQuery(event.target.value)}
                  placeholder="City, sound, artist, or station"
                  aria-label="Search stations, cities, sounds, and artists"
                  autoComplete="off"
                  autoCorrect="off"
                  spellCheck={false}
                />
                {query ? (
                  <button
                    type="button"
                    className="ew-search-clear"
                    onClick={() => {
                      setQuery("");
                      inputRef.current?.focus();
                    }}
                    aria-label="Clear search"
                  >
                    ×
                  </button>
                ) : null}
                <button
                  type="button"
                  className="ew-search-close"
                  onClick={close}
                  aria-label="Close search"
                >
                  Close
                </button>
              </form>

              <div className="ew-search-body">
                {!trimmed ? (
                  <>
                    <section className="ew-search-group" aria-label="Sounds">
                      <div className="ew-strip-head">
                        <h2>Sounds</h2>
                        <Link to="/genres" className="ew-strip-more" onClick={() => setOpen(false)}>
                          All sounds →
                        </Link>
                      </div>
                      <div className="ew-search-chips">
                        {QUICK_SOUNDS.map((genre) => (
                          <Link
                            key={genre.slug}
                            to={genrePath(genre.slug)}
                            className="ew-search-chip"
                            onClick={() => setOpen(false)}
                          >
                            {genre.name}
                          </Link>
                        ))}
                      </div>
                    </section>
                    <section className="ew-search-group" aria-label="Browse">
                      <div className="ew-strip-head">
                        <h2>Directories</h2>
                      </div>
                      <div className="ew-search-chips">
                        <Link to="/artists" className="ew-search-chip" onClick={() => setOpen(false)}>
                          All artists →
                        </Link>
                        <Link to="/genres" className="ew-search-chip" onClick={() => setOpen(false)}>
                          All sounds →
                        </Link>
                      </div>
                    </section>
                  </>
                ) : (
                  <>
                    {genres.length > 0 ? (
                      <section className="ew-search-group" aria-label="Sounds">
                        <h2>Sounds</h2>
                        <div className="ew-search-chips">
                          {genres.map((genre) => (
                            <Link
                              key={genre.slug}
                              to={genrePath(genre.slug)}
                              className="ew-search-chip"
                              onClick={() => setOpen(false)}
                            >
                              {genre.name}
                            </Link>
                          ))}
                        </div>
                      </section>
                    ) : null}

                    {artists.length > 0 ? (
                      <section className="ew-search-group" aria-label="Artists">
                        <h2>Artists</h2>
                        <div className="ew-search-chips">
                          {artists.map((artist) => (
                            <Link
                              key={artist.id}
                              to={artistPath(artist.id)}
                              className="ew-search-chip"
                              onClick={() => setOpen(false)}
                            >
                              {artist.label}
                            </Link>
                          ))}
                        </div>
                      </section>
                    ) : null}

                    {stationHits.length > 0 ? (
                      <section className="ew-search-group" aria-label="Stations">
                        <h2>Stations</h2>
                        <ul className="ew-search-list">
                          {stationHits.map((station) => {
                            const name =
                              tidyStationName(station.name ?? "") || station.name || "";
                            const place =
                              stationLocation(station) || shortCountry(station.country ?? "");
                            return (
                              <li key={station.uuid}>
                                <button
                                  type="button"
                                  className="ew-search-row"
                                  aria-pressed={playingUuid === station.uuid}
                                  onClick={() => playStation(station, stationHits)}
                                >
                                  <span className="ew-search-play" aria-hidden="true">
                                    <PlayGlyph paused={playingUuid === station.uuid} />
                                  </span>
                                  <StationMark station={station} name={name} />
                                  <span className="ew-search-station">{name}</span>
                                  <span className="ew-search-place">{place}</span>
                                </button>
                              </li>
                            );
                          })}
                        </ul>
                      </section>
                    ) : null}

                    {loading ? (
                      <p className="ew-search-note">Loading live stations…</p>
                    ) : catalogError && stationHits.length === 0 ? (
                      <p className="ew-search-note">
                        Station directory is quiet right now. Sounds and artists still open above.
                      </p>
                    ) : !hasResults ? (
                      <p className="ew-search-note">
                        Nothing matched “{trimmed}”. Try a city, country, or sound.
                      </p>
                    ) : null}
                  </>
                )}
              </div>
            </div>,
            document.body
          )
        : null}
    </>
  );
}
