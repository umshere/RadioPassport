import { HourRail } from "~/components/radio-passport/HourRail";
import { SiteSeekRail } from "~/components/radio-passport/SiteSeek";
import { Button } from "~/components/ui/Button";
import { VOICE } from "~/components/keeper/keeperVoice";
import { keeperAnchor } from "~/components/keeper/keeperRoamModel";
import type { SolarHour } from "~/utils/localTime";

/**
 * The gates: where you ask to go. The intent field (a real child of its rail,
 * never a portal: Safari drops portaled forms out of sticky boxes) and the four
 * hour gates. Places are the Atlas tab's job, so no second door here. Square, full width, 48px, always on; it
 * sticks under the header while the board scrolls beneath it.
 */
export function HomeGates({
  hour,
  onHourTap,
  results,
}: {
  hour: SolarHour | null;
  onHourTap: (item: SolarHour) => void;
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
    </section>
  );
}
