import { HourRail } from "~/components/radio-passport/HourRail";
import { SiteSeekRail } from "~/components/radio-passport/SiteSeek";
import { Button } from "~/components/ui/Button";
import { VOICE } from "~/components/keeper/keeperVoice";
import { keeperAnchor } from "~/components/keeper/keeperRoamModel";
import type { SolarHour } from "~/utils/localTime";
import type { PassportStamp } from "~/state/journeyStore";

/**
 * The gates: where you ask to go. The intent field (a real child of its rail,
 * never a portal: Safari drops portaled forms out of sticky boxes), the four
 * hour gates and the Atlas door. Square, full width, 48px, always on; it
 * sticks under the header while the board scrolls beneath it.
 */
export function HomeGates({
  hour,
  onHourTap,
  onAtlas,
  stamps,
  onPassport,
  results,
}: {
  hour: SolarHour | null;
  onHourTap: (item: SolarHour) => void;
  onAtlas: () => void;
  /** The last few stamps: a quick way into the passport on wider screens. */
  stamps?: PassportStamp[];
  onPassport?: () => void;
  /** While a search has rows: a way to move focus to them, so typing never
      has to leave the field to see its answer. */
  results?: { count: number; onShow: () => void } | null;
}) {
  return (
    <section className="ew-gates" aria-label={VOICE.homeGates}>
      <div className="ew-gates-topline">
        <div className="ew-gates-seek ew-gate-field" {...keeperAnchor("seek")}>
          <SiteSeekRail />
        </div>
        <Button variant="atlas" className="ew-gates-atlas" onClick={onAtlas}>
          {VOICE.homeBrowsePlace}
          <span className="sr-only"> (Atlas)</span>
          <span aria-hidden="true">→</span>
        </Button>
      </div>
      {results && results.count > 0 ? (
        <Button variant="atlas" className="ew-gates-results" onClick={results.onShow}>
          {VOICE.homeShowResults(results.count)} <span aria-hidden="true">→</span>
        </Button>
      ) : null}
      <div className="ew-gates-hours">
        <p className="ew-gates-hint">{VOICE.homeHourHint}</p>
        <HourRail hour={hour} onTap={onHourTap} />
      </div>
      {stamps && onPassport ? (
        <div className="ew-gates-passport">
          <p className="ew-gates-hint">{stamps.length ? VOICE.homeRecent : VOICE.homePassport}</p>
          <p className="ew-gates-passport-count">{VOICE.stampCount(stamps.length)}</p>
          {stamps.length ? (
            <ul className="ew-gates-stamps">
              {stamps.map((stamp) => (
                <li key={stamp.id}>
                  <b>{stamp.city}</b>
                  <span>{stamp.country}</span>
                </li>
              ))}
            </ul>
          ) : (
            <p className="ew-gates-passport-empty">{VOICE.homePassportEmpty}</p>
          )}
          <Button variant="text" className="ew-gates-passport-open" onClick={onPassport}>
            {VOICE.homeRecentOpen} <span aria-hidden="true">→</span>
          </Button>
        </div>
      ) : null}
    </section>
  );
}
