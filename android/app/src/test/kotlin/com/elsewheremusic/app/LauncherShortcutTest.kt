package com.elsewheremusic.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherShortcutTest {
  @Test
  fun parsesShortcutUrisAndLeavesWebLinksAlone() {
    assertEquals(LauncherShortcut.SURPRISE, parseLauncherShortcut("elsewhere://shortcut/surprise", null))
    assertEquals(LauncherShortcut.LAST, parseLauncherShortcut("elsewhere://shortcut/last?from=icon", null))
    assertEquals(LauncherShortcut.PASSPORT, parseLauncherShortcut("elsewhere://shortcut/passport/", null))
    assertNull(parseLauncherShortcut("https://elsewheremusic.com/t/9605d563-88de-403e-970f-1a904f878abc", null))
    assertNull(parseLauncherShortcut("https://elsewheremusic.com/artist/nina-simone/", null))
    assertNull(parseLauncherShortcut("https://elsewheremusic.com/genre/jazz", null))
    assertNull(parseLauncherShortcut("elsewhere://shortcut/nope", null))
    assertNull(parseLauncherShortcut(null, null))
    assertNull(parseLauncherShortcut("  ", " "))
  }

  @Test
  fun extraFillsInOnlyWhenTheIntentHasNoData() {
    assertEquals(LauncherShortcut.LAST, parseLauncherShortcut(null, "last"))
    assertEquals(LauncherShortcut.SURPRISE, parseLauncherShortcut("", "surprise"))
    assertNull(parseLauncherShortcut("https://elsewheremusic.com/t/9605d563", "surprise"))
    assertNull(parseLauncherShortcut("https://elsewheremusic.com/artist/nina", "passport"))
  }

  @Test
  fun handoffDeliversAShortcutExactlyOnce() {
    LauncherShortcutHandoff.take()
    assertNull(LauncherShortcutHandoff.take())
    LauncherShortcutHandoff.post(LauncherShortcut.SURPRISE)
    LauncherShortcutHandoff.post(LauncherShortcut.LAST)
    assertEquals(LauncherShortcut.LAST, LauncherShortcutHandoff.take())
    assertNull(LauncherShortcutHandoff.take())
  }

  @Test
  fun webLinksRunOnlyOnAGenuinelyNewIntent() {
    assertTrue(shouldHandleWebDeepLink(restoredInstance = false, launchedFromHistory = false))
    assertFalse(shouldHandleWebDeepLink(restoredInstance = true, launchedFromHistory = false))
    assertFalse(shouldHandleWebDeepLink(restoredInstance = false, launchedFromHistory = true))
  }
}
