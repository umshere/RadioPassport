// TEMPORARY scouting route for picking stations for new sounds. Removed before merge.
import { json, type LoaderFunctionArgs } from "@remix-run/node";
import { rbFetchJson } from "~/utils/radioBrowser";
import { normalizeStations } from "~/utils/stations";
import { probeShelfStations } from "~/server/stations/probe";

type Raw = { stationuuid: string; name: string; country: string; countrycode: string; tags: string; clickcount: number; codec: string; bitrate: number; lastcheckok: number };

export async function loader({ request }: LoaderFunctionArgs) {
  const url = new URL(request.url);
  const tag = url.searchParams.get("tag") ?? "";
  const uuids = url.searchParams.get("uuids") ?? "";
  const limit = Math.min(Number(url.searchParams.get("limit") ?? 40), 80);
  const path = uuids
    ? `/json/stations/byuuid?uuids=${encodeURIComponent(uuids)}`
    : `/json/stations/search?tag=${encodeURIComponent(tag)}&hidebroken=true&order=clickcount&reverse=true&limit=${limit}&has_geo_info=true`;
  const raw = ((await rbFetchJson<unknown>(path, { cache: "no-store" }, { softFail: true })) ?? []) as Raw[];
  const stations = normalizeStations(raw as unknown as Parameters<typeof normalizeStations>[0]);
  const probed = await probeShelfStations(stations, stations.length);
  const byId = new Map(probed.map((s) => [s.uuid, s.probeStatus]));
  const rows = raw.map((r) => `${byId.get(r.stationuuid) ?? "?"}\t${r.clickcount}\t${r.countrycode}\t${r.stationuuid}\t${r.name.slice(0, 60)}\t${r.tags.slice(0, 80)}`);
  return new Response(rows.join("\n"), { headers: { "Content-Type": "text/plain; charset=utf-8", "Cache-Control": "no-store" } });
}
