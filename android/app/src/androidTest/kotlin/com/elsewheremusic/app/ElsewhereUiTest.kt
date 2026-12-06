package com.elsewheremusic.app

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.elsewheremusic.app.audio.RoomState
import com.elsewheremusic.app.audio.SignalState
import com.elsewheremusic.app.data.StampedStationRecord
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.ui.ActiveOverlay
import com.elsewheremusic.app.ui.HallUiState
import com.elsewheremusic.app.ui.KeeperPostcard
import com.elsewheremusic.app.ui.screens.ElsewhereApp
import com.elsewheremusic.app.ui.theme.ElsewhereTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ElsewhereUiTest {
  @get:Rule
  val composeRule = createComposeRule()

  private val nyStation = Station(
    uuid = "ny-1",
    name = "Classic Vinyl HD",
    url = "https://example.com/ny.mp3",
    country = "United States",
    countryCode = "US",
    city = "New York",
    latitude = 40.71,
    longitude = -74.00,
    bitrate = 320,
    codec = "MP3",
  )

  private val tokyoStation = Station(
    uuid = "tk-2",
    name = "Shibuya FM",
    url = "https://example.com/tokyo.mp3",
    country = "Japan",
    countryCode = "JP",
    city = "Tokyo",
    latitude = 35.68,
    longitude = 139.77,
  )

  private val parisStation = Station(
    uuid = "fr-3",
    name = "FIP",
    url = "https://example.com/fip.mp3",
    country = "France",
    countryCode = "FR",
    city = "Paris",
    latitude = 48.85,
    longitude = 2.35,
  )

  @Test
  fun departuresHallShowsSkyGatesAndBoard() {
    var tunedStation: Station? = null
    val state = HallUiState(
      isLoading = false,
      catalogStations = listOf(nyStation, tokyoStation),
      arrivalStation = nyStation,
    )

    composeRule.setContent {
      ElsewhereTheme(darkTheme = true) {
        ElsewhereApp(
          uiState = state,
          roomState = RoomState(),
          onSearchQueryChange = {},
          onToggleHour = {},
          onSelectCountry = {},
          onOpenOverlay = {},
          onCloseOverlay = {},
          onTuneStation = { tunedStation = it },
          onTogglePlayPause = {},
          onStopPlayback = {},
          onToggleStamp = {},
          onToggleAtmosphere = {},
          onDealFreshBoard = {},
          onSurpriseMe = {},
          onRefresh = {},
          onAskKeeper = {},
          onAnotherPostcard = {},
          onShareTicket = {},
          onHopStation = {},
          onStartSleepTimer = {},
          onCancelSleepTimer = {},
          onDismissStampToast = {},
        )
      }
    }

    composeRule.onNodeWithText("ELSEWHERE").assertIsDisplayed()
    composeRule.onNodeWithText("Listen live →").assertIsDisplayed()
    composeRule.onNodeWithText("DAWN").assertIsDisplayed()
    composeRule.onNodeWithText("MIDDAY").assertIsDisplayed()
    composeRule.onNodeWithText("DUSK").assertIsDisplayed()
    composeRule.onNodeWithText("NIGHT").assertIsDisplayed()
    composeRule.onNodeWithText("Classic Vinyl HD").assertIsDisplayed()
    composeRule.onNodeWithText("Shibuya FM").assertIsDisplayed()

    composeRule.onNodeWithText("Listen live →").performClick()
    assertEquals("ny-1", tunedStation?.uuid)
  }

  @Test
  fun playerDockExpandsDeckAndTriggersSleepAndHop() {
    var sleepSelected: Int? = null
    var hopDelta: Int? = null

    val state = HallUiState(
      isLoading = false,
      catalogStations = listOf(nyStation, tokyoStation),
      arrivalStation = nyStation,
    )
    val room = RoomState(
      station = nyStation,
      signal = SignalState.LIVE,
      nowPlayingTitle = "Miles Davis — Blue in Green",
      listenSeconds = 18,
    )

    composeRule.setContent {
      ElsewhereTheme(darkTheme = true) {
        ElsewhereApp(
          uiState = state,
          roomState = room,
          onSearchQueryChange = {},
          onToggleHour = {},
          onSelectCountry = {},
          onOpenOverlay = {},
          onCloseOverlay = {},
          onTuneStation = {},
          onTogglePlayPause = {},
          onStopPlayback = {},
          onToggleStamp = {},
          onToggleAtmosphere = {},
          onDealFreshBoard = {},
          onSurpriseMe = {},
          onRefresh = {},
          onAskKeeper = {},
          onAnotherPostcard = {},
          onShareTicket = {},
          onHopStation = { hopDelta = it },
          onStartSleepTimer = { sleepSelected = it },
          onCancelSleepTimer = {},
          onDismissStampToast = {},
        )
      }
    }

    composeRule.onAllNodesWithText("Miles Davis — Blue in Green").onFirst().assertIsDisplayed()
    composeRule.onNodeWithContentDescription("Open player controls").performClick()

    composeRule.onNodeWithText("BACK").assertIsDisplayed()
    composeRule.onNodeWithText("KEEP").assertIsDisplayed()
    composeRule.onNodeWithText("NEXT").assertIsDisplayed()
    composeRule.onNodeWithText("PASSPORT").assertIsDisplayed()
    composeRule.onNodeWithText("15M").assertIsDisplayed()

    composeRule.onNodeWithText("15M").performClick()
    assertEquals(15, sleepSelected)

    composeRule.onNodeWithContentDescription("Next station").performClick()
    assertEquals(1, hopDelta)
  }

  @Test
  fun deskAndPassportOverlaysRenderGroundedContent() {
    val deskState = HallUiState(
      isLoading = false,
      catalogStations = listOf(nyStation, parisStation),
      arrivalStation = nyStation,
      activeOverlay = ActiveOverlay.DESK,
      keeperPostcard = KeeperPostcard(
        topic = "New York",
        fact = "New York is the most populous city in the United States.",
        kind = "place",
      ),
    )
    val room = RoomState(
      station = nyStation,
      signal = SignalState.LIVE,
      nowPlayingTitle = "Red River Valley",
    )

    composeRule.setContent {
      ElsewhereTheme(darkTheme = true) {
        ElsewhereApp(
          uiState = deskState,
          roomState = room,
          onSearchQueryChange = {},
          onToggleHour = {},
          onSelectCountry = {},
          onOpenOverlay = {},
          onCloseOverlay = {},
          onTuneStation = {},
          onTogglePlayPause = {},
          onStopPlayback = {},
          onToggleStamp = {},
          onToggleAtmosphere = {},
          onDealFreshBoard = {},
          onSurpriseMe = {},
          onRefresh = {},
          onAskKeeper = {},
          onAnotherPostcard = {},
          onShareTicket = {},
          onHopStation = {},
          onStartSleepTimer = {},
          onCancelSleepTimer = {},
          onDismissStampToast = {},
        )
      }
    }

    composeRule.onNodeWithText("THE DESK").assertIsDisplayed()
    composeRule.onNodeWithText("SENT BY THE STATION").assertIsDisplayed()
    composeRule.onNodeWithText("SEND A TICKET →").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithText("OUT OF MY NOTEBOOK · NOT THE STATION’S WORD").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithText("ASK THE KEEPER").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun passportOverlayRendersOfflineStampedRecords() {
    val passportState = HallUiState(
      isLoading = false,
      catalogStations = listOf(nyStation),
      stampedIds = setOf("fr-3"),
      stampedRecords = listOf(
        StampedStationRecord(
          station = parisStation,
          stampedAt = "2026-12-05",
          postcardFact = "Paris spans the Seine.",
        ),
      ),
      activeOverlay = ActiveOverlay.PASSPORT,
    )

    composeRule.setContent {
      ElsewhereTheme(darkTheme = true) {
        ElsewhereApp(
          uiState = passportState,
          roomState = RoomState(),
          onSearchQueryChange = {},
          onToggleHour = {},
          onSelectCountry = {},
          onOpenOverlay = {},
          onCloseOverlay = {},
          onTuneStation = {},
          onTogglePlayPause = {},
          onStopPlayback = {},
          onToggleStamp = {},
          onToggleAtmosphere = {},
          onDealFreshBoard = {},
          onSurpriseMe = {},
          onRefresh = {},
          onAskKeeper = {},
          onAnotherPostcard = {},
          onShareTicket = {},
          onHopStation = {},
          onStartSleepTimer = {},
          onCancelSleepTimer = {},
          onDismissStampToast = {},
        )
      }
    }

    composeRule.onAllNodesWithText("PASSPORT · 01").assertCountEquals(2)
    composeRule.onNodeWithText("Paris").assertIsDisplayed()
    composeRule.onNodeWithText("FIP").assertIsDisplayed()
  }
}
