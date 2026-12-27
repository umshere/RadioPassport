import { useId, useState } from "react";
import { Link } from "@remix-run/react";
import type { HomeLocalSound } from "~/data/regionalTraditions";
import { localSoundCoverSrc, localSoundSleeve } from "~/data/localSoundCovers";
import { sleeveTicks } from "~/components/genre/genrePage";
import { VOICE } from "~/components/keeper/keeperVoice";

/**
 * Live-backed regional traditions right on Home (under "By sound"), and as
 * the collapsible "Other local sounds" switcher on each `/sound/$id` page.
 * Each sleeve links to its dedicated page with exact-tag stations and sky.
 */
export function HomeLocalSounds({
  sounds,
  title = VOICE.homeLocalSoundsTitle,
  switcher = false,
}: {
  sounds: readonly HomeLocalSound[];
  title?: string;
  switcher?: boolean;
}) {
  const listId = useId();
  const [expanded, setExpanded] = useState(false);
  if (sounds.length === 0) return null;
  return (
    <nav className="ew-home-locals" aria-label={title} data-switcher={switcher || undefined}>
      {switcher ? (
        <div className="ew-genre-switch-head">
          <h2 className="ew-genres-title">{title}</h2>
          {sounds.length > 2 ? (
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
          <Link to="/atlas" prefetch="intent" className="ew-strip-more">
            {VOICE.homeLocalSoundsMore}
          </Link>
        </div>
      )}
      <ul id={listId} className="ew-home-locals-row" data-expanded={switcher ? expanded : undefined}>
        {sounds.map((sound) => (
          <li key={sound.id}>
            <Link
              to={`/sound/${sound.id}`}
              prefetch="intent"
              className="ew-sleeve ew-local-sleeve"
              aria-label={VOICE.homeLocalSoundTile(sound.label, sound.country)}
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
            </Link>
          </li>
        ))}
      </ul>
    </nav>
  );
}
