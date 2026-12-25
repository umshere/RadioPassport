/** Heart glyph with a brass-and-lacquer burst reticle when newly kept. */
export function LikeBurstGlyph({
  on,
  bursting,
  size = 18,
}: {
  on: boolean;
  bursting: boolean;
  size?: number;
}) {
  return (
    <span
      className="ew-like-wrap"
      data-on={on ? "true" : undefined}
      data-burst={bursting ? "true" : undefined}
      aria-hidden="true"
    >
      <svg
        className="ew-like-burst"
        viewBox="0 0 36 36"
        width={size + 14}
        height={size + 14}
        fill="none"
        aria-hidden="true"
      >
        <circle className="ew-like-burst-ring" cx="18" cy="18" r="13" strokeWidth="1.4" />
        <g className="ew-like-burst-rays" strokeWidth="1.4" strokeLinecap="square">
          <path d="M18 2v4M18 30v4M2 18h4M30 18h4" />
          <path d="M6.7 6.7 9.5 9.5M26.5 26.5l2.8 2.8M29.3 6.7 26.5 9.5M9.5 26.5l-2.8 2.8" />
        </g>
      </svg>
      <svg
        className="ew-like-heart"
        viewBox="0 0 24 24"
        width={size}
        height={size}
        fill={on ? "currentColor" : "none"}
        stroke="currentColor"
        strokeWidth="1.5"
        strokeLinejoin="miter"
        aria-hidden="true"
      >
        <path d="M12 20 4.2 12.2a4.6 4.6 0 0 1 6.5-6.5L12 7l1.3-1.3a4.6 4.6 0 0 1 6.5 6.5z" />
      </svg>
    </span>
  );
}
