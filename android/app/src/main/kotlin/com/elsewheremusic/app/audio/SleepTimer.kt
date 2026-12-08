package com.elsewheremusic.app.audio

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.ceil

data class SleepSetting(val minutes: Int, val endsAtMs: Long) {
  fun isDue(nowMs: Long): Boolean = nowMs >= endsAtMs

  fun minutesLeft(nowMs: Long): Int = ceil((endsAtMs - nowMs) / 60_000.0).toInt().coerceAtLeast(1)
}

/**
 * The sleep timer, held for the whole process. The UI sets it and shows it;
 * [ElsewherePlaybackService] enforces it, so it still fires after the app is swiped away.
 */
object SleepTimer {
  private val _setting = MutableStateFlow<SleepSetting?>(null)
  val setting: StateFlow<SleepSetting?> = _setting.asStateFlow()

  fun start(minutes: Int, nowMs: Long = System.currentTimeMillis()) {
    _setting.value = SleepSetting(minutes, nowMs + minutes * 60_000L)
  }

  fun cancel() {
    _setting.value = null
  }
}
