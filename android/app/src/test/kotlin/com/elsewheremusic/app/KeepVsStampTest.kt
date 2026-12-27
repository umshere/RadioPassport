package com.elsewheremusic.app

import com.elsewheremusic.app.data.StampedStationRecord
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.data.toggleKeptList
import com.elsewheremusic.app.ui.HallUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KeepVsStampTest {
  private fun station(id: String) = Station(uuid = id, name = id)

  @Test
  fun heartsReadKeptStateNotStampedState() {
    val state = HallUiState(
      stampedIds = setOf("stamped"),
      keptStations = listOf(station("kept")),
    )
    assertEquals(setOf("kept"), state.keptIds)
    assertTrue("stamped" !in state.keptIds)
  }

  @Test
  fun keepingAndUnkeepingLeavesStampsExactlyAsTheyWere() {
    val paris = station("paris")
    val before = HallUiState(
      stampedIds = setOf("paris"),
      stampedRecords = listOf(StampedStationRecord(station = paris, stampedAt = "2026-12-05")),
      keptStations = listOf(paris),
    )
    val unkept = before.copy(keptStations = toggleKeptList(before.keptStations, paris))
    assertEquals(emptySet<String>(), unkept.keptIds)
    assertEquals(before.stampedIds, unkept.stampedIds)
    assertEquals(before.stampedRecords, unkept.stampedRecords)

    val rekept = unkept.copy(keptStations = toggleKeptList(unkept.keptStations, station("tokyo")))
    assertEquals(setOf("tokyo"), rekept.keptIds)
    assertEquals(before.stampedIds, rekept.stampedIds)
  }
}
