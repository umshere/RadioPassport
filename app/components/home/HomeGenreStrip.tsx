import { useId, useState } from "react";
import { Link } from "@remix-run/react";
import { VOICE } from "~/components/keeper/keeperVoice";
import { SoundIcon } from "~/components/genre/SoundIcon";
import { genrePath, genreSleeve, sleeveTicks, type GenreTile } from "~/components/genre/genrePage";

/**
 * The sounds live right now, as one sideways shelf of sleeves under the
 * artists. Every sound has a face: a cover drawn for that sound, with one
 * tick on its edge per station live now. Each sleeve opens that sound's sky.
 * Only sounds with a station live are shown, the busiest first.
 */
export function HomeGenreStrip({
  genres,
  title = VOICE.homeGenresTitle,
  switcher = false,
}: {
  genres: readonly GenreTile[];
  /** The shelf's heading: "By sound" on home, "Other skies" on a sound's own page. */
  title?: string;
  switcher?: boolean;
}) {
  const listId = useId();
  const [expanded, setExpanded] = useState(false);
  if (genres.length === 0) return null;
  return (
    <nav className="ew-genres" aria-label={title} data-switcher={switcher || undefined}>
      {switcher ? (
        <div className="ew-genre-switch-head">
          <h2 className="ew-genres-title">{title}</h2>
          {genres.length > 2 ? (
            <button
              type="button"
              className="ew-genre-switch-toggle"
              aria-expanded={expanded}
              aria-controls={listId}
              onClick={() => setExpanded(!expanded)}
            >
              {expanded ? VOICE.genrePageFewer : VOICE.genrePageMore}
              <span aria-hidden="true">{expanded ? "−" : "+"}</span>
            </button>
          ) : null}
        </div>
      ) : (
        <div className="ew-strip-head">
          <h2 className="ew-genres-title">{title}</h2>
          <Link to="/genres" prefetch="intent" className="ew-strip-more">
            More →
          </Link>
        </div>
      )}
      <ul id={listId} className="ew-genres-row" data-expanded={switcher ? expanded : undefined}>
        {genres.map((genre) => (
          <li key={genre.slug}>
            <Link
              to={genrePath(genre.slug)}
              prefetch="intent"
              className="ew-sleeve"
              aria-label={VOICE.homeGenreTile(genre.name, genre.count)}
            >
              <span className="ew-sleeve-cover" data-sleeve={genreSleeve(genre.slug)} aria-hidden="true">
                <span className="ew-sleeve-art" />
                <span className="ew-sleeve-icon"><SoundIcon slug={genre.slug} /></span>
                <span className="ew-sleeve-ticks" style={{ ["--ticks" as string]: sleeveTicks(genre.count) }} />
              </span>
              <span className="ew-sleeve-name">{genre.name}</span>
              <span className="ew-sleeve-count">{VOICE.homeGenreCount(genre.count)}</span>
            </Link>
          </li>
        ))}
      </ul>
    </nav>
  );
}
