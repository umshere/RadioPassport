import { useEffect, useState } from "react";
import { useIsomorphicLayoutEffect } from "~/hooks/useIsomorphicLayoutEffect";

/** Start from the server's timestamp, then follow the browser's minute boundaries. */
export function useMinuteClock(initialMs: number) {
  const [now, setNow] = useState(() => new Date(initialMs));
  useEffect(() => {
    let timer: number;
    const tick = () => {
      const current = new Date();
      setNow(current);
      timer = window.setTimeout(tick, 60_000 - (current.getTime() % 60_000));
    };
    tick();
    return () => window.clearTimeout(timer);
  }, []);
  return now;
}

/**
 * A page that scrolls inside the app frame (the desk, the home) must let its
 * last row clear the dock and the phone band, which stand fixed over the
 * bottom of it. Measured, since the dock's deck opens and the band comes and
 * goes. `floor` is how much of the page they cover; `height` is the page.
 */
export function useFloorClearance(ref: React.RefObject<HTMLElement>, active = true) {
  const [box, setBox] = useState({ floor: 0, height: 0 });
  useIsomorphicLayoutEffect(() => {
    if (!active) return;
    const update = () => {
      const page = ref.current;
      if (!page) return;
      const bottom = page.getBoundingClientRect().bottom;
      let top = bottom;
      for (const selector of [".rp-dock", ".ew-band-nav.is-band"]) {
        const node = document.querySelector<HTMLElement>(selector);
        if (!node) continue;
        const style = window.getComputedStyle(node);
        if (style.display === "none" || style.position !== "fixed") continue;
        const rect = node.getBoundingClientRect();
        if (rect.height > 0) top = Math.min(top, rect.top);
      }
      const floor = Math.max(0, Math.round(bottom - top));
      const height = Math.round(page.clientHeight);
      setBox((current) =>
        current.floor === floor && current.height === height ? current : { floor, height },
      );
    };
    update();
    window.addEventListener("resize", update);
    const timer = window.setInterval(update, 800);
    return () => {
      window.removeEventListener("resize", update);
      window.clearInterval(timer);
    };
  }, [active, ref]);
  return box;
}
