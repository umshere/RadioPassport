import { json, type LoaderFunctionArgs, type MetaFunction } from "@remix-run/node";
import { BRAND } from "~/constants/brand";
import { GenreSky } from "~/components/genre/GenreSky";
import { genreBySlug, genrePath } from "~/components/genre/genrePage";
import { loadGenrePage } from "~/services/genre/genrePage.server";

export async function loader({ params }: LoaderFunctionArgs) {
  const genre = genreBySlug(params.slug ?? "");
  if (!genre) throw new Response("Not Found", { status: 404 });
  const data = await loadGenrePage(genre);
  // The live pool moves within minutes; the page follows it.
  return json(data, { headers: { "Cache-Control": "public, max-age=0, s-maxage=300, stale-while-revalidate=600" } });
}

export const meta: MetaFunction<typeof loader> = ({ data }) => {
  if (!data) return [{ title: BRAND.name }];
  const name = data.genre.name;
  const description = `${name}, live now on ${BRAND.name}: every station a light at its own hour.`;
  const url = `https://elsewheremusic.com${genrePath(data.genre.slug)}`;
  return [
    { title: `${name} · ${BRAND.name}` },
    { name: "description", content: description },
    { property: "og:title", content: `${name} · ${BRAND.name}` },
    { property: "og:description", content: description },
    { property: "og:url", content: url },
    { tagName: "link", rel: "canonical", href: url },
  ];
};

export default function GenreRoute() {
  return <GenreSky />;
}
