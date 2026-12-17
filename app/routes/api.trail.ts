import { json, type ActionFunctionArgs, type LoaderFunctionArgs } from "@remix-run/node";
import { readTrail, recordTrail } from "~/services/keeper/trail.server";
import { isStationUuid } from "~/services/station/lookup.server";

const BODY_MAX = 512;

/** GET /api/trail?from=<uuid> — top anonymous next-station IDs after `from`. */
export async function loader({ request }: LoaderFunctionArgs) {
  const from = new URL(request.url).searchParams.get("from");
  const stations = isStationUuid(from) ? await readTrail(from, 5) : [];
  return json(
    { stations },
    { headers: { "Cache-Control": "public, max-age=120" } },
  );
}

/** POST /api/trail — record an anonymous station-to-station transition. */
export async function action({ request }: ActionFunctionArgs) {
  if (request.method !== "POST") {
    return new Response(null, { status: 405 });
  }
  if (request.headers.get("dnt") === "1") {
    return new Response(null, { status: 204 });
  }
  const length = Number(request.headers.get("content-length") ?? 0);
  if (length > BODY_MAX) {
    return new Response(null, { status: 204 });
  }
  try {
    const text = await request.text();
    if (text.length > BODY_MAX) return new Response(null, { status: 204 });
    const body = JSON.parse(text) as { from?: unknown; to?: unknown };
    await recordTrail(body?.from, body?.to);
  } catch {
    // Bad JSON or network errors never surface to the listener.
  }
  return new Response(null, { status: 204 });
}
