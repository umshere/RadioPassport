package com.elsewheremusic.app

import com.elsewheremusic.app.data.HourBucket
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.ui.night.hall.PlaceHour
import com.elsewheremusic.app.ui.night.hall.placeHourStations
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaceHourShortcutsTest {
  private val morning = Instant.parse("2026-12-10T06:30:00Z")

  private fun station(
    id: String,
    city: String,
    longitude: Double = 0.0,
    url: String = "https://radio.example/$id",
    country: String = "Somewhere",
  ) = Station(
    uuid = id,
    name = id,
    url = url,
    city = city,
    country = country,
    latitude = 10.0,
    longitude = longitude,
  )

  @Test
  fun suggestsPlayablePlacesInTheChosenLocalHourBucket() {
    val stations = listOf(
      station("kochi-1", "Kochi"),
      station("kochi-2", "Kochi"),
      station("paris", "Paris", longitude = 90.0),
      station("no-stream", "No stream", url = ""),
      Station(uuid = "no-clock", name = "No clock", url = "https://radio.example/no-clock", city = "No clock"),
    )

    val matches = placeHourStations(stations, PlaceHour.BREAKFAST, morning)

    assertEquals(listOf("kochi-1"), matches.map { it.uuid })
    assertEquals(HourBucket.DAWN, matches.single().localHourAndClock(morning)?.first)
  }

  @Test
  fun eachShortcutUsesTheAtlasCivilHourBuckets() {
    val stations = listOf(
      station("dawn", "Dawn", longitude = -105.0),
      station("midday", "Midday", longitude = 0.0),
      station("dusk", "Dusk", longitude = 90.0),
      station("night", "Night", longitude = 180.0),
    )
    val instant = Instant.parse("2026-12-10T12:30:00Z")

    assertEquals("dawn", placeHourStations(stations, PlaceHour.BREAKFAST, instant).single().uuid)
    assertEquals("midday", placeHourStations(stations, PlaceHour.LUNCH, instant).single().uuid)
    assertEquals("dusk", placeHourStations(stations, PlaceHour.EVENING, instant).single().uuid)
    assertEquals("night", placeHourStations(stations, PlaceHour.LATE_NIGHT, instant).single().uuid)
  }
}
