import { useEffect, useRef, useState } from "react";

/**
 * Fires a brief true pulse only when `active` flips false → true for the same
 * `key`. Initial hydration and switching stations onto an already-active item
 * never trigger a false burst.
 */
export function useBurstTrigger(
  active: boolean,
  key: string | null = null,
  durationMs = 560,
): boolean {
  const prevRef = useRef<{ active: boolean; key: string | null }>({ active, key });
  const timerRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const [bursting, setBursting] = useState(false);

  useEffect(() => {
    const prev = prevRef.current;
    prevRef.current = { active, key };

    if (prev.key !== key || !active) {
      if (timerRef.current !== null) {
        clearTimeout(timerRef.current);
        timerRef.current = null;
      }
      setBursting(false);
      return;
    }

    if (!prev.active && active) {
      if (timerRef.current !== null) clearTimeout(timerRef.current);
      setBursting(true);
      timerRef.current = setTimeout(() => {
        setBursting(false);
        timerRef.current = null;
      }, durationMs);
    }
  }, [active, key, durationMs]);

  useEffect(() => {
    return () => {
      if (timerRef.current !== null) clearTimeout(timerRef.current);
    };
  }, []);

  return bursting;
}
