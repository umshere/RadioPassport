package com.elsewheremusic.app.audio

/**
 * In-process bridge allowing the background [ElsewherePlaybackService] to delegate
 * lock-screen, earbud, and Android Auto Next/Previous commands to the active
 * ViewModel when the UI is alive.
 */
object PlaybackHopBridge {
  @Volatile
  var onQueueReplaced: (() -> Unit)? = null

  @Volatile
  var onHopRequest: ((Int) -> Unit)? = null
}
