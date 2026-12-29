/**
 * The home, rendered once per ship by scripts/snapshot-home.mjs and handed out
 * as a file. Rendering it per visit costs 300-650 ms of CPU; the Workers Free
 * plan allows 10 ms and answers the rest with error 1102.
 *
 * There is a copy for every UTC hour (the first paint shows that hour) and a few
 * deals of the board per hour, so a reload can still land somewhere else.
 */
export const SNAPSHOT_DEALS = 3;
const DIR = "/_snapshots";
export const HOME_DATA_ROUTES_SEARCH = "?_routes=routes%2F_index";

/** Link decoration the page never reads; any other parameter needs the live page. */
const TRACKING = /^(utm_[a-z_]+|fbclid|gclid|igshid|mc_cid|mc_eid|ref)$/;

export type HomeSnapshot = { path: string; contentType: string; remix: boolean };

/** Which saved copy answers this request; null when it has to be rendered. */
export function homeSnapshotFor(request: Request, now: number, random: number): HomeSnapshot | null {
  if (request.method !== "GET" && request.method !== "HEAD") return null;
  const url = new URL(request.url);
  const deal = Math.min(SNAPSHOT_DEALS - 1, Math.floor(random * SNAPSHOT_DEALS));

  if (url.pathname === "/_root.data") {
    const kind = url.search === "" ? "root" : url.search === HOME_DATA_ROUTES_SEARCH ? "index" : null;
    return kind && { path: `${DIR}/${kind}-${deal}.snap`, contentType: "text/x-script", remix: true };
  }
  if (url.pathname !== "/") return null;

  const params = [...url.searchParams];
  // Installed Android builds read the home (and the Atlas countries) from here.
  if (
    params.length === 1 && url.searchParams.get("_data") === "routes/_index" &&
    request.headers.get("User-Agent")?.startsWith("ElsewhereAndroid/")
  ) {
    return { path: `${DIR}/android-${deal}.snap`, contentType: "application/json; charset=utf-8", remix: true };
  }
  if (!params.every(([key]) => TRACKING.test(key))) return null;
  const hour = String(new Date(now).getUTCHours()).padStart(2, "0");
  return { path: `${DIR}/home-${hour}-${deal}.snap`, contentType: "text/html; charset=utf-8", remix: false };
}

/** The saved response, or null to fall through to the live render. */
export async function serveHomeSnapshot(
  request: Request,
  assets: { fetch(request: Request): Promise<Response> },
): Promise<Response | null> {
  const snapshot = homeSnapshotFor(request, Date.now(), Math.random());
  if (!snapshot) return null;
  try {
    // A clean request: the visitor's validators and ranges are not for this file.
    const file = await assets.fetch(new Request(new URL(snapshot.path, request.url), { method: request.method }));
    if (file.status !== 200) return null;
    const headers = new Headers({
      "Content-Type": snapshot.contentType,
      "Cache-Control": "private, no-store",
      "X-Elsewhere-Snapshot": "1",
    });
    if (snapshot.remix) headers.set("X-Remix-Response", "yes");
    return new Response(file.body, { status: 200, headers });
  } catch {
    return null;
  }
}
