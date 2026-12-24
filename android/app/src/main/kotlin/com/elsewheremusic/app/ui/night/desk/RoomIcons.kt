package com.elsewheremusic.app.ui.night.desk

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Handcrafted square-geometry icons matching Elsewhere's web Listen Together surface. */
@Composable
fun SignalTableIcon(
  tint: Color,
  modifier: Modifier = Modifier,
  size: Dp = 20.dp,
  live: Boolean = false,
) {
  Canvas(modifier = modifier.size(size)) {
    val s = this.size.minDimension / 24f
    val stroke = Stroke(width = 1.7f * s, cap = StrokeCap.Square, join = StrokeJoin.Miter)
    drawCircle(
      color = tint,
      radius = (if (live) 2.6f else 2.2f) * s,
      center = Offset(12f * s, 12f * s),
    )
    // Inner arcs (r = 5.5)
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
    // Outer arcs (r = 9.6)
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
fun QrStampIcon(
  tint: Color,
  modifier: Modifier = Modifier,
  size: Dp = 18.dp,
) {
  Canvas(modifier = modifier.size(size)) {
    val s = this.size.minDimension / 24f
    val stroke = Stroke(width = 1.7f * s, cap = StrokeCap.Square, join = StrokeJoin.Miter)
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
    val stroke = Stroke(width = 1.7f * s, cap = StrokeCap.Square, join = StrokeJoin.Miter)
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
