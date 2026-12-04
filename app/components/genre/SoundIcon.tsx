/**
 * Each sound's instrument, drawn as a single line icon (the Instruments set):
 * a mic for Pop, a sax for Jazz, a banjo for Country. It sits on top of the
 * sound's sleeve cover on the home row, so every sound reads at a glance.
 * Drawn here, not taken from an icon pack, so all fifteen share one hand.
 */
const ICONS: Readonly<Record<string, string>> = {
  pop: "M-6 -20 h12 v14 a6 6 0 0 1 -12 0 Z M-11 -4 a11 11 0 0 0 22 0 M0 7 V16 M-7 16 H7",
  rock: "M-12 2 C-20 4 -20 18 -8 18 C2 18 4 10 0 6 C4 4 6 -2 0 -2 C-4 -2 -6 0 -12 2 Z M-4 6 L16 -16 M13 -19 L19 -13 M-9 9 a2 2 0 1 0 4 0 a2 2 0 1 0 -4 0",
  electronic: "M-17 -10 H17 a3 3 0 0 1 3 3 V7 a3 3 0 0 1 -3 3 H-17 a3 3 0 0 1 -3 -3 V-7 a3 3 0 0 1 3 -3 Z M-10 -10 V10 M0 -10 V10 M10 -10 V10 M-14 -10 V1 M-6 -10 V1 M4 -10 V1 M14 -10 V1",
  jazz: "M6 -20 V6 Q6 18 -4 18 Q-14 18 -14 6 M-19 4 H-9 M6 -20 L11 -22 M4.5 -11 h3 M4.5 -4 h3 M4.5 3 h3",
  "hiphop-rnb": "M-17 -17 H17 a3 3 0 0 1 3 3 V14 a3 3 0 0 1 -3 3 H-17 a3 3 0 0 1 -3 -3 V-14 a3 3 0 0 1 3 -3 Z M-15 0 a11 11 0 1 0 22 0 a11 11 0 1 0 -22 0 M-6 0 a2 2 0 1 0 4 0 a2 2 0 1 0 -4 0 M14 -11 L12 7 L5 10",
  oldies: "M-19 0 a19 19 0 1 0 38 0 a19 19 0 1 0 -38 0 M-12 0 a12 12 0 1 0 24 0 a12 12 0 1 0 -24 0 M-5 0 a5 5 0 1 0 10 0 a5 5 0 1 0 -10 0",
  classical: "M0 -12 C-9 -12 -9 -3 -4 -1 C-11 1 -11 16 0 16 C11 16 11 1 4 -1 C9 -3 9 -12 0 -12 Z M0 -12 V-22 M-17 -16 L17 14 M-4 4 V8 M4 4 V8",
  folk: "M-3 -4 C-9 -4 -10 2 -7 4 C-13 6 -12 18 0 18 C12 18 13 6 7 4 C10 2 9 -4 3 -4 Z M-2 -4 V-20 H2 V-4 M-4 -22 H4 M-3 8 a3 3 0 1 0 6 0 a3 3 0 1 0 -6 0",
  film: "M-18 -4 H18 V18 H-18 Z M-18 -6 L16 -16 L18 -10 L-16 -1 Z M-9 -9 L-6 -3 M0 -11 L3 -5 M9 -14 L12 -8",
  eclectic: "M-8 10 V-12 L12 -17 V5 M-8 -6 L12 -11 M-17 10 a5 4 0 1 0 10 0 a5 4 0 1 0 -10 0 M3 5 a5 4 0 1 0 10 0 a5 4 0 1 0 -10 0",
  country: "M-12 8 a12 12 0 1 0 24 0 a12 12 0 1 0 -24 0 M-8 8 a8 8 0 1 0 16 0 a8 8 0 1 0 -16 0 M-2 -4 V-22 H2 V-4 M-2 -16 H-6 M2 -18 H6",
  metal: "M4 -20 L-10 2 H0 L-4 20 L12 -4 H2 Z",
  latin: "M-14 -8 a7 9 0 1 0 14 0 a7 9 0 1 0 -14 0 M1 -6 a7 9 0 1 0 14 0 a7 9 0 1 0 -14 0 M-6 1 L-3 18 M8 3 L5 18",
  punk: "M-13 15 L13 -11 A4 4 0 0 1 18 -6 L-8 20 M-10 12 L14 -12 M-16 17 a3 3 0 1 0 6 0 a3 3 0 1 0 -6 0",
  trance: "M-20 0 C-14 -16 -8 -16 -2 0 C4 16 10 16 16 0 M-20 -9 C-14 -22 -8 -22 -2 -9 C4 4 10 4 16 -9 M-20 9 C-14 -4 -8 -4 -2 9 C4 22 10 22 16 9",
  christian: "M-17 18 V-2 M-9 18 V-10 M-1 18 V-18 M7 18 V-10 M15 18 V-2 M-20 18 H18 M-19 4 H-15 M-11 -2 H-7 M-3 -8 H1 M5 -2 H9 M13 4 H17",
};

export function soundIconPath(slug: string): string | null {
  return ICONS[slug] ?? null;
}

export function SoundIcon({ slug }: { slug: string }) {
  const d = soundIconPath(slug);
  if (!d) return null;
  return (
    <svg className="ew-sound-icon" viewBox="-24 -24 48 48" aria-hidden="true" focusable="false">
      <path d={d} />
    </svg>
  );
}
