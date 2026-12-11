package com.elsewheremusic.app

import com.elsewheremusic.app.audio.AndroidAutoBrowseTree
import com.elsewheremusic.app.data.GENRE_SLUGS
import com.elsewheremusic.app.data.Station
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidAutoBrowseTreeTest {
  private val now = Instant.parse("2026-12-10T12:30:00Z")

  private fun station(id: String, tags: String = "", city: String = "Kochi") = Station(
    uuid = id, name = id, url = "https://radio.example/$id", tags = tags,
    country = "India", city = city, latitude = 10.0, longitude = 0.0,
  )

  @Test
  fun rootHasKeptLiveAndSixteenSoundsFolders() {
    val tree = AndroidAutoBrowseTree.build(
      kept = listOf(station("saved")), catalog = listOf(station("jazz", "jazz")), now = now,
    )

    assertEquals(listOf("Kept", "Live now", "Sounds"), tree.children.map { it.title })
    val sounds = tree.children.last()
    assertEquals(GENRE_SLUGS.size, sounds.children.size)
    assertEquals("jazz", sounds.children.first { it.id.endsWith(":jazz") }.children.single().station?.uuid)
    assertEquals("saved", tree.children[0].children.single().station?.uuid)
  }

  @Test
  fun treeIsSafeWithEmptyCachedDataAndSkipsUnplayableStations() {
    val tree = AndroidAutoBrowseTree.build(
      kept = listOf(station("no-stream").copy(url = "")),
      catalog = listOf(station("unplayable", "jazz").copy(url = "")), now = now,
    )

    assertTrue(tree.children[0].children.isEmpty())
    assertTrue(tree.children[1].children.isEmpty())
    assertTrue(tree.children[2].children.all { it.children.isEmpty() })
    assertFalse(tree.children.any { it.isPlayable })
  }

  @Test
  fun liveNowReusesPlaceHourPicksAndDeduplicatesStations() {
    val tree = AndroidAutoBrowseTree.build(
      kept = emptyList(), catalog = listOf(station("hour-pick")), now = now,
    )

    assertEquals(listOf("hour-pick"), tree.children[1].children.mapNotNull { it.station?.uuid })
  }
}
