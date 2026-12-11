import { json } from "@remix-run/node";
import type { LoaderFunctionArgs } from "@remix-run/node";
import { fetchRadioBrowserCatalogSnapshot } from "~/services/radioBrowser/catalogSnapshot";
import { findStations, parseFindInput } from "~/services/catalog/findStations.server";

export async function loader({ request }: LoaderFunctionArgs) {
  const input = parseFindInput(new URL(request.url).searchParams);
  if ("error" in input) return json(input, { status: 400, headers: { "Cache-Control": "no-store" } });
  try {
    const snapshot = await fetchRadioBrowserCatalogSnapshot();
    return json({ stations: findStations(snapshot.stations, input) }, {
      headers: { "Cache-Control": "public, max-age=30, s-maxage=60, stale-while-revalidate=300" },
    });
  } catch {
    return json({ error: "station catalog is temporarily unavailable" }, { status: 503, headers: { "Cache-Control": "no-store" } });
  }
}
