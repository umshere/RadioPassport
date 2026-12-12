import { KeeperCounter } from "~/components/keeper/KeeperCounter";
import type { KeeperFacts } from "~/components/keeper/keeperFacts";
import { keeperAnchor } from "~/components/keeper/keeperRoamModel";
import { VOICE } from "~/components/keeper/keeperVoice";
import type { KeeperFactEntry } from "~/state/keeperStore";
import { DESK_ANCHORS } from "./deskKeeper";
import type { DeskJourneyAsk } from "./useDeskTicket";

/**
 * Ask the Keeper, on the desk page: the same counter the sheet wears, in the
 * desk card. The desk shows the place, what is on air and the shelf itself,
 * so the counter leaves those moves out here; "Somewhere like this" points at
 * the shelf instead. Keeper quiet is set in Settings.
 */
export function DeskAsk({
  facts,
  askEnabled,
  entries,
  journey,
  children,
}: {
  facts: KeeperFacts;
  askEnabled: boolean;
  entries: KeeperFactEntry[];
  journey?: DeskJourneyAsk;
  children?: React.ReactNode;
}) {
  return (
    <section className="ew-desk-card ew-ask" aria-labelledby="ew-ask-title" {...keeperAnchor(DESK_ANCHORS.ask)}>
      <header className="ew-desk-card-head">
        <h2 id="ew-ask-title" className="ew-desk-card-title">{VOICE.askTitle}</h2>
      </header>
      <KeeperCounter facts={facts} askEnabled={askEnabled} surface="desk" entries={entries} idPrefix="ew-desk-ask" journey={journey} />
      {children}
    </section>
  );
}
