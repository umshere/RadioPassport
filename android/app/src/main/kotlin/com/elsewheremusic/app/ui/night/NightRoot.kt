package com.elsewheremusic.app.ui.night

import androidx.activity.BackEventCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Share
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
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
import com.elsewheremusic.app.data.isCarUiMode
import com.elsewheremusic.app.ui.night.desk.DeskScreen
import com.elsewheremusic.app.ui.night.desk.KeeperDetourBar
import com.elsewheremusic.app.ui.night.desk.ListenRoomBar
import com.elsewheremusic.app.ui.night.desk.MiniPlayer
import com.elsewheremusic.app.ui.night.desk.PaperPlaneGlyph
import com.elsewheremusic.app.ui.night.desk.paperPlaneHandoffDelayMs
import com.elsewheremusic.app.ui.night.desk.ShareSheetTab
import com.elsewheremusic.app.ui.night.desk.ShareTicketSheet
import com.elsewheremusic.app.ui.night.desk.SignalTableIcon
import com.elsewheremusic.app.ui.night.desk.StationSlip
import com.elsewheremusic.app.ui.night.hall.HallScreen
import com.elsewheremusic.app.ui.night.passport.PassportScreen
import com.elsewheremusic.app.ui.night.passport.SettingsSheet
import com.elsewheremusic.app.ui.night.swipe.SwipePlayerScreen
import com.elsewheremusic.app.ui.night.pages.AboutPage
import com.elsewheremusic.app.ui.night.pages.DetailContent
import com.elsewheremusic.app.ui.night.pages.DetailKind
import com.elsewheremusic.app.ui.night.pages.NightDetail
import com.elsewheremusic.app.ui.night.pages.NightDetailPage
import com.elsewheremusic.app.ui.night.pages.detailContent
import com.elsewheremusic.app.ui.night.pages.overlayDetail
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

private enum class NightTab(val label: String, val overlay: ActiveOverlay, val icon: ImageVector) {
  HALL("Hall", ActiveOverlay.NONE, Icons.AutoMirrored.Outlined.ViewList),
  ATLAS("Atlas", ActiveOverlay.ATLAS, Icons.Outlined.Map),
  PASSPORT("Passport", ActiveOverlay.PASSPORT, Icons.Outlined.Badge),
}

private enum class BackLayer { SWIPE_PLAYER, TICKET, DESK, SHARE, SLIP, SETTINGS, ROOM_INVITE, DETAIL, OVERLAY, ATLAS_PANE, TOUR, TAB }

private val AtlasPaneStackSaver = listSaver<NightPageStack<Int>, Int>(
  save = { it.entries },
  restore = { NightPageStack(it) },
)

internal val NightDetailStackSaver = listSaver<NightPageStack<NightDetail>, String>(
  save = { stack -> stack.entries.map { "${it.kind.name}|${it.id}" } },
  restore = { raw ->
    val entries = raw.mapNotNull { entry ->
      val sep = entry.indexOf('|')
      if (sep <= 0) return@mapNotNull null
      val kind = DetailKind.entries.firstOrNull { it.name == entry.substring(0, sep) }
        ?: return@mapNotNull null
      val id = entry.substring(sep + 1)
      if (id.isEmpty()) null else NightDetail(kind, id)
    }
    NightPageStack(entries)
  },
)

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun NightRoot(
  uiState: HallUiState,
  roomState: RoomState,
  actions: NightActions,
  updateReadyToInstall: Boolean = false,
  windowLayout: NightWindowLayout = rememberNightWindowLayout(),
) {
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
  var shareStationUuid by rememberSaveable { mutableStateOf<String?>(null) }
  var shareStationFallback by remember { mutableStateOf<Station?>(null) }
  var shareInitialTabName by rememberSaveable { mutableStateOf(ShareSheetTab.TICKET.name) }
  val shareInitialTab = ShareSheetTab.entries.firstOrNull { it.name == shareInitialTabName } ?: ShareSheetTab.TICKET
  val shareStation = shareStationUuid?.let { uuid ->
    sequenceOf(
      shareStationFallback,
      roomState.station,
      uiState.listenRoom.station,
      uiState.arrivalStation,
      uiState.resumeStation,
      uiState.artistPage?.route?.stops?.firstOrNull()?.station,
    ).filterNotNull().firstOrNull { it.uuid == uuid }
      ?: uiState.catalogStations.firstOrNull { it.uuid == uuid }
      ?: uiState.keptStations.firstOrNull { it.uuid == uuid }
      ?: uiState.recentStations.firstOrNull { it.uuid == uuid }
      ?: uiState.countryStations.firstOrNull { it.uuid == uuid }
      ?: uiState.searchResults?.firstOrNull { it.uuid == uuid }
      ?: uiState.artistPage?.sound?.firstOrNull { it.uuid == uuid }
      ?: uiState.genrePage?.stations?.firstOrNull { it.uuid == uuid }
  }
  fun openShareSheet(station: Station, initialTab: ShareSheetTab) {
    shareInitialTabName = initialTab.name
    shareStationFallback = station
    shareStationUuid = station.uuid
  }
  fun closeShareSheet() {
    shareStationUuid = null
    shareStationFallback = null
  }
  var swipePlayerOpen by rememberSaveable { mutableStateOf(false) }
  var swipeBackProgress by remember { mutableStateOf(0f) }
  val swipeReelReveal = remember { Animatable(if (swipePlayerOpen) 1f else 0f) }
  var swipeReelPreviewing by remember { mutableStateOf(false) }
  LaunchedEffect(swipePlayerOpen, reducedMotion, swipeReelPreviewing) {
    if (swipeReelPreviewing) return@LaunchedEffect
    val target = if (swipePlayerOpen) 1f else 0f
    if (reducedMotion) swipeReelReveal.snapTo(target)
    else swipeReelReveal.animateTo(target, spring(dampingRatio = 0.82f, stiffness = 360f))
  }
  val tab = selectedTab ?: lastTab
  val hasLegacyOverlay = overlay == ActiveOverlay.ABOUT || overlay == ActiveOverlay.KEEPER_SHEET
  val routeOverlay = overlay == ActiveOverlay.ARTIST || overlay == ActiveOverlay.GENRE ||
    overlay == ActiveOverlay.LOCAL_SOUND
  val coversDesk = hasLegacyOverlay || routeOverlay
  val deskOpen = roomState.station != null &&
    (overlay == ActiveOverlay.DESK || (coversDesk && returnToDesk))

  SideEffect {
    if (selectedTab != null) lastTab = selectedTab
    if (!coversDesk) returnToDesk = deskOpen
  }

  fun navigate(target: ActiveOverlay) {
    if (target == ActiveOverlay.NONE) actions.onCloseOverlay() else actions.onOpenOverlay(target)
  }

  fun closeOverlay() {
    if (coversDesk && returnToDesk && roomState.station != null) {
      navigate(ActiveOverlay.DESK)
    } else {
      navigate(if (selectedTab != null) ActiveOverlay.NONE else lastTab.overlay)
    }
  }

  val externalDetail = uiState.overlayDetail()
  var pages by rememberSaveable(stateSaver = NightDetailStackSaver) {
    mutableStateOf(NightPageStack(listOfNotNull(externalDetail)))
  }
  fun openSwipePlayer() {
    swipePlayerOpen = true
  }
  val onShareSheet: (Station) -> Unit = { openShareSheet(it, ShareSheetTab.TICKET) }
  LaunchedEffect(uiState.keeperShareTick) {
    if (uiState.keeperShareTick > 0) {
      val target = roomState.station ?: uiState.arrivalStation
      if (target != null) openShareSheet(target, ShareSheetTab.TICKET)
    }
  }
  LaunchedEffect(uiState.keeperCloseDeskTick) {
    if (uiState.keeperCloseDeskTick > 0) {
      swipePlayerOpen = false
      peekStation = null
      if (pages.top != null) pages = NightPageStack(emptyList())
    }
  }
  val openLiveRoomSheet: (Station) -> Unit = { station ->
    openShareSheet(station, ShareSheetTab.LIVE_ROOM)
    if (!uiState.listenRoom.isActive) actions.onStartHostRoom(station)
  }
  val swipeActions = actions.copy(
    onOpenSwipePlayer = ::openSwipePlayer,
    onShareTicket = onShareSheet,
    onStartHostRoom = { st -> openLiveRoomSheet(st ?: roomState.station ?: uiState.arrivalStation ?: return@copy) },
  )
  val hallVisible = overlay == ActiveOverlay.NONE && pages.top == null
  LaunchedEffect(hallVisible) {
    // The Hall can be composed during a swipe preview. A past search tap must not reopen its keyboard.
    if (!hallVisible) searchTick = 0
  }
  var atlasPanes by rememberSaveable(stateSaver = AtlasPaneStackSaver) {
    mutableStateOf(NightPageStack(listOf(0)))
  }
  val inlineAtlasDetail = windowLayout.atlasHostLayout == AtlasHostLayout.ListDetail &&
    tab == NightTab.ATLAS &&
    pages.top != null &&
    !deskOpen &&
    !hasLegacyOverlay
  val fullScreenDetailPage = if (inlineAtlasDetail) null else pages.top
  val detailTravel = remember { NightTravel<NightDetail?>(fullScreenDetailPage) }
  val tabTravel = remember { NightTravel(tab) }
  val atlasTravel = remember { NightTravel(atlasPanes.top ?: 0) }
  val swipeEdges = nightSwipeEdges()
  // The loader exposes one response per type. Keep previous responses with their
  // destination so Back can reveal them without replaying an artist's tune action.
  val retainedDetails = remember { mutableMapOf<NightDetail, DetailContent>() }
  val detailStates = rememberSaveableStateHolder()
  val transition = detailTravel.frame
  val retainedPages = pages.entries.toSet() + listOfNotNull(
    detailTravel.current, transition?.from, transition?.move?.destination,
  )
  SideEffect {
    val removed = retainedDetails.keys - retainedPages
    removed.forEach { page ->
      retainedDetails.remove(page)
      detailStates.removeState(page.saveKey)
      detailStates.removeState("inline-${page.saveKey}")
    }
    retainedPages.forEach { page ->
      uiState.detailContent(page)?.let { retainedDetails[page] = it }
    }
  }
  // Deep links and launcher shortcuts can change the ViewModel directly.
  LaunchedEffect(overlay, externalDetail) {
    if (externalDetail != null) {
      pages = pages.push(externalDetail)
    } else if (selectedTab != NightTab.ATLAS || pages.top?.kind != DetailKind.COUNTRY) {
      if (pages.entries.any { it.kind == DetailKind.COUNTRY }) actions.onSelectCountry(null)
      pages = NightPageStack()
    }
  }

  fun closePage() {
    val closing = pages.top ?: return
    pages = pages.pop()
    if (closing.kind == DetailKind.COUNTRY) actions.onSelectCountry(null)
    if (pages.top == null && routeOverlay) closeOverlay()
  }

  val pageActions = actions.copy(
    onShareTicket = onShareSheet,
    onOpenArtist = { id ->
      pages = pages.push(NightDetail(DetailKind.ARTIST, id))
      actions.onOpenArtist(id)
    },
    onOpenGenre = { slug ->
      pages = pages.push(NightDetail(DetailKind.GENRE, slug))
      actions.onOpenGenre(slug)
    },
    onOpenLocalSound = { sound ->
      val detail = NightDetail(DetailKind.LOCAL_SOUND, sound.id)
      if (pages.top?.kind == DetailKind.LOCAL_SOUND) pages = pages.pop()
      pages = pages.push(detail)
      actions.onOpenLocalSound(sound)
    },
  )
  fun openCountry(name: String) {
    pages = pages.push(NightDetail(DetailKind.COUNTRY, name))
    actions.onSelectCountry(name)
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
  // Dialog windows (slip, settings) own Back while visible. The Activity
  // registers only one eligible layer below them, including during exit motion.
  val ticketOpen = uiState.keeperJourney.ticket != null && deskOpen && pages.top == null
  val journeyBlocked = peekStation != null || shareStation != null || settingsOpen || swipePlayerOpen || tourStep != null ||
    coversDesk || pages.top != null || (uiState.keeperJourney.enabled && WindowInsets.ime.getBottom(LocalDensity.current) > 0)
  val carSurface = isCarUiMode(LocalConfiguration.current.uiMode)
  LaunchedEffect(deskOpen, journeyBlocked, carSurface) {
    if (!deskOpen) actions.keeperJourney.onVisit(false)
    actions.keeperJourney.onCarSurface(carSurface)
    actions.keeperJourney.onSurfaceBlocked(journeyBlocked)
    if (deskOpen) actions.keeperJourney.onVisit(true)
  }
  val backLayer = when {
    swipePlayerOpen -> BackLayer.SWIPE_PLAYER
    shareStation != null -> BackLayer.SHARE
    peekStation != null -> BackLayer.SLIP
    settingsOpen -> BackLayer.SETTINGS
    uiState.incomingRoom != null -> BackLayer.ROOM_INVITE
    ticketOpen -> BackLayer.TICKET
    overlay == ActiveOverlay.DESK && deskOpen -> BackLayer.DESK
    hasLegacyOverlay -> BackLayer.OVERLAY
    pages.top != null -> BackLayer.DETAIL
    tab == NightTab.ATLAS && atlasPanes.previous != null -> BackLayer.ATLAS_PANE
    tab == NightTab.HALL && tourStep != null -> BackLayer.TOUR
    tab != NightTab.HALL || overlay != ActiveOverlay.NONE -> BackLayer.TAB
    else -> null
  }
  fun dismissTour() {
    tourRequested = false
    actions.onDismissTour()
  }

  val layerTravel = rememberPredictiveTravel(
    enabled = !reducedMotion && (backLayer == BackLayer.OVERLAY || backLayer == BackLayer.TOUR),
    gestures = gestures,
  ) {
    when (backLayer) {
      BackLayer.OVERLAY -> closeOverlay()
      BackLayer.TOUR -> dismissTour()
      else -> Unit
    }
  }
  PredictiveNightBack(
    enabled = backLayer == BackLayer.DETAIL && !inlineAtlasDetail,
    reduced = reducedMotion,
    travel = detailTravel,
    destination = fullScreenDetailPage,
    previous = pages.previous,
    gestures = gestures,
    backStyle = TravelStyle.MORPH_CLOSE,
    onCommit = ::closePage,
  )
  BackHandler(enabled = backLayer == BackLayer.DETAIL && inlineAtlasDetail) {
    closePage()
  }
  PredictiveNightBack(
    enabled = backLayer == BackLayer.ATLAS_PANE,
    reduced = reducedMotion,
    travel = atlasTravel,
    destination = atlasPanes.top ?: 0,
    previous = atlasPanes.previous ?: 0,
    gestures = gestures,
    onCommit = { atlasPanes = atlasPanes.pop() },
  )
  val hasTabBack = backLayer == BackLayer.TAB && selectedTab != null && tab != NightTab.HALL
  PredictiveNightBack(
    enabled = hasTabBack,
    reduced = reducedMotion,
    travel = tabTravel,
    destination = tab,
    previous = NightTab.HALL,
    gestures = gestures,
    onCommit = ::closeOverlay,
  )
  PredictiveBackHandler(enabled = backLayer == BackLayer.DESK && !reducedMotion) { progress: Flow<BackEventCompat> ->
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
  BackHandler(enabled = backLayer == BackLayer.ROOM_INVITE) {
    actions.onDismissIncomingRoom()
  }
  BackHandler(enabled = backLayer == BackLayer.TICKET) {
    actions.keeperJourney.onBack()
  }
  BackHandler(
    enabled = (backLayer == BackLayer.TAB && !hasTabBack) || (reducedMotion &&
      (backLayer == BackLayer.DESK || backLayer == BackLayer.OVERLAY || backLayer == BackLayer.TOUR)),
  ) {
    if (backLayer == BackLayer.TOUR) dismissTour() else closeOverlay()
  }
  PredictiveBackHandler(enabled = backLayer == BackLayer.SWIPE_PLAYER && !reducedMotion) { progress: Flow<BackEventCompat> ->
    var committed = false
    try {
      progress.collect { event -> swipeBackProgress = event.progress }
      committed = true
      swipePlayerOpen = false
    } catch (cancelled: CancellationException) {
      if (committed) swipePlayerOpen = false
    } finally {
      swipeBackProgress = 0f
    }
  }
  BackHandler(enabled = backLayer == BackLayer.SWIPE_PLAYER && reducedMotion) {
    swipePlayerOpen = false
  }

  val haptic = LocalHapticFeedback.current
  LaunchedEffect(uiState.stampToast?.id) {
    if (uiState.stampToast != null) haptic.performHapticFeedback(HapticFeedbackType.Confirm)
  }

  val skyStation = roomState.station ?: uiState.resumeStation ?: uiState.arrivalStation
  val skyHour = uiState.selectedHour ?: skyStation?.solarSky(clock)?.bucket
  val tabState = rememberSaveableStateHolder()
  var previousPageDepth by remember { mutableStateOf(pages.entries.size) }
  var detailMorphOrigin by remember { mutableStateOf(MorphOrigin()) }
  val headerBarState = rememberEnterAlwaysBarState(barHeight = 48.dp, enabled = !reducedMotion)
  val dragScope = rememberCoroutineScope()
  LaunchedEffect(tab) { headerBarState.reset() }

  CompositionLocalProvider(
    LocalReducedMotion provides reducedMotion,
    LocalNightClock provides clock,
    LocalHallFocusHour provides hallFocus,
    LocalRoomGestures provides gestures,
    LocalMorphOriginReporter provides { detailMorphOrigin = it },
    LocalContentColor provides colors.bone,
  ) {
    Box(Modifier.fillMaxSize()) {
      val rootTransitioning = detailTravel.frame?.let { it.from == null || it.move.destination == null } == true
      val showTopStage = overlay == ActiveOverlay.NONE || overlay == ActiveOverlay.ATLAS ||
        (rootTransitioning && (lastTab == NightTab.HALL || lastTab == NightTab.ATLAS))
      val showAtlasBand = overlay == ActiveOverlay.ATLAS || (rootTransitioning && lastTab == NightTab.ATLAS)
      RoomBand(
        topStage = showTopStage,
        atlas = showAtlasBand,
        fallbackHour = skyHour,
        isPlaying = roomState.signal == SignalState.LIVE,
        reducedMotion = reducedMotion,
      )
      // Dust on the brightest midday wash stays above 4.5:1 at these scrims
      // (about 4.6:1 in the dark at the landing bloom, about 4.6:1 in the day).
      val inkScrim = if (colors.isDark) 0.55f else 0.88f
      if (showTopStage) {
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
        val underlyingModifier = if (hasLegacyOverlay || peekStation != null || shareStation != null || settingsOpen) {
          Modifier.semantics { hideFromAccessibility() }
        } else {
          Modifier
        }

        NightTravelContent(
          travel = detailTravel,
          destination = fullScreenDetailPage,
          reduced = reducedMotion,
          morphOrigin = detailMorphOrigin,
          moveTo = { next ->
            val popping = pages.entries.size < previousPageDepth
            previousPageDepth = pages.entries.size
            if (popping) TravelMove(next, 1, TravelStyle.MORPH_CLOSE)
            else TravelMove(next, -1, TravelStyle.MORPH_OPEN)
          },
          modifier = underlyingModifier.fillMaxSize().nightSwipe(
            travel = detailTravel,
            enabled = backLayer == BackLayer.DETAIL && !inlineAtlasDetail,
            reduced = reducedMotion,
            destination = { x, width, direction ->
              val inward = if (direction > 0) swipeEdges.left(x) else swipeEdges.right(x, width)
              if (inward) TravelMove(pages.previous, direction, TravelStyle.MORPH_CLOSE) else null
            },
            onCommit = { closePage() },
          ),
        ) { page ->
          if (page != null) {
            detailStates.SaveableStateProvider(page.saveKey) {
              // Rule: every screen except the Desk keeps the mini player while a station is loaded.
              val detailColumn: @Composable (Modifier) -> Unit = { colMod ->
                Column(colMod) {
                  Box(Modifier.weight(1f).fillMaxWidth()) {
                    NightDetailPage(
                      page = page,
                      content = uiState.detailContent(page) ?: retainedDetails[page],
                      uiState = uiState,
                      roomState = roomState,
                      actions = pageActions,
                      onClose = ::closePage,
                      onPeek = onPeek,
                    )
                  }
                  if (roomState.station != null) {
                    if (uiState.keeperJourney.enabled && uiState.keeperJourney.ticket == null) {
                      KeeperDetourBar(uiState.keeperJourney.detour, actions.keeperJourney)
                    }
                    if (uiState.listenRoom.isActive) {
                      ListenRoomBar(
                        room = uiState.listenRoom,
                        onInvite = {
                          val code = uiState.listenRoom.code ?: return@ListenRoomBar
                          val st = uiState.listenRoom.station ?: roomState.station ?: return@ListenRoomBar
                          actions.onShareRoomInvite(code, st)
                        },
                        onOpenQr = {
                          val st = uiState.listenRoom.station ?: roomState.station ?: return@ListenRoomBar
                          openShareSheet(st, ShareSheetTab.LIVE_ROOM)
                        },
                        onLeave = actions.onLeaveListenRoom,
                        modifier = Modifier.fillMaxWidth(),
                      )
                    }
                    MiniPlayer(
                      uiState = uiState,
                      roomState = roomState,
                      actions = actions,
                      onOpen = { navigate(ActiveOverlay.DESK) },
                      onOpenSwipe = ::openSwipePlayer,
                      modifier = Modifier.fillMaxWidth(),
                      rightSwipeEnabled = true,
                      onRightSwipeStart = {
                        swipeReelPreviewing = true
                        gestures.begin()
                      },
                      onRightSwipeProgress = { p ->
                        dragScope.launch { swipeReelReveal.snapTo(p) }
                      },
                      onRightSwipeEnd = { commit ->
                        dragScope.launch {
                          try {
                            if (commit) {
                              swipePlayerOpen = true
                              swipeReelReveal.animateTo(
                                1f,
                                if (reducedMotion) snap() else spring(dampingRatio = 0.82f, stiffness = 360f),
                              )
                            } else {
                              swipeReelReveal.animateTo(
                                0f,
                                if (reducedMotion) snap() else tween(220, easing = SettleEasing),
                              )
                            }
                          } finally {
                            swipeReelPreviewing = false
                            gestures.end()
                          }
                        }
                      },
                    )
                  }
                }
              }
              if (windowLayout.useNavRail) {
                Row(Modifier.fillMaxSize()) {
                  NightNavRail(tab, onSearch = { navigate(ActiveOverlay.NONE); searchTick++ }) {
                    if (pages.top != null) closePage()
                    navigate(it.overlay)
                  }
                  detailColumn(Modifier.weight(1f).fillMaxHeight())
                }
              } else {
                detailColumn(Modifier.fillMaxSize())
              }
            }
          } else {
            SharedTransitionLayout(Modifier.fillMaxSize()) {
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
                    DeskScreen(
                      uiState = uiState,
                      roomState = roomState,
                      actions = swipeActions,
                      onClose = ::closeOverlay,
                      onPeek = onPeek,
                      modifier = Modifier.fillMaxSize(),
                      layout = windowLayout.deskLayout,
                      hingeBounds = windowLayout.hingeBounds,
                    )
                  } else if (!showDesk) {
                    val mainContent: @Composable (Modifier) -> Unit = { contentMod ->
                      Column(contentMod) {
                        Box(
                          Modifier
                            .collapsingLayoutHeight { headerBarState.visibleHeightPx }
                            .clipToBounds()
                            .graphicsLayer { alpha = headerBarState.visibleFraction },
                        ) {
                          NightHeader(
                            shareableStation = roomState.station,
                            roomActive = uiState.listenRoom.isActive,
                            onShare = onShareSheet,
                            onOpenLiveRoom = {
                              val st = uiState.listenRoom.station ?: roomState.station ?: uiState.arrivalStation ?: return@NightHeader
                              openLiveRoomSheet(st)
                            },
                            onSettings = { settingsOpen = true },
                          )
                        }
                        Box(
                          Modifier.weight(1f).fillMaxWidth().nestedScroll(headerBarState.connection).nightSwipe(
                            travel = tabTravel,
                            enabled = pages.top == null && !coversDesk && !deskOpen && peekStation == null &&
                              shareStation == null && !settingsOpen && (tab != NightTab.HALL || tourStep == null),
                            reduced = reducedMotion,
                            destination = { x, width, direction ->
                              // Inward swipes in the 32dp zones inside Android's Back insets.
                              // The mini player and Desk are outside this detector.
                              val inward = if (direction > 0) swipeEdges.left(x) else swipeEdges.right(x, width)
                              if (inward) {
                                val next = NightTab.entries[wrapTabIndex(tab.ordinal, -direction, NightTab.entries.size)]
                                TravelMove(next, direction, TravelStyle.PAGER)
                              } else null
                            },
                            onCommit = { navigate(it.destination.overlay) },
                          ),
                        ) {
                          NightTravelContent(
                            travel = tabTravel,
                            destination = tab,
                            reduced = reducedMotion,
                            moveTo = { next ->
                              TravelMove(next, if (next.ordinal > tabTravel.current.ordinal) -1 else 1, TravelStyle.PAGER)
                            },
                            modifier = Modifier.fillMaxSize(),
                          ) { shownTab ->
                            tabState.SaveableStateProvider(shownTab.name) {
                              val modifier = Modifier.fillMaxSize()
                              when (shownTab) {
                                NightTab.HALL -> HallScreen(
                                  uiState = uiState,
                                  roomState = roomState,
                                  actions = pageActions,
                                  onPeek = onPeek,
                                  modifier = modifier,
                                  searchTick = searchTick,
                                  layout = windowLayout.hallLayout,
                                  hingeBounds = windowLayout.hingeBounds,
                                )
                                NightTab.ATLAS -> {
                                  val atlasActive = tab == NightTab.ATLAS && !coversDesk && !deskOpen &&
                                    peekStation == null && !settingsOpen
                                  if (windowLayout.atlasHostLayout == AtlasHostLayout.ListDetail && pages.top != null && inlineAtlasDetail) {
                                    val activeDetail = pages.top!!
                                    AdaptiveTwoPane(
                                      hingeBounds = windowLayout.hingeBounds,
                                      defaultLeadingWeight = 0.44f,
                                      modifier = modifier,
                                      leading = {
                                        AtlasScreen(
                                          uiState = uiState,
                                          roomState = roomState,
                                          actions = pageActions,
                                          panes = atlasPanes,
                                          travel = atlasTravel,
                                          active = atlasActive,
                                          onSelectPane = { atlasPanes = atlasPanes.push(it) },
                                          onOpenCountry = ::openCountry,
                                          modifier = Modifier.fillMaxSize(),
                                        )
                                      },
                                      trailing = {
                                        detailStates.SaveableStateProvider("inline-${activeDetail.saveKey}") {
                                          NightDetailPage(
                                            page = activeDetail,
                                            content = uiState.detailContent(activeDetail) ?: retainedDetails[activeDetail],
                                            uiState = uiState,
                                            roomState = roomState,
                                            actions = pageActions,
                                            onClose = ::closePage,
                                            onPeek = onPeek,
                                          )
                                        }
                                      },
                                    )
                                  } else {
                                    AtlasScreen(
                                      uiState = uiState,
                                      roomState = roomState,
                                      actions = pageActions,
                                      panes = atlasPanes,
                                      travel = atlasTravel,
                                      active = atlasActive && pages.top == null,
                                      onSelectPane = { atlasPanes = atlasPanes.push(it) },
                                      onOpenCountry = ::openCountry,
                                      modifier = modifier,
                                    )
                                  }
                                }
                                NightTab.PASSPORT -> PassportScreen(
                                  uiState = uiState,
                                  roomState = roomState,
                                  actions = actions,
                                  onPeek = onPeek,
                                  modifier = modifier,
                                  layout = windowLayout.passportLayout,
                                  hingeBounds = windowLayout.hingeBounds,
                                )
                              }
                            }
                          }
                          if (tab == NightTab.HALL && tourStep != null) {
                            Box(if (backLayer == BackLayer.TOUR) Modifier.predictiveTravel(layerTravel) else Modifier) {
                            TourCard(
                              step = tourStep,
                              artistPick = ARTIST_CHIPS.firstOrNull(),
                              genrePick = uiState.genres.firstOrNull(),
                              onBoardArtist = { pageActions.onOpenArtist(it.id) },
                              onOpenGenre = { pageActions.onOpenGenre(it.slug) },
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
                          if (uiState.keeperJourney.enabled && uiState.keeperJourney.ticket == null) {
                            KeeperDetourBar(uiState.keeperJourney.detour, actions.keeperJourney)
                          }
                          if (uiState.listenRoom.isActive) {
                            ListenRoomBar(
                              room = uiState.listenRoom,
                              onInvite = {
                                val code = uiState.listenRoom.code ?: return@ListenRoomBar
                                val st = uiState.listenRoom.station ?: roomState.station ?: return@ListenRoomBar
                                actions.onShareRoomInvite(code, st)
                              },
                              onOpenQr = {
                                val st = uiState.listenRoom.station ?: roomState.station ?: return@ListenRoomBar
                                openShareSheet(st, ShareSheetTab.LIVE_ROOM)
                              },
                              onLeave = actions.onLeaveListenRoom,
                              modifier = Modifier.fillMaxWidth(),
                            )
                          }
                          MiniPlayer(
                            uiState = uiState,
                            roomState = roomState,
                            actions = actions,
                            onOpen = { navigate(ActiveOverlay.DESK) },
                            onOpenSwipe = ::openSwipePlayer,
                            modifier = Modifier.fillMaxWidth(),
                            deskDragEnabled = !reducedMotion,
                            onDragDeskStart = {
                              gestureOwnsDesk = true
                              gestures.begin()
                            },
                            onDragDeskProgress = { progress ->
                              dragScope.launch { deskSeek.seekTo(progress, targetState = true) }
                            },
                            onDragDeskEnd = { commit ->
                              dragScope.launch {
                                try {
                                  if (commit) {
                                    deskSeek.animateTo(
                                      true,
                                      spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
                                    )
                                    navigate(ActiveOverlay.DESK)
                                  } else {
                                    deskSeek.animateTo(false, tween(240, easing = SettleEasing))
                                  }
                                } finally {
                                  gestureOwnsDesk = false
                                  gestures.end()
                                }
                              }
                            },
                            rightSwipeEnabled = true,
                            onRightSwipeStart = {
                              swipeReelPreviewing = true
                              gestures.begin()
                            },
                            onRightSwipeProgress = { p ->
                              dragScope.launch { swipeReelReveal.snapTo(p) }
                            },
                            onRightSwipeEnd = { commit ->
                              dragScope.launch {
                                try {
                                  if (commit) {
                                    swipePlayerOpen = true
                                    swipeReelReveal.animateTo(
                                      1f,
                                      if (reducedMotion) snap() else spring(dampingRatio = 0.82f, stiffness = 360f),
                                    )
                                  } else {
                                    swipeReelReveal.animateTo(
                                      0f,
                                      if (reducedMotion) snap() else tween(220, easing = SettleEasing),
                                    )
                                  }
                                } finally {
                                  swipeReelPreviewing = false
                                  gestures.end()
                                }
                              }
                            },
                          )
                        }
                        if (!windowLayout.useNavRail) {
                          NightTabs(tab, onSearch = { navigate(ActiveOverlay.NONE); searchTick++ }) { navigate(it.overlay) }
                        }
                      }
                    }
                    if (windowLayout.useNavRail) {
                      Row(Modifier.fillMaxSize()) {
                        NightNavRail(tab, onSearch = { navigate(ActiveOverlay.NONE); searchTick++ }) { navigate(it.overlay) }
                        mainContent(Modifier.weight(1f).fillMaxHeight())
                      }
                    } else {
                      mainContent(Modifier.fillMaxSize())
                    }
                  }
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
          StationSlip(station, uiState, roomState, pageActions, onDismiss = { peekStation = null })
        }
        shareStation?.let { station ->
          ShareTicketSheet(
            station = station,
            listenRoom = uiState.listenRoom,
            initialTab = shareInitialTab,
            onSendSystemShare = {
              actions.onShareTicket(station)
              closeShareSheet()
            },
            onStartHostRoom = actions.onStartHostRoom,
            onShareRoomInvite = actions.onShareRoomInvite,
            onLeaveListenRoom = actions.onLeaveListenRoom,
            onDismiss = ::closeShareSheet,
          )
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
            Row(
              modifier = Modifier
                .widthIn(max = 420.dp)
                .swipeToDismissCard(reducedMotion = reducedMotion, onDismiss = actions.onDismissStampToast)
                .background(colors.hide)
                .border(1.dp, colors.foilLine)
                .heightIn(min = 52.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Stamped. ${toast.city} is in your passport now.",
                color = colors.bone,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                  .weight(1f, fill = false)
                  .clickable(role = Role.Button, onClickLabel = "Open Passport") {
                    actions.onDismissStampToast()
                    navigate(ActiveOverlay.PASSPORT)
                  }
                  .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
              )
              IconButton(
                onClick = actions.onDismissStampToast,
                modifier = Modifier.size(48.dp),
              ) {
                Icon(Icons.Default.Close, contentDescription = "Dismiss stamp notice", tint = colors.dust, modifier = Modifier.size(18.dp))
              }
            }
          }
        }
        uiState.incomingRoom?.let { invite ->
          Box(
            Modifier.align(Alignment.BottomCenter).widthIn(max = 520.dp).fillMaxWidth().padding(16.dp)
              .swipeToDismissCard(reducedMotion = reducedMotion, onDismiss = actions.onDismissIncomingRoom)
              .background(colors.hide).border(1.dp, colors.foilLine)
              .semantics { liveRegion = LiveRegionMode.Polite },
          ) {
            Column(
              Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(
                modifier = Modifier.padding(end = 36.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                SignalTableIcon(tint = colors.foilText, size = 18.dp, live = true)
                Text(
                  text = if (invite.listeners <= 1) "A friend opened a live line" else "${invite.listeners} listening together",
                  color = colors.foilText,
                  style = MaterialTheme.typography.labelLarge,
                )
              }
              Text(
                text = invite.station.name,
                color = colors.bone,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = invite.station.primaryCity,
                color = colors.dust,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                  text = "PULL UP A CHAIR",
                  color = colors.foilText,
                  style = MaterialTheme.typography.labelLarge,
                  modifier = Modifier.heightIn(min = 48.dp)
                    .clickable(role = Role.Button, onClick = actions.onAcceptIncomingRoom)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                )
                Text(
                  text = "Not now",
                  color = colors.dust,
                  style = MaterialTheme.typography.labelLarge,
                  modifier = Modifier.heightIn(min = 48.dp)
                    .clickable(role = Role.Button, onClick = actions.onDismissIncomingRoom)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                )
              }
            }
            IconButton(
              onClick = actions.onDismissIncomingRoom,
              modifier = Modifier.align(Alignment.TopEnd).size(48.dp),
            ) {
              Icon(Icons.Default.Close, contentDescription = "Close live line invite", tint = colors.dust, modifier = Modifier.size(18.dp))
            }
          }
        }
        if (uiState.incomingRoom == null) {
          uiState.incomingTicket?.let { ticket ->
            Box(
              Modifier.align(Alignment.BottomCenter).widthIn(max = 520.dp).fillMaxWidth().padding(16.dp)
                .swipeToDismissCard(reducedMotion = reducedMotion, onDismiss = actions.onDismissIncomingTicket)
                .background(colors.hide).border(1.dp, colors.foilLine)
                .semantics { liveRegion = LiveRegionMode.Polite },
            ) {
              Column(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  "A friend sent you a ticket",
                  color = colors.dust,
                  style = MaterialTheme.typography.labelLarge,
                  modifier = Modifier.padding(end = 36.dp),
                )
                Text(ticket.name, color = colors.bone, style = MaterialTheme.typography.titleMedium)
                Text(ticket.primaryCity, color = colors.dust, style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  Text("Land here", color = colors.foilText, style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.heightIn(min = 48.dp)
                      .clickable(role = Role.Button, onClick = actions.onAcceptIncomingTicket).padding(12.dp))
                  Text("Not now", color = colors.dust, style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.heightIn(min = 48.dp)
                      .clickable(role = Role.Button, onClick = actions.onDismissIncomingTicket).padding(12.dp))
                }
              }
              IconButton(
                onClick = actions.onDismissIncomingTicket,
                modifier = Modifier.align(Alignment.TopEnd).size(48.dp),
              ) {
                Icon(Icons.Default.Close, contentDescription = "Close ticket invite", tint = colors.dust, modifier = Modifier.size(18.dp))
              }
            }
          }
        }
        if (updateReadyToInstall && uiState.incomingRoom == null && uiState.incomingTicket == null) {
          Box(
            Modifier.align(Alignment.BottomCenter).widthIn(max = 520.dp).fillMaxWidth().padding(16.dp)
              .swipeToDismissCard(reducedMotion = reducedMotion, onDismiss = actions.onDismissAppUpdate)
              .background(colors.hide).border(1.dp, colors.foilLine)
              .semantics { liveRegion = LiveRegionMode.Polite },
          ) {
            Column(
              Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                "A new Elsewhere is ready.",
                color = colors.bone,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(end = 36.dp),
              )
              Text("Downloaded quietly while you listened.", color = colors.dust, style = MaterialTheme.typography.bodySmall)
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                  text = "RESTART",
                  color = colors.foilText,
                  style = MaterialTheme.typography.labelLarge,
                  modifier = Modifier.heightIn(min = 48.dp)
                    .clickable(role = Role.Button, onClick = actions.onCompleteAppUpdate)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                )
                Text(
                  text = "Later",
                  color = colors.dust,
                  style = MaterialTheme.typography.labelLarge,
                  modifier = Modifier.heightIn(min = 48.dp)
                    .clickable(role = Role.Button, onClick = actions.onDismissAppUpdate)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                )
              }
            }
            IconButton(
              onClick = actions.onDismissAppUpdate,
              modifier = Modifier.align(Alignment.TopEnd).size(48.dp),
            ) {
              Icon(Icons.Default.Close, contentDescription = "Dismiss update notice", tint = colors.dust, modifier = Modifier.size(18.dp))
            }
          }
        }
        if (swipePlayerOpen || swipeReelPreviewing || swipeReelReveal.value > 0.01f) {
          Box(
            Modifier
              .fillMaxSize()
              .graphicsLayer {
                if (!reducedMotion) {
                  val p = swipeReelReveal.value.coerceIn(0f, 1f)
                  translationX = -(1f - p) * size.width * 0.28f
                  translationY = (1f - p) * 44.dp.toPx()
                  val s = 0.90f + 0.10f * p
                  scaleX = s
                  scaleY = s
                  alpha = (p * 1.45f).coerceIn(0f, 1f)
                }
              },
          ) {
            SwipePlayerScreen(
              stations = uiState.playQueue,
              roomState = roomState,
              actions = swipeActions,
              reducedMotion = reducedMotion,
              keptIds = uiState.keptIds,
              onClose = { swipePlayerOpen = false },
              backProgress = swipeBackProgress,
              layout = windowLayout.swipePlayerLayout,
              hingeBounds = windowLayout.hingeBounds,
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
private fun NightHeader(
  shareableStation: Station?,
  roomActive: Boolean,
  onShare: (Station) -> Unit,
  onOpenLiveRoom: () -> Unit,
  onSettings: () -> Unit,
) {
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
    if (shareableStation != null || roomActive) {
      IconButton(
        onClick = onOpenLiveRoom,
        modifier = Modifier.size(48.dp).semantics {
          contentDescription = if (roomActive) "Open live room pass" else "Listen together live"
        },
      ) {
        SignalTableIcon(
          tint = if (roomActive) colors.foilText else colors.bone,
          size = 20.dp,
          live = roomActive,
        )
      }
    }
    if (shareableStation != null) {
      val reduced = LocalReducedMotion.current
      val scope = rememberCoroutineScope()
      var shareTick by remember { mutableStateOf(0) }
      var shareLaunching by remember { mutableStateOf(false) }
      IconButton(
        onClick = {
          if (shareLaunching) return@IconButton
          shareLaunching = true
          shareTick++
          val waitMs = paperPlaneHandoffDelayMs(reduced)
          if (waitMs <= 0L) {
            shareLaunching = false
            onShare(shareableStation)
          } else {
            scope.launch {
              delay(waitMs)
              shareLaunching = false
              onShare(shareableStation)
            }
          }
        },
        modifier = Modifier.size(48.dp).semantics {
          contentDescription = "Share ${shareableStation.name}"
        },
      ) {
        PaperPlaneGlyph(
          tint = colors.bone,
          size = 19.dp,
          triggerTick = shareTick,
          reducedMotion = reduced,
        )
      }
    }
    IconButton(onClick = onSettings, modifier = Modifier.size(48.dp)) {
      Icon(Icons.Outlined.Tune, "Settings", tint = colors.bone)
    }
  }
}

@Composable
private fun NightNavRail(selected: NightTab, onSearch: () -> Unit, onSelect: (NightTab) -> Unit) {
  val colors = LocalElsewhereColors.current
  Row(Modifier.fillMaxHeight().background(colors.ink)) {
    Column(
      modifier = Modifier
        .width(76.dp)
        .fillMaxHeight()
        .padding(vertical = 8.dp)
        .selectableGroup(),
      verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      NightTab.entries.forEach { tab ->
        val current = selected == tab
        val tint = if (current) colors.foilText else colors.dust
        Box(
          Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .selectable(selected = current, role = Role.Tab, onClick = { onSelect(tab) }),
          contentAlignment = Alignment.Center,
        ) {
          if (current) {
            Box(
              Modifier
                .align(Alignment.CenterStart)
                .width(2.dp)
                .height(28.dp)
                .background(colors.foil),
            )
          }
          Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(tab.icon, contentDescription = tab.label, modifier = Modifier.size(22.dp), tint = tint)
            Text(
              text = tab.label.uppercase(),
              color = tint,
              style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = com.elsewheremusic.app.ui.theme.AzeretMonoFamily,
                fontSize = 10.sp,
                letterSpacing = 0.6.sp,
              ),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
      Box(
        Modifier
          .fillMaxWidth()
          .heightIn(min = 56.dp)
          .clickable(role = Role.Button, onClickLabel = "Search stations", onClick = onSearch),
        contentAlignment = Alignment.Center,
      ) {
        Column(
          modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(Icons.Filled.Search, contentDescription = "Search", modifier = Modifier.size(22.dp), tint = colors.dust)
          Text(
            text = "SEARCH",
            color = colors.dust,
            style = MaterialTheme.typography.labelSmall.copy(
              fontFamily = com.elsewheremusic.app.ui.theme.AzeretMonoFamily,
              fontSize = 10.sp,
              letterSpacing = 0.6.sp,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
    Box(Modifier.width(1.dp).fillMaxHeight().background(colors.rule))
  }
}

@Composable
private fun NightTabs(selected: NightTab, onSearch: () -> Unit, onSelect: (NightTab) -> Unit) {
  val colors = LocalElsewhereColors.current
  val reduced = LocalReducedMotion.current
  val sizeSpec = if (reduced) snap() else spring<androidx.compose.ui.unit.IntSize>(
    dampingRatio = 0.78f,
    stiffness = 420f,
  )
  Column(Modifier.fillMaxWidth().background(colors.ink)) {
    HorizontalDivider(color = colors.rule)
    Row(
      Modifier
        .fillMaxWidth()
        .padding(horizontal = 10.dp, vertical = 6.dp)
        .selectableGroup(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      NightTab.entries.forEach { tab ->
        val current = selected == tab
        val tint = if (current) colors.foilText else colors.dust
        Row(
          modifier = Modifier
            .heightIn(min = 44.dp)
            .animateContentSize(sizeSpec)
            .background(if (current) colors.foilWash else Color.Transparent)
            .then(if (current) Modifier.border(1.dp, colors.foilLine) else Modifier)
            .selectable(selected = current, role = Role.Tab, onClick = { onSelect(tab) })
            .semantics { contentDescription = tab.label }
            .padding(horizontal = if (current) 14.dp else 12.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            tab.icon,
            contentDescription = null,
            modifier = Modifier.size(if (current) 20.dp else 22.dp),
            tint = tint,
          )
          AnimatedVisibility(
            visible = current,
            enter = if (reduced) fadeIn(snap()) else fadeIn(spring(stiffness = 420f)),
            exit = if (reduced) fadeOut(snap()) else fadeOut(spring(stiffness = 420f)),
          ) {
            Text(
              text = tab.label.uppercase(),
              color = tint,
              style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = com.elsewheremusic.app.ui.theme.AzeretMonoFamily,
                fontSize = 11.sp,
                letterSpacing = 1.1.sp,
              ),
              maxLines = 1,
              overflow = TextOverflow.Clip,
            )
          }
        }
      }
      // Search lives in the bar: thumb reach, and it costs no extra row of screen.
      Box(
        Modifier
          .size(44.dp)
          .clickable(role = Role.Button, onClickLabel = "Search stations", onClick = onSearch),
        contentAlignment = Alignment.Center,
      ) {
        Icon(Icons.Filled.Search, contentDescription = "Search", modifier = Modifier.size(22.dp), tint = colors.dust)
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
