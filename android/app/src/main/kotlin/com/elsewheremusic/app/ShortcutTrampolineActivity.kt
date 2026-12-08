package com.elsewheremusic.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle

/**
 * Target of the static launcher shortcuts. Not exported, own empty task affinity, no UI.
 * The launcher starts shortcuts with CLEAR_TASK; that clears only this activity's own task,
 * so the running MainActivity (and its sleep timer) is brought forward, not destroyed.
 */
class ShortcutTrampolineActivity : Activity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    parseLauncherShortcut(intent?.dataString, intent?.getStringExtra(LauncherShortcut.EXTRA_KEY))
      ?.let(LauncherShortcutHandoff::post)
    startActivity(
      Intent(this, MainActivity::class.java).addFlags(
        Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP,
      ),
    )
    finish()
  }
}
