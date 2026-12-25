package com.elsewheremusic.app.ui.night

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.tooling.preview.Preview
import com.elsewheremusic.app.audio.RoomState
import com.elsewheremusic.app.audio.SignalState
import com.elsewheremusic.app.data.CountryItem
import com.elsewheremusic.app.data.GenreInfo
import com.elsewheremusic.app.data.GenrePageResponse
import com.elsewheremusic.app.data.GenreTile
import com.elsewheremusic.app.data.StampedStationRecord
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.data.SubgenreFilter
import com.elsewheremusic.app.ui.ActiveOverlay
import com.elsewheremusic.app.ui.HallUiState
import com.elsewheremusic.app.ui.night.desk.DeskScreen
import com.elsewheremusic.app.ui.night.hall.HallScreen
import com.elsewheremusic.app.ui.night.pages.GenrePage
import com.elsewheremusic.app.ui.night.passport.PassportScreen
import com.elsewheremusic.app.ui.theme.ElsewhereTheme
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors

private val PreviewTokyo = Station(
  uuid = "preview-tokyo",
  name = "Shibuya FM",
  url = "https://example.com/tokyo.mp3",
  country = "Japan",
  countryCode = "JP",
  city = "Tokyo",
  latitude = 35.68,
  longitude = 139.77,
  tagList = listOf("jazz", "ambient"),
)

private val PreviewLisbon = Station(
  uuid = "preview-lisbon",
  name = "Antena Nocturna",
  url = "https://example.com/lisbon.mp3",
  country = "Portugal",
  countryCode = "PT",
  city = "Lisbon",
  latitude = 38.72,
  longitude = -9.14,
  tagList = listOf("fado", "indie"),
)

private val PreviewKochi = Station(
  uuid = "preview-kochi",
  name = "Malabar Harbour Radio",
  url = "https://example.com/kochi.mp3",
  country = "India",
  countryCode = "IN",
  city = "Kochi",
  latitude = 9.93,
  longitude = 76.27,
  tagList = listOf("classical", "ambient"),
)

private fun previewState(
  overlay: ActiveOverlay = ActiveOverlay.NONE,
  selectedCountry: String? = null,
) = HallUiState(
  isLoading = false,
  catalogStations = listOf(PreviewTokyo, PreviewLisbon, PreviewKochi),
  arrivalStation = PreviewTokyo,
  keptStations = listOf(PreviewLisbon, PreviewKochi),
  stampedIds = setOf(PreviewTokyo.uuid, PreviewKochi.uuid),
  stampedRecords = listOf(
    StampedStationRecord(
      station = PreviewTokyo,
      stampedAt = "2026-12-20",
      postcardFact = "Late night broadcast over Shibuya.",
    ),
    StampedStationRecord(
      station = PreviewKochi,
      stampedAt = "2026-12-22",
      postcardFact = "Warm monsoon evening off Fort Kochi.",
    ),
  ),
  countries = listOf(
    CountryItem(name = "Japan", isoCode = "JP", stationcount = 42),
    CountryItem(name = "Portugal", isoCode = "PT", stationcount = 28),
    CountryItem(name = "India", isoCode = "IN", stationcount = 54),
  ),
  genres = listOf(
    GenreTile(slug = "jazz", name = "Jazz and blues", count = 18),
    GenreTile(slug = "ambient", name = "Ambient", count = 12),
  ),
  activeOverlay = overlay,
  selectedCountry = selectedCountry,
  countryStations = if (selectedCountry != null) listOf(PreviewTokyo) else emptyList(),
)

private val PreviewRoom = RoomState(
  station = PreviewTokyo,
  signal = SignalState.LIVE,
  nowPlayingTitle = "Ryuichi Sakamoto — Aqua",
  listenSeconds = 36,
)

private fun previewActions() = NightActions(
  onSearchQueryChange = {},
  onToggleHour = {},
  onSelectCountry = {},
  onOpenOverlay = {},
  onCloseOverlay = {},
  onTuneStation = {},
  onTuneFrom = { _, _ -> },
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
  onHopStation = {},
  onStartSleepTimer = {},
  onCancelSleepTimer = {},
  onDismissStampToast = {},
)

@Preview(name = "Hall Compact 360x800", widthDp = 360, heightDp = 800)
@Composable
private fun PreviewHallCompact() {
  ElsewhereTheme(darkTheme = true) {
    Box(Modifier.fillMaxSize().background(LocalElsewhereColors.current.ink)) {
      HallScreen(
        uiState = previewState(),
        roomState = PreviewRoom,
        actions = previewActions(),
        onPeek = {},
        modifier = Modifier.fillMaxSize(),
        layout = HallLayout.Compact,
      )
    }
  }
}

@Preview(name = "Hall Cover 344x840", widthDp = 344, heightDp = 840)
@Composable
private fun PreviewHallCover() {
  ElsewhereTheme(darkTheme = true) {
    Box(Modifier.fillMaxSize().background(LocalElsewhereColors.current.ink)) {
      HallScreen(
        uiState = previewState(),
        roomState = PreviewRoom,
        actions = previewActions(),
        onPeek = {},
        modifier = Modifier.fillMaxSize(),
        layout = HallLayout.Compact,
      )
    }
  }
}

@Preview(name = "Hall Unfolded Medium 673x841", widthDp = 673, heightDp = 841)
@Composable
private fun PreviewHallMedium() {
  ElsewhereTheme(darkTheme = true) {
    Box(Modifier.fillMaxSize().background(LocalElsewhereColors.current.ink)) {
      HallScreen(
        uiState = previewState(),
        roomState = PreviewRoom,
        actions = previewActions(),
        onPeek = {},
        modifier = Modifier.fillMaxSize(),
        layout = HallLayout.Expanded,
      )
    }
  }
}

@Preview(name = "Hall Expanded 900x720", widthDp = 900, heightDp = 720)
@Composable
private fun PreviewHallExpanded() {
  ElsewhereTheme(darkTheme = true) {
    Box(Modifier.fillMaxSize().background(LocalElsewhereColors.current.ink)) {
      HallScreen(
        uiState = previewState(),
        roomState = PreviewRoom,
        actions = previewActions(),
        onPeek = {},
        modifier = Modifier.fillMaxSize(),
        layout = HallLayout.Expanded,
      )
    }
  }
}

@Preview(name = "Desk Expanded 900x720", widthDp = 900, heightDp = 720)
@Composable
private fun PreviewDeskExpanded() {
  ElsewhereTheme(darkTheme = true) {
    DeskScreen(
      uiState = previewState(ActiveOverlay.DESK),
      roomState = PreviewRoom,
      actions = previewActions(),
      onClose = {},
      onPeek = {},
      modifier = Modifier.fillMaxSize(),
      layout = DeskLayout.Expanded,
    )
  }
}

@Preview(name = "Desk Tabletop 673x841", widthDp = 673, heightDp = 841)
@Composable
private fun PreviewDeskTabletop() {
  ElsewhereTheme(darkTheme = true) {
    DeskScreen(
      uiState = previewState(ActiveOverlay.DESK),
      roomState = PreviewRoom,
      actions = previewActions(),
      onClose = {},
      onPeek = {},
      modifier = Modifier.fillMaxSize(),
      layout = DeskLayout.Tabletop,
      hingeBounds = Rect(0f, 410f, 673f, 431f),
    )
  }
}

@Preview(name = "Passport Expanded 673x841", widthDp = 673, heightDp = 841)
@Composable
private fun PreviewPassportExpanded() {
  ElsewhereTheme(darkTheme = true) {
    Box(Modifier.fillMaxSize().background(LocalElsewhereColors.current.ink)) {
      PassportScreen(
        uiState = previewState(ActiveOverlay.PASSPORT),
        roomState = PreviewRoom,
        actions = previewActions(),
        onPeek = {},
        modifier = Modifier.fillMaxSize(),
        layout = PassportLayout.Expanded,
      )
    }
  }
}

@Preview(name = "Root Atlas ListDetail 900x720", widthDp = 900, heightDp = 720)
@Composable
private fun PreviewAtlasListDetail() {
  ElsewhereTheme(darkTheme = true) {
    NightRoot(
      uiState = previewState(overlay = ActiveOverlay.ATLAS, selectedCountry = "Japan"),
      roomState = PreviewRoom,
      actions = previewActions(),
      windowLayout = NightWindowLayout(
        widthTier = NightWidthTier.Expanded,
        isShortHeight = false,
        posture = NightPosture.Standard,
      ),
    )
  }
}

@Preview(name = "Genre Collapsing Hero 360x800", widthDp = 360, heightDp = 800)
@Composable
private fun PreviewGenrePage() {
  ElsewhereTheme(darkTheme = true) {
    Box(Modifier.fillMaxSize().background(LocalElsewhereColors.current.ink)) {
      GenrePage(
        slug = "jazz",
        genrePage = GenrePageResponse(
          genre = GenreInfo(slug = "jazz", family = "jazz", name = "Jazz and blues"),
          stations = listOf(PreviewTokyo, PreviewLisbon, PreviewKochi),
          subgenres = listOf(
            SubgenreFilter(name = "Smooth jazz", stationIds = listOf(PreviewTokyo.uuid)),
            SubgenreFilter(name = "Late night", stationIds = listOf(PreviewLisbon.uuid)),
            SubgenreFilter(name = "Ambient jazz", stationIds = listOf(PreviewKochi.uuid)),
          ),
          others = listOf(
            GenreTile(slug = "ambient", name = "Ambient", count = 12),
            GenreTile(slug = "classical", name = "Classical", count = 18),
          ),
        ),
        isLoading = false,
        errorMessage = null,
        roomState = PreviewRoom,
        onClose = {},
        onTuneStation = {},
        onOpenGenre = {},
      )
    }
  }
}

@Preview(name = "Passport Gradient 360x800", widthDp = 360, heightDp = 800)
@Composable
private fun PreviewPassportGradient() {
  ElsewhereTheme(darkTheme = true) {
    Box(Modifier.fillMaxSize().background(LocalElsewhereColors.current.ink)) {
      PassportScreen(
        uiState = previewState(ActiveOverlay.PASSPORT),
        roomState = PreviewRoom,
        actions = previewActions(),
        onPeek = {},
        modifier = Modifier.fillMaxSize(),
        layout = PassportLayout.Compact,
      )
    }
  }
}

@Preview(name = "Passport Stack Deck 360x800", widthDp = 360, heightDp = 800)
@Composable
private fun PreviewPassportStack() {
  ElsewhereTheme(darkTheme = true) {
    Box(Modifier.fillMaxSize().background(LocalElsewhereColors.current.ink)) {
      PassportScreen(
        uiState = previewState(ActiveOverlay.PASSPORT),
        roomState = PreviewRoom,
        actions = previewActions(),
        onPeek = {},
        modifier = Modifier.fillMaxSize(),
        layout = PassportLayout.Compact,
        initialStampMode = MorphViewMode.STACK,
      )
    }
  }
}

@Preview(name = "Hall Morph Tabs & Warp 360x800", widthDp = 360, heightDp = 800)
@Composable
private fun PreviewMorphTabs() {
  ElsewhereTheme(darkTheme = true) {
    NightRoot(
      uiState = previewState(overlay = ActiveOverlay.NONE),
      roomState = PreviewRoom,
      actions = previewActions(),
      windowLayout = NightWindowLayout(
        widthTier = NightWidthTier.Compact,
        isShortHeight = false,
        posture = NightPosture.Standard,
      ),
    )
  }
}

@Preview(name = "Launch Shader Emblem 360x800", widthDp = 360, heightDp = 800)
@Composable
private fun PreviewLaunchShader() {
  ElsewhereTheme(darkTheme = true) {
    LaunchShaderFrame(
      progress = 0.48f,
      reducedMotion = false,
      modifier = Modifier.fillMaxSize(),
    )
  }
}
