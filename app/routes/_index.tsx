import { json, redirect, type LoaderFunctionArgs } from "@remix-run/node";
import { BRAND } from "~/constants/brand";
import { HOME_NO_STORE, loadAtlasCountries, loadHomeBoard } from "~/services/home/homeBoard.server";
import { loadCuratedStations } from "~/services/genre/curatedSounds.server";
import { homeShelfData } from "~/services/home/homeShelves.server";
import { homeGenreTiles } from "~/services/genre/genrePage.server";
import { homeLocalSounds } from "~/data/regionalTraditions";
import { HomeRedesign } from "~/pages/HomeRedesign";

const LD = {
  "@context": "https://schema.org",
  "@graph": [
    {
      "@type": "WebSite",
      "@id": "https://elsewheremusic.com/#site",
      name: "Elsewhere",
      url: "https://elsewheremusic.com/",
      description: "Live radio from someone else's now. Land in a city, stay long enough to be stamped.",
      inLanguage: "en",
    },
    {
      "@type": "WebApplication",
      name: "Elsewhere",
      url: "https://elsewheremusic.com/",
      applicationCategory: "MultimediaApplication",
      operatingSystem: "Any (web browser)",
      description:
        "Live radio from cities that are awake without you. Pick a place on the globe, listen to a real local station and collect passport stamps.",
      offers: { "@type": "Offer", price: "0", priceCurrency: "USD" },
      isPartOf: { "@id": "https://elsewheremusic.com/#site" },
    },
  ],
};

export const meta = () => [
  { title: "Elsewhere — Live radio from someone else's now" },
  {
    name: "description",
    content:
      "Live radio from cities that are awake without you. Pick a place on the globe, listen to a real local station, and stay long enough to be stamped.",
  },
  { tagName: "link", rel: "canonical", href: "https://elsewheremusic.com/" },
  { "script:ld+json": LD },
  { property: "og:title", content: "Elsewhere — You are not here." },
  {
    property: "og:description",
    content:
      "Live radio from cities that are awake without you. Land somewhere, stay long enough to be stamped.",
  },
  { property: "og:url", content: "https://elsewheremusic.com/" },
];

/**
 * Home ↔ theater crossings reuse the board: skip the 240-row refetch unless
 * the intent (search string) actually changed. Document loads always run.
 */
export function shouldRevalidate({
  currentUrl,
  nextUrl,
  defaultShouldRevalidate,
}: {
  currentUrl: URL;
  nextUrl: URL;
  defaultShouldRevalidate: boolean;
}) {
  if (!defaultShouldRevalidate) return false;
  return currentUrl.search !== nextUrl.search;
}

export async function loader({ request }: LoaderFunctionArgs) {
  const params = new URL(request.url).searchParams;
  // Old links to the Atlas sheet (/?atlas=1) land on its page.
  const atlas = params.get("atlas");
  if (atlas !== null && atlas !== "0") throw redirect("/atlas", 301);
  const passport = params.get("passport");
  if (passport !== null && passport !== "0") throw redirect("/passport", 301);
  // boardSeed is per request, so the board deals a fresh window on every load
  // while the catalog itself comes from the short server-side cache.
  const boardSeed = Date.now();
  // Installed Android builds still initialize the Atlas from the Hall data route.
  const needsAndroidCountries = params.get("_data") === "routes/_index" &&
    request.headers.get("User-Agent")?.startsWith("ElsewhereAndroid/");
  const [board, curated, countries] = await Promise.all([
    loadHomeBoard(),
    loadCuratedStations(),
    needsAndroidCountries ? loadAtlasCountries() : undefined,
  ]);
  // The label shelves join the offline station labels to the live pool here,
  // on the server: no model call per visitor, and the labels never ship whole.
  const { shelves, labels } = homeShelfData(board.stations);
  // The sounds live now, for the strip under the artists that opens each sky.
  const genres = homeGenreTiles(board.stations, curated);
  // Live-backed regional traditions ("Local sounds") right below By sound.
  const localSounds = homeLocalSounds([...board.stations, ...curated], 14);
  return json({
    ...board, boardSeed, shelves, labels, genres, localSounds,
    ...(countries === undefined ? {} : { countries }),
  }, { headers: HOME_NO_STORE });
}

export default function IndexRoute() {
  return <HomeRedesign />;
}
