package com.elsewheremusic.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class ElsewherePalette(
  val isDark: Boolean,
  val ink: Color,
  val leather: Color,
  val hide: Color,
  val bone: Color,
  val dust: Color,
  val lacquer: Color,
  val lacquerText: Color,
  val onLacquer: Color,
  val foil: Color,
  val foilLine: Color,
  val foilLineStrong: Color,
  val foilWash: Color,
  val ether: Color,
  val etherLine: Color,
  val rule: Color,
  val hourDawn: Color,
  val hourMidday: Color,
  val hourDusk: Color,
  val hourNight: Color,
  val skyMix: Float,
  val skyMixLow: Float,
  val passportPaper: Color,
  val passportPaperEdge: Color,
  val passportInk0: Color,
  val passportInk1: Color,
  val passportInk2: Color,
)

private val NightPalette = ElsewherePalette(
  isDark = true,
  ink = EwNightInk,
  leather = EwNightLeather,
  hide = EwNightHide,
  bone = EwNightBone,
  dust = EwNightDust,
  lacquer = EwLacquer,
  lacquerText = EwNightLacquerText,
  onLacquer = EwOnLacquer,
  foil = EwNightFoil,
  foilLine = EwNightFoilLine,
  foilLineStrong = EwNightFoilLineStrong,
  foilWash = EwNightFoilWash,
  ether = EwNightEther,
  etherLine = EwNightEtherLine,
  rule = EwNightRule,
  hourDawn = EwHourDawnDark,
  hourMidday = EwHourMiddayDark,
  hourDusk = EwHourDuskDark,
  hourNight = EwHourNightDark,
  skyMix = 0.30f,
  skyMixLow = 0.09f,
  passportPaper = EwPassportPaper,
  passportPaperEdge = EwPassportPaperEdge,
  passportInk0 = EwPassportInk0,
  passportInk1 = EwPassportInk1,
  passportInk2 = EwPassportInk2,
)

private val DayPalette = ElsewherePalette(
  isDark = false,
  ink = EwDayInk,
  leather = EwDayLeather,
  hide = EwDayHide,
  bone = EwDayBone,
  dust = EwDayDust,
  lacquer = EwLacquer,
  lacquerText = EwDayLacquerText,
  onLacquer = EwOnLacquer,
  foil = EwDayFoil,
  foilLine = EwDayFoilLine,
  foilLineStrong = EwDayFoilLineStrong,
  foilWash = EwDayFoilWash,
  ether = EwDayEther,
  etherLine = EwDayEtherLine,
  rule = EwDayRule,
  hourDawn = EwHourDawnLight,
  hourMidday = EwHourMiddayLight,
  hourDusk = EwHourDuskLight,
  hourNight = EwHourNightLight,
  skyMix = 0.20f,
  skyMixLow = 0.06f,
  passportPaper = EwPostcardDay,
  passportPaperEdge = EwPostcardEdgeDay,
  passportInk0 = EwPassportInk0,
  passportInk1 = EwPassportInk1,
  passportInk2 = EwPassportInk2,
)

val LocalElsewhereColors = staticCompositionLocalOf { NightPalette }

/** Unified 125deg lacquer-to-foil active outline shared with web --ew-glide-border. */
fun ElsewherePalette.glideBorderBrush(): Brush = Brush.linearGradient(
  colors = listOf(lacquer, foil),
  start = Offset.Zero,
  end = Offset(220f, 160f),
)

/** Unified subtle lacquer-to-foil translucent active fill shared with web --ew-glide-fill. */
fun ElsewherePalette.glideFillBrush(): Brush = Brush.linearGradient(
  colors = listOf(
    lacquer.copy(alpha = if (isDark) 0.14f else 0.10f),
    foil.copy(alpha = if (isDark) 0.12f else 0.09f),
  ),
  start = Offset.Zero,
  end = Offset(220f, 160f),
)

/** Horizontal bright two-stop solar-hour gradient driven strictly by station local hour. */
fun ElsewherePalette.solarSignalBrush(bucket: com.elsewheremusic.app.data.HourBucket?): Brush {
  val (start, end) = solarSignalStops(bucket, isDark)
  return Brush.horizontalGradient(listOf(start, end))
}

private val SquareShapes = Shapes(
  extraSmall = RoundedCornerShape(0.dp),
  small = RoundedCornerShape(0.dp),
  medium = RoundedCornerShape(0.dp),
  large = RoundedCornerShape(0.dp),
  extraLarge = RoundedCornerShape(0.dp),
)

private val ElsewhereDarkColorScheme = darkColorScheme(
  primary = EwLacquer,
  onPrimary = EwOnLacquer,
  secondary = EwNightFoil,
  onSecondary = EwNightInk,
  tertiary = EwNightEther,
  onTertiary = EwNightInk,
  background = EwNightInk,
  onBackground = EwNightBone,
  surface = EwNightLeather,
  onSurface = EwNightBone,
  surfaceVariant = EwNightHide,
  onSurfaceVariant = EwNightDust,
  outline = EwNightFoilLine,
  outlineVariant = EwNightRule,
)

private val ElsewhereLightColorScheme = lightColorScheme(
  primary = EwLacquer,
  onPrimary = EwOnLacquer,
  secondary = EwDayFoil,
  onSecondary = EwDayInk,
  tertiary = EwDayEther,
  onTertiary = EwDayInk,
  background = EwDayInk,
  onBackground = EwDayBone,
  surface = EwDayLeather,
  onSurface = EwDayBone,
  surfaceVariant = EwDayHide,
  onSurfaceVariant = EwDayDust,
  outline = EwDayFoilLine,
  outlineVariant = EwDayRule,
)

@Composable
fun ElsewhereTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val palette = if (darkTheme) NightPalette else DayPalette
  val colorScheme = if (darkTheme) ElsewhereDarkColorScheme else ElsewhereLightColorScheme

  CompositionLocalProvider(LocalElsewhereColors provides palette) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = Typography,
      shapes = SquareShapes,
      content = content,
    )
  }
}
