import type { Station } from "~/types/radio";

export type RegionalTradition = {
  id: string;
  label: string;
  /** Exact spelling variants and true equivalents ONLY (never distinct genres). */
  aliases: readonly string[];
  /** Culturally or musically related traditions (never used for exact classification). */
  related?: readonly string[];
  /** Normalized country names where this tradition is local. */
  countries: readonly string[];
  /** Broader catalog search fallbacks (used only when exact + aliases yield 0 hits). */
  fallbacks: readonly string[];
  /** Ambiguous English words match station tags only, never station names. */
  tagsOnly?: boolean;
};

/** Lowercase, strip diacritics, keep Unicode letters/digits, normalize punctuation to single spaces. */
export function foldTraditionText(value?: string | null): string {
  return (value ?? "")
    .toLowerCase()
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .replace(/[’`']/g, "")
    .replace(/[^\p{L}\p{N}\s-]/gu, " ")
    .replace(/\s+/g, " ")
    .trim();
}

const RAW_COUNTRY_ALIASES: Record<string, string> = {
  "the united states of america": "usa",
  "united states of america": "usa",
  "united states": "usa",
  "the united kingdom": "uk",
  "united kingdom": "uk",
  "great britain": "uk",
  "the republic of korea": "south korea",
  "republic of korea": "south korea",
  "korea, republic of": "south korea",
  "south korea": "south korea",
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

const COUNTRY_ALIASES: Record<string, string> = {};
for (const [rawKey, canonical] of Object.entries(RAW_COUNTRY_ALIASES)) {
  const foldedKey = foldTraditionText(rawKey);
  COUNTRY_ALIASES[foldedKey] = canonical;
  COUNTRY_ALIASES[foldedKey.replace(/^the\s+/, "")] = canonical;
}

export function normalizeCountryKey(country?: string | null): string {
  const folded = foldTraditionText(country);
  const stripped = folded.replace(/^the\s+/, "");
  return COUNTRY_ALIASES[folded] ?? COUNTRY_ALIASES[stripped] ?? stripped;
}

export const REGIONAL_TRADITIONS: readonly RegionalTradition[] = [
  // ---- South Asia ----
  { id: "kuthu", label: "Kuthu", aliases: ["kuthu", "dappankuthu"], related: ["gaana", "kollywood"], countries: ["india", "sri lanka", "singapore", "malaysia"], fallbacks: ["tamil"] },
  { id: "gaana", label: "Gaana", aliases: ["gaana", "gana"], related: ["kuthu", "kollywood"], countries: ["india"], fallbacks: ["kuthu", "tamil"] },
  { id: "carnatic", label: "Carnatic", aliases: ["carnatic", "karnatik"], related: ["hindustani"], countries: ["india", "sri lanka"], fallbacks: ["tamil", "india"] },
  { id: "hindustani", label: "Hindustani", aliases: ["hindustani", "khayal", "dhrupad"], related: ["carnatic", "raga"], countries: ["india", "pakistan", "bangladesh"], fallbacks: ["india"] },
  { id: "raga", label: "Raga", aliases: ["raga"], related: ["hindustani", "carnatic"], countries: ["india", "pakistan"], fallbacks: ["hindustani", "india"] },
  { id: "ghazal", label: "Ghazal", aliases: ["ghazal", "ghazals"], related: ["qawwali", "sufi"], countries: ["india", "pakistan"], fallbacks: ["urdu", "hindi"] },
  { id: "qawwali", label: "Qawwali", aliases: ["qawwali", "qawali"], related: ["sufi", "ghazal"], countries: ["pakistan", "india"], fallbacks: ["sufi", "pakistan"] },
  { id: "mappila", label: "Mappila", aliases: ["mappila", "mappila pattu"], related: ["oppana"], countries: ["india"], fallbacks: ["malayalam"] },
  { id: "oppana", label: "Oppana", aliases: ["oppana"], related: ["mappila"], countries: ["india"], fallbacks: ["mappila", "malayalam"] },
  { id: "bhangra", label: "Bhangra", aliases: ["bhangra"], related: ["giddha"], countries: ["india", "pakistan", "uk"], fallbacks: ["punjabi"] },
  { id: "giddha", label: "Giddha", aliases: ["giddha"], related: ["bhangra"], countries: ["india", "pakistan"], fallbacks: ["bhangra", "punjabi"] },
  { id: "bollywood", label: "Bollywood", aliases: ["bollywood", "filmi", "hindi film"], countries: ["india"], fallbacks: ["hindi"] },
  { id: "kollywood", label: "Kollywood", aliases: ["kollywood", "tamil film"], related: ["kuthu"], countries: ["india", "sri lanka"], fallbacks: ["tamil"] },
  { id: "tollywood", label: "Tollywood", aliases: ["tollywood", "telugu film"], countries: ["india"], fallbacks: ["telugu"] },
  { id: "rabindra-sangeet", label: "Rabindra Sangeet", aliases: ["rabindra sangeet", "rabindrasangeet"], countries: ["india", "bangladesh"], fallbacks: ["bengali", "india"] },
  { id: "baul", label: "Baul", aliases: ["baul", "baul gaan"], countries: ["india", "bangladesh"], fallbacks: ["bengali", "folk", "india"] },
  { id: "lavani", label: "Lavani", aliases: ["lavani"], countries: ["india"], fallbacks: ["marathi", "india"] },
  { id: "bhajan", label: "Bhajan", aliases: ["bhajan", "kirtan"], related: ["devotional"], countries: ["india", "nepal"], fallbacks: ["hindi", "india"] },
  { id: "sufi", label: "Sufi", aliases: ["sufi", "sufiana"], related: ["qawwali", "ghazal"], countries: ["pakistan", "india", "turkey"], fallbacks: ["qawwali", "pakistan"] },
  { id: "baila", label: "Baila", aliases: ["baila"], countries: ["sri lanka"], fallbacks: ["sinhala", "sri lanka"] },
  { id: "lok-dohori", label: "Lok Dohori", aliases: ["lok dohori", "dohori", "nepali folk"], countries: ["nepal"], fallbacks: ["nepali", "nepal"] },

  // ---- East & Southeast Asia ----
  { id: "enka", label: "Enka", aliases: ["enka"], countries: ["japan"], fallbacks: ["japanese"] },
  { id: "city-pop", label: "City Pop", aliases: ["city pop", "citypop"], related: ["j-pop"], countries: ["japan"], fallbacks: ["jpop", "japanese"] },
  { id: "j-pop", label: "J-Pop", aliases: ["j-pop", "jpop", "j pop"], related: ["city-pop"], countries: ["japan"], fallbacks: ["japanese"] },
  { id: "shibuya-kei", label: "Shibuya-kei", aliases: ["shibuya-kei", "shibuyakei"], related: ["j-pop"], countries: ["japan"], fallbacks: ["jpop", "japanese"] },
  { id: "gagaku", label: "Gagaku", aliases: ["gagaku"], countries: ["japan"], fallbacks: ["japanese", "japan"] },
  { id: "k-pop", label: "K-Pop", aliases: ["k-pop", "kpop", "k pop"], countries: ["south korea"], fallbacks: ["korean"] },
  { id: "trot", label: "Trot", aliases: ["trot", "ppongjjak"], countries: ["south korea"], fallbacks: ["korean"], tagsOnly: true },
  { id: "pansori", label: "Pansori", aliases: ["pansori"], related: ["gugak"], countries: ["south korea"], fallbacks: ["korean", "south korea"] },
  { id: "gugak", label: "Gugak", aliases: ["gugak"], related: ["pansori"], countries: ["south korea"], fallbacks: ["korean", "south korea"] },
  { id: "cantopop", label: "Cantopop", aliases: ["cantopop", "canto pop"], countries: ["hong kong", "china"], fallbacks: ["cantonese", "hong kong"] },
  { id: "mandopop", label: "Mandopop", aliases: ["mandopop", "mando pop"], countries: ["taiwan", "china", "singapore", "malaysia"], fallbacks: ["chinese"] },
  { id: "dangdut", label: "Dangdut", aliases: ["dangdut"], related: ["koplo", "campursari"], countries: ["indonesia"], fallbacks: ["indonesian"] },
  { id: "koplo", label: "Koplo", aliases: ["koplo", "dangdut koplo"], related: ["dangdut"], countries: ["indonesia"], fallbacks: ["dangdut", "indonesian"] },
  { id: "gamelan", label: "Gamelan", aliases: ["gamelan"], countries: ["indonesia"], fallbacks: ["indonesian"] },
  { id: "kroncong", label: "Kroncong", aliases: ["kroncong", "keroncong"], countries: ["indonesia"], fallbacks: ["indonesian"] },
  { id: "campursari", label: "Campursari", aliases: ["campursari"], related: ["dangdut"], countries: ["indonesia"], fallbacks: ["dangdut", "indonesian"] },
  { id: "luk-thung", label: "Luk Thung", aliases: ["luk thung", "lukthung"], related: ["mor-lam"], countries: ["thailand"], fallbacks: ["thai"] },
  { id: "mor-lam", label: "Mor Lam", aliases: ["mor lam", "morlam", "molam"], related: ["luk-thung"], countries: ["thailand", "laos"], fallbacks: ["thai", "thailand"] },
  { id: "opm", label: "OPM", aliases: ["opm", "pinoy pop"], related: ["kundiman"], countries: ["philippines"], fallbacks: ["tagalog", "philippines"] },
  { id: "kundiman", label: "Kundiman", aliases: ["kundiman"], related: ["opm"], countries: ["philippines"], fallbacks: ["tagalog", "philippines"] },
  { id: "nhac-vang", label: "V-Pop", aliases: ["v-pop", "vpop", "nhac vang", "cai luong"], countries: ["vietnam"], fallbacks: ["vietnamese", "vietnam"] },

  // ---- Middle East & North Africa ----
  { id: "rai", label: "Raï", aliases: ["rai"], countries: ["algeria", "morocco", "france"], fallbacks: ["arabic", "algeria"] },
  { id: "chaabi", label: "Chaabi", aliases: ["chaabi", "shaabi"], countries: ["morocco", "algeria", "egypt"], fallbacks: ["arabic", "morocco"] },
  { id: "gnawa", label: "Gnawa", aliases: ["gnawa", "gnaoua"], countries: ["morocco"], fallbacks: ["morocco", "arabic"] },
  { id: "malouf", label: "Malouf", aliases: ["malouf", "andalusi"], countries: ["tunisia", "algeria", "morocco"], fallbacks: ["arabic", "tunisia"] },
  { id: "tarab", label: "Tarab", aliases: ["tarab"], related: ["maqam", "oud"], countries: ["egypt", "lebanon", "syria", "iraq"], fallbacks: ["arabic"] },
  { id: "dabke", label: "Dabke", aliases: ["dabke", "dabka"], countries: ["lebanon", "syria", "jordan", "palestine"], fallbacks: ["arabic", "lebanon"] },
  { id: "khaliji", label: "Khaliji", aliases: ["khaliji", "khaleeji"], countries: ["saudi arabia", "united arab emirates", "kuwait", "qatar"], fallbacks: ["arabic"] },
  { id: "arabesk", label: "Arabesk", aliases: ["arabesk"], countries: ["turkey"], fallbacks: ["turkish"] },
  { id: "turku", label: "Türkü", aliases: ["turku", "halk muzigi"], countries: ["turkey"], fallbacks: ["turkish"] },
  { id: "fasil", label: "Fasıl", aliases: ["fasil", "sanat muzigi"], countries: ["turkey"], fallbacks: ["turkish", "turkey"] },
  { id: "persian-classical", label: "Persian Classical", aliases: ["persian classical", "dastgah", "sonnati"], countries: ["iran"], fallbacks: ["persian", "iran"] },
  { id: "mizrahi", label: "Mizrahi", aliases: ["mizrahi"], countries: ["israel"], fallbacks: ["hebrew", "israel"] },

  // ---- Sub-Saharan Africa ----
  { id: "afrobeat", label: "Afrobeat", aliases: ["afrobeat"], related: ["afrobeats", "highlife"], countries: ["nigeria", "ghana"], fallbacks: ["afrobeats", "nigeria"] },
  { id: "afrobeats", label: "Afrobeats", aliases: ["afrobeats"], related: ["afrobeat", "amapiano"], countries: ["nigeria", "ghana"], fallbacks: ["afrobeat", "nigeria"] },
  { id: "highlife", label: "Highlife", aliases: ["highlife"], related: ["afrobeat"], countries: ["ghana", "nigeria"], fallbacks: ["ghana", "afrobeat"] },
  { id: "juju", label: "Jùjú", aliases: ["juju"], related: ["afrobeat", "fuji"], countries: ["nigeria"], fallbacks: ["afrobeat", "nigeria"] },
  { id: "fuji", label: "Fuji", aliases: ["fuji"], related: ["juju", "afrobeat"], countries: ["nigeria"], fallbacks: ["afrobeat", "nigeria"], tagsOnly: true },
  { id: "amapiano", label: "Amapiano", aliases: ["amapiano"], related: ["gqom", "kwaito"], countries: ["south africa"], fallbacks: ["south africa"] },
  { id: "gqom", label: "Gqom", aliases: ["gqom"], related: ["amapiano", "kwaito"], countries: ["south africa"], fallbacks: ["amapiano", "south africa"] },
  { id: "kwaito", label: "Kwaito", aliases: ["kwaito"], related: ["amapiano", "gqom"], countries: ["south africa"], fallbacks: ["amapiano", "south africa"] },
  { id: "maskandi", label: "Maskandi", aliases: ["maskandi"], countries: ["south africa"], fallbacks: ["south africa"] },
  { id: "mbalax", label: "Mbalax", aliases: ["mbalax"], countries: ["senegal", "gambia"], fallbacks: ["senegal"] },
  { id: "soukous", label: "Soukous", aliases: ["soukous", "rumba congolaise"], related: ["ndombolo"], countries: ["congo"], fallbacks: ["congo"] },
  { id: "ndombolo", label: "Ndombolo", aliases: ["ndombolo"], related: ["soukous"], countries: ["congo"], fallbacks: ["soukous", "congo"] },
  { id: "kizomba", label: "Kizomba", aliases: ["kizomba"], related: ["semba", "kuduro"], countries: ["angola", "portugal", "cape verde"], fallbacks: ["angola", "portuguese"] },
  { id: "semba", label: "Semba", aliases: ["semba"], related: ["kizomba"], countries: ["angola"], fallbacks: ["kizomba", "angola", "portuguese"] },
  { id: "kuduro", label: "Kuduro", aliases: ["kuduro"], related: ["kizomba"], countries: ["angola", "portugal"], fallbacks: ["angola", "portuguese"] },
  { id: "morna", label: "Morna", aliases: ["morna"], related: ["coladeira", "funana"], countries: ["cape verde", "portugal"], fallbacks: ["cape verde", "portuguese"] },
  { id: "funana", label: "Funaná", aliases: ["funana", "coladeira"], related: ["morna"], countries: ["cape verde", "portugal"], fallbacks: ["morna", "cape verde", "portuguese"] },
  { id: "benga", label: "Benga", aliases: ["benga"], countries: ["kenya"], fallbacks: ["kenya", "swahili"] },
  { id: "taarab", label: "Taarab", aliases: ["taarab"], related: ["bongo-flava"], countries: ["tanzania", "kenya"], fallbacks: ["swahili", "tanzania"] },
  { id: "bongo-flava", label: "Bongo Flava", aliases: ["bongo flava"], related: ["taarab"], countries: ["tanzania"], fallbacks: ["swahili", "tanzania"] },
  { id: "ethio-jazz", label: "Ethio-jazz", aliases: ["ethio-jazz", "ethio jazz", "tizita"], countries: ["ethiopia"], fallbacks: ["ethiopia", "jazz"] },
  { id: "zamrock", label: "Zamrock", aliases: ["zamrock"], countries: ["zambia"], fallbacks: ["zambia", "rock"] },
  { id: "chimurenga", label: "Chimurenga", aliases: ["chimurenga", "mbira"], countries: ["zimbabwe"], fallbacks: ["zimbabwe"] },
  { id: "makossa", label: "Makossa", aliases: ["makossa"], related: ["bikutsi"], countries: ["cameroon"], fallbacks: ["cameroon"] },
  { id: "coupe-decale", label: "Coupé-Décalé", aliases: ["coupe-decale", "coupe decale"], related: ["zouglou"], countries: ["ivory coast"], fallbacks: ["ivory coast", "afrobeats"] },
  { id: "desert-blues", label: "Desert Blues", aliases: ["desert blues", "assouf", "tishoumaren", "tuareg"], countries: ["mali", "niger"], fallbacks: ["mali", "blues"] },
  { id: "wassoulou", label: "Wassoulou", aliases: ["wassoulou"], related: ["griot", "kora"], countries: ["mali", "senegal", "guinea"], fallbacks: ["mali", "senegal"] },
  { id: "marrabenta", label: "Marrabenta", aliases: ["marrabenta"], countries: ["mozambique"], fallbacks: ["mozambique", "portuguese"] },
  { id: "sega", label: "Sega", aliases: ["sega"], related: ["maloya"], countries: ["mauritius", "reunion"], fallbacks: ["mauritius", "reunion"] },

  // ---- Europe & Mediterranean ----
  { id: "fado", label: "Fado", aliases: ["fado"], countries: ["portugal"], fallbacks: ["portuguese"] },
  { id: "flamenco", label: "Flamenco", aliases: ["flamenco"], related: ["sevillanas", "copla"], countries: ["spain"], fallbacks: ["spanish"] },
  { id: "rebetiko", label: "Rebetiko", aliases: ["rebetiko", "rembetiko"], related: ["laiko"], countries: ["greece"], fallbacks: ["greek"] },
  { id: "laiko", label: "Laïko", aliases: ["laiko", "entechno"], related: ["rebetiko"], countries: ["greece", "cyprus"], fallbacks: ["greek"] },
  { id: "chanson", label: "Chanson", aliases: ["chanson", "chanson francaise"], related: ["musette", "ye-ye"], countries: ["france", "belgium", "switzerland"], fallbacks: ["french"] },
  { id: "canzone-napoletana", label: "Napoletana", aliases: ["canzone napoletana", "neapolitan", "napoletana"], related: ["tarantella"], countries: ["italy"], fallbacks: ["italian"] },
  { id: "italo-disco", label: "Italo Disco", aliases: ["italo disco", "italo-disco", "italodisco"], countries: ["italy"], fallbacks: ["italian", "disco"] },
  { id: "schlager", label: "Schlager", aliases: ["schlager"], related: ["volksmusik"], countries: ["germany", "austria", "switzerland"], fallbacks: ["german"] },
  { id: "krautrock", label: "Krautrock", aliases: ["krautrock"], countries: ["germany"], fallbacks: ["german", "rock"] },
  { id: "klezmer", label: "Klezmer", aliases: ["klezmer"], countries: ["israel", "poland", "ukraine", "usa"], fallbacks: ["folk"] },
  { id: "balkan", label: "Balkan", aliases: ["balkan", "balkan brass"], related: ["sevdalinka", "turbo-folk", "manele"], countries: ["serbia", "romania", "bulgaria", "bosnia and herzegovina", "croatia"], fallbacks: ["folk"] },
  { id: "polka", label: "Polka", aliases: ["polka"], related: ["czardas"], countries: ["poland", "czechia", "hungary", "germany"], fallbacks: ["folk"] },
  { id: "celtic", label: "Celtic", aliases: ["celtic", "irish trad", "sean-nos"], related: ["ceili"], countries: ["ireland", "uk"], fallbacks: ["irish", "ireland"] },
  { id: "joik", label: "Joik", aliases: ["joik", "yoik"], countries: ["norway", "sweden", "finland"], fallbacks: ["folk", "norway", "sweden"] },
  { id: "gypsy-jazz", label: "Gypsy Jazz", aliases: ["gypsy jazz", "jazz manouche", "manouche"], related: ["jazz"], countries: ["france", "belgium"], fallbacks: ["jazz", "french"] },
  { id: "classical", label: "Classical", aliases: ["classical"], related: ["opera", "baroque"], countries: ["austria", "germany", "italy", "france", "uk", "russia"], fallbacks: ["opera"] },
  { id: "opera", label: "Opera", aliases: ["opera"], related: ["classical"], countries: ["italy", "austria", "germany", "france"], fallbacks: ["classical"] },
  { id: "baroque", label: "Baroque", aliases: ["baroque"], related: ["classical"], countries: ["italy", "germany", "austria", "france"], fallbacks: ["classical"] },

  // ---- Latin America & Caribbean ----
  { id: "samba", label: "Samba", aliases: ["samba"], related: ["pagode", "bossa-nova"], countries: ["brazil"], fallbacks: ["brazil", "portuguese"] },
  { id: "pagode", label: "Pagode", aliases: ["pagode"], related: ["samba"], countries: ["brazil"], fallbacks: ["samba", "brazil"] },
  { id: "bossa-nova", label: "Bossa Nova", aliases: ["bossa nova", "bossa"], related: ["samba", "mpb"], countries: ["brazil"], fallbacks: ["brazil", "portuguese"] },
  { id: "forro", label: "Forró", aliases: ["forro", "baiao"], countries: ["brazil"], fallbacks: ["brazil", "portuguese"] },
  { id: "sertanejo", label: "Sertanejo", aliases: ["sertanejo", "caipira"], countries: ["brazil"], fallbacks: ["brazil"] },
  { id: "mpb", label: "MPB", aliases: ["mpb"], related: ["choro", "tropicalia", "axe"], countries: ["brazil"], fallbacks: ["brazil"] },
  { id: "funk-carioca", label: "Funk Carioca", aliases: ["funk carioca", "baile funk"], countries: ["brazil"], fallbacks: ["funk", "brazil"] },
  { id: "tango", label: "Tango", aliases: ["tango"], related: ["milonga"], countries: ["argentina", "uruguay"], fallbacks: ["argentina"] },
  { id: "folklore-argentino", label: "Folklore", aliases: ["chacarera", "zamba", "chamame"], countries: ["argentina"], fallbacks: ["folklore", "argentina"] },
  { id: "cumbia", label: "Cumbia", aliases: ["cumbia", "cumbia villera"], related: ["chicha", "vallenato"], countries: ["colombia", "peru", "mexico", "argentina"], fallbacks: ["latin", "spanish"] },
  { id: "chicha", label: "Chicha", aliases: ["chicha"], related: ["cumbia"], countries: ["peru"], fallbacks: ["cumbia", "peru", "latin"] },
  { id: "vallenato", label: "Vallenato", aliases: ["vallenato"], related: ["cumbia", "champeta"], countries: ["colombia"], fallbacks: ["cumbia", "colombia"] },
  { id: "salsa", label: "Salsa", aliases: ["salsa"], related: ["son-cubano", "timba"], countries: ["cuba", "puerto rico", "colombia", "venezuela"], fallbacks: ["latin"] },
  { id: "son-cubano", label: "Son Cubano", aliases: ["son cubano"], related: ["salsa"], countries: ["cuba"], fallbacks: ["salsa", "latin"] },
  { id: "bolero", label: "Bolero", aliases: ["bolero"], related: ["trova"], countries: ["cuba", "mexico", "colombia", "peru"], fallbacks: ["latin", "spanish"] },
  { id: "merengue", label: "Merengue", aliases: ["merengue"], related: ["bachata"], countries: ["dominican republic", "puerto rico"], fallbacks: ["latin"] },
  { id: "bachata", label: "Bachata", aliases: ["bachata"], related: ["merengue"], countries: ["dominican republic"], fallbacks: ["latin"] },
  { id: "reggaeton", label: "Reggaeton", aliases: ["reggaeton", "dembow"], countries: ["puerto rico", "colombia", "dominican republic", "panama"], fallbacks: ["latin"] },
  { id: "mariachi", label: "Mariachi", aliases: ["mariachi"], related: ["ranchera"], countries: ["mexico"], fallbacks: ["ranchera", "mexico"] },
  { id: "ranchera", label: "Ranchera", aliases: ["ranchera"], related: ["mariachi"], countries: ["mexico"], fallbacks: ["mariachi", "mexico"] },
  { id: "norteno", label: "Norteño", aliases: ["norteno"], related: ["banda", "corrido"], countries: ["mexico"], fallbacks: ["banda", "mexico"] },
  { id: "banda", label: "Banda", aliases: ["banda"], related: ["norteno"], countries: ["mexico"], fallbacks: ["norteno", "mexico"], tagsOnly: true },
  { id: "huayno", label: "Huayno", aliases: ["huayno", "marinera"], related: ["andean"], countries: ["peru", "bolivia", "ecuador"], fallbacks: ["peru", "latin"] },
  { id: "cueca", label: "Cueca", aliases: ["cueca"], countries: ["chile"], fallbacks: ["chile", "latin"] },
  { id: "reggae", label: "Reggae", aliases: ["reggae", "roots reggae"], related: ["dub", "ska", "dancehall"], countries: ["jamaica"], fallbacks: ["jamaica"] },
  { id: "dub", label: "Dub", aliases: ["dub"], related: ["reggae"], countries: ["jamaica", "uk"], fallbacks: ["reggae"], tagsOnly: true },
  { id: "ska", label: "Ska", aliases: ["ska"], related: ["reggae"], countries: ["jamaica", "uk"], fallbacks: ["reggae"], tagsOnly: true },
  { id: "dancehall", label: "Dancehall", aliases: ["dancehall"], related: ["reggae"], countries: ["jamaica"], fallbacks: ["reggae"] },
  { id: "soca", label: "Soca", aliases: ["soca"], related: ["calypso"], countries: ["trinidad", "barbados", "guyana"], fallbacks: ["calypso", "trinidad"] },
  { id: "calypso", label: "Calypso", aliases: ["calypso"], related: ["soca"], countries: ["trinidad", "barbados"], fallbacks: ["soca", "trinidad"] },
  { id: "zouk", label: "Zouk", aliases: ["zouk"], related: ["kompa"], countries: ["haiti", "guadeloupe", "martinique", "france"], fallbacks: ["kompa", "haiti"] },
  { id: "kompa", label: "Kompa", aliases: ["kompa", "compas"], related: ["zouk"], countries: ["haiti"], fallbacks: ["zouk", "haiti"] },

  // ---- North America & Oceania ----
  { id: "bluegrass", label: "Bluegrass", aliases: ["bluegrass"], related: ["country", "americana"], countries: ["usa"], fallbacks: ["country"] },
  { id: "americana", label: "Americana", aliases: ["americana"], related: ["country", "bluegrass", "folk"], countries: ["usa"], fallbacks: ["country", "folk"] },
  { id: "country", label: "Country", aliases: ["country", "honky tonk", "outlaw country"], related: ["bluegrass", "americana"], countries: ["usa", "canada", "australia"], fallbacks: [], tagsOnly: true },
  { id: "blues", label: "Blues", aliases: ["blues", "delta blues", "chicago blues"], countries: ["usa"], fallbacks: [], tagsOnly: true },
  { id: "zydeco", label: "Zydeco", aliases: ["zydeco"], related: ["cajun"], countries: ["usa"], fallbacks: ["cajun", "blues"] },
  { id: "cajun", label: "Cajun", aliases: ["cajun"], related: ["zydeco"], countries: ["usa"], fallbacks: ["zydeco", "folk"] },
  { id: "tejano", label: "Tejano", aliases: ["tejano"], related: ["conjunto"], countries: ["usa", "mexico"], fallbacks: ["mexico", "latin"] },
  { id: "gospel", label: "Gospel", aliases: ["gospel"], countries: ["usa", "nigeria", "south africa"], fallbacks: [], tagsOnly: true },
  { id: "soul", label: "Soul", aliases: ["soul", "motown"], related: ["funk", "gospel"], countries: ["usa", "uk"], fallbacks: ["funk"], tagsOnly: true },
  { id: "funk", label: "Funk", aliases: ["funk"], related: ["soul", "disco"], countries: ["usa", "uk"], fallbacks: ["soul"], tagsOnly: true },
  { id: "jazz", label: "Jazz", aliases: ["jazz", "bebop"], related: ["swing", "blues"], countries: ["usa", "france", "japan"], fallbacks: [] },
  { id: "swing", label: "Swing", aliases: ["swing"], related: ["jazz"], countries: ["usa"], fallbacks: ["jazz"], tagsOnly: true },
  { id: "hip-hop", label: "Hip-Hop", aliases: ["hip-hop", "hip hop", "boom bap"], related: ["rap"], countries: ["usa", "uk", "france"], fallbacks: ["rap"] },
  { id: "rap", label: "Rap", aliases: ["rap"], related: ["hip-hop"], countries: ["usa", "uk", "france"], fallbacks: ["hip-hop"], tagsOnly: true },
  { id: "electronic", label: "Electronic", aliases: ["electronic", "electronica"], related: ["house", "techno", "trance", "ambient"], countries: ["germany", "uk", "netherlands", "usa"], fallbacks: ["house", "techno"] },
  { id: "house", label: "House", aliases: ["house", "deep house", "tech house"], related: ["electronic", "techno"], countries: ["usa", "uk", "germany"], fallbacks: ["electronic"], tagsOnly: true },
  { id: "techno", label: "Techno", aliases: ["techno"], related: ["electronic", "house"], countries: ["germany", "usa", "uk"], fallbacks: ["electronic"], tagsOnly: true },
  { id: "trance", label: "Trance", aliases: ["trance"], related: ["electronic"], countries: ["netherlands", "germany"], fallbacks: ["electronic"], tagsOnly: true },
  { id: "ambient", label: "Ambient", aliases: ["ambient"], related: ["electronic"], countries: ["uk", "germany"], fallbacks: ["electronic"], tagsOnly: true },
  { id: "dubstep", label: "Dubstep", aliases: ["dubstep"], related: ["electronic", "dub"], countries: ["uk"], fallbacks: ["electronic"] },
  { id: "synthwave", label: "Synthwave", aliases: ["synthwave"], related: ["electronic"], countries: ["usa", "france", "sweden"], fallbacks: ["electronic"] },
  { id: "lofi", label: "Lo-Fi", aliases: ["lofi", "lo-fi"], related: ["chillout"], countries: ["usa", "japan"], fallbacks: ["chillout"] },
  { id: "indie", label: "Indie", aliases: ["indie", "indie rock", "indie pop"], related: ["shoegaze"], countries: ["uk", "usa"], fallbacks: ["rock"], tagsOnly: true },
  { id: "shoegaze", label: "Shoegaze", aliases: ["shoegaze"], related: ["indie"], countries: ["uk", "usa"], fallbacks: ["indie", "rock"] },
  { id: "folk", label: "Folk", aliases: ["folk"], countries: ["usa", "uk", "ireland", "canada"], fallbacks: [], tagsOnly: true },
  { id: "hawaiian", label: "Hawaiian", aliases: ["hawaiian", "slack key", "mele"], countries: ["usa"], fallbacks: ["usa"] },
  { id: "bush-ballad", label: "Bush Ballad", aliases: ["bush ballad", "waiata"], countries: ["australia", "new zealand"], fallbacks: ["australia", "new zealand", "folk"] },
];

type CompiledMatcher = {
  tradition: RegionalTradition;
  exactTerms: ReadonlySet<string>;
  tagRegexes: readonly RegExp[];
  nameRegexes: readonly RegExp[];
  countryKeys: ReadonlySet<string>;
};

const TERM_TO_TRADITION = new Map<string, RegionalTradition>();
const SORTED_TERMS: Array<{ term: string; tradition: RegionalTradition; regex: RegExp }> = [];
const COMPILED_BY_ID = new Map<string, CompiledMatcher>();

function escapeRegex(value: string): string {
  return value.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
}

function makeBoundaryRegex(term: string): RegExp {
  return new RegExp(`(?:^|[^\\p{L}\\p{N}])${escapeRegex(term)}(?:$|[^\\p{L}\\p{N}])`, "u");
}

const allTermsSet = new Set<string>();
for (const tradition of REGIONAL_TRADITIONS) {
  const exactTerms = new Set<string>();
  const tagRegexes: RegExp[] = [];
  const nameRegexes: RegExp[] = [];

  for (const raw of [tradition.id, tradition.label, ...tradition.aliases]) {
    const folded = foldTraditionText(raw);
    if (!folded) continue;
    allTermsSet.add(folded);
    exactTerms.add(folded);
    if (!TERM_TO_TRADITION.has(folded)) TERM_TO_TRADITION.set(folded, tradition);
    if (folded.length >= 3) {
      const rx = makeBoundaryRegex(folded);
      tagRegexes.push(rx);
      if (!tradition.tagsOnly) nameRegexes.push(rx);
    }
  }

  COMPILED_BY_ID.set(tradition.id, {
    tradition,
    exactTerms,
    tagRegexes,
    nameRegexes,
    countryKeys: new Set(tradition.countries.map(normalizeCountryKey)),
  });
}

for (const [term, tradition] of TERM_TO_TRADITION.entries()) {
  if (term.length < 3) continue;
  SORTED_TERMS.push({
    term,
    tradition,
    regex: makeBoundaryRegex(term),
  });
}
// Longest terms first so "bossa nova" beats "bossa" and "j pop" beats "pop".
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
    if (entry.regex.test(folded)) return entry.tradition;
  }
  return null;
}

/**
 * Match a station's tags independently (never concatenating tags + name, so
 * separate tags "city" + "pop" never falsely form "City Pop"). Ambiguous words
 * marked `tagsOnly` never inspect the station name.
 */
export function stationMatchesTradition(
  station: Pick<Station, "tags" | "name">,
  tradition: RegionalTradition,
): boolean {
  const matcher = COMPILED_BY_ID.get(tradition.id);
  if (!matcher) return false;

  const rawTags = (station.tags ?? "").split(/[,;|/]+/);
  for (const rawTag of rawTags) {
    const tag = foldTraditionText(rawTag);
    if (!tag) continue;
    if (matcher.exactTerms.has(tag)) return true;
    for (const rx of matcher.tagRegexes) {
      if (rx.test(tag)) return true;
    }
  }

  if (!tradition.tagsOnly && matcher.nameRegexes.length > 0) {
    const foldedName = foldTraditionText(station.name);
    if (foldedName) {
      for (const rx of matcher.nameRegexes) {
        if (rx.test(foldedName)) return true;
      }
    }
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
  const scored: Array<{ id: string; label: string; count: number; tradition: RegionalTradition }> = [];
  for (const tradition of REGIONAL_TRADITIONS) {
    const matcher = COMPILED_BY_ID.get(tradition.id);
    if (!matcher || !matcher.countryKeys.has(key)) continue;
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

/**
 * Broad Western top-level genres that already have dedicated sleeves in Home's
 * "By sound" strip — excluded from the "Local sounds" shelf so it highlights
 * distinctive regional traditions instead.
 */
const GENERIC_BY_SOUND_IDS = new Set<string>([
  "electronic", "house", "techno", "trance", "ambient", "dubstep", "synthwave",
  "hip-hop", "rap", "jazz", "blues", "classical", "opera", "baroque",
  "country", "gospel", "soul", "funk", "indie", "folk", "lofi", "swing",
  "folklore-argentino",
]);

function displayCountryLabel(raw?: string): string {
  const value = (raw ?? "").trim().toLowerCase();
  if (value === "usa") return "USA";
  if (value === "uk") return "UK";
  return value
    .split(/\s+/)
    .filter(Boolean)
    .map((word) => word.charAt(0).toUpperCase() + word.slice(1))
    .join(" ");
}

export type HomeLocalSound = {
  id: string;
  label: string;
  country: string;
  count: number;
};

/**
 * Live-backed regional traditions for the Home "Local sounds" shelf.
 * Deduplicates stations by UUID, excludes broad Western genres already shown
 * in "By sound", drops 0-count entries, and diversifies countries across the
 * opening cards so the shelf reads like a world tour.
 */
export function homeLocalSounds(
  stations: readonly Station[],
  limit = 14,
): HomeLocalSound[] {
  if (stations.length === 0 || limit <= 0) return [];
  const seen = new Set<string>();
  const unique: Station[] = [];
  for (const station of stations) {
    if (!station?.uuid || seen.has(station.uuid)) continue;
    seen.add(station.uuid);
    unique.push(station);
  }

  const hits: HomeLocalSound[] = [];
  for (const tradition of REGIONAL_TRADITIONS) {
    if (GENERIC_BY_SOUND_IDS.has(tradition.id)) continue;
    let count = 0;
    for (const station of unique) {
      if (stationMatchesTradition(station, tradition)) count += 1;
    }
    if (count > 0) {
      hits.push({
        id: tradition.id,
        label: tradition.label,
        country: displayCountryLabel(tradition.countries[0]),
        count,
      });
    }
  }

  hits.sort((a, b) => b.count - a.count || a.label.localeCompare(b.label));

  // First pass picks one top live tradition per country for geographic variety;
  // second pass fills remaining slots by live station count.
  const out: HomeLocalSound[] = [];
  const pickedIds = new Set<string>();
  const seenCountries = new Set<string>();
  for (const item of hits) {
    if (out.length >= limit) break;
    const cKey = item.country.toLowerCase();
    if (seenCountries.has(cKey)) continue;
    seenCountries.add(cKey);
    pickedIds.add(item.id);
    out.push(item);
  }
  for (const item of hits) {
    if (out.length >= limit) break;
    if (pickedIds.has(item.id)) continue;
    out.push(item);
  }
  return out;
}
