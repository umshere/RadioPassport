import { Button } from "~/components/ui/Button";
import { PaperPlaneGlyph, useSendPulse } from "~/components/ui/PaperPlaneGlyph";
import { VOICE } from "~/components/keeper/keeperVoice";
import { shareStation, type ShareableStation } from "./shareStation";

/** "Send a friend a ticket": opens the ticket sheet, where the ticket is seen before it is sent. */
export function ShareButton({
  station,
  clock,
  className,
}: {
  station: ShareableStation;
  clock?: string | null;
  className?: string;
}) {
  const { launched, launchThen } = useSendPulse();
  return (
    <Button
      variant="text"
      className={className ? `${className} ew-send-moment` : "ew-send-moment"}
      data-sent={launched ? "true" : undefined}
      aria-haspopup="dialog"
      onClick={() => {
        launchThen(() => {
          void shareStation(station, clock);
        });
      }}
    >
      <span>{VOICE.share}</span>
      <PaperPlaneGlyph size={15} />
    </Button>
  );
}
