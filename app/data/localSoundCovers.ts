export const LOCAL_SOUND_COVER_IDS = [
  "bollywood",
  "reggaeton",
  "americana",
  "reggae",
  "afrobeats",
  "banda",
  "italo-disco",
  "mpb",
  "bachata",
  "campursari",
  "cumbia",
  "gugak",
  "highlife",
  "j-pop",
  "kuthu",
  "carnatic",
  "ghazal",
  "city-pop",
  "k-pop",
  "fado",
  "flamenco",
  "bossa-nova",
  "samba",
  "chanson",
  "schlager",
  "amapiano",
  "tango",
  "salsa",
] as const;

export type LocalSoundCoverId = (typeof LOCAL_SOUND_COVER_IDS)[number];

const LOCAL_SOUND_COVER_SET: ReadonlySet<string> = new Set<string>(LOCAL_SOUND_COVER_IDS);

/**
 * Sister mapping so every non-generic tradition in REGIONAL_TRADITIONS resolves
 * to an authentic regional vinyl-sleeve cover in `/local-sound-covers/<id>.webp`.
 */
export const LOCAL_SOUND_SISTER_MAP: Readonly<Record<string, LocalSoundCoverId>> = {
  // South Asia
  gaana: "kuthu",
  kollywood: "kuthu",
  hindustani: "carnatic",
  raga: "carnatic",
  bhajan: "carnatic",
  "rabindra-sangeet": "carnatic",
  baul: "carnatic",
  qawwali: "ghazal",
  sufi: "ghazal",
  bhangra: "bollywood",
  giddha: "bollywood",
  tollywood: "bollywood",
  lavani: "bollywood",
  mappila: "bollywood",
  oppana: "bollywood",
  baila: "bollywood",
  "lok-dohori": "bollywood",

  // East & Southeast Asia
  enka: "city-pop",
  "shibuya-kei": "city-pop",
  gagaku: "gugak",
  trot: "gugak",
  pansori: "gugak",
  cantopop: "city-pop",
  mandopop: "j-pop",
  dangdut: "campursari",
  koplo: "campursari",
  gamelan: "campursari",
  kroncong: "campursari",
  "luk-thung": "campursari",
  "mor-lam": "campursari",
  opm: "j-pop",
  kundiman: "fado",
  "nhac-vang": "city-pop",

  // Middle East & North Africa
  rai: "ghazal",
  chaabi: "ghazal",
  gnawa: "ghazal",
  malouf: "ghazal",
  tarab: "ghazal",
  dabke: "ghazal",
  khaliji: "ghazal",
  arabesk: "ghazal",
  turku: "ghazal",
  fasil: "ghazal",
  "persian-classical": "ghazal",
  mizrahi: "ghazal",

  // Sub-Saharan Africa
  afrobeat: "afrobeats",
  juju: "afrobeats",
  fuji: "afrobeats",
  mbalax: "afrobeats",
  soukous: "highlife",
  ndombolo: "afrobeats",
  makossa: "highlife",
  "coupe-decale": "afrobeats",
  benga: "highlife",
  taarab: "highlife",
  "bongo-flava": "amapiano",
  marrabenta: "highlife",
  sega: "samba",
  gqom: "amapiano",
  kwaito: "amapiano",
  maskandi: "highlife",
  "ethio-jazz": "highlife",
  zamrock: "highlife",
  chimurenga: "highlife",
  "desert-blues": "americana",
  wassoulou: "afrobeats",
  kizomba: "fado",
  semba: "fado",
  kuduro: "afrobeats",
  morna: "fado",
  funana: "fado",

  // Europe & Mediterranean
  rebetiko: "fado",
  laiko: "fado",
  "canzone-napoletana": "flamenco",
  krautrock: "italo-disco",
  klezmer: "chanson",
  balkan: "banda",
  polka: "schlager",
  celtic: "americana",
  joik: "chanson",
  "gypsy-jazz": "chanson",

  // Latin America & Caribbean
  pagode: "samba",
  forro: "samba",
  sertanejo: "mpb",
  "funk-carioca": "reggaeton",
  chicha: "cumbia",
  vallenato: "cumbia",
  huayno: "cumbia",
  cueca: "flamenco",
  "son-cubano": "salsa",
  bolero: "bachata",
  merengue: "bachata",
  mariachi: "banda",
  ranchera: "banda",
  norteno: "banda",
  tejano: "banda",
  dub: "reggae",
  ska: "reggae",
  dancehall: "reggae",
  soca: "reggae",
  calypso: "reggae",
  zouk: "reggaeton",
  kompa: "reggaeton",

  // North America & Oceania
  bluegrass: "americana",
  zydeco: "americana",
  cajun: "americana",
  shoegaze: "italo-disco",
  hawaiian: "bossa-nova",
  "bush-ballad": "americana",
};

const LOCAL_SOUND_SLEEVE_FALLBACK: Readonly<Record<LocalSoundCoverId, string>> = {
  bollywood: "smoke",
  reggaeton: "aurora",
  americana: "horizon",
  reggae: "smoke",
  afrobeats: "papel",
  banda: "papel",
  "italo-disco": "pulse",
  mpb: "horizon",
  bachata: "smoke",
  campursari: "smoke",
  cumbia: "papel",
  gugak: "halo",
  highlife: "papel",
  "j-pop": "pulse",
  kuthu: "papel",
  carnatic: "halo",
  ghazal: "smoke",
  "city-pop": "aurora",
  "k-pop": "pulse",
  fado: "smoke",
  flamenco: "papel",
  "bossa-nova": "horizon",
  samba: "papel",
  chanson: "smoke",
  schlager: "halo",
  amapiano: "aurora",
  tango: "smoke",
  salsa: "papel",
};

export function localSoundCoverId(id: string): LocalSoundCoverId {
  const key = id.trim().toLowerCase();
  if (LOCAL_SOUND_COVER_SET.has(key)) return key as LocalSoundCoverId;
  return LOCAL_SOUND_SISTER_MAP[key] ?? "americana";
}

export function localSoundCoverSrc(id: string): string {
  return `/local-sound-covers/${localSoundCoverId(id)}.webp`;
}

export function localSoundSleeve(id: string): string {
  return LOCAL_SOUND_SLEEVE_FALLBACK[localSoundCoverId(id)];
}
