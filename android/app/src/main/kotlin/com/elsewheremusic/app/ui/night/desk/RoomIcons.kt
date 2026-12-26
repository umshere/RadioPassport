package com.elsewheremusic.app.ui.night.desk

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.elsewheremusic.app.ui.night.LocalReducedMotion
import kotlinx.coroutines.launch

internal const val PAPER_PLANE_HANDOFF_MS = 360L

internal fun paperPlaneHandoffDelayMs(reducedMotion: Boolean): Long =
  if (reducedMotion) 0L else PAPER_PLANE_HANDOFF_MS

/** Handcrafted square-geometry icons matching Elsewhere's web Listen Together & Ticket Sheet. */
@Composable
fun SignalTableIcon(
  tint: Color,
  modifier: Modifier = Modifier,
  size: Dp = 20.dp,
  live: Boolean = false,
) {
  val reduced = LocalReducedMotion.current
  val pulse = if (live && !reduced) {
    val transition = rememberInfiniteTransition(label = "signalTablePulse")
    val p by transition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 4000, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Restart,
      ),
      label = "signalTableWave",
    )
    p
  } else {
    0f
  }

  Canvas(modifier = modifier.size(size)) {
    val s = this.size.minDimension / 24f
    val stroke = Stroke(width = 1.6f * s, cap = StrokeCap.Square, join = StrokeJoin.Miter)
    if (live && !reduced) {
      drawCircle(
        color = tint.copy(alpha = (1f - pulse) * 0.42f),
        radius = (3f + pulse * 8.5f) * s,
        center = Offset(12f * s, 12f * s),
        style = Stroke(width = 1.2f * s),
      )
    }
    drawCircle(
      color = tint,
      radius = (if (live) 2.6f else 2.2f) * s,
      center = Offset(12f * s, 12f * s),
    )
    drawArc(
      color = tint,
      startAngle = 135f,
      sweepAngle = 90f,
      useCenter = false,
      topLeft = Offset(6.5f * s, 6.5f * s),
      size = Size(11f * s, 11f * s),
      style = stroke,
    )
    drawArc(
      color = tint,
      startAngle = -45f,
      sweepAngle = 90f,
      useCenter = false,
      topLeft = Offset(6.5f * s, 6.5f * s),
      size = Size(11f * s, 11f * s),
      style = stroke,
    )
    drawArc(
      color = tint,
      startAngle = 135f,
      sweepAngle = 90f,
      useCenter = false,
      topLeft = Offset(2.4f * s, 2.4f * s),
      size = Size(19.2f * s, 19.2f * s),
      style = stroke,
    )
    drawArc(
      color = tint,
      startAngle = -45f,
      sweepAngle = 90f,
      useCenter = false,
      topLeft = Offset(2.4f * s, 2.4f * s),
      size = Size(19.2f * s, 19.2f * s),
      style = stroke,
    )
  }
}

@Composable
fun CardFrameIcon(
  tint: Color,
  modifier: Modifier = Modifier,
  size: Dp = 18.dp,
) {
  Canvas(modifier = modifier.size(size)) {
    val s = this.size.minDimension / 24f
    val stroke = Stroke(width = 1.6f * s, cap = StrokeCap.Square, join = StrokeJoin.Miter)
    drawRect(color = tint, topLeft = Offset(3f * s, 5.5f * s), size = Size(18f * s, 13f * s), style = stroke)
    drawRect(color = tint, topLeft = Offset(15.5f * s, 8.2f * s), size = Size(3f * s, 3.6f * s), style = Stroke(width = 1.3f * s))
    drawLine(color = tint, start = Offset(6f * s, 13.5f * s), end = Offset(12.5f * s, 13.5f * s), strokeWidth = 1.5f * s, cap = StrokeCap.Square)
    drawLine(color = tint, start = Offset(6f * s, 16f * s), end = Offset(10f * s, 16f * s), strokeWidth = 1.5f * s, cap = StrokeCap.Square)
  }
}

@Composable
fun LinkChainIcon(
  tint: Color,
  modifier: Modifier = Modifier,
  size: Dp = 18.dp,
) {
  Canvas(modifier = modifier.size(size)) {
    val s = this.size.minDimension / 24f
    val stroke = Stroke(width = 1.6f * s, cap = StrokeCap.Square, join = StrokeJoin.Miter)
    val left = Path().apply {
      moveTo(10.5f * s, 9f * s)
      lineTo(5f * s, 9f * s)
      lineTo(5f * s, 15f * s)
      lineTo(10.5f * s, 15f * s)
    }
    val right = Path().apply {
      moveTo(13.5f * s, 9f * s)
      lineTo(19f * s, 9f * s)
      lineTo(19f * s, 15f * s)
      lineTo(13.5f * s, 15f * s)
    }
    drawPath(left, color = tint, style = stroke)
    drawPath(right, color = tint, style = stroke)
    drawLine(color = tint, start = Offset(8.5f * s, 12f * s), end = Offset(15.5f * s, 12f * s), strokeWidth = 1.6f * s, cap = StrokeCap.Square)
  }
}

@Composable
fun CheckStampIcon(
  tint: Color,
  modifier: Modifier = Modifier,
  size: Dp = 18.dp,
  progress: Float = 1f,
) {
  Canvas(modifier = modifier.size(size)) {
    val p = progress.coerceIn(0f, 1f)
    if (p <= 0f) return@Canvas
    val s = this.size.minDimension / 24f
    val x0 = 5f * s
    val y0 = 12.5f * s
    val x1 = 9.8f * s
    val y1 = 17.2f * s
    val x2 = 19f * s
    val y2 = 7.2f * s
    val path = Path().apply {
      moveTo(x0, y0)
      if (p <= 0.4f) {
        val t = p / 0.4f
        lineTo(x0 + (x1 - x0) * t, y0 + (y1 - y0) * t)
      } else {
        val t = (p - 0.4f) / 0.6f
        lineTo(x1, y1)
        lineTo(x1 + (x2 - x1) * t, y1 + (y2 - y1) * t)
      }
    }
    drawPath(
      path,
      color = tint,
      style = Stroke(width = 1.9f * s, cap = StrokeCap.Square, join = StrokeJoin.Miter),
    )
  }
}

/** Square-miter paper plane with pull-back -> diagonal launch -> reset pulse on [triggerTick]. */
@Composable
fun PaperPlaneGlyph(
  tint: Color,
  modifier: Modifier = Modifier,
  size: Dp = 18.dp,
  triggerTick: Int = 0,
  reducedMotion: Boolean = LocalReducedMotion.current,
) {
  val tx = remember { Animatable(0f) }
  val ty = remember { Animatable(0f) }
  val alpha = remember { Animatable(1f) }

  LaunchedEffect(triggerTick, reducedMotion) {
    if (triggerTick <= 0 || reducedMotion) {
      tx.snapTo(0f)
      ty.snapTo(0f)
      alpha.snapTo(1f)
      return@LaunchedEffect
    }
    // Pull back (110ms), launch diagonally/fade (250ms = 360ms handoff), reset cleanly (200ms = 560ms total).
    val pull = launch {
      launch { tx.animateTo(-3f, tween(110, easing = FastOutSlowInEasing)) }
      ty.animateTo(3f, tween(110, easing = FastOutSlowInEasing))
    }
    pull.join()
    val fly = launch {
      launch { tx.animateTo(16f, tween(250, easing = FastOutSlowInEasing)) }
      launch { ty.animateTo(-16f, tween(250, easing = FastOutSlowInEasing)) }
      alpha.animateTo(0f, tween(220, easing = FastOutSlowInEasing))
    }
    fly.join()
    tx.snapTo(-6f)
    ty.snapTo(6f)
    launch { tx.animateTo(0f, tween(200, easing = FastOutSlowInEasing)) }
    launch { ty.animateTo(0f, tween(200, easing = FastOutSlowInEasing)) }
    alpha.animateTo(1f, tween(180, easing = FastOutSlowInEasing))
  }

  Canvas(
    modifier = modifier
      .size(size)
      .graphicsLayer {
        translationX = tx.value * density
        translationY = ty.value * density
        this.alpha = alpha.value
      },
  ) {
    val s = this.size.minDimension / 24f
    val stroke = Stroke(width = 1.6f * s, cap = StrokeCap.Square, join = StrokeJoin.Miter)
    val wing = Path().apply {
      moveTo(20.5f * s, 3.5f * s)
      lineTo(3.5f * s, 10.5f * s)
      lineTo(10.5f * s, 13.5f * s)
      lineTo(13.5f * s, 20.5f * s)
      close()
    }
    drawPath(wing, color = tint, style = stroke)
    drawLine(
      color = tint,
      start = Offset(20.5f * s, 3.5f * s),
      end = Offset(10.5f * s, 13.5f * s),
      strokeWidth = 1.5f * s,
      cap = StrokeCap.Square,
    )
  }
}

@Composable
fun QrStampIcon(
  tint: Color,
  modifier: Modifier = Modifier,
  size: Dp = 18.dp,
) {
  Canvas(modifier = modifier.size(size)) {
    val s = this.size.minDimension / 24f
    val stroke = Stroke(width = 1.6f * s, cap = StrokeCap.Square, join = StrokeJoin.Miter)
    val corners = Path().apply {
      moveTo(4f * s, 9f * s); lineTo(4f * s, 4f * s); lineTo(9f * s, 4f * s)
      moveTo(20f * s, 9f * s); lineTo(20f * s, 4f * s); lineTo(15f * s, 4f * s)
      moveTo(4f * s, 15f * s); lineTo(4f * s, 20f * s); lineTo(9f * s, 20f * s)
      moveTo(20f * s, 15f * s); lineTo(20f * s, 20f * s); lineTo(15f * s, 20f * s)
    }
    drawPath(corners, color = tint, style = stroke)
    drawRect(color = tint, topLeft = Offset(8.5f * s, 8.5f * s), size = Size(3f * s, 3f * s))
    drawRect(color = tint, topLeft = Offset(13f * s, 8.5f * s), size = Size(2.5f * s, 2.5f * s))
    drawRect(color = tint, topLeft = Offset(8.5f * s, 13f * s), size = Size(2.5f * s, 2.5f * s))
    drawRect(color = tint, topLeft = Offset(13.5f * s, 13.5f * s), size = Size(2f * s, 2f * s))
  }
}

@Composable
fun StepOutIcon(
  tint: Color,
  modifier: Modifier = Modifier,
  size: Dp = 18.dp,
) {
  Canvas(modifier = modifier.size(size)) {
    val s = this.size.minDimension / 24f
    val stroke = Stroke(width = 1.6f * s, cap = StrokeCap.Square, join = StrokeJoin.Miter)
    val door = Path().apply {
      moveTo(13f * s, 4f * s)
      lineTo(5f * s, 4f * s)
      lineTo(5f * s, 20f * s)
      lineTo(13f * s, 20f * s)
    }
    drawPath(door, color = tint, style = stroke)
    val arrow = Path().apply {
      moveTo(10f * s, 12f * s)
      lineTo(20f * s, 12f * s)
      moveTo(16.5f * s, 8.5f * s)
      lineTo(20f * s, 12f * s)
      lineTo(16.5f * s, 15.5f * s)
    }
    drawPath(arrow, color = tint, style = stroke)
  }
}
