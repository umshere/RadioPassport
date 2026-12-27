package com.elsewheremusic.app.ui.night.desk

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.elsewheremusic.app.ui.night.hall.localDateLabel
import com.elsewheremusic.app.ui.night.hall.offsetAt
import androidx.compose.ui.unit.sp
import com.elsewheremusic.app.audio.CastStatus
import com.elsewheremusic.app.audio.RadioPlayerController
import com.elsewheremusic.app.audio.RoomState
import com.elsewheremusic.app.audio.SignalState
import com.elsewheremusic.app.data.KeeperDetour
import com.elsewheremusic.app.data.KeeperJourneyIntent
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.data.distanceKm
import com.elsewheremusic.app.data.formatDistanceLabel
import com.elsewheremusic.app.ui.HallUiState
import com.elsewheremusic.app.ui.night.AdaptiveTwoPane
import com.elsewheremusic.app.ui.night.CountryFlag
import com.elsewheremusic.app.ui.night.DeskLayout
import com.elsewheremusic.app.ui.night.LocalAnimatedVisibilityScope
import com.elsewheremusic.app.ui.night.LocalNightClock
import com.elsewheremusic.app.ui.night.LocalReducedMotion
import com.elsewheremusic.app.ui.night.MorphFloatSpring
import com.elsewheremusic.app.ui.night.NightActions
import com.elsewheremusic.app.ui.night.ReportRoomGesture
import com.elsewheremusic.app.ui.night.SectionLabel
import com.elsewheremusic.app.ui.night.SettleEasing
import com.elsewheremusic.app.ui.night.StationPlate
import com.elsewheremusic.app.ui.night.TabletopSplitPane
import com.elsewheremusic.app.ui.night.foilText
import com.elsewheremusic.app.ui.night.hourColor
import com.elsewheremusic.app.ui.night.shouldCommitDragClose
import com.elsewheremusic.app.ui.night.shouldCommitStationSwipe
import com.elsewheremusic.app.ui.theme.AzeretMonoFamily
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors
import java.time.Instant
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun DeskScreen(
  uiState: HallUiState,
  roomState: RoomState,
  actions: NightActions,
  onClose: () -> Unit,
  onPeek: (Station) -> Unit,
  modifier: Modifier = Modifier,
  layout: DeskLayout = DeskLayout.Compact,
  hingeBounds: Rect? = null,
) {
  val station = roomState.station ?: return
  val colors = LocalElsewhereColors.current
  val reduced = LocalReducedMotion.current
  var hopDirection by remember { mutableIntStateOf(1) }
  val deskActions = remember(actions) {
    actions.copy(
      onHopStation = { delta ->
        hopDirection = if (delta >= 0) 1 else -1
        actions.onHopStation(delta)
      },
    )
  }
  val journey = uiState.keeperJourney
  val offerFocus = remember { FocusRequester() }
  val languageFocus = remember { FocusRequester() }
  val cityFocus = remember { FocusRequester() }
  val questionFocus = remember { FocusRequester() }
  var returnFocus by rememberSaveable(station.uuid) { mutableStateOf<String?>(null) }
  var wasOpen by rememberSaveable(station.uuid) { mutableStateOf(false) }
  var keeperSheetOpen by rememberSaveable(station.uuid) { mutableStateOf(false) }
  val ticketOpen = journey.ticket != null
  LaunchedEffect(ticketOpen) {
    if (shouldAutoDismissKeeperSheet(ticketOpen, keeperSheetOpen)) {
      keeperSheetOpen = false
      if (returnFocus == "question") returnFocus = null
    }
    val closed = wasOpen && !ticketOpen
    wasOpen = ticketOpen
    if (!closed) return@LaunchedEffect
    val which = returnFocus ?: return@LaunchedEffect
    returnFocus = null
    if (journey.detour !is KeeperDetour.Idle || journey.pending) return@LaunchedEffect
    val requester = when (which) {
      "language" -> languageFocus.takeIf { journey.enabled }
      "city" -> cityFocus.takeIf { journey.enabled }
      "question" -> questionFocus.takeIf { keeperSheetOpen }
      else -> offerFocus.takeIf { journey.enabled && journey.offerVisible && journey.offer != null }
    }
    try {
      requester?.requestFocus()
    } catch (_: IllegalStateException) {
      // A station or layout change can remove the target while the ticket closes.
    }
  }
  val close by rememberUpdatedState(onClose)
  val density = LocalDensity.current
  val dismissThresholdPx = with(density) { 100.dp.toPx() }
  val latestThreshold by rememberUpdatedState(dismissThresholdPx)
  var drag by remember { mutableFloatStateOf(0f) }
  var dragging by remember { mutableStateOf(false) }
  var settleFrom by remember { mutableFloatStateOf(0f) }
  val headerVelocityTracker = remember { VelocityTracker() }
  ReportRoomGesture(dragging)
  val settle = animateFloatAsState(
    targetValue = if (dragging) 1f else 0f,
    animationSpec = if (reduced || dragging) snap() else tween(300, easing = SettleEasing),
    label = "deskDragReturn",
  )
  val pullDownDismissConnection = remember(reduced) {
    object : NestedScrollConnection {
      override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (reduced || source != NestedScrollSource.UserInput) return Offset.Zero
        if (drag > 0f && available.y < 0f) {
          val next = (drag + available.y).coerceAtLeast(0f)
          val consumedY = next - drag
          drag = next
          if (drag == 0f) dragging = false
          return Offset(0f, consumedY)
        }
        return Offset.Zero
      }

      override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
      ): Offset {
        if (reduced || source != NestedScrollSource.UserInput) return Offset.Zero
        if (available.y > 0f) {
          drag += available.y
          dragging = true
          return Offset(0f, available.y)
        }
        return Offset.Zero
      }

      override suspend fun onPreFling(available: Velocity): Velocity {
        if (drag <= 0f) return Velocity.Zero
        if (shouldCommitDragClose(drag, latestThreshold, available.y)) {
          close()
        } else {
          settleFrom = drag
          dragging = false
          drag = 0f
        }
        return available
      }

      override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        if (drag > 0f && dragging) {
          if (shouldCommitDragClose(drag, latestThreshold, available.y)) {
            close()
          } else {
            settleFrom = drag
            dragging = false
            drag = 0f
          }
          return available
        }
        return Velocity.Zero
      }
    }
  }
  val time = station.localHourAndClock(LocalNightClock.current ?: Instant.now())
  val stamped = station.uuid in uiState.stampedIds
  // The station's own hour lights the Desk, so it reads as that place, with a light scrim for the type.
  val panel = Brush.verticalGradient(
    listOf(colors.ink.copy(alpha = 0.10f), colors.ink.copy(alpha = 0.34f), colors.ink.copy(alpha = 0.62f)),
  )
  val deskHour = time?.first ?: com.elsewheremusic.app.data.HourBucket.NIGHT
  Box(
    modifier
      .nestedScroll(pullDownDismissConnection)
      .graphicsLayer {
        val currentOffset = if (reduced) 0f else if (dragging) drag else settleFrom * settle.value
        translationY = currentOffset
        alpha = if (reduced) 1f else (1f - (currentOffset / 900f)).coerceIn(0.85f, 1f)
      },
    contentAlignment = Alignment.TopCenter,
  ) {
    Box(Modifier.matchParentSize().deskPanelBounds()) {
      com.elsewheremusic.app.ui.components.AuroraBackdrop(
        bucket = deskHour,
        isPlaying = roomState.signal == SignalState.LIVE,
        reducedMotion = reduced,
        modifier = Modifier.matchParentSize(),
      )
      Box(Modifier.matchParentSize().background(panel))
    }
    val headerGestureModifier = Modifier.pointerInput(reduced) {
      detectVerticalDragGestures(
        onDragStart = {
          headerVelocityTracker.resetTracking()
          drag = 0f
          dragging = true
        },
        onVerticalDrag = { change, dy ->
          headerVelocityTracker.addPosition(change.uptimeMillis, change.position)
          drag = (drag + dy).coerceAtLeast(0f)
        },
        onDragCancel = {
          settleFrom = drag
          dragging = false
          drag = 0f
        },
        onDragEnd = {
          val velocityY = headerVelocityTracker.calculateVelocity().y
          if (shouldCommitDragClose(drag, latestThreshold, velocityY)) {
            close()
            // Keep the translated position as the shared transition takes over.
          } else {
            settleFrom = drag
            dragging = false
            drag = 0f
          }
        },
      )
    }

    when (layout) {
      DeskLayout.Expanded -> {
        Column(Modifier.widthIn(max = 1080.dp).fillMaxSize().imePadding()) {
          DeskHeader(roomState, onClose, { onPeek(station) }, headerGestureModifier)
          AdaptiveTwoPane(
            hingeBounds = hingeBounds,
            defaultLeadingWeight = 0.46f,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            leading = {
              Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                  .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                SwipeableDeskStage(
                  station = station,
                  hopDirection = hopDirection,
                  reduced = reduced,
                  onHop = deskActions.onHopStation,
                ) { target ->
                  Column(
                    Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    DeskPlaceHeader(target, target.localHourAndClock(LocalNightClock.current ?: Instant.now()))
                    DeskPlate(target, 168.dp)
                    DeskStationIdentity(target)
                    DeskNowPlayingBlock(roomState, deskActions.onOpenSwipePlayer)
                  }
                }
                DeskTransport(roomState, stamped, deskActions)
                DeskStampLine(station, roomState, stamped)
                DeskQuickActions(station, uiState, deskActions)
              }
            },
            trailing = {
              Column(Modifier.fillMaxSize()) {
                Column(
                  Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  DeskEditorialContent(
                    station = station,
                    uiState = uiState,
                    roomState = roomState,
                    actions = actions,
                    offerFocus = offerFocus,
                    languageFocus = languageFocus,
                    cityFocus = cityFocus,
                    onReturnFocus = { returnFocus = it },
                    onOpenKeeperSheet = { keeperSheetOpen = true },
                  )
                }
                if (journey.enabled) {
                  KeeperJourneyBottom(journey, actions.keeperJourney)
                }
              }
            },
          )
        }
      }
      DeskLayout.Tabletop -> {
        TabletopSplitPane(
          hingeBounds = hingeBounds,
          defaultTopWeight = 0.48f,
          modifier = Modifier.fillMaxSize().imePadding(),
          top = {
            Column(
              Modifier.fillMaxSize().padding(bottom = 8.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              DeskHeader(roomState, onClose, { onPeek(station) }, headerGestureModifier)
              SwipeableDeskStage(
                station = station,
                hopDirection = hopDirection,
                reduced = reduced,
                onHop = deskActions.onHopStation,
                modifier = Modifier.weight(1f).widthIn(max = 640.dp).fillMaxWidth().padding(horizontal = 16.dp),
              ) { target ->
                Column(
                  Modifier.fillMaxSize(),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                ) {
                  DeskPlaceHeader(target, target.localHourAndClock(LocalNightClock.current ?: Instant.now()))
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    DeskPlate(target, 112.dp)
                    Column(
                      modifier = Modifier.weight(1f),
                      horizontalAlignment = Alignment.Start,
                      verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                      DeskStationIdentity(target, alignStart = true)
                      DeskNowPlayingBlock(roomState, deskActions.onOpenSwipePlayer, alignStart = true)
                    }
                  }
                }
              }
            }
          },
          bottom = {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
              Column(
                Modifier.weight(1f).widthIn(max = 640.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                  .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                DeskTransport(roomState, stamped, deskActions)
                DeskStampLine(station, roomState, stamped)
                DeskQuickActions(station, uiState, deskActions)
                DeskEditorialContent(
                  station = station,
                  uiState = uiState,
                  roomState = roomState,
                  actions = actions,
                  offerFocus = offerFocus,
                  languageFocus = languageFocus,
                  cityFocus = cityFocus,
                  onReturnFocus = { returnFocus = it },
                  onOpenKeeperSheet = { keeperSheetOpen = true },
                )
              }
              if (journey.enabled) {
                Box(Modifier.widthIn(max = 640.dp).fillMaxWidth()) {
                  KeeperJourneyBottom(journey, actions.keeperJourney)
                }
              }
            }
          },
        )
      }
      DeskLayout.Compact -> {
        BoxWithConstraints(Modifier.widthIn(max = 540.dp).fillMaxSize().imePadding()) {
          val compactTransport = ticketOpen && maxHeight < FullTransportMinHeight
          // The artwork gives way first, so Play and the hops stay above an open ticket.
          val showPlate = !ticketOpen || maxHeight >= PlateWithTicketMinHeight
          Column(Modifier.fillMaxSize()) {
            if (compactTransport) {
              // Reserve a real transport row even when the remaining window is very short.
              Row(
                Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(station.name, Modifier.weight(1f), color = colors.bone, maxLines = 1, overflow = TextOverflow.Ellipsis)
                IconButton({ deskActions.onHopStation(-1) }, Modifier.size(48.dp)) {
                  Icon(Icons.Default.SkipPrevious, "Previous station", tint = colors.bone)
                }
                PlaySeal(roomState, stamped, deskActions)
                IconButton({ deskActions.onHopStation(1) }, Modifier.size(48.dp)) {
                  Icon(Icons.Default.SkipNext, "Next station", tint = colors.bone)
                }
              }
            } else {
              DeskHeader(roomState, onClose, { onPeek(station) }, headerGestureModifier)
            }
            Column(
              Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              SwipeableDeskStage(
                station = station,
                hopDirection = hopDirection,
                reduced = reduced,
                onHop = deskActions.onHopStation,
              ) { target ->
                Column(
                  Modifier.fillMaxWidth(),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  DeskPlaceHeader(target, target.localHourAndClock(LocalNightClock.current ?: Instant.now()))
                  if (showPlate) DeskPlate(target, 168.dp)
                  DeskStationIdentity(target)
                  DeskNowPlayingBlock(roomState, deskActions.onOpenSwipePlayer)
                }
              }
              if (!compactTransport) DeskTransport(roomState, stamped, deskActions)
              DeskStampLine(station, roomState, stamped)
              DeskQuickActions(station, uiState, deskActions)
              DeskEditorialContent(
                station = station,
                uiState = uiState,
                roomState = roomState,
                actions = actions,
                offerFocus = offerFocus,
                languageFocus = languageFocus,
                cityFocus = cityFocus,
                onReturnFocus = { returnFocus = it },
                onOpenKeeperSheet = { keeperSheetOpen = true },
              )
            }
            if (journey.enabled) {
              KeeperJourneyBottom(journey, actions.keeperJourney)
            }
          }
        }
      }
    }
    if (keeperSheetOpen) {
      KeeperDeskSheet(
        station = station,
        state = uiState,
        actions = actions,
        songArtist = roomState.nowPlayingArtist,
        questionFocus = questionFocus,
        onTypedQuestion = { returnFocus = "question" },
        onJourneyChoice = { intent ->
          returnFocus = if (intent == KeeperJourneyIntent.LANGUAGE_ABROAD) "language" else "city"
          actions.keeperJourney.onChoice(intent)
        },
        onDismiss = { keeperSheetOpen = false },
      )
    }
  }
}

@Composable
private fun DeskPlaceHeader(
  station: Station,
  time: Pair<com.elsewheremusic.app.data.HourBucket, String>?,
) {
  val colors = LocalElsewhereColors.current
  Row(
    Modifier.fillMaxWidth().heightIn(min = 48.dp),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (!station.countryCode.isNullOrBlank()) CountryFlag(station.countryCode)
    val deskNow = LocalNightClock.current ?: Instant.now()
    val placeName = remember(station) {
      val city = station.primaryCity
      val country = station.country.takeIf { it.isNotBlank() }
      if (country != null && !city.equals(country, ignoreCase = true)) "$city, $country" else station.placeLabel
    }
    val dateLine = remember(station, deskNow, time?.first) {
      listOfNotNull(
        station.localDateLabel(deskNow)?.uppercase(Locale.ROOT),
        time?.first?.label?.uppercase(Locale.ROOT),
        station.offsetAt(deskNow)?.replace("UTC", "UTC")?.replace(":00", ""),
      ).joinToString(" · ")
    }
    Column(Modifier.weight(1f)) {
      Text(placeName, style = MaterialTheme.typography.titleSmall, color = colors.bone, maxLines = 1, overflow = TextOverflow.Ellipsis)
      if (dateLine.isNotEmpty()) SectionLabel(dateLine, color = colors.dust)
    }
    if (time != null) {
      Text(
        time.second,
        style = MaterialTheme.typography.bodyLarge.copy(fontFamily = com.elsewheremusic.app.ui.theme.SchibstedGroteskFamily),
        fontSize = 38.sp,
        lineHeight = 42.sp,
        letterSpacing = (-0.02).em,
        color = colors.hourColor(time.first),
      )
    }
  }
}

@Composable
private fun DeskStationIdentity(station: Station, alignStart: Boolean = false) {
  val colors = LocalElsewhereColors.current
  val align = if (alignStart) Alignment.Start else Alignment.CenterHorizontally
  val textAlign = if (alignStart) TextAlign.Start else TextAlign.Center
  Column(horizontalAlignment = align, verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Text(
      station.name, style = MaterialTheme.typography.titleMedium, fontSize = if (alignStart) 22.sp else 26.sp,
      lineHeight = if (alignStart) 27.sp else 32.sp, color = colors.bone, textAlign = textAlign,
      maxLines = if (alignStart) 2 else Int.MAX_VALUE, overflow = TextOverflow.Ellipsis,
    )
    val facts = station.resolvedTags.take(3)
    if (facts.isNotEmpty()) {
      Text(
        facts.joinToString(" · ").uppercase(Locale.ROOT),
        style = MaterialTheme.typography.labelLarge,
        color = colors.dust,
        textAlign = textAlign,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun DeskNowPlayingBlock(
  roomState: RoomState,
  onOpenSwipePlayer: () -> Unit,
  alignStart: Boolean = false,
) {
  val colors = LocalElsewhereColors.current
  Column(horizontalAlignment = if (alignStart) Alignment.Start else Alignment.CenterHorizontally) {
    Text("NOW PLAYING", style = MaterialTheme.typography.labelLarge, color = colors.dust)
    Box(
      Modifier.fillMaxWidth().heightIn(min = 48.dp)
        .clickable(role = Role.Button, onClickLabel = "Open full-screen now playing", onClick = onOpenSwipePlayer),
      contentAlignment = if (alignStart) Alignment.CenterStart else Alignment.Center,
    ) {
      StationTitle(
        title = roomState.nowPlayingTitle,
        textAlign = if (alignStart) TextAlign.Start else TextAlign.Center,
        horizontalPadding = if (alignStart) 0.dp else 8.dp,
      )
    }
  }
}

@Composable
private fun DeskStampLine(station: Station, roomState: RoomState, stamped: Boolean) {
  val colors = LocalElsewhereColors.current
  val stampLine = when {
    stamped -> "Stamped · ${station.primaryCity} is in your passport"
    roomState.signal == SignalState.LIVE && roomState.listenSeconds < 60 ->
      "Stamp lands in ${60 - roomState.listenSeconds}s"
    else -> "${roomState.listenSeconds.coerceIn(0, 60)}s of 60s toward a stamp"
  }
  Text(
    stampLine.uppercase(Locale.ROOT), style = MaterialTheme.typography.labelLarge,
    color = colors.dust, textAlign = TextAlign.Center,
  )
}

@Composable
private fun DeskQuickActions(station: Station, uiState: HallUiState, actions: NightActions) {
  val colors = LocalElsewhereColors.current
  val reduced = LocalReducedMotion.current
  val scope = rememberCoroutineScope()
  var ticketTick by remember { mutableIntStateOf(0) }
  var ticketLaunching by remember { mutableStateOf(false) }
  Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    KeepStationButton(station, uiState, actions, Modifier.weight(1f))
    Row(
      modifier = Modifier
        .weight(1f)
        .widthIn(min = 48.dp)
        .heightIn(min = 48.dp)
        .clickable(enabled = !ticketLaunching, role = Role.Button) {
          ticketLaunching = true
          ticketTick++
          val waitMs = paperPlaneHandoffDelayMs(reduced)
          if (waitMs <= 0L) {
            ticketLaunching = false
            actions.onShareTicket(station)
          } else {
            scope.launch {
              delay(waitMs)
              ticketLaunching = false
              actions.onShareTicket(station)
            }
          }
        }
        .padding(horizontal = 8.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      PaperPlaneGlyph(tint = colors.bone, size = 17.dp, triggerTick = ticketTick, reducedMotion = reduced)
      Text("Ticket", style = MaterialTheme.typography.bodySmall, color = colors.bone, textAlign = TextAlign.Center)
    }
    DeskButton("Stop", actions.onStopPlayback, Modifier.weight(1f), icon = Icons.Default.Stop)
  }
  val room = uiState.listenRoom
  val roomActive = room.isActive
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 48.dp)
      .background(if (roomActive) colors.foilWash else colors.ink.copy(alpha = 0.45f))
      .border(1.dp, if (roomActive) colors.foil else colors.foilLine)
      .clickable(role = Role.Button, onClickLabel = "Listen together live") {
        actions.onStartHostRoom(station)
      }
      .padding(horizontal = 12.dp, vertical = 10.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    SignalTableIcon(tint = colors.foilText, size = 18.dp, live = roomActive)
    Text(
      text = if (roomActive) "Open line · ${room.listeners.coerceAtLeast(1)}" else "Listen together",
      style = MaterialTheme.typography.labelLarge,
      color = colors.foilText,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun DeskEditorialContent(
  station: Station,
  uiState: HallUiState,
  roomState: RoomState,
  actions: NightActions,
  offerFocus: FocusRequester,
  languageFocus: FocusRequester,
  cityFocus: FocusRequester,
  onReturnFocus: (String) -> Unit,
  onOpenKeeperSheet: () -> Unit,
) {
  val colors = LocalElsewhereColors.current
  val journey = uiState.keeperJourney
  val transition = LocalAnimatedVisibilityScope.current?.transition
  val exposed = journey.enabled && journey.offerVisible && (transition == null ||
    (transition.currentState == EnterExitState.Visible && transition.targetState == EnterExitState.Visible))
  val offerVisibilityModifier = if (!exposed) Modifier else Modifier.onGloballyPositioned { layout ->
    val bounds = layout.boundsInWindow()
    val area = layout.size.width.toFloat() * layout.size.height
    if (area > 0f) actions.keeperJourney.onOfferVisibility(bounds.width * bounds.height / area)
  }
  if (roomState.hasFailed) {
    Column(
      Modifier.fillMaxWidth().background(colors.leather).border(1.dp, colors.rule).padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(roomState.errorMessage ?: "Station unreachable", color = colors.lacquerText)
      DeskButton("Next nearby →", actions.onTryNextStation)
    }
  }
  KeeperDeskCard(
    station = station,
    state = uiState,
    actions = actions,
    songArtist = roomState.nowPlayingArtist,
    offerFocus = offerFocus,
    languageFocus = languageFocus,
    cityFocus = cityFocus,
    offerVisibilityModifier = offerVisibilityModifier,
    onOpenOfferTicket = {
      onReturnFocus("offer")
      actions.keeperJourney.onOpenTicket()
    },
    onJourneyChoice = { intent ->
      onReturnFocus(if (intent == KeeperJourneyIntent.LANGUAGE_ABROAD) "language" else "city")
      actions.keeperJourney.onChoice(intent)
    },
    onOpenSheet = onOpenKeeperSheet,
  )
  if (uiState.nearbyStations.isNotEmpty()) {
    NearbyStations(station, uiState.nearbyStations, actions)
  }
}

/** Below these, first the artwork and then the full header no longer fit above an open ticket. */
private val PlateWithTicketMinHeight = 800.dp
private val FullTransportMinHeight = 620.dp

@Composable
private fun DeskHeader(room: RoomState, close: () -> Unit, peek: () -> Unit, modifier: Modifier) {
  val colors = LocalElsewhereColors.current
  val live = room.signal == SignalState.LIVE
  val tint = if (live) colors.ether else if (room.hasFailed) colors.lacquerText else colors.dust
  Box(modifier.fillMaxWidth().padding(top = 4.dp)) {
    Box(Modifier.align(Alignment.TopCenter).width(40.dp).height(3.dp).background(colors.dust.copy(alpha = 0.45f)))
    Row(
      Modifier.fillMaxWidth().padding(top = 6.dp, start = 6.dp, end = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(close, Modifier.size(48.dp)) {
        Icon(Icons.Default.KeyboardArrowDown, "Close the desk", tint = colors.bone)
      }
      Row(
        Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(Modifier.size(7.dp).background(if (live) tint else colors.ink, CircleShape).border(1.dp, tint, CircleShape))
        SectionLabel(room.signalLabel, color = tint)
      }
      IconButton(peek, Modifier.size(48.dp)) {
        Icon(Icons.Default.MoreHoriz, "Station slip", tint = colors.bone)
      }
    }
  }
}

@Composable
private fun DeskTransport(room: RoomState, stamped: Boolean, actions: NightActions) {
  val colors = LocalElsewhereColors.current
  BoxWithConstraints(Modifier.fillMaxWidth()) {
    val compact = maxWidth < 280.dp
    val hasSpeaker = room.castStatus != CastStatus.OFF
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (compact) Arrangement.Center else Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (!compact) SleepControl(room, actions, Modifier.weight(1f))
        IconButton({ actions.onHopStation(-1) }, Modifier.size(48.dp)) {
          Icon(Icons.Default.SkipPrevious, "Previous station", tint = colors.bone)
        }
        PlaySeal(room, stamped, actions, large = true)
        IconButton({ actions.onHopStation(1) }, Modifier.size(48.dp)) {
          Icon(Icons.Default.SkipNext, "Next station", tint = colors.bone)
        }
        if (!compact) {
          if (hasSpeaker) SpeakerControl(room, actions, Modifier.weight(1f))
          else Box(Modifier.weight(1f))
        }
      }
      if (compact) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally)) {
          SleepControl(room, actions)
          if (hasSpeaker) SpeakerControl(room, actions)
        }
      }
      if (room.castStatus == CastStatus.CONNECTED && !room.castDeviceName.isNullOrBlank()) {
        Text("Casting on ${room.castDeviceName}", style = MaterialTheme.typography.bodySmall, color = colors.dust)
      }
    }
  }
}

@Composable
private fun SleepControl(room: RoomState, actions: NightActions, modifier: Modifier = Modifier) {
  val choices = RadioPlayerController.SLEEP_CHOICES
  val next = choices.getOrNull(choices.indexOf(room.sleepMinutesSelected) + 1)
  TransportCell(
    room.sleepMinutesLeft?.let { "Sleep ${it}m" } ?: "Sleep off",
    "Change sleep timer",
    Icons.Outlined.Bedtime,
    modifier,
  ) {
    if (next == null) actions.onCancelSleepTimer() else actions.onStartSleepTimer(next)
  }
}

@Composable
private fun SpeakerControl(room: RoomState, actions: NightActions, modifier: Modifier = Modifier) {
  val casting = room.castStatus == CastStatus.CONNECTED
  TransportCell(
    if (casting) "Casting" else if (room.castStatus == CastStatus.CONNECTING) "Connecting" else "Speaker",
    "Open speaker picker",
    if (casting) Icons.Default.CastConnected else Icons.Default.Cast,
    modifier,
    actions.onOpenCastPicker,
  )
}

@Composable
private fun TransportCell(label: String, hint: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
  val colors = LocalElsewhereColors.current
  Column(
    modifier.widthIn(min = 48.dp).heightIn(min = 48.dp)
      .clickable(role = Role.Button, onClickLabel = hint, onClick = onClick),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
      Icon(icon, null, tint = colors.bone, modifier = Modifier.size(21.dp))
    }
    Text(label, style = MaterialTheme.typography.bodySmall, color = colors.dust, textAlign = TextAlign.Center)
  }
}

@Composable
private fun NearbyStations(station: Station, nearby: List<Station>, actions: NightActions) {
  val colors = LocalElsewhereColors.current
  Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    SectionLabel("Nearby stations", color = colors.dust)
    nearby.forEach { candidate ->
      val distance = remember(station, candidate) {
        val lat = station.latitude
        val lon = station.longitude
        val otherLat = candidate.latitude
        val otherLon = candidate.longitude
        if (lat != null && lon != null && otherLat != null && otherLon != null) {
          formatDistanceLabel(distanceKm(lat, lon, otherLat, otherLon)).takeIf { it.isNotBlank() }
        } else null
      }
      HorizontalDivider(color = colors.rule)
      Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        StationPlate(candidate)
        Column(Modifier.weight(1f)) {
          Text(
            candidate.name, style = MaterialTheme.typography.titleSmall, color = colors.bone,
            maxLines = 2, overflow = TextOverflow.Ellipsis,
          )
          Text(
            listOfNotNull(candidate.placeLabel, distance).joinToString(" · "),
            style = MaterialTheme.typography.bodySmall, color = colors.dust,
          )
        }
        DeskButton("Hop", { actions.onTuneStation(candidate) })
      }
    }
  }
}

/**
 * Spotify-style horizontal station switcher on the Desk hero block.
 * Strictly locks to horizontal drags so vertical scroll and pull-down dismiss stay untouched.
 */
@Composable
private fun SwipeableDeskStage(
  station: Station,
  hopDirection: Int,
  reduced: Boolean,
  onHop: (Int) -> Unit,
  modifier: Modifier = Modifier,
  content: @Composable (Station) -> Unit,
) {
  val colors = LocalElsewhereColors.current
  val haptic = LocalHapticFeedback.current
  val scope = rememberCoroutineScope()
  val dragX = remember { Animatable(0f) }
  val velocityTracker = remember { VelocityTracker() }
  val latestOnHop by rememberUpdatedState(onHop)
  val latestDirection by rememberUpdatedState(hopDirection)

  Box(
    modifier = modifier
      .fillMaxWidth()
      .pointerInput(station.uuid, reduced) {
        val thresholdPx = 72.dp.toPx()
        awaitEachGesture {
          val down = awaitFirstDown(requireUnconsumed = false)
          var horizontalLocked = false
          var totalDx = 0f
          velocityTracker.resetTracking()
          val dragPointer = awaitTouchSlopOrCancellation(down.id) { change, overSlop ->
            if (abs(overSlop.x) > abs(overSlop.y)) {
              horizontalLocked = true
              totalDx = overSlop.x
              change.consume()
            }
          }
          if (dragPointer == null || !horizontalLocked) return@awaitEachGesture

          scope.launch { dragX.snapTo(totalDx) }
          val released = drag(dragPointer.id) { change ->
            totalDx += change.positionChange().x
            velocityTracker.addPosition(change.uptimeMillis, change.position)
            scope.launch { dragX.snapTo(totalDx) }
            change.consume()
          }
          val velX = velocityTracker.calculateVelocity().x
          val hop = if (released) shouldCommitStationSwipe(totalDx, thresholdPx, velX) else 0
          if (hop != 0) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            latestOnHop(hop)
            scope.launch { dragX.snapTo(0f) }
          } else {
            scope.launch { dragX.animateTo(0f, if (reduced) snap() else MorphFloatSpring) }
          }
        }
      },
  ) {
    // Subtle edge cues revealed during a horizontal station drag.
    Text(
      text = "← PREV",
      style = MaterialTheme.typography.labelSmall.copy(
        fontFamily = AzeretMonoFamily,
        fontSize = 11.sp,
        letterSpacing = 1.4.sp,
      ),
      color = colors.foilText,
      modifier = Modifier
        .align(Alignment.CenterStart)
        .padding(start = 4.dp)
        .graphicsLayer {
          alpha = (dragX.value / 110.dp.toPx()).coerceIn(0f, 1f)
        },
    )
    Text(
      text = "NEXT →",
      style = MaterialTheme.typography.labelSmall.copy(
        fontFamily = AzeretMonoFamily,
        fontSize = 11.sp,
        letterSpacing = 1.4.sp,
      ),
      color = colors.foilText,
      modifier = Modifier
        .align(Alignment.CenterEnd)
        .padding(end = 4.dp)
        .graphicsLayer {
          alpha = (-dragX.value / 110.dp.toPx()).coerceIn(0f, 1f)
        },
    )
    Box(
      Modifier
        .fillMaxWidth()
        .graphicsLayer {
          val raw = dragX.value
          if (raw != 0f) {
            val frac = (abs(raw) / 220.dp.toPx()).coerceIn(0f, 1f)
            translationX = raw
            cameraDistance = 12f * density
            rotationY = if (reduced) 0f else (raw / 22f).coerceIn(-16f, 16f)
            val s = 1f - 0.04f * frac
            scaleX = s
            scaleY = s
            alpha = 1f - 0.18f * frac
          }
        },
    ) {
      AnimatedContent(
        targetState = station,
        contentKey = { it.uuid },
        transitionSpec = {
          if (reduced) {
            EnterTransition.None togetherWith ExitTransition.None
          } else {
            val sign = if (latestDirection >= 0) 1 else -1
            val enter = slideInHorizontally(spring(dampingRatio = 0.86f, stiffness = 360f)) { w -> (w * 0.28f * sign).toInt() } +
              scaleIn(initialScale = 0.94f, animationSpec = spring(dampingRatio = 0.86f, stiffness = 360f)) +
              fadeIn(tween(220, easing = SettleEasing))
            val exit = slideOutHorizontally(tween(200, easing = SettleEasing)) { w -> (-w * 0.28f * sign).toInt() } +
              scaleOut(targetScale = 0.94f, animationSpec = tween(200, easing = SettleEasing)) +
              fadeOut(tween(180, easing = SettleEasing))
            enter togetherWith exit
          }
        },
        label = "deskStationHop",
      ) { target ->
        content(target)
      }
    }
  }
}
