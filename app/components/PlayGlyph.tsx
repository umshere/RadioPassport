/**
 * The play and pause marks, drawn rather than typed. A typed play triangle
 * turns into a colour emoji on iPhones, so every play or pause mark in the app
 * is this small SVG instead. It is sized by the text around it (1em) and
 * takes its colour from it.
 */
export function PlayGlyph({ paused = false, className }: { paused?: boolean; className?: string }) {
  return (
    <svg className={className} viewBox="0 0 16 16" width="1em" height="1em" fill="currentColor" aria-hidden="true" focusable="false">
      {paused ? (
        <>
          <rect x="3.5" y="2.5" width="3" height="11" />
          <rect x="9.5" y="2.5" width="3" height="11" />
        </>
      ) : (
        <path d="M4 2.2v11.6L13.6 8z" />
      )}
    </svg>
  );
}
