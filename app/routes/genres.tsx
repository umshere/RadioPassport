import { json, type MetaFunction } from "@remix-run/node";
import { Link, useLoaderData } from "@remix-run/react";
import { BRAND } from "~/constants/brand";
import {
  GENRES,
  genrePath,
  genreCoverSrc,
  genreSleeve,
  sleeveTicks,
  type GenreTile,
} from "~/components/genre/genrePage";
import { VOICE } from "~/components/keeper/keeperVoice";
import { AtlasSectionTabs } from "~/components/atlas/AtlasSectionTabs";
import { loadCuratedStations } from "~/services/genre/curatedSounds.server";
import { genreGroups } from "~/services/genre/genrePage.server";
import { loadHomeBoard } from "~/services/home/homeBoard.server";
import type { Station } from "~/types/radio";

export async function loader() {
  const [board, curated] = await Promise.all([
    loadHomeBoard().catch(() => ({ stations: [] as Station[] })),
    loadCuratedStations().catch(() => [] as Station[]),
  ]);
  const byFamily = genreGroups(board.stations, curated);
  const genres: GenreTile[] = GENRES.map((genre) => ({
    slug: genre.slug,
    name: genre.name,
    count: byFamily.get(genre.family)?.length ?? 0,
  })).sort((a, b) => b.count - a.count);

  const totalLive = genres.reduce((sum, item) => sum + item.count, 0);
  return json(
    { genres, totalLive },
    { headers: { "Cache-Control": "public, max-age=0, s-maxage=300, stale-while-revalidate=600" } }
  );
}

export const meta: MetaFunction = () => {
  const title = `Sounds · ${BRAND.name}`;
  const description = `Every genre sky live on ${BRAND.name}.`;
  return [
    { title },
    { name: "description", content: description },
    { property: "og:title", content: title },
    { property: "og:description", content: description },
    { property: "og:url", content: "https://elsewheremusic.com/genres" },
    { tagName: "link", rel: "canonical", href: "https://elsewheremusic.com/genres" },
  ];
};

export default function GenresDirectoryRoute() {
  const { genres, totalLive } = useLoaderData<typeof loader>();

  return (
    <main className="rp-home ew-dir-page">
      <AtlasSectionTabs active="sounds" />
      <header className="ew-dir-head">
        <p className="ew-dir-eyebrow">
          By sound · {genres.length} skies · {totalLive} live now
        </p>
        <h1 className="ew-dir-title">Sounds</h1>
      </header>

      <ul className="ew-dir-genres" aria-label="Sounds">
        {genres.map((genre) => (
          <li key={genre.slug}>
            <Link
              to={genrePath(genre.slug)}
              prefetch="intent"
              className="ew-sleeve ew-dir-sleeve"
              aria-label={VOICE.homeGenreTile(genre.name, genre.count)}
            >
              <span
                className="ew-sleeve-cover"
                data-sleeve={genreSleeve(genre.slug)}
                aria-hidden="true"
              >
                <img className="ew-sleeve-img" src={genreCoverSrc(genre.slug)} alt="" width={512} height={512} loading="lazy" decoding="async" />
                <span
                  className="ew-sleeve-ticks"
                  style={{ ["--ticks" as string]: sleeveTicks(genre.count) }}
                />
              </span>
              <span className="ew-sleeve-name">{genre.name}</span>
              <span className="ew-sleeve-count">
                {genre.count > 0 ? VOICE.homeGenreCount(genre.count) : "Open sky"}
              </span>
            </Link>
          </li>
        ))}
      </ul>

      <footer className="ew-dir-foot">
        <Link to="/">{VOICE.artistPageBack} →</Link>
        <Link to="/artists">Artists →</Link>
      </footer>
    </main>
  );
}
