package com.elsewheremusic.app.audio

import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoCatalogLoaderTest {
  @Test
  fun populatedCacheSkipsFetch() {
    val executor = Executors.newSingleThreadExecutor()
    try {
      val fetches = AtomicInteger()
      val completed = CountDownLatch(1)
      val loader = AutoCatalogLoader(
        executor = executor,
        hasItems = String::isNotEmpty,
        readCache = { "cached" },
        fetch = { fetches.incrementAndGet(); Result.success("network") },
        writeCache = {},
      )

      loader.requestIfNeeded { assertEquals("cached", it.getOrThrow()); completed.countDown() }

      assertTrue(completed.await(2, TimeUnit.SECONDS))
      assertEquals(0, fetches.get())
    } finally {
      executor.shutdownNow()
    }
  }

  @Test
  fun concurrentEmptyCacheRequestsStartOneFetchAndSaveSuccess() {
    val executor = Executors.newFixedThreadPool(8)
    try {
      val fetches = AtomicInteger()
      val saved = AtomicInteger()
      val started = CountDownLatch(1)
      val releaseFetch = CountDownLatch(1)
      val requested = CountDownLatch(20)
      val completed = CountDownLatch(1)
      val loader = AutoCatalogLoader(
        executor = executor,
        hasItems = String::isNotEmpty,
        readCache = { null },
        fetch = {
          fetches.incrementAndGet()
          started.countDown()
          releaseFetch.await()
          Result.success("fresh")
        },
        writeCache = { saved.incrementAndGet() },
      )

      repeat(20) {
        executor.execute {
          try {
            loader.requestIfNeeded { completed.countDown() }
          } finally {
            requested.countDown()
          }
        }
      }
      assertTrue(started.await(2, TimeUnit.SECONDS))
      assertTrue(requested.await(2, TimeUnit.SECONDS))
      releaseFetch.countDown()
      assertTrue(completed.await(2, TimeUnit.SECONDS))
      assertEquals(1, fetches.get())
      assertEquals(1, saved.get())
    } finally {
      executor.shutdownNow()
    }
  }

  @Test
  fun failedFetchDoesNotSaveAndAllowsRetry() {
    val executor = Executors.newSingleThreadExecutor()
    try {
      val fetches = AtomicInteger()
      val saves = AtomicInteger()
      val firstDone = CountDownLatch(1)
      val retryDone = CountDownLatch(1)
      val loader = AutoCatalogLoader(
        executor = executor,
        hasItems = String::isNotEmpty,
        readCache = { null },
        fetch = {
          if (fetches.incrementAndGet() == 1) Result.failure(IllegalStateException("offline"))
          else Result.success("fresh")
        },
        writeCache = { saves.incrementAndGet() },
      )

      loader.requestIfNeeded { assertTrue(it.isFailure); firstDone.countDown() }
      assertTrue(firstDone.await(2, TimeUnit.SECONDS))
      loader.requestIfNeeded { assertEquals("fresh", it.getOrThrow()); retryDone.countDown() }

      assertTrue(retryDone.await(2, TimeUnit.SECONDS))
      assertEquals(2, fetches.get())
      assertEquals(1, saves.get())
    } finally {
      executor.shutdownNow()
    }
  }
}
