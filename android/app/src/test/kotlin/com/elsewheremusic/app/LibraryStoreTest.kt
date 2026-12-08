package com.elsewheremusic.app

import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.data.pushRecentList
import com.elsewheremusic.app.data.toggleKeptList
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryStoreTest {
  private fun station(id: String) = Station(uuid = id, name = id)

  @Test
  fun heartAddsNewestFirstAndRemovesOnSecondTap() {
    val two = toggleKeptList(toggleKeptList(emptyList(), station("a")), station("b"))
    assertEquals(listOf("b", "a"), two.map { it.uuid })
    assertEquals(listOf("b"), toggleKeptList(two, station("a")).map { it.uuid })
  }

  @Test
  fun recentMovesRepeatsToTheFrontAndStopsAtTheLimit() {
    var recent = emptyList<Station>()
    listOf("a", "b", "c", "a").forEach { recent = pushRecentList(recent, station(it), limit = 2) }
    assertEquals(listOf("a", "c"), recent.map { it.uuid })
  }
}
