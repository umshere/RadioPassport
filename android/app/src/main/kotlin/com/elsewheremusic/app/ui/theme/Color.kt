package com.elsewheremusic.app.ui.theme

import androidx.compose.ui.graphics.Color
import com.elsewheremusic.app.data.HourBucket

// Elsewhere Night palette (:root in 01-tokens-base.css)
val EwNightInk = Color(0xFF0C0B09)
val EwNightLeather = Color(0xFF1A1410)
val EwNightHide = Color(0xFF241C16)
val EwNightBone = Color(0xFFE8DFD0)
val EwNightDust = Color(0xFF9A8F80)
val EwLacquer = Color(0xFFC73A3A)
val EwNightLacquerText = Color(0xFFE5615C)
val EwOnLacquer = Color(0xFFFBF6EC)
val EwNightFoil = Color(0xFFC6A56A)
val EwNightFoilLine = Color(0x73C6A56A)
val EwNightFoilLineStrong = Color(0x8CC6A56A)
val EwNightFoilWash = Color(0x0FC6A56A)
val EwNightEther = Color(0xFF7EB8B4)
val EwNightEtherLine = Color(0x8C7AA8A8)
val EwNightRule = Color(0x1AE8DFD0)

// Elsewhere Day palette (:root[data-atmosphere="day"] in 01-tokens-base.css)
val EwDayInk = Color(0xFFF2EBE1)
val EwDayLeather = Color(0xFFE8DFD2)
val EwDayHide = Color(0xFFDDD4C6)
val EwDayBone = Color(0xFF1A1612)
val EwDayDust = Color(0xFF6F675C)
val EwDayLacquerText = Color(0xFFB5302F)
val EwDayFoil = Color(0xFF8A6E3A)
val EwDayFoilLine = Color(0x738A6E3A)
val EwDayFoilLineStrong = Color(0x8C8A6E3A)
val EwDayFoilWash = Color(0x148A6E3A)
val EwDayEther = Color(0xFF3F7A76)
val EwDayEtherLine = Color(0x8C3F7A76)
val EwDayRule = Color(0x1F1A1612)

// Hour tints
val EwHourDawnDark = Color(0xFFE3B76B)
val EwHourMiddayDark = Color(0xFFEFE3CE)
val EwHourDuskDark = Color(0xFFE07840)
val EwHourNightDark = Color(0xFFA79BEC)

val EwHourDawnLight = Color(0xFF8A5A12)
val EwHourMiddayLight = Color(0xFF5F5030)
val EwHourDuskLight = Color(0xFFA8461A)
val EwHourNightLight = Color(0xFF4B3FA0)

// Passport paper & stamp inks
val EwPassportPaper = Color(0xFFE6D8B9)
val EwPassportPaperEdge = Color(0xFFC0AB82)
val EwPassportInk0 = Color(0xFF294959)
val EwPassportInk1 = Color(0xFF375345)
val EwPassportInk2 = Color(0xFF783F38)

// Text on passport paper. Night hour tokens are for the dark room and fall under 4.5:1 here.
val EwPaperMute = Color(0xFF5E5446)
val EwPaperHourDawn = Color(0xFF7A4E0E)
val EwPaperHourMidday = Color(0xFF6B5A3A)
val EwPaperHourDusk = Color(0xFF8E3B16)
val EwPaperHourNight = Color(0xFF4F42A8)
val EwPostcardDay = Color(0xFFFBF6EC)
val EwPostcardEdgeDay = Color(0xFFD8C7A4)

// Bright two-stop solar-hour signal gradients (shared with web 01-tokens-base.css)
val EwSignalDawnStart = Color(0xFFFF5CA8)
val EwSignalDawnEnd = Color(0xFFFFBD59)
val EwSignalMiddayStart = Color(0xFF38E4C6)
val EwSignalMiddayEnd = Color(0xFFFFE58F)
val EwSignalDuskStart = Color(0xFFFF5E62)
val EwSignalDuskEnd = Color(0xFFB46CFF)
val EwSignalNightStart = Color(0xFF68E0CF)
val EwSignalNightEnd = Color(0xFF9D8CFF)

val EwSignalDawnDayStart = Color(0xFFC81D77)
val EwSignalDawnDayEnd = Color(0xFFD97706)
val EwSignalMiddayDayStart = Color(0xFF0E8A74)
val EwSignalMiddayDayEnd = Color(0xFF1D63B8)
val EwSignalDuskDayStart = Color(0xFFD9481E)
val EwSignalDuskDayEnd = Color(0xFF7C3AED)
val EwSignalNightDayStart = Color(0xFF0F766E)
val EwSignalNightDayEnd = Color(0xFF5B3FD1)

fun solarSignalStops(bucket: HourBucket?, isDark: Boolean): Pair<Color, Color> = when (bucket) {
  HourBucket.DAWN -> if (isDark) EwSignalDawnStart to EwSignalDawnEnd else EwSignalDawnDayStart to EwSignalDawnDayEnd
  HourBucket.MIDDAY -> if (isDark) EwSignalMiddayStart to EwSignalMiddayEnd else EwSignalMiddayDayStart to EwSignalMiddayDayEnd
  HourBucket.DUSK -> if (isDark) EwSignalDuskStart to EwSignalDuskEnd else EwSignalDuskDayStart to EwSignalDuskDayEnd
  HourBucket.NIGHT -> if (isDark) EwSignalNightStart to EwSignalNightEnd else EwSignalNightDayStart to EwSignalNightDayEnd
  null -> EwLacquer to (if (isDark) EwNightFoil else EwDayFoil)
}

// Spatial order: left, right, lower, upper-right accent.
internal data class AuroraPalette(val left: Color, val right: Color, val lower: Color, val accent: Color)

internal fun auroraPalette(bucket: HourBucket, dark: Boolean): AuroraPalette = when (bucket) {
  HourBucket.DAWN -> if (dark) AuroraPalette(Color(0xFFAB0764), Color(0xFF953F00), Color(0xFF710DDF), Color(0xFF9B0867))
    else AuroraPalette(Color(0xFFFFDBE4), Color(0xFFFFE855), Color(0xFFE8DCFF), Color(0xFFFFE2A7))
  HourBucket.MIDDAY -> if (dark) AuroraPalette(Color(0xFF774300), Color(0xFF006257), Color(0xFF004E98), Color(0xFF075364))
    else AuroraPalette(Color(0xFFFFEA4C), Color(0xFF8BFFDF), Color(0xFFBDEAFF), Color(0xFFB6FBFF))
  HourBucket.DUSK -> if (dark) AuroraPalette(Color(0xFFA10697), Color(0xFFA63200), Color(0xFF402ACD), Color(0xFF9B135D))
    else AuroraPalette(Color(0xFFFFDAF5), Color(0xFFFFE0A4), Color(0xFFDADFFF), Color(0xFFFFDECF))
  HourBucket.NIGHT -> if (dark) AuroraPalette(Color(0xFF4629DB), Color(0xFF00625F), Color(0xFF8117C0), Color(0xFF0F4B9D))
    else AuroraPalette(Color(0xFFD5E1FF), Color(0xFF93FCE3), Color(0xFFECDEFF), Color(0xFFA3F6FF))
}
