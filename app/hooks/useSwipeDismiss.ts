import { useCallback, useEffect, useRef, useState, type CSSProperties, type MouseEvent, type PointerEvent } from "react";
import { isReducedMotion } from "~/state/motionStore";

export type SwipeDismissResult = { dismiss: boolean; direction: -1 | 1 };

/**
 * Pure swipe threshold evaluator shared across toast and floating popover
 * cards. A slow drag past 28% of the card width (clamped 56–96px) or a quick
 * horizontal flick (>= 24px at >= 0.42px/ms) dismisses the card.
 */
export function evaluateSwipeDismiss(
  dx: number,
  elapsedMs: number,
  width: number,
): SwipeDismissResult {
  const absDx = Math.abs(dx);
  const direction: -1 | 1 = dx >= 0 ? 1 : -1;
  const distanceThreshold = Math.max(56, Math.min(96, width * 0.28));
  const isFlick = absDx >= 24 && elapsedMs > 0 && absDx / elapsedMs >= 0.42;
  return { dismiss: absDx >= distanceThreshold || isFlick, direction };
}

type SwipePhase = "idle" | "swiping" | "returning" | "dismissing";

type Tracking = {
  id: number;
  startX: number;
  startY: number;
  startTime: number;
  locked: boolean;
  width: number;
};

/**
 * Adds quick horizontal swipe-to-dismiss to any floating card or toast using
 * the independent CSS `translate` property so it never fights entrance
 * animations or `transform` positioning.
 */
export function useSwipeDismiss({
  onDismiss,
  disabled = false,
  stopPropagation = false,
}: {
  onDismiss: () => void;
  disabled?: boolean;
  stopPropagation?: boolean;
}) {
  const [phase, setPhase] = useState<SwipePhase>("idle");
  const [offset, setOffset] = useState<{ x: string; opacity: number }>({ x: "0px", opacity: 1 });
  const trackingRef = useRef<Tracking | null>(null);
  const suppressClickRef = useRef(false);
  const timerRef = useRef<number | null>(null);
  const clickTimerRef = useRef<number | null>(null);
  const onDismissRef = useRef(onDismiss);
  onDismissRef.current = onDismiss;

  useEffect(() => {
    return () => {
      if (timerRef.current !== null) window.clearTimeout(timerRef.current);
      if (clickTimerRef.current !== null) window.clearTimeout(clickTimerRef.current);
    };
  }, []);

  const clearTimer = () => {
    if (timerRef.current !== null) {
      window.clearTimeout(timerRef.current);
      timerRef.current = null;
    }
  };

  const finishGesture = useCallback((dx: number, cancelled: boolean) => {
    const track = trackingRef.current;
    trackingRef.current = null;
    if (!track || !track.locked) return;

    suppressClickRef.current = true;
    if (clickTimerRef.current !== null) window.clearTimeout(clickTimerRef.current);
    clickTimerRef.current = window.setTimeout(() => {
      suppressClickRef.current = false;
      clickTimerRef.current = null;
    }, 0);

    const elapsed = Math.max(1, performance.now() - track.startTime);
    const { dismiss, direction } = cancelled
      ? { dismiss: false, direction: 1 as const }
      : evaluateSwipeDismiss(dx, elapsed, track.width);

    clearTimer();
    if (dismiss) {
      let reduced = false;
      try {
        reduced = isReducedMotion();
      } catch {
        reduced = false;
      }
      if (reduced) {
        onDismissRef.current();
        return;
      }
      setPhase("dismissing");
      setOffset({ x: direction > 0 ? "115%" : "-115%", opacity: 0 });
      timerRef.current = window.setTimeout(() => {
        timerRef.current = null;
        onDismissRef.current();
      }, 180);
      return;
    }

    setPhase("returning");
    setOffset({ x: "0px", opacity: 1 });
    timerRef.current = window.setTimeout(() => {
      timerRef.current = null;
      setPhase("idle");
    }, 320);
  }, []);

  const onPointerDown = useCallback(
    (event: PointerEvent<HTMLElement>) => {
      if (stopPropagation) event.stopPropagation();
      if (disabled || phase === "dismissing") return;
      if (event.pointerType === "mouse" && event.button !== 0) return;
      const target = event.target as HTMLElement | null;
      if (target?.closest("[data-no-swipe], input, textarea, select")) return;
      trackingRef.current = {
        id: event.pointerId,
        startX: event.clientX,
        startY: event.clientY,
        startTime: performance.now(),
        locked: false,
        width: event.currentTarget.getBoundingClientRect().width || 280,
      };
    },
    [disabled, phase, stopPropagation],
  );

  const onPointerMove = useCallback((event: PointerEvent<HTMLElement>) => {
    const track = trackingRef.current;
    if (!track || track.id !== event.pointerId) return;
    const dx = event.clientX - track.startX;
    const dy = event.clientY - track.startY;
    if (!track.locked) {
      if (Math.abs(dy) > 12 && Math.abs(dy) >= Math.abs(dx)) {
        trackingRef.current = null;
        return;
      }
      if (Math.abs(dx) <= 8 || Math.abs(dx) <= Math.abs(dy) * 1.15) return;
      track.locked = true;
      try {
        event.currentTarget.setPointerCapture?.(event.pointerId);
      } catch {
        // Synthetic or unsupported capture: keep tracking while over the element.
      }
    }
    setPhase("swiping");
    setOffset({
      x: `${Math.round(dx)}px`,
      opacity: Math.max(0.28, 1 - Math.abs(dx) / 240),
    });
  }, []);

  const onPointerUp = useCallback(
    (event: PointerEvent<HTMLElement>) => {
      const track = trackingRef.current;
      if (!track || track.id !== event.pointerId) return;
      finishGesture(event.clientX - track.startX, false);
    },
    [finishGesture],
  );

  const onPointerCancel = useCallback(
    (event: PointerEvent<HTMLElement>) => {
      const track = trackingRef.current;
      if (!track || track.id !== event.pointerId) return;
      finishGesture(0, true);
    },
    [finishGesture],
  );

  const onClickCapture = useCallback((event: MouseEvent<HTMLElement>) => {
    if (!suppressClickRef.current) return;
    event.preventDefault();
    event.stopPropagation();
    suppressClickRef.current = false;
  }, []);

  const style: CSSProperties | undefined =
    phase === "idle"
      ? undefined
      : ({
          "--swipe-x": offset.x,
          "--swipe-opacity": offset.opacity,
        } as CSSProperties);

  return {
    swiping: phase === "swiping",
    props: {
      "data-swiping": phase === "swiping" ? "true" : undefined,
      "data-returning": phase === "returning" ? "true" : undefined,
      "data-dismissing": phase === "dismissing" ? "true" : undefined,
      style,
      onPointerDown,
      onPointerMove,
      onPointerUp,
      onPointerCancel,
      onClickCapture,
    },
  };
}
