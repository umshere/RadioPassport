package com.elsewheremusic.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceRequestTest {
  private fun station(id: String, name: String, city: String = "", language: String = "", country: String = "India") =
    Station(uuid = id, name = name, city = city, language = language, country = country, url = "https://x.example/$id")

  private val pool = listOf(
    station("mango", "Radio Mango", city = "Kochi", language = "malayalam"),
    station("fair", "Fair FM", language = "english", country = "Ireland"),
    station("air", "AIR Kozhikode", city = "Kozhikode", language = "malayalam"),
    station("dubai", "Hit 96.7", city = "Dubai", language = "malayalam", country = "United Arab Emirates"),
  )

  private fun ids(spoken: String) = voiceMatches(voiceQuery(spoken), pool).map { it.uuid }

  @Test
  fun fillerWordsAreDropped() {
    assertEquals("malayalam", voiceQuery("Play some Malayalam music on Elsewhere"))
    assertEquals("mango", voiceQuery("Radio Mango"))
    assertEquals("", voiceQuery("play music from Elsewhere"))
    assertEquals("", voiceQuery(""))
  }

  @Test
  fun findsAStationByName() {
    assertEquals(listOf("mango"), ids("Radio Mango"))
  }

  @Test
  fun everyWordMustMatch() {
    assertEquals(listOf("dubai"), ids("Malayalam radio from Dubai"))
    assertTrue(ids("Malayalam radio from Paris").isEmpty())
  }

  @Test
  fun wholeWordsAndSpellingVariants() {
    assertEquals(listOf("air"), ids("air"))
    assertEquals(listOf("air"), ids("Calicut"))
  }

  @Test
  fun skipsStationsThatFailed() {
    assertTrue(voiceMatches("mango", pool, failedIds = setOf("mango")).isEmpty())
  }
}
