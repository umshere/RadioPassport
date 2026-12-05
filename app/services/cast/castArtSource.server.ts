import { shortCountry } from "~/components/radio-passport/StationRow";

/**
 * What goes onto the cast artwork, gathered without the image engine so the
 * route stays light until it draws: the place line and the station's logo.
 */

/** Latin letters only: the plain text path has no shaping engine, and tofu is worse than nothing. */
export function castArtSafeText(value: string): boolean {
  return /^[\p{Script=Latin}\p{N}\p{Zs}.,:;'’"!?()&+#@\-–—·/|\[\]…]*$/u.test(value);
}

function tidy(value: string) {
  return value.replace(/\s+/g, " ").replace(/^[\s,.;:·|\-–—]+|[\s,.;:·|\-–—]+$/g, "").trim();
}

const NAME_MAX = 52;

/** The station's name as the card prints it: tidied, and cut at a word past 52 letters (two lines at most). */
export function castArtName(name: string): string {
  const clean = tidy(name);
  if (clean.length <= NAME_MAX) return clean;
  const cut = clean.slice(0, NAME_MAX);
  const space = cut.lastIndexOf(" ");
  return `${(space > 24 ? cut.slice(0, space) : cut).replace(/[\s,.;:·|&@#\-–—]+$/, "")}…`;
}

/** Bigger for short names; long ones step down and may take two lines in the 500px column. */
export function castArtNameSize(name: string): number {
  const n = name.length;
  if (n <= 18) return 50;
  if (n <= 26) return 42;
  if (n <= 36) return 36;
  return 30;
}

const PLACE_MAX = 34;

/** Long directory names the row helper doesn't shorten yet. */
const LONG_COUNTRY: Record<string, string> = {
  "united kingdom of great britain and northern ireland": "UK",
  "plurinational state of bolivia": "Bolivia",
  "bolivarian republic of venezuela": "Venezuela",
  "democratic people's republic of korea": "North Korea",
  "lao people's democratic republic": "Laos",
};

function countryOnCard(country: string) {
  const bare = tidy(country).replace(/^the\s+/i, "");
  return LONG_COUNTRY[bare.toLowerCase()] ?? tidy(shortCountry(bare));
}

/**
 * "DUBAI · UAE": the place, then the country the way a row writes it, never
 * cut mid-word. Too long together, the country alone; unknown, LIVE ELSEWHERE.
 */
export function castArtPlaceLine(place: string, country: string): string {
  const where = tidy(place);
  const nation = countryOnCard(country);
  const parts = [where, nation].filter(
    (part, index, all) => part && castArtSafeText(part) && all.findIndex((p) => p.toLowerCase() === part.toLowerCase()) === index,
  );
  if (!parts.length) return "LIVE ELSEWHERE";
  const both = parts.join(" · ").toUpperCase();
  if (both.length <= PLACE_MAX || parts.length === 1) return both.length <= PLACE_MAX ? both : "LIVE ELSEWHERE";
  const alone = parts[parts.length - 1]!.toUpperCase();
  return alone.length <= PLACE_MAX ? alone : "LIVE ELSEWHERE";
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
