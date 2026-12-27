package com.elsewheremusic.app.ui.night.swipe

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elsewheremusic.app.ui.night.SettleEasing
import com.elsewheremusic.app.ui.night.SwipePlayerLayout
import com.elsewheremusic.app.ui.night.TabletopSplitPane
import com.elsewheremusic.app.ui.night.warpCardTransform
import kotlin.math.abs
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
  layout: SwipePlayerLayout = SwipePlayerLayout.Compact,
  hingeBounds: Rect? = null,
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
      val isOurs = roomState.station?.uuid == station.uuid
      val playing = isOurs && (roomState.signal == com.elsewheremusic.app.audio.SignalState.LIVE ||
        roomState.signal == com.elsewheremusic.app.audio.SignalState.BUFFERING)
      val kept = station.uuid in keptIds
      val indexLabel = "${index + 1} / ${queue.size}"
      val onPrev: () -> Unit = {
        scope.launch {
          val page = (pager.currentPage - 1).coerceAtLeast(0)
          if (reducedMotion) pager.scrollToPage(page) else pager.animateScrollToPage(page)
        }
      }
      val onNext: () -> Unit = {
        scope.launch {
          val page = (pager.currentPage + 1).coerceAtMost(queue.lastIndex)
          if (reducedMotion) pager.scrollToPage(page) else pager.animateScrollToPage(page)
        }
      }
      val onTogglePlay: () -> Unit = {
        if (isOurs) actions.onTogglePlayPause() else actions.onTuneStation(station)
      }

      Box(
        Modifier
          .fillMaxSize()
          .background(colors.ink)
          .graphicsLayer {
            if (!reducedMotion) {
              val pageOffset = (pager.currentPage - index) + pager.currentPageOffsetFraction
              val absOff = abs(pageOffset).coerceIn(0f, 1.5f)
              val warp = warpCardTransform(pageOffset, maxRotationDeg = 22f)
              cameraDistance = 14f * density
              rotationX = -warp.rotationDeg
              val s = (1f - 0.08f * absOff).coerceIn(0.86f, 1f)
              scaleX = s
              scaleY = s
              alpha = (1f - 0.30f * absOff).coerceIn(0.45f, 1f)
            }
          },
      ) {
        AuroraBackdrop(bucket, roomState.signal.name == "LIVE", reducedMotion, Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
          0f to colors.ink.copy(alpha = 0.55f),
          0.2f to colors.ink.copy(alpha = 0.20f),
          0.38f to colors.ink.copy(alpha = 0.04f),
          0.62f to colors.ink.copy(alpha = 0.36f),
          1f to colors.ink.copy(alpha = 0.96f),
        )))
        when (layout) {
          SwipePlayerLayout.Expanded -> {
            Row(
              modifier = Modifier
                .align(Alignment.Center)
                .widthIn(max = 900.dp)
                .fillMaxWidth()
                .padding(horizontal = 32.dp, vertical = 24.dp),
              horizontalArrangement = Arrangement.spacedBy(32.dp, Alignment.CenterHorizontally),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.Center,
              ) {
                SwipeStationVisual(
                  station = station,
                  hasArt = hasArt,
                  onArtError = { logoFailed.value = true },
                  sealSize = 240.dp,
                  logoSize = 148.dp,
                )
              }
              Column(
                modifier = Modifier.weight(1f).widthIn(max = 460.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                SwipeStationMeta(station, time, bucket, title, indexLabel)
                SwipeTransportRow(
                  station = station,
                  playing = playing,
                  kept = kept,
                  canPrev = pager.currentPage > 0,
                  canNext = pager.currentPage < queue.lastIndex,
                  onKeep = { actions.onToggleKeep(station) },
                  onPrev = onPrev,
                  onTogglePlay = onTogglePlay,
                  onNext = onNext,
                  onShare = { actions.onShareTicket(station) },
                )
              }
            }
          }
          SwipePlayerLayout.Tabletop -> {
            TabletopSplitPane(
              hingeBounds = hingeBounds,
              defaultTopWeight = 0.50f,
              modifier = Modifier.fillMaxSize(),
              top = {
                Column(
                  modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                ) {
                  SwipeStationVisual(
                    station = station,
                    hasArt = hasArt,
                    onArtError = { logoFailed.value = true },
                    sealSize = 148.dp,
                    logoSize = 96.dp,
                  )
                  Text(
                    station.placeLabel,
                    style = MaterialTheme.typography.displaySmall.copy(fontSize = 32.sp, lineHeight = 36.sp),
                    color = colors.bone,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { contentDescription = "Place: ${station.placeLabel}" },
                  )
                  if (time != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                      Text(time.second, style = MaterialTheme.typography.labelLarge.copy(fontSize = 17.sp), color = colors.hourColor(bucket))
                      Text(bucket.label.uppercase(), style = MaterialTheme.typography.labelLarge, color = colors.hourColor(bucket))
                    }
                  }
                }
              },
              bottom = {
                Box(
                  modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Column(
                    modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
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
                    Text(indexLabel, style = MaterialTheme.typography.labelLarge, color = colors.dust)
                    SwipeTransportRow(
                      station = station,
                      playing = playing,
                      kept = kept,
                      canPrev = pager.currentPage > 0,
                      canNext = pager.currentPage < queue.lastIndex,
                      onKeep = { actions.onToggleKeep(station) },
                      onPrev = onPrev,
                      onTogglePlay = onTogglePlay,
                      onNext = onNext,
                      onShare = { actions.onShareTicket(station) },
                    )
                  }
                }
              },
            )
          }
          SwipePlayerLayout.Compact -> {
            Column(Modifier.fillMaxSize()) {
              Box(
                modifier = Modifier
                  .weight(1f)
                  .fillMaxWidth()
                  .padding(top = 56.dp, start = 24.dp, end = 24.dp)
                  .graphicsLayer {
                    if (!reducedMotion) {
                      val pageOffset = (pager.currentPage - index) + pager.currentPageOffsetFraction
                      translationY = pageOffset * 44.dp.toPx()
                    }
                  },
                contentAlignment = Alignment.Center,
              ) {
                SwipeStationVisual(
                  station = station,
                  hasArt = hasArt,
                  onArtError = { logoFailed.value = true },
                  sealSize = 220.dp,
                  logoSize = 128.dp,
                )
              }
              Column(
                modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                SwipeStationMeta(station, time, bucket, title, indexLabel)
                SwipeTransportRow(
                  station = station,
                  playing = playing,
                  kept = kept,
                  canPrev = pager.currentPage > 0,
                  canNext = pager.currentPage < queue.lastIndex,
                  onKeep = { actions.onToggleKeep(station) },
                  onPrev = onPrev,
                  onTogglePlay = onTogglePlay,
                  onNext = onNext,
                  onShare = { actions.onShareTicket(station) },
                )
              }
            }
          }
        }
        IconButton(
          onClick = onClose,
          modifier = Modifier.align(Alignment.TopStart).padding(8.dp).size(48.dp)
            .background(colors.ink.copy(alpha = 0.55f), androidx.compose.foundation.shape.CircleShape),
        ) {
          Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Close now playing", tint = colors.bone)
        }
      }
    }
  }
}

@Composable
private fun SwipeStationVisual(
  station: Station,
  hasArt: Boolean,
  onArtError: () -> Unit,
  sealSize: Dp,
  logoSize: Dp,
) {
  Box(
    modifier = Modifier.semantics {
      contentDescription = if (!hasArt) "Elsewhere mark" else "Station logo: ${station.name}"
    },
    contentAlignment = Alignment.Center,
  ) {
    if (!hasArt) {
      Box(Modifier.size(sealSize).clip(androidx.compose.foundation.shape.CircleShape)) {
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
        onError = { onArtError() },
        modifier = Modifier.size(logoSize).clip(RoundedCornerShape(2.dp)),
      )
    }
  }
}

@Composable
private fun SwipeStationMeta(
  station: Station,
  time: Pair<HourBucket, String>?,
  bucket: HourBucket,
  title: String?,
  indexLabel: String,
) {
  val colors = LocalElsewhereColors.current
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
  Spacer(Modifier.height(8.dp))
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
  Text(indexLabel, style = MaterialTheme.typography.labelLarge, color = colors.dust)
}

@Composable
private fun SwipeTransportRow(
  station: Station,
  playing: Boolean,
  kept: Boolean,
  canPrev: Boolean,
  canNext: Boolean,
  onKeep: () -> Unit,
  onPrev: () -> Unit,
  onTogglePlay: () -> Unit,
  onNext: () -> Unit,
  onShare: () -> Unit,
) {
  val colors = LocalElsewhereColors.current
  Row(
    Modifier.fillMaxWidth().padding(top = 4.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    IconButton(
      onClick = onKeep,
      modifier = Modifier.size(56.dp).semantics {
        contentDescription = if (kept) "Remove ${station.name} from kept stations" else "Keep ${station.name}"
      },
    ) {
      Icon(if (kept) Icons.Default.Favorite else Icons.Default.FavoriteBorder, null,
        tint = if (kept) colors.foilText else colors.bone)
    }
    IconButton(
      onClick = onPrev,
      enabled = canPrev,
      modifier = Modifier.size(56.dp).semantics { contentDescription = "Previous station" },
    ) { Icon(Icons.Default.SkipPrevious, null, tint = colors.bone) }
    IconButton(
      onClick = onTogglePlay,
      modifier = Modifier.size(64.dp)
        .background(colors.bone.copy(alpha = 0.14f), androidx.compose.foundation.shape.CircleShape)
        .semantics { contentDescription = if (playing) "Pause" else "Play" },
    ) { Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, null, tint = colors.bone, modifier = Modifier.size(32.dp)) }
    IconButton(
      onClick = onNext,
      enabled = canNext,
      modifier = Modifier.size(56.dp).semantics { contentDescription = "Next station" },
    ) { Icon(Icons.Default.SkipNext, null, tint = colors.bone) }
    IconButton(
      onClick = onShare,
      modifier = Modifier.size(56.dp).semantics { contentDescription = "Send a ticket for ${station.name}" },
    ) { Icon(Icons.Default.Share, null, tint = colors.bone) }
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
