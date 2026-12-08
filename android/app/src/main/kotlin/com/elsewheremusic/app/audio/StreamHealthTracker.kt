package com.elsewheremusic.app.audio

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class StreamHealthRecord(
  val uuid: String,
  val failures: Int = 0,
  val successes: Int = 0,
  val lastConnectMs: Long? = null,
  val lastFailedAtMs: Long? = null,
)

/**
 * Lightweight, thread-safe in-memory tracker for per-station stream health during the session.
 */
class StreamHealthTracker(
  private val clock: () -> Long = { System.currentTimeMillis() },
) {
  private val lock = Any()
  private val records = mutableMapOf<String, StreamHealthRecord>()
  private val attemptStartedAtMs = mutableMapOf<String, Long>()
  private val _failedIds = MutableStateFlow<Set<String>>(emptySet())

  /** Reactive set of station UUIDs whose most recent attempt failed and have not gone live since. */
  val failedIds: StateFlow<Set<String>> = _failedIds.asStateFlow()

  fun recordAttemptStart(uuid: String) {
    if (uuid.isBlank()) return
    synchronized(lock) {
      attemptStartedAtMs[uuid] = clock()
    }
  }

  fun recordLive(uuid: String): Long? {
    if (uuid.isBlank()) return null
    synchronized(lock) {
      val now = clock()
      val startedAt = attemptStartedAtMs.remove(uuid)
      val connectMs = startedAt?.let { (now - it).coerceAtLeast(0L) }
      val previous = records[uuid] ?: StreamHealthRecord(uuid = uuid)
      records[uuid] = previous.copy(
        successes = previous.successes + 1,
        lastConnectMs = connectMs ?: previous.lastConnectMs,
      )
      _failedIds.update { it - uuid }
      return connectMs
    }
  }

  fun recordFailure(uuid: String) {
    if (uuid.isBlank()) return
    synchronized(lock) {
      val now = clock()
      attemptStartedAtMs.remove(uuid)
      val previous = records[uuid] ?: StreamHealthRecord(uuid = uuid)
      records[uuid] = previous.copy(
        failures = previous.failures + 1,
        lastFailedAtMs = now,
      )
      _failedIds.update { it + uuid }
    }
  }

  fun isFailed(uuid: String): Boolean {
    if (uuid.isBlank()) return false
    return uuid in _failedIds.value
  }

  fun recordFor(uuid: String): StreamHealthRecord? {
    if (uuid.isBlank()) return null
    return synchronized(lock) {
      records[uuid]
    }
  }

  fun clearFailure(uuid: String) {
    if (uuid.isBlank()) return
    synchronized(lock) {
      _failedIds.update { it - uuid }
    }
  }
}
