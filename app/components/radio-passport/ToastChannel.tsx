import { useLocation, useNavigate } from "@remix-run/react";
import { Eyebrow } from "~/components/ui/Eyebrow";
import { useSwipeDismiss } from "~/hooks/useSwipeDismiss";
import { usePlayerNoticeStore, type PlayerNotice } from "~/state/playerNoticeStore";
import { homeWithPassportHref, openPassportNow } from "./productFlow";

function ToastCard({
  notice,
  onDismiss,
  onOpenPassport,
}: {
  notice: PlayerNotice;
  onDismiss: () => void;
  onOpenPassport: () => void;
}) {
  const swipe = useSwipeDismiss({ onDismiss });
  const kindClass = notice.kind === "info" ? "" : ` is-${notice.kind}`;
  const body = (
    <>
      {notice.title ? (
        <Eyebrow as="span" tone="foil">{notice.title}</Eyebrow>
      ) : null}
      <strong>{notice.message}</strong>
      {notice.detail ? <small>{notice.detail}</small> : null}
      {notice.footnote ? (
        <em className="rp-toast-line">{notice.footnote}</em>
      ) : null}
    </>
  );

  return (
    <div
      className={`rp-toast ew-swipe-card${kindClass}`}
      role={notice.kind === "error" ? "alert" : "status"}
      aria-live={notice.kind === "error" ? "assertive" : "polite"}
      {...swipe.props}
    >
      {notice.action === "passport" ? (
        <button type="button" className="rp-toast-body is-action" onClick={onOpenPassport}>
          {body}
        </button>
      ) : (
        <div className="rp-toast-body">{body}</div>
      )}
      <button
        type="button"
        className="rp-toast-close"
        aria-label="Dismiss"
        data-no-swipe="true"
        onClick={onDismiss}
      >
        ×
      </button>
    </div>
  );
}

/**
 * The one toast surface. Reads the single-slot player notice channel and
 * files it above the dock: stamp INKEDs with their dispatch headline, and
 * stream warnings/errors from the audio engine. Every notice closes on a
 * quick horizontal swipe or the top-right × button.
 */
export function ToastChannel() {
  const location = useLocation();
  const navigate = useNavigate();
  const notice = usePlayerNoticeStore((state) => state.notice);
  const clearNotice = usePlayerNoticeStore((state) => state.clearNotice);

  if (!notice) return null;

  return (
    <ToastCard
      key={notice.id}
      notice={notice}
      onDismiss={() => clearNotice(notice.id)}
      onOpenPassport={() => {
        clearNotice(notice.id);
        openPassportNow(location.pathname, () => navigate(homeWithPassportHref()));
      }}
    />
  );
}
