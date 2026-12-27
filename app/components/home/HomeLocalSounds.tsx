import { Link } from "@remix-run/react";
import type { HomeLocalSound } from "~/data/regionalTraditions";
import { localSoundCoverSrc, localSoundSleeve } from "~/data/localSoundCovers";
import { sleeveTicks } from "~/components/genre/genrePage";
import { VOICE } from "~/components/keeper/keeperVoice";

/**
 * Live-backed regional traditions right on Home (under "By sound"), styled as
 * matching square vinyl-sleeve cards with custom cover artwork and live ticks.
 * Only traditions with live stations right now are shown.
 */
export function HomeLocalSounds({
  sounds,
  onSelect,
}: {
  sounds: readonly HomeLocalSound[];
  onSelect: (label: string) => void;
}) {
  if (sounds.length === 0) return null;
  return (
    <section className="ew-home-locals" aria-label={VOICE.homeLocalSoundsTitle}>
      <div className="ew-strip-head">
        <h2 className="ew-genres-title">{VOICE.homeLocalSoundsTitle}</h2>
        <Link to="/atlas" prefetch="intent" className="ew-strip-more">
          {VOICE.homeLocalSoundsMore}
        </Link>
      </div>
      <ul className="ew-home-locals-row">
        {sounds.map((sound) => (
          <li key={sound.id}>
            <button
              type="button"
              className="ew-sleeve ew-local-sleeve"
              aria-label={VOICE.homeLocalSoundTile(sound.label, sound.country, sound.count)}
              onClick={() => onSelect(sound.label)}
            >
              <span className="ew-sleeve-cover" data-sleeve={localSoundSleeve(sound.id)} aria-hidden="true">
                <img
                  className="ew-sleeve-img"
                  src={localSoundCoverSrc(sound.id)}
                  alt=""
                  width={512}
                  height={512}
                  loading="lazy"
                  decoding="async"
                />
                <span className="ew-sleeve-ticks" style={{ ["--ticks" as string]: sleeveTicks(sound.count) }} />
              </span>
              <span className="ew-sleeve-name">{sound.label}</span>
              <span className="ew-local-sleeve-country">{sound.country}</span>
              <span className="ew-sleeve-count">{VOICE.homeGenreCount(sound.count)}</span>
            </button>
          </li>
        ))}
      </ul>
    </section>
  );
}
