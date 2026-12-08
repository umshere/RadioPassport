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
 * Hands a shortcut from [ShortcutTrampolineActivity] to MainActivity inside this process.
 * Nothing travels in an intent, so another app cannot forge a shortcut action.
 */
object LauncherShortcutHandoff {
  private val pending = java.util.concurrent.atomic.AtomicReference<LauncherShortcut?>(null)

  fun post(shortcut: LauncherShortcut) = pending.set(shortcut)

  /** Returns the waiting shortcut once; later calls get null. */
  fun take(): LauncherShortcut? = pending.getAndSet(null)
}

/**
 * Web links run only on a genuinely new intent. Recreation (rotation, process restore) and a relaunch
 * from Recents replay the old intent; replaying it would start audio again.
 */
fun shouldHandleWebDeepLink(restoredInstance: Boolean, launchedFromHistory: Boolean): Boolean =
  !restoredInstance && !launchedFromHistory

private fun parseShortcutData(dataString: String): LauncherShortcut? {
  val path = dataString.substringBefore('?').substringBefore('#').trim()
  if (!path.startsWith(SHORTCUT_DATA_PREFIX)) return null
  val wire = path.removePrefix(SHORTCUT_DATA_PREFIX).trimEnd('/').substringBefore('/').trim()
  return LauncherShortcut.parse(wire)
}
