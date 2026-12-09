package com.elsewheremusic.app.ui.night

import androidx.activity.BackEventCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elsewheremusic.app.audio.RoomState
import com.elsewheremusic.app.audio.SignalState
import com.elsewheremusic.app.data.ARTIST_CHIPS
import com.elsewheremusic.app.data.HourBucket
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.ui.ActiveOverlay
import com.elsewheremusic.app.ui.HallUiState
import com.elsewheremusic.app.ui.components.AuroraBackdrop
import com.elsewheremusic.app.ui.components.KeeperCounterSheet
import com.elsewheremusic.app.ui.components.RoomLightOverlay
import com.elsewheremusic.app.ui.components.TourCard
import com.elsewheremusic.app.ui.components.resolveKeeperPose
import com.elsewheremusic.app.ui.night.atlas.AtlasScreen
import com.elsewheremusic.app.ui.night.atlas.hourBucketFor
import com.elsewheremusic.app.ui.night.desk.DeskScreen
import com.elsewheremusic.app.ui.night.desk.MiniPlayer
import com.elsewheremusic.app.ui.night.desk.StationSlip
import com.elsewheremusic.app.ui.night.hall.HallScreen
import com.elsewheremusic.app.ui.night.passport.PassportScreen
import com.elsewheremusic.app.ui.night.passport.SettingsSheet
import com.elsewheremusic.app.ui.night.pages.AboutPage
import com.elsewheremusic.app.ui.night.pages.ArtistPage
import com.elsewheremusic.app.ui.night.pages.GenrePage
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow

private enum class NightTab(val label: String, val overlay: ActiveOverlay, val icon: ImageVector) {
  HALL("Hall", ActiveOverlay.NONE, Icons.AutoMirrored.Outlined.ViewList),
  ATLAS("Atlas", ActiveOverlay.ATLAS, Icons.Outlined.Map),
  PASSPORT("Passport", ActiveOverlay.PASSPORT, Icons.Outlined.Badge),
}

private enum class BackLayer { DESK, OVERLAY, TOUR }

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun NightRoot(uiState: HallUiState, roomState: RoomState, actions: NightActions) {
  val colors = LocalElsewhereColors.current
  val systemReduced = rememberSystemReducedMotion()
  var inAppReduced by rememberSaveable { mutableStateOf(false) }
  val reducedMotion = resolveReducedMotion(systemReduced, inAppReduced)
  val deskRise = with(LocalDensity.current) { 18.dp.roundToPx() }
  val toastDrop = with(LocalDensity.current) { 16.dp.roundToPx() }
  val clock by produceState(Instant.now()) {
    while (true) {
      value = Instant.now()
      delay(60_000L - value.toEpochMilli() % 60_000L)
    }
  }
  val overlay = uiState.activeOverlay
  val selectedTab = NightTab.entries.firstOrNull { it.overlay == overlay }
  var lastTab by rememberSaveable { mutableStateOf(NightTab.HALL) }
  var returnToDesk by rememberSaveable { mutableStateOf(false) }
  var settingsOpen by rememberSaveable { mutableStateOf(false) }
  var searchTick by rememberSaveable { mutableStateOf(0) }
  var tourRequested by rememberSaveable { mutableStateOf(false) }
  val tourStep = uiState.tourStep.takeIf { tourRequested }
  var peekStation by remember { mutableStateOf<Station?>(null) }
  val tab = selectedTab ?: lastTab
  val hasLegacyOverlay = selectedTab == null && overlay != ActiveOverlay.DESK
  val deskOpen = roomState.station != null &&
    (overlay == ActiveOverlay.DESK || (hasLegacyOverlay && returnToDesk))

  SideEffect {
    if (selectedTab != null) lastTab = selectedTab
    if (!hasLegacyOverlay) returnToDesk = deskOpen
  }

  fun navigate(target: ActiveOverlay) {
    if (target == ActiveOverlay.NONE) actions.onCloseOverlay() else actions.onOpenOverlay(target)
  }

  fun closeOverlay() {
    if (hasLegacyOverlay && returnToDesk && roomState.station != null) {
      navigate(ActiveOverlay.DESK)
    } else {
      navigate(if (selectedTab != null) ActiveOverlay.NONE else lastTab.overlay)
    }
  }

  val onPeek: (Station) -> Unit = { peekStation = it }
  val gestures = remember { RoomGestures() }
  val hallFocus = remember { HallFocusHour() }
  val deskSeek = remember { SeekableTransitionState(deskOpen) }
  val deskTransition = rememberTransition(deskSeek, label = "miniPlayerToDesk")
  var gestureOwnsDesk by remember { mutableStateOf(false) }
  LaunchedEffect(deskOpen, reducedMotion, gestureOwnsDesk) {
    if (gestureOwnsDesk) return@LaunchedEffect
    deskSeek.animateTo(
      deskOpen,
      if (reducedMotion) snap() else tween(480, easing = SettleEasing),
    )
  }
  // Sheets are dialogs: Material follows the finger once predictive back is enabled.
  // This handler steps aside while one is open so it does not take the gesture.
  val backLayer = when {
    reducedMotion || peekStation != null || settingsOpen -> null
    hasLegacyOverlay -> BackLayer.OVERLAY
    deskOpen -> BackLayer.DESK
    tourStep != null -> BackLayer.TOUR
    else -> null
  }
  val layerTravel = rememberPredictiveTravel(
    enabled = backLayer == BackLayer.OVERLAY || backLayer == BackLayer.TOUR,
    gestures = gestures,
  ) {
    when (backLayer) {
      BackLayer.OVERLAY -> closeOverlay()
      BackLayer.TOUR -> {
        tourRequested = false
        actions.onDismissTour()
      }
      else -> Unit
    }
  }
  PredictiveBackHandler(enabled = backLayer == BackLayer.DESK) { progress: Flow<BackEventCompat> ->
    gestureOwnsDesk = true
    gestures.begin()
    var committed = false
    try {
      try {
        progress.collect { event ->
          deskSeek.seekTo(event.progress, targetState = false)
        }
        committed = true
        deskSeek.animateTo(
          false,
          spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        )
        closeOverlay()
      } catch (cancelled: CancellationException) {
        if (!committed) {
          deskSeek.animateTo(true, tween(300, easing = SettleEasing))
        } else {
          // closeOverlay can cancel this coroutine; the gesture already committed.
          closeOverlay()
        }
      }
    } finally {
      gestureOwnsDesk = false
      gestures.end()
    }
  }
  BackHandler(
    enabled = backLayer == null &&
      (peekStation != null || settingsOpen || overlay != ActiveOverlay.NONE || tourStep != null),
  ) {
    when {
      peekStation != null -> peekStation = null
      settingsOpen -> settingsOpen = false
      hasLegacyOverlay || deskOpen -> closeOverlay()
      tourStep != null -> {
        tourRequested = false
        actions.onDismissTour()
      }
      else -> closeOverlay()
    }
  }

  val haptic = LocalHapticFeedback.current
  LaunchedEffect(uiState.stampToast?.id) {
    if (uiState.stampToast != null) haptic.performHapticFeedback(HapticFeedbackType.Confirm)
  }

  val skyStation = roomState.station ?: uiState.resumeStation ?: uiState.arrivalStation
  val skyHour = uiState.selectedHour ?: skyStation?.solarSky(clock)?.bucket
  val tabState = rememberSaveableStateHolder()

  CompositionLocalProvider(
    LocalReducedMotion provides reducedMotion,
    LocalNightClock provides clock,
    LocalHallFocusHour provides hallFocus,
    LocalRoomGestures provides gestures,
    LocalContentColor provides colors.bone,
  ) {
    Box(Modifier.fillMaxSize()) {
      RoomBand(
        topStage = overlay == ActiveOverlay.NONE || overlay == ActiveOverlay.ATLAS,
        atlas = overlay == ActiveOverlay.ATLAS,
        fallbackHour = skyHour,
        isPlaying = roomState.signal == SignalState.LIVE,
        reducedMotion = reducedMotion,
      )
      // Dust on the brightest midday wash stays above 4.5:1 at these scrims
      // (about 4.6:1 in the dark at the landing bloom, about 4.6:1 in the day).
      val inkScrim = if (colors.isDark) 0.55f else 0.88f
      if (overlay == ActiveOverlay.NONE || overlay == ActiveOverlay.ATLAS) {
        // The Hall and the Atlas lets the band show: clear in the top half, closing to ink toward the list.
        Box(
          Modifier.matchParentSize().background(
            Brush.verticalGradient(
              0f to colors.ink.copy(alpha = 0.86f),
              0.15f to Color.Transparent,
              0.56f to colors.ink.copy(alpha = if (colors.isDark) 0.35f else 0.6f),
              0.96f to colors.ink.copy(alpha = 0.86f),
            ),
          ),
        )
      } else {
        Box(Modifier.matchParentSize().background(colors.ink.copy(alpha = inkScrim)))
      }

      Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        val underlyingModifier = if (hasLegacyOverlay || peekStation != null || settingsOpen) {
          Modifier.semantics { hideFromAccessibility() }
        } else {
          Modifier
        }

        SharedTransitionLayout(underlyingModifier.fillMaxSize()) {
          val sharedScope = this
          deskTransition.AnimatedContent(
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
              val enter = when {
                reducedMotion -> EnterTransition.None
                targetState -> fadeIn(tween(240, delayMillis = 100, easing = SettleEasing)) +
                  slideInVertically(tween(380, delayMillis = 100, easing = SettleEasing)) { deskRise }
                else -> fadeIn(tween(240, easing = SettleEasing))
              }
              val exit = if (reducedMotion) ExitTransition.None else fadeOut(tween(220, easing = SettleEasing))
              (enter togetherWith exit).using(null)
            },
          ) { showDesk ->
            CompositionLocalProvider(
              LocalSharedTransitionScope provides if (reducedMotion) null else sharedScope,
              LocalAnimatedVisibilityScope provides if (reducedMotion) null else this,
            ) {
              if (showDesk && roomState.station != null) {
                DeskScreen(uiState, roomState, actions, ::closeOverlay, onPeek, Modifier.fillMaxSize())
              } else if (!showDesk) {
                Column(Modifier.fillMaxSize()) {
                  NightHeader(
                    onSearch = { navigate(ActiveOverlay.NONE); searchTick++ },
                    onSettings = { settingsOpen = true },
                  )
                  Box(Modifier.weight(1f).fillMaxWidth()) {
                    tabState.SaveableStateProvider(tab.name) {
                      val modifier = Modifier.fillMaxSize()
                      when (tab) {
                        NightTab.HALL -> HallScreen(uiState, roomState, actions, onPeek, modifier, searchTick)
                        NightTab.ATLAS -> AtlasScreen(uiState, roomState, actions, onPeek, modifier)
                        NightTab.PASSPORT -> PassportScreen(uiState, roomState, actions, onPeek, modifier)
                      }
                    }
                    if (tab == NightTab.HALL && tourStep != null) {
                      Box(if (backLayer == BackLayer.TOUR) Modifier.predictiveTravel(layerTravel) else Modifier) {
                      TourCard(
                        step = tourStep,
                        artistPick = ARTIST_CHIPS.firstOrNull(),
                        genrePick = uiState.genres.firstOrNull(),
                        onBoardArtist = { actions.onOpenArtist(it.id) },
                        onOpenGenre = { actions.onOpenGenre(it.slug) },
                        onStartListening = {
                          (uiState.arrivalStation ?: uiState.visibleStations.firstOrNull())?.let(actions.onTuneStation)
                        },
                        onNext = actions.onNextTourStep,
                        onPrev = actions.onPrevTourStep,
                        onDismiss = {
                          tourRequested = false
                          actions.onDismissTour()
                        },
                      )
                      }
                    }
                  }
                  if (roomState.station != null) {
                    MiniPlayer(
                      uiState = uiState,
                      roomState = roomState,
                      actions = actions,
                      onOpen = { navigate(ActiveOverlay.DESK) },
                      modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                  }
                  NightTabs(tab) { navigate(it.overlay) }
                }
              }
            }
          }
        }

        if (hasLegacyOverlay) {
          Box(if (backLayer == BackLayer.OVERLAY) Modifier.predictiveTravel(layerTravel) else Modifier) {
            NightLegacyOverlay(
              uiState, roomState, actions,
              onClose = ::closeOverlay,
              onStartTour = {
                tourRequested = true
                actions.onStartTour()
              },
            )
          }
        }
        if (settingsOpen) {
          SettingsSheet(
            uiState, roomState, actions,
            motionReduced = inAppReduced,
            onMotionReduced = { inAppReduced = it },
            onDismiss = { settingsOpen = false },
          )
        }
        peekStation?.let { station ->
          StationSlip(station, uiState, roomState, actions, onDismiss = { peekStation = null })
        }
        AnimatedContent(
          targetState = uiState.stampToast,
          modifier = Modifier.align(Alignment.TopCenter).padding(horizontal = 16.dp, vertical = 54.dp),
          transitionSpec = {
            val enter = if (reducedMotion) EnterTransition.None else
              fadeIn(tween(240, easing = SettleEasing)) +
                slideInVertically(tween(340, easing = SettleEasing)) { -toastDrop }
            val exit = if (reducedMotion) ExitTransition.None else fadeOut(tween(180, easing = SettleEasing))
            (enter togetherWith exit).using(null)
          },
          label = "passportStamp",
        ) { toast ->
          if (toast != null) {
            Text(
              text = "Stamped. ${toast.city} is in your passport now.",
              color = colors.bone,
              style = MaterialTheme.typography.bodyMedium,
              modifier = Modifier
                .background(colors.hide)
                .border(1.dp, colors.foilLine)
                .heightIn(min = 52.dp)
                .clickable(role = Role.Button, onClickLabel = "Open Passport") {
                  actions.onDismissStampToast()
                  navigate(ActiveOverlay.PASSPORT)
                }
                .semantics { liveRegion = LiveRegionMode.Polite }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun RoomBand(topStage: Boolean, atlas: Boolean, fallbackHour: HourBucket?, isPlaying: Boolean, reducedMotion: Boolean) {
  val pageHour = LocalHallFocusHour.current?.hour
  val gesturing = LocalRoomGestures.current.depth > 0
  val hour = pageHour ?: fallbackHour
  AuroraBackdrop(
    bucket = hour ?: hourBucketFor(ZoneId.systemDefault(), LocalNightClock.current ?: Instant.now()),
    isPlaying = isPlaying,
    reducedMotion = reducedMotion,
    modifier = Modifier.fillMaxSize(),
  )
  RoomLightOverlay(
    hour = hour,
    isPlaying = isPlaying,
    gestureActive = gesturing,
    reducedMotion = reducedMotion,
    topStage = topStage,
    bandTop = if (atlas) 300.dp else (-24).dp,
    bandScale = if (atlas) 0.45f else 1f,
    beamScale = if (atlas) 0.35f else 0.6f,
  )
}

@Composable
private fun NightHeader(onSearch: () -> Unit, onSettings: () -> Unit) {
  val colors = LocalElsewhereColors.current
  Row(
    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
      .background(Brush.verticalGradient(0.58f to colors.ink, 1f to Color.Transparent))
      .padding(start = 16.dp, end = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    ElsewhereMark(28.dp)
    Text(
      text = "ELSEWHERE",
      modifier = Modifier.weight(1f).padding(start = 10.dp),
      color = colors.bone,
      style = MaterialTheme.typography.labelLarge,
      fontSize = 13.sp,
      letterSpacing = 3.sp,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    IconButton(onClick = onSearch, modifier = Modifier.size(48.dp)) {
      Icon(Icons.Filled.Search, "Search stations", tint = colors.bone)
    }
    IconButton(onClick = onSettings, modifier = Modifier.size(48.dp)) {
      Icon(Icons.Outlined.Tune, "Settings", tint = colors.bone)
    }
  }
}

@Composable
private fun NightTabs(selected: NightTab, onSelect: (NightTab) -> Unit) {
  val colors = LocalElsewhereColors.current
  Column(Modifier.fillMaxWidth().background(colors.ink)) {
    HorizontalDivider(color = colors.rule)
    Row(Modifier.fillMaxWidth().selectableGroup()) {
      NightTab.entries.forEach { tab ->
        val current = selected == tab
        val tint = if (current) colors.foilText else colors.dust
        Box(
          Modifier.weight(1f).heightIn(min = 68.dp)
            .selectable(selected = current, role = Role.Tab, onClick = { onSelect(tab) }),
          contentAlignment = Alignment.Center,
        ) {
          if (current) {
            Box(Modifier.align(Alignment.TopCenter).width(32.dp).height(2.dp).background(colors.foil))
          }
          Column(
            modifier = Modifier.padding(vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(tab.icon, contentDescription = null, modifier = Modifier.size(22.dp), tint = tint)
            Text(tab.label, style = MaterialTheme.typography.bodySmall, color = tint)
          }
        }
      }
    }
  }
}

@Composable
private fun NightLegacyOverlay(
  uiState: HallUiState,
  roomState: RoomState,
  actions: NightActions,
  onClose: () -> Unit,
  onStartTour: () -> Unit,
) {
  when (uiState.activeOverlay) {
    ActiveOverlay.ARTIST -> {
      ArtistPage(
        artistId = uiState.selectedArtistId ?: uiState.artistPage?.route?.id.orEmpty(),
        artistPage = uiState.artistPage,
        isLoading = uiState.isLoadingArtist,
        errorMessage = uiState.artistError,
        roomState = roomState,
        keptIds = uiState.keptIds,
        onClose = onClose,
        onTuneStation = actions.onTuneStation,
        onTogglePlayPause = actions.onTogglePlayPause,
        onToggleKeep = actions.onToggleKeep,
        onOpenGenre = actions.onOpenGenre,
        onSelectArtist = actions.onOpenArtist,
      )
    }
    ActiveOverlay.GENRE -> {
      GenrePage(
        slug = uiState.selectedGenreSlug ?: uiState.genrePage?.genre?.slug.orEmpty(),
        genrePage = uiState.genrePage,
        isLoading = uiState.isLoadingGenre,
        errorMessage = uiState.genreError,
        roomState = roomState,
        onClose = onClose,
        onTuneStation = actions.onTuneStation,
        onOpenGenre = actions.onOpenGenre,
      )
    }
    ActiveOverlay.ABOUT -> {
      AboutPage(
        isDarkAtmosphere = uiState.isDarkAtmosphere,
        onToggleAtmosphere = actions.onToggleAtmosphere,
        onStartTour = onStartTour,
        onClose = onClose,
      )
    }
    ActiveOverlay.KEEPER_SHEET -> {
      KeeperCounterSheet(
        roomState = roomState,
        fallbackStation = uiState.arrivalStation,
        keeperPose = resolveKeeperPose(
          isSeeking = uiState.isSearching || uiState.searchQuery.trim().length >= 2,
          isAsking = uiState.isAskingKeeper,
          isPlaying = roomState.signal == SignalState.LIVE || roomState.signal == SignalState.BUFFERING,
          hasMurmur = uiState.keeperMurmur != null,
          isDelight = uiState.keeperDelightUntilMs > System.currentTimeMillis(),
        ),
        keeperHushed = uiState.keeperHushed,
        keeperHistory = uiState.keeperHistory,
        isAskingKeeper = uiState.isAskingKeeper,
        onAskKeeper = actions.onAskKeeper,
        onPokeKeeper = actions.onPokeKeeper,
        onToggleHush = actions.onToggleKeeperHush,
        onOpenDesk = { actions.onOpenOverlay(ActiveOverlay.DESK) },
        onShareTicket = actions.onShareTicket,
        onSurpriseMe = actions.onSurpriseMe,
        onClose = onClose,
      )
    }
    else -> Unit
  }
}
