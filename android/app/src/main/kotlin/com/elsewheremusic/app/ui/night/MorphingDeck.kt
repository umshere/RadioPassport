package com.elsewheremusic.app.ui.night

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.elsewheremusic.app.ui.theme.AzeretMonoFamily
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.launch

enum class MorphViewMode(val label: String) {
  GRID("Grid"),
  LIST("List"),
  STACK("Stack"),
}

internal data class StackCardVisual(
  val scale: Float,
  val rotationDeg: Float,
  val offsetXdp: Float,
  val offsetYdp: Float,
  val alpha: Float,
)

internal data class WarpCardVisual(
  val rotationDeg: Float,
  val scaleX: Float,
  val scaleY: Float,
  val translationXFraction: Float,
  val pivotX: Float,
  val alpha: Float,
  val glowAlpha: Float,
  val blurRadiusDp: Float,
  val glassVeilAlpha: Float,
)

internal val MorphBoundsSpring = spring<Rect>(dampingRatio = 0.80f, stiffness = 360f)
internal val MorphFloatSpring = spring<Float>(dampingRatio = 0.78f, stiffness = 380f)

internal fun shouldCommitRightSwipe(progress: Float, velocityPxPerSec: Float): Boolean =
  progress >= 0.28f || velocityPxPerSec >= 650f

/**
 * Returns +1 (next station) on a committed left swipe, -1 (previous station) on a committed
 * right swipe, or 0 if the drag should spring back.
 */
internal fun shouldCommitStationSwipe(
  dragPx: Float,
  thresholdPx: Float,
  velocityPxPerSec: Float,
): Int {
  val byDistance = abs(dragPx) >= thresholdPx
  val byVelocity = abs(velocityPxPerSec) >= 520f
  if (!byDistance && !byVelocity) return 0
  val dir = if (abs(dragPx) >= 16f) dragPx else velocityPxPerSec
  return if (dir < 0f) 1 else -1
}

internal data class MorphOrigin(
  val pivotX: Float = 0.5f,
  val pivotY: Float = 0.35f,
)

internal fun normalizedMorphPivot(
  centerX: Float,
  centerY: Float,
  containerWidth: Float,
  containerHeight: Float,
): MorphOrigin {
  if (containerWidth <= 0f || containerHeight <= 0f) return MorphOrigin()
  return MorphOrigin(
    pivotX = (centerX / containerWidth).coerceIn(0.15f, 0.85f),
    pivotY = (centerY / containerHeight).coerceIn(0.15f, 0.85f),
  )
}

internal fun advanceStackIndex(current: Int, delta: Int, count: Int): Int {
  if (count <= 0) return 0
  return ((current + delta) % count + count) % count
}

private val StackTiltAngles = floatArrayOf(0f, -4.2f, 3.4f, -2.4f, 1.6f)

internal fun stackCardTransform(depthIndex: Int, dragFraction: Float): StackCardVisual {
  val t = dragFraction.coerceIn(0f, 1f)
  val d = (depthIndex.toFloat() - t).coerceAtLeast(0f)
  val lo = d.toInt().coerceIn(0, StackTiltAngles.lastIndex)
  val hi = (lo + 1).coerceIn(0, StackTiltAngles.lastIndex)
  val frac = d - d.toInt()
  val rotationDeg = StackTiltAngles[lo] + (StackTiltAngles[hi] - StackTiltAngles[lo]) * frac
  val scale = (1f - 0.045f * d).coerceAtLeast(0.76f)
  val offsetYdp = 10f * d
  val offsetXdp = if (d == 0f) 0f else (if (depthIndex % 2 == 1) -8f else 8f) * d.coerceAtMost(2f)
  val alpha = (1f - 0.16f * d).coerceIn(0.25f, 1f)
  return StackCardVisual(
    scale = scale,
    rotationDeg = rotationDeg,
    offsetXdp = offsetXdp,
    offsetYdp = offsetYdp,
    alpha = alpha,
  )
}

internal fun warpCardTransform(pageOffset: Float, maxRotationDeg: Float = 58f): WarpCardVisual {
  val clamped = pageOffset.coerceIn(-1.5f, 1.5f)
  val absOff = abs(clamped)
  val t = absOff.coerceIn(0f, 1f)
  val rotationDeg = -clamped * maxRotationDeg
  val scaleX = (1f - 0.28f * absOff).coerceIn(0.64f, 1f)
  val scaleY = (1f + 0.09f * t * t).coerceIn(1f, 1.10f)
  val translationXFraction = -clamped * 0.08f * t
  val pivotX = (0.5f - clamped.coerceIn(-1f, 1f) * 0.34f).coerceIn(0.14f, 0.86f)
  val alpha = (1f - 0.34f * absOff).coerceIn(0.48f, 1f)
  val glowAlpha = (1f - absOff * 2.6f).coerceIn(0f, 1f)
  val blurRadiusDp = ((absOff - 0.14f).coerceAtLeast(0f) * 14f).coerceIn(0f, 14f)
  val glassVeilAlpha = ((absOff - 0.10f).coerceAtLeast(0f) * 0.92f).coerceIn(0f, 0.85f)
  return WarpCardVisual(
    rotationDeg = rotationDeg,
    scaleX = scaleX,
    scaleY = scaleY,
    translationXFraction = translationXFraction,
    pivotX = pivotX,
    alpha = alpha,
    glowAlpha = glowAlpha,
    blurRadiusDp = blurRadiusDp,
    glassVeilAlpha = glassVeilAlpha,
  )
}

@Composable
internal fun <T> InteractiveCardStack(
  items: List<T>,
  itemKey: (T) -> Any,
  onTopTap: (T) -> Unit,
  modifier: Modifier = Modifier,
  cardContent: @Composable (item: T, isTop: Boolean) -> Unit,
) {
  if (items.isEmpty()) return
  val colors = LocalElsewhereColors.current
  val reduced = LocalReducedMotion.current
  val scope = rememberCoroutineScope()
  var topIndexRaw by rememberSaveable { mutableIntStateOf(0) }
  val topIndex = topIndexRaw.coerceIn(0, items.lastIndex)
  val dragX = remember { Animatable(0f) }
  val velocityTracker = remember { VelocityTracker() }
  val visibleCount = minOf(5, items.size)

  fun flip(delta: Int) {
    val next = advanceStackIndex(topIndex, delta, items.size)
    if (reduced || items.size <= 1) {
      topIndexRaw = next
      return
    }
    scope.launch {
      val direction = if (delta >= 0) -1f else 1f
      dragX.animateTo(direction * 460f, MorphFloatSpring)
      topIndexRaw = next
      dragX.snapTo(0f)
    }
  }

  Column(
    modifier = modifier.fillMaxWidth(),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(18.dp),
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .padding(top = 8.dp, bottom = 36.dp),
      contentAlignment = Alignment.Center,
    ) {
      for (depth in (visibleCount - 1) downTo 0) {
        val index = advanceStackIndex(topIndex, depth, items.size)
        val item = items[index]
        val isTop = depth == 0
        key(itemKey(item)) {
          val dragModifier = if (isTop && items.size > 1) {
            Modifier
              .pointerInput(topIndex, items.size, reduced) {
                val thresholdPx = 96.dp.toPx()
                detectHorizontalDragGestures(
                  onDragStart = {
                    velocityTracker.resetTracking()
                  },
                  onHorizontalDrag = { change, dragAmount ->
                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                    change.consume()
                    scope.launch { dragX.snapTo(dragX.value + dragAmount) }
                  },
                  onDragCancel = {
                    scope.launch { dragX.animateTo(0f, MorphFloatSpring) }
                  },
                  onDragEnd = {
                    val velocityX = velocityTracker.calculateVelocity().x
                    val current = dragX.value
                    val commit = abs(current) >= thresholdPx || abs(velocityX) >= 650f
                    if (commit) {
                      val dir = if (abs(current) >= 12f) sign(current) else if (velocityX >= 0f) 1f else -1f
                      val delta = if (dir < 0f) 1 else -1
                      scope.launch {
                        if (!reduced) {
                          val exitTarget = dir * (size.width.toFloat().coerceAtLeast(320f) * 1.15f)
                          dragX.animateTo(exitTarget, MorphFloatSpring)
                        }
                        topIndexRaw = advanceStackIndex(topIndex, delta, items.size)
                        dragX.snapTo(0f)
                      }
                    } else {
                      scope.launch { dragX.animateTo(0f, MorphFloatSpring) }
                    }
                  },
                )
              }
              .clickable(role = Role.Button) { onTopTap(item) }
          } else if (isTop) {
            Modifier.clickable(role = Role.Button) { onTopTap(item) }
          } else {
            Modifier
          }

          Box(
            modifier = Modifier
              .zIndex((visibleCount - depth).toFloat())
              .graphicsLayer {
                val rawDrag = dragX.value
                val dragFraction = (abs(rawDrag) / 360f).coerceIn(0f, 1f)
                val visual = stackCardTransform(depth, dragFraction)
                scaleX = visual.scale
                scaleY = visual.scale
                alpha = if (reduced && depth > 0) visual.alpha else visual.alpha
                if (isTop) {
                  translationX = rawDrag
                  translationY = 0f
                  rotationZ = if (reduced) 0f else (rawDrag / 18f).coerceIn(-14f, 14f)
                } else {
                  translationX = visual.offsetXdp.dp.toPx()
                  translationY = visual.offsetYdp.dp.toPx()
                  rotationZ = if (reduced) 0f else visual.rotationDeg
                }
              }
              .then(dragModifier),
          ) {
            cardContent(item, isTop)
          }
        }
      }
    }

    if (items.size > 1) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = { flip(-1) },
          modifier = Modifier
            .size(48.dp)
            .border(1.dp, colors.rule),
        ) {
          Icon(
            Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
            contentDescription = "Previous card",
            tint = colors.bone,
          )
        }
        Text(
          text = "${topIndex + 1} / ${items.size}",
          style = MaterialTheme.typography.labelMedium.copy(
            fontFamily = AzeretMonoFamily,
            fontSize = 12.sp,
            letterSpacing = 1.sp,
            fontFeatureSettings = "tnum",
          ),
          color = colors.dust,
        )
        IconButton(
          onClick = { flip(1) },
          modifier = Modifier
            .size(48.dp)
            .border(1.dp, colors.rule),
        ) {
          Icon(
            Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = "Next card",
            tint = colors.bone,
          )
        }
      }
    }
  }
}
