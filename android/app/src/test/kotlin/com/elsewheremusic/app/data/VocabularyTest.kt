package com.elsewheremusic.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class VocabularyTest {
  @Test
  fun hoursMatchTheBandsTheAppAlwaysUsed() {
    val expected = (0..23).map { hour ->
      when (hour) {
        in 5..8 -> HourBucket.DAWN
        in 9..16 -> HourBucket.MIDDAY
        in 17..20 -> HourBucket.DUSK
        else -> HourBucket.NIGHT
      }
    }
    assertEquals(expected, (0..23).map(HourBucket::forHour))
  }

  @Test
  fun soundsKeepTheirShelfOrder() {
    assertEquals(16, GENRE_SLUGS.size)
    assertEquals("pop", GENRE_SLUGS.first())
    assertEquals("trance", GENRE_SLUGS.last())
  }
}
