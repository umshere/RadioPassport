export interface DocumentPictureInPictureApi {
  requestWindow: (options?: {
    width?: number;
    height?: number;
    disallowReturnToOpener?: boolean;
  }) => Promise<Window>;
  window?: Window | null;
}

export type WindowWithDocumentPiP = Window & {
  documentPictureInPicture?: DocumentPictureInPictureApi;
};

export const MINI_PLAYER_SIZE = {
  width: 340,
  height: 104,
} as const;

const TOKEN_NAMES = [
  "--ew-ink",
  "--ew-bone",
  "--ew-dust",
  "--ew-foil",
  "--ew-lacquer",
  "--ew-on-lacquer",
  "--ew-rule",
] as const;

/**
 * True only on desktop browsers that expose Document Picture-in-Picture
 * (Chrome, Edge, and future Firefox 151+). Hidden on Safari, older Firefox,
 * and coarse-pointer phones/tablets.
 */
export function canOpenMiniPlayer(
  win: Partial<Pick<WindowWithDocumentPiP, "documentPictureInPicture" | "matchMedia">> | null | undefined =
    typeof window !== "undefined" ? (window as WindowWithDocumentPiP) : undefined
): boolean {
  if (!win) return false;
  if (typeof win.documentPictureInPicture?.requestWindow !== "function") {
    return false;
  }
  if (typeof win.matchMedia === "function" && win.matchMedia("(pointer: coarse)").matches) {
    return false;
  }
  return true;
}

export function miniPlayerTitle(stationName: string | null | undefined): string {
  const clean = stationName?.trim();
  return clean ? `${clean} · Elsewhere` : "Elsewhere";
}

/**
 * Second line in the floating mini player: the live song only when the station
 * sends one; otherwise the station's place. Never invents a track title.
 */
export function miniPlayerSubtitle(
  trackLine: string | null | undefined,
  city: string | null | undefined
): { text: string; isTrack: boolean } | null {
  const track = trackLine?.trim();
  if (track) return { text: track, isTrack: true };
  const place = city?.trim();
  if (place) return { text: place, isTrack: false };
  return null;
}

export function readMiniPlayerTokens(root: Element): Record<string, string> {
  const computed = getComputedStyle(root);
  const tokens: Record<string, string> = {};
  for (const name of TOKEN_NAMES) {
    const value = computed.getPropertyValue(name).trim();
    if (value) tokens[name] = value;
  }
  return tokens;
}

export function buildMiniPlayerStyles(
  tokens: Partial<Record<string, string>>,
  colorScheme: "dark" | "light" = "dark"
): string {
  const vars = [
    `--ew-ink: ${tokens["--ew-ink"] || "rgb(14 11 9)"}`,
    `--ew-bone: ${tokens["--ew-bone"] || "rgb(232 223 208)"}`,
    `--ew-dust: ${tokens["--ew-dust"] || "rgb(176 164 148)"}`,
    `--ew-foil: ${tokens["--ew-foil"] || "rgb(218 190 132)"}`,
    `--ew-lacquer: ${tokens["--ew-lacquer"] || "rgb(176 58 46)"}`,
    `--ew-on-lacquer: ${tokens["--ew-on-lacquer"] || "rgb(245 240 232)"}`,
    `--ew-rule: ${tokens["--ew-rule"] || "rgb(232 223 208 / 0.14)"}`,
  ].join("; ");

  return [
    `:root { ${vars}; color-scheme: ${colorScheme}; }`,
    `* { box-sizing: border-box; }`,
    `html, body { margin: 0; padding: 0; height: 100%; background: var(--ew-ink); color: var(--ew-bone); font-family: system-ui, -apple-system, sans-serif; -webkit-font-smoothing: antialiased; overflow: hidden; }`,
    `.ew-pip { display: flex; align-items: center; gap: 14px; height: 100%; padding: 14px 16px; border-top: 1px solid var(--ew-rule); }`,
    `.ew-pip-meta { min-width: 0; flex: 1; display: flex; flex-direction: column; gap: 4px; }`,
    `.ew-pip-station { margin: 0; font-size: 15px; font-weight: 500; line-height: 1.25; color: var(--ew-bone); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }`,
    `.ew-pip-sub { margin: 0; font-size: 13px; line-height: 1.3; color: var(--ew-dust); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }`,
    `.ew-pip-sub[data-track="true"] { color: var(--ew-foil); }`,
    `.ew-pip-play { display: grid; flex: none; width: 44px; height: 44px; place-items: center; padding: 0; border: 1.5px solid var(--ew-foil); border-radius: 50%; background: var(--ew-lacquer); color: var(--ew-on-lacquer); cursor: pointer; }`,
    `.ew-pip-play:focus-visible { outline: 2px solid var(--ew-foil); outline-offset: 2px; }`,
    `.ew-pip-play:active { transform: scale(0.96); }`,
    `.ew-pip-play svg { width: 15px; height: 15px; }`,
  ].join("\n");
}
