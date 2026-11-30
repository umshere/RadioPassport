import { json, type LoaderFunctionArgs, type MetaFunction } from "@remix-run/node";
import { useLoaderData } from "@remix-run/react";
import { BRAND } from "~/constants/brand";
import { ArtistPoster } from "~/components/artist/ArtistPoster";
import { artistPath } from "~/components/artist/artistPage";
import { findArtistRoute, loadArtistPage } from "~/services/artist/artistPage.server";

export async function loader({ params }: LoaderFunctionArgs) {
  const route = findArtistRoute(params.id ?? "");
  if (!route) throw new Response("Not Found", { status: 404 });
  const data = await loadArtistPage(route);
  // The live pool behind "their sound" moves within minutes; the rest is stable.
  return json(data, { headers: { "Cache-Control": "public, max-age=0, s-maxage=300, stale-while-revalidate=600" } });
}

export const meta: MetaFunction<typeof loader> = ({ data }) => {
  if (!data) return [{ title: BRAND.name }];
  const name = data.route.label;
  const description = `${name}, live: a station given to their music, on ${BRAND.name}.`;
  return [
    { title: `${name} · ${BRAND.name}` },
    { name: "description", content: description },
    { property: "og:title", content: `${name} · ${BRAND.name}` },
    { property: "og:description", content: description },
    { property: "og:url", content: `https://elsewheremusic.com${artistPath(data.route.id)}` },
    { tagName: "link", rel: "canonical", href: `https://elsewheremusic.com${artistPath(data.route.id)}` },
  ];
};

export default function ArtistRoute() {
  const { route } = useLoaderData<typeof loader>();
  // One artist to the next by a link: a fresh page, so nothing of the last one stays.
  return <ArtistPoster key={route.id} />;
}
