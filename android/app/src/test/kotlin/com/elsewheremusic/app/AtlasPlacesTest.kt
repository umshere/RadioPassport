package com.elsewheremusic.app

import com.elsewheremusic.app.data.CountryItem
import com.elsewheremusic.app.data.HourBucket
import com.elsewheremusic.app.data.StationTimeZone
import com.elsewheremusic.app.ui.night.atlas.continentOf
import com.elsewheremusic.app.ui.night.atlas.countShare
import com.elsewheremusic.app.ui.night.atlas.countryHourCue
import com.elsewheremusic.app.ui.night.atlas.groupPlaces
import com.elsewheremusic.app.ui.night.atlas.hourBucketFor
import com.elsewheremusic.app.ui.night.atlas.shortName
import com.elsewheremusic.app.ui.night.atlas.stationCountLabel
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AtlasPlacesTest {
  @Test
  fun placesGroupByContinentThenLetter() {
    val unknown = CountryItem("Atlantis", "ZZ", 1)
    val sections = groupPlaces(
      listOf(
        CountryItem("Japan", "JP", 4),
        CountryItem("Germany", "DE", 10),
        CountryItem("France", "FR", 8),
        unknown,
      ),
    )
    val letter = unknown.shortName().first { it.isLetter() }.uppercaseChar().toString()
    assertEquals(listOf("Asia", "Europe", letter), sections.map { it.title })
    assertEquals(listOf("France", "Germany"), sections[1].countries.map { it.shortName() })
    assertEquals("c:Europe", sections[1].key)
  }

  @Test
  fun placesWithoutAContinentUseLettersOnly() {
    val sections = groupPlaces(
      listOf(
        CountryItem("Qumar", "QQ", 2),
        CountryItem("Atlantis", "ZZ", 1),
      ),
    )
    assertTrue(sections.all { it.key.startsWith("l:") })
    assertEquals(sections.map { it.title }.sorted(), sections.map { it.title })
  }

  @Test
  fun continentMapMatchesTheRegister() {
    assertEquals("Europe", continentOf("de"))
    assertEquals("North America", continentOf("US"))
    assertNull(continentOf("ZZ"))
    assertNull(continentOf(""))
  }

  @Test
  fun representativeZonePrefersTheMainListedPlace() {
    assertEquals("Europe/Berlin", StationTimeZone.representativeZone("DE")?.id)
    assertEquals("Europe/Paris", StationTimeZone.representativeZone("FR")?.id)
    assertEquals("America/Denver", StationTimeZone.representativeZone("US")?.id)
    assertNull(StationTimeZone.representativeZone("ZZ"))
  }

  @Test
  fun hourCueUsesTheHallBuckets() {
    val midday = Instant.parse("2026-01-15T11:30:00Z")
    val france = countryHourCue("FR", midday)
    assertEquals(HourBucket.MIDDAY, france?.bucket)
    assertEquals(true, france?.wholeCountry)
    assertNull(countryHourCue("ZZ", midday))
    assertEquals(HourBucket.DAWN, hourBucketFor(ZoneOffset.UTC, Instant.parse("2026-01-15T05:00:00Z")))
    assertEquals(HourBucket.MIDDAY, hourBucketFor(ZoneOffset.UTC, Instant.parse("2026-01-15T09:00:00Z")))
    assertEquals(HourBucket.DUSK, hourBucketFor(ZoneOffset.UTC, Instant.parse("2026-01-15T17:00:00Z")))
    assertEquals(HourBucket.NIGHT, hourBucketFor(ZoneOffset.UTC, Instant.parse("2026-01-15T21:00:00Z")))
    assertEquals(HourBucket.NIGHT, hourBucketFor(ZoneOffset.UTC, Instant.parse("2026-01-15T04:00:00Z")))
  }

  @Test
  fun countShareAndLabelStayHonest() {
    assertEquals(0f, countShare(4, 0))
    assertEquals(0.5f, countShare(5, 10))
    assertEquals(0f, countShare(-3, 10))
    assertEquals(1f, countShare(40, 10))
    assertEquals("1 station", stationCountLabel(1))
    assertEquals("0 stations", stationCountLabel(0))
  }
}
