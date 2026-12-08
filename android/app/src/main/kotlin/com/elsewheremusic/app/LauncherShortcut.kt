package com.elsewheremusic.app

/** Long-press actions on the launcher icon. */
enum class LauncherShortcut(val wire: String) {
  SURPRISE("surprise"),
  LAST("last"),
  PASSPORT("passport"),
  ;

  companion object {
    const val EXTRA_KEY = "com.elsewheremusic.app.launcher_shortcut"

    fun parse(wire: String?): LauncherShortcut? {
      if (wire.isNullOrBlank()) return null
      return entries.firstOrNull { it.wire == wire }
    }
  }
}

private const val SHORTCUT_DATA_PREFIX = "elsewhere://shortcut/"

/** A shortcut data URI, or the extra when the intent has no data. Web links are not shortcuts. */
fun parseLauncherShortcut(dataString: String?, extra: String?): LauncherShortcut? {
  if (!dataString.isNullOrBlank()) return parseShortcutData(dataString)
  return LauncherShortcut.parse(extra)
}

/**
 * Cold start and onNewIntent pass restoredInstance = false.
 * Recreation replays the same intent; that replay must not run the shortcut again.
 */
fun launcherShortcutToRun(
  dataString: String?,
  extra: String?,
  restoredInstance: Boolean,
): LauncherShortcut? {
  if (restoredInstance) return null
  return parseLauncherShortcut(dataString, extra)
}

private fun parseShortcutData(dataString: String): LauncherShortcut? {
  val path = dataString.substringBefore('?').substringBefore('#').trim()
  if (!path.startsWith(SHORTCUT_DATA_PREFIX)) return null
  val wire = path.removePrefix(SHORTCUT_DATA_PREFIX).trimEnd('/').substringBefore('/').trim()
  return LauncherShortcut.parse(wire)
}
