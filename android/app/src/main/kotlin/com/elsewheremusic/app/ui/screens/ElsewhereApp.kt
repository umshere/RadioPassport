package com.elsewheremusic.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.ui.draw.alpha
import com.elsewheremusic.app.audio.CastStatus
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elsewheremusic.app.R
import com.elsewheremusic.app.audio.RadioPlayerController
import com.elsewheremusic.app.audio.RoomState
import com.elsewheremusic.app.audio.SignalState
import com.elsewheremusic.app.data.ARTIST_CHIPS
import com.elsewheremusic.app.data.CountryItem
import com.elsewheremusic.app.data.HourBucket
import com.elsewheremusic.app.data.StampedStationRecord
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.data.distanceKm
import com.elsewheremusic.app.data.formatDistanceLabel
import com.elsewheremusic.app.ui.ActiveOverlay
import com.elsewheremusic.app.ui.HallUiState
import com.elsewheremusic.app.ui.KeeperExchange
import com.elsewheremusic.app.ui.KeeperPostcard
import com.elsewheremusic.app.ui.StampToast
import com.elsewheremusic.app.ui.components.CompactHourRail
import com.elsewheremusic.app.ui.components.ElsewhereSeal
import com.elsewheremusic.app.ui.components.ElsewhereSky
import com.elsewheremusic.app.ui.components.FlipBoard
import com.elsewheremusic.app.ui.components.FloatingKeeperOverlay
import com.elsewheremusic.app.ui.components.InitialBoardingView
import com.elsewheremusic.app.ui.components.KeeperCounterSheet
import com.elsewheremusic.app.ui.components.KeeperPose
import com.elsewheremusic.app.ui.components.PassageBar
import com.elsewheremusic.app.ui.components.RoomLightOverlay
import com.elsewheremusic.app.ui.components.StampCountdownRing
import com.elsewheremusic.app.ui.components.StampPlayDisc
import com.elsewheremusic.app.ui.components.StationPlate
import com.elsewheremusic.app.ui.components.TourCard
import com.elsewheremusic.app.ui.components.resolveKeeperPose
import com.elsewheremusic.app.ui.theme.AzeretMonoFamily
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors
import com.elsewheremusic.app.ui.theme.NewsreaderFamily
import com.elsewheremusic.app.ui.theme.SchibstedGroteskFamily
import kotlin.math.abs

@Composable
fun ElsewhereApp(
  uiState: HallUiState,
  roomState: RoomState,
  onSearchQueryChange: (String) -> Unit,
  onToggleHour: (HourBucket) -> Unit,
  onSelectCountry: (String?) -> Unit,
  onOpenOverlay: (ActiveOverlay) -> Unit,
  onCloseOverlay: () -> Unit,
  onTuneStation: (Station) -> Unit,
  onTogglePlayPause: () -> Unit,
  onStopPlayback: () -> Unit,
  onToggleKeep: (Station) -> Unit,
  onToggleAtmosphere: () -> Unit,
  onDealFreshBoard: () -> Unit,
  onSurpriseMe: () -> Unit,
  onRefresh: () -> Unit,
  onAskKeeper: (String) -> Unit,
  onAnotherPostcard: () -> Unit,
  onShareTicket: (Station) -> Unit,
  onHopStation: (Int) -> Unit,
  onStartSleepTimer: (Int) -> Unit,
  onCancelSleepTimer: () -> Unit,
  onDismissStampToast: () -> Unit,
  onOpenArtist: (String) -> Unit = {},
  onOpenGenre: (String) -> Unit = {},
  onStartTour: () -> Unit = {},
  onNextTourStep: () -> Unit = {},
  onPrevTourStep: () -> Unit = {},
  onDismissTour: () -> Unit = {},
  onPokeKeeper: () -> Unit = {},
  onDismissMurmur: () -> Unit = {},
  onToggleKeeperHush: () -> Unit = {},
  onOpenCastPicker: () -> Unit = {},
  onSelectCountryLanguage: (String?) -> Unit = {},
  onSelectCountryState: (String?) -> Unit = {},
  onRetryPlayback: () -> Unit = {},
  onTryNextStation: () -> Unit = {},
) {
  val ew = LocalElsewhereColors.current
  val activeStation = roomState.station
  val haptic = LocalHapticFeedback.current
  val activeSkyHour = uiState.selectedHour
    ?: (activeStation ?: uiState.resumeStation ?: uiState.arrivalStation)?.solarSky()?.bucket

  LaunchedEffect(uiState.stampToast?.id) {
    if (uiState.stampToast != null) {
      haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }
  }

  BoxWithConstraints(
    modifier = Modifier
      .fillMaxSize()
      .background(ew.ink),
  ) {
    val isWideLayout = maxWidth >= 680.dp && maxHeight >= 500.dp

    Column(
      modifier = Modifier
        .fillMaxSize()
        .background(ew.ink),
    ) {
      SiteBar(
        stampCount = uiState.stampedIds.size,
        activeOverlay = uiState.activeOverlay,
        isWideLayout = isWideLayout,
        hasActiveStation = activeStation != null,
        onLogoClick = onCloseOverlay,
        onOpenAbout = {
          if (uiState.activeOverlay == ActiveOverlay.ABOUT) onCloseOverlay()
          else onOpenOverlay(ActiveOverlay.ABOUT)
        },
        onOpenAtlas = {
          if (uiState.activeOverlay == ActiveOverlay.ATLAS) onCloseOverlay()
          else onOpenOverlay(ActiveOverlay.ATLAS)
        },
        onOpenDesk = {
          if (activeStation != null) {
            if (uiState.activeOverlay == ActiveOverlay.DESK) onCloseOverlay()
            else onOpenOverlay(ActiveOverlay.DESK)
          }
        },
        onOpenPassport = {
          if (uiState.activeOverlay == ActiveOverlay.PASSPORT) onCloseOverlay()
          else onOpenOverlay(ActiveOverlay.PASSPORT)
        },
      )

      PassageBar(visible = uiState.isAnyLoading)

      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .background(ew.ink),
      ) {
        if (uiState.isLoading && uiState.catalogStations.isEmpty() && uiState.recentStations.isEmpty()) {
          InitialBoardingView()
        } else {
          DeparturesHall(
            uiState = uiState,
            roomState = roomState,
            onSearchQueryChange = onSearchQueryChange,
            onToggleHour = onToggleHour,
            onClearCountry = { onSelectCountry(null) },
            onClearLanguage = { onSelectCountryLanguage(null) },
            onClearState = { onSelectCountryState(null) },
            onOpenAtlas = { onOpenOverlay(ActiveOverlay.ATLAS) },
            onOpenDesk = { onOpenOverlay(ActiveOverlay.DESK) },
            onOpenAbout = { onOpenOverlay(ActiveOverlay.ABOUT) },
            onOpenKeeperSheet = { onOpenOverlay(ActiveOverlay.KEEPER_SHEET) },
            onPokeKeeper = onPokeKeeper,
            onStartTour = onStartTour,
            onNextTourStep = onNextTourStep,
            onPrevTourStep = onPrevTourStep,
            onDismissTour = onDismissTour,
            onOpenArtist = onOpenArtist,
            onOpenGenre = onOpenGenre,
            onTuneStation = onTuneStation,
            onToggleKeep = onToggleKeep,
            onToggleAtmosphere = onToggleAtmosphere,
            onDealFreshBoard = onDealFreshBoard,
            onSurpriseMe = onSurpriseMe,
            onRefresh = onRefresh,
            onTogglePlayPause = onTogglePlayPause,
          )
        }

        // Room's light: the band in the stage haze, tinted by the hour, moving while a station plays.
        RoomLightOverlay(hour = activeSkyHour, isPlaying = roomState.signal == SignalState.LIVE)

        val keeperPose = resolveKeeperPose(
          isSeeking = uiState.searchQuery.trim().length >= 2 || uiState.isSearching,
          isAsking = uiState.isAskingKeeper,
          isPlaying = activeStation != null &&
            (roomState.signal == SignalState.LIVE || roomState.signal == SignalState.BUFFERING),
          hasMurmur = uiState.keeperMurmur != null,
          isDelight = uiState.keeperDelightUntilMs > System.currentTimeMillis(),
        )

        when (uiState.activeOverlay) {
          ActiveOverlay.DESK -> {
            if (activeStation != null) {
              DeskOverlay(
                roomState = roomState,
                isStamped = activeStation.uuid in uiState.stampedIds,
                keeperPostcard = uiState.keeperPostcard,
                isLoadingPostcard = uiState.isLoadingPostcard,
                keeperHistory = uiState.keeperHistory,
                isAskingKeeper = uiState.isAskingKeeper,
                onClose = onCloseOverlay,
                onTogglePlayPause = onTogglePlayPause,
                onStop = onStopPlayback,
                onShareTicket = { onShareTicket(activeStation) },
                onAnotherPostcard = onAnotherPostcard,
                onAskKeeper = onAskKeeper,
                onOpenCastPicker = onOpenCastPicker,
                nearbyStations = uiState.nearbyStations,
                onTuneStation = onTuneStation,
              )
            }
          }
          ActiveOverlay.ATLAS -> {
            AtlasOverlay(
              countries = uiState.countries,
              selectedCountry = uiState.selectedCountry,
              countryStations = uiState.countryVisibleStations,
              availableLanguages = uiState.availableCountryLanguages,
              selectedLanguage = uiState.selectedLanguage,
              availableStates = uiState.availableCountryStates,
              selectedState = uiState.selectedState,
              isLoading = uiState.isLoading,
              isLoadingCountry = uiState.isLoadingCountry || uiState.isLoadingLanguage || uiState.isLoadingState,
              countryError = uiState.countryError,
              activeStationId = activeStation?.uuid,
              keptIds = uiState.keptIds,
              onSelectCountry = onSelectCountry,
              onSelectLanguage = onSelectCountryLanguage,
              onSelectState = onSelectCountryState,
              onTuneStation = onTuneStation,
              onToggleKeep = onToggleKeep,
              onClose = onCloseOverlay,
            )
          }
          ActiveOverlay.PASSPORT -> {
            PassportOverlay(
              stampedRecords = uiState.resolvedPassportRecords,
              keptStations = uiState.keptStations,
              keptIds = uiState.keptIds,
              activeStationId = activeStation?.uuid,
              onTuneStation = { station ->
                onTuneStation(station)
                onCloseOverlay()
              },
              onToggleKeep = onToggleKeep,
              onClose = onCloseOverlay,
            )
          }
          ActiveOverlay.ARTIST -> {
            ArtistOverlay(
              artistId = uiState.selectedArtistId ?: uiState.artistPage?.route?.id.orEmpty(),
              artistPage = uiState.artistPage,
              isLoading = uiState.isLoadingArtist,
              errorMessage = uiState.artistError,
              roomState = roomState,
              keptIds = uiState.keptIds,
              onClose = onCloseOverlay,
              onTuneStation = onTuneStation,
              onTogglePlayPause = onTogglePlayPause,
              onToggleKeep = onToggleKeep,
              onOpenGenre = onOpenGenre,
              onSelectArtist = onOpenArtist,
            )
          }
          ActiveOverlay.GENRE -> {
            GenreSkyOverlay(
              slug = uiState.selectedGenreSlug ?: uiState.genrePage?.genre?.slug.orEmpty(),
              genrePage = uiState.genrePage,
              isLoading = uiState.isLoadingGenre,
              errorMessage = uiState.genreError,
              roomState = roomState,
              onClose = onCloseOverlay,
              onTuneStation = onTuneStation,
              onOpenGenre = onOpenGenre,
            )
          }
          ActiveOverlay.ABOUT -> {
            AboutOverlay(
              isDarkAtmosphere = uiState.isDarkAtmosphere,
              onToggleAtmosphere = onToggleAtmosphere,
              onStartTour = onStartTour,
              onClose = onCloseOverlay,
            )
          }
          ActiveOverlay.KEEPER_SHEET -> {
            KeeperCounterSheet(
              roomState = roomState,
              fallbackStation = uiState.arrivalStation,
              keeperPose = keeperPose,
              keeperHushed = uiState.keeperHushed,
              keeperHistory = uiState.keeperHistory,
              isAskingKeeper = uiState.isAskingKeeper,
              onAskKeeper = onAskKeeper,
              onPokeKeeper = onPokeKeeper,
              onToggleHush = onToggleKeeperHush,
              onOpenDesk = { onOpenOverlay(ActiveOverlay.DESK) },
              onShareTicket = onShareTicket,
              onSurpriseMe = onSurpriseMe,
              onClose = onCloseOverlay,
            )
          }
          ActiveOverlay.NONE -> Unit
        }

        if (uiState.activeOverlay == ActiveOverlay.NONE &&
          (activeStation != null || uiState.keeperMurmur != null)
        ) {
          FloatingKeeperOverlay(
            pose = keeperPose,
            pokeTick = uiState.keeperPokeTick,
            murmur = uiState.keeperMurmur,
            onTapKeeper = {
              onPokeKeeper()
              onOpenOverlay(ActiveOverlay.KEEPER_SHEET)
            },
            onTapMurmur = {
              onDismissMurmur()
              onOpenOverlay(ActiveOverlay.KEEPER_SHEET)
            },
            onDismissMurmur = onDismissMurmur,
            modifier = Modifier
              .align(Alignment.BottomEnd)
              .padding(end = 12.dp, bottom = 12.dp),
          )
        }

        // Fresh Stamp Toast (.rp-toast)
        val toast = uiState.stampToast
        if (toast != null) {
          FreshStampToast(
            toast = toast,
            onClick = {
              onDismissStampToast()
              onOpenOverlay(ActiveOverlay.PASSPORT)
            },
            modifier = Modifier
              .align(Alignment.BottomEnd)
              .padding(16.dp),
          )
        }
      }

      if (activeStation != null) {
        PlayerDock(
          roomState = roomState,
          isStamped = activeStation.uuid in uiState.stampedIds,
          isKept = activeStation.uuid in uiState.keptIds,
          includeBottomNavPadding = isWideLayout,
          onTogglePlayPause = onTogglePlayPause,
          onToggleKeep = { onToggleKeep(activeStation) },
          onHopStation = onHopStation,
          onStartSleepTimer = onStartSleepTimer,
          onCancelSleepTimer = onCancelSleepTimer,
          onOpenPassport = { onOpenOverlay(ActiveOverlay.PASSPORT) },
          onOpenCastPicker = onOpenCastPicker,
          onOpenDesk = {
            if (uiState.activeOverlay == ActiveOverlay.DESK) onCloseOverlay()
            else onOpenOverlay(ActiveOverlay.DESK)
          },
          onRetryPlayback = onRetryPlayback,
          onTryNextStation = onTryNextStation,
        )
      }

      if (!isWideLayout) {
        BandNavBand(
          activeOverlay = uiState.activeOverlay,
          hasActiveStation = activeStation != null,
          onSelectElsewhere = onCloseOverlay,
          onSelectAtlas = {
            if (uiState.activeOverlay == ActiveOverlay.ATLAS) onCloseOverlay()
            else onOpenOverlay(ActiveOverlay.ATLAS)
          },
          onSelectDesk = {
            if (activeStation != null) {
              if (uiState.activeOverlay == ActiveOverlay.DESK) onCloseOverlay()
              else onOpenOverlay(ActiveOverlay.DESK)
            }
          },
        )
      } else if (activeStation == null) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .background(ew.ink)
            .navigationBarsPadding(),
        )
      }
    }
  }
}

@Composable
private fun BandNavBand(
  activeOverlay: ActiveOverlay,
  hasActiveStation: Boolean,
  onSelectElsewhere: () -> Unit,
  onSelectAtlas: () -> Unit,
  onSelectDesk: () -> Unit,
) {
  val ew = LocalElsewhereColors.current
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .background(ew.leather)
      .navigationBarsPadding(),
  ) {
    HorizontalDivider(thickness = 1.dp, color = ew.rule)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(48.dp),
    ) {
      val currentTab = when (activeOverlay) {
        ActiveOverlay.ATLAS -> "atlas"
        ActiveOverlay.DESK -> "desk"
        ActiveOverlay.NONE -> "elsewhere"
        else -> null
      }
      BandNavSlot(
        label = "ELSEWHERE",
        isCurrent = currentTab == "elsewhere",
        enabled = true,
        onClick = onSelectElsewhere,
        modifier = Modifier.weight(1f),
      )
      BandNavSlot(
        label = "ATLAS",
        isCurrent = currentTab == "atlas",
        enabled = true,
        onClick = onSelectAtlas,
        modifier = Modifier.weight(1f),
      )
      BandNavSlot(
        label = "DESK",
        isCurrent = currentTab == "desk",
        enabled = hasActiveStation,
        onClick = onSelectDesk,
        modifier = Modifier.weight(1f),
      )
    }
  }
}

@Composable
private fun BandNavSlot(
  label: String,
  isCurrent: Boolean,
  enabled: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val ew = LocalElsewhereColors.current
  Box(
    modifier = modifier
      .fillMaxHeight()
      .alpha(if (enabled || isCurrent) 1f else 0.42f)
      .clickable(enabled = enabled || isCurrent, onClick = onClick),
  ) {
    Text(
      text = label,
      fontFamily = AzeretMonoFamily,
      fontSize = 10.sp,
      letterSpacing = 1.6.sp,
      fontWeight = FontWeight.Medium,
      color = if (isCurrent) ew.foil else ew.dust,
      modifier = Modifier.align(Alignment.Center),
    )
    if (isCurrent) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(2.dp)
          .background(ew.foil)
          .align(Alignment.BottomCenter),
      )
    }
  }
}

@Composable
private fun SiteBar(
  stampCount: Int,
  activeOverlay: ActiveOverlay,
  isWideLayout: Boolean,
  hasActiveStation: Boolean,
  onLogoClick: () -> Unit,
  onOpenAbout: () -> Unit,
  onOpenAtlas: () -> Unit,
  onOpenDesk: () -> Unit,
  onOpenPassport: () -> Unit,
) {
  val ew = LocalElsewhereColors.current
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .background(ew.ink)
      .statusBarsPadding(),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(52.dp)
        .padding(horizontal = 16.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        modifier = Modifier.clickable(onClick = onLogoClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        ElsewhereSeal(size = 20.dp)
        Text(
          text = "ELSEWHERE",
          fontFamily = AzeretMonoFamily,
          fontSize = 12.sp,
          fontWeight = FontWeight.Medium,
          letterSpacing = 2.4.sp,
          color = ew.foil,
        )
      }

      if (isWideLayout) {
        Row(
          modifier = Modifier.height(52.dp),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          val currentTab = when (activeOverlay) {
            ActiveOverlay.ATLAS -> "atlas"
            ActiveOverlay.DESK -> "desk"
            ActiveOverlay.NONE -> "elsewhere"
            else -> null
          }
          BandNavSlot(
            label = "ELSEWHERE",
            isCurrent = currentTab == "elsewhere",
            enabled = true,
            onClick = onLogoClick,
            modifier = Modifier.width(106.dp),
          )
          BandNavSlot(
            label = "ATLAS",
            isCurrent = currentTab == "atlas",
            enabled = true,
            onClick = onOpenAtlas,
            modifier = Modifier.width(78.dp),
          )
          BandNavSlot(
            label = "DESK",
            isCurrent = currentTab == "desk",
            enabled = hasActiveStation,
            onClick = onOpenDesk,
            modifier = Modifier.width(74.dp),
          )
        }
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Box(
          modifier = Modifier
            .border(1.dp, if (activeOverlay == ActiveOverlay.ABOUT) ew.foil else ew.rule)
            .background(if (activeOverlay == ActiveOverlay.ABOUT) ew.foilWash else ew.ink)
            .clickable(onClick = onOpenAbout)
            .padding(horizontal = 9.dp, vertical = 7.dp),
        ) {
          Text(
            text = "?",
            style = MaterialTheme.typography.labelSmall,
            color = if (activeOverlay == ActiveOverlay.ABOUT) ew.foil else ew.dust,
          )
        }

        val countLabel = String.format("%02d", stampCount)
        Box(
          modifier = Modifier
            .border(1.dp, if (activeOverlay == ActiveOverlay.PASSPORT) ew.foil else ew.foilLine)
            .background(if (activeOverlay == ActiveOverlay.PASSPORT) ew.foilWash else ew.ink)
            .clickable(onClick = onOpenPassport)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        ) {
          Text(
            text = "PASSPORT · $countLabel",
            style = MaterialTheme.typography.labelSmall,
            color = ew.foil,
          )
        }
      }
    }
    HorizontalDivider(thickness = 1.dp, color = ew.rule)
  }
}

@Composable
private fun DeparturesHall(
  uiState: HallUiState,
  roomState: RoomState,
  onSearchQueryChange: (String) -> Unit,
  onToggleHour: (HourBucket) -> Unit,
  onClearCountry: () -> Unit,
  onClearLanguage: () -> Unit,
  onClearState: () -> Unit = {},
  onOpenAtlas: () -> Unit,
  onOpenDesk: () -> Unit,
  onOpenAbout: () -> Unit,
  onOpenKeeperSheet: () -> Unit,
  onPokeKeeper: () -> Unit,
  onStartTour: () -> Unit,
  onNextTourStep: () -> Unit,
  onPrevTourStep: () -> Unit,
  onDismissTour: () -> Unit,
  onOpenArtist: (String) -> Unit,
  onOpenGenre: (String) -> Unit,
  onTuneStation: (Station) -> Unit,
  onToggleKeep: (Station) -> Unit,
  onToggleAtmosphere: () -> Unit,
  onDealFreshBoard: () -> Unit,
  onSurpriseMe: () -> Unit,
  onRefresh: () -> Unit,
  onTogglePlayPause: () -> Unit,
) {
  val ew = LocalElsewhereColors.current
  val visible = uiState.visibleStations
  val activeId = roomState.station?.uuid
  val seeking = uiState.searchQuery.trim().length >= 2
  val resumeStation = uiState.resumeStation?.takeIf { activeId == null }
  val arrivalStation = resumeStation ?: uiState.arrivalStation
  val resumesPlayer = arrivalResumesPlayer(roomState)
  val onLand: () -> Unit = {
    if (resumesPlayer) {
      onTogglePlayPause()
    } else {
      val target = arrivalStation ?: visible.firstOrNull()
      if (target != null) onTuneStation(target)
    }
  }
  val recentlyPlayed = recentlyPlayedStations(uiState.recentStations, roomState)

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val isBookSpread = maxWidth >= 680.dp && maxHeight >= 500.dp

    if (isBookSpread) {
      Row(modifier = Modifier.fillMaxSize()) {
        // Left page · Tuning desk
        Column(
          modifier = Modifier
            .weight(0.45f)
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 8.dp),
        ) {
          ElsewhereSky(
            station = arrivalStation,
            roomState = roomState,
            searchQuery = uiState.searchQuery,
            keeperNotice = uiState.keeperNotice,
            onLand = onLand,
            onOpenDesk = onOpenDesk,
            onSurpriseMe = onSurpriseMe,
            onToggleAtmosphere = onToggleAtmosphere,
            keeperPokeTick = uiState.keeperPokeTick,
            isAskingKeeper = uiState.isAskingKeeper,
            onStartTour = onStartTour,
            onOpenAbout = onOpenAbout,
            onOpenKeeperSheet = onOpenKeeperSheet,
            onPokeKeeper = onPokeKeeper,
            canResume = resumeStation != null || resumesPlayer,
          )
          GatesBand(
            uiState = uiState,
            onSearchQueryChange = onSearchQueryChange,
            onToggleHour = onToggleHour,
            onClearCountry = onClearCountry,
            onClearLanguage = onClearLanguage,
            selectedState = uiState.selectedState,
            onClearState = onClearState,
            onOpenAtlas = onOpenAtlas,
          )
        }

        VerticalDivider(thickness = 1.dp, color = ew.rule)

        // Right page · Departures
        LazyColumn(
          modifier = Modifier
            .weight(0.55f)
            .fillMaxHeight()
            .padding(horizontal = 8.dp),
          contentPadding = PaddingValues(bottom = 24.dp),
        ) {
          if (uiState.tourStep != null) {
            item(key = "tour") {
              TourCard(
                step = uiState.tourStep,
                artistPick = ARTIST_CHIPS.firstOrNull(),
                genrePick = uiState.genres.firstOrNull(),
                onBoardArtist = { onOpenArtist(it.id) },
                onOpenGenre = { onOpenGenre(it.slug) },
                onStartListening = {
                  val target = arrivalStation ?: visible.firstOrNull()
                  if (target != null) onTuneStation(target)
                },
                onNext = onNextTourStep,
                onPrev = onPrevTourStep,
                onDismiss = onDismissTour,
              )
            }
          }
          recentlyPlayedItem(recentlyPlayed, onTuneStation)
          if (!seeking) {
            item(key = "artists") {
              HomeArtistStrip(
                artists = ARTIST_CHIPS,
                playingUuid = activeId,
                onSelectArtist = { onOpenArtist(it.id) },
              )
            }
            if (uiState.genres.isNotEmpty()) {
              item(key = "genres") {
                HomeGenreStrip(
                  genres = uiState.genres,
                  onSelectGenre = { onOpenGenre(it.slug) },
                )
              }
            }
          }
          departuresBoardItems(
            uiState = uiState,
            visible = visible,
            activeId = activeId,
            onDealFreshBoard = onDealFreshBoard,
            onRefresh = onRefresh,
            onTuneStation = onTuneStation,
            onToggleKeep = onToggleKeep,
          )
        }
      }
    } else {
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
      ) {
        item(key = "sky") {
          ElsewhereSky(
            station = arrivalStation,
            roomState = roomState,
            searchQuery = uiState.searchQuery,
            keeperNotice = uiState.keeperNotice,
            onLand = onLand,
            onOpenDesk = onOpenDesk,
            onSurpriseMe = onSurpriseMe,
            onToggleAtmosphere = onToggleAtmosphere,
            keeperPokeTick = uiState.keeperPokeTick,
            isAskingKeeper = uiState.isAskingKeeper,
            onStartTour = onStartTour,
            onOpenAbout = onOpenAbout,
            onOpenKeeperSheet = onOpenKeeperSheet,
            onPokeKeeper = onPokeKeeper,
            canResume = resumeStation != null || resumesPlayer,
          )
        }

        item(key = "gates") {
          GatesBand(
            uiState = uiState,
            onSearchQueryChange = onSearchQueryChange,
            onToggleHour = onToggleHour,
            onClearCountry = onClearCountry,
            onClearLanguage = onClearLanguage,
            selectedState = uiState.selectedState,
            onClearState = onClearState,
            onOpenAtlas = onOpenAtlas,
          )
        }

        if (uiState.tourStep != null) {
          item(key = "tour") {
            TourCard(
              step = uiState.tourStep,
              artistPick = ARTIST_CHIPS.firstOrNull(),
              genrePick = uiState.genres.firstOrNull(),
              onBoardArtist = { onOpenArtist(it.id) },
              onOpenGenre = { onOpenGenre(it.slug) },
              onStartListening = {
                val target = arrivalStation ?: visible.firstOrNull()
                if (target != null) onTuneStation(target)
              },
              onNext = onNextTourStep,
              onPrev = onPrevTourStep,
              onDismiss = onDismissTour,
            )
          }
        }

        recentlyPlayedItem(recentlyPlayed, onTuneStation)
        if (!seeking) {
          item(key = "artists") {
            HomeArtistStrip(
              artists = ARTIST_CHIPS,
              playingUuid = activeId,
              onSelectArtist = { onOpenArtist(it.id) },
            )
          }
          if (uiState.genres.isNotEmpty()) {
            item(key = "genres") {
              HomeGenreStrip(
                genres = uiState.genres,
                onSelectGenre = { onOpenGenre(it.slug) },
              )
            }
          }
        }

        departuresBoardItems(
          uiState = uiState,
          visible = visible,
          activeId = activeId,
          onDealFreshBoard = onDealFreshBoard,
          onRefresh = onRefresh,
          onTuneStation = onTuneStation,
          onToggleKeep = onToggleKeep,
        )
      }
    }
  }
}

/** The arrival button shows the station paused in the player: it resumes that stream instead of reloading it. */
internal fun arrivalResumesPlayer(room: RoomState): Boolean =
  room.station != null && room.signal == SignalState.PAUSED

internal fun recentlyPlayedStations(recent: List<Station>, room: RoomState): List<Station> =
  when (room.signal) {
    SignalState.LIVE, SignalState.BUFFERING -> recent.filterNot { it.uuid == room.station?.uuid }
    else -> recent
  }

private fun LazyListScope.recentlyPlayedItem(stations: List<Station>, onTuneStation: (Station) -> Unit) {
  if (stations.isEmpty()) return
  item(key = "recently-played") {
    val ew = LocalElsewhereColors.current
    Column(
      modifier = Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(
        text = "Recently played",
        style = MaterialTheme.typography.labelSmall,
        color = ew.foil,
        modifier = Modifier.padding(horizontal = 16.dp),
      )
      LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        items(stations, key = { it.uuid }) { station ->
          Row(
            modifier = Modifier
              .width(184.dp)
              .border(1.dp, ew.rule)
              .background(ew.hide)
              .clickable { onTuneStation(station) }
              .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            StationPlate(faviconUrl = station.favicon, size = 32.dp)
            Column {
              Text(
                text = station.name,
                style = MaterialTheme.typography.bodySmall,
                color = ew.bone,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = station.placeLabel,
                style = MaterialTheme.typography.labelSmall,
                color = ew.dust,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun GatesBand(
  uiState: HallUiState,
  onSearchQueryChange: (String) -> Unit,
  onToggleHour: (HourBucket) -> Unit,
  onClearCountry: () -> Unit,
  onClearLanguage: () -> Unit = {},
  selectedState: String? = null,
  onClearState: () -> Unit = {},
  onOpenAtlas: () -> Unit,
) {
  val ew = LocalElsewhereColors.current
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .background(ew.ink)
      .padding(horizontal = 16.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      SquareSearchField(
        value = uiState.searchQuery,
        onValueChange = onSearchQueryChange,
        placeholder = "Search places, sounds, stations…",
        isBusy = uiState.isSearching,
        modifier = Modifier.weight(1f),
      )
      Box(
        modifier = Modifier
          .height(48.dp)
          .border(1.dp, ew.foilLine)
          .clickable(onClick = onOpenAtlas)
          .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = "ATLAS →",
          style = MaterialTheme.typography.labelMedium,
          color = ew.bone,
        )
      }
    }

    if (uiState.selectedCountry != null || uiState.selectedLanguage != null || selectedState != null) {
      Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (uiState.selectedCountry != null) {
          Row(
            modifier = Modifier
              .border(1.dp, ew.foilLine)
              .background(ew.foilWash)
              .clickable(onClick = onClearCountry)
              .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = uiState.selectedCountry.uppercase(),
              style = MaterialTheme.typography.labelSmall,
              color = ew.foil,
            )
            Text(
              text = "×",
              style = MaterialTheme.typography.labelSmall,
              color = ew.dust,
            )
          }
        }
        if (uiState.selectedLanguage != null) {
          Row(
            modifier = Modifier
              .border(1.dp, ew.etherLine)
              .background(ew.ether.copy(alpha = 0.12f))
              .clickable(onClick = onClearLanguage)
              .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = uiState.selectedLanguage.uppercase(),
              style = MaterialTheme.typography.labelSmall,
              color = ew.ether,
            )
            Text(
              text = "×",
              style = MaterialTheme.typography.labelSmall,
              color = ew.dust,
            )
          }
        }
        if (selectedState != null) {
          Box(
            modifier = Modifier
              .border(1.dp, ew.etherLine)
              .background(ew.ether.copy(alpha = 0.12f))
              .clickable(onClick = onClearState)
              .padding(horizontal = 10.dp, vertical = 7.dp),
          ) {
            Text(
              text = "${selectedState.uppercase()} ×",
              style = MaterialTheme.typography.labelSmall,
              color = ew.ether,
            )
          }
        }
      }
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(
        text = "CHOOSE AN HOUR",
        style = MaterialTheme.typography.labelSmall,
        color = ew.dust,
      )
      CompactHourRail(
        selectedHour = uiState.selectedHour,
        onToggleHour = onToggleHour,
      )
    }
  }
  HorizontalDivider(thickness = 1.dp, color = ew.rule)
}

private fun LazyListScope.departuresBoardItems(
  uiState: HallUiState,
  visible: List<Station>,
  activeId: String?,
  onDealFreshBoard: () -> Unit,
  onRefresh: () -> Unit,
  onTuneStation: (Station) -> Unit,
  onToggleKeep: (Station) -> Unit,
) {
  item(key = "board_head") {
    val ew = LocalElsewhereColors.current
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        FlipBoard(
          text = "DEPARTURES",
          cellWidth = 14.dp,
          cellHeight = 22.dp,
          fontSize = 13.sp,
          textColor = ew.foil,
          borderColor = ew.rule,
          maxChars = 12,
        )
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Box(
            modifier = Modifier
              .size(7.dp)
              .background(ew.ether),
          )
          Text(
            text = "${visible.size} LIVE NOW",
            style = MaterialTheme.typography.labelSmall,
            color = ew.dust,
          )
        }
        Box(
          modifier = Modifier
            .border(1.dp, ew.rule)
            .clickable(onClick = onDealFreshBoard)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        ) {
          Text(
            text = "FRESH",
            style = MaterialTheme.typography.labelSmall,
            color = ew.dust,
          )
        }
      }
    }
    HorizontalDivider(thickness = 1.dp, color = ew.rule)
  }

  when {
    uiState.isLoading && uiState.catalogStations.isEmpty() -> {
      item(key = "loading") {
        val ew = LocalElsewhereColors.current
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          CircularProgressIndicator(color = ew.foil, strokeWidth = 2.dp)
          Text(
            text = "Checking the departures board…",
            fontFamily = NewsreaderFamily,
            fontStyle = FontStyle.Italic,
            fontSize = 16.sp,
            color = ew.dust,
          )
        }
      }
    }

    uiState.errorMessage != null && uiState.catalogStations.isEmpty() -> {
      item(key = "error") {
        val ew = LocalElsewhereColors.current
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(
            text = uiState.errorMessage,
            fontFamily = NewsreaderFamily,
            fontStyle = FontStyle.Italic,
            fontSize = 17.sp,
            color = ew.bone,
          )
          Box(
            modifier = Modifier
              .border(1.dp, ew.foilLine)
              .clickable(onClick = onRefresh)
              .padding(horizontal = 14.dp, vertical = 10.dp),
          ) {
            Text(
              text = "TRY AGAIN",
              style = MaterialTheme.typography.labelMedium,
              color = ew.foil,
            )
          }
        }
      }
    }

    visible.isEmpty() -> {
      item(key = "empty") {
        val ew = LocalElsewhereColors.current
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = "No departures from this gate.",
            fontFamily = NewsreaderFamily,
            fontStyle = FontStyle.Italic,
            fontSize = 18.sp,
            color = ew.bone,
          )
          Text(
            text = "Clear your hour or search to bring the board back.",
            style = MaterialTheme.typography.bodySmall,
            color = ew.dust,
          )
        }
      }
    }

    else -> {
      items(visible, key = { it.uuid }) { station ->
        DepartureRow(
          station = station,
          isActive = station.uuid == activeId,
          isKept = station.uuid in uiState.keptIds,
          onClick = { onTuneStation(station) },
          onToggleKeep = { onToggleKeep(station) },
        )
      }
    }
  }
}

@Composable
private fun DepartureRow(
  station: Station,
  isActive: Boolean,
  isKept: Boolean,
  onClick: () -> Unit,
  onToggleKeep: () -> Unit,
) {
  val ew = LocalElsewhereColors.current
  val solar = station.solarSky()
  val hourColor = when (solar?.bucket) {
    HourBucket.DAWN -> ew.hourDawn
    HourBucket.MIDDAY -> ew.hourMidday
    HourBucket.DUSK -> ew.hourDusk
    HourBucket.NIGHT -> ew.hourNight
    null -> ew.dust
  }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .background(if (isActive) ew.hide else ew.ink)
      .clickable(onClick = onClick),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 11.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      StationPlate(faviconUrl = station.favicon, size = 44.dp)
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
          text = station.name,
          style = MaterialTheme.typography.titleSmall,
          color = if (isActive) ew.lacquerText else ew.bone,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = station.placeLabel,
          style = MaterialTheme.typography.bodySmall,
          color = ew.dust,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (solar != null) {
        Spacer(modifier = Modifier.width(8.dp))
        FlipBoard(
          text = solar.clock,
          cellWidth = 11.dp,
          cellHeight = 18.dp,
          fontSize = 10.sp,
          textColor = hourColor,
          borderColor = ew.rule,
          tileBg = ew.leather,
          maxChars = 5,
        )
      }
      IconButton(onClick = onToggleKeep) {
        Icon(
          imageVector = if (isKept) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
          contentDescription = if (isKept) "Un-keep ${station.name}" else "Keep ${station.name}",
          tint = if (isKept) ew.lacquer else ew.dust,
          modifier = Modifier.size(18.dp),
        )
      }
    }
    HorizontalDivider(thickness = 1.dp, color = ew.rule)
  }
}

@Composable
private fun FreshStampToast(
  toast: StampToast,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val ew = LocalElsewhereColors.current
  Column(
    modifier = modifier
      .widthIn(min = 240.dp, max = 300.dp)
      .background(ew.leather)
      .border(1.dp, ew.rule)
      .clickable(onClick = onClick),
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(2.dp)
        .background(ew.foil),
    )
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text(
        text = "PASSPORT STAMPED",
        style = MaterialTheme.typography.labelSmall,
        color = ew.foil,
      )
      Text(
        text = toast.city,
        fontFamily = NewsreaderFamily,
        fontStyle = FontStyle.Italic,
        fontSize = 22.sp,
        lineHeight = 24.sp,
        color = ew.bone,
      )
      Text(
        text = "Stamped. ${toast.city} is in your passport now.",
        fontFamily = NewsreaderFamily,
        fontStyle = FontStyle.Italic,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        color = ew.dust,
      )
    }
  }
}

@Composable
private fun PlayerDock(
  roomState: RoomState,
  isStamped: Boolean,
  isKept: Boolean,
  includeBottomNavPadding: Boolean,
  onTogglePlayPause: () -> Unit,
  onToggleKeep: () -> Unit,
  onHopStation: (Int) -> Unit,
  onStartSleepTimer: (Int) -> Unit,
  onCancelSleepTimer: () -> Unit,
  onOpenPassport: () -> Unit,
  onOpenCastPicker: () -> Unit,
  onOpenDesk: () -> Unit,
  onRetryPlayback: () -> Unit = {},
  onTryNextStation: () -> Unit = {},
) {
  val station = roomState.station ?: return
  val ew = LocalElsewhereColors.current
  var deckOpen by rememberSaveable { mutableStateOf(false) }
  val secondsLeft = (60 - roomState.listenSeconds).coerceAtLeast(0)

  val dockModifier = Modifier
    .fillMaxWidth()
    .background(ew.leather)
    .let { if (includeBottomNavPadding) it.navigationBarsPadding() else it }

  Column(modifier = dockModifier) {
    HorizontalDivider(thickness = 1.dp, color = ew.foilLine)

    // Expandable Deck (.rp-dock-deck)
    AnimatedVisibility(visible = deckOpen) {
      Column(modifier = Modifier.fillMaxWidth()) {
        // Transport Row: Back / Keep / Play / Next / Passport
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          DockCell(label = "BACK", isOn = false) {
            IconButton(onClick = { onHopStation(-1) }) {
              Icon(
                imageVector = Icons.Default.SkipPrevious,
                contentDescription = "Previous station",
                tint = ew.dust,
                modifier = Modifier.size(24.dp),
              )
            }
          }

          DockCell(label = if (isKept) "KEPT" else "KEEP", isOn = isKept) {
            IconButton(onClick = onToggleKeep) {
              Icon(
                imageVector = if (isKept) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                contentDescription = if (isKept) "Un-keep station" else "Keep station",
                tint = if (isKept) ew.foil else ew.dust,
                modifier = Modifier.size(22.dp),
              )
            }
          }

          DockCell(
            label = if (roomState.signal == SignalState.LIVE) "PAUSE" else "PLAY",
            isOn = roomState.signal == SignalState.LIVE,
          ) {
            Box(
              modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(ew.lacquer)
                .border(1.5.dp, ew.foil, CircleShape)
                .clickable(onClick = onTogglePlayPause),
              contentAlignment = Alignment.Center,
            ) {
              when (roomState.signal) {
                SignalState.BUFFERING -> CircularProgressIndicator(
                  modifier = Modifier.size(20.dp),
                  strokeWidth = 2.dp,
                  color = ew.onLacquer,
                )
                SignalState.LIVE -> Icon(
                  imageVector = Icons.Default.Pause,
                  contentDescription = "Pause",
                  tint = ew.onLacquer,
                  modifier = Modifier.size(24.dp),
                )
                else -> Icon(
                  imageVector = Icons.Default.PlayArrow,
                  contentDescription = "Play",
                  tint = ew.onLacquer,
                  modifier = Modifier.size(26.dp),
                )
              }
            }
          }

          DockCell(label = "NEXT", isOn = false) {
            IconButton(onClick = { onHopStation(+1) }) {
              Icon(
                imageVector = Icons.Default.SkipNext,
                contentDescription = "Next station",
                tint = ew.dust,
                modifier = Modifier.size(24.dp),
              )
            }
          }

          DockCell(label = "PASSPORT", isOn = isStamped) {
            StampCountdownRing(
              isStamped = isStamped,
              stampProgress = roomState.stampProgress,
              secondsLeft = secondsLeft,
              onClick = onOpenPassport,
            )
          }
        }

        HorizontalDivider(thickness = 1.dp, color = ew.rule)

        // Sleep Timer Row
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = if (roomState.sleepMinutesLeft != null) "SLEEP · ${roomState.sleepMinutesLeft}M" else "SLEEP",
            style = MaterialTheme.typography.labelSmall,
            color = if (roomState.sleepMinutesLeft != null) ew.foil else ew.dust,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SleepChip(
              label = "OFF",
              selected = roomState.sleepMinutesSelected == null,
              onClick = onCancelSleepTimer,
            )
            RadioPlayerController.SLEEP_CHOICES.forEach { minutes ->
              SleepChip(
                label = "${minutes}M",
                selected = roomState.sleepMinutesSelected == minutes,
                onClick = { onStartSleepTimer(minutes) },
              )
            }
          }
        }

        HorizontalDivider(thickness = 1.dp, color = ew.rule)
      }
    }

    if (roomState.signal == SignalState.ERROR && !roomState.isReconnecting) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .background(ew.leather),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = roomState.errorMessage ?: "Station unreachable",
            style = MaterialTheme.typography.bodySmall,
            color = ew.lacquerText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          Box(
            modifier = Modifier
              .border(1.dp, ew.rule)
              .background(ew.ink)
              .clickable(onClick = onRetryPlayback)
              .padding(horizontal = 9.dp, vertical = 5.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = "RETRY",
              style = MaterialTheme.typography.labelSmall,
              color = ew.bone,
            )
          }
          Box(
            modifier = Modifier
              .border(1.dp, ew.foilLine)
              .background(ew.foilWash)
              .clickable(onClick = onTryNextStation)
              .padding(horizontal = 9.dp, vertical = 5.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = "NEXT NEARBY →",
              style = MaterialTheme.typography.labelSmall,
              color = ew.foil,
            )
          }
        }
        HorizontalDivider(thickness = 1.dp, color = ew.rule)
      }
    }

    // Compact Dock Row (with horizontal swipe-to-hop)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .pointerInput(station.uuid) {
          var drag = 0f
          detectHorizontalDragGestures(
            onDragStart = { drag = 0f },
            onHorizontalDrag = { _, delta -> drag += delta },
            onDragEnd = {
              if (abs(drag) > 90f) {
                if (drag < 0f) onHopStation(+1) else onHopStation(-1)
              }
            },
          )
        }
        .padding(horizontal = 16.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(modifier = Modifier.clickable(onClick = onOpenDesk)) {
        StationPlate(faviconUrl = station.favicon, size = 44.dp)
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column(
        modifier = Modifier
          .weight(1f)
          .clickable(onClick = onOpenDesk),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          if (roomState.signal == SignalState.LIVE) {
            Box(
              modifier = Modifier
                .size(6.dp)
                .background(ew.ether),
            )
          }
          Text(
            text = station.name,
            style = MaterialTheme.typography.titleSmall,
            color = ew.bone,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        val telemetry = buildString {
          if (roomState.castDeviceName != null) {
            append("ON ${roomState.castDeviceName.uppercase()} · ")
          }
          append(station.primaryCity.uppercase())
          roomState.sleepMinutesLeft?.let { append(" · SLEEP ${it}M") }
        }
        Text(
          text = telemetry,
          style = MaterialTheme.typography.labelSmall,
          color = when {
            roomState.castDeviceName != null -> ew.ether
            roomState.sleepMinutesLeft != null -> ew.foil
            else -> ew.dust
          },
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        val trackLine = when {
          roomState.isReconnecting -> "Reconnecting to ${station.primaryCity}…"
          roomState.signal == SignalState.BUFFERING -> "Tuning into ${station.primaryCity}…"
          roomState.signal == SignalState.ERROR -> roomState.errorMessage ?: "Signal lost"
          roomState.signal == SignalState.PAUSED -> "Paused. I’ll keep your place."
          roomState.signal == SignalState.LIVE -> roomState.nowPlayingTitle ?: "Live from ${station.primaryCity}. No track title from this station."
          else -> station.placeLabel
        }
        Text(
          text = trackLine,
          style = MaterialTheme.typography.bodySmall,
          color = if (roomState.signal == SignalState.ERROR) ew.lacquerText else ew.dust,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (roomState.castStatus != CastStatus.OFF) {
        Spacer(modifier = Modifier.width(6.dp))
        val castConnected = roomState.castStatus == CastStatus.CONNECTED
        Box(
          modifier = Modifier
            .size(40.dp)
            .border(1.dp, if (castConnected) ew.etherLine else ew.rule)
            .background(if (castConnected) ew.ether.copy(alpha = 0.14f) else ew.ink)
            .clickable(onClick = onOpenCastPicker),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = if (castConnected) Icons.Default.CastConnected else Icons.Default.Cast,
            contentDescription = if (castConnected) "Cast connected to speaker" else "Cast to speaker",
            tint = when (roomState.castStatus) {
              CastStatus.CONNECTED -> ew.ether
              CastStatus.AVAILABLE -> ew.foil
              else -> ew.dust
            },
            modifier = Modifier.size(20.dp),
          )
        }
      }
      Spacer(modifier = Modifier.width(8.dp))
      StampPlayDisc(
        signal = roomState.signal,
        isStamped = isStamped,
        stampProgress = roomState.stampProgress,
        onClick = onTogglePlayPause,
      )
      IconButton(onClick = { deckOpen = !deckOpen }) {
        Icon(
          imageVector = if (deckOpen) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,
          contentDescription = if (deckOpen) "Close player controls" else "Open player controls",
          tint = if (deckOpen) ew.foil else ew.dust,
        )
      }
    }
  }
}

@Composable
private fun DockCell(
  label: String,
  isOn: Boolean,
  content: @Composable () -> Unit,
) {
  val ew = LocalElsewhereColors.current
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    content()
    Text(
      text = label,
      fontFamily = AzeretMonoFamily,
      fontSize = 10.sp,
      letterSpacing = 1.2.sp,
      color = if (isOn) ew.foil else ew.dust,
    )
  }
}

@Composable
private fun SleepChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
) {
  val ew = LocalElsewhereColors.current
  Box(
    modifier = Modifier
      .border(1.dp, if (selected) ew.foil else ew.rule)
      .background(if (selected) ew.foilWash else ew.ink)
      .clickable(onClick = onClick)
      .padding(horizontal = 10.dp, vertical = 6.dp),
  ) {
    Text(
      text = label,
      fontFamily = AzeretMonoFamily,
      fontSize = 10.sp,
      letterSpacing = 1.2.sp,
      color = if (selected) ew.foil else ew.dust,
    )
  }
}

@Composable
private fun DeskOverlay(
  roomState: RoomState,
  isStamped: Boolean,
  keeperPostcard: KeeperPostcard?,
  isLoadingPostcard: Boolean,
  keeperHistory: List<KeeperExchange>,
  isAskingKeeper: Boolean,
  onClose: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onStop: () -> Unit,
  onShareTicket: () -> Unit,
  onAnotherPostcard: () -> Unit,
  onAskKeeper: (String) -> Unit,
  onOpenCastPicker: () -> Unit,
  nearbyStations: List<Station> = emptyList(),
  onTuneStation: (Station) -> Unit = {},
) {
  val station = roomState.station ?: return
  val ew = LocalElsewhereColors.current
  val solar = station.solarSky()
  var questionDraft by remember(station.uuid) { mutableStateOf("") }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(ew.ink)
      .verticalScroll(rememberScrollState())
      .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "THE DESK",
        style = MaterialTheme.typography.labelMedium,
        color = ew.foil,
      )
      Box(
        modifier = Modifier
          .border(1.dp, ew.rule)
          .clickable(onClick = onClose)
          .padding(horizontal = 10.dp, vertical = 7.dp),
      ) {
        Text(
          text = "CLOSE ×",
          style = MaterialTheme.typography.labelSmall,
          color = ew.dust,
        )
      }
    }

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Image(
        painter = painterResource(R.drawable.keeper_listening),
        contentDescription = "The Keeper at the Desk",
        modifier = Modifier.size(64.dp),
        contentScale = ContentScale.Fit,
      )
      Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
          text = "YOU ARE NOT HERE",
          style = MaterialTheme.typography.labelSmall,
          color = ew.foil,
        )
        Text(
          text = if (isStamped) {
            "Stamped. ${station.primaryCity} is in your passport now."
          } else {
            val remaining = (60 - roomState.listenSeconds).coerceAtLeast(1)
            "Stay ${remaining}s more and I’ll stamp ${station.primaryCity}."
          },
          fontFamily = NewsreaderFamily,
          fontStyle = FontStyle.Italic,
          fontSize = 15.sp,
          color = ew.dust,
        )
      }
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(
        text = station.primaryCity,
        fontFamily = NewsreaderFamily,
        fontStyle = FontStyle.Italic,
        fontSize = 38.sp,
        lineHeight = 40.sp,
        color = ew.bone,
      )
      Text(
        text = station.name,
        style = MaterialTheme.typography.titleMedium,
        color = ew.foil,
      )
    }

    // On air box: strict honesty — never invent ICY titles
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .background(ew.leather)
        .border(1.dp, ew.foilLine)
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "ON AIR",
          style = MaterialTheme.typography.labelSmall,
          color = ew.foil,
        )
        Text(
          text = "SENT BY THE STATION",
          style = MaterialTheme.typography.labelSmall,
          color = ew.dust,
        )
      }
      Text(
        text = roomState.nowPlayingTitle ?: "Station did not send a track title",
        style = MaterialTheme.typography.bodyLarge,
        color = if (roomState.nowPlayingTitle != null) ew.bone else ew.dust,
      )
    }

    // Boarding pass hairline table
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .border(1.dp, ew.rule),
    ) {
      BoardingPassRow("TO", station.placeLabel)
      HorizontalDivider(thickness = 1.dp, color = ew.rule)
      BoardingPassRow(
        "LOCAL",
        solar?.let { "${it.clock} · ${it.bucket.label}" } ?: "Hour unknown",
      )
      HorizontalDivider(thickness = 1.dp, color = ew.rule)
      BoardingPassRow(
        "SIGNAL",
        listOfNotNull(
          when (roomState.signal) {
            SignalState.LIVE -> "On air"
            SignalState.BUFFERING -> "Tuning"
            SignalState.PAUSED -> "Paused"
            SignalState.ERROR -> "Signal lost"
            SignalState.IDLE -> "Idle"
          },
          station.codec?.uppercase()?.takeIf { it.isNotBlank() },
          station.bitrate.takeIf { it > 0 }?.let { "$it kbps" },
        ).joinToString(" · "),
      )
      HorizontalDivider(thickness = 1.dp, color = ew.rule)
      BoardingPassRow(
        "ABOARD",
        if (isStamped) "Stamped" else "${roomState.listenSeconds}s / 60s",
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Box(
        modifier = Modifier
          .weight(1f)
          .background(ew.lacquer)
          .clickable(onClick = onTogglePlayPause)
          .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = if (roomState.signal == SignalState.LIVE) "PAUSE" else "LISTEN LIVE",
          style = MaterialTheme.typography.labelLarge,
          color = ew.onLacquer,
        )
      }

      // A status, not a toggle: stamps are only earned by a minute of listening.
      Box(
        modifier = Modifier
          .border(1.dp, if (isStamped) ew.foilLine else ew.rule)
          .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = if (isStamped) "STAMPED" else "STAMP · ${(60 - roomState.listenSeconds).coerceAtLeast(0)}S",
          style = MaterialTheme.typography.labelLarge,
          color = if (isStamped) ew.foil else ew.dust,
        )
      }

      Box(
        modifier = Modifier
          .border(1.dp, ew.rule)
          .clickable(onClick = onStop)
          .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = "STOP",
          style = MaterialTheme.typography.labelLarge,
          color = ew.dust,
        )
      }
    }

    // 1. Send a Ticket
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .border(1.dp, ew.foilLine)
        .clickable(onClick = onShareTicket)
        .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "SEND A TICKET →",
          style = MaterialTheme.typography.labelLarge,
          color = ew.foil,
        )
        Text(
          text = "elsewheremusic.com/t/…",
          fontFamily = AzeretMonoFamily,
          fontSize = 10.sp,
          color = ew.dust,
        )
      }
    }

    // Google Cast / Speaker row
    if (roomState.castStatus != CastStatus.OFF) {
      val castConnected = roomState.castStatus == CastStatus.CONNECTED
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, if (castConnected) ew.etherLine else ew.rule)
          .background(if (castConnected) ew.ether.copy(alpha = 0.10f) else ew.ink)
          .clickable(onClick = onOpenCastPicker)
          .padding(horizontal = 14.dp, vertical = 12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = if (castConnected && roomState.castDeviceName != null) {
              "CASTING ON ${roomState.castDeviceName.uppercase()}"
            } else {
              "CAST TO SPEAKER"
            },
            style = MaterialTheme.typography.labelLarge,
            color = if (castConnected) ew.ether else ew.foil,
          )
          Icon(
            imageVector = if (castConnected) Icons.Default.CastConnected else Icons.Default.Cast,
            contentDescription = null,
            tint = if (castConnected) ew.ether else ew.dust,
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }

    // Nearby stations strip
    if (nearbyStations.isNotEmpty()) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = "NEARBY STATIONS",
          style = MaterialTheme.typography.labelSmall,
          color = ew.foil,
        )
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          nearbyStations.forEach { candidate ->
            val distanceLabel = if (
              station.latitude != null &&
              station.longitude != null &&
              candidate.latitude != null &&
              candidate.longitude != null
            ) {
              formatDistanceLabel(
                distanceKm(
                  station.latitude,
                  station.longitude,
                  candidate.latitude,
                  candidate.longitude,
                ),
              ).takeIf { it.isNotBlank() }
            } else {
              null
            }
            Column(
              modifier = Modifier
                .width(168.dp)
                .border(1.dp, ew.rule)
                .background(ew.leather)
                .clickable { onTuneStation(candidate) }
                .padding(10.dp),
              verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
              Text(
                text = candidate.name,
                fontFamily = NewsreaderFamily,
                fontStyle = FontStyle.Italic,
                fontSize = 13.sp,
                color = ew.bone,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              candidate.localityLabel?.let { locality ->
                Text(
                  text = locality,
                  fontFamily = SchibstedGroteskFamily,
                  fontSize = 12.sp,
                  color = ew.dust,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Text(
                text = distanceLabel ?: candidate.placeLabel,
                fontFamily = AzeretMonoFamily,
                fontSize = 10.sp,
                color = if (distanceLabel != null) ew.foil else ew.dust,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }

    // 2. Postcards from <City> (warm paper, strictly labeled as Keeper's notebook)
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .background(ew.passportPaper)
        .border(1.dp, ew.passportPaperEdge)
        .padding(3.dp),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, ew.passportPaperEdge)
          .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = "POSTCARDS FROM ${station.primaryCity.uppercase()}",
          fontFamily = AzeretMonoFamily,
          fontSize = 10.sp,
          letterSpacing = 1.4.sp,
          color = ew.passportInk1,
        )
        Text(
          text = "OUT OF MY NOTEBOOK · NOT THE STATION’S WORD",
          fontFamily = AzeretMonoFamily,
          fontSize = 10.sp,
          letterSpacing = 1.1.sp,
          color = ew.passportInk2,
        )
        Text(
          text = when {
            isLoadingPostcard -> "Reading up on ${station.primaryCity}…"
            keeperPostcard != null -> keeperPostcard.fact
            else -> "No postcards from ${station.primaryCity} yet. Ask me something and I’ll go looking."
          },
          fontFamily = NewsreaderFamily,
          fontStyle = FontStyle.Italic,
          fontSize = 16.sp,
          lineHeight = 22.sp,
          color = ew.passportInk0,
        )
        Box(
          modifier = Modifier
            .border(1.dp, ew.passportInk1.copy(alpha = 0.45f))
            .clickable(enabled = !isLoadingPostcard, onClick = onAnotherPostcard)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        ) {
          Text(
            text = "ANOTHER POSTCARD",
            fontFamily = AzeretMonoFamily,
            fontSize = 10.sp,
            letterSpacing = 1.2.sp,
            color = ew.passportInk1,
          )
        }
      }
    }

    // 3. Ask the Keeper
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .border(1.dp, ew.rule)
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = "ASK THE KEEPER",
        style = MaterialTheme.typography.labelSmall,
        color = ew.foil,
      )

      val quickPrompts = listOf(
        "Where is this?",
        "What’s playing?",
        "Tell me about ${station.primaryCity}",
      )
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        quickPrompts.forEach { prompt ->
          Box(
            modifier = Modifier
              .border(1.dp, ew.foilLine)
              .clickable(enabled = !isAskingKeeper) { onAskKeeper(prompt) }
              .padding(horizontal = 10.dp, vertical = 7.dp),
          ) {
            Text(
              text = prompt,
              fontFamily = NewsreaderFamily,
              fontStyle = FontStyle.Italic,
              fontSize = 13.sp,
              color = ew.bone,
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .background(ew.ink)
            .border(1.dp, ew.foilLine)
            .padding(horizontal = 12.dp),
          contentAlignment = Alignment.CenterStart,
        ) {
          if (questionDraft.isEmpty()) {
            Text(
              text = "Ask me: where, when, who…",
              fontFamily = NewsreaderFamily,
              fontStyle = FontStyle.Italic,
              fontSize = 15.sp,
              color = ew.dust,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          BasicTextField(
            value = questionDraft,
            onValueChange = { questionDraft = it },
            singleLine = true,
            textStyle = TextStyle(
              fontFamily = SchibstedGroteskFamily,
              fontSize = 15.sp,
              color = ew.bone,
            ),
            cursorBrush = SolidColor(ew.foil),
            modifier = Modifier.fillMaxWidth(),
          )
        }
        Box(
          modifier = Modifier
            .height(48.dp)
            .border(1.dp, ew.foilLine)
            .background(ew.leather)
            .clickable(enabled = !isAskingKeeper && questionDraft.isNotBlank()) {
              val q = questionDraft
              questionDraft = ""
              onAskKeeper(q)
            }
            .padding(horizontal = 14.dp),
          contentAlignment = Alignment.Center,
        ) {
          if (isAskingKeeper) {
            CircularProgressIndicator(
              modifier = Modifier.size(16.dp),
              strokeWidth = 2.dp,
              color = ew.foil,
            )
          } else {
            Text(
              text = "ASK",
              style = MaterialTheme.typography.labelMedium,
              color = ew.foil,
            )
          }
        }
      }

      keeperHistory.forEach { exchange ->
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .background(ew.leather)
            .border(1.dp, ew.rule)
            .padding(10.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = exchange.question,
            style = MaterialTheme.typography.labelSmall,
            color = ew.dust,
          )
          if (exchange.fromNotebook) {
            Text(
              text = "OUT OF MY NOTEBOOK · NOT THE STATION’S WORD",
              fontFamily = AzeretMonoFamily,
              fontSize = 10.sp,
              letterSpacing = 1.0.sp,
              color = ew.foil,
            )
          }
          Text(
            text = exchange.answer,
            fontFamily = NewsreaderFamily,
            fontStyle = FontStyle.Italic,
            fontSize = 15.sp,
            lineHeight = 20.sp,
            color = ew.bone,
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(8.dp))
  }
}

@Composable
private fun BoardingPassRow(label: String, value: String) {
  val ew = LocalElsewhereColors.current
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 12.dp, vertical = 10.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = ew.dust,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.bodyMedium,
      color = ew.bone,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
fun AtlasOverlay(
  countries: List<CountryItem>,
  selectedCountry: String?,
  countryStations: List<Station> = emptyList(),
  availableLanguages: List<Pair<String, Int>> = emptyList(),
  selectedLanguage: String? = null,
  availableStates: List<Pair<String, Int>> = emptyList(),
  selectedState: String? = null,
  isLoading: Boolean,
  isLoadingCountry: Boolean = false,
  countryError: String? = null,
  activeStationId: String? = null,
  keptIds: Set<String> = emptySet(),
  onSelectCountry: (String?) -> Unit,
  onSelectLanguage: (String?) -> Unit = {},
  onSelectState: (String?) -> Unit = {},
  onTuneStation: (Station) -> Unit = {},
  onToggleKeep: (Station) -> Unit = {},
  onClose: () -> Unit,
) {
  val ew = LocalElsewhereColors.current
  var filter by remember { mutableStateOf("") }
  var stationFilter by remember(selectedCountry) { mutableStateOf("") }
  val filtered = remember(countries, filter) {
    val q = filter.trim()
    if (q.isBlank()) countries else countries.filter {
      it.name.contains(q, ignoreCase = true) || it.isoCode.contains(q, ignoreCase = true)
    }
  }
  val filteredCountryStations = remember(countryStations, stationFilter) {
    val q = stationFilter.trim()
    if (q.isBlank()) countryStations else countryStations.filter {
      it.name.contains(q, ignoreCase = true) ||
        it.placeLabel.contains(q, ignoreCase = true) ||
        it.language.orEmpty().contains(q, ignoreCase = true) ||
        it.tags.orEmpty().contains(q, ignoreCase = true)
    }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(ew.ink),
  ) {
    if (selectedCountry != null) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier = Modifier
              .border(1.dp, ew.foilLine)
              .clickable { onSelectCountry(null) }
              .padding(horizontal = 10.dp, vertical = 7.dp),
          ) {
            Text(
              text = "← ALL COUNTRIES",
              style = MaterialTheme.typography.labelSmall,
              color = ew.foil,
            )
          }
          Box(
            modifier = Modifier
              .border(1.dp, ew.rule)
              .clickable(onClick = onClose)
              .padding(horizontal = 10.dp, vertical = 7.dp),
          ) {
            Text(
              text = "CLOSE ×",
              style = MaterialTheme.typography.labelSmall,
              color = ew.dust,
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = selectedCountry,
            fontFamily = NewsreaderFamily,
            fontStyle = FontStyle.Italic,
            fontSize = 26.sp,
            color = ew.bone,
            modifier = Modifier.weight(1f),
          )
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            if (isLoadingCountry) {
              CircularProgressIndicator(
                color = ew.foil,
                strokeWidth = 1.5.dp,
                modifier = Modifier.size(14.dp),
              )
            }
            Text(
              text = "${filteredCountryStations.size} LIVE",
              style = MaterialTheme.typography.labelSmall,
              color = ew.ether,
            )
          }
        }

        if (availableLanguages.isNotEmpty()) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            val allSelected = selectedLanguage == null
            Box(
              modifier = Modifier
                .border(1.dp, if (allSelected) ew.foil else ew.rule)
                .background(if (allSelected) ew.foilWash else ew.leather)
                .clickable { onSelectLanguage(null) }
                .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
              Text(
                text = "ALL LANGUAGES",
                style = MaterialTheme.typography.labelSmall,
                color = if (allSelected) ew.foil else ew.dust,
              )
            }
            availableLanguages.forEach { (lang, count) ->
              val isSelected = selectedLanguage.equals(lang, ignoreCase = true)
              Box(
                modifier = Modifier
                  .border(1.dp, if (isSelected) ew.foil else ew.rule)
                  .background(if (isSelected) ew.foilWash else ew.leather)
                  .clickable { onSelectLanguage(lang) }
                  .padding(horizontal = 10.dp, vertical = 6.dp),
              ) {
                Text(
                  text = "${lang.uppercase()} · $count",
                  style = MaterialTheme.typography.labelSmall,
                  color = if (isSelected) ew.foil else ew.bone,
                )
              }
            }
          }
        }

        if (availableStates.isNotEmpty()) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            val allRegionsSelected = selectedState == null
            Box(
              modifier = Modifier
                .border(1.dp, if (allRegionsSelected) ew.foil else ew.rule)
                .background(if (allRegionsSelected) ew.foilWash else ew.leather)
                .clickable { onSelectState(null) }
                .padding(horizontal = 9.dp, vertical = 5.dp),
            ) {
              Text(
                text = "ALL REGIONS",
                style = MaterialTheme.typography.labelSmall,
                color = if (allRegionsSelected) ew.foil else ew.dust,
              )
            }
            availableStates.forEach { (state, count) ->
              val isSelected = selectedState.equals(state, ignoreCase = true)
              Box(
                modifier = Modifier
                  .border(1.dp, if (isSelected) ew.foil else ew.rule)
                  .background(if (isSelected) ew.foilWash else ew.leather)
                  .clickable { onSelectState(state) }
                  .padding(horizontal = 9.dp, vertical = 5.dp),
              ) {
                Text(
                  text = "${state.uppercase()} · $count",
                  style = MaterialTheme.typography.labelSmall,
                  color = if (isSelected) ew.foil else ew.bone,
                )
              }
            }
          }
        }

        SquareSearchField(
          value = stationFilter,
          onValueChange = { stationFilter = it },
          placeholder = "Filter stations in $selectedCountry…",
          isBusy = isLoadingCountry,
        )
      }

      HorizontalDivider(thickness = 1.dp, color = ew.rule)

      when {
        isLoadingCountry && filteredCountryStations.isEmpty() -> {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = ew.foil, strokeWidth = 2.dp)
          }
        }
        countryError != null && filteredCountryStations.isEmpty() -> {
          Box(
            modifier = Modifier
              .fillMaxSize()
              .padding(24.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = countryError,
              fontFamily = NewsreaderFamily,
              fontStyle = FontStyle.Italic,
              fontSize = 17.sp,
              color = ew.dust,
            )
          }
        }
        filteredCountryStations.isEmpty() -> {
          Box(
            modifier = Modifier
              .fillMaxSize()
              .padding(24.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = "No matching stations in $selectedCountry right now.",
              fontFamily = NewsreaderFamily,
              fontStyle = FontStyle.Italic,
              fontSize = 17.sp,
              color = ew.dust,
            )
          }
        }
        else -> {
          LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(filteredCountryStations, key = { it.uuid }) { station ->
              DepartureRow(
                station = station,
                isActive = station.uuid == activeStationId,
                isKept = station.uuid in keptIds,
                onClick = { onTuneStation(station) },
                onToggleKeep = { onToggleKeep(station) },
              )
            }
          }
        }
      }
      return@Column
    }

    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Image(
            painter = painterResource(R.drawable.keeper_atlas),
            contentDescription = null,
            modifier = Modifier.size(36.dp),
            contentScale = ContentScale.Fit,
          )
          FlipBoard(
            text = "ATLAS",
            cellWidth = 16.dp,
            cellHeight = 24.dp,
            fontSize = 14.sp,
            textColor = ew.foil,
            borderColor = ew.rule,
            maxChars = 8,
          )
        }
        Box(
          modifier = Modifier
            .border(1.dp, ew.rule)
            .clickable(onClick = onClose)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        ) {
          Text(
            text = "CLOSE ×",
            style = MaterialTheme.typography.labelSmall,
            color = ew.dust,
          )
        }
      }

      SquareSearchField(
        value = filter,
        onValueChange = { filter = it },
        placeholder = "Filter countries…",
        isBusy = false,
      )
    }

    HorizontalDivider(thickness = 1.dp, color = ew.rule)

    if (isLoading && countries.isEmpty()) {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = ew.foil, strokeWidth = 2.dp)
      }
    } else {
      LazyColumn(modifier = Modifier.fillMaxSize()) {
        items(filtered, key = { "${it.isoCode}-${it.name}" }) { country ->
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .background(ew.ink)
              .clickable { onSelectCountry(country.name) },
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 13.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Text(
                  text = country.isoCode.uppercase().ifBlank { "··" },
                  style = MaterialTheme.typography.labelMedium,
                  color = ew.foil,
                  modifier = Modifier.width(28.dp),
                )
                Text(
                  text = country.name,
                  fontFamily = NewsreaderFamily,
                  fontStyle = FontStyle.Italic,
                  fontSize = 19.sp,
                  color = ew.bone,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Text(
                text = "${country.stationcount}",
                style = MaterialTheme.typography.labelSmall,
                color = ew.dust,
              )
            }
            HorizontalDivider(thickness = 1.dp, color = ew.rule)
          }
        }
      }
    }
  }
}

@Composable
private fun PassportOverlay(
  stampedRecords: List<StampedStationRecord>,
  keptStations: List<Station>,
  keptIds: Set<String>,
  activeStationId: String?,
  onTuneStation: (Station) -> Unit,
  onToggleKeep: (Station) -> Unit,
  onClose: () -> Unit,
) {
  val ew = LocalElsewhereColors.current
  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(ew.ink),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Image(
            painter = painterResource(R.drawable.keeper_passport),
            contentDescription = null,
            modifier = Modifier.size(40.dp),
            contentScale = ContentScale.Fit,
          )
          Text(
            text = "PASSPORT · ${String.format("%02d", stampedRecords.size)}",
            style = MaterialTheme.typography.labelLarge,
            color = ew.foil,
          )
        }
        Box(
          modifier = Modifier
            .border(1.dp, ew.rule)
            .clickable(onClick = onClose)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        ) {
          Text(
            text = "CLOSE ×",
            style = MaterialTheme.typography.labelSmall,
            color = ew.dust,
          )
        }
      }

      Text(
        text = "Listen to a station for a minute and I stamp its city in your passport. No scores. Just a record of where you’ve been.",
        fontFamily = NewsreaderFamily,
        fontStyle = FontStyle.Italic,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        color = ew.dust,
      )
    }

    HorizontalDivider(thickness = 1.dp, color = ew.rule)

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      if (stampedRecords.isEmpty()) {
        item(key = "stamps-empty") {
          Text(
            text = "No stamps yet. Land somewhere and stay a minute.",
            fontFamily = NewsreaderFamily,
            fontStyle = FontStyle.Italic,
            fontSize = 18.sp,
            color = ew.dust,
            modifier = Modifier.padding(vertical = 16.dp),
          )
        }
      } else {
        items(stampedRecords, key = { "stamp-${it.station.uuid}" }) { record ->
          val station = record.station
          val isActive = station.uuid == activeStationId
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .background(ew.passportPaper)
              .border(1.dp, ew.passportPaperEdge)
              .clickable { onTuneStation(station) }
              .padding(3.dp),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, if (isActive) ew.lacquer else ew.passportPaperEdge)
                .padding(horizontal = 14.dp, vertical = 12.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
              ) {
                val iso = station.countryCode?.uppercase()?.takeIf { it.isNotBlank() }
                val countryLine = listOfNotNull(
                  iso,
                  station.country.uppercase().takeIf { it.isNotBlank() },
                  record.stampedAt.takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                Text(
                  text = countryLine.ifBlank { "ELSEWHERE" },
                  fontFamily = AzeretMonoFamily,
                  fontSize = 10.sp,
                  letterSpacing = 1.4.sp,
                  color = ew.passportInk2,
                )
                Text(
                  text = station.primaryCity,
                  fontFamily = NewsreaderFamily,
                  fontStyle = FontStyle.Italic,
                  fontSize = 24.sp,
                  color = ew.passportInk0,
                )
                Text(
                  text = station.name,
                  style = MaterialTheme.typography.bodySmall,
                  color = ew.passportInk1,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                if (!record.postcardFact.isNullOrBlank()) {
                  Text(
                    text = record.postcardFact,
                    fontFamily = NewsreaderFamily,
                    fontStyle = FontStyle.Italic,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = ew.passportInk0.copy(alpha = 0.85f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
              val isKept = station.uuid in keptIds
              IconButton(onClick = { onToggleKeep(station) }) {
                Icon(
                  imageVector = if (isKept) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                  contentDescription = if (isKept) "Un-keep ${station.name}" else "Keep ${station.name}",
                  tint = if (isKept) ew.lacquer else ew.passportInk2,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }
        }
      }

      item(key = "kept-head") {
        Column(
          modifier = Modifier.padding(top = 12.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          HorizontalDivider(thickness = 1.dp, color = ew.rule)
          Text(
            text = "KEPT SIGNALS · ${String.format("%02d", keptStations.size)}",
            style = MaterialTheme.typography.labelLarge,
            color = ew.foil,
            modifier = Modifier.padding(top = 6.dp),
          )
        }
      }

      if (keptStations.isEmpty()) {
        item(key = "kept-empty") {
          Text(
            text = "Nothing kept yet. Tap the heart on a station to keep it here. Keeping is not a stamp.",
            fontFamily = NewsreaderFamily,
            fontStyle = FontStyle.Italic,
            fontSize = 15.sp,
            lineHeight = 20.sp,
            color = ew.dust,
          )
        }
      } else {
        items(keptStations, key = { "kept-${it.uuid}" }) { station ->
          val isActive = station.uuid == activeStationId
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .background(if (isActive) ew.hide else ew.ink)
              .border(1.dp, if (isActive) ew.lacquer else ew.rule)
              .clickable { onTuneStation(station) }
              .padding(start = 12.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            StationPlate(faviconUrl = station.favicon, size = 36.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = station.name,
                style = MaterialTheme.typography.titleSmall,
                color = if (isActive) ew.lacquerText else ew.bone,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = station.placeLabel,
                style = MaterialTheme.typography.bodySmall,
                color = ew.dust,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            IconButton(onClick = { onToggleKeep(station) }) {
              Icon(
                imageVector = Icons.Default.Favorite,
                contentDescription = "Un-keep ${station.name}",
                tint = ew.lacquer,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SquareSearchField(
  value: String,
  onValueChange: (String) -> Unit,
  placeholder: String,
  isBusy: Boolean,
  modifier: Modifier = Modifier,
) {
  val ew = LocalElsewhereColors.current
  Row(
    modifier = modifier
      .height(48.dp)
      .background(ew.ink)
      .border(1.dp, ew.foilLine)
      .padding(horizontal = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Icon(
      imageVector = Icons.Default.Search,
      contentDescription = null,
      tint = ew.dust,
      modifier = Modifier.size(18.dp),
    )
    Box(
      modifier = Modifier.weight(1f),
      contentAlignment = Alignment.CenterStart,
    ) {
      if (value.isEmpty()) {
        Text(
          text = placeholder,
          fontFamily = NewsreaderFamily,
          fontStyle = FontStyle.Italic,
          fontSize = 15.sp,
          color = ew.dust,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = TextStyle(
          fontFamily = SchibstedGroteskFamily,
          fontSize = 15.sp,
          color = ew.bone,
        ),
        cursorBrush = SolidColor(ew.foil),
        modifier = Modifier.fillMaxWidth(),
      )
    }
    if (isBusy) {
      CircularProgressIndicator(
        modifier = Modifier.size(16.dp),
        strokeWidth = 2.dp,
        color = ew.foil,
      )
    } else if (value.isNotEmpty()) {
      Icon(
        imageVector = Icons.Default.Close,
        contentDescription = "Clear search",
        tint = ew.dust,
        modifier = Modifier
          .size(18.dp)
          .clickable { onValueChange("") },
      )
    }
  }
}
