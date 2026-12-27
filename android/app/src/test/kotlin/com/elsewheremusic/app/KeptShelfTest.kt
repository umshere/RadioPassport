package com.elsewheremusic.app

import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.ui.night.hall.keptShelfStations
import org.junit.Assert.assertEquals
import org.junit.Test

class KeptShelfTest {
  @Test
  fun shelfKeepsSavedOrderAndOnlyShowsPlayableStationsOnce() {
    val first = Station(uuid = "first", name = "First", url = "https://radio.example/first")
    val second = Station(uuid = "second", name = "Second", streamUrl = "https://radio.example/second")
    val duplicate = first.copy(name = "Duplicate")
    val unavailable = Station(uuid = "unavailable", name = "Unavailable")

    assertEquals(listOf(first, second), keptShelfStations(listOf(first, unavailable, second, duplicate)))
  }

  @Test
  fun emptyKeptListProducesNoShelfRows() {
    assertEquals(emptyList<Station>(), keptShelfStations(emptyList()))
  }
}
