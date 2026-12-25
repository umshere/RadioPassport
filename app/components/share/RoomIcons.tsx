/** Handcrafted square-geometry SVG icons for Listen Together & room passes. */

export function SignalTableIcon({
  size = 16,
  live = false,
}: {
  size?: number;
  live?: boolean;
}) {
  return (
    <svg
      className="ew-signal-icon"
      data-live={live ? "true" : undefined}
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.6"
      strokeLinecap="square"
      strokeLinejoin="miter"
      aria-hidden="true"
    >
      <circle cx="12" cy="12" r="2.2" fill="currentColor" stroke="none" />
      {live ? (
        <circle
          className="ew-signal-breath"
          cx="12"
          cy="12"
          r="2.2"
          fill="none"
          stroke="currentColor"
          strokeWidth="1.2"
        />
      ) : null}
      <path d="M8.1 8.1a5.5 5.5 0 0 0 0 7.8M15.9 8.1a5.5 5.5 0 0 1 0 7.8" />
      <path d="M5.2 5.2a9.6 9.6 0 0 0 0 13.6M18.8 5.2a9.6 9.6 0 0 1 0 13.6" />
    </svg>
  );
}

export function InvitePassIcon({ size = 15 }: { size?: number }) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.6"
      strokeLinecap="square"
      strokeLinejoin="miter"
      aria-hidden="true"
    >
      <path d="M12 14V4M7.5 8.5 12 4l4.5 4.5" />
      <path d="M5 13v6h14v-6" />
    </svg>
  );
}

export function QrStampIcon({ size = 15 }: { size?: number }) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.6"
      strokeLinecap="square"
      strokeLinejoin="miter"
      aria-hidden="true"
    >
      <path d="M4 9V4h5M20 9V4h-5M4 15v5h5M20 15v5h-5" />
      <rect x="8.5" y="8.5" width="3" height="3" fill="currentColor" stroke="none" />
      <rect x="13" y="8.5" width="2.5" height="2.5" fill="currentColor" stroke="none" />
      <rect x="8.5" y="13" width="2.5" height="2.5" fill="currentColor" stroke="none" />
      <path d="M13.5 13.5h2v2h-2z" fill="currentColor" stroke="none" />
    </svg>
  );
}

export function StepOutIcon({ size = 15 }: { size?: number }) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.6"
      strokeLinecap="square"
      strokeLinejoin="miter"
      aria-hidden="true"
    >
      <path d="M13 4H5v16h8" />
      <path d="M10 12h10M16.5 8.5 20 12l-3.5 3.5" />
    </svg>
  );
}

export function CloseCrossIcon({ size = 15 }: { size?: number }) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.6"
      strokeLinecap="square"
      aria-hidden="true"
    >
      <path d="M6 6l12 12M18 6 6 18" />
    </svg>
  );
}
