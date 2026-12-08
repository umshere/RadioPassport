import type { Station } from "~/types/radio";
import { normalizeLanguages } from "~/utils/languages";

const COUNTRY_CODE_ALIASES: Record<string, string> = {
  india: "in",
  in: "in",
  "united states": "us",
  "united states of america": "us",
  usa: "us",
  us: "us",
  "united kingdom": "gb",
  "great britain": "gb",
  uk: "gb",
  gb: "gb",
  france: "fr",
  fr: "fr",
};

/**
 * Live-verified, high-reliability public radio streams kept available so
 * regional rooms (Kerala / Malayalam, India) and independent global stations
 * remain tunable even when directory mirrors drop entries.
 *
 * Coordinates are strictly city-level; online/regional feeds without one
 * home city omit latitude and longitude.
 */
export const CURATED_STATIONS: Station[] = [
  {
    uuid: "ew-curated-air-malayalam-thiruvananthapuram",
    name: "AIR Malayalam",
    url: "https://air.pc.cdn.bitgravity.com/air/live/pbaudio230/chunklist.m3u8",
    streamUrl: "https://air.pc.cdn.bitgravity.com/air/live/pbaudio230/chunklist.m3u8",
    favicon: "",
    country: "India",
    countryCode: "IN",
    state: "Kerala",
    city: "Thiruvananthapuram",
    latitude: 8.5241,
    longitude: 76.9366,
    language: "Malayalam",
    tags: "malayalam,akashvani,all india radio,kerala,public radio",
    tagList: ["malayalam", "akashvani", "all india radio", "kerala", "public radio"],
    bitrate: 96,
    codec: "AAC",
    homepage: "https://akashvani.gov.in/radio/live.php",
    hls: true,
    clickCount: 120,
  },
  {
    uuid: "ew-curated-ananthapuri-fm-thiruvananthapuram",
    name: "Ananthapuri FM",
    url: "https://air.pc.cdn.bitgravity.com/air/live/pbaudio229/chunklist.m3u8",
    streamUrl: "https://air.pc.cdn.bitgravity.com/air/live/pbaudio229/chunklist.m3u8",
    favicon: "",
    country: "India",
    countryCode: "IN",
    state: "Kerala",
    city: "Thiruvananthapuram",
    latitude: 8.5241,
    longitude: 76.9366,
    language: "Malayalam",
    tags: "malayalam,fm,akashvani,thiruvananthapuram,kerala,film",
    tagList: ["malayalam", "fm", "akashvani", "thiruvananthapuram", "kerala", "film"],
    bitrate: 96,
    codec: "AAC",
    homepage: "https://akashvani.gov.in/radio/live.php",
    hls: true,
    clickCount: 110,
  },
  {
    uuid: "ew-curated-akashvani-kochi",
    name: "Akashvani Kochi",
    url: "https://radio.wavespb.com/live/70400e7510e87cdf/70400e7510e87cdf.m3u8",
    streamUrl: "https://radio.wavespb.com/live/70400e7510e87cdf/70400e7510e87cdf.m3u8",
    favicon: "",
    country: "India",
    countryCode: "IN",
    state: "Kerala",
    city: "Kochi",
    latitude: 9.9312,
    longitude: 76.2673,
    language: "Malayalam",
    tags: "malayalam,akashvani,all india radio,kochi,kerala,public radio",
    tagList: ["malayalam", "akashvani", "all india radio", "kochi", "kerala", "public radio"],
    bitrate: 96,
    codec: "AAC",
    homepage: "https://akashvani.gov.in/radio/live.php",
    hls: true,
    clickCount: 95,
  },
  {
    uuid: "ew-curated-radio-kochi",
    name: "Radio Kochi 90 FM",
    url: "https://d3caeelfr0kslf.cloudfront.net/radiokochi.m3u8",
    streamUrl: "https://d3caeelfr0kslf.cloudfront.net/radiokochi.m3u8",
    favicon: "",
    country: "India",
    countryCode: "IN",
    state: "Kerala",
    city: "Kochi",
    latitude: 9.9312,
    longitude: 76.2673,
    language: "Malayalam",
    tags: "malayalam,kochi,kerala,community,film,hits",
    tagList: ["malayalam", "kochi", "kerala", "community", "film", "hits"],
    bitrate: 96,
    codec: "AAC",
    homepage: "https://www.radiokochi.com/",
    hls: true,
    clickCount: 90,
  },
  {
    uuid: "ew-curated-akashvani-kannur",
    name: "Akashvani Kannur",
    url: "https://radio.wavespb.com/live/b82c91a395fc4a7d/b82c91a395fc4a7d.m3u8",
    streamUrl: "https://radio.wavespb.com/live/b82c91a395fc4a7d/b82c91a395fc4a7d.m3u8",
    favicon: "",
    country: "India",
    countryCode: "IN",
    state: "Kerala",
    city: "Kannur",
    latitude: 11.8745,
    longitude: 75.3704,
    language: "Malayalam",
    tags: "malayalam,akashvani,all india radio,kannur,malabar,kerala",
    tagList: ["malayalam", "akashvani", "all india radio", "kannur", "malabar", "kerala"],
    bitrate: 96,
    codec: "AAC",
    homepage: "https://akashvani.gov.in/radio/live.php",
    hls: true,
    clickCount: 80,
  },
  {
    uuid: "ew-curated-radio-digital-malayali",
    name: "Radio Digital Malayali",
    url: "https://radio.digitalmalayali.in/listen/stream/radio.mp3",
    streamUrl: "https://radio.digitalmalayali.in/listen/stream/radio.mp3",
    favicon: "",
    country: "India",
    countryCode: "IN",
    state: "Kerala",
    city: null,
    latitude: null,
    longitude: null,
    language: "Malayalam",
    tags: "malayalam,mollywood,lofi,indie,kerala",
    tagList: ["malayalam", "mollywood", "lofi", "indie", "kerala"],
    bitrate: 128,
    codec: "MP3",
    homepage: "https://radio.digitalmalayali.in/",
    hls: false,
    clickCount: 105,
  },
  {
    uuid: "ew-curated-radio-keral",
    name: "Radio Keral",
    url: "https://ice31.securenetsystems.net/RADIOKERAL",
    streamUrl: "https://ice31.securenetsystems.net/RADIOKERAL",
    favicon: "",
    country: "India",
    countryCode: "IN",
    state: "Kerala",
    city: null,
    latitude: null,
    longitude: null,
    language: "Malayalam",
    tags: "malayalam,kerala,film,melodies,hits",
    tagList: ["malayalam", "kerala", "film", "melodies", "hits"],
    bitrate: 192,
    codec: "AAC",
    homepage: "https://ice31.securenetsystems.net/RADIOKERAL",
    hls: false,
    clickCount: 85,
  },
  {
    uuid: "ew-curated-radio-malabar",
    name: "Radio Malabar",
    url: "https://d98pmgd7by0qx.cloudfront.net/radiomalabar.m3u8",
    streamUrl: "https://d98pmgd7by0qx.cloudfront.net/radiomalabar.m3u8",
    favicon: "",
    country: "India",
    countryCode: "IN",
    state: "Kerala",
    city: null,
    latitude: null,
    longitude: null,
    language: "Malayalam",
    tags: "malayalam,malabar,kerala,film,music",
    tagList: ["malayalam", "malabar", "kerala", "film", "music"],
    bitrate: 96,
    codec: "AAC",
    homepage: "https://www.radiomalabar.in/",
    hls: true,
    clickCount: 78,
  },
  {
    uuid: "ew-curated-luminous-radio",
    name: "Luminous Radio",
    url: "https://patmos.cdnstream.com/proxy/luminous/?mp=/stream",
    streamUrl: "https://patmos.cdnstream.com/proxy/luminous/?mp=/stream",
    favicon: "",
    country: "India",
    countryCode: "IN",
    state: "Kerala",
    city: null,
    latitude: null,
    longitude: null,
    language: "Malayalam",
    tags: "malayalam,kerala,devotional,spiritual,music",
    tagList: ["malayalam", "kerala", "devotional", "spiritual", "music"],
    bitrate: 128,
    codec: "MP3",
    homepage: "https://www.luminousradio.com/",
    hls: false,
    clickCount: 75,
  },
  {
    uuid: "ew-curated-air-vividh-bharati-mumbai",
    name: "Akashvani Vividh Bharati",
    url: "https://air.pc.cdn.bitgravity.com/air/live/pbaudio001/chunklist.m3u8",
    streamUrl: "https://air.pc.cdn.bitgravity.com/air/live/pbaudio001/chunklist.m3u8",
    favicon: "",
    country: "India",
    countryCode: "IN",
    state: "Maharashtra",
    city: "Mumbai",
    latitude: 19.076,
    longitude: 72.8777,
    language: "Hindi",
    tags: "hindi,classic,film,akashvani,all india radio,mumbai",
    tagList: ["hindi", "classic", "film", "akashvani", "all india radio", "mumbai"],
    bitrate: 96,
    codec: "AAC",
    homepage: "https://akashvani.gov.in/radio/live.php",
    hls: true,
    clickCount: 240,
  },
  {
    uuid: "ew-curated-kexp-seattle",
    name: "KEXP 90.3 FM",
    url: "https://kexp.streamguys1.com/kexp160.aac",
    streamUrl: "https://kexp.streamguys1.com/kexp160.aac",
    favicon: "",
    country: "United States",
    countryCode: "US",
    state: "Washington",
    city: "Seattle",
    latitude: 47.6205,
    longitude: -122.3493,
    language: "English",
    tags: "indie,alternative,rock,live,eclectic,seattle",
    tagList: ["indie", "alternative", "rock", "live", "eclectic", "seattle"],
    bitrate: 160,
    codec: "AAC",
    homepage: "https://www.kexp.org/",
    hls: false,
    clickCount: 420,
  },
  {
    uuid: "ew-curated-radio-paradise-main",
    name: "Radio Paradise",
    url: "https://stream.radioparadise.com/aac-320",
    streamUrl: "https://stream.radioparadise.com/aac-320",
    favicon: "",
    country: "United States",
    countryCode: "US",
    state: "California",
    city: null,
    latitude: null,
    longitude: null,
    language: "English",
    tags: "eclectic,indie,rock,folk,world,listener-supported",
    tagList: ["eclectic", "indie", "rock", "folk", "world", "listener-supported"],
    bitrate: 320,
    codec: "AAC",
    homepage: "https://radioparadise.com/",
    hls: false,
    clickCount: 520,
  },
  {
    uuid: "ew-curated-fip-paris",
    name: "FIP",
    url: "https://icecast.radiofrance.fr/fip-hifi.aac",
    streamUrl: "https://icecast.radiofrance.fr/fip-hifi.aac",
    favicon: "",
    country: "France",
    countryCode: "FR",
    state: "Île-de-France",
    city: "Paris",
    latitude: 48.8566,
    longitude: 2.3522,
    language: "French",
    tags: "eclectic,jazz,groove,world,chanson,paris,radio france",
    tagList: ["eclectic", "jazz", "groove", "world", "chanson", "paris", "radio france"],
    bitrate: 192,
    codec: "AAC",
    homepage: "https://www.radiofrance.fr/fip",
    hls: false,
    clickCount: 380,
  },
  {
    uuid: "ew-curated-nts-london",
    name: "NTS Radio 1",
    url: "https://stream-relay-geo.ntslive.net/stream",
    streamUrl: "https://stream-relay-geo.ntslive.net/stream",
    favicon: "",
    country: "United Kingdom",
    countryCode: "GB",
    state: "England",
    city: "London",
    latitude: 51.5072,
    longitude: -0.1276,
    language: "English",
    tags: "electronic,underground,eclectic,ambient,post-punk,london",
    tagList: ["electronic", "underground", "eclectic", "ambient", "post-punk", "london"],
    bitrate: 128,
    codec: "MP3",
    homepage: "https://www.nts.live/",
    hls: false,
    clickCount: 360,
  },
];

function normalizeCountryLookup(raw: string): string {
  return raw
    .trim()
    .toLowerCase()
    .replace(/\s+/g, " ")
    .replace(/^the\s+/, "")
    .trim();
}

function matchesCountry(station: Station, normalizedWanted: string): boolean {
  if (normalizeCountryLookup(station.country) === normalizedWanted) return true;
  const code = (station.countryCode ?? "").trim().toLowerCase();
  if (code && code === normalizedWanted) return true;
  const aliasCode = COUNTRY_CODE_ALIASES[normalizedWanted];
  return Boolean(aliasCode && code === aliasCode);
}

export function curatedStationsForCountry(country: string): Station[] {
  const wanted = normalizeCountryLookup(country);
  if (!wanted) return [];
  return CURATED_STATIONS.filter((station) => matchesCountry(station, wanted));
}

export function curatedStationsForCountryAndLanguage(
  country: string,
  language: string
): Station[] {
  const pool = country.trim() ? curatedStationsForCountry(country) : CURATED_STATIONS;
  const wantedLang = language.trim().toLowerCase();
  if (!wantedLang) return pool;
  return pool.filter((station) => {
    const normalized = normalizeLanguages(station.language).map((l) => l.toLowerCase());
    return (
      normalized.includes(wantedLang) ||
      (station.language ?? "").toLowerCase().includes(wantedLang)
    );
  });
}

function matchScore(station: Station, terms: string[]): number {
  const fields = [
    station.name.toLowerCase(),
    (station.city ?? "").toLowerCase(),
    (station.state ?? "").toLowerCase(),
    station.country.toLowerCase(),
    (station.countryCode ?? "").toLowerCase(),
    (station.language ?? "").toLowerCase(),
    ...normalizeLanguages(station.language).map((l) => l.toLowerCase()),
    (station.tags ?? "").toLowerCase(),
    ...(station.tagList ?? []).map((t) => t.toLowerCase()),
  ].filter(Boolean);

  const combined = fields.join(" ");
  let total = 0;

  terms.forEach((term, index) => {
    const priorityWeight = Math.max(3 - index, 1);
    const exactField = fields.some((field) => field === term);
    const substringMatch = !exactField && fields.some((field) => field.includes(term));
    const tokenMatch =
      !exactField && !substringMatch && term.includes(" ")
        ? term
            .split(" ")
            .filter(Boolean)
            .every((token) => combined.includes(token))
        : false;

    if (exactField) total += 40 * priorityWeight;
    else if (substringMatch) total += 20 * priorityWeight;
    else if (tokenMatch) total += 12 * priorityWeight;
  });

  return total;
}

export function curatedStationsMatchingQuery(terms: string[]): Station[] {
  const cleanedTerms = [
    ...new Set(
      terms
        .map((t) => t.trim().toLowerCase().replace(/\s+/g, " "))
        .filter(Boolean)
    ),
  ];
  if (!cleanedTerms.length) return [];

  return CURATED_STATIONS.map((station) => ({
    station,
    score: matchScore(station, cleanedTerms),
  }))
    .filter((entry) => entry.score > 0)
    .sort(
      (a, b) =>
        b.score - a.score || (b.station.clickCount ?? 0) - (a.station.clickCount ?? 0)
    )
    .map((entry) => entry.station);
}
