package com.elsewheremusic.app.ui.night.passport

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elsewheremusic.app.audio.RoomState
import com.elsewheremusic.app.audio.SignalState
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.data.StampedStationRecord
import com.elsewheremusic.app.ui.HallUiState
import com.elsewheremusic.app.ui.StampToast
import com.elsewheremusic.app.ui.night.AdaptiveTwoPane
import com.elsewheremusic.app.ui.night.LocalNightClock
import com.elsewheremusic.app.ui.night.LocalReducedMotion
import com.elsewheremusic.app.ui.night.NightActions
import com.elsewheremusic.app.ui.night.PassportLayout
import com.elsewheremusic.app.ui.night.ReportRoomGesture
import com.elsewheremusic.app.ui.night.SectionLabel
import com.elsewheremusic.app.ui.night.StationPlate
import com.elsewheremusic.app.ui.night.paperHourColor
import com.elsewheremusic.app.ui.night.paperMuted
import com.elsewheremusic.app.ui.theme.ElsewherePalette
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors
import com.elsewheremusic.app.ui.theme.NewsreaderFamily
import java.time.Instant
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Night ink is the dark one; day bone is the dark one. Passport paper stays light in both. */
internal fun ElsewherePalette.onPaper(): androidx.compose.ui.graphics.Color = if (isDark) ink else bone

@Composable
fun PassportScreen(
  uiState: HallUiState,
  roomState: RoomState,
  actions: NightActions,
  onPeek: (Station) -> Unit,
  modifier: Modifier = Modifier,
  layout: PassportLayout = PassportLayout.Compact,
  hingeBounds: Rect? = null,
) {
  val colors = LocalElsewhereColors.current
  val reduced = LocalReducedMotion.current
  val records = remember(uiState) {
    uiState.resolvedPassportRecords.distinctBy { it.station.uuid }
  }
  val kept = remember(uiState.keptStations) { uiState.keptStations.distinctBy { it.uuid } }
  val landingId = rememberNewStampId(records, uiState.stampToast)
  var finished by remember { mutableStateOf(emptySet<String>()) }
  var freshId by remember { mutableStateOf<String?>(null) }
  val announced = remember { mutableStateOf<String?>(null) }
  val pagerState = rememberPagerState(pageCount = { 2 })
  val scope = rememberCoroutineScope()
  val thud = remember { Animatable(0f) }
  val paper = colors.onPaper()

  SideEffect {
    if (landingId != null) freshId = landingId
  }

  LaunchedEffect(landingId, reduced, layout) {
    val id = landingId ?: return@LaunchedEffect
    if (id in finished) return@LaunchedEffect
    if (layout == PassportLayout.Compact && pagerState.currentPage != 0) {
      if (reduced) pagerState.scrollToPage(0) else pagerState.animateScrollToPage(0)
    }
  }

  val onLandingStart: (String) -> Unit = { id ->
    if (announced.value != id) {
      announced.value = id
      scope.launch {
        if (!reduced) {
          delay(260)
          thud.snapTo(0f)
          thud.animateTo(1f, tween(500, easing = LinearEasing))
        }
      }
    }
  }
  val onLandingFinished: (String) -> Unit = { id -> finished = finished + id }

  Column(
    modifier
      .padding(horizontal = 10.dp, vertical = 6.dp)
      .graphicsLayer {
        val t = thud.value
        translationY = thudOffset(t, 2.dp.toPx(), 1.dp.toPx())
        rotationZ = if (t in 0.2f..0.8f) 0.15f else 0f
      }
      .clipToBounds()
      .drawBehind { drawPassportPaper(colors, spread = layout == PassportLayout.Expanded) }
      .padding(horizontal = 8.dp, vertical = 8.dp),
  ) {
    Text(
      text = "Passport",
      modifier = Modifier.padding(horizontal = 8.dp),
      style = ledgerStyle(22.sp, 28.sp),
      color = paper,
    )
    when (layout) {
      PassportLayout.Expanded -> {
        AdaptiveTwoPane(
          hingeBounds = hingeBounds,
          defaultLeadingWeight = 0.54f,
          showDivider = true,
          modifier = Modifier.weight(1f).fillMaxWidth().padding(top = 6.dp),
          leading = {
            Column(Modifier.fillMaxSize().padding(end = 6.dp)) {
              Text(
                text = "Stamps",
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                style = ledgerStyle(16.sp, 22.sp),
                color = colors.paperMuted,
              )
              StampsPane(
                records = records,
                savedCount = uiState.stampedIds.size,
                stillLoading = uiState.isLoading,
                landingId = landingId,
                finished = finished,
                freshId = freshId,
                roomState = roomState,
                onPeek = onPeek,
                onLandingStart = onLandingStart,
                onLandingFinished = onLandingFinished,
              )
            }
          },
          trailing = {
            Column(Modifier.fillMaxSize().padding(start = 6.dp)) {
              Text(
                text = "Kept",
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                style = ledgerStyle(16.sp, 22.sp),
                color = colors.paperMuted,
              )
              KeptPane(kept, roomState, actions, onPeek)
            }
          },
        )
      }
      PassportLayout.Compact -> {
        PassportTabs(pagerState, paper, colors.paperMuted, reduced)
        PassportPagerMotion(pagerState)
        HorizontalPager(
          state = pagerState,
          modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { page ->
          val hide = pagerState.currentPage != page
          Box(
            Modifier
              .fillMaxSize()
              .semantics { if (hide) hideFromAccessibility() },
          ) {
            when (page) {
              0 -> StampsPane(
                records = records,
                savedCount = uiState.stampedIds.size,
                stillLoading = uiState.isLoading,
                landingId = landingId,
                finished = finished,
                freshId = freshId,
                roomState = roomState,
                onPeek = onPeek,
                onLandingStart = onLandingStart,
                onLandingFinished = onLandingFinished,
              )
              else -> KeptPane(kept, roomState, actions, onPeek)
            }
          }
        }
      }
    }
  }
}

/** Reads pager scroll here so the passport page does not recompose when a drag starts or stops. */
@Composable
private fun PassportPagerMotion(pagerState: PagerState) {
  ReportRoomGesture(pagerState.isScrollInProgress)
}

@Composable
private fun PassportTabs(pagerState: PagerState, selectedColor: androidx.compose.ui.graphics.Color, idleColor: androidx.compose.ui.graphics.Color, reduced: Boolean) {
  val scope = rememberCoroutineScope()
  val selected = pagerState.targetPage
  Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
    Row(Modifier.fillMaxWidth().selectableGroup()) {
      listOf("Stamps", "Kept").forEachIndexed { index, label ->
        val on = selected == index
        Box(
          Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .selectable(
              selected = on,
              role = Role.Tab,
              onClick = {
                scope.launch {
                  if (reduced) pagerState.scrollToPage(index) else pagerState.animateScrollToPage(index)
                }
              },
            ),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
            color = if (on) selectedColor else idleColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
    PassportTabIndicator(pagerState)
  }
}

@Composable
private fun PassportTabIndicator(pagerState: PagerState) {
  val colors = LocalElsewhereColors.current
  Box(Modifier.fillMaxWidth().height(2.dp)) {
    Box(
      Modifier
        .align(Alignment.BottomStart)
        .fillMaxWidth()
        .height(1.dp)
        .background(colors.passportInk0.copy(alpha = 0.16f)),
    )
    Box(
      Modifier
        .align(Alignment.BottomStart)
        .fillMaxHeight()
        .fillMaxWidth(0.5f)
        .graphicsLayer {
          val position = pagerState.currentPage + pagerState.currentPageOffsetFraction
          translationX = position * size.width
        }
        .background(colors.passportInk2),
    )
  }
}

@Composable
private fun StampsPane(
  records: List<StampedStationRecord>,
  savedCount: Int,
  stillLoading: Boolean,
  landingId: String?,
  finished: Set<String>,
  freshId: String?,
  roomState: RoomState,
  onPeek: (Station) -> Unit,
  onLandingStart: (String) -> Unit,
  onLandingFinished: (String) -> Unit,
) {
  if (records.isEmpty()) {
    EmptyLedger(
      line = when {
        savedCount > 0 && stillLoading -> "Stamps are saved on this device. Station names are still arriving."
        savedCount > 0 -> "Stamps are saved on this device. Those stations aren’t in the catalogue here yet."
        else -> "Listen for a minute to receive your first stamp."
      },
    )
    return
  }
  val columns = if (LocalDensity.current.fontScale >= 1.4f) {
    GridCells.Fixed(1)
  } else {
    GridCells.Adaptive(minSize = 148.dp)
  }
  LazyVerticalGrid(
    columns = columns,
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(start = 2.dp, end = 2.dp, bottom = 28.dp),
    horizontalArrangement = Arrangement.spacedBy(2.dp),
    verticalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    if (savedCount > records.size) {
      item(key = "stamp-note", span = { GridItemSpan(maxLineSpan) }, contentType = "note") {
        LedgerBody("Some saved stamps are missing station details.", Modifier.padding(10.dp))
      }
    }
    gridItemsIndexed(
      items = records,
      key = { _, record -> record.station.uuid.ifBlank { "${record.station.name}|${record.stampedAt}" } },
      contentType = { _, _ -> "stamp" },
    ) { index, record ->
      val id = record.station.uuid
      StampCell(
        record = record,
        index = index,
        count = records.size,
        landing = id.isNotBlank() && id == landingId && id !in finished,
        fresh = id.isNotBlank() && id == freshId,
        listeningLabel = listeningLabel(roomState, record.station),
        onOpen = { onPeek(record.station) },
        onLandingStart = { if (id.isNotBlank()) onLandingStart(id) },
        onLandingFinished = { if (id.isNotBlank()) onLandingFinished(id) },
      )
    }
  }
}

@Composable
private fun KeptPane(
  kept: List<Station>,
  roomState: RoomState,
  actions: NightActions,
  onPeek: (Station) -> Unit,
) {
  if (kept.isEmpty()) {
    EmptyLedger(line = "Choose Keep on a station to save it here.")
    return
  }
  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(bottom = 28.dp),
  ) {
    items(kept, key = { it.uuid.ifBlank { it.name } }, contentType = { "kept" }) { station ->
      KeptRow(station, listeningLabel(roomState, station), onOpen = { onPeek(station) }, onUnkeep = { actions.onToggleKeep(station) })
    }
  }
}

@Composable
private fun KeptRow(
  station: Station,
  listeningLabel: String?,
  onOpen: () -> Unit,
  onUnkeep: () -> Unit,
) {
  val colors = LocalElsewhereColors.current
  val now = LocalNightClock.current ?: Instant.now()
  val time = station.localHourAndClock(now)
  val name = station.name.ifBlank { "No name reported" }
  Column(Modifier.fillMaxWidth()) {
    HorizontalDivider(color = colors.passportInk0.copy(alpha = 0.16f))
    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically) {
      if (listeningLabel != null) {
        Box(Modifier.padding(start = 8.dp).width(3.dp).height(36.dp).background(colors.passportInk2))
      }
      Row(
        Modifier
          .weight(1f)
          .heightIn(min = 64.dp)
          .clickable(role = Role.Button, onClickLabel = "Open the station slip", onClick = onOpen)
          .semantics { if (listeningLabel != null) stateDescription = listeningLabel }
          .padding(start = 12.dp, top = 8.dp, end = 4.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        StationPlate(station, 44.dp)
        Column(Modifier.weight(1f)) {
          Text(
            text = name,
            style = MaterialTheme.typography.titleSmall,
            color = colors.onPaper(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = station.placeLabel,
            style = MaterialTheme.typography.bodySmall,
            color = colors.paperMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        if (time != null) {
          val hourInk = colors.paperHourColor(time.first)
          Column(horizontalAlignment = Alignment.End) {
            Text(
              text = time.second,
              style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 17.sp,
                lineHeight = 20.sp,
                letterSpacing = 0.sp,
                fontFeatureSettings = "tnum",
              ),
              color = hourInk,
              maxLines = 1,
            )
            SectionLabel(time.first.label, color = hourInk)
          }
        }
      }
      IconButton(onClick = onUnkeep, modifier = Modifier.size(48.dp)) {
        Icon(
          imageVector = Icons.Filled.Favorite,
          contentDescription = "Stop keeping $name",
          tint = colors.passportInk2,
          modifier = Modifier.size(22.dp),
        )
      }
    }
  }
}

@Composable
private fun EmptyLedger(line: String) {
  LedgerBody(line, Modifier.padding(horizontal = 16.dp, vertical = 18.dp))
}

@Composable
private fun LedgerBody(text: String, modifier: Modifier = Modifier) {
  Text(text, modifier = modifier, style = ledgerStyle(16.sp, 22.sp), color = LocalElsewhereColors.current.passportInk1)
}

@Composable
private fun ledgerStyle(size: TextUnit, line: TextUnit) = MaterialTheme.typography.bodyLarge.copy(
  fontFamily = NewsreaderFamily,
  fontStyle = FontStyle.Italic,
  fontWeight = FontWeight.Normal,
  fontSize = size,
  lineHeight = line,
)

private fun listeningLabel(room: RoomState, station: Station): String? {
  if (room.station?.uuid != station.uuid || station.uuid.isBlank()) return null
  return when (room.signal) {
    SignalState.LIVE, SignalState.BUFFERING -> "On the air"
    SignalState.PAUSED -> "Paused here"
    SignalState.ERROR -> "Not reaching it"
    SignalState.IDLE -> "This station"
  }
}

/**
 * A stamp animates once, the first time this screen sees it. Opening the passport
 * with an existing book does not replay every stamp. A stamp toast still counts
 * as new on the first visit, because nothing has been seen yet.
 */
@Composable
private fun rememberNewStampId(records: List<StampedStationRecord>, toast: StampToast?): String? {
  val idsKey = records.joinToString("\n") { it.station.uuid }
  var seeded by rememberSaveable { mutableStateOf(false) }
  var knownRaw by rememberSaveable { mutableStateOf("") }
  var latched by remember { mutableStateOf<String?>(null) }
  val newest = records.firstOrNull()
  val newestId = newest?.station?.uuid?.takeIf { it.isNotBlank() }
  val prior = if (seeded) knownRaw.split('\n').filter { it.isNotEmpty() }.toSet() else null
  val toastMatches = newest != null && newestId != null && toast != null &&
    toast.stationName == newest.station.name &&
    toast.city == newest.station.primaryCity
  val unseen = newestId != null && (prior == null || newestId !in prior)
  val wantLand = unseen && (prior != null || toastMatches)
  val landingId = when {
    newestId != null && latched == newestId -> newestId
    wantLand -> newestId
    else -> null
  }
  SideEffect {
    if (wantLand && latched != newestId) latched = newestId
    if (!seeded || knownRaw != idsKey) {
      knownRaw = idsKey
      seeded = true
    }
  }
  return landingId
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawPassportPaper(
  colors: ElsewherePalette,
  spread: Boolean = false,
) {
  drawRect(colors.passportPaper)
  val domeRadius = (if (spread) minOf(size.width * 0.5f, size.height * 0.55f) else size.width) * 0.85f
  drawCircle(
    color = colors.passportInk0.copy(alpha = 0.14f),
    radius = domeRadius,
    center = Offset(size.width * 0.5f, size.height * 1.08f),
  )
  drawRect(
    brush = androidx.compose.ui.graphics.Brush.radialGradient(
      colors = listOf(
        androidx.compose.ui.graphics.Color.Transparent,
        colors.passportInk2.copy(alpha = 0.16f),
      ),
      center = Offset(size.width * 0.5f, size.height * 0.4f),
      radius = size.maxDimension * 0.78f,
    ),
  )
  val gap = 22.dp.toPx()
  val rule = colors.passportInk0.copy(alpha = 0.07f)
  var y = gap
  while (y < size.height) {
    drawLine(rule, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
    y += gap
  }
  val bind = 14.dp.toPx()
  drawRect(
    brush = androidx.compose.ui.graphics.Brush.horizontalGradient(
      colors = listOf(colors.passportInk2.copy(alpha = 0.16f), androidx.compose.ui.graphics.Color.Transparent),
      startX = 0f,
      endX = bind,
    ),
    size = Size(bind, size.height),
  )
  if (spread) {
    val spineX = size.width * 0.54f
    val spineHalf = 14.dp.toPx()
    drawRect(
      brush = androidx.compose.ui.graphics.Brush.horizontalGradient(
        colors = listOf(
          androidx.compose.ui.graphics.Color.Transparent,
          colors.passportInk2.copy(alpha = 0.13f),
          androidx.compose.ui.graphics.Color.Transparent,
        ),
        startX = spineX - spineHalf,
        endX = spineX + spineHalf,
      ),
      topLeft = Offset(spineX - spineHalf, 0f),
      size = Size(spineHalf * 2f, size.height),
    )
  }
  val speck = colors.passportInk0.copy(alpha = 0.045f)
  var n = 0x15A4E35
  val speckRadius = 0.7.dp.toPx()
  repeat(28) {
    n = n * 1664525 + 1013904223
    val x = ((n ushr 8) and 0xFFFF) / 65535f * size.width
    n = n * 1664525 + 1013904223
    val ySpec = ((n ushr 8) and 0xFFFF) / 65535f * size.height
    drawCircle(speck, radius = speckRadius, center = Offset(x, ySpec))
  }
  val inset = 7.dp.toPx()
  if (size.width > inset * 2 && size.height > inset * 2) {
    drawRect(
      color = colors.passportInk2.copy(alpha = 0.28f),
      topLeft = Offset(inset, inset),
      size = Size(size.width - inset * 2, size.height - inset * 2),
      style = Stroke(1.dp.toPx()),
    )
  }
}

private fun thudOffset(t: Float, down: Float, up: Float): Float {
  if (t <= 0f || t >= 1f) return 0f
  return when {
    t < 0.35f -> down * (t / 0.35f)
    t < 0.65f -> {
      val u = (t - 0.35f) / 0.3f
      down + ((-up) - down) * u
    }
    else -> -up * (1f - (t - 0.65f) / 0.35f)
  }
}
