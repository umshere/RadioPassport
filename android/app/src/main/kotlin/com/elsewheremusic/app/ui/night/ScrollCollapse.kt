package com.elsewheremusic.app.ui.night

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Computes the next hero collapse offset and consumed vertical scroll delta.
 * Negative [dy] scrolls content up (collapsing the hero); positive [dy] expands it.
 */
internal fun consumeCollapseDelta(
  currentOffset: Float,
  rangePx: Float,
  dy: Float,
): Pair<Float, Float> {
  if (rangePx <= 0f) return 0f to 0f
  val next = (currentOffset - dy).coerceIn(0f, rangePx)
  val consumed = -(next - currentOffset)
  return next to consumed
}

/**
 * Updates an enter-always bar offset in `[-barHeightPx, 0f]` without stealing scroll.
 */
internal fun updateEnterAlwaysOffset(
  currentOffset: Float,
  barHeightPx: Float,
  dy: Float,
): Float {
  if (barHeightPx <= 0f) return 0f
  return (currentOffset + dy).coerceIn(-barHeightPx, 0f)
}

/**
 * Decides whether a finger-tracked upward MiniPlayer drag should commit to opening the Desk.
 */
internal fun shouldCommitDragOpen(progress: Float, velocityPxPerSec: Float): Boolean =
  progress >= 0.25f || velocityPxPerSec <= -650f

/**
 * Decides whether a downward drag or flick on the Desk should dismiss it back to the Hall.
 */
internal fun shouldCommitDragClose(
  dragPx: Float,
  thresholdPx: Float,
  velocityPxPerSec: Float,
): Boolean = dragPx >= thresholdPx || (dragPx > 12f && velocityPxPerSec >= 650f)

@Stable
internal class CollapsingHeaderState(
  initialMaxHeightPx: Float,
  initialMinHeightPx: Float,
) {
  var maxHeightPx by mutableFloatStateOf(initialMaxHeightPx.coerceAtLeast(0f))
  var minHeightPx by mutableFloatStateOf(initialMinHeightPx.coerceAtLeast(0f))
  var collapseOffsetPx by mutableFloatStateOf(0f)

  val rangePx: Float
    get() = (maxHeightPx - minHeightPx).coerceAtLeast(0f)

  val currentHeightPx: Float
    get() = (maxHeightPx - collapseOffsetPx).coerceIn(minHeightPx, maxHeightPx)

  val progress: Float
    get() = if (rangePx <= 0f) 0f else (collapseOffsetPx / rangePx).coerceIn(0f, 1f)

  val connection: NestedScrollConnection = object : NestedScrollConnection {
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
      if (available.y >= 0f) return Offset.Zero
      val (next, consumedY) = consumeCollapseDelta(collapseOffsetPx, rangePx, available.y)
      collapseOffsetPx = next
      return Offset(0f, consumedY)
    }

    override fun onPostScroll(
      consumed: Offset,
      available: Offset,
      source: NestedScrollSource,
    ): Offset {
      if (available.y <= 0f) return Offset.Zero
      val (next, consumedY) = consumeCollapseDelta(collapseOffsetPx, rangePx, available.y)
      collapseOffsetPx = next
      return Offset(0f, consumedY)
    }
  }
}

@Composable
internal fun rememberCollapsingHeaderState(
  expandedHeight: Dp,
  collapsedHeight: Dp = 56.dp,
): CollapsingHeaderState {
  val density = LocalDensity.current
  val maxPx = with(density) { expandedHeight.toPx() }
  val minPx = with(density) { collapsedHeight.toPx() }
  val state = remember { CollapsingHeaderState(maxPx, minPx) }
  SideEffect {
    state.maxHeightPx = maxPx.coerceAtLeast(minPx)
    state.minHeightPx = minPx.coerceAtLeast(0f)
    val clamped = state.collapseOffsetPx.coerceIn(0f, state.rangePx)
    if (clamped != state.collapseOffsetPx) {
      state.collapseOffsetPx = clamped
    }
  }
  return state
}

@Stable
internal class EnterAlwaysBarState(
  initialHeightPx: Float,
  initialEnabled: Boolean,
) {
  var heightPx by mutableFloatStateOf(initialHeightPx.coerceAtLeast(0f))
  var offsetPx by mutableFloatStateOf(0f)
  var enabled by mutableStateOf(initialEnabled)

  val visibleHeightPx: Float
    get() = if (!enabled) heightPx else (heightPx + offsetPx).coerceIn(0f, heightPx)

  val visibleFraction: Float
    get() = if (!enabled || heightPx <= 0f) 1f else (1f + offsetPx / heightPx).coerceIn(0f, 1f)

  fun reset() {
    offsetPx = 0f
  }

  val connection: NestedScrollConnection = object : NestedScrollConnection {
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
      if (!enabled) return Offset.Zero
      offsetPx = updateEnterAlwaysOffset(offsetPx, heightPx, available.y)
      return Offset.Zero
    }
  }
}

@Composable
internal fun rememberEnterAlwaysBarState(
  barHeight: Dp = 48.dp,
  enabled: Boolean = true,
): EnterAlwaysBarState {
  val density = LocalDensity.current
  val heightPx = with(density) { barHeight.toPx() }
  val state = remember { EnterAlwaysBarState(heightPx, enabled) }
  SideEffect {
    state.heightPx = heightPx.coerceAtLeast(0f)
    state.enabled = enabled
    if (!enabled) {
      state.offsetPx = 0f
    } else {
      state.offsetPx = state.offsetPx.coerceIn(-state.heightPx, 0f)
    }
  }
  return state
}

/**
 * Updates measured height during the layout phase only, avoiding recomposition while scrolling.
 */
internal fun Modifier.collapsingLayoutHeight(heightPx: () -> Float): Modifier =
  layout { measurable, constraints ->
    val target = heightPx().roundToInt().coerceAtLeast(0)
    val clamped = target.coerceIn(
      minOf(target, constraints.maxHeight),
      constraints.maxHeight,
    )
    val placeable = measurable.measure(
      constraints.copy(minHeight = clamped, maxHeight = clamped),
    )
    layout(placeable.width, clamped) {
      placeable.place(0, 0)
    }
  }
