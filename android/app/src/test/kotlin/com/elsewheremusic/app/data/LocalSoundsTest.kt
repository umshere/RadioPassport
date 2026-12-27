package com.elsewheremusic.app.data

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalSoundsTest {
  private val json = Json { ignoreUnknownKeys = true }

  @Test
  fun decodesHomeTilesWithoutUsingBoardSampleCounts() {
    val index = json.decodeFromString<HomeIndexResponse>(
      """{"localSounds":[{"id":"bollywood","label":"Bollywood","country":"India","count":14}]}""",
    )
    assertEquals(listOf(LocalSoundTile("bollywood", "Bollywood", "India")), index.localSounds)
    assertTrue(json.decodeFromString<HomeIndexResponse>("{}").localSounds.isEmpty())
  }

  @Test
  fun usesExactTraditionTagsAndAliasesOnly() {
    fun station(id: String, tags: String, url: String = "https://radio.example/live") =
      Station(uuid = id, name = "Bollywood Radio", language = "Hindi", tags = tags, url = url)

    val page = LocalSoundResponse(
      tradition = LocalSoundTradition("bollywood", "Bollywood", listOf("filmi", "hindi film")),
      stations = listOf(
        station("exact", "pop,Bollywood"),
        station("alias", " Hindi Film "),
        station("broad", "hindi"),
        station("partial", "classic bollywood"),
        station("invalid-url", "bollywood", "content://radio"),
        station("exact", "bollywood"),
        station("tag-list", "").copy(tagList = listOf("FILMI")),
      ),
    )
    assertEquals(listOf("exact", "alias", "tag-list"), page.exactStations().map(Station::uuid))
  }

  @Test
  fun onlyAllowsSingleSoundIds() {
    assertTrue(isLocalSoundId("city-pop"))
    assertFalse(isLocalSoundId("../rock"))
    assertFalse(isLocalSoundId("pop%2Frock"))
  }
}
