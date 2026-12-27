package com.elsewheremusic.app

import com.elsewheremusic.app.ui.night.NightPageStack
import com.elsewheremusic.app.ui.night.wrapTabIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NightNavigationTest {
  @Test
  fun backUnwindsDetailAndPaneHistoryInVisitOrder() {
    val places = NightPageStack(listOf("Places"))
    val sounds = places.push("Sounds")
    val genre = sounds.push("Jazz")
    val relatedGenre = genre.push("Soul")

    assertEquals("Jazz", relatedGenre.previous)
    assertEquals(genre, relatedGenre.pop())
    assertEquals(sounds, genre.pop())
    assertEquals(places, sounds.pop())
    assertNull(places.previous)
  }

  @Test
  fun pushingTheVisiblePageDoesNotAddABackStep() {
    val artists = NightPageStack(listOf("Places", "Artists"))
    assertEquals(artists, artists.push("Artists"))
    assertEquals("Places", artists.push("Places").top)
    assertEquals(artists, artists.push("Places").pop())
  }

  @Test
  fun poppingAnEmptyStackIsSafe() {
    val empty = NightPageStack<String>()
    assertEquals(empty, empty.push("Country").pop())
    assertEquals(empty, empty.pop())
    assertNull(empty.top)
    assertNull(empty.previous)
  }

  @Test
  fun tabsLoopInBothDirections() {
    val tabs = listOf("Hall", "Atlas", "Passport")
    assertEquals("Atlas", tabs[wrapTabIndex(0, 1, tabs.size)])
    assertEquals("Passport", tabs[wrapTabIndex(1, 1, tabs.size)])
    assertEquals("Hall", tabs[wrapTabIndex(2, 1, tabs.size)])
    assertEquals("Passport", tabs[wrapTabIndex(0, -1, tabs.size)])
    assertEquals("Atlas", tabs[wrapTabIndex(2, -1, tabs.size)])
    assertEquals("Hall", tabs[wrapTabIndex(1, -1, tabs.size)])
  }
}
