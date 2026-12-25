/** Decorative 4-bar equalizer indicator for live playing rows. */
export function LiveLevelBars({ className }: { className?: string }) {
  return (
    <span className={`ew-level-bars${className ? ` ${className}` : ""}`} aria-hidden="true">
      <i />
      <i />
      <i />
      <i />
    </span>
  );
}
