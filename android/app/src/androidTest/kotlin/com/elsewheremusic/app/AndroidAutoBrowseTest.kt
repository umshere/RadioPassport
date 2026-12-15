package com.elsewheremusic.app

import android.content.ComponentName
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.media3.common.MediaItem
import androidx.media3.session.MediaBrowser
import androidx.media3.session.SessionToken
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.elsewheremusic.app.audio.ElsewherePlaybackService
import java.util.concurrent.Callable
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Walks the Android Auto browse tree the way a car host does: connect to the
 * MediaLibraryService as an external controller, list root, folders and
 * stations, then ask for one station to play.
 */
@RunWith(AndroidJUnit4::class)
class AndroidAutoBrowseTest {
  private val main = Handler(Looper.getMainLooper())
  private fun <T> onMain(block: () -> T): T {
    val task = FutureTask(Callable { block() })
    main.post(task)
    return task.get(20, TimeUnit.SECONDS)
  }

  @Test
  fun browseTreeWalksLikeACarHost() {
    val ctx = InstrumentationRegistry.getInstrumentation().targetContext
    val token = SessionToken(ctx, ComponentName(ctx, ElsewherePlaybackService::class.java))
    val browser = onMain { MediaBrowser.Builder(ctx, token).buildAsync() }.get(20, TimeUnit.SECONDS)
    try {
      val root = onMain { browser.getLibraryRoot(null) }.get(20, TimeUnit.SECONDS).value!!
      Log.i(TAG, "root id=${root.mediaId} title=${root.mediaMetadata.title}")
      // A fresh install starts with an empty catalog; the service fetches it and the host re-queries.
      val deadline = System.currentTimeMillis() + 25_000
      var liveNow = children(browser, "elsewhere:live-now")
      while (liveNow.isEmpty() && System.currentTimeMillis() < deadline) {
        Thread.sleep(1000)
        liveNow = children(browser, "elsewhere:live-now")
      }
      Log.i(TAG, "live-now after wait: ${liveNow.size}")
      assertTrue("Live now stayed empty on a fresh install", liveNow.isNotEmpty())
      val folders = children(browser, root.mediaId)
      folders.forEach { Log.i(TAG, "folder ${it.mediaId} '${it.mediaMetadata.title}' browsable=${it.mediaMetadata.isBrowsable}") }
      assertEquals(3, folders.size)

      var firstStation: MediaItem? = null
      folders.forEach { folder ->
        val items = children(browser, folder.mediaId)
        Log.i(TAG, "folder '${folder.mediaMetadata.title}' -> ${items.size} items")
        items.take(3).forEach { Log.i(TAG, "   ${it.mediaId} '${it.mediaMetadata.title}' playable=${it.mediaMetadata.isPlayable}") }
        if (firstStation == null) firstStation = deepStation(browser, items)
      }
      val station = firstStation
      assertTrue("no playable station found anywhere in the tree", station != null)
      Log.i(TAG, "playing ${station!!.mediaId} '${station.mediaMetadata.title}'")
      onMain {
        browser.setMediaItem(station)
        browser.prepare()
        browser.play()
      }
      for (wait in listOf(2000L, 6000L)) {
        Thread.sleep(wait)
        val state = onMain {
          "state=${browser.playbackState} (1 idle,2 buffering,3 ready,4 ended) isPlaying=${browser.isPlaying} " +
            "error=${browser.playerError?.errorCodeName} current=${browser.currentMediaItem?.mediaId}"
        }
        Log.i(TAG, "after play: $state")
      }
      assertTrue("station did not start playing", onMain { browser.isPlaying && browser.playerError == null })
    } finally {
      onMain { browser.release() }
    }
  }

  /** What a car or assistant sends for "play Malayalam": words, no station id. */
  @Test
  fun spokenRequestPlaysAMatchingStation() {
    val ctx = InstrumentationRegistry.getInstrumentation().targetContext
    val token = SessionToken(ctx, ComponentName(ctx, ElsewherePlaybackService::class.java))
    val browser = onMain { MediaBrowser.Builder(ctx, token).buildAsync() }.get(20, TimeUnit.SECONDS)
    try {
      val asked = MediaItem.Builder()
        .setRequestMetadata(
          MediaItem.RequestMetadata.Builder().setSearchQuery("play Malayalam music on Elsewhere").build(),
        )
        .build()
      onMain {
        browser.setMediaItem(asked)
        browser.prepare()
        browser.play()
      }
      val deadline = System.currentTimeMillis() + 30_000
      while (!onMain { browser.isPlaying } && System.currentTimeMillis() < deadline) Thread.sleep(1000)
      val title = onMain { browser.mediaMetadata.title }
      Log.i(TAG, "spoken request played '$title' id=${onMain { browser.currentMediaItem?.mediaId }}")
      assertTrue("nothing played for a spoken request", onMain { browser.isPlaying })
      assertTrue("no station id resolved", onMain { !browser.currentMediaItem?.mediaId.isNullOrEmpty() })
    } finally {
      onMain {
        browser.stop()
        browser.release()
      }
    }
  }

  private fun children(browser: MediaBrowser, id: String): List<MediaItem> =
    onMain { browser.getChildren(id, 0, 100, null) }.get(20, TimeUnit.SECONDS).value ?: emptyList()

  private fun deepStation(browser: MediaBrowser, items: List<MediaItem>): MediaItem? {
    for (item in items) {
      if (item.mediaMetadata.isPlayable == true) return item
      if (item.mediaMetadata.isBrowsable == true) {
        deepStation(browser, children(browser, item.mediaId))?.let { return it }
      }
    }
    return null
  }

  private companion object { const val TAG = "AutoTest" }
}
