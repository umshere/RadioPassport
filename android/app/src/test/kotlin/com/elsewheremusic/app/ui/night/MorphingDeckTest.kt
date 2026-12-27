package com.elsewheremusic.app.ui.night

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MorphingDeckTest {

  @Test
  fun shouldCommitRightSwipeChecksDistanceAndVelocity() {
    assertTrue(shouldCommitRightSwipe(progress = 0.28f, velocityPxPerSec = 0f))
    assertTrue(shouldCommitRightSwipe(progress = 0.60f, velocityPxPerSec = -100f))
    assertTrue(shouldCommitRightSwipe(progress = 0.10f, velocityPxPerSec = 650f))
    assertFalse(shouldCommitRightSwipe(progress = 0.15f, velocityPxPerSec = 200f))
    assertFalse(shouldCommitRightSwipe(progress = 0f, velocityPxPerSec = 0f))
  }

  @Test
  fun advanceStackIndexWrapsCleanlyAndHandlesEdgeSizes() {
    assertEquals(0, advanceStackIndex(current = 0, delta = 1, count = 0))
    assertEquals(0, advanceStackIndex(current = 0, delta = -1, count = 1))
    assertEquals(1, advanceStackIndex(current = 0, delta = 1, count = 4))
    assertEquals(0, advanceStackIndex(current = 3, delta = 1, count = 4))
    assertEquals(3, advanceStackIndex(current = 0, delta = -1, count = 4))
    assertEquals(2, advanceStackIndex(current = 3, delta = -1, count = 4))
  }

  @Test
  fun stackCardTransformFansAndPromotesDuringDrag() {
    val top = stackCardTransform(depthIndex = 0, dragFraction = 0f)
    assertEquals(1f, top.scale, 0.001f)
    assertEquals(0f, top.rotationDeg, 0.001f)
    assertEquals(0f, top.offsetXdp, 0.001f)
    assertEquals(0f, top.offsetYdp, 0.001f)
    assertEquals(1f, top.alpha, 0.001f)

    val secondRest = stackCardTransform(depthIndex = 1, dragFraction = 0f)
    assertTrue(secondRest.scale < 1f)
    assertTrue(secondRest.rotationDeg < 0f)
    assertTrue(secondRest.offsetYdp > 0f)

    val thirdRest = stackCardTransform(depthIndex = 2, dragFraction = 0f)
    assertTrue(thirdRest.rotationDeg > 0f)

    val secondPromoted = stackCardTransform(depthIndex = 1, dragFraction = 1f)
    assertEquals(1f, secondPromoted.scale, 0.001f)
    assertEquals(0f, secondPromoted.rotationDeg, 0.001f)
    assertEquals(0f, secondPromoted.offsetYdp, 0.001f)
  }

  @Test
  fun warpCardTransformIsSharpAtCenterAndTiltsInPeriphery() {
    val center = warpCardTransform(pageOffset = 0f)
    assertEquals(0f, center.rotationDeg, 0.001f)
    assertEquals(1f, center.scaleX, 0.001f)
    assertEquals(1f, center.scaleY, 0.001f)
    assertEquals(0.5f, center.pivotX, 0.001f)
    assertEquals(1f, center.alpha, 0.001f)
    assertEquals(1f, center.glowAlpha, 0.001f)
    assertEquals(0f, center.blurRadiusDp, 0.001f)
    assertEquals(0f, center.glassVeilAlpha, 0.001f)

    val rightFlank = warpCardTransform(pageOffset = 1f)
    assertTrue(rightFlank.rotationDeg < 0f)
    assertTrue(rightFlank.scaleX < 1f)
    assertTrue(rightFlank.scaleY > 1f)
    assertTrue(rightFlank.pivotX < 0.5f)
    assertTrue(rightFlank.alpha < 1f)
    assertEquals(0f, rightFlank.glowAlpha, 0.001f)
    assertTrue(rightFlank.blurRadiusDp > 0f)
    assertTrue(rightFlank.glassVeilAlpha > 0f)

    val leftFlank = warpCardTransform(pageOffset = -1f)
    assertTrue(leftFlank.rotationDeg > 0f)
    assertTrue(leftFlank.pivotX > 0.5f)
    assertEquals(rightFlank.scaleX, leftFlank.scaleX, 0.001f)
    assertEquals(rightFlank.scaleY, leftFlank.scaleY, 0.001f)
    assertEquals(rightFlank.glassVeilAlpha, leftFlank.glassVeilAlpha, 0.001f)
  }

  @Test
  fun shouldCommitStationSwipeHandlesDirectionVelocityAndCancel() {
    assertEquals(1, shouldCommitStationSwipe(dragPx = -100f, thresholdPx = 72f, velocityPxPerSec = 0f))
    assertEquals(-1, shouldCommitStationSwipe(dragPx = 100f, thresholdPx = 72f, velocityPxPerSec = 0f))
    assertEquals(1, shouldCommitStationSwipe(dragPx = -24f, thresholdPx = 72f, velocityPxPerSec = -600f))
    assertEquals(-1, shouldCommitStationSwipe(dragPx = 24f, thresholdPx = 72f, velocityPxPerSec = 600f))
    assertEquals(0, shouldCommitStationSwipe(dragPx = -30f, thresholdPx = 72f, velocityPxPerSec = -180f))
    assertEquals(0, shouldCommitStationSwipe(dragPx = 0f, thresholdPx = 72f, velocityPxPerSec = 0f))
  }

  @Test
  fun normalizedMorphPivotClampsAndFallsBackOnZeroSize() {
    val fallback = normalizedMorphPivot(centerX = 100f, centerY = 100f, containerWidth = 0f, containerHeight = 800f)
    assertEquals(0.5f, fallback.pivotX, 0.001f)
    assertEquals(0.35f, fallback.pivotY, 0.001f)

    val topLeft = normalizedMorphPivot(centerX = 10f, centerY = 10f, containerWidth = 360f, containerHeight = 800f)
    assertEquals(0.15f, topLeft.pivotX, 0.001f)
    assertEquals(0.15f, topLeft.pivotY, 0.001f)

    val bottomRight = normalizedMorphPivot(centerX = 350f, centerY = 790f, containerWidth = 360f, containerHeight = 800f)
    assertEquals(0.85f, bottomRight.pivotX, 0.001f)
    assertEquals(0.85f, bottomRight.pivotY, 0.001f)

    val center = normalizedMorphPivot(centerX = 180f, centerY = 400f, containerWidth = 360f, containerHeight = 800f)
    assertEquals(0.5f, center.pivotX, 0.001f)
    assertEquals(0.5f, center.pivotY, 0.001f)
  }

  @Test
  fun shouldCommitBackSwipeSupportsShortFastFlickAndDistance() {
    assertTrue(shouldCommitBackSwipe(distancePx = 80f, widthPx = 360, direction = 1, velocityPxPerSec = 0f))
    assertTrue(shouldCommitBackSwipe(distancePx = 24f, widthPx = 360, direction = 1, velocityPxPerSec = 600f))
    assertTrue(shouldCommitBackSwipe(distancePx = -24f, widthPx = 360, direction = -1, velocityPxPerSec = -600f))
    assertFalse(shouldCommitBackSwipe(distancePx = 40f, widthPx = 360, direction = 1, velocityPxPerSec = 200f))
    assertFalse(shouldCommitBackSwipe(distancePx = -20f, widthPx = 360, direction = 1, velocityPxPerSec = 700f))
  }
}
