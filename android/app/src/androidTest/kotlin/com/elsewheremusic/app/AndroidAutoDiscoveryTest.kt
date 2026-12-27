package com.elsewheremusic.app

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.browse.MediaBrowser
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.elsewheremusic.app.audio.ElsewherePlaybackService
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidAutoDiscoveryTest {
  @Test
  fun platformMediaBrowserDiscoversAndLoadsTheElsewhereLibrary() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val service = ComponentName(context, ElsewherePlaybackService::class.java)
    val discovery = Intent("android.media.browse.MediaBrowserService").setPackage(context.packageName)
    assertTrue(context.packageManager.queryIntentServices(discovery, 0).any {
      it.serviceInfo.name == service.className
    })

    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val completed = CountDownLatch(1)
    var categories: List<String> = emptyList()
    lateinit var browser: MediaBrowser
    instrumentation.runOnMainSync {
      val connection = object : MediaBrowser.ConnectionCallback() {
        override fun onConnected() {
          browser.subscribe(browser.root, object : MediaBrowser.SubscriptionCallback() {
            override fun onChildrenLoaded(parentId: String, children: List<MediaBrowser.MediaItem>) {
              categories = children.map { it.description.title.toString() }
              completed.countDown()
            }

            override fun onError(parentId: String) {
              completed.countDown()
            }
          })
        }

        override fun onConnectionFailed() {
          completed.countDown()
        }
      }
      browser = MediaBrowser(context, service, connection, null)
      browser.connect()
    }
    try {
      assertTrue("The platform media browser did not finish connecting", completed.await(15, TimeUnit.SECONDS))
      assertEquals(listOf("Kept", "Live now", "Sounds"), categories)
    } finally {
      instrumentation.runOnMainSync { browser.disconnect() }
    }
  }
}
