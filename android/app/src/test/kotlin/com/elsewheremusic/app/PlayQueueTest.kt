package com.elsewheremusic.app

import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.data.buildPlayQueue
import com.elsewheremusic.app.data.stepInQueue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlayQueueTest {
  private fun station(id: String, country: String, url: String = "https://radio.example/$id") =
    Station(uuid = id, name = id, url = url, country = country)

  private val kochi = station("kochi", "India")
  private val delhi = station("delhi", "India")
  private val helsinki = station("helsinki", "Finland")
  private val oulu = station("oulu", "Finland")
  private val board = listOf(helsinki, kochi, oulu, delhi)

  private fun ids(stations: List<Station>) = stations.map { it.uuid }

  @Test
  fun theTappedListIsTheQueueWithoutDuplicatesOrDeadStreams() {
    val tapped = listOf(oulu, kochi, oulu, station("dead", "India", ""), delhi)

    assertEquals(listOf("oulu", "kochi", "delhi"), ids(buildPlayQueue(kochi, tapped, board)))
  }

  @Test
  fun aStationWithNoListQueuesItsOwnCountry() {
    assertEquals(listOf("kochi", "delhi"), ids(buildPlayQueue(kochi, null, board)))
    // A list of one, or one that does not hold the station, is no list at all.
    assertEquals(listOf("kochi", "delhi"), ids(buildPlayQueue(kochi, listOf(kochi), board)))
    assertEquals(listOf("kochi", "delhi"), ids(buildPlayQueue(kochi, listOf(helsinki, oulu), board)))
  }

  @Test
  fun aStationAloneInItsCountryQueuesTheWholeBoard() {
    val lima = station("lima", "Peru")

    assertEquals(listOf("lima", "helsinki", "kochi", "oulu", "delhi"), ids(buildPlayQueue(lima, null, board)))
  }

  @Test
  fun nextAndPreviousStayInTheQueueAndWrap() {
    val queue = listOf(kochi, delhi)

    assertEquals(delhi, stepInQueue(queue, "kochi", 1))
    assertEquals(kochi, stepInQueue(queue, "delhi", 1))
    assertEquals(delhi, stepInQueue(queue, "kochi", -1))
  }

  @Test
  fun failedStationsArePassedOverAndAnUnknownCurrentStartsAtAnEnd() {
    val queue = listOf(kochi, delhi, oulu)

    assertEquals(oulu, stepInQueue(queue, "kochi", 1, setOf("delhi")))
    assertEquals(kochi, stepInQueue(queue, "helsinki", 1))
    assertEquals(oulu, stepInQueue(queue, "helsinki", -1))
    assertNull(stepInQueue(emptyList(), "kochi", 1))
  }
}
