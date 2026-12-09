package com.elsewheremusic.app.ui.night.desk

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.elsewheremusic.app.ui.night.hall.localDateLabel
import com.elsewheremusic.app.ui.night.hall.offsetAt
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elsewheremusic.app.audio.CastStatus
import com.elsewheremusic.app.audio.RoomState
import com.elsewheremusic.app.audio.SignalState
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.ui.HallUiState
import com.elsewheremusic.app.ui.night.CountryFlag
import com.elsewheremusic.app.ui.night.LocalNightClock
import com.elsewheremusic.app.ui.night.NightActions
import com.elsewheremusic.app.ui.night.SectionLabel
import com.elsewheremusic.app.ui.night.StationPlate
import com.elsewheremusic.app.ui.night.hourColor
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors
import java.time.Instant
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StationSlip(
  station: Station,
  uiState: HallUiState,
  roomState: RoomState,
  actions: NightActions,
  onDismiss: () -> Unit,
) {
  val colors = LocalElsewhereColors.current
  val time = station.localHourAndClock(LocalNightClock.current ?: Instant.now())
  val isCurrent = roomState.station?.uuid == station.uuid
  val facts = remember(station) { station.slipFacts() }
  val nowInstant = LocalNightClock.current ?: Instant.now()
  val dateLine = remember(station, nowInstant) {
    listOfNotNull(station.localDateLabel(nowInstant)?.uppercase(Locale.ROOT), station.offsetAt(nowInstant)).joinToString(" · ")
  }
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    shape = RectangleShape,
    containerColor = colors.leather,
    contentColor = colors.bone,
    scrimColor = colors.ink.copy(alpha = 0.66f),
    modifier = Modifier.semantics { paneTitle = "Station slip" },
    dragHandle = {
      Box(Modifier.fillMaxWidth().padding(end = 6.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.width(40.dp).height(3.dp).background(colors.dust.copy(alpha = 0.5f)))
        IconButton(onDismiss, Modifier.align(Alignment.CenterEnd).size(48.dp)) {
          Icon(Icons.Default.Close, "Close station slip", tint = colors.bone)
        }
      }
    },
  ) {
    Column(
      Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 20.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        StationPlate(station, 76.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
          SectionLabel("Station slip")
          Text(
            station.name, style = MaterialTheme.typography.titleMedium, fontSize = 22.sp,
            lineHeight = 26.sp, color = colors.bone,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!station.countryCode.isNullOrBlank()) CountryFlag(station.countryCode)
            Text(station.placeLabel, style = MaterialTheme.typography.bodyMedium, color = colors.dust)
          }
        }
      }
      if (time != null) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
          Text(
            time.second, style = MaterialTheme.typography.labelLarge, fontSize = 30.sp,
            lineHeight = 36.sp, letterSpacing = 0.sp, color = colors.hourColor(time.first),
          )
          SectionLabel(listOfNotNull(dateLine.substringBefore(" · ").takeIf { it.isNotBlank() }, time.first.label, dateLine.substringAfter(" · ", "").takeIf { it.isNotBlank() }).joinToString(" · "), color = colors.dust)
        }
      }
      if (facts.isNotEmpty()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          facts.forEach { fact ->
            Text(
              fact, Modifier.border(1.dp, colors.rule).padding(horizontal = 9.dp, vertical = 5.dp),
              style = MaterialTheme.typography.bodySmall, color = colors.dust,
            )
          }
        }
      }
      if (isCurrent) StationTitle(roomState.nowPlayingTitle)
      val tuning = isCurrent && roomState.isTuning
      val pauses = isCurrent && (roomState.signal == SignalState.LIVE ||
        (tuning && roomState.castStatus == CastStatus.CONNECTED))
      DeskButton(
        when {
          pauses -> "Pause"
          tuning -> roomState.signalLabel
          isCurrent && roomState.hasFailed -> "Listen again"
          isCurrent && roomState.signal == SignalState.PAUSED -> "Resume listening"
          else -> "Listen live"
        },
        onClick = {
          onDismiss()
          when {
            isCurrent && roomState.hasFailed -> actions.onRetryPlayback()
            isCurrent -> actions.onTogglePlayPause()
            else -> actions.onTuneStation(station)
          }
        },
        modifier = Modifier.fillMaxWidth(),
        icon = if (pauses) Icons.Default.Pause else Icons.Default.PlayArrow,
        enabled = (station.playableUrl != null || isCurrent) && (!tuning || pauses),
        tint = if (pauses) colors.bone else colors.onLacquer,
        line = if (pauses) colors.foilLine else colors.onLacquer.copy(alpha = 0.18f),
        fill = if (pauses) colors.foilWash else colors.lacquer,
      )
      if (station.playableUrl == null && !isCurrent) {
        Text("No stream available", style = MaterialTheme.typography.bodySmall, color = colors.dust)
      }
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        KeepStationButton(station, uiState, actions, Modifier.weight(1f))
        DeskButton(
          "Send ticket",
          { onDismiss(); actions.onShareTicket(station) },
          Modifier.weight(1f),
          icon = Icons.Outlined.ConfirmationNumber,
        )
      }
    }
  }
}

/** A short, readable set of facts: language, a few sounds, one decade range, one stream line. */
internal fun Station.slipFacts(): List<String> {
  val decade = Regex("^(1[89]|20)\\d0$")
  val tags = resolvedTags.map { it.trim() }.filter { it.isNotEmpty() }
  val years = tags.filter { decade.matches(it) }.mapNotNull { it.toIntOrNull() }.sorted()
  val decades = when {
    years.isEmpty() -> null
    years.size == 1 -> "${years.first()}s"
    else -> "${years.first()}s to ${years.last().toString().takeLast(2)}s"
  }
  val sounds = tags.filter { !decade.matches(it) && it.length > 2 }
    .distinctBy { it.lowercase(Locale.ROOT) }.take(3)
    .map { it.replaceFirstChar { c -> c.uppercase() } }
  val language = language?.substringBefore(',')?.trim()?.takeIf { it.isNotEmpty() }
    ?.replaceFirstChar { it.uppercase() }
  val stream = streamFacts().let { f ->
    val codecName = codec?.trim()?.takeIf { it.isNotEmpty() }?.uppercase(Locale.ROOT)
    if (codecName != null && bitrate > 0) listOf("$codecName ${bitrate}k") else f
  }
  return (listOfNotNull(language) + sounds + listOfNotNull(decades) + stream).distinctBy { it.lowercase(Locale.ROOT) }
}

internal fun Station.streamFacts(): List<String> = listOfNotNull(
  codec?.trim()?.takeIf { it.isNotEmpty() }?.uppercase(Locale.ROOT),
  bitrate.takeIf { it > 0 }?.let { "$it kbps" },
)

@Composable
internal fun KeepStationButton(station: Station, state: HallUiState, actions: NightActions, modifier: Modifier) {
  val kept = station.uuid in state.keptIds
  val colors = LocalElsewhereColors.current
  DeskButton(
    if (kept) "Kept" else "Keep",
    { actions.onToggleKeep(station) },
    modifier.semantics { stateDescription = if (kept) "Kept station" else "Station not kept" },
    icon = if (kept) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
    tint = if (kept) colors.lacquerText else colors.bone,
  )
}
