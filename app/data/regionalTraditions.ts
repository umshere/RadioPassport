import type { Station } from "~/types/radio";

export type RegionalTradition = {
  id: string;
  label: string;
  /** Folded lowercase match terms (exact name + regional synonyms/spellings). */
  terms: readonly string[];
  /** Normalized country names (matching Radio Browser / Atlas country strings) where this tradition is local. */
  countries: readonly string[];
  /** Ordered playable catalog search fallback chain: [most specific tag, parent genre?, regional language/country]. */
  fallbacks: readonly string[];
};

const COUNTRY_ALIASES: Record<string, string> = {
  "the united states of america": "usa",
  "united states of america": "usa",
  "united states": "usa",
  "the united kingdom": "uk",
  "united kingdom": "uk",
  "great britain": "uk",
  "the republic of korea": "south korea",
  "republic of korea": "south korea",
  "korea, republic of": "south korea",
  "the russian federation": "russia",
  "russian federation": "russia",
  "cabo verde": "cape verde",
  "cote d'ivoire": "ivory coast",
  "cote divoire": "ivory coast",
  "turkiye": "turkey",
  "republic of the congo": "congo",
  "democratic republic of the congo": "congo",
  "the islamic republic of iran": "iran",
  "islamic republic of iran": "iran",
  "hong kong sar": "hong kong",
  "hong kong, china": "hong kong",
  "the philippines": "philippines",
  "the netherlands": "netherlands",
  "trinidad and tobago": "trinidad",
  "bolivarian republic of venezuela": "venezuela",
  "united republic of tanzania": "tanzania",
  "the bahamas": "bahamas",
};

/** Lowercase, strip diacritics, normalize apostrophes and punctuation to single spaces. */
export function foldTraditionText(value?: string | null): string {
  return (value ?? "")
    .toLowerCase()
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .replace(/[’`']/g, "")
    .replace(/[^a-z0-9\s-]/g, " ")
    .replace(/\s+/g, " ")
    .trim();
}

export function normalizeCountryKey(country?: string | null): string {
  const folded = foldTraditionText(country);
  const stripped = folded.replace(/^the\s+/, "");
  return COUNTRY_ALIASES[folded] ?? COUNTRY_ALIASES[stripped] ?? stripped;
}

export const REGIONAL_TRADITIONS: readonly RegionalTradition[] = [
  // ---- South Asia ----
  { id: "kuthu", label: "Kuthu", terms: ["kuthu", "dappankuthu", "gaana", "gana"], countries: ["india", "sri lanka", "singapore", "malaysia"], fallbacks: ["kuthu", "tamil"] },
  { id: "carnatic", label: "Carnatic", terms: ["carnatic", "karnatik"], countries: ["india", "sri lanka"], fallbacks: ["carnatic", "tamil", "india"] },
  { id: "hindustani", label: "Hindustani", terms: ["hindustani", "khayal", "dhrupad", "raga"], countries: ["india", "pakistan", "bangladesh"], fallbacks: ["hindustani", "india"] },
  { id: "ghazal", label: "Ghazal", terms: ["ghazal", "ghazals"], countries: ["india", "pakistan"], fallbacks: ["ghazal", "urdu", "hindi"] },
  { id: "qawwali", label: "Qawwali", terms: ["qawwali", "qawali"], countries: ["pakistan", "india"], fallbacks: ["qawwali", "sufi", "pakistan"] },
  { id: "mappila", label: "Mappila", terms: ["mappila", "mappila pattu", "oppana"], countries: ["india"], fallbacks: ["mappila", "malayalam"] },
  { id: "bhangra", label: "Bhangra", terms: ["bhangra", "giddha"], countries: ["india", "pakistan", "uk"], fallbacks: ["bhangra", "punjabi"] },
  { id: "bollywood", label: "Bollywood", terms: ["bollywood", "filmi", "hindi film"], countries: ["india"], fallbacks: ["bollywood", "hindi"] },
  { id: "kollywood", label: "Kollywood", terms: ["kollywood", "tamil film"], countries: ["india", "sri lanka"], fallbacks: ["tamil", "kollywood"] },
  { id: "tollywood", label: "Tollywood", terms: ["tollywood", "telugu film"], countries: ["india"], fallbacks: ["telugu"] },
  { id: "rabindra-sangeet", label: "Rabindra Sangeet", terms: ["rabindra sangeet", "rabindrasangeet"], countries: ["india", "bangladesh"], fallbacks: ["bengali", "india"] },
  { id: "baul", label: "Baul", terms: ["baul", "baul gaan"], countries: ["india", "bangladesh"], fallbacks: ["bengali", "folk", "india"] },
  { id: "lavani", label: "Lavani", terms: ["lavani"], countries: ["india"], fallbacks: ["marathi", "india"] },
  { id: "bhajan", label: "Bhajan", terms: ["bhajan", "kirtan", "devotional"], countries: ["india", "nepal"], fallbacks: ["bhajan", "hindi", "india"] },
  { id: "sufi", label: "Sufi", terms: ["sufi", "sufiana"], countries: ["pakistan", "india", "turkey"], fallbacks: ["sufi", "qawwali", "pakistan"] },
  { id: "baila", label: "Baila", terms: ["baila"], countries: ["sri lanka"], fallbacks: ["baila", "sinhala", "sri lanka"] },
  { id: "lok-dohori", label: "Lok Dohori", terms: ["lok dohori", "dohori", "nepali folk"], countries: ["nepal"], fallbacks: ["nepali", "nepal"] },

  // ---- East & Southeast Asia ----
  { id: "enka", label: "Enka", terms: ["enka"], countries: ["japan"], fallbacks: ["enka", "japanese"] },
  { id: "city-pop", label: "City Pop", terms: ["city pop", "citypop"], countries: ["japan"], fallbacks: ["city pop", "jpop", "japanese"] },
  { id: "j-pop", label: "J-Pop", terms: ["j-pop", "jpop"], countries: ["japan"], fallbacks: ["jpop", "japanese"] },
  { id: "shibuya-kei", label: "Shibuya-kei", terms: ["shibuya-kei", "shibuyakei"], countries: ["japan"], fallbacks: ["jpop", "japanese"] },
  { id: "gagaku", label: "Gagaku", terms: ["gagaku"], countries: ["japan"], fallbacks: ["japanese", "japan"] },
  { id: "k-pop", label: "K-Pop", terms: ["k-pop", "kpop"], countries: ["south korea"], fallbacks: ["kpop", "korean"] },
  { id: "trot", label: "Trot", terms: ["trot", "ppongjjak"], countries: ["south korea"], fallbacks: ["trot", "korean"] },
  { id: "pansori", label: "Pansori", terms: ["pansori", "gugak"], countries: ["south korea"], fallbacks: ["korean", "korea"] },
  { id: "cantopop", label: "Cantopop", terms: ["cantopop", "canto pop"], countries: ["hong kong", "china"], fallbacks: ["cantopop", "cantonese", "hong kong"] },
  { id: "mandopop", label: "Mandopop", terms: ["mandopop", "mando pop"], countries: ["taiwan", "china", "singapore", "malaysia"], fallbacks: ["mandopop", "chinese"] },
  { id: "dangdut", label: "Dangdut", terms: ["dangdut", "koplo"], countries: ["indonesia"], fallbacks: ["dangdut", "indonesian"] },
  { id: "gamelan", label: "Gamelan", terms: ["gamelan"], countries: ["indonesia"], fallbacks: ["gamelan", "indonesian"] },
  { id: "kroncong", label: "Kroncong", terms: ["kroncong", "keroncong"], countries: ["indonesia"], fallbacks: ["kroncong", "indonesian"] },
  { id: "campursari", label: "Campursari", terms: ["campursari"], countries: ["indonesia"], fallbacks: ["campursari", "dangdut", "indonesian"] },
  { id: "luk-thung", label: "Luk Thung", terms: ["luk thung", "lukthung"], countries: ["thailand"], fallbacks: ["luk thung", "thai"] },
  { id: "mor-lam", label: "Mor Lam", terms: ["mor lam", "morlam", "molam"], countries: ["thailand", "laos"], fallbacks: ["thai", "thailand"] },
  { id: "opm", label: "OPM", terms: ["opm", "pinoy", "kundiman"], countries: ["philippines"], fallbacks: ["opm", "tagalog", "philippines"] },
  { id: "nhac-vang", label: "V-Pop & Bolero", terms: ["nhac vang", "cai luong", "v-pop", "vpop"], countries: ["vietnam"], fallbacks: ["vietnamese", "vietnam"] },

  // ---- Middle East & North Africa ----
  { id: "rai", label: "Raï", terms: ["rai"], countries: ["algeria", "morocco", "france"], fallbacks: ["rai", "arabic", "algeria"] },
  { id: "chaabi", label: "Chaabi", terms: ["chaabi", "shaabi"], countries: ["morocco", "algeria", "egypt"], fallbacks: ["chaabi", "arabic", "morocco"] },
  { id: "gnawa", label: "Gnawa", terms: ["gnawa", "gnaoua"], countries: ["morocco"], fallbacks: ["gnawa", "morocco", "arabic"] },
  { id: "malouf", label: "Malouf", terms: ["malouf", "andalusi"], countries: ["tunisia", "algeria", "morocco"], fallbacks: ["arabic", "tunisia"] },
  { id: "tarab", label: "Tarab", terms: ["tarab", "maqam", "oud"], countries: ["egypt", "lebanon", "syria", "iraq"], fallbacks: ["tarab", "arabic"] },
  { id: "dabke", label: "Dabke", terms: ["dabke", "dabka"], countries: ["lebanon", "syria", "jordan", "palestine"], fallbacks: ["dabke", "arabic", "lebanon"] },
  { id: "khaliji", label: "Khaliji", terms: ["khaliji", "khaleeji"], countries: ["saudi arabia", "united arab emirates", "kuwait", "qatar"], fallbacks: ["khaliji", "arabic"] },
  { id: "arabesk", label: "Arabesk", terms: ["arabesk"], countries: ["turkey"], fallbacks: ["arabesk", "turkish"] },
  { id: "turku", label: "Türkü", terms: ["turku", "halk muzigi"], countries: ["turkey"], fallbacks: ["turku", "turkish"] },
  { id: "fasil", label: "Fasıl", terms: ["fasil", "sanat muzigi"], countries: ["turkey"], fallbacks: ["turkish", "turkey"] },
  { id: "dastgah", label: "Dastgah", terms: ["dastgah", "sonnati", "persian classical"], countries: ["iran"], fallbacks: ["persian", "iran"] },
  { id: "mizrahi", label: "Mizrahi", terms: ["mizrahi"], countries: ["israel"], fallbacks: ["mizrahi", "hebrew", "israel"] },

  // ---- Sub-Saharan Africa ----
  { id: "afrobeat", label: "Afrobeat", terms: ["afrobeat", "afrobeats"], countries: ["nigeria", "ghana"], fallbacks: ["afrobeat", "afrobeats", "nigeria"] },
  { id: "highlife", label: "Highlife", terms: ["highlife"], countries: ["ghana", "nigeria"], fallbacks: ["highlife", "ghana", "afrobeat"] },
  { id: "juju", label: "Jùjú", terms: ["juju", "fuji"], countries: ["nigeria"], fallbacks: ["afrobeat", "nigeria"] },
  { id: "amapiano", label: "Amapiano", terms: ["amapiano"], countries: ["south africa"], fallbacks: ["amapiano", "south africa"] },
  { id: "gqom", label: "Gqom", terms: ["gqom", "kwaito"], countries: ["south africa"], fallbacks: ["gqom", "amapiano", "south africa"] },
  { id: "maskandi", label: "Maskandi", terms: ["maskandi"], countries: ["south africa"], fallbacks: ["maskandi", "south africa"] },
  { id: "mbalax", label: "Mbalax", terms: ["mbalax"], countries: ["senegal", "gambia"], fallbacks: ["mbalax", "senegal"] },
  { id: "soukous", label: "Soukous", terms: ["soukous", "ndombolo", "rumba congolaise"], countries: ["congo"], fallbacks: ["soukous", "congo"] },
  { id: "kizomba", label: "Kizomba", terms: ["kizomba", "semba", "kuduro"], countries: ["angola", "portugal", "cape verde"], fallbacks: ["kizomba", "angola", "portuguese"] },
  { id: "morna", label: "Morna", terms: ["morna", "coladeira", "funana"], countries: ["cape verde", "portugal"], fallbacks: ["morna", "cape verde", "portuguese"] },
  { id: "benga", label: "Benga", terms: ["benga"], countries: ["kenya"], fallbacks: ["kenya", "swahili"] },
  { id: "taarab", label: "Taarab", terms: ["taarab", "bongo flava"], countries: ["tanzania", "kenya"], fallbacks: ["swahili", "tanzania"] },
  { id: "ethio-jazz", label: "Ethio-jazz", terms: ["ethio-jazz", "ethio jazz", "tizita"], countries: ["ethiopia"], fallbacks: ["ethiopia", "jazz"] },
  { id: "zamrock", label: "Zamrock", terms: ["zamrock"], countries: ["zambia"], fallbacks: ["zambia", "rock"] },
  { id: "chimurenga", label: "Chimurenga", terms: ["chimurenga", "mbira"], countries: ["zimbabwe"], fallbacks: ["zimbabwe"] },
  { id: "makossa", label: "Makossa", terms: ["makossa", "bikutsi"], countries: ["cameroon"], fallbacks: ["makossa", "cameroon"] },
  { id: "coupe-decale", label: "Coupé-Décalé", terms: ["coupe-decale", "coupe decale", "zouglou"], countries: ["ivory coast"], fallbacks: ["ivory coast", "afrobeats"] },
  { id: "desert-blues", label: "Desert Blues", terms: ["desert blues", "assouf", "tishoumaren", "tuareg"], countries: ["mali", "niger"], fallbacks: ["mali", "blues"] },
  { id: "wassoulou", label: "Wassoulou", terms: ["wassoulou", "griot", "kora"], countries: ["mali", "senegal", "guinea"], fallbacks: ["mali", "senegal"] },
  { id: "marrabenta", label: "Marrabenta", terms: ["marrabenta"], countries: ["mozambique"], fallbacks: ["mozambique", "portuguese"] },
  { id: "sega", label: "Sega", terms: ["sega", "maloya"], countries: ["mauritius", "reunion"], fallbacks: ["sega", "mauritius", "reunion"] },

  // ---- Europe & Mediterranean ----
  { id: "fado", label: "Fado", terms: ["fado"], countries: ["portugal"], fallbacks: ["fado", "portuguese"] },
  { id: "flamenco", label: "Flamenco", terms: ["flamenco", "sevillanas", "copla"], countries: ["spain"], fallbacks: ["flamenco", "spanish"] },
  { id: "rebetiko", label: "Rebetiko", terms: ["rebetiko", "rembetiko"], countries: ["greece"], fallbacks: ["rebetiko", "greek"] },
  { id: "laiko", label: "Laïko", terms: ["laiko", "entechno"], countries: ["greece", "cyprus"], fallbacks: ["laiko", "greek"] },
  { id: "chanson", label: "Chanson", terms: ["chanson", "chanson francaise", "musette", "ye-ye"], countries: ["france", "belgium", "switzerland"], fallbacks: ["chanson", "french"] },
  { id: "canzone-napoletana", label: "Napoletana", terms: ["canzone napoletana", "neapolitan", "napoletana", "tarantella"], countries: ["italy"], fallbacks: ["napoletana", "italian"] },
  { id: "italo-disco", label: "Italo Disco", terms: ["italo disco", "italo-disco", "italodisco"], countries: ["italy"], fallbacks: ["italo disco", "italian"] },
  { id: "schlager", label: "Schlager", terms: ["schlager", "volksmusik"], countries: ["germany", "austria", "switzerland"], fallbacks: ["schlager", "german"] },
  { id: "krautrock", label: "Krautrock", terms: ["krautrock"], countries: ["germany"], fallbacks: ["krautrock", "german", "rock"] },
  { id: "klezmer", label: "Klezmer", terms: ["klezmer"], countries: ["israel", "poland", "ukraine", "usa"], fallbacks: ["klezmer", "folk"] },
  { id: "balkan", label: "Balkan", terms: ["balkan", "balkan brass", "sevdalinka", "turbo-folk", "manele"], countries: ["serbia", "romania", "bulgaria", "bosnia and herzegovina", "croatia"], fallbacks: ["balkan", "folk"] },
  { id: "polka", label: "Polka", terms: ["polka", "czardas"], countries: ["poland", "czechia", "hungary", "germany"], fallbacks: ["polka", "folk"] },
  { id: "celtic", label: "Celtic", terms: ["celtic", "irish trad", "sean-nos", "ceili", "ceilidh"], countries: ["ireland", "uk"], fallbacks: ["celtic", "irish", "ireland"] },
  { id: "joik", label: "Joik", terms: ["joik", "yoik"], countries: ["norway", "sweden", "finland"], fallbacks: ["folk", "norway", "sweden"] },
  { id: "gypsy-jazz", label: "Gypsy Jazz", terms: ["gypsy jazz", "jazz manouche", "manouche"], countries: ["france", "belgium"], fallbacks: ["gypsy jazz", "jazz", "french"] },
  { id: "classical", label: "Classical", terms: ["classical", "opera", "baroque"], countries: ["austria", "germany", "italy", "france", "uk", "russia"], fallbacks: ["classical", "opera"] },

  // ---- Latin America & Caribbean ----
  { id: "samba", label: "Samba", terms: ["samba", "pagode"], countries: ["brazil"], fallbacks: ["samba", "brazil", "portuguese"] },
  { id: "bossa-nova", label: "Bossa Nova", terms: ["bossa nova", "bossa"], countries: ["brazil"], fallbacks: ["bossa", "brazil", "portuguese"] },
  { id: "forro", label: "Forró", terms: ["forro", "baiao"], countries: ["brazil"], fallbacks: ["forro", "brazil", "portuguese"] },
  { id: "sertanejo", label: "Sertanejo", terms: ["sertanejo", "caipira"], countries: ["brazil"], fallbacks: ["sertanejo", "brazil"] },
  { id: "mpb", label: "MPB", terms: ["mpb", "choro", "tropicalia", "axe"], countries: ["brazil"], fallbacks: ["mpb", "brazil"] },
  { id: "funk-carioca", label: "Funk Carioca", terms: ["funk carioca", "baile funk"], countries: ["brazil"], fallbacks: ["funk", "brazil"] },
  { id: "tango", label: "Tango", terms: ["tango", "milonga"], countries: ["argentina", "uruguay"], fallbacks: ["tango", "argentina"] },
  { id: "folklore-argentino", label: "Folklore", terms: ["chacarera", "zamba", "chamame"], countries: ["argentina"], fallbacks: ["folklore", "argentina"] },
  { id: "cumbia", label: "Cumbia", terms: ["cumbia", "chicha", "cumbia villera"], countries: ["colombia", "peru", "mexico", "argentina"], fallbacks: ["cumbia", "latin", "spanish"] },
  { id: "vallenato", label: "Vallenato", terms: ["vallenato", "champeta"], countries: ["colombia"], fallbacks: ["vallenato", "cumbia", "colombia"] },
  { id: "salsa", label: "Salsa", terms: ["salsa", "son cubano", "timba", "guaguanco"], countries: ["cuba", "puerto rico", "colombia", "venezuela"], fallbacks: ["salsa", "latin"] },
  { id: "bolero", label: "Bolero", terms: ["bolero", "trova", "nueva trova"], countries: ["cuba", "mexico", "colombia", "peru"], fallbacks: ["bolero", "latin", "spanish"] },
  { id: "merengue", label: "Merengue", terms: ["merengue"], countries: ["dominican republic", "puerto rico"], fallbacks: ["merengue", "latin"] },
  { id: "bachata", label: "Bachata", terms: ["bachata"], countries: ["dominican republic"], fallbacks: ["bachata", "latin"] },
  { id: "reggaeton", label: "Reggaeton", terms: ["reggaeton", "dembow"], countries: ["puerto rico", "colombia", "dominican republic", "panama"], fallbacks: ["reggaeton", "latin"] },
  { id: "mariachi", label: "Mariachi", terms: ["mariachi", "ranchera"], countries: ["mexico"], fallbacks: ["mariachi", "ranchera", "mexico"] },
  { id: "norteno", label: "Norteño", terms: ["norteno", "banda", "corrido", "corridos"], countries: ["mexico"], fallbacks: ["norteno", "banda", "mexico"] },
  { id: "huayno", label: "Huayno", terms: ["huayno", "marinera", "andean"], countries: ["peru", "bolivia", "ecuador"], fallbacks: ["peru", "latin"] },
  { id: "cueca", label: "Cueca", terms: ["cueca"], countries: ["chile"], fallbacks: ["chile", "latin"] },
  { id: "reggae", label: "Reggae", terms: ["reggae", "roots reggae", "rocksteady", "mento"], countries: ["jamaica"], fallbacks: ["reggae", "jamaica"] },
  { id: "dub", label: "Dub", terms: ["dub"], countries: ["jamaica", "uk"], fallbacks: ["dub", "reggae"] },
  { id: "ska", label: "Ska", terms: ["ska"], countries: ["jamaica", "uk"], fallbacks: ["ska", "reggae"] },
  { id: "dancehall", label: "Dancehall", terms: ["dancehall"], countries: ["jamaica"], fallbacks: ["dancehall", "reggae"] },
  { id: "soca", label: "Soca", terms: ["soca", "calypso", "chutney"], countries: ["trinidad", "barbados", "guyana"], fallbacks: ["soca", "calypso", "trinidad"] },
  { id: "zouk", label: "Zouk", terms: ["zouk", "kompa", "compas"], countries: ["haiti", "guadeloupe", "martinique", "france"], fallbacks: ["zouk", "kompa", "haiti"] },

  // ---- North America & Oceania ----
  { id: "bluegrass", label: "Bluegrass", terms: ["bluegrass", "americana"], countries: ["usa"], fallbacks: ["bluegrass", "country"] },
  { id: "country", label: "Country", terms: ["country", "honky tonk", "outlaw country"], countries: ["usa", "canada", "australia"], fallbacks: ["country"] },
  { id: "blues", label: "Blues", terms: ["blues", "delta blues", "chicago blues"], countries: ["usa"], fallbacks: ["blues"] },
  { id: "zydeco", label: "Zydeco", terms: ["zydeco", "cajun"], countries: ["usa"], fallbacks: ["zydeco", "cajun", "blues"] },
  { id: "tejano", label: "Tejano", terms: ["tejano", "conjunto"], countries: ["usa", "mexico"], fallbacks: ["tejano", "mexico", "latin"] },
  { id: "gospel", label: "Gospel", terms: ["gospel"], countries: ["usa", "nigeria", "south africa"], fallbacks: ["gospel"] },
  { id: "soul", label: "Soul", terms: ["soul", "motown", "funk", "go-go"], countries: ["usa", "uk"], fallbacks: ["soul", "funk"] },
  { id: "jazz", label: "Jazz", terms: ["jazz", "bebop", "swing"], countries: ["usa", "france", "japan"], fallbacks: ["jazz"] },
  { id: "hip-hop", label: "Hip-Hop", terms: ["hip-hop", "hip hop", "rap", "boom bap"], countries: ["usa", "uk", "france"], fallbacks: ["hip-hop", "rap"] },
  { id: "electronic", label: "Electronic", terms: ["techno", "house", "trance", "dubstep", "ambient", "synthwave", "lofi", "lo-fi"], countries: ["germany", "uk", "netherlands", "usa"], fallbacks: ["electronic"] },
  { id: "shoegaze", label: "Shoegaze", terms: ["shoegaze", "indie"], countries: ["uk", "usa"], fallbacks: ["indie", "rock"] },
  { id: "folk", label: "Folk", terms: ["folk"], countries: ["usa", "uk", "ireland", "canada"], fallbacks: ["folk"] },
  { id: "hawaiian", label: "Hawaiian", terms: ["slack key", "hawaiian", "mele"], countries: ["usa"], fallbacks: ["hawaiian", "usa"] },
  { id: "bush-ballad", label: "Bush Ballad", terms: ["bush ballad", "waiata"], countries: ["australia", "new zealand"], fallbacks: ["australia", "new zealand", "folk"] },
];

const TERM_TO_TRADITION = new Map<string, RegionalTradition>();
const SORTED_TERMS: Array<{ term: string; tradition: RegionalTradition; regex: RegExp }> = [];

function escapeRegex(value: string): string {
  return value.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
}

const allTermsSet = new Set<string>();
for (const tradition of REGIONAL_TRADITIONS) {
  for (const raw of [tradition.id, tradition.label, ...tradition.terms]) {
    const folded = foldTraditionText(raw);
    if (!folded) continue;
    allTermsSet.add(folded);
    if (!TERM_TO_TRADITION.has(folded)) TERM_TO_TRADITION.set(folded, tradition);
    // For multi-word & single-word regex matching, match only canonical terms + label/id with word boundaries.
  }
}
for (const [term, tradition] of TERM_TO_TRADITION.entries()) {
  // Use strict word-boundary match so "rai" never matches "train" and "ska" never matches "alaska".
  SORTED_TERMS.push({
    term,
    tradition,
    regex: new RegExp(`(?:^|[^a-z0-9])${escapeRegex(term)}(?:$|[^a-z0-9])`),
  });
}
// Longest terms first so "bossa nova" beats "bossa" and "rabindra sangeet" beats shorter substrings.
SORTED_TERMS.sort((a, b) => b.term.length - a.term.length);

export const ALL_GENRE_TERMS: ReadonlySet<string> = allTermsSet;

export function findTraditionByTerm(raw?: string | null): RegionalTradition | null {
  const folded = foldTraditionText(raw);
  if (!folded) return null;
  return TERM_TO_TRADITION.get(folded) ?? null;
}

export function extractTraditionFromText(text?: string | null): RegionalTradition | null {
  const folded = foldTraditionText(text);
  if (!folded) return null;
  for (const entry of SORTED_TERMS) {
    if (entry.term.length < 3) continue;
    if (entry.regex.test(folded)) return entry.tradition;
  }
  return null;
}

/** Strict word-boundary match against a station's tags + name (folded & diacritic-stripped). */
export function stationMatchesTradition(
  station: Pick<Station, "tags" | "name">,
  tradition: RegionalTradition,
): boolean {
  const haystack = foldTraditionText(`${station.tags ?? ""} ${station.name ?? ""}`);
  if (!haystack) return false;
  for (const raw of tradition.terms) {
    const term = foldTraditionText(raw);
    if (!term || term.length < 3) continue;
    const regex = new RegExp(`(?:^|[^a-z0-9])${escapeRegex(term)}(?:$|[^a-z0-9])`);
    if (regex.test(haystack)) return true;
  }
  return false;
}

/** Return only local traditions for `country` that have at least one live station in `stations`. */
export function localSoundsForCountry(
  country: string,
  stations: readonly Station[],
  limit = 8,
): Array<{ id: string; label: string; count: number; tradition: RegionalTradition }> {
  const key = normalizeCountryKey(country);
  if (!key || stations.length === 0) return [];
  const candidates = REGIONAL_TRADITIONS.filter((tradition) =>
    tradition.countries.some((c) => normalizeCountryKey(c) === key),
  );
  const scored: Array<{ id: string; label: string; count: number; tradition: RegionalTradition }> = [];
  for (const tradition of candidates) {
    let count = 0;
    for (const station of stations) {
      if (stationMatchesTradition(station, tradition)) count += 1;
    }
    if (count > 0) {
      scored.push({ id: tradition.id, label: tradition.label, count, tradition });
    }
  }
  scored.sort((a, b) => b.count - a.count || a.label.localeCompare(b.label));
  return scored.slice(0, limit);
}
