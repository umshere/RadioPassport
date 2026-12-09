package com.elsewheremusic.app.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.elsewheremusic.app.data.HourBucket
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors
import com.elsewheremusic.app.ui.theme.auroraPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay

@Composable
fun AuroraBackdrop(bucket: HourBucket, isPlaying: Boolean, reducedMotion: Boolean, modifier: Modifier) {
  val theme = LocalElsewhereColors.current
  val palette = remember(bucket, theme.isDark) { auroraPalette(bucket, theme.isDark) }
  val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
  val canAnimate = !reducedMotion && lifecycle.isAtLeast(Lifecycle.State.STARTED)
  val left by washColor(palette.left, canAnimate)
  val right by washColor(palette.right, canAnimate)
  val lower by washColor(palette.lower, canAnimate)
  val alpha = if (theme.isDark) 0.20f else 0.14f

  var elapsed by remember { mutableLongStateOf(0L) }
  if (canAnimate && isPlaying) {
    LaunchedEffect(Unit) {
      var previous = SystemClock.uptimeMillis()
      while (true) {
        delay(50)
        val now = SystemClock.uptimeMillis()
        elapsed = (elapsed + now - previous) % 32_000L
        previous = now
      }
    }
  }

  val ink = remember(theme.ink) { grainedInk(theme.ink) }
  val mask = remember { radialMask() }
  val paint = remember { Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG) }
  val bounds = remember { RectF() }
  Canvas(modifier) {
    val phase = elapsed * (2.0 * PI / 32_000.0)
    val shortSide = size.minDimension
    val radius = 0.62f * shortSide
    drawIntoCanvas { canvas ->
      val native = canvas.nativeCanvas
      native.drawRect(0f, 0f, size.width, size.height, ink)
      fun wash(color: Color, x: Float, y: Float, angle: Double) {
        val cx = x * size.width + cos(angle).toFloat() * shortSide * 0.035f
        val cy = y * size.height + sin(angle).toFloat() * shortSide * 0.025f
        bounds.set(cx - radius, cy - radius, cx + radius, cy + radius)
        paint.color = color.copy(alpha = alpha).toArgb()
        native.drawBitmap(mask, null, bounds, paint)
      }
      wash(left, 0.10f, 0.28f, phase)
      wash(right, 0.84f, 0.48f, phase + 2.1)
      wash(lower, 0.22f, 0.86f, phase + 4.2)
    }
  }
}

@Composable
private fun washColor(target: Color, animate: Boolean): State<Color> =
  if (animate) animateColorAsState(target, tween(900), label = "hour wash")
  else rememberUpdatedState(target)

// ALPHA_8 takes its colour from the drawing paint, even during an hour crossover.
private fun radialMask(): Bitmap {
  val radius = 128f
  val brush = Brush.radialGradient(
    0f to Color.White,
    0.5f to Color.White.copy(alpha = 0.32f),
    1f to Color.White.copy(alpha = 0f),
    center = Offset(radius, radius),
    radius = radius,
  )
  val paint = androidx.compose.ui.graphics.Paint()
  brush.applyTo(Size(256f, 256f), paint, 1f)
  val mask = Bitmap.createBitmap(256, 256, Bitmap.Config.ALPHA_8)
  android.graphics.Canvas(mask).drawCircle(radius, radius, radius, paint.asFrameworkPaint())
  return mask
}

// Put one code value of stationary dither in the ink fill itself.
private fun grainedInk(ink: Color): Paint {
  val random = Random(73)
  val argb = ink.toArgb()
  val pixels = IntArray(64 * 64) { if (random.nextBoolean()) argb + 0x010101 else argb - 0x010101 }
  val tile = Bitmap.createBitmap(pixels, 64, 64, Bitmap.Config.ARGB_8888)
  return Paint().apply { shader = BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT) }
}
