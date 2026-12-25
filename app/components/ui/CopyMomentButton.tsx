import type { ButtonHTMLAttributes, ReactNode } from "react";

export function CopyMomentContent({
  copied,
  label,
  copiedLabel = "Copied",
  icon,
}: {
  copied: boolean;
  label: string;
  copiedLabel?: string;
  icon?: ReactNode;
}) {
  return (
    <>
      <span className="ew-copy-icon" aria-hidden="true">
        <span className="ew-copy-glyph">
          {icon ?? (
            <svg
              width="14"
              height="14"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              strokeWidth="1.6"
              strokeLinecap="square"
              strokeLinejoin="miter"
              aria-hidden="true"
            >
              <rect x="9" y="9" width="10" height="10" />
              <path d="M5 15V5h10" />
            </svg>
          )}
        </span>
        <svg
          className="ew-copy-check"
          width="14"
          height="14"
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          strokeWidth="2"
          strokeLinecap="square"
          strokeLinejoin="miter"
          aria-hidden="true"
        >
          <path d="M4.5 12.5 9.5 17.5 19.5 6.5" pathLength={1} />
        </svg>
      </span>
      <span className="ew-copy-reel">
        <span className="ew-copy-idle">{label}</span>
        <span className="ew-copy-done" aria-hidden={!copied}>
          {copiedLabel}
        </span>
      </span>
    </>
  );
}

export function CopyMomentButton({
  copied,
  label,
  copiedLabel = "Copied",
  icon,
  className = "",
  type = "button",
  ...rest
}: {
  copied: boolean;
  label: string;
  copiedLabel?: string;
  icon?: ReactNode;
} & Omit<ButtonHTMLAttributes<HTMLButtonElement>, "children">) {
  return (
    <button
      type={type}
      className={className ? `${className} ew-copy-btn` : "ew-copy-btn"}
      data-copied={copied ? "true" : undefined}
      {...rest}
    >
      <CopyMomentContent copied={copied} label={label} copiedLabel={copiedLabel} icon={icon} />
    </button>
  );
}
