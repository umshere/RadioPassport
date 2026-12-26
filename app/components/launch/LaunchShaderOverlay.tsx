import { useCallback, useEffect, useRef, useState } from "react";
import { isReducedMotion } from "~/state/motionStore";
import {
  LAUNCH_SHADER_DURATION_MS,
  LAUNCH_SHADER_EXPIRED_ATTR,
  LAUNCH_SHADER_PENDING_ATTR,
  LAUNCH_SHADER_REDUCED_DURATION_MS,
  LAUNCH_SHADER_SETTLE_MS,
  LAUNCH_SHADER_SKIP_FADE_MS,
  LAUNCH_SHADER_STORAGE_KEY,
  launchShaderStateAt,
  shouldShowLaunchShader,
  type LaunchShaderState,
} from "./launchShaderModel";
import {
  createCanvas2dLaunchRenderer,
  createWebglLaunchRenderer,
} from "./launchShaderRenderer";

function readSeenFlag(): boolean {
  try {
    return window.sessionStorage.getItem(LAUNCH_SHADER_STORAGE_KEY) === "1";
  } catch {
    return false;
  }
}

function writeSeenFlag() {
  try {
    window.sessionStorage.setItem(LAUNCH_SHADER_STORAGE_KEY, "1");
  } catch {
    /* Private browsing may block sessionStorage; show once for this mount. */
  }
}

function clearPendingCurtain() {
  document.documentElement.removeAttribute(LAUNCH_SHADER_PENDING_ATTR);
}

export function LaunchShaderOverlay() {
  const [active, setActive] = useState(false);
  const [rendererMode, setRendererMode] = useState<"webgl" | "canvas2d" | null>(null);
  const [useFallbackCanvas, setUseFallbackCanvas] = useState(false);
  const overlayRef = useRef<HTMLDivElement | null>(null);
  const canvasRef = useRef<HTMLCanvasElement | null>(null);
  const fallbackCanvasRef = useRef<HTMLCanvasElement | null>(null);
  const wordmarkRef = useRef<HTMLDivElement | null>(null);
  const skipBtnRef = useRef<HTMLButtonElement | null>(null);
  const skipStartRef = useRef<number | null>(null);
  const skipAlphaRef = useRef<number>(1);
  const latestStateRef = useRef<LaunchShaderState>(launchShaderStateAt(0, false));

  useEffect(() => {
    const expired = document.documentElement.getAttribute(LAUNCH_SHADER_EXPIRED_ATTR) === "1";
    const show = shouldShowLaunchShader({
      pathname: window.location.pathname,
      search: window.location.search,
      hasSeen: readSeenFlag(),
      expired,
    });
    if (!show) {
      clearPendingCurtain();
      return;
    }
    writeSeenFlag();
    setActive(true);
  }, []);

  const triggerSkip = useCallback(() => {
    if (skipStartRef.current !== null) return;
    skipAlphaRef.current = latestStateRef.current.overlayAlpha;
    skipStartRef.current = performance.now();
  }, []);

  useEffect(() => {
    if (!active) return;
    const canvas = useFallbackCanvas ? fallbackCanvasRef.current : canvasRef.current;
    const overlay = overlayRef.current;
    const wordmark = wordmarkRef.current;
    if (!canvas || !overlay) {
      clearPendingCurtain();
      setActive(false);
      return;
    }

    const renderer = useFallbackCanvas
      ? createCanvas2dLaunchRenderer(canvas)
      : createWebglLaunchRenderer(canvas);

    // If WebGL claimed the first canvas then failed shader compile/link, mount a
    // brand-new canvas element so getContext("2d") always succeeds cleanly.
    if (!renderer && !useFallbackCanvas) {
      setUseFallbackCanvas(true);
      return;
    }

    const previousFocus = document.activeElement as HTMLElement | null;
    skipBtnRef.current?.focus({ preventScroll: true });

    const reduced = isReducedMotion();
    const duration = reduced
      ? LAUNCH_SHADER_REDUCED_DURATION_MS
      : LAUNCH_SHADER_DURATION_MS;
    setRendererMode(renderer?.mode ?? null);

    const resize = () => {
      renderer?.resize(window.innerWidth, window.innerHeight, window.devicePixelRatio || 1);
      renderer?.render(latestStateRef.current);
    };

    const applyFrame = (state: LaunchShaderState, alphaOverride?: number) => {
      latestStateRef.current = state;
      const alpha = alphaOverride ?? state.overlayAlpha;
      overlay.style.opacity = alpha.toFixed(4);
      overlay.style.transform = `scale(${state.overlayScale.toFixed(4)})`;
      if (wordmark) {
        wordmark.style.opacity = state.wordmarkAlpha.toFixed(4);
        wordmark.style.transform = `translate3d(0, ${state.wordmarkOffsetPx.toFixed(2)}px, 0)`;
      }
      renderer?.render(state);
    };

    resize();
    applyFrame(launchShaderStateAt(0, reduced));

    let rafId = 0;
    let curtainRafId = 0;
    let disposed = false;

    curtainRafId = window.requestAnimationFrame(() => {
      if (!disposed) clearPendingCurtain();
    });

    const startedAt = performance.now();
    const tick = (now: number) => {
      if (disposed) return;

      if (skipStartRef.current !== null) {
        if (reduced) {
          clearPendingCurtain();
          setActive(false);
          return;
        }
        const skipT = Math.min(
          1,
          (now - skipStartRef.current) / LAUNCH_SHADER_SKIP_FADE_MS,
        );
        const eased = 1 - skipT;
        applyFrame(latestStateRef.current, skipAlphaRef.current * eased);
        if (skipT >= 1) {
          clearPendingCurtain();
          setActive(false);
          return;
        }
        rafId = window.requestAnimationFrame(tick);
        return;
      }

      const elapsed = now - startedAt;
      const progress =
        elapsed <= LAUNCH_SHADER_SETTLE_MS
          ? 0
          : Math.min(1, (elapsed - LAUNCH_SHADER_SETTLE_MS) / duration);
      applyFrame(launchShaderStateAt(progress, reduced));

      if (progress >= 1) {
        clearPendingCurtain();
        setActive(false);
        return;
      }
      rafId = window.requestAnimationFrame(tick);
    };

    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === "Tab") {
        event.preventDefault();
        skipBtnRef.current?.focus({ preventScroll: true });
        return;
      }
      if (event.key === "Escape" || event.key === "Enter" || event.key === " ") {
        event.preventDefault();
        triggerSkip();
      }
    };

    window.addEventListener("resize", resize, { passive: true });
    window.addEventListener("keydown", onKeyDown);
    rafId = window.requestAnimationFrame(tick);

    return () => {
      disposed = true;
      window.cancelAnimationFrame(rafId);
      window.cancelAnimationFrame(curtainRafId);
      window.removeEventListener("resize", resize);
      window.removeEventListener("keydown", onKeyDown);
      clearPendingCurtain();
      renderer?.dispose();
      previousFocus?.focus?.({ preventScroll: true });
    };
  }, [active, triggerSkip, useFallbackCanvas]);

  if (!active) return null;

  return (
    <div
      ref={overlayRef}
      className="ew-launch-overlay"
      role="dialog"
      aria-modal="true"
      aria-label="Elsewhere opening"
      data-launch-shader="active"
      data-renderer={rendererMode ?? undefined}
    >
      {useFallbackCanvas ? (
        <canvas ref={fallbackCanvasRef} className="ew-launch-canvas" aria-hidden="true" />
      ) : (
        <canvas ref={canvasRef} className="ew-launch-canvas" aria-hidden="true" />
      )}
      <div className="ew-launch-vignette" aria-hidden="true" />
      <div className="ew-launch-seal" aria-hidden="true">
        <img
          src="/icons/artwork-512.png"
          alt=""
          className="ew-launch-seal-img"
          width={138}
          height={138}
          decoding="async"
        />
      </div>
      <div ref={wordmarkRef} className="ew-launch-wordmark" aria-hidden="true">
        <span className="ew-launch-brand">ELSEWHERE</span>
        <span className="ew-launch-tagline">
          Live radio from someone else’s now.
        </span>
      </div>
      <button
        ref={skipBtnRef}
        type="button"
        className="ew-launch-hit"
        aria-label="Elsewhere opening. Tap to enter."
        onClick={triggerSkip}
      />
    </div>
  );
}
