import { readFileSync } from "node:fs";
import { resolve } from "node:path";
import { describe, expect, it } from "vitest";
import {
  LAUNCH_SHADER_BOOT_SCRIPT,
  LAUNCH_SHADER_DURATION_MS,
  LAUNCH_SHADER_EXPIRED_ATTR,
  LAUNCH_SHADER_PENDING_ATTR,
  LAUNCH_SHADER_REDUCED_DURATION_MS,
  LAUNCH_SHADER_STORAGE_KEY,
  launchShaderStateAt,
  shouldShowLaunchShader,
} from "~/components/launch/launchShaderModel";
import { LAUNCH_RING_FRAG_GLSL } from "~/components/launch/launchShaderRenderer";

const root = resolve(__dirname, "../..");
const read = (path: string) => readFileSync(resolve(root, path), "utf8");

describe("launch shader model", () => {
  it("matches Android timing constants", () => {
    expect(LAUNCH_SHADER_DURATION_MS).toBe(2250);
    expect(LAUNCH_SHADER_REDUCED_DURATION_MS).toBe(800);
    expect(LAUNCH_SHADER_STORAGE_KEY).toBe("elsewhere.launch-shader.seen");
    expect(LAUNCH_SHADER_PENDING_ATTR).toBe("data-launch-pending");
  });

  it("computes normal-motion keyframes accurately", () => {
    const start = launchShaderStateAt(0, false);
    expect(start.ringRadius).toBe(0);
    expect(start.ringIntensity).toBe(0);
    expect(start.overlayAlpha).toBe(1);
    expect(start.overlayScale).toBe(1);

    const mid = launchShaderStateAt(0.5, false);
    expect(mid.ringRadius).toBeGreaterThan(0.4);
    expect(mid.ringIntensity).toBeGreaterThan(0.8);
    expect(mid.wordmarkAlpha).toBe(1);
    expect(mid.wordmarkOffsetPx).toBe(0);

    const end = launchShaderStateAt(1, false);
    expect(end.overlayAlpha).toBe(0);
    expect(end.overlayScale).toBeGreaterThan(1.03);
  });

  it("keeps the ring static and skips scaling under reduced motion", () => {
    const start = launchShaderStateAt(0, true);
    const mid = launchShaderStateAt(0.5, true);
    const end = launchShaderStateAt(1, true);

    expect(start.ringRadius).toBe(0.42);
    expect(mid.ringRadius).toBe(0.42);
    expect(mid.ringIntensity).toBe(0.55);
    expect(mid.wordmarkOffsetPx).toBe(0);
    expect(end.overlayScale).toBe(1);
    expect(end.overlayAlpha).toBe(0);
  });

  it("decides when to show the launch shader without blocking deep links or embeds", () => {
    expect(shouldShowLaunchShader({ pathname: "/", search: "", hasSeen: false })).toBe(true);
    expect(shouldShowLaunchShader({ pathname: "/listen", search: "", hasSeen: false })).toBe(true);
    expect(shouldShowLaunchShader({ pathname: "/", search: "", hasSeen: true })).toBe(false);
    expect(shouldShowLaunchShader({ pathname: "/", search: "?splash=1", hasSeen: true })).toBe(true);
    expect(shouldShowLaunchShader({ pathname: "/", search: "?skipSplash=1", hasSeen: false })).toBe(false);

    for (const req of [
      { pathname: "/", search: "?tune=abc" },
      { pathname: "/", search: "?room=tokyo-1" },
      { pathname: "/t/1234", search: "" },
      { pathname: "/r/tokyo-1", search: "" },
      { pathname: "/embed", search: "" },
      { pathname: "/embed/abc", search: "" },
      { pathname: "/admin", search: "" },
    ]) {
      expect(
        shouldShowLaunchShader({ ...req, hasSeen: false }),
        `${req.pathname}${req.search}`,
      ).toBe(false);
    }
  });

  it("keeps boot script read-only on sessionStorage and expires slow hydration (M13)", () => {
    expect(LAUNCH_SHADER_BOOT_SCRIPT).toContain("sessionStorage.getItem");
    expect(LAUNCH_SHADER_BOOT_SCRIPT).not.toContain("sessionStorage.setItem");
    expect(LAUNCH_SHADER_BOOT_SCRIPT).toContain(LAUNCH_SHADER_PENDING_ATTR);
    expect(LAUNCH_SHADER_BOOT_SCRIPT).toContain(LAUNCH_SHADER_EXPIRED_ATTR);
    expect(shouldShowLaunchShader({ pathname: "/", search: "", hasSeen: false, expired: true })).toBe(false);
    expect(shouldShowLaunchShader({ pathname: "/", search: "?splash=1", hasSeen: false, expired: true })).toBe(true);
  });
});

describe("launch shader renderer, markup, and CSS guards", () => {
  it("ports the radial sunburst prism shader with WebGL Y-flip", () => {
    expect(LAUNCH_RING_FRAG_GLSL).toContain("wedgePos");
    expect(LAUNCH_RING_FRAG_GLSL).toContain("wedgeF");
    expect(LAUNCH_RING_FRAG_GLSL).toContain("bevel");
    expect(LAUNCH_RING_FRAG_GLSL).toContain("ember");
    expect(LAUNCH_RING_FRAG_GLSL).toContain("uResolution.y - gl_FragCoord.y");
  });

  it("wires boot script and overlay inside app/root.tsx", () => {
    const rootSrc = read("app/root.tsx");
    expect(rootSrc).toContain("LAUNCH_SHADER_BOOT_SCRIPT");
    expect(rootSrc).toContain("<LaunchShaderOverlay />");
  });

  it("uses the official seal, fresh fallback canvas, focus trap, explicit button type, and zero banned words (M14–M15)", () => {
    const overlaySrc = read("app/components/launch/LaunchShaderOverlay.tsx");
    expect(overlaySrc).toContain("/icons/artwork-512.png");
    expect(overlaySrc).toContain('type="button"');
    expect(overlaySrc).toContain("useFallbackCanvas");
    expect(overlaySrc).toContain("skipBtnRef.current?.focus");
    expect(overlaySrc).toContain('event.key === "Tab"');
    expect(overlaySrc).toContain('aria-modal="true"');
    expect(overlaySrc).not.toMatch(/\b(discover|seamless|AI-powered|widget|playlist|unlock|explore)\b/i);
  });

  it("keeps launch CSS outside @layer with zero box-shadow and zero hardcoded hex", () => {
    const css = read("app/styles/02-shell-intro.css");
    const marker = "/* First-launch fluted-glass shader emblem splash";
    const start = css.indexOf(marker);
    expect(start).toBeGreaterThan(-1);
    const section = css.slice(start);
    expect(section).toContain(".ew-launch-overlay");
    expect(section).toContain(".ew-launch-seal-img");
    expect(section).not.toMatch(/box-shadow/);
    expect(section).not.toMatch(/#[0-9a-fA-F]{3,6}\b/);
  });
});
