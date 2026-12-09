package com.elsewheremusic.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import com.elsewheremusic.app.data.HourBucket
import com.elsewheremusic.app.ui.components.AuroraAccent
import com.elsewheremusic.app.ui.components.AuroraDayAlpha
import com.elsewheremusic.app.ui.components.AuroraLeft
import com.elsewheremusic.app.ui.components.AuroraLower
import com.elsewheremusic.app.ui.components.AuroraMidpointAlpha
import com.elsewheremusic.app.ui.components.AuroraNightAlpha
import com.elsewheremusic.app.ui.components.AuroraRight
import com.elsewheremusic.app.ui.theme.EwDayBone
import com.elsewheremusic.app.ui.theme.EwDayDust
import com.elsewheremusic.app.ui.theme.EwDayInk
import com.elsewheremusic.app.ui.theme.EwLacquer
import com.elsewheremusic.app.ui.theme.EwNightBone
import com.elsewheremusic.app.ui.theme.EwNightDust
import com.elsewheremusic.app.ui.theme.EwNightInk
import com.elsewheremusic.app.ui.theme.auroraPalette
import kotlin.math.PI
import kotlin.math.hypot
import org.junit.Assert.assertTrue
import org.junit.Test

class AuroraPaletteTest {
  @Test fun hourWashesLeaveEnoughContrastForRoomText() {
    val washes = listOf(AuroraLeft, AuroraRight, AuroraLower, AuroraAccent)
    for (dark in listOf(true, false)) {
      val ink = if (dark) EwNightInk else EwDayInk
      val adverseGrain = Color(ink.toArgb() + if (dark) 0x010101 else -0x010101)
      val peak = if (dark) AuroraNightAlpha else AuroraDayAlpha
      val dust = if (dark) EwNightDust else EwDayDust
      val bone = if (dark) EwNightBone else EwDayBone
      for (hour in HourBucket.entries) {
        val palette = auroraPalette(hour, dark)
        val colors = listOf(palette.left, palette.right, palette.lower, palette.accent)
        assertTrue(EwLacquer !in colors)
        var worst = adverseGrain.luminance()
        // Portrait, landscape and square, in short-edge units. Include the exact moving peaks.
        for ((width, height) in listOf(1f to 2.2f, 2.2f to 1f, 1f to 1f)) {
          repeat(32) { frame ->
            val phase = frame * 2 * PI / 32
            val xs = washes.map { it.centerX(width, 1f, phase) }
            val ys = washes.map { it.centerY(height, 1f, phase) }
            fun sample(x: Float, y: Float) {
              var pixel = adverseGrain
              for (i in washes.indices) {
                val r = hypot(x - xs[i], y - ys[i]) / washes[i].radius
                val mask = if (r < 0.5f) 1f - 2f * r * (1f - AuroraMidpointAlpha)
                  else (2f * (1f - r)).coerceAtLeast(0f) * AuroraMidpointAlpha
                pixel = colors[i].copy(alpha = peak * mask).compositeOver(pixel)
              }
              val luminance = pixel.luminance()
              worst = if (dark) maxOf(worst, luminance) else minOf(worst, luminance)
            }
            for (i in washes.indices) sample(xs[i], ys[i])
            for (x in 0..40) for (y in 0..40) sample(width * x / 40, height * y / 40)
          }
        }
        for (text in listOf(dust, bone)) {
          val fg = text.luminance()
          val ratio = (maxOf(fg, worst) + 0.05f) / (minOf(fg, worst) + 0.05f)
          assertTrue("$hour dark=$dark text=$text contrast=$ratio", ratio >= 4.5f)
        }
      }
    }
  }
}
