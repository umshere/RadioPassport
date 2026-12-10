package com.elsewheremusic.app.data

enum class ThemePreference(val storedValue: String) {
  NIGHT("night"),
  DAY("day"),
  FOLLOW_PHONE("follow_phone");

  fun resolve(systemIsDark: Boolean): Boolean = when (this) {
    NIGHT -> true
    DAY -> false
    FOLLOW_PHONE -> systemIsDark
  }

  companion object {
    fun fromStored(value: String?, legacyDark: Boolean = true): ThemePreference = when (value) {
      NIGHT.storedValue -> NIGHT
      DAY.storedValue -> DAY
      FOLLOW_PHONE.storedValue -> FOLLOW_PHONE
      else -> if (legacyDark) NIGHT else DAY
    }
  }
}
