// Generated from app/data/vocabulary.json by scripts/generate-vocabulary.mjs. Do not edit.
package com.elsewheremusic.app.data

data class Hour(val bucket: String, val start: Int, val end: Int)

object Vocabulary {
    val soundSlugs = listOf(
        "pop",
        "rock",
        "electronic",
        "jazz",
        "hiphop-rnb",
        "oldies",
        "classical",
        "folk",
        "film",
        "eclectic",
        "country",
        "metal",
        "latin",
        "punk",
        "christian",
        "trance"
    )
    val hours = listOf(
        Hour("Night", 21, 5),
        Hour("Dawn", 5, 9),
        Hour("Midday", 9, 17),
        Hour("Dusk", 17, 21)
    )
}
