// Renders android/.../data/Vocabulary.kt from the shared vocabulary JSON. Pure, so a test can
// compare the committed file to this output and fail when someone forgets to regenerate.
const quote = (value) => JSON.stringify(value);

export function renderVocabularyKotlin(vocabulary) {
  const slugs = vocabulary.sounds.map((sound) => `        ${quote(sound.slug)}`).join(",\n");
  const hours = vocabulary.hours
    .map((hour) => `        Hour(${quote(hour.bucket)}, ${hour.start}, ${hour.end})`)
    .join(",\n");
  return `// Generated from app/data/vocabulary.json by scripts/generate-vocabulary.mjs. Do not edit.
package com.elsewheremusic.app.data

data class Hour(val bucket: String, val start: Int, val end: Int)

object Vocabulary {
    val soundSlugs = listOf(
${slugs}
    )
    val hours = listOf(
${hours}
    )
}
`;
}
