/** Words whose period belongs to them: "St. Louis", "Mt. Fuji", "Dr. Dre". */
const ABBREVIATION = /\b(?:mr|mrs|ms|dr|prof|st|mt|ft|jr|sr|gen|lt|col|sgt|capt|rev|fr|vs|approx|ca|[A-Z])\.$/i;
/** "U.S.", "e.g.", "A.R." */
const INITIALISM = /\b(?:[A-Za-z]\.){2,}$/;
/** After an initialism, only these read as a new sentence ("…in the U.S. It is…"). */
const OPENER = /^(?:The|It|Its|He|She|They|His|Her|Their|This|These|In|On|As|At|After|Today)\b/;

/**
 * Whole sentences of a prose snippet. A period only ends one when it is not
 * part of an abbreviation, so a fact is never cut into a different claim.
 * Trailing text without a final mark is left out.
 */
export function splitSentences(text: string): string[] {
  const flat = text.replace(/\s+/g, " ").trim();
  const sentences: string[] = [];
  let start = 0;
  for (const mark of flat.matchAll(/[.!?]+["'”’)\]]*(?= |$)/g)) {
    const end = mark.index! + mark[0].length;
    const sentence = flat.slice(start, end).trim();
    const rest = flat.slice(end).trimStart();
    if (rest) {
      if (/^\p{Ll}/u.test(rest)) continue;
      if (INITIALISM.test(sentence)) {
        if (!OPENER.test(rest)) continue;
      } else if (ABBREVIATION.test(sentence)) continue;
    }
    sentences.push(sentence);
    start = end;
  }
  return sentences;
}
