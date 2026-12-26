package com.elsewheremusic.app.ui.night.desk

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.ui.input.pointer.positionChange
import com.elsewheremusic.app.audio.RoomState
import com.elsewheremusic.app.ui.HallUiState
import com.elsewheremusic.app.ui.components.BreathOrb
import com.elsewheremusic.app.ui.components.SignalReturnBar
import com.elsewheremusic.app.ui.night.CountryFlag
import com.elsewheremusic.app.ui.night.LocalNightClock
import com.elsewheremusic.app.ui.night.LocalReducedMotion
import com.elsewheremusic.app.ui.night.MorphFloatSpring
import com.elsewheremusic.app.ui.night.NightActions
import com.elsewheremusic.app.ui.night.foilText
import com.elsewheremusic.app.ui.night.hourColor
import com.elsewheremusic.app.ui.night.shouldCommitDragOpen
import com.elsewheremusic.app.ui.night.shouldCommitRightSwipe
import com.elsewheremusic.app.ui.night.shouldCommitStationSwipe
import com.elsewheremusic.app.ui.theme.AzeretMonoFamily
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors
import java.time.Instant
import kotlin.math.abs
import kotlinx.coroutines.launch

@Composable
fun MiniPlayer(
  uiState: HallUiState,
  roomState: RoomState,
  actions: NightActions,
  onOpen: () -> Unit,
  onOpenSwipe: () -> Unit = actions.onOpenSwipePlayer,
  modifier: Modifier = Modifier,
  deskDragEnabled: Boolean = false,
  onDragDeskStart: () -> Unit = {},
  onDragDeskProgress: (Float) -> Unit = {},
  onDragDeskEnd: (Boolean) -> Unit = {},
  rightSwipeEnabled: Boolean = false,
  onRightSwipeStart: () -> Unit = {},
  onRightSwipeProgress: (Float) -> Unit = {},
  onRightSwipeEnd: (Boolean) -> Unit = {},
) {
  val station = roomState.station ?: return
  val colors = LocalElsewhereColors.current
  val reduced = LocalReducedMotion.current
  val time = station.localHourAndClock(LocalNightClock.current ?: Instant.now())
  val accent = time?.first?.let { colors.hourColor(it) } ?: colors.foilText
  val latestDragStart by rememberUpdatedState(onDragDeskStart)
  val latestDragProgress by rememberUpdatedState(onDragDeskProgress)
  val latestDragEnd by rememberUpdatedState(onDragDeskEnd)
  val latestRightStart by rememberUpdatedState(onRightSwipeStart)
  val latestRightProgress by rememberUpdatedState(onRightSwipeProgress)
  val latestRightEnd by rememberUpdatedState(onRightSwipeEnd)
  val latestOpenSwipe by rememberUpdatedState(onOpenSwipe)
  val velocityTracker = remember { VelocityTracker() }
  val scope = rememberCoroutineScope()
  val rightProgress = remember { Animatable(0f) }
  val leftProgress = remember { Animatable(0f) }

  Box(
    modifier
      .clipToBounds()
      .pointerInput(station.uuid, deskDragEnabled, rightSwipeEnabled) {
        val verticalTravelPx = 240.dp.toPx()
        val horizontalTravelPx = 200.dp.toPx()
        val leftSwipeTravelPx = 120.dp.toPx()
        val leftSwipeThresholdPx = 64.dp.toPx()
        val swipeFallbackPx = 32.dp.toPx()
        awaitEachGesture {
          val down = awaitFirstDown(requireUnconsumed = false)
          var axis = 0 // 1 = vertical desk drag, 2 = horizontal right swipe, 3 = fallback vertical swipe, 4 = horizontal left swipe (next station)
          var totalDy = 0f
          var totalDx = 0f
          var progress = 0f
          velocityTracker.resetTracking()
          val dragPointer = awaitTouchSlopOrCancellation(down.id) { change, overSlop ->
            val dx = overSlop.x
            val dy = overSlop.y
            when {
              rightSwipeEnabled && abs(dx) > abs(dy) && dx > 0f -> {
                axis = 2
                totalDx = dx.coerceAtLeast(0f)
                change.consume()
              }
              abs(dx) > abs(dy) && dx < 0f -> {
                axis = 4
                totalDx = dx.coerceAtMost(0f)
                change.consume()
              }
              deskDragEnabled && abs(dy) >= abs(dx) && dy < 0f -> {
                axis = 1
                totalDy = dy.coerceAtMost(0f)
                change.consume()
              }
              !deskDragEnabled && abs(dy) >= abs(dx) && dy < 0f -> {
                axis = 3
                totalDy = dy
                change.consume()
              }
            }
          }
          if (dragPointer == null || axis == 0) return@awaitEachGesture

          when (axis) {
            1 -> {
              latestDragStart()
              progress = (-totalDy / verticalTravelPx).coerceIn(0f, 1f)
              latestDragProgress(progress)
              val released = drag(dragPointer.id) { change ->
                val delta = change.positionChange()
                totalDy = (totalDy + delta.y).coerceAtMost(0f)
                velocityTracker.addPosition(change.uptimeMillis, change.position)
                progress = (-totalDy / verticalTravelPx).coerceIn(0f, 1f)
                latestDragProgress(progress)
                change.consume()
              }
              val velY = velocityTracker.calculateVelocity().y
              latestDragEnd(released && shouldCommitDragOpen(progress, velY))
            }
            2 -> {
              latestRightStart()
              progress = (totalDx / horizontalTravelPx).coerceIn(0f, 1f)
              scope.launch { rightProgress.snapTo(progress) }
              latestRightProgress(progress)
              val released = drag(dragPointer.id) { change ->
                val delta = change.positionChange()
                totalDx = (totalDx + delta.x).coerceAtLeast(0f)
                velocityTracker.addPosition(change.uptimeMillis, change.position)
                progress = (totalDx / horizontalTravelPx).coerceIn(0f, 1f)
                scope.launch { rightProgress.snapTo(progress) }
                latestRightProgress(progress)
                change.consume()
              }
              val velX = velocityTracker.calculateVelocity().x
              val commit = released && shouldCommitRightSwipe(progress, velX)
              latestRightEnd(commit)
              scope.launch { rightProgress.animateTo(0f, MorphFloatSpring) }
            }
            3 -> {
              val released = drag(dragPointer.id) { change ->
                totalDy += change.positionChange().y
                change.consume()
              }
              if (released && totalDy < -swipeFallbackPx) latestOpenSwipe()
            }
            4 -> {
              progress = (-totalDx / leftSwipeTravelPx).coerceIn(0f, 1f)
              scope.launch { leftProgress.snapTo(progress) }
              val released = drag(dragPointer.id) { change ->
                val delta = change.positionChange()
                totalDx = (totalDx + delta.x).coerceAtMost(0f)
                velocityTracker.addPosition(change.uptimeMillis, change.position)
                progress = (-totalDx / leftSwipeTravelPx).coerceIn(0f, 1f)
                scope.launch { leftProgress.snapTo(progress) }
                change.consume()
              }
              val velX = velocityTracker.calculateVelocity().x
              if (released && shouldCommitStationSwipe(totalDx, leftSwipeThresholdPx, velX) == 1) {
                actions.onHopStation(1)
              }
              scope.launch { leftProgress.animateTo(0f, if (reduced) snap() else MorphFloatSpring) }
            }
          }
        }
      },
  ) {
    // Glowing leading trail revealed when swiping right to unfurl the full-screen SwipePlayer.
    Box(
      Modifier
        .matchParentSize()
        .graphicsLayer { alpha = rightProgress.value.coerceIn(0f, 1f) }
        .background(
          Brush.horizontalGradient(
            0f to accent.copy(alpha = 0.34f),
            0.45f to colors.foilWash,
            1f to colors.hide,
          ),
        ),
      contentAlignment = Alignment.CenterStart,
    ) {
      Text(
        text = "REEL →",
        style = MaterialTheme.typography.labelLarge.copy(
          fontFamily = AzeretMonoFamily,
          fontSize = 11.sp,
          letterSpacing = 1.6.sp,
        ),
        color = accent,
        modifier = Modifier.padding(start = 16.dp),
      )
    }
    // Right-edge cue revealed when swiping left to advance to the next station.
    Box(
      Modifier
        .matchParentSize()
        .graphicsLayer { alpha = leftProgress.value.coerceIn(0f, 1f) }
        .background(
          Brush.horizontalGradient(
            0f to colors.hide,
            0.55f to colors.foilWash,
            1f to accent.copy(alpha = 0.30f),
          ),
        ),
      contentAlignment = Alignment.CenterEnd,
    ) {
      Text(
        text = "NEXT →",
        style = MaterialTheme.typography.labelLarge.copy(
          fontFamily = AzeretMonoFamily,
          fontSize = 11.sp,
          letterSpacing = 1.6.sp,
        ),
        color = accent,
        modifier = Modifier.padding(end = 16.dp),
      )
    }
    Box(
      Modifier
        .matchParentSize()
        .graphicsLayer {
          val rp = rightProgress.value
          val lp = leftProgress.value
          if (!reduced && (rp > 0f || lp > 0f)) {
            translationX = rp * 52.dp.toPx() - lp * 42.dp.toPx()
            rotationZ = rp * 1.8f - lp * 1.4f
            val s = 1f + 0.015f * rp
            scaleX = s
            scaleY = s
          }
        },
    ) {
      Box(Modifier.matchParentSize().deskPanelBounds().background(colors.hide))
    }
    Row(
      Modifier
        .padding(end = 2.dp)
        .graphicsLayer {
          val rp = rightProgress.value
          val lp = leftProgress.value
          if (!reduced && (rp > 0f || lp > 0f)) {
            translationX = rp * 52.dp.toPx() - lp * 42.dp.toPx()
            rotationZ = rp * 1.8f - lp * 1.4f
            val s = 1f + 0.015f * rp
            scaleX = s
            scaleY = s
          }
        },
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        Modifier.weight(1f).heightIn(min = 56.dp)
          .clickable(role = Role.Button, onClickLabel = "Open the desk", onClick = onOpen)
          .padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          Modifier.size(48.dp).clickable(role = Role.Button, onClickLabel = "Open now playing", onClick = onOpenSwipe),
          contentAlignment = Alignment.Center,
        ) {
          DeskPlate(station, 40.dp)
        }
        AnimatedContent(
          targetState = station,
          contentKey = { it.uuid },
          modifier = Modifier.weight(1f),
          transitionSpec = {
            if (reduced) {
              EnterTransition.None togetherWith ExitTransition.None
            } else {
              (slideInHorizontally(tween(220)) { it / 4 } + fadeIn(tween(200))) togetherWith
                (slideOutHorizontally(tween(180)) { -it / 4 } + fadeOut(tween(160)))
            }
          },
          label = "miniStationHop",
        ) { currentStation ->
          val currentTime = currentStation.localHourAndClock(LocalNightClock.current ?: Instant.now())
          Column {
            Text(
              currentStation.name, style = MaterialTheme.typography.titleSmall, color = colors.bone,
              maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Row(
              horizontalArrangement = Arrangement.spacedBy(5.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              if (roomState.signal == com.elsewheremusic.app.audio.SignalState.LIVE) {
                BreathOrb(bucket = currentTime?.first, live = true, reducedMotion = reduced)
              }
              if (!currentStation.countryCode.isNullOrBlank()) CountryFlag(currentStation.countryCode)
              Text(
                currentStation.primaryCity,
                modifier = Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.bodySmall,
                color = colors.dust,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
              )
              if (currentTime != null) {
                Text(
                  currentTime.second, style = MaterialTheme.typography.labelLarge,
                  fontSize = 13.sp, letterSpacing = 0.sp, color = colors.hourColor(currentTime.first),
                )
              }
            }
            if (roomState.hasFailed || roomState.isTuning) {
              Text(
                roomState.signalLabel, style = MaterialTheme.typography.bodySmall,
                color = if (roomState.hasFailed) colors.lacquerText else colors.dust,
              )
            }
          }
        }
      }
      IconButton(onClick = { actions.onHopStation(-1) }, modifier = Modifier.size(44.dp)) {
        Icon(Icons.Default.SkipPrevious, "Previous station", tint = colors.bone)
      }
      PlaySeal(roomState, station.uuid in uiState.stampedIds, actions)
      IconButton(onClick = { actions.onHopStation(1) }, modifier = Modifier.size(44.dp)) {
        Icon(Icons.Default.SkipNext, "Next station", tint = colors.bone)
      }
    }
    SignalReturnBar(
      bucket = time?.first,
      active = roomState.isTuning,
      reducedMotion = reduced,
      modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
    )
  }
}
