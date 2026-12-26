import { useCallback, useEffect, useRef, useState } from "react";
import { isReducedMotion } from "~/state/motionStore";

/** Full paper-plane takeoff cycle duration (matches `ew-plane-launch` in CSS). */
export const PLANE_FLIGHT_MS = 560;
/** Delay before opening an in-app sheet so the takeoff beat reads clearly. */
export const PLANE_HANDOFF_MS = 360;

/** Pure helper: collapses transition handoff waits to 0ms under reduced motion. */
export function handoffDelayMs(delayMs: number, reduced: boolean): number {
  return reduced ? 0 : Math.max(0, delayMs);
}

/** Triggers a brief true launch pulse on send/share actions, safe on repeat clicks. */
export function useSendPulse(durationMs = PLANE_FLIGHT_MS): {
  launched: boolean;
  trigger: () => void;
  launchThen: (action: () => void, delayMs?: number) => void;
} {
  const [launched, setLaunched] = useState(false);
  const timerRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const handoffRef = useRef<ReturnType<typeof setTimeout> | null>(null);

  useEffect(() => {
    return () => {
      if (timerRef.current !== null) clearTimeout(timerRef.current);
      if (handoffRef.current !== null) clearTimeout(handoffRef.current);
    };
  }, []);

  const trigger = useCallback(() => {
    if (timerRef.current !== null) clearTimeout(timerRef.current);
    setLaunched(true);
    timerRef.current = setTimeout(() => {
      setLaunched(false);
      timerRef.current = null;
    }, durationMs);
  }, [durationMs]);

  const launchThen = useCallback(
    (action: () => void, delayMs = PLANE_HANDOFF_MS) => {
      trigger();
      if (handoffRef.current !== null) {
        clearTimeout(handoffRef.current);
        handoffRef.current = null;
      }
      let reduced = false;
      try {
        reduced = isReducedMotion();
      } catch {
        reduced = false;
      }
      const wait = handoffDelayMs(delayMs, reduced);
      if (wait === 0) {
        action();
        return;
      }
      handoffRef.current = setTimeout(() => {
        handoffRef.current = null;
        action();
      }, wait);
    },
    [trigger],
  );

  return { launched, trigger, launchThen };
}

/** Shared Elsewhere paper-plane send mark with diagonal takeoff stage. */
export function PaperPlaneGlyph({
  size = 16,
  className,
}: {
  size?: number;
  className?: string;
}) {
  return (
    <span className={`ew-plane-stage${className ? ` ${className}` : ""}`} aria-hidden="true">
      <svg
        className="ew-plane-svg"
        viewBox="0 0 20 20"
        width={size}
        height={size}
        fill="none"
        stroke="currentColor"
        strokeWidth="1.6"
        strokeLinecap="square"
        strokeLinejoin="miter"
        aria-hidden="true"
      >
        <path d="M3 9.5 17 3.5 11.5 17 9.2 11.2 3 9.5Z" />
        <path d="M9.2 11.2 17 3.5" />
      </svg>
    </span>
  );
}
