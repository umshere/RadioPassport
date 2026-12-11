package com.elsewheremusic.app

import com.elsewheremusic.app.data.HourBucket
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.ui.night.swipe.SwipeQueueSource
import com.elsewheremusic.app.ui.night.swipe.buildSwipeQueue
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Test

class SwipeQueueTest {
  private val now = Instant.parse("2026-12-10T12:30:00Z")

  private fun station(id: String, longitude: Double, url: String = "https://radio.example/$id") = Station(
    uuid = id, name = id, url = url, city = id, country = "Somewhere", latitude = 10.0, longitude = longitude,
  )

  @Test
  fun soundQueueKeepsTheSoundPagesStationOrderAndDropsUnplayableDuplicates() {
    val stations = listOf(station("second", 0.0), station("first", 0.0), station("second", 0.0), station("bad", 0.0, ""))

    assertEquals(listOf("second", "first"), buildSwipeQueue(stations, SwipeQueueSource.SOUND, now).map { it.uuid })
  }

  @Test
  fun placeQueueRunsFromEarliestLocalHourThroughTheDay() {
    val stations = listOf(station("evening", 90.0), station("morning", -105.0), station("midday", 0.0))

    assertEquals(listOf("morning", "midday", "evening"), buildSwipeQueue(stations, SwipeQueueSource.PLACE, now).map { it.uuid })
  }

  @Test
  fun elsewhereQueueOnlyContainsStationsAtDawnAndSortsTheirLocalTimes() {
    val stations = listOf(station("later-dawn", -90.0), station("night", 180.0), station("early-dawn", -105.0))
    val queue = buildSwipeQueue(stations, SwipeQueueSource.ELSEWHERE, now)

    assertEquals(listOf("early-dawn", "later-dawn"), queue.map { it.uuid })
    assertEquals(listOf(HourBucket.DAWN, HourBucket.DAWN), queue.map { it.localHourAndClock(now)?.first })
  }

  @Test
  fun currentStationIsFirst() {
    val current = station("current", 0.0)
    val stations = listOf(station("next", -105.0), current)

    assertEquals(listOf("current", "next"), buildSwipeQueue(
      stations, SwipeQueueSource.ELSEWHERE, now, current,
    ).map { it.uuid })
  }
}
