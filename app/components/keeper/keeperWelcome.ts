/**
 * The Keeper's hello on the home. He says it when somebody lands, not on every
 * return to the page: once, then again only after a real gap. Two figures can
 * say it (the one in the sky, the roaming one on wide screens); only one is on
 * screen, so each takes the same answer once per page load.
 */
export const WELCOME_KEY = "elsewhere.keeper.welcomedAt";
export const WELCOME_GAP_MS = 6 * 60 * 60 * 1000;

export type KeeperWelcome = "first" | "back";
export type WelcomeFigure = "sky" | "roam";

/** Null: he said hello recently enough. */
export function welcomeDue(stored: string | null, now: number): KeeperWelcome | null {
  const at = stored === null ? Number.NaN : Number(stored);
  if (!Number.isFinite(at) || at <= 0) return "first";
  return Math.abs(now - at) >= WELCOME_GAP_MS ? "back" : null;
}

let thisLoad: KeeperWelcome | null | undefined;
const taken = new Map<WelcomeFigure, number>();
/** A remount this soon (the page settling after load) still gets the hello. */
const SETTLE_MS = 5000;

/** Browser only. The hello this figure owes, handed over once. */
export function takeKeeperWelcome(figure: WelcomeFigure): KeeperWelcome | null {
  if (thisLoad === undefined) {
    try {
      const now = Date.now();
      thisLoad = welcomeDue(window.localStorage.getItem(WELCOME_KEY), now);
      if (thisLoad) window.localStorage.setItem(WELCOME_KEY, String(now));
    } catch {
      // Blocked storage: he says hello once per page load.
      thisLoad ??= "first";
    }
  }
  const first = taken.get(figure);
  if (first === undefined) taken.set(figure, Date.now());
  else if (Date.now() - first > SETTLE_MS) return null;
  return thisLoad;
}

/* ---- His stroll along the horizon of the sky. ---- */

/** Less room than this and a walk reads as a twitch: he stays put. */
const STROLL_MIN_PX = 60;
const STROLL_MAX_PX = 420;

/** How far he can walk left of his spot, inside the ground he stands on. */
export function strollDistance(groundWidth: number, figureWidth: number): number {
  const room = Math.min(STROLL_MAX_PX, Math.floor(groundWidth - figureWidth));
  return room >= STROLL_MIN_PX ? room : 0;
}

/** One way, at a steady pace. */
export function strollMs(distance: number): number {
  return Math.round(Math.min(2200, Math.max(900, distance * 5)));
}
