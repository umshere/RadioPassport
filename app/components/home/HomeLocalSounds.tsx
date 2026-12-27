import { Link } from "@remix-run/react";
import type { HomeLocalSound } from "~/data/regionalTraditions";
import { VOICE } from "~/components/keeper/keeperVoice";

/**
 * Live-backed regional traditions right on Home (under "By sound"), so
 * listeners can jump straight into City Pop, Fado, Kuthu, Amapiano, Dangdut,
 * Bossa Nova, or Ghazal without digging into Atlas. Only traditions with live
 * stations right now are shown.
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
              className="ew-home-local-card"
              aria-label={VOICE.homeLocalSoundTile(sound.label, sound.country, sound.count)}
              onClick={() => onSelect(sound.label)}
            >
              <span className="ew-home-local-place">
                <i aria-hidden="true" />
                {sound.country}
              </span>
              <span className="ew-home-local-name">{sound.label}</span>
              <span className="ew-home-local-meta">
                {VOICE.homeGenreCount(sound.count)} <span aria-hidden="true">→</span>
              </span>
            </button>
          </li>
        ))}
      </ul>
    </section>
  );
}
