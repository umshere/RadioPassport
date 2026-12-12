package com.elsewheremusic.app

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.elsewheremusic.app.audio.CastStatus
import com.elsewheremusic.app.audio.RoomState
import com.elsewheremusic.app.audio.SignalState
import com.elsewheremusic.app.data.ArtistNotebook
import com.elsewheremusic.app.data.ArtistPageResponse
import com.elsewheremusic.app.data.ArtistRouteData
import com.elsewheremusic.app.data.ArtistRouteStop
import com.elsewheremusic.app.data.GENRE_SLUGS
import com.elsewheremusic.app.data.GenreInfo
import com.elsewheremusic.app.data.GenrePageResponse
import com.elsewheremusic.app.data.GenreTile
import com.elsewheremusic.app.data.StampedStationRecord
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.data.SubgenreFilter
import com.elsewheremusic.app.data.genreSleeveKind
import com.elsewheremusic.app.ui.ActiveOverlay
import com.elsewheremusic.app.ui.HallUiState
import com.elsewheremusic.app.ui.KeeperPostcard
import com.elsewheremusic.app.ui.screens.ElsewhereApp
import com.elsewheremusic.app.ui.screens.GenreSleeveArtwork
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
          onToggleKeep = {},
          onToggleAtmosphere = {},
          onDealFreshBoard = {},
          onSurpriseMe = {},
          onRefresh = {},
          onAskKeeper = {},
          onAnotherPostcard = {},
          onShareTicket = {},
          onTuneFrom = { _, _ -> },
          onHopStation = {},
          onStartSleepTimer = {},
          onCancelSleepTimer = {},
          onDismissStampToast = {},
        )
      }
    }

    composeRule.onAllNodesWithText("ELSEWHERE").assertCountEquals(2)
    composeRule.onNodeWithText("ATLAS").assertIsDisplayed()
    composeRule.onNodeWithText("DESK").assertIsDisplayed()
    composeRule.onNodeWithText("Listen live →").assertIsDisplayed()
    composeRule.onNodeWithText("DAWN").assertIsDisplayed()
    composeRule.onNodeWithText("MIDDAY").assertIsDisplayed()
    composeRule.onNodeWithText("DUSK").assertIsDisplayed()
    composeRule.onNodeWithText("NIGHT").assertIsDisplayed()
    composeRule.onNodeWithText("MADE FOR ONE ARTIST").assertIsDisplayed()
    composeRule.onNodeWithText("Classic Vinyl HD").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithText("Shibuya FM").performScrollTo().assertIsDisplayed()

    composeRule.onNodeWithText("Listen live →").performScrollTo().performClick()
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
          onToggleKeep = {},
          onToggleAtmosphere = {},
          onDealFreshBoard = {},
          onSurpriseMe = {},
          onRefresh = {},
          onAskKeeper = {},
          onAnotherPostcard = {},
          onShareTicket = {},
          onTuneFrom = { _, _ -> },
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
          onToggleKeep = {},
          onToggleAtmosphere = {},
          onDealFreshBoard = {},
          onSurpriseMe = {},
          onRefresh = {},
          onAskKeeper = {},
          onAnotherPostcard = {},
          onShareTicket = {},
          onTuneFrom = { _, _ -> },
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
          onToggleKeep = {},
          onToggleAtmosphere = {},
          onDealFreshBoard = {},
          onSurpriseMe = {},
          onRefresh = {},
          onAskKeeper = {},
          onAnotherPostcard = {},
          onShareTicket = {},
          onTuneFrom = { _, _ -> },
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

  @Test
  fun artistAndGenreOverlaysRenderLiveSections() {
    val beatlesStation = Station(
      uuid = "beatles-1",
      name = "Exclusively The Beatles",
      url = "https://streaming.exclusive.radio/er/beatles/icecast.audio",
      country = "The United Arab Emirates",
      tagList = listOf("rock", "pop rock"),
    )
    val artistState = HallUiState(
      isLoading = false,
      catalogStations = listOf(nyStation),
      activeOverlay = ActiveOverlay.ARTIST,
      selectedArtistId = "beatles",
      artistPage = ArtistPageResponse(
        route = ArtistRouteData(
          id = "beatles",
          group = "rock-pop",
          label = "The Beatles",
          stops = listOf(ArtistRouteStop(station = beatlesStation, name = "Exclusively The Beatles")),
        ),
        notebook = ArtistNotebook(cards = listOf("The Beatles were an English rock band formed in Liverpool in 1960.")),
      ),
    )

    composeRule.setContent {
      ElsewhereTheme(darkTheme = true) {
        ElsewhereApp(
          uiState = artistState,
          roomState = RoomState(),
          onSearchQueryChange = {},
          onToggleHour = {},
          onSelectCountry = {},
          onOpenOverlay = {},
          onCloseOverlay = {},
          onTuneStation = {},
          onTogglePlayPause = {},
          onStopPlayback = {},
          onToggleKeep = {},
          onToggleAtmosphere = {},
          onDealFreshBoard = {},
          onSurpriseMe = {},
          onRefresh = {},
          onAskKeeper = {},
          onAnotherPostcard = {},
          onShareTicket = {},
          onTuneFrom = { _, _ -> },
          onHopStation = {},
          onStartSleepTimer = {},
          onCancelSleepTimer = {},
          onDismissStampToast = {},
        )
      }
    }

    composeRule.onNodeWithText("← BACK TO DEPARTURES").assertIsDisplayed()
    composeRule.onAllNodesWithText("MADE FOR ONE ARTIST").assertCountEquals(2)
    composeRule.onAllNodesWithText("The Beatles").assertCountEquals(2)
    composeRule.onNodeWithText("PLAY THEIR STREAM").assertIsDisplayed()
    composeRule.onNodeWithText("FROM THE KEEPER’S NOTEBOOK · NOT THE STATION’S WORD")
      .performScrollTo()
      .assertIsDisplayed()
  }

  @Test
  fun genreSkyOverlayRendersSubgenresAndOtherSkies() {
    val jazzState = HallUiState(
      isLoading = false,
      catalogStations = listOf(nyStation),
      activeOverlay = ActiveOverlay.GENRE,
      selectedGenreSlug = "jazz",
      genrePage = GenrePageResponse(
        genre = GenreInfo(slug = "jazz", family = "jazz", name = "Jazz and blues"),
        stations = listOf(nyStation, parisStation),
        subgenres = listOf(SubgenreFilter(name = "Smooth jazz", stationIds = listOf("ny-1"))),
        others = listOf(GenreTile(slug = "rock", name = "Rock", count = 12)),
      ),
    )

    composeRule.setContent {
      ElsewhereTheme(darkTheme = true) {
        ElsewhereApp(
          uiState = jazzState,
          roomState = RoomState(),
          onSearchQueryChange = {},
          onToggleHour = {},
          onSelectCountry = {},
          onOpenOverlay = {},
          onCloseOverlay = {},
          onTuneStation = {},
          onTogglePlayPause = {},
          onStopPlayback = {},
          onToggleKeep = {},
          onToggleAtmosphere = {},
          onDealFreshBoard = {},
          onSurpriseMe = {},
          onRefresh = {},
          onAskKeeper = {},
          onAnotherPostcard = {},
          onShareTicket = {},
          onTuneFrom = { _, _ -> },
          onHopStation = {},
          onStartSleepTimer = {},
          onCancelSleepTimer = {},
          onDismissStampToast = {},
        )
      }
    }

    composeRule.onNodeWithText("A SOUND").assertIsDisplayed()
    composeRule.onNodeWithText("Jazz and blues").assertIsDisplayed()
    composeRule.onNodeWithText("PLAY ONE LIVE NOW").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithText("SUBGENRES").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithText("OTHER SKIES").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun tourAdvancesAndAboutOverlayShowsMiraiCredit() {
    composeRule.setContent {
      var step by remember { mutableStateOf<Int?>(0) }
      var overlay by remember { mutableStateOf(ActiveOverlay.NONE) }
      val state = HallUiState(
        isLoading = false,
        catalogStations = listOf(nyStation),
        arrivalStation = nyStation,
        genres = listOf(GenreTile(slug = "jazz", name = "Jazz and blues", count = 8)),
        tourStep = step,
        activeOverlay = overlay,
      )
      ElsewhereTheme(darkTheme = true) {
        ElsewhereApp(
          uiState = state,
          roomState = RoomState(),
          onSearchQueryChange = {},
          onToggleHour = {},
          onSelectCountry = {},
          onOpenOverlay = { overlay = it },
          onCloseOverlay = { overlay = ActiveOverlay.NONE },
          onTuneStation = {},
          onTogglePlayPause = {},
          onStopPlayback = {},
          onToggleKeep = {},
          onToggleAtmosphere = {},
          onDealFreshBoard = {},
          onSurpriseMe = {},
          onRefresh = {},
          onAskKeeper = {},
          onAnotherPostcard = {},
          onShareTicket = {},
          onTuneFrom = { _, _ -> },
          onHopStation = {},
          onStartSleepTimer = {},
          onCancelSleepTimer = {},
          onDismissStampToast = {},
          onNextTourStep = { step = (step ?: 0) + 1 },
          onDismissTour = { step = null },
        )
      }
    }

    composeRule.onNodeWithText("01 / 05 · THE KEEPER’S TOUR").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithText("NEXT →").performScrollTo().performClick()
    composeRule.onNodeWithText("02 / 05 · THE KEEPER’S TOUR").performScrollTo().assertIsDisplayed()

    composeRule.onNodeWithText("?").performClick()
    composeRule.onNodeWithText("HOW IT WORKS").assertIsDisplayed()
    composeRule.onNodeWithText("A MIRAI SEASONS GROUP LLC RELEASE").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun bottomBandNavAndCastSpeakerDockRenderAndRespond() {
    var castPickerOpened = false
    val state = HallUiState(
      isLoading = false,
      catalogStations = listOf(nyStation),
      arrivalStation = nyStation,
    )
    val castingRoom = RoomState(
      station = nyStation,
      signal = SignalState.LIVE,
      nowPlayingTitle = "Miles Davis — Blue in Green",
      castStatus = CastStatus.CONNECTED,
      castDeviceName = "Living Room Speaker",
    )

    composeRule.setContent {
      ElsewhereTheme(darkTheme = true) {
        ElsewhereApp(
          uiState = state,
          roomState = castingRoom,
          onSearchQueryChange = {},
          onToggleHour = {},
          onSelectCountry = {},
          onOpenOverlay = {},
          onCloseOverlay = {},
          onTuneStation = {},
          onTogglePlayPause = {},
          onStopPlayback = {},
          onToggleKeep = {},
          onToggleAtmosphere = {},
          onDealFreshBoard = {},
          onSurpriseMe = {},
          onRefresh = {},
          onAskKeeper = {},
          onAnotherPostcard = {},
          onShareTicket = {},
          onTuneFrom = { _, _ -> },
          onHopStation = {},
          onStartSleepTimer = {},
          onCancelSleepTimer = {},
          onDismissStampToast = {},
          onOpenCastPicker = { castPickerOpened = true },
        )
      }
    }

    composeRule.onAllNodesWithText("ELSEWHERE").assertCountEquals(2)
    composeRule.onNodeWithText("ATLAS").assertIsDisplayed()
    composeRule.onNodeWithText("DESK").assertIsDisplayed()
    composeRule.onNodeWithText("ON LIVING ROOM SPEAKER · NEW YORK").assertIsDisplayed()

    composeRule.onNodeWithContentDescription("Cast connected to speaker").performClick()
    assertEquals(true, castPickerOpened)
  }

  @Test
  fun atlasCountryDrilldownShowsLanguageChipsAndSelectsMalayalam() {
    val malOne = Station(
      uuid = "ml-1",
      name = "AR RADIO",
      url = "https://free.rcast.net/200660",
      country = "India",
      state = "Kerala",
      language = "hindi,malayalam,tamil",
    )
    val malTwo = Station(
      uuid = "ml-2",
      name = "Radio Digital Malayali",
      url = "https://radio.digitalmalayali.in/listen/stream/radio.mp3",
      country = "India",
      state = "Kerala",
      language = "malayalam",
    )
    val hindiOne = Station(
      uuid = "hi-1",
      name = "Vividh Bharati",
      url = "https://example.com/hindi.mp3",
      country = "India",
      language = "hindi",
    )
    var selectedLang: String? = null
    var selectedRegion: String? = null
    val state = HallUiState(
      isLoading = false,
      catalogStations = listOf(nyStation, malOne),
      arrivalStation = nyStation,
      activeOverlay = ActiveOverlay.ATLAS,
      selectedCountry = "India",
      countryStations = listOf(malOne, malTwo, hindiOne),
    )
    val expectedLiveCount = state.countryVisibleStations.size
    val malayalamCount = state.availableCountryLanguages.first { it.first == "Malayalam" }.second
    val keralaCount = state.availableCountryStates.first { it.first == "Kerala" }.second

    composeRule.setContent {
      ElsewhereTheme(darkTheme = true) {
        ElsewhereApp(
          uiState = state,
          roomState = RoomState(),
          onSearchQueryChange = {},
          onToggleHour = {},
          onSelectCountry = {},
          onSelectCountryLanguage = { selectedLang = it },
          onSelectCountryState = { selectedRegion = it },
          onOpenOverlay = {},
          onCloseOverlay = {},
          onTuneStation = {},
          onTogglePlayPause = {},
          onStopPlayback = {},
          onToggleKeep = {},
          onToggleAtmosphere = {},
          onDealFreshBoard = {},
          onSurpriseMe = {},
          onRefresh = {},
          onAskKeeper = {},
          onAnotherPostcard = {},
          onShareTicket = {},
          onTuneFrom = { _, _ -> },
          onHopStation = {},
          onStartSleepTimer = {},
          onCancelSleepTimer = {},
          onDismissStampToast = {},
        )
      }
    }

    composeRule.onNodeWithText("← ALL COUNTRIES").assertIsDisplayed()
    composeRule.onAllNodesWithText("India").onFirst().assertIsDisplayed()
    composeRule.onNodeWithText("Filter stations in India…").assertIsDisplayed()
    composeRule.onNodeWithText("$expectedLiveCount LIVE").assertIsDisplayed()
    composeRule.onNodeWithText("MALAYALAM · $malayalamCount").assertIsDisplayed()
    composeRule.onNodeWithText("KERALA · $keralaCount").assertIsDisplayed()

    composeRule.onNodeWithText("MALAYALAM · $malayalamCount").performClick()
    assertEquals("Malayalam", selectedLang)

    composeRule.onNodeWithText("KERALA · $keralaCount").performClick()
    assertEquals("Kerala", selectedRegion)
  }

  @Test
  fun dockErrorRecoveryAndDeskNearbyStationsWork() {
    val activeStation = Station(
      uuid = "tv-1",
      name = "AIR Malayalam",
      url = "https://example.com/air-malayalam.m3u8",
      country = "India",
      state = "Kerala",
      city = "Thiruvananthapuram",
      latitude = 8.5241,
      longitude = 76.9366,
      language = "Malayalam",
    )
    val kochiNearby = Station(
      uuid = "kc-1",
      name = "Akashvani Kochi",
      url = "https://example.com/akashvani-kochi.m3u8",
      country = "India",
      state = "Kerala",
      city = "Kochi",
      latitude = 9.9312,
      longitude = 76.2673,
      language = "Malayalam",
    )
    var retried = false
    var triedNext = false
    var tunedNearby: Station? = null

    val state = HallUiState(
      isLoading = false,
      catalogStations = listOf(activeStation, kochiNearby),
      arrivalStation = activeStation,
      activeOverlay = ActiveOverlay.DESK,
      nearbyStations = listOf(kochiNearby),
    )
    val errorRoom = RoomState(
      station = activeStation,
      signal = SignalState.ERROR,
      errorMessage = "Station unreachable right now.",
      isReconnecting = false,
    )

    composeRule.setContent {
      ElsewhereTheme(darkTheme = true) {
        ElsewhereApp(
          uiState = state,
          roomState = errorRoom,
          onSearchQueryChange = {},
          onToggleHour = {},
          onSelectCountry = {},
          onOpenOverlay = {},
          onCloseOverlay = {},
          onTuneStation = { tunedNearby = it },
          onTogglePlayPause = {},
          onStopPlayback = {},
          onToggleKeep = {},
          onToggleAtmosphere = {},
          onDealFreshBoard = {},
          onSurpriseMe = {},
          onRefresh = {},
          onAskKeeper = {},
          onAnotherPostcard = {},
          onShareTicket = {},
          onTuneFrom = { _, _ -> },
          onHopStation = {},
          onStartSleepTimer = {},
          onCancelSleepTimer = {},
          onDismissStampToast = {},
          onRetryPlayback = { retried = true },
          onTryNextStation = { triedNext = true },
        )
      }
    }

    composeRule.onNodeWithText("RETRY").assertIsDisplayed().performClick()
    assertEquals(true, retried)

    composeRule.onNodeWithText("NEXT NEARBY →").assertIsDisplayed().performClick()
    assertEquals(true, triedNext)

    composeRule.onNodeWithText("NEARBY STATIONS").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithText("Akashvani Kochi").performScrollTo().performClick()
    assertEquals("kc-1", tunedNearby?.uuid)
  }

  @Test
  fun allSixteenGenreSleevesParseAndRenderWithoutError() {
    composeRule.setContent {
      ElsewhereTheme(darkTheme = true) {
        Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
          GENRE_SLUGS.forEach { slug ->
            GenreSleeveArtwork(
              kind = genreSleeveKind(slug),
              slug = slug,
              liveCount = 12,
              modifier = Modifier.size(88.dp),
            )
          }
          GenreSleeveArtwork(
            kind = genreSleeveKind("rock"),
            slug = "rock",
            liveCount = 4,
            modifier = Modifier.size(0.dp),
          )
        }
      }
    }
    composeRule.waitForIdle()
  }
}
