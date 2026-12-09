package com.elsewheremusic.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import com.elsewheremusic.app.data.HourBucket
import com.elsewheremusic.app.ui.theme.EwDayBone
import com.elsewheremusic.app.ui.theme.EwDayDust
import com.elsewheremusic.app.ui.theme.EwDayInk
import com.elsewheremusic.app.ui.theme.EwNightBone
import com.elsewheremusic.app.ui.theme.EwNightDust
import com.elsewheremusic.app.ui.theme.EwNightInk
import com.elsewheremusic.app.ui.theme.auroraPalette
import org.junit.Assert.assertTrue
import org.junit.Test

class AuroraPaletteTest {
  @Test fun hourWashesLeaveEnoughContrastForRoomText() {
    for (dark in listOf(true, false)) {
      val ink = if (dark) EwNightInk else EwDayInk
      val adverseGrain = Color(ink.toArgb() + if (dark) 0x010101 else -0x010101)
      val text = if (dark) listOf(EwNightBone, EwNightDust) else listOf(EwDayBone, EwDayDust)
      val overlapBudget = if (dark) 0.23f else 0.18f
      for (hour in HourBucket.entries) {
        val palette = auroraPalette(hour, dark)
        for (wash in listOf(palette.left, palette.right, palette.lower)) {
          val bg = wash.copy(alpha = overlapBudget).compositeOver(adverseGrain).luminance()
          for (color in text) {
            val fg = color.luminance()
            val contrast = (maxOf(bg, fg) + 0.05f) / (minOf(bg, fg) + 0.05f)
            assertTrue("$hour dark=$dark text=$color contrast=$contrast", contrast >= 4.5f)
          }
        }
      }
    }
  }
}
