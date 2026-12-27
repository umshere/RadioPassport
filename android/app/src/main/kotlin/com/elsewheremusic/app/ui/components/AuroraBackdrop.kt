package com.elsewheremusic.app.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.elsewheremusic.app.ui.theme.AuroraPalette
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors
import com.elsewheremusic.app.ui.theme.auroraPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay

internal const val AuroraNightAlpha = 0.38f
internal const val AuroraDayAlpha = 0.24f
internal const val AuroraMidpointAlpha = 0.32f
internal const val AuroraDriftX = 0.055f
internal const val AuroraDriftY = 0.04f
internal const val AuroraCrossfadeMs = 2400

private val AuroraCrossfadeEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

// Radius and travel are fractions of the short edge, so the light stays round on folds.
internal class AuroraWash(val x: Float, val y: Float, val radius: Float, val phase: Double, val speed: Int = 1) {
  fun centerX(width: Float, shortSide: Float, angle: Double) =
    x * width + cos(angle * speed + phase).toFloat() * shortSide * AuroraDriftX
  fun centerY(height: Float, shortSide: Float, angle: Double) =
    y * height + sin(angle * speed + phase).toFloat() * shortSide * AuroraDriftY
}
internal val AuroraLeft = AuroraWash(0.07f, 0.26f, 0.75f, 0.0)
internal val AuroraRight = AuroraWash(0.89f, 0.57f, 0.77f, 2.1)
internal val AuroraLower = AuroraWash(0.15f, 0.87f, 0.75f, 4.2)
internal val AuroraAccent = AuroraWash(0.91f, 0.045f, 0.41f, 1.3, speed = 2)

/**
 * 4-wash GPU aurora backdrop that crossfades between pre-baked [HourBucket] palettes
 * strictly via layer alpha (2.4s ease-out) so distant hour changes never pass through
 * muddy mid-hue blends.
 */
@Composable
fun AuroraBackdrop(bucket: HourBucket, isPlaying: Boolean, reducedMotion: Boolean, modifier: Modifier) {
  val theme = LocalElsewhereColors.current
  val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
  val canAnimate = isPlaying && !reducedMotion && lifecycle.isAtLeast(Lifecycle.State.STARTED)

  var fromBucket by remember { mutableStateOf(bucket) }
  var toBucket by remember { mutableStateOf(bucket) }
  var lastDark by remember { mutableStateOf(theme.isDark) }
  val crossfade = remember { Animatable(1f) }

  LaunchedEffect(bucket, theme.isDark, reducedMotion) {
    if (theme.isDark != lastDark || reducedMotion) {
      lastDark = theme.isDark
      fromBucket = bucket
      toBucket = bucket
      crossfade.snapTo(1f)
      return@LaunchedEffect
    }
    if (bucket != toBucket) {
      fromBucket = toBucket
      toBucket = bucket
      crossfade.snapTo(0f)
      crossfade.animateTo(1f, tween(AuroraCrossfadeMs, easing = AuroraCrossfadeEasing))
      fromBucket = bucket
    }
  }

  val fromPalette = remember(fromBucket, theme.isDark) { auroraPalette(fromBucket, theme.isDark) }
  val toPalette = remember(toBucket, theme.isDark) { auroraPalette(toBucket, theme.isDark) }
  val baseAlpha = if (theme.isDark) AuroraNightAlpha else AuroraDayAlpha

  var elapsed by remember { mutableLongStateOf(0L) }
  if (canAnimate) {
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
    val p = crossfade.value.coerceIn(0f, 1f)
    drawIntoCanvas { canvas ->
      val native = canvas.nativeCanvas
      native.drawRect(0f, 0f, size.width, size.height, ink)
      fun drawScene(palette: AuroraPalette, sceneAlpha: Float) {
        if (sceneAlpha <= 0.004f) return
        fun wash(color: Color, wash: AuroraWash) {
          val radius = shortSide * wash.radius
          val cx = wash.centerX(size.width, shortSide, phase)
          val cy = wash.centerY(size.height, shortSide, phase)
          bounds.set(cx - radius, cy - radius, cx + radius, cy + radius)
          paint.color = color.copy(alpha = sceneAlpha).toArgb()
          native.drawBitmap(mask, null, bounds, paint)
        }
        wash(palette.left, AuroraLeft)
        wash(palette.right, AuroraRight)
        wash(palette.lower, AuroraLower)
        wash(palette.accent, AuroraAccent)
      }
      if (p < 0.999f && fromBucket != toBucket) {
        drawScene(fromPalette, baseAlpha * (1f - p))
      }
      drawScene(toPalette, baseAlpha * p)
    }
  }
}

// ALPHA_8 takes its colour from the drawing paint, even during an hour crossover.
private fun radialMask(): Bitmap {
  val radius = 128f
  val brush = Brush.radialGradient(
    0f to Color.White,
    0.5f to Color.White.copy(alpha = AuroraMidpointAlpha),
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
