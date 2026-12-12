package com.elsewheremusic.app.ui.night.swipe

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.drop
import androidx.compose.animation.core.snap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elsewheremusic.app.ui.night.SettleEasing
import com.elsewheremusic.app.audio.RoomState
import com.elsewheremusic.app.data.HourBucket
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.ui.components.AuroraBackdrop
import com.elsewheremusic.app.ui.night.LocalNightClock
import com.elsewheremusic.app.ui.night.NightActions
import com.elsewheremusic.app.ui.night.ElsewhereMark
import com.elsewheremusic.app.ui.night.hourColor
import com.elsewheremusic.app.ui.night.foilText
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors
import java.time.Instant
import android.os.Build
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

@Composable
internal fun SwipePlayerScreen(
  stations: List<Station>,
  roomState: RoomState,
  actions: NightActions,
  reducedMotion: Boolean,
  keptIds: Set<String> = emptySet(),
  onClose: () -> Unit,
  backProgress: Float = 0f,
) {
  val now = LocalNightClock.current ?: Instant.now()
  val playing = roomState.station
  // The play queue itself; a station that is somehow outside it still gets a page.
  val queue = androidx.compose.runtime.remember(stations, playing?.uuid) {
    if (playing == null || stations.any { it.uuid == playing.uuid }) stations else listOf(playing) + stations
  }
  val currentId = roomState.station?.uuid
  if (queue.isEmpty()) {
    EmptySwipePlayer(onClose)
    return
  }
  val pager = rememberPagerState(
    initialPage = queue.indexOfFirst { it.uuid == currentId }.coerceAtLeast(0),
    pageCount = { queue.size },
  )
  val settleSpec = if (reducedMotion) snap() else androidx.compose.animation.core.tween<Float>(220, easing = SettleEasing)
  val scope = rememberCoroutineScope()
  val latestQueue by rememberUpdatedState(queue)
  val latestId by rememberUpdatedState(currentId)
  // Only a page the listener moves to tunes. The first one, or a restored one, does not.
  LaunchedEffect(pager) {
    snapshotFlow { pager.settledPage }.drop(1).collect { page ->
      latestQueue.getOrNull(page)?.takeIf { it.uuid != latestId }?.let(actions.onTuneStation)
    }
  }
  // Next from the notification, headset or car turns the page to match.
  LaunchedEffect(currentId, queue) {
    val index = queue.indexOfFirst { it.uuid == currentId }
    if (index >= 0 && index != pager.currentPage) pager.scrollToPage(index)
  }
  val colors = LocalElsewhereColors.current
  Box(Modifier.fillMaxSize().graphicsLayer {
    translationY = backProgress * size.height * 0.22f
    alpha = 1f - backProgress * 0.12f
  }) {
    VerticalPager(
      state = pager,
      key = { queue[it].uuid },
      flingBehavior = PagerDefaults.flingBehavior(state = pager, snapAnimationSpec = settleSpec),
      userScrollEnabled = true,
      modifier = Modifier.fillMaxSize(),
    ) { index ->
      val station = queue[index]
      val time = station.localHourAndClock(now)
      val bucket = time?.first ?: HourBucket.NIGHT
      val title = roomState.nowPlayingTitle?.takeIf { roomState.station?.uuid == station.uuid }
      val logoFailed = androidx.compose.runtime.remember(station.uuid) { androidx.compose.runtime.mutableStateOf(false) }
      val hasArt = station.favicon.isNotBlank() && !logoFailed.value
      Box(Modifier.fillMaxSize().background(colors.ink)) {
        AuroraBackdrop(bucket, roomState.signal.name == "LIVE", reducedMotion, Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
          0f to colors.ink.copy(alpha = 0.55f),
          0.2f to colors.ink.copy(alpha = 0.20f),
          0.38f to colors.ink.copy(alpha = 0.04f),
          0.62f to colors.ink.copy(alpha = 0.36f),
          1f to colors.ink.copy(alpha = 0.96f),
        )))
        IconButton(
          onClick = onClose,
          modifier = Modifier.align(Alignment.TopStart).padding(8.dp).size(48.dp)
            .background(colors.ink.copy(alpha = 0.55f), androidx.compose.foundation.shape.CircleShape),
        ) {
          Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Close now playing", tint = colors.bone)
        }
        Box(Modifier.align(Alignment.Center).offset(y = (-130).dp)
          .semantics { contentDescription = if (!hasArt) "Elsewhere mark" else "Station logo: ${station.name}" }) {
          if (!hasArt) {
            Box(Modifier.size(220.dp).clip(androidx.compose.foundation.shape.CircleShape)) {
              androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(com.elsewheremusic.app.R.drawable.elsewhere_seal),
                contentDescription = null,
                modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = 1.22f; scaleY = 1.22f },
              )
            }
          } else {
            AsyncImage(
              model = station.favicon,
              contentDescription = null,
              contentScale = ContentScale.Fit,
              onError = { logoFailed.value = true },
              modifier = Modifier.size(128.dp).clip(RoundedCornerShape(2.dp)),
            )
          }
        }
        Column(
          Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 28.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(
            station.placeLabel,
            style = MaterialTheme.typography.displaySmall.copy(fontSize = 38.sp, lineHeight = 42.sp),
            color = colors.bone,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { contentDescription = "Place: ${station.placeLabel}" },
          )
          Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (time != null) {
              Text(time.second, style = MaterialTheme.typography.labelLarge.copy(fontSize = 17.sp), color = colors.hourColor(bucket))
              Text(bucket.label.uppercase(), style = MaterialTheme.typography.labelLarge, color = colors.hourColor(bucket))
            }
          }
          androidx.compose.foundation.layout.Spacer(Modifier.height(8.dp))
          Text(
            title ?: "No title from this station",
            style = MaterialTheme.typography.headlineSmall,
            color = if (title == null) colors.dust else colors.bone,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics {
              contentDescription = title?.let { "Live song: $it" } ?: "This station has not sent a song title"
            },
          )
          Text(station.name, style = MaterialTheme.typography.bodyMedium, color = colors.dust,
            textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
          Text("${index + 1} / ${queue.size}", style = MaterialTheme.typography.labelLarge, color = colors.dust)
          val isOurs = roomState.station?.uuid == station.uuid
          val playing = isOurs && (roomState.signal == com.elsewheremusic.app.audio.SignalState.LIVE ||
            roomState.signal == com.elsewheremusic.app.audio.SignalState.BUFFERING)
          val kept = station.uuid in keptIds
          Row(
            Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IconButton(
              onClick = { actions.onToggleKeep(station) },
              modifier = Modifier.size(56.dp).semantics {
                contentDescription = if (kept) "Remove ${station.name} from kept stations" else "Keep ${station.name}"
              },
            ) {
              Icon(if (kept) Icons.Default.Favorite else Icons.Default.FavoriteBorder, null,
                tint = if (kept) colors.foilText else colors.bone)
            }
            IconButton(
              onClick = { scope.launch {
                val page = (pager.currentPage - 1).coerceAtLeast(0)
                if (reducedMotion) pager.scrollToPage(page) else pager.animateScrollToPage(page)
              } },
              enabled = pager.currentPage > 0,
              modifier = Modifier.size(56.dp).semantics { contentDescription = "Previous station" },
            ) { Icon(Icons.Default.SkipPrevious, null, tint = colors.bone) }
            IconButton(
              onClick = { if (isOurs) actions.onTogglePlayPause() else actions.onTuneStation(station) },
              modifier = Modifier.size(64.dp)
                .background(colors.bone.copy(alpha = 0.14f), androidx.compose.foundation.shape.CircleShape)
                .semantics { contentDescription = if (playing) "Pause" else "Play" },
            ) { Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, null, tint = colors.bone, modifier = Modifier.size(32.dp)) }
            IconButton(
              onClick = { scope.launch {
                val page = (pager.currentPage + 1).coerceAtMost(queue.lastIndex)
                if (reducedMotion) pager.scrollToPage(page) else pager.animateScrollToPage(page)
              } },
              enabled = pager.currentPage < queue.lastIndex,
              modifier = Modifier.size(56.dp).semantics { contentDescription = "Next station" },
            ) { Icon(Icons.Default.SkipNext, null, tint = colors.bone) }
            IconButton(
              onClick = { actions.onShareTicket(station) },
              modifier = Modifier.size(56.dp).semantics { contentDescription = "Send a ticket for ${station.name}" },
            ) { Icon(Icons.Default.Share, null, tint = colors.bone) }
          }
        }
      }
    }
  }
}

@Composable
private fun EmptySwipePlayer(onClose: () -> Unit) {
  val colors = LocalElsewhereColors.current
  Box(Modifier.fillMaxSize().background(colors.ink), contentAlignment = Alignment.Center) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
      Text("No stations here right now", style = MaterialTheme.typography.titleLarge, color = colors.bone)
      Text("Close", Modifier.heightIn(min = 48.dp).clickable(onClick = onClose).padding(horizontal = 20.dp, vertical = 12.dp),
        color = colors.foilText)
    }
  }
}
