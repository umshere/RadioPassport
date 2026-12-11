package com.elsewheremusic.app.audio

import com.elsewheremusic.app.data.GENRE_SLUGS
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.ui.night.hall.PlaceHour
import com.elsewheremusic.app.ui.night.hall.placeHourStations
import java.time.Instant
import java.util.Locale

/** Platform-independent browse data, kept separate so the tree can be tested on the JVM. */
internal data class AutoBrowseEntry(
  val id: String,
  val title: String,
  val station: Station? = null,
  val children: List<AutoBrowseEntry> = emptyList(),
) {
  val isPlayable: Boolean get() = station != null
}

internal object AndroidAutoBrowseTree {
  const val ROOT = "elsewhere:root"
  const val KEPT = "elsewhere:kept"
  const val LIVE_NOW = "elsewhere:live-now"
  const val SOUNDS = "elsewhere:sounds"

  fun build(kept: List<Station>, catalog: List<Station>, now: Instant): AutoBrowseEntry {
    val playableCatalog = catalog.filter { it.playableUrl != null }.distinctBy(Station::uuid)
    val hourPicks = PlaceHour.entries.flatMap { placeHourStations(playableCatalog, it, now) }
      .distinctBy(Station::uuid).take(12)
    val sounds = GENRE_SLUGS.map { slug ->
      val title = genreTitle(slug)
      AutoBrowseEntry(
        id = "${SOUNDS}:$slug",
        title = title,
        children = playableCatalog.filter { station -> matchesGenre(station, slug) }
          .take(30).map(::stationEntry),
      )
    }
    return AutoBrowseEntry(
      id = ROOT,
      title = "Elsewhere",
      children = listOf(
        AutoBrowseEntry(KEPT, "Kept", children = kept.filter { it.playableUrl != null }.distinctBy(Station::uuid).map(::stationEntry)),
        AutoBrowseEntry(LIVE_NOW, "Live now", children = hourPicks.map(::stationEntry)),
        AutoBrowseEntry(SOUNDS, "Sounds", children = sounds),
      ),
    )
  }

  private fun stationEntry(station: Station) =
    AutoBrowseEntry(id = "station:${station.uuid}", title = station.name, station = station)

  private fun matchesGenre(station: Station, slug: String): Boolean {
    val terms = when (slug) {
      "hiphop-rnb" -> setOf("hip hop", "hip-hop", "hiphop", "r&b", "rnb", "rap")
      "oldies" -> setOf("oldies", "oldies music", "classic hits")
      "film" -> setOf("film", "soundtrack", "cinema", "movie")
      else -> setOf(slug.replace('-', ' '))
    }
    val tags = station.resolvedTags.map { it.lowercase(Locale.ROOT) }
    return tags.any { tag -> terms.any { term -> tag.contains(term) } }
  }

  private fun genreTitle(slug: String): String = when (slug) {
    "hiphop-rnb" -> "Hip-hop / R&B"
    else -> slug.split('-', ' ').joinToString(" ") { it.replaceFirstChar(Char::uppercase) }
  }
}
