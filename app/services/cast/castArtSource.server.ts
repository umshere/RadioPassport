/**
 * What goes onto the cast artwork, gathered without the image engine so the
 * route stays light until it draws: the place line and the station's logo.
 */

/** Latin letters only: the art carries no shaping engine, and tofu is worse than nothing. */
export function castArtSafeText(value: string): boolean {
  return /^[\p{Script=Latin}\p{N}\s.,'’()&\-·/]*$/u.test(value);
}

export function castArtPlaceLine(place: string, country: string): string {
  const parts = [place, country]
    .map((part) => part.trim())
    .filter((part, index, all) => part && castArtSafeText(part) && all.indexOf(part) === index);
  if (!parts.length) return "LIVE ELSEWHERE";
  const line = `LIVE FROM ${parts.join(" · ")}`.toUpperCase();
  return line.length > 44 ? `${line.slice(0, 43).trimEnd()}…` : line;
}

/* ---------- fetching a station's logo, carefully ---------- */

const LOGO_MAX_BYTES = 1_500_000;
const LOGO_TIMEOUT_MS = 3500;

/** Directory records can point anywhere; the server only fetches public HTTPS hosts. */
export function isFetchableLogoUrl(raw: string | null | undefined): boolean {
  if (!raw) return false;
  let url: URL;
  try {
    url = new URL(raw.trim().replace(/^http:\/\//i, "https://"));
  } catch {
    return false;
  }
  if (url.protocol !== "https:" || url.username || url.password) return false;
  if (url.port && url.port !== "443") return false;
  const host = url.hostname.toLowerCase();
  if (!host.includes(".") || host === "localhost") return false;
  if (/\.(local|internal|localhost|lan|home|corp)$/.test(host)) return false;
  // IP literals: never. A real logo lives on a named host.
  if (/^\d{1,3}(?:\.\d{1,3}){3}$/.test(host) || host.startsWith("[")) return false;
  return true;
}

/** PNG or JPEG only (what satori draws), sniffed from the bytes, not the header. */
export function sniffLogoType(bytes: Uint8Array): "image/png" | "image/jpeg" | null {
  if (bytes.length > 8 && bytes[0] === 0x89 && bytes[1] === 0x50 && bytes[2] === 0x4e && bytes[3] === 0x47) {
    return "image/png";
  }
  if (bytes.length > 3 && bytes[0] === 0xff && bytes[1] === 0xd8 && bytes[2] === 0xff) return "image/jpeg";
  return null;
}

export async function fetchStationLogo(raw: string | null | undefined, fetcher: typeof fetch = fetch): Promise<string | null> {
  if (!isFetchableLogoUrl(raw)) return null;
  const url = raw!.trim().replace(/^http:\/\//i, "https://");
  // A slow logo host gives up its place; the seal stands alone (Promise.race, never abort()).
  let timer: ReturnType<typeof setTimeout> | undefined;
  const late = new Promise<null>((resolve) => {
    timer = setTimeout(() => resolve(null), LOGO_TIMEOUT_MS);
  });
  const load = (async () => {
    // No redirects: a public URL must not bounce the server somewhere private.
    const res = await fetcher(url, { redirect: "error" });
    if (!res.ok) return null;
    const length = Number(res.headers.get("content-length") ?? "0");
    if (length > LOGO_MAX_BYTES) return null;
    const bytes = new Uint8Array(await res.arrayBuffer());
    if (bytes.byteLength > LOGO_MAX_BYTES) return null;
    const type = sniffLogoType(bytes);
    if (!type) return null;
    return `data:${type};base64,${Buffer.from(bytes).toString("base64")}`;
  })().catch(() => null);
  try {
    return await Promise.race([load, late]);
  } finally {
    clearTimeout(timer);
  }
}
