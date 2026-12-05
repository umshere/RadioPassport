import type { LoaderFunctionArgs } from "@remix-run/node";
import { ticketParamUuid, ticketPlace } from "~/components/share/ticketModel";
import { castArtName, castArtPlaceLine, fetchStationLogo } from "~/services/cast/castArtSource.server";
import { isStationUuid, lookupStation } from "~/services/station/lookup.server";
import { loadTicketAssets, toDataUri } from "~/services/ticket/ticketAssets.server";

export const CAST_ART_FALLBACK = "/icons/artwork-512.png";

let sealCache: { origin: string; seal: Promise<string | null> } | null = null;

function loadSeal(origin: string) {
  if (sealCache?.origin === origin) return sealCache.seal;
  const seal = fetch(new URL(CAST_ART_FALLBACK, origin))
    .then(async (res) => (res.ok ? toDataUri(await res.arrayBuffer()) : null))
    .catch(() => null);
  sealCache = { origin, seal };
  return seal;
}

/**
 * The plain Elsewhere artwork. Never kept by a cache: a TV that asks again a
 * moment later (or the phone's warm-up fetch) should get the station's card.
 */
function fallback() {
  return new Response(null, {
    status: 302,
    headers: { Location: CAST_ART_FALLBACK, "Cache-Control": "no-store" },
  });
}

/**
 * GET /cast-art/<uuid>.png — what a TV shows while Elsewhere casts this
 * station: 1280×720, the station's logo (or the seal) inside Elsewhere's
 * gold ring, its name and its place under it. Nothing on it goes stale while it plays
 * (no clock, no song). Any trouble: the plain Elsewhere artwork.
 */
export async function loader({ request, params }: LoaderFunctionArgs) {
  const url = new URL(request.url);
  const uuid = ticketParamUuid(params.uuid);
  if (!isStationUuid(uuid)) return fallback();
  try {
    const station = await lookupStation(uuid);
    if (!station) return fallback();
    const [assets, seal, logo, { renderCastArtPng }] = await Promise.all([
      loadTicketAssets(url.origin),
      loadSeal(url.origin),
      fetchStationLogo(station.favicon),
      import("~/services/cast/castArt.server"),
    ]);
    const png = await renderCastArtPng(
      {
        name: castArtName(station.name || ""),
        placeLine: castArtPlaceLine(ticketPlace(station), station.country || ""),
        logo,
        seal,
      },
      { fonts: assets.fonts, seal },
    );
    return new Response(new Uint8Array(png), {
      status: 200,
      headers: {
        "Content-Type": "image/png",
        "Content-Length": String(png.length),
        "Cache-Control": "public, max-age=86400, s-maxage=86400, stale-while-revalidate=604800",
      },
    });
  } catch (error) {
    console.error(JSON.stringify({ castArt: "render_failed", uuid, message: String(error) }));
    return fallback();
  }
}
