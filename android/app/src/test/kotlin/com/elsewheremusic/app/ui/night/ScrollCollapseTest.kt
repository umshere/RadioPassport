package com.elsewheremusic.app.ui.night

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrollCollapseTest {

  @Test
  fun consumeCollapseDeltaCollapsesExpandsAndPassesExcessThrough() {
    val (offset1, consumed1) = consumeCollapseDelta(currentOffset = 0f, rangePx = 300f, dy = -120f)
    assertEquals(120f, offset1, 0.001f)
    assertEquals(-120f, consumed1, 0.001f)

    val (offset2, consumed2) = consumeCollapseDelta(currentOffset = 250f, rangePx = 300f, dy = -120f)
    assertEquals(300f, offset2, 0.001f)
    assertEquals(-50f, consumed2, 0.001f)

    val (offset3, consumed3) = consumeCollapseDelta(currentOffset = 80f, rangePx = 300f, dy = 140f)
    assertEquals(0f, offset3, 0.001f)
    assertEquals(80f, consumed3, 0.001f)

    val (zeroOffset, zeroConsumed) = consumeCollapseDelta(currentOffset = 0f, rangePx = 0f, dy = -100f)
    assertEquals(0f, zeroOffset, 0.001f)
    assertEquals(0f, zeroConsumed, 0.001f)
  }

  @Test
  fun updateEnterAlwaysOffsetClampsToBarHeight() {
    assertEquals(-32f, updateEnterAlwaysOffset(0f, 48f, -32f), 0.001f)
    assertEquals(-48f, updateEnterAlwaysOffset(-32f, 48f, -40f), 0.001f)
    assertEquals(-18f, updateEnterAlwaysOffset(-48f, 48f, 30f), 0.001f)
    assertEquals(0f, updateEnterAlwaysOffset(-18f, 48f, 60f), 0.001f)
    assertEquals(0f, updateEnterAlwaysOffset(0f, 0f, -20f), 0.001f)
  }

  @Test
  fun shouldCommitDragOpenRespectsDistanceAndUpwardFlickVelocity() {
    assertTrue(shouldCommitDragOpen(progress = 0.25f, velocityPxPerSec = 0f))
    assertTrue(shouldCommitDragOpen(progress = 0.40f, velocityPxPerSec = 200f))
    assertTrue(shouldCommitDragOpen(progress = 0.08f, velocityPxPerSec = -700f))
    assertFalse(shouldCommitDragOpen(progress = 0.12f, velocityPxPerSec = -100f))
    assertFalse(shouldCommitDragOpen(progress = 0.0f, velocityPxPerSec = 0f))
  }

  @Test
  fun shouldCommitDragCloseRespectsThresholdAndDownwardFlickVelocity() {
    assertTrue(shouldCommitDragClose(dragPx = 100f, thresholdPx = 100f, velocityPxPerSec = 0f))
    assertTrue(shouldCommitDragClose(dragPx = 150f, thresholdPx = 100f, velocityPxPerSec = -200f))
    assertTrue(shouldCommitDragClose(dragPx = 30f, thresholdPx = 100f, velocityPxPerSec = 700f))
    assertFalse(shouldCommitDragClose(dragPx = 8f, thresholdPx = 100f, velocityPxPerSec = 900f))
    assertFalse(shouldCommitDragClose(dragPx = 40f, thresholdPx = 100f, velocityPxPerSec = 100f))
    assertFalse(shouldCommitDragClose(dragPx = 0f, thresholdPx = 100f, velocityPxPerSec = 0f))
  }
}
