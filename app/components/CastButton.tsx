import { useCastStore } from "~/state/castStore";

/**
 * The speaker button in the dock. It shows only when this browser can cast
 * and a Google speaker or Chromecast is on the network; tapping it opens
 * Chrome's own speaker picker (and, while connected, its Stop casting sheet).
 */
export function CastButton() {
  const status = useCastStore((state) => state.status);
  const device = useCastStore((state) => state.device);
  const requestSession = useCastStore((state) => state.requestSession);

  if (status === "off" || !requestSession) return null;

  const on = status === "connected";
  const label = on
    ? `Playing on ${device ?? "a speaker"}. Change or stop`
    : status === "connecting"
      ? "Connecting to the speaker"
      : "Play on a speaker";

  return (
    <button
      type="button"
      className={`rp-dock-cast${on ? " is-on" : ""}${status === "connecting" ? " is-connecting" : ""}`}
      onClick={requestSession}
      aria-label={label}
      aria-pressed={on}
      title={label}
    >
      <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.5" strokeLinecap="round" aria-hidden="true">
        <path d="M3 8V6.5A1.5 1.5 0 0 1 4.5 5h15A1.5 1.5 0 0 1 21 6.5v11a1.5 1.5 0 0 1-1.5 1.5H14" />
        <path d="M3 11.5a7.5 7.5 0 0 1 7.5 7.5" />
        <path d="M3 15a4 4 0 0 1 4 4" />
        <circle cx="3.6" cy="18.4" r="0.9" fill="currentColor" stroke="none" />
        {on ? <path d="M6.5 8h11v8h-3.2" strokeWidth="1.2" /> : null}
      </svg>
    </button>
  );
}
