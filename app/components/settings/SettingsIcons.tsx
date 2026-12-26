type IconProps = { size?: number; className?: string };

export function SettingsDialGlyph({ size = 18, className }: IconProps) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.5"
      strokeLinecap="square"
      strokeLinejoin="miter"
      aria-hidden="true"
      className={className}
    >
      <path d="M4 7h10M18 7h2M4 12h4M12 12h8M4 17h12M20 17h0" />
      <rect x="14" y="5" width="4" height="4" />
      <rect x="8" y="10" width="4" height="4" />
      <rect x="16" y="15" width="4" height="4" />
    </svg>
  );
}

export function SunGlyph({ size = 15, className }: IconProps) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.5"
      strokeLinecap="square"
      strokeLinejoin="miter"
      aria-hidden="true"
      className={className}
    >
      <circle cx="12" cy="12" r="4" />
      <path d="M12 2.5v2.4M12 19.1v2.4M2.5 12h2.4M19.1 12h2.4M5.4 5.4l1.7 1.7M16.9 16.9l1.7 1.7M18.6 5.4l-1.7 1.7M7.1 16.9l-1.7 1.7" />
    </svg>
  );
}

export function MoonGlyph({ size = 15, className }: IconProps) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.5"
      strokeLinecap="square"
      strokeLinejoin="miter"
      aria-hidden="true"
      className={className}
    >
      <path d="M20.5 13.2A8.6 8.6 0 1 1 10.8 3.5a6.8 6.8 0 0 0 9.7 9.7Z" />
    </svg>
  );
}

export function KeeperQuietGlyph({
  hushed,
  size = 16,
  className,
}: IconProps & { hushed: boolean }) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.5"
      strokeLinecap="square"
      strokeLinejoin="miter"
      aria-hidden="true"
      data-hushed={hushed || undefined}
      className={className ? `ew-keeper-quiet-svg ${className}` : "ew-keeper-quiet-svg"}
    >
      <path d="M4 13v-1a8 8 0 0 1 16 0v1" />
      <rect x="3" y="13" width="3.5" height="6" />
      <rect x="17.5" y="13" width="3.5" height="6" />
      {hushed ? (
        <path className="ew-icon-slash" d="M4 20 20 4" />
      ) : (
        <path className="ew-icon-wave" d="M9.5 16.5c1.5-1 3.5-1 5 0M10.8 19c.7-.4 1.7-.4 2.4 0" />
      )}
    </svg>
  );
}

export function MotionGlyph({ reduced, size = 16, className }: IconProps & { reduced: boolean }) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.5"
      strokeLinecap="square"
      strokeLinejoin="miter"
      aria-hidden="true"
      data-reduced={reduced || undefined}
      className={className}
    >
      <rect x="9.5" y="9.5" width="5" height="5" />
      {reduced ? (
        <path d="M3.5 12h4M16.5 12h4M6 6h12M6 18h12" />
      ) : (
        <>
          <circle cx="12" cy="12" r="8.5" strokeDasharray="4 3" />
          <path d="M12 1.8v2.2M22.2 12H20" />
        </>
      )}
    </svg>
  );
}

export function SleepClockGlyph({ active, size = 14, className }: IconProps & { active: boolean }) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.5"
      strokeLinecap="square"
      strokeLinejoin="miter"
      aria-hidden="true"
      data-active={active || undefined}
      className={className}
    >
      <circle cx="12" cy="12" r="8.5" />
      <path d="M12 7v5l3.5 2.5" />
      {active ? <path d="M8 2.5h8" /> : null}
    </svg>
  );
}

export function ManualBookGlyph({ size = 16, className }: IconProps) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.5"
      strokeLinecap="square"
      strokeLinejoin="miter"
      aria-hidden="true"
      className={className}
    >
      <path d="M4 5.5h7v13H4zM13 5.5h7v13h-7z" />
      <path d="M11 7h2M11 17h2M6.5 9.5h2M15.5 9.5h2M6.5 13h2M15.5 13h2" />
    </svg>
  );
}

export function TicketStubGlyph({ size = 16, className }: IconProps) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.5"
      strokeLinecap="square"
      strokeLinejoin="miter"
      aria-hidden="true"
      className={className}
    >
      <path d="M3 7h18v3.2a2 2 0 0 0 0 3.6V17H3v-3.2a2 2 0 0 0 0-3.6Z" />
      <path d="M14.5 7v2M14.5 11v2M14.5 15v2" />
    </svg>
  );
}

export function CompassRouteGlyph({ size = 16, className }: IconProps) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.5"
      strokeLinecap="square"
      strokeLinejoin="miter"
      aria-hidden="true"
      className={className}
    >
      <rect x="4" y="4" width="16" height="16" />
      <path d="m9.5 14.5 1.8-5.2 5.2-1.8-1.8 5.2Z" />
    </svg>
  );
}

export function AndroidPhoneGlyph({ size = 16, className }: IconProps) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.5"
      strokeLinecap="square"
      strokeLinejoin="miter"
      aria-hidden="true"
      className={className}
    >
      <rect x="6.5" y="2.5" width="11" height="19" />
      <path d="M10.5 18.5h3M9 6h6" />
    </svg>
  );
}

export function GooglePlayGlyph({ size = 16, className }: IconProps) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.5"
      strokeLinecap="square"
      strokeLinejoin="miter"
      aria-hidden="true"
      className={className}
    >
      <path d="M5 3.5v17l14.5-8.5L5 3.5Z" />
      <path d="M5.5 4.2 14.2 12l-8.7 7.8M14.2 12l5.3 0" />
    </svg>
  );
}
