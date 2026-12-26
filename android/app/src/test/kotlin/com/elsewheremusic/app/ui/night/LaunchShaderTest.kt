package com.elsewheremusic.app.ui.night

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LaunchShaderTest {

  @Test
  fun shouldShowOnlyOnFreshFirstLaunch() {
    assertTrue(
      shouldShowFirstLaunchShader(
        hasSeenLaunchShader = false,
        isRestoredInstance = false,
        hasShortcutOrDeepLink = false,
      ),
    )
    assertFalse(
      shouldShowFirstLaunchShader(
        hasSeenLaunchShader = true,
        isRestoredInstance = false,
        hasShortcutOrDeepLink = false,
      ),
    )
    assertFalse(
      shouldShowFirstLaunchShader(
        hasSeenLaunchShader = false,
        isRestoredInstance = true,
        hasShortcutOrDeepLink = false,
      ),
    )
    assertFalse(
      shouldShowFirstLaunchShader(
        hasSeenLaunchShader = false,
        isRestoredInstance = false,
        hasShortcutOrDeepLink = true,
      ),
    )
  }

  @Test
  fun normalTimelineSweepsAndFadesCleanly() {
    val start = launchShaderStateAt(0.0f)
    val ignition = launchShaderStateAt(0.15f)
    val mid = launchShaderStateAt(0.45f)
    val exit = launchShaderStateAt(0.85f)
    val end = launchShaderStateAt(1.0f)

    assertEquals(1f, start.emblemAlpha, 0.001f)
    assertEquals(1f, start.emblemScale, 0.001f)
    assertEquals(1f, start.overlayAlpha, 0.001f)
    assertEquals(0f, start.ringRadius, 0.001f)

    assertTrue("ignition pulse should glow early", ignition.ignitionAlpha > 0.5f)
    assertTrue("ring radius increases monotonically", ignition.ringRadius < mid.ringRadius)
    assertTrue("ring radius reaches past mid", mid.ringRadius < exit.ringRadius)
    assertTrue("ring radius reaches past viewport edge", end.ringRadius >= 1.0f)

    assertEquals(1f, mid.emblemAlpha, 0.001f)
    assertEquals(1f, mid.emblemScale, 0.001f)
    assertEquals(1f, mid.wordmarkAlpha, 0.001f)
    assertEquals(0f, mid.wordmarkOffsetDp, 0.001f)

    assertTrue("overlay begins fading out late", exit.overlayAlpha in 0.05f..0.95f)
    assertEquals(0f, end.overlayAlpha, 0.001f)
    assertEquals(0f, end.ringIntensity, 0.001f)

    listOf(start, ignition, mid, exit, end).forEach { state ->
      assertTrue(state.ringIntensity in 0f..1f)
      assertTrue(state.ignitionAlpha in 0f..1f)
      assertTrue(state.emblemAlpha in 0f..1f)
      assertTrue(state.wordmarkAlpha in 0f..1f)
      assertTrue(state.overlayAlpha in 0f..1f)
      assertTrue(state.emblemScale in 0.8f..1.1f)
      assertTrue(state.overlayScale in 1f..1.1f)
    }
  }

  @Test
  fun reducedMotionStaysCalmAndStatic() {
    val start = launchShaderStateAt(0.0f, reducedMotion = true)
    val mid = launchShaderStateAt(0.45f, reducedMotion = true)
    val end = launchShaderStateAt(1.0f, reducedMotion = true)

    assertEquals(start.ringRadius, mid.ringRadius, 0.001f)
    assertEquals(mid.ringRadius, end.ringRadius, 0.001f)
    assertEquals(1f, start.emblemScale, 0.001f)
    assertEquals(1f, mid.emblemScale, 0.001f)
    assertEquals(0f, mid.wordmarkOffsetDp, 0.001f)
    assertEquals(1f, mid.overlayScale, 0.001f)
    assertEquals(1f, mid.overlayAlpha, 0.001f)
    assertEquals(0f, end.overlayAlpha, 0.001f)
  }
}
