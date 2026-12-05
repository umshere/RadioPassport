import { json, type LoaderFunctionArgs } from "@remix-run/node";
import {
  buildOEmbedResponse,
  clampEmbedSize,
  DEFAULT_EMBED_HEIGHT,
  DEFAULT_EMBED_WIDTH,
  extractEmbedStationUuid,
  MAX_EMBED_HEIGHT,
  MAX_EMBED_WIDTH,
  MIN_EMBED_HEIGHT,
  MIN_EMBED_WIDTH,
} from "~/services/embed/oembed.server";
import { lookupStation } from "~/services/station/lookup.server";

const CORS_HEADERS = {
  "Access-Control-Allow-Origin": "*",
};

/**
 * GET /api/oembed?url=...&format=json&maxwidth=...&maxheight=...
 * Standard oEmbed 1.0 JSON endpoint for Elsewhere station links.
 */
export async function loader({ request }: LoaderFunctionArgs) {
  const reqUrl = new URL(request.url);
  const format = (reqUrl.searchParams.get("format") ?? "json").trim().toLowerCase();
  if (format !== "json") {
    return json(
      { error: "Only JSON oEmbed responses are supported." },
      { status: 501, headers: CORS_HEADERS }
    );
  }

  const targetUrl = reqUrl.searchParams.get("url")?.trim() ?? "";
  const uuid = extractEmbedStationUuid(targetUrl);
  if (!uuid) {
    return json(
      { error: "Provide a valid Elsewhere station URL." },
      { status: 400, headers: CORS_HEADERS }
    );
  }

  const station = await lookupStation(uuid).catch(() => null);
  if (!station) {
    return json({ error: "Station not found." }, { status: 404, headers: CORS_HEADERS });
  }

  const width = clampEmbedSize(
    reqUrl.searchParams.get("maxwidth"),
    DEFAULT_EMBED_WIDTH,
    MIN_EMBED_WIDTH,
    MAX_EMBED_WIDTH
  );
  const height = clampEmbedSize(
    reqUrl.searchParams.get("maxheight"),
    DEFAULT_EMBED_HEIGHT,
    MIN_EMBED_HEIGHT,
    MAX_EMBED_HEIGHT
  );

  const payload = buildOEmbedResponse({
    origin: reqUrl.origin,
    station,
    width,
    height,
  });

  return json(payload, {
    headers: {
      ...CORS_HEADERS,
      "Cache-Control": "public, max-age=300, s-maxage=600",
    },
  });
}
