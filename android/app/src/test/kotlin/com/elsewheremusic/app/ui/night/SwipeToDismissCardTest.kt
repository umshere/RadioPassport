package com.elsewheremusic.app.ui.night

import com.elsewheremusic.app.data.HourBucket
import com.elsewheremusic.app.data.IncomingRoomInvite
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.ui.HallUiState
import com.elsewheremusic.app.ui.dismissStalePromptsOnTune
import com.elsewheremusic.app.ui.night.desk.paperPlaneHandoffDelayMs
import com.elsewheremusic.app.ui.theme.EwDayFoil
import com.elsewheremusic.app.ui.theme.EwLacquer
import com.elsewheremusic.app.ui.theme.EwNightFoil
import com.elsewheremusic.app.ui.theme.EwSignalDawnDayStart
import com.elsewheremusic.app.ui.theme.EwSignalDawnStart
import com.elsewheremusic.app.ui.theme.EwSignalDuskStart
import com.elsewheremusic.app.ui.theme.EwSignalMiddayStart
import com.elsewheremusic.app.ui.theme.EwSignalNightStart
import com.elsewheremusic.app.ui.theme.solarSignalStops
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SwipeToDismissCardTest {

  @Test
  fun `distance threshold clamps cleanly between 56dp and 96dp`() {
    // Narrow 200dp card at 1x density -> min threshold 56dp
    assertFalse(shouldDismissHorizontalSwipe(dxPx = 50f, widthPx = 200f, velocityPxPerSec = 0f, density = 1f))
    assertTrue(shouldDismissHorizontalSwipe(dxPx = 56f, widthPx = 200f, velocityPxPerSec = 0f, density = 1f))
    assertTrue(shouldDismissHorizontalSwipe(dxPx = -56f, widthPx = 200f, velocityPxPerSec = 0f, density = 1f))

    // Wide 500dp card at 2x density -> 28% = 140dp clamped to 96dp (192px)
    assertFalse(shouldDismissHorizontalSwipe(dxPx = 180f, widthPx = 1000f, velocityPxPerSec = 0f, density = 2f))
    assertTrue(shouldDismissHorizontalSwipe(dxPx = 192f, widthPx = 1000f, velocityPxPerSec = 0f, density = 2f))
  }

  @Test
  fun `quick flick dismisses after 24dp and 420dp per second`() {
    assertFalse(shouldDismissHorizontalSwipe(dxPx = 20f, widthPx = 360f, velocityPxPerSec = 600f, density = 1f))
    assertFalse(shouldDismissHorizontalSwipe(dxPx = 30f, widthPx = 360f, velocityPxPerSec = 350f, density = 1f))
    assertTrue(shouldDismissHorizontalSwipe(dxPx = 24f, widthPx = 360f, velocityPxPerSec = 420f, density = 1f))
    assertTrue(shouldDismissHorizontalSwipe(dxPx = -28f, widthPx = 360f, velocityPxPerSec = -500f, density = 1f))
  }

  @Test
  fun `swipe alpha fades linearly down to 0_28 floor`() {
    assertEquals(1f, swipeDismissAlpha(0f, 1f), 0.001f)
    assertEquals(0.5f, swipeDismissAlpha(120f, 1f), 0.001f)
    assertEquals(0.28f, swipeDismissAlpha(400f, 1f), 0.001f)
    assertEquals(0.28f, swipeDismissAlpha(-400f, 2f), 0.001f)
  }

  @Test
  fun `dismissStalePromptsOnTune clears incoming ticket room and tour step`() {
    val sample = Station(uuid = "s1", name = "NHK", url = "https://stream.example.com/1", country = "Japan")
    val state = HallUiState(
      incomingTicket = sample,
      incomingRoom = IncomingRoomInvite(code = "abc-123", station = sample, listeners = 2),
      tourStep = 1,
      hasSeenTour = false,
    )
    val cleared = dismissStalePromptsOnTune(state)
    assertNull(cleared.incomingTicket)
    assertNull(cleared.incomingRoom)
    assertNull(cleared.tourStep)
    assertTrue(cleared.hasSeenTour)
  }

  @Test
  fun `solarSignalStops returns bright two-stop gradients and neutral fallback`() {
    assertEquals(EwSignalDawnStart, solarSignalStops(HourBucket.DAWN, isDark = true).first)
    assertEquals(EwSignalMiddayStart, solarSignalStops(HourBucket.MIDDAY, isDark = true).first)
    assertEquals(EwSignalDuskStart, solarSignalStops(HourBucket.DUSK, isDark = true).first)
    assertEquals(EwSignalNightStart, solarSignalStops(HourBucket.NIGHT, isDark = true).first)
    assertEquals(EwSignalDawnDayStart, solarSignalStops(HourBucket.DAWN, isDark = false).first)
    assertEquals(EwLacquer to EwNightFoil, solarSignalStops(null, isDark = true))
    assertEquals(EwLacquer to EwDayFoil, solarSignalStops(null, isDark = false))
  }

  @Test
  fun `paperPlaneHandoffDelayMs waits 360ms normally and 0ms under reduced motion`() {
    assertEquals(360L, paperPlaneHandoffDelayMs(reducedMotion = false))
    assertEquals(0L, paperPlaneHandoffDelayMs(reducedMotion = true))
  }
}
