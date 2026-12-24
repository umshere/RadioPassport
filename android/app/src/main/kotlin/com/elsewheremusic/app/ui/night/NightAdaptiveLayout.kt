package com.elsewheremusic.app.ui.night

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.adaptive.HingeInfo
import androidx.compose.material3.adaptive.Posture
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors

enum class NightWidthTier { Compact, Medium, Expanded }

enum class NightPosture { Standard, Book, Tabletop }

enum class HallLayout { Compact, Expanded }

enum class DeskLayout { Compact, Expanded, Tabletop }

enum class PassportLayout { Compact, Expanded }

enum class SwipePlayerLayout { Compact, Expanded, Tabletop }

enum class AtlasHostLayout { SinglePane, ListDetail }

@Immutable
data class NightWindowLayout(
  val widthTier: NightWidthTier = NightWidthTier.Compact,
  val isShortHeight: Boolean = false,
  val posture: NightPosture = NightPosture.Standard,
  val hingeBounds: Rect? = null,
) {
  /** Use a leading rail on Medium/Expanded widths (unfolded screens and landscape windows). */
  val useNavRail: Boolean get() = widthTier != NightWidthTier.Compact

  val canSplitSideBySide: Boolean
    get() = (widthTier == NightWidthTier.Expanded ||
      (widthTier == NightWidthTier.Medium && !isShortHeight)) &&
      posture != NightPosture.Tabletop

  val hallLayout: HallLayout
    get() = if (canSplitSideBySide) HallLayout.Expanded else HallLayout.Compact

  val deskLayout: DeskLayout
    get() = when {
      posture == NightPosture.Tabletop -> DeskLayout.Tabletop
      canSplitSideBySide -> DeskLayout.Expanded
      else -> DeskLayout.Compact
    }

  val passportLayout: PassportLayout
    get() = if (canSplitSideBySide) PassportLayout.Expanded else PassportLayout.Compact

  val swipePlayerLayout: SwipePlayerLayout
    get() = when {
      posture == NightPosture.Tabletop -> SwipePlayerLayout.Tabletop
      widthTier != NightWidthTier.Compact -> SwipePlayerLayout.Expanded
      else -> SwipePlayerLayout.Compact
    }

  val atlasHostLayout: AtlasHostLayout
    get() = if (canSplitSideBySide) AtlasHostLayout.ListDetail else AtlasHostLayout.SinglePane
}

/** Resolves window class and posture into Elsewhere's layout variants using library breakpoints only. */
internal fun resolveNightWindowLayout(
  windowSizeClass: WindowSizeClass,
  posture: Posture,
): NightWindowLayout {
  val widthTier = when {
    windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND) ->
      NightWidthTier.Expanded
    windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND) ->
      NightWidthTier.Medium
    else -> NightWidthTier.Compact
  }
  val isShortHeight = !windowSizeClass.isHeightAtLeastBreakpoint(WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND)
  val (nightPosture, hingeBounds) = resolvePosture(posture)
  return NightWindowLayout(
    widthTier = widthTier,
    isShortHeight = isShortHeight,
    posture = nightPosture,
    hingeBounds = hingeBounds,
  )
}

private fun resolvePosture(posture: Posture): Pair<NightPosture, Rect?> {
  if (posture.isTabletop) {
    val hinge = posture.hingeList.firstOrNull { !it.isVertical }
      ?: posture.hingeList.firstOrNull()
    return NightPosture.Tabletop to hinge?.bounds
  }
  val verticalHinge: HingeInfo? = posture.hingeList.firstOrNull { it.isVertical && it.isSeparating }
  if (verticalHinge != null) {
    return NightPosture.Book to verticalHinge.bounds
  }
  return NightPosture.Standard to null
}

@Composable
fun rememberNightWindowLayout(): NightWindowLayout {
  val adaptiveInfo = currentWindowAdaptiveInfo(supportLargeAndXLargeWidth = true)
  return remember(adaptiveInfo.windowSizeClass, adaptiveInfo.windowPosture) {
    resolveNightWindowLayout(adaptiveInfo.windowSizeClass, adaptiveInfo.windowPosture)
  }
}

data class HingeSplit(
  val leadingWeight: Float,
  val trailingWeight: Float,
  val gapPx: Float,
)

/**
 * Computes pane weights and hinge gap relative to a container's window-space origin and size.
 * Falls back cleanly to [defaultLeadingWeight] whenever no hinge intersects the container.
 */
internal fun computeHingeSplit(
  containerStartPx: Float,
  containerSizePx: Float,
  hingeStartPx: Float?,
  hingeEndPx: Float?,
  defaultLeadingWeight: Float,
): HingeSplit {
  val clampedDefault = defaultLeadingWeight.coerceIn(0.32f, 0.68f)
  if (containerSizePx <= 0f || hingeStartPx == null || hingeEndPx == null) {
    return HingeSplit(clampedDefault, 1f - clampedDefault, 0f)
  }
  val containerEndPx = containerStartPx + containerSizePx
  if (hingeEndPx <= containerStartPx || hingeStartPx >= containerEndPx) {
    return HingeSplit(clampedDefault, 1f - clampedDefault, 0f)
  }
  val localStart = (hingeStartPx - containerStartPx).coerceIn(0f, containerSizePx)
  val localEnd = (hingeEndPx - containerStartPx).coerceIn(localStart, containerSizePx)
  val rawGap = (localEnd - localStart).coerceAtLeast(0f)
  val maxGap = containerSizePx * 0.2f
  val gapPx = rawGap.coerceAtMost(maxGap)
  val usable = containerSizePx - gapPx
  if (usable <= 0f) {
    return HingeSplit(clampedDefault, 1f - clampedDefault, 0f)
  }
  val leadingWeight = (localStart / usable).coerceIn(0.32f, 0.68f)
  return HingeSplit(leadingWeight, 1f - leadingWeight, gapPx)
}

@Composable
internal fun AdaptiveTwoPane(
  hingeBounds: Rect?,
  defaultLeadingWeight: Float = 0.46f,
  showDivider: Boolean = true,
  modifier: Modifier = Modifier,
  leading: @Composable () -> Unit,
  trailing: @Composable () -> Unit,
) {
  val colors = LocalElsewhereColors.current
  val density = LocalDensity.current
  var containerLeft by remember { mutableFloatStateOf(0f) }
  var containerWidth by remember { mutableFloatStateOf(0f) }
  val split = computeHingeSplit(
    containerStartPx = containerLeft,
    containerSizePx = containerWidth,
    hingeStartPx = hingeBounds?.left,
    hingeEndPx = hingeBounds?.right,
    defaultLeadingWeight = defaultLeadingWeight,
  )
  val gapDp = with(density) { split.gapPx.toDp() }

  Row(
    modifier = modifier.onGloballyPositioned { coords ->
      val bounds = coords.boundsInWindow()
      containerLeft = bounds.left
      containerWidth = bounds.width
    },
  ) {
    Box(Modifier.weight(split.leadingWeight).fillMaxHeight()) {
      leading()
    }
    when {
      split.gapPx > 0.5f -> {
        Box(
          modifier = Modifier.width(gapDp).fillMaxHeight(),
          contentAlignment = Alignment.Center,
        ) {
          if (showDivider) {
            Box(Modifier.width(1.dp).fillMaxHeight().background(colors.rule))
          } else {
            Spacer(Modifier.width(gapDp))
          }
        }
      }
      showDivider -> {
        Box(Modifier.width(1.dp).fillMaxHeight().background(colors.rule))
      }
    }
    Box(Modifier.weight(split.trailingWeight).fillMaxHeight()) {
      trailing()
    }
  }
}

@Composable
internal fun TabletopSplitPane(
  hingeBounds: Rect?,
  defaultTopWeight: Float = 0.48f,
  modifier: Modifier = Modifier,
  top: @Composable () -> Unit,
  bottom: @Composable () -> Unit,
) {
  val colors = LocalElsewhereColors.current
  val density = LocalDensity.current
  var containerTop by remember { mutableFloatStateOf(0f) }
  var containerHeight by remember { mutableFloatStateOf(0f) }
  val split = computeHingeSplit(
    containerStartPx = containerTop,
    containerSizePx = containerHeight,
    hingeStartPx = hingeBounds?.top,
    hingeEndPx = hingeBounds?.bottom,
    defaultLeadingWeight = defaultTopWeight,
  )
  val gapDp = with(density) { split.gapPx.toDp() }

  Column(
    modifier = modifier.onGloballyPositioned { coords ->
      val bounds = coords.boundsInWindow()
      containerTop = bounds.top
      containerHeight = bounds.height
    },
  ) {
    Box(Modifier.weight(split.leadingWeight).fillMaxWidth()) {
      top()
    }
    if (split.gapPx > 0.5f) {
      Box(
        modifier = Modifier.height(gapDp).fillMaxWidth(),
        contentAlignment = Alignment.Center,
      ) {
        Box(Modifier.height(1.dp).fillMaxWidth().background(colors.rule))
      }
    } else {
      Box(Modifier.height(1.dp).fillMaxWidth().background(colors.rule))
    }
    Box(Modifier.weight(split.trailingWeight).fillMaxWidth()) {
      bottom()
    }
  }
}
