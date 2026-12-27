package com.elsewheremusic.app.ui.night

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.launch

internal fun shouldDismissHorizontalSwipe(
  dxPx: Float,
  widthPx: Float,
  velocityPxPerSec: Float,
  density: Float,
): Boolean {
  val distanceThreshold = max(56f * density, min(96f * density, widthPx * 0.28f))
  if (abs(dxPx) >= distanceThreshold) return true
  return abs(dxPx) >= 24f * density && abs(velocityPxPerSec) >= 420f * density
}

internal fun swipeDismissAlpha(dxPx: Float, density: Float): Float {
  val span = (240f * density).coerceAtLeast(1f)
  return (1f - abs(dxPx) / span).coerceIn(0.28f, 1f)
}

/**
 * Horizontal swipe-to-dismiss gesture for sudden floating cards and stamp toasts.
 * Yields to vertical scroll (`abs(dy) > 12dp`), leaves child clicks intact, springs
 * back on early release, and exits cleanly to `±115%` width on commit.
 */
fun Modifier.swipeToDismissCard(
  reducedMotion: Boolean,
  onDismiss: () -> Unit,
): Modifier = composed {
  val density = LocalDensity.current.density
  val scope = rememberCoroutineScope()
  val offsetX = remember { Animatable(0f) }
  val alpha = remember { Animatable(1f) }
  val latestDismiss = rememberUpdatedState(onDismiss)
  val velocityTracker = remember { VelocityTracker() }

  this
    .graphicsLayer {
      translationX = offsetX.value
      this.alpha = alpha.value
    }
    .pointerInput(reducedMotion, density) {
      val verticalYieldPx = 12f * density
      awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        var lockedHorizontal = false
        var yieldedVertical = false
        var dx = 0f
        var dy = 0f
        velocityTracker.resetTracking()
        val pointer = awaitTouchSlopOrCancellation(down.id) { change, overSlop ->
          dx += overSlop.x
          dy += overSlop.y
          if (abs(dy) > verticalYieldPx && abs(dy) > abs(dx)) {
            yieldedVertical = true
          } else if (abs(dx) > abs(dy)) {
            lockedHorizontal = true
            change.consume()
          }
        }
        if (pointer == null || yieldedVertical || !lockedHorizontal) return@awaitEachGesture

        scope.launch {
          offsetX.snapTo(dx)
          alpha.snapTo(swipeDismissAlpha(dx, density))
        }
        val released = drag(pointer.id) { change ->
          val delta = change.positionChange()
          dx += delta.x
          velocityTracker.addPosition(change.uptimeMillis, change.position)
          scope.launch {
            offsetX.snapTo(dx)
            alpha.snapTo(swipeDismissAlpha(dx, density))
          }
          change.consume()
        }
        val vx = velocityTracker.calculateVelocity().x
        val widthPx = size.width.toFloat().coerceAtLeast(1f)
        if (released && shouldDismissHorizontalSwipe(dx, widthPx, vx, density)) {
          val dir = if (dx >= 0f) 1f else -1f
          scope.launch {
            if (reducedMotion) {
              offsetX.snapTo(0f)
              alpha.snapTo(1f)
              latestDismiss.value()
            } else {
              launch { offsetX.animateTo(dir * widthPx * 1.15f, tween(180, easing = FastOutSlowInEasing)) }
              alpha.animateTo(0f, tween(180, easing = FastOutSlowInEasing))
              latestDismiss.value()
              offsetX.snapTo(0f)
              alpha.snapTo(1f)
            }
          }
        } else {
          scope.launch {
            if (reducedMotion) {
              offsetX.snapTo(0f)
              alpha.snapTo(1f)
            } else {
              launch { offsetX.animateTo(0f, PlayfulSnapSpring) }
              alpha.animateTo(1f, tween(180, easing = FastOutSlowInEasing))
            }
          }
        }
      }
    }
}
