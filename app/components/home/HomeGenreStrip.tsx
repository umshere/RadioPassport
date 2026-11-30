import { Link } from "@remix-run/react";
import { VOICE } from "~/components/keeper/keeperVoice";
import { genreArt, genrePath, type GenreTile } from "~/components/genre/genrePage";

/**
 * The sounds live right now, as one sideways row of tickets under the
 * artists, each with its Keeper from the house pixel art: each ticket opens
 * that sound's sky. Only sounds with a station live are shown, the
 * busiest first; the counts come from the same board as the departures.
 */
export function HomeGenreStrip({ genres }: { genres: readonly GenreTile[] }) {
  if (genres.length === 0) return null;
  return (
    <nav className="ew-genres" aria-label={VOICE.homeGenresTitle}>
      <h2 className="ew-genres-title">{VOICE.homeGenresTitle}</h2>
      <ul className="ew-genres-row">
        {genres.map((genre) => (
          <li key={genre.slug}>
            <Link
              to={genrePath(genre.slug)}
              prefetch="intent"
              className="ew-genre-tile"
              aria-label={VOICE.homeGenreTile(genre.name, genre.count)}
            >
              <img className="ew-genre-tile-art" src={genreArt(genre.slug)} alt="" width={44} height={44} loading="lazy" decoding="async" />
              <span className="ew-genre-tile-body">
                <span className="ew-genre-tile-name">{genre.name}</span>
                <span className="ew-genre-tile-count">{VOICE.homeGenreCount(genre.count)}</span>
              </span>
              <span className="ew-genre-tile-stub" aria-hidden="true">
                →
              </span>
            </Link>
          </li>
        ))}
      </ul>
    </nav>
  );
}
