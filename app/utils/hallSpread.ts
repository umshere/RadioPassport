/**
 * The Book Spread: on an unfolded display the Departures Hall opens like a
 * passport, a tuning page on the left and a departures page on the right,
 * each with its own vertical scroll. It turns on when each page gets at least
 * 340px and the screen is at least 480px tall (an unfolded phone in landscape
 * under Safari's bars is about 960×540), on touch screens up to 1399px wide,
 * or when the browser reports two side-by-side display segments. The narrow
 * cover screen, phones on their side and mouse desktops from 1100px keep the
 * one-column Hall.
 *
 * The same query lives in app/styles/14-home.css (a test keeps them equal):
 * CSS lays the spread out from the first paint, and this copy tells the page
 * which element owns the scroll.
 */
export const HALL_SPREAD_QUERY =
  "(min-width: 700px) and (max-width: 1099px) and (min-height: 480px), (min-width: 1100px) and (max-width: 1399px) and (min-height: 480px) and (pointer: coarse), (horizontal-viewport-segments: 2)";

export type HallScrollers = {
  page: HTMLElement | null;
  left: HTMLElement | null;
  right: HTMLElement | null;
};

/** The element that scrolls `node` vertically in the current layout. */
export function hallScrollerFor(node: Element | null, spread: boolean, scrollers: HallScrollers): HTMLElement | null {
  if (!spread) return scrollers.page;
  if (node && scrollers.left?.contains(node)) return scrollers.left;
  return scrollers.right ?? scrollers.page;
}

/**
 * The scrollTop that puts `target` just under `top` (a sticky bar's bottom,
 * or the scroller's own top) inside `scroller`.
 */
export function scrollTopToShow(scroller: HTMLElement, target: HTMLElement, top: number, gap = 8): number {
  return Math.max(0, scroller.scrollTop + target.getBoundingClientRect().top - top - gap);
}

/** Things a reader may be looking at in the Hall's right column, top to bottom. */
export const HALL_ANCHOR_SELECTOR =
  ".ew-home-main > *, .ew-home-dep, .ew-home-board-head";
