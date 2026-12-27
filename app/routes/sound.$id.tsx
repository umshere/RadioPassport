import { json, type LoaderFunctionArgs, type MetaFunction } from "@remix-run/node";
import { useLoaderData } from "@remix-run/react";
import { BRAND } from "~/constants/brand";
import { GenreSkyView } from "~/components/genre/GenreSky";
import { HomeLocalSounds } from "~/components/home/HomeLocalSounds";
import { VOICE } from "~/components/keeper/keeperVoice";
import { localSoundCoverSrc } from "~/data/localSoundCovers";
import { findLocalSoundById, loadSoundPage } from "~/services/genre/soundPage.server";
import type { Station } from "~/types/radio";

export async function loader({ params }: LoaderFunctionArgs) {
  const tradition = findLocalSoundById(params.id ?? "");
  if (!tradition) throw new Response("Not Found", { status: 404 });
  const data = await loadSoundPage(tradition);
  return json(data, {
    headers: { "Cache-Control": "public, max-age=0, s-maxage=300, stale-while-revalidate=600" },
  });
}

export const meta: MetaFunction<typeof loader> = ({ data }) => {
  if (!data) return [{ title: BRAND.name }];
  const name = data.tradition.label;
  const description = `${name}, live now on ${BRAND.name}: every station a light at its own hour.`;
  const url = `https://elsewheremusic.com/sound/${data.tradition.id}`;
  return [
    { title: `${name} · ${BRAND.name}` },
    { name: "description", content: description },
    { property: "og:title", content: `${name} · ${BRAND.name}` },
    { property: "og:description", content: description },
    { property: "og:url", content: url },
    { tagName: "link", rel: "canonical", href: url },
  ];
};

export default function SoundRoute() {
  const data = useLoaderData<typeof loader>();
  const { tradition, stations: raw, others } = data;
  const stations = raw as unknown as Station[];
  return (
    <GenreSkyView
      key={tradition.id}
      title={tradition.label}
      family="folk_traditional"
      coverSrc={localSoundCoverSrc(tradition.id)}
      stations={stations}
      subgenres={[]}
      hasOthers={others.length > 0}
      switcherNode={
        others.length > 0 ? (
          <HomeLocalSounds sounds={others} title={VOICE.soundPageOthers} switcher />
        ) : null
      }
    />
  );
}
