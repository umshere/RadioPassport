package com.elsewheremusic.app.audio

import java.util.concurrent.Executor

/** Loads the persisted catalog (or fetches it once) away from browse callbacks. */
internal class AutoCatalogLoader<T>(
  private val executor: Executor,
  private val hasItems: (T) -> Boolean,
  private val readCache: () -> T?,
  private val fetch: () -> Result<T>,
  private val writeCache: (T) -> Unit,
) {
  private val lock = Any()
  private var inFlight = false

  fun requestIfNeeded(onComplete: (Result<T?>) -> Unit) {
    synchronized(lock) {
      if (inFlight) return
      inFlight = true
    }

    executor.execute {
      val result = runCatching {
        val cached = readCache()
        if (cached != null && hasItems(cached)) cached
        else fetch().getOrThrow().also { fetched ->
          if (hasItems(fetched)) writeCache(fetched)
        }
      }
      synchronized(lock) { inFlight = false }
      onComplete(result)
    }
  }
}
