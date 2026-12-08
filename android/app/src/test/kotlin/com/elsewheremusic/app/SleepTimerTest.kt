package com.elsewheremusic.app

import com.elsewheremusic.app.audio.SleepTimer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SleepTimerTest {
  @Test
  fun timerCountsDownIsDueAndCancels() {
    SleepTimer.start(15, nowMs = 1_000L)
    val setting = SleepTimer.setting.value!!
    assertEquals(15, setting.minutesLeft(1_000L))
    assertEquals(1, setting.minutesLeft(setting.endsAtMs - 1))
    assertFalse(setting.isDue(setting.endsAtMs - 1))
    assertTrue(setting.isDue(setting.endsAtMs))
    SleepTimer.cancel()
    assertNull(SleepTimer.setting.value)
  }
}
