import { useState } from "react";
import { Link } from "@remix-run/react";
import { Eyebrow } from "~/components/ui/Eyebrow";
import { useSwipeDismiss } from "~/hooks/useSwipeDismiss";
import { useSecretTrail } from "~/state/secretTrail";

export function TrailWhisper({ onOpenBook }: { onOpenBook: () => void }) {
  const stage = useSecretTrail((state) => state.stage);
  const [dismissed, setDismissed] = useState<string | null>(null);
  const active = stage === "passport" || stage === "room";
  const dismiss = () => setDismissed(stage);
  const swipe = useSwipeDismiss({ onDismiss: dismiss, disabled: !active || dismissed === stage });

  if (!active || dismissed === stage) return null;

  return (
    <aside className="ew-trail-whisper ew-swipe-card" aria-live="polite" {...swipe.props}>
      <i className="ew-trail-whisper-mark" aria-hidden="true" />
      <div>
        <Eyebrow tone="foil">The misplaced hour</Eyebrow>
        <p>
          {stage === "passport"
            ? "The map kept the hour. Your book keeps the stay."
            : "The mark found its door. Your radio can come with you."}
        </p>
      </div>
      {stage === "passport" ? (
        <button type="button" data-no-swipe="true" onClick={onOpenBook}>
          Open Passport →
        </button>
      ) : (
        <Link to="/secret-room" prefetch="intent" viewTransition data-no-swipe="true">
          Follow it →
        </Link>
      )}
      <button
        type="button"
        className="ew-trail-whisper-close"
        aria-label="Dismiss"
        data-no-swipe="true"
        onClick={dismiss}
      >
        ×
      </button>
    </aside>
  );
}
