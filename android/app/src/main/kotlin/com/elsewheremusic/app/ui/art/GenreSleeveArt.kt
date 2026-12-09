package com.elsewheremusic.app.ui.art

import com.elsewheremusic.app.data.GENRE_SLUGS
import com.elsewheremusic.app.R

/** Resource-safe name and stable seed shared with android/tools/covers/generate_covers.py. */
fun genreSleeveDrawableName(slug: String): String? =
  if (slug in GENRE_SLUGS) "genre_${slug.replace('-', '_')}" else null

/** Stable weighted character seed; unlike String.hashCode this is mirrored by the Python press. */
fun genreSleeveSeed(slug: String): Long =
  slug.withIndex().sumOf { (index, char) -> (index + 1L) * char.code }

/** Names expected in drawable-nodpi, in the same order as the genre register. */
val GENRE_SLEEVE_DRAWABLE_NAMES: Map<String, String> =
  GENRE_SLUGS.associateWith { requireNotNull(genreSleeveDrawableName(it)) }

/** Direct references keep every bundled asset visible to Android's release resource shrinker. */
val GENRE_SLEEVE_DRAWABLE_IDS: Map<String, Int> = mapOf(
  "pop" to R.drawable.genre_pop,
  "rock" to R.drawable.genre_rock,
  "electronic" to R.drawable.genre_electronic,
  "jazz" to R.drawable.genre_jazz,
  "hiphop-rnb" to R.drawable.genre_hiphop_rnb,
  "oldies" to R.drawable.genre_oldies,
  "classical" to R.drawable.genre_classical,
  "folk" to R.drawable.genre_folk,
  "film" to R.drawable.genre_film,
  "eclectic" to R.drawable.genre_eclectic,
  "country" to R.drawable.genre_country,
  "metal" to R.drawable.genre_metal,
  "latin" to R.drawable.genre_latin,
  "punk" to R.drawable.genre_punk,
  "christian" to R.drawable.genre_christian,
  "trance" to R.drawable.genre_trance,
)
