import { useMemo, useState } from "react";
import { json, type MetaFunction } from "@remix-run/node";
import { Link } from "@remix-run/react";
import { BRAND } from "~/constants/brand";
import { artistInitial, artistPath, hasArtistPage } from "~/components/artist/artistPage";
import { ARTIST_PHOTOS } from "~/components/home/artistPhotos";
import { artistChips } from "~/components/home/HomeArtistChips";
import { KEEPER_GROUPS, KEEPER_ROUTES, type KeeperGroup } from "~/components/home/keeperRoute";
import { VOICE } from "~/components/keeper/keeperVoice";
import { AtlasSectionTabs } from "~/components/atlas/AtlasSectionTabs";

export const loader = () =>
  json(
    { ok: true },
    { headers: { "Cache-Control": "public, max-age=300, s-maxage=3600" } }
  );

export const meta: MetaFunction = () => {
  const title = `Artists · ${BRAND.name}`;
  const description = `Dedicated live radio channels by artist and band on ${BRAND.name}.`;
  return [
    { title },
    { name: "description", content: description },
    { property: "og:title", content: title },
    { property: "og:description", content: description },
    { property: "og:url", content: "https://elsewheremusic.com/artists" },
    { tagName: "link", rel: "canonical", href: "https://elsewheremusic.com/artists" },
  ];
};

function ArtistFace({ id, label }: { id: string; label: string }) {
  const photo = ARTIST_PHOTOS[id];
  const [failed, setFailed] = useState(false);
  if (photo && !failed) {
    return (
      <img
        src={photo.src}
        alt=""
        width={180}
        height={180}
        loading="lazy"
        decoding="async"
        onError={() => setFailed(true)}
      />
    );
  }
  return <b aria-hidden="true">{artistInitial(label)}</b>;
}

export default function ArtistsDirectoryRoute() {
  const allArtists = useMemo(
    () => artistChips(KEEPER_ROUTES).filter((route) => hasArtistPage(route)),
    []
  );
  const [group, setGroup] = useState<KeeperGroup | null>(null);

  const groupsWithCounts = useMemo(
    () =>
      KEEPER_GROUPS.map((g) => ({
        id: g,
        label: VOICE.artistPageGroup[g] ?? g,
        count: allArtists.filter((route) => route.group === g).length,
      })).filter((entry) => entry.count > 0),
    [allArtists]
  );

  const shown = useMemo(
    () => (group ? allArtists.filter((route) => route.group === group) : allArtists),
    [allArtists, group]
  );

  return (
    <main className="rp-home ew-dir-page">
      <AtlasSectionTabs active="artists" />
      <header className="ew-dir-head">
        <p className="ew-dir-eyebrow">
          Artists and bands · {shown.length} channel{shown.length === 1 ? "" : "s"}
        </p>
        <h1 className="ew-dir-title">Artists</h1>
        <div className="ew-dir-chips" role="group" aria-label="Filter artists by sound">
          <button
            type="button"
            className="ew-dir-chip"
            aria-pressed={group === null}
            onClick={() => setGroup(null)}
          >
            All <b>{allArtists.length}</b>
          </button>
          {groupsWithCounts.map((entry) => (
            <button
              key={entry.id}
              type="button"
              className="ew-dir-chip"
              aria-pressed={group === entry.id}
              onClick={() => setGroup(group === entry.id ? null : entry.id)}
            >
              {entry.label} <b>{entry.count}</b>
            </button>
          ))}
        </div>
      </header>

      <ul className="ew-dir-artists" aria-label="Artists and bands">
        {shown.map((route) => (
          <li key={route.id}>
            <Link to={artistPath(route.id)} prefetch="intent" className="ew-dir-artist">
              <span className="ew-dir-artist-face">
                <ArtistFace id={route.id} label={route.label} />
              </span>
              <span className="ew-dir-artist-name">{route.label}</span>
              <span className="ew-dir-artist-group">
                {VOICE.artistPageGroup[route.group] ?? route.group}
              </span>
            </Link>
          </li>
        ))}
      </ul>

      <footer className="ew-dir-foot">
        <Link to="/">{VOICE.artistPageBack} →</Link>
        <Link to="/genres">By sound →</Link>
      </footer>
    </main>
  );
}
