// Minimal Radio Browser client with mirror fallback and simple JSON fetch helper
// Docs: https://api.radio-browser.info
import { createDeadline } from "~/server/http/deadline";
import { readBoundedBody } from "~/server/http/boundedBody";

type Json = unknown;

type RbFetchOptions = {
  softFail?: boolean;
  timeoutMs?: number;
  maxBytes?: number;
};

type MirrorFailure = {
  base: string;
  reason: string;
};

// Prefer a few known mirrors; order loosely by reliability/geo spread.
const MIRRORS = [
  "https://de1.api.radio-browser.info",
  "https://nl1.api.radio-browser.info",
  "https://at1.api.radio-browser.info",
  "https://de2.api.radio-browser.info",
  "https://fi1.api.radio-browser.info",
  "https://fr1.api.radio-browser.info",
  "https://gb1.api.radio-browser.info",
  "https://us1.api.radio-browser.info",
  "https://all.api.radio-browser.info",
  "https://api.radio-browser.info",
] as const;

const DEFAULT_TIMEOUT_MS = 5000;
const CACHED_TIMEOUT_MS = 2500;
const DEFAULT_MAX_JSON_BYTES = 4 * 1024 * 1024;

let cachedBase: string | null = null;

function isServer(): boolean {
  return typeof window === "undefined";
}

function withHeaders(init?: RequestInit): RequestInit {
  if (!isServer()) return init ?? {};
  // User-Agent cannot be set in the browser; only add on server-side fetch.
  const headers = new Headers(init?.headers);
  if (!headers.has("User-Agent")) {
    headers.set("User-Agent", "radio-passport/1.0 (+dev)");
  }
  return { ...init, headers };
}

async function tryFetchJson<T extends Json>(
  base: string,
  path: string,
  init: RequestInit | undefined,
  timeoutMs: number,
  maxBytes: number,
): Promise<{ data: T | null; failure?: MirrorFailure }> {
  const deadline = createDeadline(timeoutMs);
  try {
    const url = `${base}${path}`;
    const res = await deadline.response(fetch(url, withHeaders(init)));
    if (!res.ok) {
      void res.body?.cancel().catch(() => {});
      return {
        data: null,
        failure: { base, reason: `HTTP ${res.status} for ${path}` },
      };
    }
    const ct = res.headers.get("content-type") ?? "";
    // Relaxed check: just ensure it's not HTML error page
    if (ct.includes("text/html")) {
      void res.body?.cancel().catch(() => {});
      return {
        data: null,
        failure: { base, reason: `Unexpected content-type ${ct || "unknown"}` },
      };
    }
    const bytes = await readBoundedBody(res, maxBytes, deadline.wait);
    if (!bytes) return { data: null, failure: { base, reason: "Missing or oversized JSON response" } };
    return { data: JSON.parse(new TextDecoder().decode(bytes)) as T };
  } catch (err) {
    return {
      data: null,
      failure: {
        base,
        reason: err instanceof Error ? err.name : "Connection error",
      },
    };
  } finally {
    deadline.close();
  }
}

function logRadioBrowserFailure(path: string, failures: MirrorFailure[]) {
  if (typeof window !== "undefined") return;
  if (process.env.NODE_ENV === "production") return;
  if (!failures.length) return;

  const summary = failures
    .slice(0, 4)
    .map((entry) => `${entry.base.replace(/^https?:\/\//, "")}: ${entry.reason}`)
    .join(" | ");

  console.warn(`[RadioBrowser] All mirrors failed for ${path}. ${summary}`);
}

/**
 * Fetch JSON from Radio Browser mirrors with fallback and in-process base URL cache.
 * @param path Path beginning with '/' such as '/json/countries'
 */
export async function rbFetchJson<T extends Json>(
  path: string,
  init?: RequestInit
): Promise<T>;
export async function rbFetchJson<T extends Json>(
  path: string,
  init: RequestInit | undefined,
  options: RbFetchOptions & { softFail: true }
): Promise<T | null>;
export async function rbFetchJson<T extends Json>(
  path: string,
  init?: RequestInit,
  options?: RbFetchOptions
): Promise<T | null> {
  const timeoutMs = options?.timeoutMs ?? DEFAULT_TIMEOUT_MS;
  const maxBytes = options?.maxBytes ?? DEFAULT_MAX_JSON_BYTES;
  const failures: MirrorFailure[] = [];
  const preferred = cachedBase;
  const mirrors = preferred ? [preferred, ...MIRRORS.filter((base) => base !== preferred)] : MIRRORS;
  const stopAt = Date.now() + timeoutMs + 2 * DEFAULT_TIMEOUT_MS;

  for (const base of mirrors) {
    const remaining = stopAt - Date.now();
    if (remaining <= 0 || init?.signal?.aborted) break;
    const attemptMs = base === preferred && timeoutMs === DEFAULT_TIMEOUT_MS ? CACHED_TIMEOUT_MS : timeoutMs;
    const result = await tryFetchJson<T>(base, path, init, Math.min(attemptMs, remaining), maxBytes);
    if (result.data) {
      cachedBase = base;
      return result.data;
    }
    if (result.failure) failures.push(result.failure);
    if (base === preferred && cachedBase === preferred) cachedBase = null;
  }

  if (options?.softFail) return null;

  logRadioBrowserFailure(path, failures);

  throw new Error(`RadioBrowser fetch failed for path: ${path}`);
}
