import { json, type LoaderFunctionArgs } from "@remix-run/node";
import { BRAND } from "~/constants/brand";
import { HOME_NO_STORE, loadAtlasCountries, loadHomeBoard } from "~/services/home/homeBoard.server";
import { AtlasPage } from "~/pages/AtlasPage";

export const meta = () => [
  { title: `Atlas · ${BRAND.name}` },
  {
    name: "description",
    content: "Every country with a live radio catalog. Pick one and hear what is on air there right now.",
  },
  { tagName: "link", rel: "canonical", href: "https://elsewheremusic.com/atlas" },
  { property: "og:title", content: `Atlas · ${BRAND.name}` },
  { property: "og:url", content: "https://elsewheremusic.com/atlas" },
];

/** Moving between countries changes only the query string: keep the catalog. */
export function shouldRevalidate({
  currentUrl,
  nextUrl,
  defaultShouldRevalidate,
}: {
  currentUrl: URL;
  nextUrl: URL;
  defaultShouldRevalidate: boolean;
}) {
  if (currentUrl.pathname === nextUrl.pathname) return false;
  return defaultShouldRevalidate;
}

export async function loader(_args: LoaderFunctionArgs) {
  const [{ stations }, countries] = await Promise.all([loadHomeBoard(), loadAtlasCountries()]);
  return json({ countries, stations }, { headers: HOME_NO_STORE });
}

export default function AtlasRoute() {
  return <AtlasPage />;
}
