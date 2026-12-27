package com.elsewheremusic.app

import com.elsewheremusic.app.data.ThemePreference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemePreferenceTest {
  @Test fun manualThemesIgnoreSystemSetting() {
    assertTrue(ThemePreference.NIGHT.resolve(systemIsDark = false))
    assertFalse(ThemePreference.DAY.resolve(systemIsDark = true))
  }

  @Test fun followPhoneTracksSystemSetting() {
    assertTrue(ThemePreference.FOLLOW_PHONE.resolve(systemIsDark = true))
    assertFalse(ThemePreference.FOLLOW_PHONE.resolve(systemIsDark = false))
  }

  @Test fun storedValuesRoundTripAndLegacyBooleanMigrates() {
    ThemePreference.entries.forEach { preference ->
      assertEquals(preference, ThemePreference.fromStored(preference.storedValue))
    }
    assertEquals(ThemePreference.NIGHT, ThemePreference.fromStored(null, legacyDark = true))
    assertEquals(ThemePreference.DAY, ThemePreference.fromStored(null, legacyDark = false))
    assertEquals(ThemePreference.NIGHT, ThemePreference.fromStored("unknown", legacyDark = true))
  }
}
