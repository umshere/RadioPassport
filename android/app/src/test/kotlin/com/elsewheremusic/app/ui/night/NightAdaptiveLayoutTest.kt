package com.elsewheremusic.app.ui.night

import androidx.compose.material3.adaptive.HingeInfo
import androidx.compose.material3.adaptive.Posture
import androidx.compose.ui.geometry.Rect
import androidx.window.core.layout.WindowSizeClass
import androidx.window.core.layout.computeWindowSizeClass
import com.elsewheremusic.app.ui.night.pages.DetailKind
import com.elsewheremusic.app.ui.night.pages.NightDetail
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NightAdaptiveLayoutTest {

  private fun sizeClass(widthDp: Int, heightDp: Int): WindowSizeClass =
    WindowSizeClass.BREAKPOINTS_V1.computeWindowSizeClass(widthDp.toFloat(), heightDp.toFloat())

  private fun verticalHinge(bounds: Rect, separating: Boolean = true): HingeInfo =
    HingeInfo(
      bounds = bounds,
      isVertical = true,
      isFlat = !separating,
      isSeparating = separating,
      isOccluding = false,
    )

  private fun horizontalHinge(bounds: Rect): HingeInfo =
    HingeInfo(
      bounds = bounds,
      isVertical = false,
      isFlat = false,
      isSeparating = true,
      isOccluding = false,
    )

  @Test
  fun compactCoverScreensStaySinglePaneWithBottomTabs() {
    listOf(344 to 840, 360 to 800).forEach { (w, h) ->
      val layout = resolveNightWindowLayout(sizeClass(w, h), Posture())
      assertEquals(NightWidthTier.Compact, layout.widthTier)
      assertFalse(layout.useNavRail)
      assertFalse(layout.canSplitSideBySide)
      assertEquals(HallLayout.Compact, layout.hallLayout)
      assertEquals(DeskLayout.Compact, layout.deskLayout)
      assertEquals(PassportLayout.Compact, layout.passportLayout)
      assertEquals(SwipePlayerLayout.Compact, layout.swipePlayerLayout)
      assertEquals(AtlasHostLayout.SinglePane, layout.atlasHostLayout)
      assertNull(layout.hingeBounds)
    }
  }

  @Test
  fun landscapeShortHeightUsesNavRailWithoutCrampingTwoColumns() {
    val layout = resolveNightWindowLayout(sizeClass(840, 390), Posture())
    assertEquals(NightWidthTier.Expanded, layout.widthTier)
    assertTrue(layout.isShortHeight)
    assertTrue(layout.useNavRail)
    // Expanded width allows side-by-side even at short height; Medium+short stays single-pane.
    assertTrue(layout.canSplitSideBySide)
    assertEquals(SwipePlayerLayout.Expanded, layout.swipePlayerLayout)

    val mediumShort = resolveNightWindowLayout(sizeClass(700, 390), Posture())
    assertEquals(NightWidthTier.Medium, mediumShort.widthTier)
    assertTrue(mediumShort.isShortHeight)
    assertTrue(mediumShort.useNavRail)
    assertFalse(mediumShort.canSplitSideBySide)
    assertEquals(HallLayout.Compact, mediumShort.hallLayout)
    assertEquals(DeskLayout.Compact, mediumShort.deskLayout)
    assertEquals(PassportLayout.Compact, mediumShort.passportLayout)
    assertEquals(AtlasHostLayout.SinglePane, mediumShort.atlasHostLayout)
    assertEquals(SwipePlayerLayout.Expanded, mediumShort.swipePlayerLayout)
  }

  @Test
  fun mediumUnfoldedUsesNavRailAndSideBySideLayouts() {
    val layout = resolveNightWindowLayout(sizeClass(673, 841), Posture())
    assertEquals(NightWidthTier.Medium, layout.widthTier)
    assertFalse(layout.isShortHeight)
    assertTrue(layout.useNavRail)
    assertTrue(layout.canSplitSideBySide)
    assertEquals(HallLayout.Expanded, layout.hallLayout)
    assertEquals(DeskLayout.Expanded, layout.deskLayout)
    assertEquals(PassportLayout.Expanded, layout.passportLayout)
    assertEquals(SwipePlayerLayout.Expanded, layout.swipePlayerLayout)
    assertEquals(AtlasHostLayout.ListDetail, layout.atlasHostLayout)
  }

  @Test
  fun expandedFlatEnablesAllMultiPaneLayouts() {
    val layout = resolveNightWindowLayout(sizeClass(900, 720), Posture())
    assertEquals(NightWidthTier.Expanded, layout.widthTier)
    assertTrue(layout.useNavRail)
    assertTrue(layout.canSplitSideBySide)
    assertEquals(HallLayout.Expanded, layout.hallLayout)
    assertEquals(DeskLayout.Expanded, layout.deskLayout)
    assertEquals(PassportLayout.Expanded, layout.passportLayout)
    assertEquals(AtlasHostLayout.ListDetail, layout.atlasHostLayout)
  }

  @Test
  fun bookPosturePreservesVerticalHingeBoundsAndSplitsSideBySide() {
    val hingeRect = Rect(left = 330f, top = 0f, right = 343f, bottom = 841f)
    val posture = Posture(isTabletop = false, hingeList = listOf(verticalHinge(hingeRect)))
    val layout = resolveNightWindowLayout(sizeClass(673, 841), posture)
    assertEquals(NightPosture.Book, layout.posture)
    assertEquals(hingeRect, layout.hingeBounds)
    assertTrue(layout.canSplitSideBySide)
    assertEquals(HallLayout.Expanded, layout.hallLayout)
    assertEquals(DeskLayout.Expanded, layout.deskLayout)
    assertEquals(AtlasHostLayout.ListDetail, layout.atlasHostLayout)
  }

  @Test
  fun tabletopPostureRoutesDeskAndSwipePlayerToTabletop() {
    val hingeRect = Rect(left = 0f, top = 410f, right = 673f, bottom = 431f)
    val posture = Posture(isTabletop = true, hingeList = listOf(horizontalHinge(hingeRect)))
    val layout = resolveNightWindowLayout(sizeClass(673, 841), posture)
    assertEquals(NightPosture.Tabletop, layout.posture)
    assertEquals(hingeRect, layout.hingeBounds)
    assertFalse(layout.canSplitSideBySide)
    assertEquals(DeskLayout.Tabletop, layout.deskLayout)
    assertEquals(SwipePlayerLayout.Tabletop, layout.swipePlayerLayout)
    assertEquals(HallLayout.Compact, layout.hallLayout)
    assertEquals(PassportLayout.Compact, layout.passportLayout)
    assertEquals(AtlasHostLayout.SinglePane, layout.atlasHostLayout)
  }

  @Test
  fun computeHingeSplitHandlesCenteredOffsetMissingOutOfBoundsAndZeroContainer() {
    val centered = computeHingeSplit(0f, 1000f, 490f, 510f, 0.46f)
    assertEquals(0.5f, centered.leadingWeight, 0.001f)
    assertEquals(0.5f, centered.trailingWeight, 0.001f)
    assertEquals(20f, centered.gapPx, 0.001f)

    val offset = computeHingeSplit(100f, 900f, 460f, 480f, 0.46f)
    assertEquals(360f / 880f, offset.leadingWeight, 0.001f)
    assertEquals(20f, offset.gapPx, 0.001f)

    val clampedLow = computeHingeSplit(0f, 1000f, 50f, 70f, 0.46f)
    assertEquals(0.32f, clampedLow.leadingWeight, 0.001f)

    val clampedHigh = computeHingeSplit(0f, 1000f, 920f, 940f, 0.46f)
    assertEquals(0.68f, clampedHigh.leadingWeight, 0.001f)

    val missing = computeHingeSplit(0f, 1000f, null, null, 0.44f)
    assertEquals(0.44f, missing.leadingWeight, 0.001f)
    assertEquals(0f, missing.gapPx, 0.001f)

    val outOfBounds = computeHingeSplit(500f, 500f, 100f, 120f, 0.44f)
    assertEquals(0.44f, outOfBounds.leadingWeight, 0.001f)
    assertEquals(0f, outOfBounds.gapPx, 0.001f)

    val zero = computeHingeSplit(0f, 0f, 0f, 20f, 0.46f)
    assertEquals(0.46f, zero.leadingWeight, 0.001f)
    assertEquals(0f, zero.gapPx, 0.001f)
  }

  @Test
  fun detailStackSaverRoundTripsEmptySingleAndNestedStacks() {
    val scope = object : androidx.compose.runtime.saveable.SaverScope {
      override fun canBeSaved(value: Any): Boolean = true
    }

    val empty = NightPageStack<NightDetail>()
    val savedEmpty = with(NightDetailStackSaver) { scope.save(empty) }
    // listSaver returns null for an empty list so saveable falls back to the initial empty stack.
    assertNull(savedEmpty)
    assertEquals(empty, NightDetailStackSaver.restore(emptyList<String>()))

    val single = NightPageStack(listOf(NightDetail(DetailKind.COUNTRY, "Japan")))
    val savedSingle = with(NightDetailStackSaver) { scope.save(single) }
    assertEquals(single, NightDetailStackSaver.restore(savedSingle!!))

    val nested = NightPageStack(
      listOf(
        NightDetail(DetailKind.COUNTRY, "Japan"),
        NightDetail(DetailKind.GENRE, "jazz"),
        NightDetail(DetailKind.ARTIST, "miles-davis"),
      ),
    )
    val savedNested = with(NightDetailStackSaver) { scope.save(nested) }
    assertEquals(nested, NightDetailStackSaver.restore(savedNested!!))
  }
}
