package com.elsewheremusic.app.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioSwitchCurveTest {

  @Test
  fun fadeInStartsAtZeroEndsAtOneAndIncreasesMonotonically() {
    val total = 14
    val samples = (0..total).map { audioSwitchVolumeCurve(it, total, fadeIn = true) }
    assertEquals(0f, samples.first(), 0.0001f)
    assertEquals(1f, samples.last(), 0.0001f)
    samples.forEach { assertTrue(it in 0f..1f) }
    for (i in 1 until samples.size) {
      assertTrue("step $i should not decrease", samples[i] >= samples[i - 1])
    }
  }

  @Test
  fun fadeOutStartsAtOneEndsAtZeroAndDecreasesMonotonically() {
    val total = 8
    val samples = (0..total).map { audioSwitchVolumeCurve(it, total, fadeIn = false) }
    assertEquals(1f, samples.first(), 0.0001f)
    assertEquals(0f, samples.last(), 0.0001f)
    samples.forEach { assertTrue(it in 0f..1f) }
    for (i in 1 until samples.size) {
      assertTrue("step $i should not increase", samples[i] <= samples[i - 1])
    }
  }

  @Test
  fun zeroTotalStepsReturnsTargetVolume() {
    assertEquals(1f, audioSwitchVolumeCurve(0, 0, fadeIn = true), 0.0001f)
    assertEquals(0f, audioSwitchVolumeCurve(0, 0, fadeIn = false), 0.0001f)
  }
}
