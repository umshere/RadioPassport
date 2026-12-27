package com.elsewheremusic.app

import com.elsewheremusic.app.audio.RoomState
import com.elsewheremusic.app.audio.SignalState
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.data.pushRecentList
import com.elsewheremusic.app.audio.RadioPlayerController
import com.elsewheremusic.app.data.toggleKeptList
import com.elsewheremusic.app.data.writeTextAtomically
import com.elsewheremusic.app.ui.screens.arrivalResumesPlayer
import com.elsewheremusic.app.ui.screens.recentlyPlayedStations
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryStoreTest {
  private fun station(id: String) = Station(uuid = id, name = id)

  @Test
  fun heartAddsNewestFirstAndRemovesOnSecondTap() {
    val two = toggleKeptList(toggleKeptList(emptyList(), station("a")), station("b"))
    assertEquals(listOf("b", "a"), two.map { it.uuid })
    assertEquals(listOf("b"), toggleKeptList(two, station("a")).map { it.uuid })
  }

  @Test
  fun recentMovesRepeatsToTheFrontAndStopsAtTheLimit() {
    var recent = emptyList<Station>()
    listOf("a", "b", "c", "a").forEach { recent = pushRecentList(recent, station(it), limit = 2) }
    assertEquals(listOf("a", "c"), recent.map { it.uuid })
  }

  @Test
  fun recentlyPlayedOmitsTheActiveStreamByIdAndPreservesOrder() {
    val recent = listOf(station("a"), station("b"), station("c"))
    val room = RoomState(station = station("b").copy(name = "Updated name"), signal = SignalState.LIVE)

    assertEquals(listOf("a", "c"), recentlyPlayedStations(recent, room).map { it.uuid })
    assertEquals(listOf("a", "c"), recentlyPlayedStations(recent, room.copy(signal = SignalState.BUFFERING)).map { it.uuid })
    assertEquals(emptyList<Station>(), recentlyPlayedStations(listOf(station("b")), room))
  }

  @Test
  fun recentlyPlayedIncludesTheLastStationWhenIdleOrPaused() {
    val recent = listOf(station("a"), station("b"))
    val paused = RoomState(station = recent.first(), signal = SignalState.PAUSED)

    assertEquals(recent, recentlyPlayedStations(recent, RoomState()))
    assertEquals(recent, recentlyPlayedStations(recent, paused))
  }

  @Test
  fun atomicWriteReplacesTheFileAndLeavesNoTemp() {
    val dir = Files.createTempDirectory("library").toFile()
    val file = File(dir, "recent_stations.json")
    file.writeText("old")
    writeTextAtomically(file, "new")
    assertEquals("new", file.readText())
    assertEquals(listOf("recent_stations.json"), dir.list()!!.toList())
    dir.deleteRecursively()
  }

  @Test
  fun failedAtomicWriteKeepsThePreviousList() {
    val dir = Files.createTempDirectory("library").toFile()
    val file = File(dir, "kept_stations.json")
    file.writeText("previous")
    // A directory where the temp file goes makes the write fail before the rename.
    File(dir, "kept_stations.json.tmp").mkdir()
    File(dir, "kept_stations.json.tmp/blocker").writeText("x")
    assertTrue(runCatching { writeTextAtomically(file, "new") }.isFailure)
    assertEquals("previous", file.readText())
    dir.deleteRecursively()
  }

  @Test
  fun concurrentAtomicWritesLeaveOneCompletePassport() {
    val dir = Files.createTempDirectory("passport").toFile()
    val file = File(dir, "passport_stamps.json")
    val start = CountDownLatch(1)
    val executor = Executors.newFixedThreadPool(4)
    val payloads = (1..12).map { number -> "$number,".repeat(8_192) }
    try {
      val saves = payloads.map { payload ->
        executor.submit {
          start.await()
          writeTextAtomically(file, payload)
        }
      }
      start.countDown()
      saves.forEach { it.get(5, TimeUnit.SECONDS) }
      assertTrue(file.readText() in payloads)
      assertEquals(listOf(file.name), dir.list()!!.toList())
    } finally {
      executor.shutdownNow()
      dir.deleteRecursively()
    }
  }

  @Test
  fun arrivalResumesOnlyAStationPausedInThePlayer() {
    val a = station("a")
    assertTrue(arrivalResumesPlayer(RoomState(station = a, signal = SignalState.PAUSED)))
    assertFalse(arrivalResumesPlayer(RoomState(station = a, signal = SignalState.LIVE)))
    assertFalse(arrivalResumesPlayer(RoomState(station = a, signal = SignalState.ERROR)))
    assertFalse(arrivalResumesPlayer(RoomState(station = a, signal = SignalState.IDLE)))
    assertFalse(arrivalResumesPlayer(RoomState()))
  }

  @Test
  fun newControllerAdoptsTheSessionItemOnlyWhenItHasNothingOfItsOwn() {
    assertTrue(RadioPlayerController.shouldAdoptSessionItem(null, "a"))
    assertFalse(RadioPlayerController.shouldAdoptSessionItem("b", "a"))
    assertFalse(RadioPlayerController.shouldAdoptSessionItem(null, ""))
    assertFalse(RadioPlayerController.shouldAdoptSessionItem(null, null))
  }

  @Test
  fun adoptedStationResolvesFromTheFirstListThatKnowsIt() {
    val recent = listOf(station("a").copy(name = "from recent"))
    val catalog = listOf(station("A").copy(name = "from catalog"), station("b"))
    assertEquals("from recent", RadioPlayerController.resolveStationById("a", recent, catalog)?.name)
    assertEquals("b", RadioPlayerController.resolveStationById("b", recent, catalog)?.uuid)
    assertNull(RadioPlayerController.resolveStationById("z", recent, catalog))
  }
}
