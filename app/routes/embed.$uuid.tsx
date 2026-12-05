import { json, type LoaderFunctionArgs, type MetaFunction } from "@remix-run/node";
import { useLoaderData } from "@remix-run/react";
import { EmbedPlayer } from "~/components/embed/EmbedPlayer";
import { BRAND } from "~/constants/brand";
import { isStationUuid, lookupStation } from "~/services/station/lookup.server";
import type { Station } from "~/types/radio";

/** Chromeless iframe route: renders without SiteBar, dock, or Keeper. */
export const handle = { embed: true, socialCard: true };

export async function loader({ request, params }: LoaderFunctionArgs) {
  const uuid = (params.uuid ?? "").trim();
  if (!isStationUuid(uuid)) throw new Response("Not Found", { status: 404 });
  const station = await lookupStation(uuid).catch(() => null);
  if (!station) throw new Response("Not Found", { status: 404 });
  const origin = new URL(request.url).origin;
  return json(
    { station, origin },
    {
      headers: {
        "Cache-Control": "public, max-age=60, s-maxage=600",
      },
    }
  );
}

export const meta: MetaFunction<typeof loader> = ({ data }) => {
  if (!data) return [{ title: BRAND.name }];
  const { station, origin } = data;
  const pageUrl = `${origin}/t/${encodeURIComponent(station.uuid)}`;
  return [
    { title: `${station.name} · ${BRAND.name}` },
    { name: "robots", content: "noindex" },
    {
      tagName: "link",
      rel: "alternate",
      type: "application/json+oembed",
      href: `${origin}/api/oembed?url=${encodeURIComponent(pageUrl)}`,
      title: `${station.name} · ${BRAND.name}`,
    },
  ];
};

export default function EmbedStationRoute() {
  const { station, origin } = useLoaderData<typeof loader>();
  const typedStation = station as unknown as Station;
  return (
    <EmbedPlayer
      station={typedStation}
      elsewhereHref={`${origin}/t/${encodeURIComponent(typedStation.uuid)}`}
    />
  );
}

export function ErrorBoundary() {
  return (
    <main className="ew-embed" aria-label="Station unavailable">
      <div className="ew-embed-card">
        <div className="ew-embed-meta">
          <p className="ew-embed-name">Station unavailable</p>
          <p className="ew-embed-sub">This station is not on the board right now.</p>
        </div>
        <a
          className="ew-embed-link"
          href="https://elsewheremusic.com/"
          target="_blank"
          rel="noopener noreferrer"
        >
          {"Elsewhere \u2197\uFE0E"}
        </a>
      </div>
    </main>
  );
}
