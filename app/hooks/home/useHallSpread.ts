import { useCallback, useEffect, useRef, useState, type RefObject } from "react";
import { HALL_ANCHOR_SELECTOR, HALL_SPREAD_QUERY, scrollTopToShow } from "~/utils/hallSpread";

/**
 * Whether the Hall is open as a Book Spread, and the scroll owners that go
 * with it. Folding or unfolding changes layout only: nothing is remounted, so
 * the stream, the search, the chosen hour and any open sheet carry through.
 *
 * Across a fold or an unfold, the row or section the listener was reading in
 * the departures column stays at the top, and the tuning page goes back to
 * where it was the last time the spread was open.
 */
export function useHallSpread({
  page,
  left,
  right,
}: {
  page: RefObject<HTMLElement>;
  left: RefObject<HTMLElement>;
  right: RefObject<HTMLElement>;
}) {
  const [spread, setSpread] = useState(false);
  const spreadRef = useRef(false);
  const anchor = useRef<HTMLElement | null>(null);
  const leftTop = useRef(0);
  const restoring = useRef(false);

  // The reader's anchor: the first thing in the departures column whose
  // bottom is still on screen, under the gates on the cover.
  const remember = useCallback(() => {
    const root = page.current;
    if (!root || restoring.current) return;
    const scroller = spreadRef.current ? right.current : root;
    if (!scroller) return;
    let top = scroller.getBoundingClientRect().top;
    if (!spreadRef.current) {
      const gates = root.querySelector<HTMLElement>(".ew-gates");
      if (gates) top = Math.max(top, gates.getBoundingClientRect().bottom);
    }
    const nodes = root.querySelectorAll<HTMLElement>(HALL_ANCHOR_SELECTOR);
    let best: HTMLElement | null = null;
    for (const node of nodes) {
      const rect = node.getBoundingClientRect();
      if (rect.height === 0) continue;
      if (rect.bottom > top + 1) {
        // Prefer the deepest node that starts at or below the line: a row over
        // its section.
        if (!best || rect.top >= best.getBoundingClientRect().top) best = node;
        if (rect.top >= top - 1) break;
      }
    }
    anchor.current = best;
    if (spreadRef.current && left.current) leftTop.current = left.current.scrollTop;
  }, [page, left, right]);

  useEffect(() => {
    const root = page.current;
    if (!root) return;
    let frame = 0;
    const onScroll = () => {
      if (frame) return;
      frame = window.requestAnimationFrame(() => {
        frame = 0;
        remember();
      });
    };
    // Scroll does not bubble: listen in the capture phase for all three owners.
    root.addEventListener("scroll", onScroll, { capture: true, passive: true });
    return () => {
      root.removeEventListener("scroll", onScroll, { capture: true });
      if (frame) window.cancelAnimationFrame(frame);
    };
  }, [page, remember]);

  useEffect(() => {
    const query = window.matchMedia(HALL_SPREAD_QUERY);
    const apply = (first: boolean) => {
      const next = query.matches;
      spreadRef.current = next;
      setSpread(next);
      if (first) {
        window.requestAnimationFrame(remember);
        return;
      }
      // Scroll events from the reflow run before this change event, but their
      // handler waits for a frame: what was being read is still in hand here.
      const kept = anchor.current;
      const keptLeft = leftTop.current;
      restoring.current = true;
      // The new layout is already painted (CSS owns it); put the reader back.
      window.requestAnimationFrame(() => {
        const root = page.current;
        if (root) {
          if (next && left.current) left.current.scrollTop = keptLeft;
          if (kept && root.contains(kept)) {
            if (next && right.current) {
              right.current.scrollTop = scrollTopToShow(right.current, kept, right.current.getBoundingClientRect().top);
            } else {
              const gates = root.querySelector<HTMLElement>(".ew-gates");
              const top = gates ? gates.getBoundingClientRect().bottom : root.getBoundingClientRect().top;
              root.scrollTop = scrollTopToShow(root, kept, top);
            }
          }
        }
        window.requestAnimationFrame(() => {
          restoring.current = false;
          remember();
        });
      });
    };
    apply(true);
    const onChange = () => apply(false);
    query.addEventListener("change", onChange);
    return () => query.removeEventListener("change", onChange);
  }, [page, left, right, remember]);

  return spread;
}
