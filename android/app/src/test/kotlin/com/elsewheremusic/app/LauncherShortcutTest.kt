package com.elsewheremusic.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
  fun recreationDoesNotRunTheSameShortcutAgain() {
    assertEquals(
      LauncherShortcut.PASSPORT,
      launcherShortcutToRun("elsewhere://shortcut/passport", null, restoredInstance = false),
    )
    assertNull(launcherShortcutToRun("elsewhere://shortcut/passport", "passport", restoredInstance = true))
    assertNull(launcherShortcutToRun(null, "last", restoredInstance = true))
    assertEquals(LauncherShortcut.SURPRISE, launcherShortcutToRun(null, "surprise", restoredInstance = false))
  }
}
