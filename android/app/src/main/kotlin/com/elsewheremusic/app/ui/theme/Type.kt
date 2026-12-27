package com.elsewheremusic.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.elsewheremusic.app.R

val NewsreaderFamily = FontFamily(
  Font(R.font.newsreader_regular, FontWeight.Normal, FontStyle.Normal),
  Font(R.font.newsreader_italic, FontWeight.Normal, FontStyle.Italic),
)

val SchibstedGroteskFamily = FontFamily(
  Font(R.font.schibsted_grotesk_regular, FontWeight.Normal, FontStyle.Normal),
  Font(R.font.schibsted_grotesk_regular, FontWeight.Medium, FontStyle.Normal),
  Font(R.font.schibsted_grotesk_regular, FontWeight.SemiBold, FontStyle.Normal),
)

val AzeretMonoFamily = FontFamily(
  Font(R.font.azeret_mono_regular, FontWeight.Normal, FontStyle.Normal),
  Font(R.font.azeret_mono_regular, FontWeight.Medium, FontStyle.Normal),
)

val Typography = Typography(
  displaySmall = TextStyle(
    fontFamily = NewsreaderFamily,
    fontStyle = FontStyle.Italic,
    fontWeight = FontWeight.Normal,
    fontSize = 36.sp,
    lineHeight = 38.sp,
    letterSpacing = (-0.8).sp,
  ),
  headlineMedium = TextStyle(
    fontFamily = NewsreaderFamily,
    fontStyle = FontStyle.Italic,
    fontWeight = FontWeight.Normal,
    fontSize = 28.sp,
    lineHeight = 32.sp,
    letterSpacing = (-0.4).sp,
  ),
  headlineSmall = TextStyle(
    fontFamily = NewsreaderFamily,
    fontStyle = FontStyle.Italic,
    fontWeight = FontWeight.Normal,
    fontSize = 22.sp,
    lineHeight = 26.sp,
  ),
  titleMedium = TextStyle(
    fontFamily = SchibstedGroteskFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 16.sp,
    lineHeight = 22.sp,
  ),
  titleSmall = TextStyle(
    fontFamily = SchibstedGroteskFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 15.sp,
    lineHeight = 20.sp,
  ),
  bodyLarge = TextStyle(
    fontFamily = SchibstedGroteskFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 15.sp,
    lineHeight = 22.sp,
  ),
  bodyMedium = TextStyle(
    fontFamily = SchibstedGroteskFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 14.sp,
    lineHeight = 20.sp,
  ),
  bodySmall = TextStyle(
    fontFamily = SchibstedGroteskFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 12.sp,
    lineHeight = 16.sp,
  ),
  labelLarge = TextStyle(
    fontFamily = AzeretMonoFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 11.sp,
    lineHeight = 14.sp,
    letterSpacing = 1.4.sp,
  ),
  labelMedium = TextStyle(
    fontFamily = AzeretMonoFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 10.sp,
    lineHeight = 14.sp,
    letterSpacing = 1.4.sp,
  ),
  labelSmall = TextStyle(
    fontFamily = AzeretMonoFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 10.sp,
    lineHeight = 12.sp,
    letterSpacing = 1.6.sp,
  ),
)
