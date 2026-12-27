import { createTokenBucket } from "../../app/services/keeper/rateLimit.server";

const probe = createTokenBucket({ capacity: 24, refillPerHour: 240 });
const metadata = createTokenBucket({ capacity: 60, refillPerHour: 1200 });
const usage = createTokenBucket({ capacity: 60, refillPerHour: 600 });
const roomCreation = createTokenBucket({ capacity: 12, refillPerHour: 60 });
const roomUpdates = createTokenBucket({ capacity: 40, refillPerHour: 900 });
const catalog = createTokenBucket({ capacity: 20, refillPerHour: 240 });

export function isPublicOembed(path: string): boolean {
  return path === "/api/oembed" || path === "/oembed";
}

export function apiPolicyResponse(request: Request): Response | null {
  const url = new URL(request.url);
  let path: string;
  try {
    path = decodeURIComponent(url.pathname).replace(/\/+$/, "");
  } catch {
    return null;
  }

  const bucket =
    path === "/api/stations/probe" ? probe :
    path === "/api/now-playing" ? metadata :
    path === "/api/usage" ? usage :
    path === "/api/listen-room" ? roomCreation :
    path.startsWith("/api/listen-room/") ? roomUpdates :
    path === "/api/radio-catalog" || path === "/api/atlas/expand" ? catalog :
    null;
  if (!bucket) return null;

  // Browsers supply Origin on cross-origin CORS requests and WebSocket
  // handshakes. Native clients can legitimately omit it.
  const origin = request.headers.get("origin");
  if ((origin !== null && origin !== url.origin) || request.headers.get("sec-fetch-site") === "cross-site") {
    return Response.json({ error: "origin_not_allowed" }, {
      status: 403,
      headers: { "Cache-Control": "no-store" },
    });
  }

  const key = request.headers.get("cf-connecting-ip") || "anonymous";
  const { ok, retryAfterMs } = bucket.take(key);
  if (ok) return null;
  return Response.json({ error: "rate_limited" }, {
    status: 429,
    headers: {
      "Cache-Control": "no-store",
      "Retry-After": String(Math.ceil(retryAfterMs / 1000)),
    },
  });
}
