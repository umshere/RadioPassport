package com.elsewheremusic.app

import com.elsewheremusic.app.data.KEEPER_DETOUR_WINDOW_MS
import com.elsewheremusic.app.data.KeeperTrackRecord
import com.elsewheremusic.app.data.KeeperVisitRecord
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.data.boostStationsByTrail
import com.elsewheremusic.app.data.describeKeeperMemory
import com.elsewheremusic.app.data.memoryArrivalLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KeeperMemoryTest {
  private val now = 1_766_000_000_000L
  private val day = 86_400_000L

  private fun station(id: String) = Station(
    uuid = id,
    name = "Station $id",
    url = "https://example.com/$id.mp3",
    country = "India",
    countryCode = "IN",
    city = "Kochi",
    language = "malayalam",
  )

  @Test
  fun emptyMemoryReturnsFirstVisitDefaults() {
    val ctx = describeKeeperMemory(
      visits = emptyList(),
      tracks = emptyList(),
      stationId = "a",
      place = "Kochi",
      country = "India",
      language = "malayalam",
      nowMs = now,
    )
    assertEquals(1, ctx.stationVisits)
    assertEquals(1, ctx.placeVisits)
    assertNull(ctx.daysSinceLast)
    assertNull(ctx.previousStop)
    assertEquals(emptyList<String>(), ctx.recentArtists)
  }

  @Test
  fun countsRepeatVisitsAndDaysSinceLast() {
    val visits = listOf(
      KeeperVisitRecord(stationId = "a", stationName = "Mango", place = "Kochi", country = "India", language = "malayalam", at = now - 5 * day, count = 2),
      KeeperVisitRecord(stationId = "b", stationName = "Club", place = "Kochi", country = "India", language = "malayalam", at = now - 3 * day, count = 1),
    )
    val ctx = describeKeeperMemory(visits, emptyList(), "a", "Kochi", "India", "malayalam", nowMs = now)
    assertEquals(3, ctx.stationVisits)
    assertEquals(4, ctx.placeVisits)
    assertEquals(3, ctx.daysSinceLast)
    assertNull(ctx.previousStop)
  }

  @Test
  fun capturesPreviousStopOnlyInsideDetourWindow() {
    val recent = listOf(
      KeeperVisitRecord(stationId = "lisbon", stationName = "Amalia", place = "Lisbon", country = "Portugal", language = "portuguese", at = now - 15 * 60_000L, count = 1),
    )
    val ctx = describeKeeperMemory(recent, emptyList(), "kochi", "Kochi", "India", "malayalam", nowMs = now)
    assertEquals("Lisbon", ctx.previousStop?.place)

    val stale = listOf(
      recent.first().copy(at = now - KEEPER_DETOUR_WINDOW_MS - 1_000L),
    )
    assertNull(describeKeeperMemory(stale, emptyList(), "kochi", "Kochi", "India", "malayalam", nowMs = now).previousStop)
  }

  @Test
  fun returnsWryArrivalLinesForRepeatLateNightDaysAndDetour() {
    val first = describeKeeperMemory(emptyList(), emptyList(), "a", "Kochi", "India", "malayalam", nowMs = now)
    assertEquals("Landed in Kochi. Papers in order.", memoryArrivalLine("Kochi", "India", "malayalam", 14, first))

    val second = first.copy(stationVisits = 2, placeVisits = 2)
    assertEquals("Back in Kochi. I kept your seat warm.", memoryArrivalLine("Kochi", "India", "malayalam", 14, second))
    assertEquals("Late-night Kochi again. The desk lamp was already on for you.", memoryArrivalLine("Kochi", "India", "malayalam", 1, second))

    val multiDay = second.copy(daysSinceLast = 4)
    assertEquals("Back in Kochi after 4 days. It kept the dial warm without you.", memoryArrivalLine("Kochi", "India", "malayalam", 14, multiDay))

    val fourth = first.copy(stationVisits = 4, placeVisits = 4)
    assertEquals("Back in Kochi — stop number 4. Some habits are worth keeping.", memoryArrivalLine("Kochi", "India", "malayalam", 14, fourth))

    val detour = describeKeeperMemory(
      listOf(KeeperVisitRecord(stationId = "l", stationName = "Amalia", place = "Lisbon", country = "Portugal", language = "portuguese", at = now - 60_000L, count = 1)),
      emptyList(),
      "k",
      "Kochi",
      "India",
      "malayalam",
      nowMs = now,
    )
    assertEquals("From Lisbon straight to Kochi. I respect the detour.", memoryArrivalLine("Kochi", "India", "malayalam", 14, detour))
  }

  @Test
  fun boostsNearbyStationsWithTrailOrder() {
    val a = station("a")
    val b = station("b")
    val c = station("c")
    val d = station("d")
    val out = boostStationsByTrail(a.uuid, listOf(b, c), listOf(b, c, d), listOf("d", "b"), limit = 3)
    assertEquals(listOf("d", "b", "c"), out.map { it.uuid })
  }

  @Test
  fun keepsUpToThreeDistinctRecentArtistsExcludingCurrent() {
    val tracks = listOf(
      KeeperTrackRecord(stationId = "a", artist = "One", raw = "One - T1", at = 1),
      KeeperTrackRecord(stationId = "a", artist = "Two", raw = "Two - T2", at = 2),
      KeeperTrackRecord(stationId = "a", artist = "two", raw = "two - T3", at = 3),
      KeeperTrackRecord(stationId = "a", artist = "Three", raw = "Three - T4", at = 4),
      KeeperTrackRecord(stationId = "a", artist = "Four", raw = "Four - T5", at = 5),
    )
    val ctx = describeKeeperMemory(emptyList(), tracks, "a", "Kochi", "India", artist = "Four", nowMs = now)
    assertEquals(listOf("Three", "two", "One"), ctx.recentArtists)
  }
}
