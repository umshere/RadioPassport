package com.elsewheremusic.app

import com.elsewheremusic.app.audio.RoomState
import com.elsewheremusic.app.audio.SignalState
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.data.pushRecentList
import com.elsewheremusic.app.data.toggleKeptList
import com.elsewheremusic.app.ui.screens.recentlyPlayedStations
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

  @Test
  fun recentlyPlayedOmitsTheActiveStreamByIdAndPreservesOrder() {
    val recent = listOf(station("a"), station("b"), station("c"))
    val room = RoomState(station = station("b").copy(name = "Updated name"), signal = SignalState.LIVE)

    assertEquals(listOf("a", "c"), recentlyPlayedStations(recent, room).map { it.uuid })
    assertEquals(listOf("a", "c"), recentlyPlayedStations(recent, room.copy(signal = SignalState.BUFFERING)).map { it.uuid })
    assertEquals(emptyList<Station>(), recentlyPlayedStations(listOf(station("b")), room))
  }

  @Test
  fun recentlyPlayedIncludesTheLastStationWhenIdleOrPaused() {
    val recent = listOf(station("a"), station("b"))
    val paused = RoomState(station = recent.first(), signal = SignalState.PAUSED)

    assertEquals(recent, recentlyPlayedStations(recent, RoomState()))
    assertEquals(recent, recentlyPlayedStations(recent, paused))
  }
}
