/**
 * What the hand-picked stations play, labelled by hand on 2026-12-12 from each
 * station's own tags: film, hits or a music genre means mostly music;
 * devotional means religious; public or community radio with neither means a
 * mix. It describes how a station presents itself, never what is on air.
 * Used only to match "a music station in this city".
 */
const byFormat = {
  mostly_music: [
    "ananthapuri-fm-thiruvananthapuram", "radio-kochi", "radio-digital-malayali", "radio-keral", "radio-malabar",
    "vb-malayalam", "air-raagam", "radio-mango", "radio-suno-917", "radio-suno-876-bahrain", "aural-radio-kerala-thrissur", "radio-olive-1063", "air-vividh-bharati-mumbai",
    "kexp-seattle", "radio-paradise-main", "fip-paris", "nts-london",
  ],
  religious: [
    "luminous-radio", "luminous-radio-live", "luminous-radio-english", "luminous-radio-hindi", "luminous-radio-tamil",
  ],
  mixed: [
    "air-malayalam-thiruvananthapuram", "akashvani-kochi", "akashvani-kannur", "fm-rainbow-kochi", "akashvani-calicut",
    "akashvani-kozhikode-real-fm", "akashvani-manjeri", "akashvani-thrissur", "akashvani-kerala", "akashvani-devikulam",
    "akashvani-kavaratti", "radio-macfast", "qfm-malayalam-986-doha",
  ],
} as const;

export const CURATED_FORMATS: Readonly<Record<string, string>> = Object.fromEntries(
  Object.entries(byFormat).flatMap(([format, ids]) => ids.map((id) => [`ew-curated-${id}`, format])),
);
