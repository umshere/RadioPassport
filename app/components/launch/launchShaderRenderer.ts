import type { LaunchShaderState } from "./launchShaderModel";

export const LAUNCH_RING_VERT_GLSL = `
attribute vec2 aPos;
void main() {
  gl_Position = vec4(aPos, 0.0, 1.0);
}
`;

export const LAUNCH_RING_FRAG_GLSL = `
precision highp float;

uniform vec2 uResolution;
uniform float uRadius;
uniform float uIntensity;
uniform float uIgnition;
uniform vec3 uInk;
uniform vec3 uLeather;
uniform vec3 uLacquer;
uniform vec3 uDusk;
uniform vec3 uFoil;
uniform vec3 uPeak;
uniform vec3 uEther;
uniform vec3 uNight;

void main() {
  vec2 fragCoord = vec2(gl_FragCoord.x, uResolution.y - gl_FragCoord.y);
  float minDim = max(min(uResolution.x, uResolution.y), 1.0);
  vec2 p = (fragCoord - 0.5 * uResolution) / minDim;

  // 36 radial fluted-glass wedges radiating from the circular seal.
  float angle = atan(p.y, p.x);
  float wedgePos = (angle / 6.2831853 + 0.5) * 36.0;
  float wedgeId = floor(wedgePos);
  float wedgeF = fract(wedgePos);

  vec3 bg = mix(uInk, uLeather, (1.0 - wedgeF) * 0.42);

  // Per-wedge radial refraction offset matching the dial's circular geometry.
  float rOffset = (wedgeF - 0.5) * 0.068 + sin(wedgeId * 2.3) * 0.022;
  float r = length(p) + rOffset;
  float wave = uRadius * 1.40;

  float dOuter = (r - (wave + 0.052)) / 0.050;
  float dPeak  = (r - wave) / 0.024;
  float dInner = (r - (wave - 0.050)) / 0.046;
  float dEcho  = (r - (wave - 0.175)) / 0.054;

  float outerBand = exp(-dOuter * dOuter);
  float peakBand  = exp(-dPeak * dPeak);
  float innerBand = exp(-dInner * dInner);
  float echoBand  = exp(-dEcho * dEcho) * 0.40;

  float bevel = 0.70 + 0.45 * (1.0 - wedgeF);
  vec3 ringColor =
    outerBand * mix(uLacquer, mix(uDusk, uFoil, 0.55), clamp((wave + 0.052 - r) * 10.0 + 0.5, 0.0, 1.0)) +
    peakBand * uPeak * 1.12 +
    innerBand * mix(uNight, uEther, clamp((r - (wave - 0.072)) * 14.0, 0.0, 1.0)) +
    echoBand * mix(uFoil, uEther, 0.5);

  float emberDist = length(p) / 0.24;
  float ember = exp(-emberDist * emberDist) * uIgnition;

  vec3 col = bg + ringColor * (uIntensity * bevel) + uLacquer * (ember * 0.85);
  gl_FragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}
`;

const PALETTE_HEX = {
  ink: "#0C0B09",
  leather: "#171410",
  lacquer: "#C73A3A",
  dusk: "#D87B4A",
  foil: "#D6B472",
  peak: "#F4EDE2",
  ether: "#6EC1B4",
  night: "#8C7AE6",
  bone: "#E8DFD0",
} as const;

type RgbTuple = [number, number, number];

function hexToRgbTuple(hex: string): RgbTuple {
  const n = Number.parseInt(hex.slice(1), 16);
  return [((n >> 16) & 255) / 255, ((n >> 8) & 255) / 255, (n & 255) / 255];
}

function rgba(hex: string, alpha: number): string {
  const n = Number.parseInt(hex.slice(1), 16);
  const r = (n >> 16) & 255;
  const g = (n >> 8) & 255;
  const b = n & 255;
  return `rgba(${r}, ${g}, ${b}, ${Math.max(0, Math.min(1, alpha)).toFixed(4)})`;
}

export interface LaunchShaderRenderer {
  mode: "webgl" | "canvas2d";
  resize(cssWidth: number, cssHeight: number, dpr: number): void;
  render(state: LaunchShaderState): void;
  dispose(): void;
}

function compileShader(
  gl: WebGLRenderingContext,
  type: number,
  source: string,
): WebGLShader | null {
  const shader = gl.createShader(type);
  if (!shader) return null;
  gl.shaderSource(shader, source);
  gl.compileShader(shader);
  if (!gl.getShaderParameter(shader, gl.COMPILE_STATUS)) {
    gl.deleteShader(shader);
    return null;
  }
  return shader;
}

function createWebglRenderer(
  canvas: HTMLCanvasElement,
): LaunchShaderRenderer | null {
  const opts: WebGLContextAttributes = {
    alpha: false,
    antialias: false,
    depth: false,
    stencil: false,
    powerPreference: "high-performance",
  };
  let gl: WebGLRenderingContext | null = null;
  try {
    gl = (canvas.getContext("webgl2", opts) ||
      canvas.getContext("webgl", opts) ||
      canvas.getContext("experimental-webgl", opts)) as WebGLRenderingContext | null;
  } catch {
    return null;
  }
  if (!gl) return null;

  const vert = compileShader(gl, gl.VERTEX_SHADER, LAUNCH_RING_VERT_GLSL);
  const frag = compileShader(gl, gl.FRAGMENT_SHADER, LAUNCH_RING_FRAG_GLSL);
  if (!vert || !frag) {
    if (vert) gl.deleteShader(vert);
    if (frag) gl.deleteShader(frag);
    return null;
  }

  const program = gl.createProgram();
  if (!program) {
    gl.deleteShader(vert);
    gl.deleteShader(frag);
    return null;
  }
  gl.attachShader(program, vert);
  gl.attachShader(program, frag);
  gl.linkProgram(program);
  if (!gl.getProgramParameter(program, gl.LINK_STATUS)) {
    gl.deleteProgram(program);
    gl.deleteShader(vert);
    gl.deleteShader(frag);
    return null;
  }

  const buffer = gl.createBuffer();
  if (!buffer) {
    gl.deleteProgram(program);
    gl.deleteShader(vert);
    gl.deleteShader(frag);
    return null;
  }

  gl.bindBuffer(gl.ARRAY_BUFFER, buffer);
  gl.bufferData(
    gl.ARRAY_BUFFER,
    new Float32Array([-1, -1, 3, -1, -1, 3]),
    gl.STATIC_DRAW,
  );

  const aPos = gl.getAttribLocation(program, "aPos");
  const uResolution = gl.getUniformLocation(program, "uResolution");
  const uRadius = gl.getUniformLocation(program, "uRadius");
  const uIntensity = gl.getUniformLocation(program, "uIntensity");
  const uIgnition = gl.getUniformLocation(program, "uIgnition");

  const uInk = gl.getUniformLocation(program, "uInk");
  const uLeather = gl.getUniformLocation(program, "uLeather");
  const uLacquer = gl.getUniformLocation(program, "uLacquer");
  const uDusk = gl.getUniformLocation(program, "uDusk");
  const uFoil = gl.getUniformLocation(program, "uFoil");
  const uPeak = gl.getUniformLocation(program, "uPeak");
  const uEther = gl.getUniformLocation(program, "uEther");
  const uNight = gl.getUniformLocation(program, "uNight");

  gl.useProgram(program);
  gl.enableVertexAttribArray(aPos);
  gl.vertexAttribPointer(aPos, 2, gl.FLOAT, false, 0, 0);

  gl.uniform3fv(uInk, hexToRgbTuple(PALETTE_HEX.ink));
  gl.uniform3fv(uLeather, hexToRgbTuple(PALETTE_HEX.leather));
  gl.uniform3fv(uLacquer, hexToRgbTuple(PALETTE_HEX.lacquer));
  gl.uniform3fv(uDusk, hexToRgbTuple(PALETTE_HEX.dusk));
  gl.uniform3fv(uFoil, hexToRgbTuple(PALETTE_HEX.foil));
  gl.uniform3fv(uPeak, hexToRgbTuple(PALETTE_HEX.peak));
  gl.uniform3fv(uEther, hexToRgbTuple(PALETTE_HEX.ether));
  gl.uniform3fv(uNight, hexToRgbTuple(PALETTE_HEX.night));

  let width = 1;
  let height = 1;

  return {
    mode: "webgl",
    resize(cssWidth, cssHeight, dpr) {
      const safeDpr = Math.min(Math.max(dpr || 1, 1), 2);
      width = Math.max(1, Math.round(cssWidth * safeDpr));
      height = Math.max(1, Math.round(cssHeight * safeDpr));
      if (canvas.width !== width || canvas.height !== height) {
        canvas.width = width;
        canvas.height = height;
      }
      gl.viewport(0, 0, width, height);
    },
    render(state) {
      if (gl.isContextLost()) return;
      gl.useProgram(program);
      gl.uniform2f(uResolution, width, height);
      gl.uniform1f(uRadius, state.ringRadius);
      gl.uniform1f(uIntensity, state.ringIntensity);
      gl.uniform1f(uIgnition, state.ignitionAlpha);
      gl.drawArrays(gl.TRIANGLES, 0, 3);
    },
    dispose() {
      if (gl.isContextLost()) return;
      gl.deleteBuffer(buffer);
      gl.deleteProgram(program);
      gl.deleteShader(vert);
      gl.deleteShader(frag);
    },
  };
}

function createCanvas2dRenderer(
  canvas: HTMLCanvasElement,
): LaunchShaderRenderer | null {
  const ctx = canvas.getContext("2d", { alpha: false });
  if (!ctx) return null;

  let width = 1;
  let height = 1;
  let safeDpr = 1;

  return {
    mode: "canvas2d",
    resize(cssWidth, cssHeight, dpr) {
      safeDpr = Math.min(Math.max(dpr || 1, 1), 2);
      width = Math.max(1, Math.round(cssWidth * safeDpr));
      height = Math.max(1, Math.round(cssHeight * safeDpr));
      if (canvas.width !== width || canvas.height !== height) {
        canvas.width = width;
        canvas.height = height;
      }
    },
    render(state) {
      const cx = width * 0.5;
      const cy = height * 0.5;
      const minDim = Math.max(Math.min(width, height), 1);
      const wedgeCount = 36;
      const wedgeStep = (Math.PI * 2) / wedgeCount;
      const spanR = Math.hypot(width, height) * 0.65;
      const waveRadius = state.ringRadius * minDim * 0.70;
      const intensity = Math.max(0, Math.min(1, state.ringIntensity));
      const outerSpread = 50 * safeDpr;
      const innerSpread = 70 * safeDpr;

      ctx.globalCompositeOperation = "source-over";
      ctx.fillStyle = PALETTE_HEX.ink;
      ctx.fillRect(0, 0, width, height);

      if (state.ignitionAlpha > 0.01) {
        const emberRadius = minDim * 0.36;
        const ember = ctx.createRadialGradient(cx, cy, 0, cx, cy, emberRadius);
        ember.addColorStop(0, rgba(PALETTE_HEX.lacquer, 0.78 * state.ignitionAlpha));
        ember.addColorStop(0.48, rgba(PALETTE_HEX.dusk, 0.3 * state.ignitionAlpha));
        ember.addColorStop(1, "rgba(0, 0, 0, 0)");
        ctx.fillStyle = ember;
        ctx.beginPath();
        ctx.arc(cx, cy, emberRadius, 0, Math.PI * 2);
        ctx.fill();
      }

      // 36 radial fluted-glass wedges radiating from the center seal.
      ctx.save();
      ctx.translate(cx, cy);

      for (let i = 0; i < wedgeCount; i += 1) {
        const a0 = -Math.PI + i * wedgeStep;
        const a1 = a0 + wedgeStep;
        const bevelAlpha = 0.28 + 0.16 * (0.5 + 0.5 * Math.sin(i * 2.3));

        ctx.save();
        ctx.beginPath();
        ctx.moveTo(0, 0);
        ctx.arc(0, 0, spanR, a0, a1);
        ctx.closePath();
        ctx.clip();

        ctx.globalCompositeOperation = "source-over";
        ctx.fillStyle = rgba(PALETTE_HEX.leather, bevelAlpha);
        ctx.fill();

        if (intensity > 0.01 && waveRadius > 4) {
          const stepOffset = (((i % 3) - 1) * 10 + Math.sin(i * 2.3) * 7) * safeDpr;
          const peakR = Math.max(24, waveRadius + stepOffset);
          const outerR = peakR + outerSpread;
          const wedgeBoost = 0.72 + 0.38 * (0.5 + 0.5 * Math.sin(i * 2.3));
          const a = Math.max(0, Math.min(1, intensity * wedgeBoost));
          const frac = (r: number) => Math.max(0, Math.min(1, r / outerR));

          ctx.globalCompositeOperation = "lighter";

          const ring = ctx.createRadialGradient(0, 0, 0, 0, 0, outerR);
          ring.addColorStop(frac(peakR - innerSpread), "rgba(0, 0, 0, 0)");
          ring.addColorStop(frac(peakR - 44 * safeDpr), rgba(PALETTE_HEX.foil, 0.16 * a));
          ring.addColorStop(frac(peakR - 28 * safeDpr), rgba(PALETTE_HEX.night, 0.46 * a));
          ring.addColorStop(frac(peakR - 14 * safeDpr), rgba(PALETTE_HEX.ether, 0.84 * a));
          ring.addColorStop(frac(peakR), rgba(PALETTE_HEX.peak, 0.96 * a));
          ring.addColorStop(frac(peakR + 10 * safeDpr), rgba(PALETTE_HEX.foil, 0.88 * a));
          ring.addColorStop(frac(peakR + 24 * safeDpr), rgba(PALETTE_HEX.dusk, 0.66 * a));
          ring.addColorStop(frac(peakR + 38 * safeDpr), rgba(PALETTE_HEX.lacquer, 0.36 * a));
          ring.addColorStop(1, "rgba(0, 0, 0, 0)");
          ctx.fillStyle = ring;
          ctx.beginPath();
          ctx.arc(0, 0, outerR, 0, Math.PI * 2);
          ctx.fill();

          const ridge = ctx.createRadialGradient(0, 0, 0, 0, 0, outerR);
          ridge.addColorStop(frac(peakR - 8 * safeDpr), "rgba(0, 0, 0, 0)");
          ridge.addColorStop(frac(peakR), rgba(PALETTE_HEX.peak, 0.56 * a));
          ridge.addColorStop(frac(peakR + 9 * safeDpr), "rgba(0, 0, 0, 0)");
          ctx.fillStyle = ridge;
          ctx.beginPath();
          ctx.arc(0, 0, outerR, 0, Math.PI * 2);
          ctx.fill();
        }

        ctx.restore();

        // Whisper-fine radial hairline between fluted wedges.
        ctx.globalCompositeOperation = "source-over";
        ctx.strokeStyle = rgba(PALETTE_HEX.bone, 0.05);
        ctx.lineWidth = Math.max(0.8, 0.8 * safeDpr);
        ctx.beginPath();
        ctx.moveTo(0, 0);
        ctx.lineTo(Math.cos(a0) * spanR, Math.sin(a0) * spanR);
        ctx.stroke();
      }
      ctx.restore();
    },
    dispose() {
      // Nothing to destroy for a 2D context.
    },
  };
}

export function createWebglLaunchRenderer(
  canvas: HTMLCanvasElement,
): LaunchShaderRenderer | null {
  return createWebglRenderer(canvas);
}

export function createCanvas2dLaunchRenderer(
  canvas: HTMLCanvasElement,
): LaunchShaderRenderer | null {
  return createCanvas2dRenderer(canvas);
}

export function createLaunchShaderRenderer(
  canvas: HTMLCanvasElement,
): LaunchShaderRenderer | null {
  const gl = createWebglRenderer(canvas);
  if (gl) return gl;
  // If WebGL claimed the canvas then failed to compile/link, getContext("2d")
  // on the SAME canvas returns null; callers should pass a fresh canvas for 2D.
  return createCanvas2dRenderer(canvas);
}
