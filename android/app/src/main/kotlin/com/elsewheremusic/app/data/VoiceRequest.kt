package com.elsewheremusic.app.data

/** "Hey Google, play Malayalam music on Elsewhere": what was asked, and which stations answer it. */

private val NOT_A_WORD = Regex("[^\\p{L}\\p{M}\\p{N}]+")

/** Words around the thing asked for. A station name keeps its other words. */
private val FILLER = setOf(
  "play", "listen", "to", "put", "on", "some", "a", "an", "the", "me", "my", "please",
  "music", "song", "songs", "radio", "station", "stations", "channel", "elsewhere",
  "from", "in", "something",
)

private fun words(text: String): List<String> = text.lowercase().split(NOT_A_WORD).filter { it.isNotEmpty() }

/** Empty when nothing in particular was asked for. */
fun voiceQuery(spoken: String): String = words(spoken).filterNot { it in FILLER }.joinToString(" ")

/**
 * Playable stations that carry every word of the query, best first. Whole words only, so
 * "air" never lands on "Fair FM". Spelling variants count (Calicut finds Kozhikode).
 */
fun voiceMatches(query: String, pool: List<Station>, failedIds: Set<String> = emptySet()): List<Station> {
  if (query.isBlank()) return emptyList()
  val terms = expandSearchTerms(query, maxTerms = 4).map(::words).filter { it.isNotEmpty() }
  val matches = pool
    .filter { it.playableUrl != null && it.uuid !in failedIds }
    .distinctBy(Station::uuid)
    .filter { station ->
      val carried = words(
        listOfNotNull(
          station.name,
          station.city,
          station.state,
          station.country,
          station.language,
          normalizeLanguages(station.language).joinToString(" "),
          station.resolvedTags.joinToString(" "),
        ).joinToString(" "),
      ).toSet()
      terms.any { term -> term.all { it in carried } }
    }
  return fuzzyRankSearchResults(query, matches, failedIds).take(MAX_MATCHES)
}

private const val MAX_MATCHES = 50
