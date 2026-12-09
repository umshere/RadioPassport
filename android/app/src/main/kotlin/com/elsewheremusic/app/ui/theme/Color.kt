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

// Three washes in spatial order. The Day endpoints keep the lightness of the paper.
internal data class AuroraPalette(val left: Color, val right: Color, val lower: Color)

internal fun auroraPalette(bucket: HourBucket, dark: Boolean): AuroraPalette = when (bucket) {
  HourBucket.DAWN -> if (dark) AuroraPalette(Color(0xFFA06C80), Color(0xFFAA8152), Color(0xFF867399))
    else AuroraPalette(Color(0xFFFFD9DF), Color(0xFFFAE5C0), Color(0xFFEEE0FC))
  HourBucket.MIDDAY -> if (dark) AuroraPalette(Color(0xFFA58250), Color(0xFF60938C), Color(0xFF758D9C))
    else AuroraPalette(Color(0xFFFFE5B5), Color(0xFFCEEFE5), Color(0xFFD6EBFA))
  HourBucket.DUSK -> if (dark) AuroraPalette(Color(0xFF9D5C83), Color(0xFFAB7452), Color(0xFF656894))
    else AuroraPalette(Color(0xFFFAD8E9), Color(0xFFFFE1CC), Color(0xFFE4DFFF))
  HourBucket.NIGHT -> if (dark) AuroraPalette(Color(0xFF535C89), Color(0xFF477E7D), Color(0xFF79658D))
    else AuroraPalette(Color(0xFFDAE1FF), Color(0xFFD0EBE7), Color(0xFFEDDEF6))
}
