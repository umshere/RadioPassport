package com.elsewheremusic.app.ui.night.desk

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elsewheremusic.app.audio.RoomState
import com.elsewheremusic.app.ui.HallUiState
import com.elsewheremusic.app.ui.night.CountryFlag
import com.elsewheremusic.app.ui.night.LocalNightClock
import com.elsewheremusic.app.ui.night.NightActions
import com.elsewheremusic.app.ui.night.hourColor
import com.elsewheremusic.app.ui.night.shouldCommitDragOpen
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors
import java.time.Instant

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
) {
  val station = roomState.station ?: return
  val colors = LocalElsewhereColors.current
  val time = station.localHourAndClock(LocalNightClock.current ?: Instant.now())
  val latestDragStart by rememberUpdatedState(onDragDeskStart)
  val latestDragProgress by rememberUpdatedState(onDragDeskProgress)
  val latestDragEnd by rememberUpdatedState(onDragDeskEnd)
  val latestOpenSwipe by rememberUpdatedState(onOpenSwipe)
  val velocityTracker = remember { VelocityTracker() }

  Box(
    modifier.pointerInput(station.uuid, deskDragEnabled) {
      if (deskDragEnabled) {
        val travelPx = 240.dp.toPx()
        var totalDy = 0f
        var progress = 0f
        detectVerticalDragGestures(
          onDragStart = {
            velocityTracker.resetTracking()
            totalDy = 0f
            progress = 0f
            latestDragStart()
          },
          onVerticalDrag = { change, dy ->
            totalDy = (totalDy + dy).coerceAtMost(0f)
            velocityTracker.addPosition(change.uptimeMillis, change.position)
            progress = (-totalDy / travelPx).coerceIn(0f, 1f)
            latestDragProgress(progress)
          },
          onDragCancel = {
            latestDragEnd(false)
          },
          onDragEnd = {
            val velocityY = velocityTracker.calculateVelocity().y
            latestDragEnd(shouldCommitDragOpen(progress, velocityY))
          },
        )
      } else {
        var drag = 0f
        detectVerticalDragGestures(
          onDragStart = { drag = 0f },
          onDragEnd = { if (drag < -32.dp.toPx()) latestOpenSwipe() },
          onVerticalDrag = { _, dy -> drag += dy },
        )
      }
    },
  ) {
    Box(Modifier.matchParentSize().deskPanelBounds().background(colors.hide))
    Row(
      Modifier.padding(end = 2.dp),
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
        Column(Modifier.weight(1f)) {
          Text(
            station.name, style = MaterialTheme.typography.titleSmall, color = colors.bone,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
          )
          Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            if (!station.countryCode.isNullOrBlank()) CountryFlag(station.countryCode)
            Text(
              station.primaryCity,
              modifier = Modifier.weight(1f, fill = false),
              style = MaterialTheme.typography.bodySmall,
              color = colors.dust,
              maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (time != null) {
              Text(
                time.second, style = MaterialTheme.typography.labelLarge,
                fontSize = 13.sp, letterSpacing = 0.sp, color = colors.hourColor(time.first),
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
      IconButton(onClick = { actions.onHopStation(-1) }, modifier = Modifier.size(44.dp)) {
        Icon(Icons.Default.SkipPrevious, "Previous station", tint = colors.bone)
      }
      PlaySeal(roomState, station.uuid in uiState.stampedIds, actions)
      IconButton(onClick = { actions.onHopStation(1) }, modifier = Modifier.size(44.dp)) {
        Icon(Icons.Default.SkipNext, "Next station", tint = colors.bone)
      }
    }
  }
}
