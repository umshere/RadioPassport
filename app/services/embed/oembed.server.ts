import { BRAND } from "~/constants/brand";
import { ticketImagePath, ticketPlace } from "~/components/share/ticketModel";
import { isStationUuid } from "~/services/station/lookup.server";
import type { Station } from "~/types/radio";

export const DEFAULT_EMBED_WIDTH = 480;
export const DEFAULT_EMBED_HEIGHT = 120;
export const MIN_EMBED_WIDTH = 280;
export const MAX_EMBED_WIDTH = 640;
export const MIN_EMBED_HEIGHT = 96;
export const MAX_EMBED_HEIGHT = 240;

export interface OEmbedRichResponse {
  version: "1.0";
  type: "rich";
  provider_name: string;
  provider_url: string;
  title: string;
  width: number;
  height: number;
  thumbnail_url: string;
  thumbnail_width: number;
  thumbnail_height: number;
  html: string;
}

function isAllowedEmbedHost(hostname: string): boolean {
  const host = hostname.toLowerCase();
  return (
    host === "elsewheremusic.com" ||
    host === "www.elsewheremusic.com" ||
    host === "radiopassport.art" ||
    host === "www.radiopassport.art" ||
    host === "localhost" ||
    host === "127.0.0.1" ||
    host.endsWith(".vercel.app")
  );
}

/**
 * Extracts a station UUID from a shareable Elsewhere URL:
 * /t/<uuid>, /embed/<uuid>, /?tune=<uuid>, or /listen?tune=<uuid>.
 */
export function extractEmbedStationUuid(rawUrl: string): string | null {
  let parsed: URL;
  try {
    parsed = new URL(rawUrl);
  } catch {
    return null;
  }

  if (parsed.protocol !== "https:" && parsed.protocol !== "http:") return null;
  if (!isAllowedEmbedHost(parsed.hostname)) return null;

  const pathMatch = parsed.pathname.match(/^\/(?:t|embed)\/([^/]+)\/?$/i);
  if (pathMatch?.[1]) {
    const candidate = decodeURIComponent(pathMatch[1]).trim();
    return isStationUuid(candidate) ? candidate : null;
  }

  if (parsed.pathname === "/" || parsed.pathname === "/listen") {
    const tune = parsed.searchParams.get("tune")?.trim() ?? "";
    return isStationUuid(tune) ? tune : null;
  }

  return null;
}

export function clampEmbedSize(
  raw: string | null,
  fallback: number,
  _min: number,
  max: number
): number {
  if (!raw) return fallback;
  const parsed = Number.parseInt(raw, 10);
  if (!Number.isFinite(parsed) || parsed <= 0) return fallback;
  // oEmbed 1.0 requires returned dimensions never exceed maxwidth / maxheight.
  return Math.min(parsed, max);
}

function escapeHtmlAttr(value: string): string {
  return value
    .replace(/&/g, "&amp;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;");
}

export function buildEmbedIframeHtml({
  origin,
  uuid,
  title,
  width,
  height,
}: {
  origin: string;
  uuid: string;
  title: string;
  width: number;
  height: number;
}): string {
  const src = `${origin}/embed/${encodeURIComponent(uuid)}`;
  return `<iframe src="${escapeHtmlAttr(src)}" width="${width}" height="${height}" frameborder="0" allow="autoplay" loading="lazy" title="${escapeHtmlAttr(title)}"></iframe>`;
}

export function buildOEmbedResponse({
  origin,
  station,
  width,
  height,
}: {
  origin: string;
  station: Pick<Station, "uuid" | "name" | "city" | "state" | "country">;
  width: number;
  height: number;
}): OEmbedRichResponse {
  const place = ticketPlace(station);
  const title = place ? `${station.name} — ${place} · ${BRAND.name}` : `${station.name} · ${BRAND.name}`;
  return {
    version: "1.0",
    type: "rich",
    provider_name: BRAND.name,
    provider_url: "https://elsewheremusic.com",
    title,
    width,
    height,
    thumbnail_url: `${origin}${ticketImagePath(station.uuid)}`,
    thumbnail_width: 1200,
    thumbnail_height: 630,
    html: buildEmbedIframeHtml({ origin, uuid: station.uuid, title, width, height }),
  };
}
