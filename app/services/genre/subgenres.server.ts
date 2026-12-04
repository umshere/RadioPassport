import type { GenreFamily } from "~/components/genre/genrePage";
import type { Station } from "~/types/radio";
import { rbFetchJson } from "~/utils/radioBrowser";
import { applyLiveCatalog } from "~/utils/stationMeta";
import { normalizeStations } from "~/utils/stations";
import { passedLastCheck } from "./curatedSounds.server";

// Friendly names mapped to exact Radio Browser tags. Membership comes from
// station tags, and a choice is only shown when it has an eligible station.
const SUBGENRES: Record<GenreFamily, Record<string, readonly string[]>> = {
  pop: { "Synth-pop": ["synthpop"], "Indie pop": ["indie pop"], "K-pop": ["k-pop"], "Power pop": ["power pop"] },
  rock: { "Classic rock": ["classic rock"], "Indie rock": ["indie rock"], "Hard rock": ["hard rock"], "Progressive rock": ["progressive rock"], "Alternative rock": ["alternative rock"] },
  electronic_dance: { House: ["house"], Techno: ["techno"], Ambient: ["ambient"], "Drum and bass": ["drum and bass"], Downtempo: ["downtempo"] },
  jazz: { "Smooth jazz": ["smooth jazz"], Bebop: ["bebop"], Swing: ["swing"], "Jazz fusion": ["jazz fusion"], Blues: ["blues"] },
  hiphop_rnb: { "Old school hip-hop": ["old school hip hop"], "Underground hip-hop": ["underground hip hop"], Trap: ["trap"], "R&B": ["rnb", "r&b"], "Neo soul": ["neo soul"] },
  oldies_hits: { "’60s hits": ["60s"], "’70s hits": ["70s"], "’80s hits": ["80s"], "’90s hits": ["90s"], Disco: ["disco"] },
  classical: { Baroque: ["baroque"], Opera: ["opera"], "Chamber music": ["chamber music"], "Contemporary classical": ["contemporary classical"] },
  folk_traditional: { Celtic: ["celtic"], "Traditional folk": ["traditional folk"], "Singer-songwriter": ["singer-songwriter"], "Folk rock": ["folk rock"] },
  film_soundtrack: { Bollywood: ["bollywood"], "Film scores": ["film score", "film music"], "Game soundtracks": ["video game music"], "Show tunes": ["show tunes"] },
  eclectic: { "Freeform radio": ["freeform"], "World music": ["world music"], Experimental: ["experimental"], "Variety music": ["variety music"] },
  country: { "Classic country": ["classic country"], Bluegrass: ["bluegrass"], Americana: ["americana"], "Country rock": ["country rock"] },
  metal: { "Heavy metal": ["heavy metal"], "Thrash metal": ["thrash metal"], "Death metal": ["death metal"], "Black metal": ["black metal"], "Power metal": ["power metal"] },
  latin: { Salsa: ["salsa"], Bachata: ["bachata"], Reggaeton: ["reggaeton"], Cumbia: ["cumbia"], Merengue: ["merengue"] },
  punk: { "Punk rock": ["punk rock"], "Pop punk": ["pop punk"], "Hardcore punk": ["hardcore punk"], "Post-punk": ["post-punk", "post punk"] },
  christian: { Gospel: ["gospel"], Worship: ["worship"], "Christian rock": ["christian rock"], "Christian hip-hop": ["christian hip hop"] },
  trance: { Psytrance: ["psytrance", "psy trance"], "Goa trance": ["goa trance", "goa"], "Vocal trance": ["vocal trance"], "Uplifting trance": ["uplifting trance"], "Progressive trance": ["progressive trance"], "Hard trance": ["hard trance"] },
};

export type Subgenre = { name: string; stationIds: string[] };

function tagKey(tag: string): string {
  return tag.trim().toLowerCase().replace(/[\s-]+/g, "");
}

export function subgenresFor(family: GenreFamily, stations: readonly Pick<Station, "uuid" | "tagList" | "lastCheckOk">[]): Subgenre[] {
  const tagsByStation = new Map(stations
    .filter((station) => station.lastCheckOk === true)
    .map((station) => [station.uuid, new Set(station.tagList?.map(tagKey))]));

  return Object.entries(SUBGENRES[family]).flatMap(([name, tags]) => {
    const keys = tags.map(tagKey);
    const stationIds = [...tagsByStation]
      .filter(([, stationTags]) => keys.some((key) => stationTags.has(key)))
      .map(([id]) => id);
    return stationIds.length ? [{ name, stationIds }] : [];
  });
}

const TTL_MS = 5 * 60 * 1000;
const LOOKUP_BUDGET_MS = 3000;
const byTag = new Map<string, { expires: number; result: Promise<Station[]> }>();

function stationsByTag(tag: string): Promise<Station[]> {
  const cached = byTag.get(tag);
  if (cached && cached.expires > Date.now()) return cached.result;

  const path = `/json/stations/search?tag=${encodeURIComponent(tag)}&tagExact=true&hidebroken=true&order=clickcount&reverse=true&limit=16`;
  const result = rbFetchJson<unknown>(path, undefined, { softFail: true, timeoutMs: 1800 })
    .then((raw) => {
      if (!Array.isArray(raw)) throw new Error("Subgenre catalog unavailable");
      return applyLiveCatalog(normalizeStations(passedLastCheck(raw) as Parameters<typeof normalizeStations>[0]));
    })
    .catch(() => {
      if (byTag.get(tag)?.result === result) byTag.delete(tag);
      return [];
    });
  byTag.set(tag, { expires: Date.now() + TTL_MS, result });
  return result;
}

export async function loadSubgenreStations(family: GenreFamily): Promise<Station[]> {
  const tags = [...new Set(Object.values(SUBGENRES[family]).flat())];
  const stationsById = new Map<string, Station>();
  const requests = tags.map(async (tag) => {
    for (const station of await stationsByTag(tag)) {
      if (station.tagList?.some((listed) => tagKey(listed) === tagKey(tag))) {
        stationsById.set(station.uuid, station);
      }
    }
  });

  // Use completed lookups plus the page's existing stations if a mirror is slow.
  let timer: ReturnType<typeof setTimeout> | undefined;
  try {
    await Promise.race([
      Promise.all(requests),
      new Promise<void>((resolve) => { timer = setTimeout(resolve, LOOKUP_BUDGET_MS); }),
    ]);
    return [...stationsById.values()];
  } finally {
    clearTimeout(timer);
  }
}
