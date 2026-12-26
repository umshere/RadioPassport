export const LAUNCH_SHADER_DURATION_MS = 2250;
export const LAUNCH_SHADER_REDUCED_DURATION_MS = 800;
export const LAUNCH_SHADER_SETTLE_MS = 120;
export const LAUNCH_SHADER_SKIP_FADE_MS = 180;
export const LAUNCH_SHADER_STORAGE_KEY = "elsewhere.launch-shader.seen";
export const LAUNCH_SHADER_PENDING_ATTR = "data-launch-pending";
export const LAUNCH_SHADER_EXPIRED_ATTR = "data-launch-expired";

export type LaunchShaderState = {
  ringRadius: number;
  ringIntensity: number;
  ignitionAlpha: number;
  wordmarkAlpha: number;
  wordmarkOffsetPx: number;
  overlayAlpha: number;
  overlayScale: number;
};

function clamp01(value: number): number {
  if (value <= 0) return 0;
  if (value >= 1) return 1;
  return value;
}

function smoothstep(edge0: number, edge1: number, x: number): number {
  const t = clamp01((x - edge0) / (edge1 - edge0));
  return t * t * (3 - 2 * t);
}

export function launchShaderStateAt(
  progress: number,
  reducedMotion = false,
): LaunchShaderState {
  const p = clamp01(progress);
  if (reducedMotion) {
    const fadeOut = smoothstep(0.72, 1, p);
    return {
      ringRadius: 0.42,
      ringIntensity: 0.55,
      ignitionAlpha: 0.35,
      wordmarkAlpha: smoothstep(0.08, 0.28, p),
      wordmarkOffsetPx: 0,
      overlayAlpha: 1 - fadeOut,
      overlayScale: 1,
    };
  }
  const wordmarkReveal = smoothstep(0.08, 0.3, p);
  const fadeOut = smoothstep(0.78, 1, p);
  return {
    ringRadius: clamp01(Math.max(0, p - 0.06) / 0.9),
    ringIntensity: smoothstep(0.06, 0.22, p) * (1 - smoothstep(0.76, 0.98, p)),
    ignitionAlpha: smoothstep(0, 0.14, p) * (1 - smoothstep(0.3, 0.54, p)),
    wordmarkAlpha: wordmarkReveal,
    wordmarkOffsetPx: 10 * (1 - wordmarkReveal),
    overlayAlpha: 1 - fadeOut,
    overlayScale: 1 + 0.035 * fadeOut,
  };
}

export function shouldShowLaunchShader({
  pathname,
  search,
  hasSeen,
  expired = false,
}: {
  pathname: string;
  search: string;
  hasSeen: boolean;
  expired?: boolean;
}): boolean {
  const params = new URLSearchParams(search);
  if (params.get("splash") === "1") return true;
  if (expired) return false;
  if (params.get("skipSplash") === "1") return false;
  if (hasSeen) return false;
  if (params.has("tune") || params.has("room")) return false;
  if (
    pathname === "/embed" ||
    pathname.startsWith("/embed/") ||
    pathname.startsWith("/t/") ||
    pathname.startsWith("/r/") ||
    pathname.startsWith("/admin")
  ) {
    return false;
  }
  return true;
}

export const LAUNCH_SHADER_BOOT_SCRIPT = `(function(){try{var p=location.pathname;var q=new URLSearchParams(location.search);var force=q.get("splash")==="1";var skip=!force&&(q.get("skipSplash")==="1"||q.has("tune")||q.has("room")||p==="/embed"||p.indexOf("/embed/")===0||p.indexOf("/t/")===0||p.indexOf("/r/")===0||p.indexOf("/admin")===0||sessionStorage.getItem(${JSON.stringify(LAUNCH_SHADER_STORAGE_KEY)})==="1");if(!skip){var el=document.documentElement;el.setAttribute(${JSON.stringify(LAUNCH_SHADER_PENDING_ATTR)},"1");setTimeout(function(){if(el.getAttribute(${JSON.stringify(LAUNCH_SHADER_PENDING_ATTR)})==="1"){el.setAttribute(${JSON.stringify(LAUNCH_SHADER_EXPIRED_ATTR)},"1");el.removeAttribute(${JSON.stringify(LAUNCH_SHADER_PENDING_ATTR)})}},2500)}}catch(e){}})();`;
