package com.elsewheremusic.app.ui.night.desk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeeperNotesTest {

  @Test
  fun formatKeeperNoteSummaryHandlesLoadingFactEmptyAndBlankCity() {
    assertEquals(
      "Reading up on Tokyo\u2026",
      formatKeeperNoteSummary(fact = "ignored", isLoading = true, city = "Tokyo"),
    )
    assertEquals(
      "Reading up on this place\u2026",
      formatKeeperNoteSummary(fact = null, isLoading = true, city = "  "),
    )
    assertEquals(
      "Late-night jazz bars line the alleys behind Shibuya.",
      formatKeeperNoteSummary(
        fact = "  Late-night jazz bars line the alleys behind Shibuya.  ",
        isLoading = false,
        city = "Tokyo",
      ),
    )
    assertEquals(
      "Ask about Lisbon, the music on air, or where to land next.",
      formatKeeperNoteSummary(fact = "  ", isLoading = false, city = "Lisbon"),
    )
    assertEquals(
      "Ask about this place, the music on air, or where to land next.",
      formatKeeperNoteSummary(fact = null, isLoading = false, city = ""),
    )
  }

  @Test
  fun shouldAutoDismissKeeperSheetOnlyWhenBothOpen() {
    assertTrue(shouldAutoDismissKeeperSheet(ticketOpen = true, isSheetOpen = true))
    assertFalse(shouldAutoDismissKeeperSheet(ticketOpen = true, isSheetOpen = false))
    assertFalse(shouldAutoDismissKeeperSheet(ticketOpen = false, isSheetOpen = true))
    assertFalse(shouldAutoDismissKeeperSheet(ticketOpen = false, isSheetOpen = false))
  }
}
