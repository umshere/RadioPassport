package com.elsewheremusic.app.ui.night.pages

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.graphics.RectangleShape
import com.elsewheremusic.app.ui.theme.glideBorderBrush
import com.elsewheremusic.app.ui.theme.glideFillBrush
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elsewheremusic.app.audio.RoomState
import com.elsewheremusic.app.data.GenrePageResponse
import com.elsewheremusic.app.data.HourBucket
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.data.clockMinutes
import com.elsewheremusic.app.data.genreSleeveKind
import com.elsewheremusic.app.ui.night.LocalNightClock
import com.elsewheremusic.app.ui.night.LocalReducedMotion
import com.elsewheremusic.app.ui.night.SectionLabel
import com.elsewheremusic.app.ui.night.StationPlate
import com.elsewheremusic.app.ui.night.foilText
import com.elsewheremusic.app.ui.night.atlas.hourBucketFor
import com.elsewheremusic.app.ui.night.hourColor
import com.elsewheremusic.app.ui.night.rememberCollapsingHeaderState
import com.elsewheremusic.app.ui.screens.GenreSleeveArtwork
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors
import java.time.Instant
import java.time.ZoneId

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GenrePage(
  slug: String,
  genrePage: GenrePageResponse?,
  isLoading: Boolean,
  errorMessage: String?,
  roomState: RoomState,
  onClose: () -> Unit,
  onTuneStation: (Station) -> Unit,
  onOpenGenre: (String) -> Unit,
  onPeek: (Station) -> Unit = {},
) {
  val colors = LocalElsewhereColors.current
  val reduced = LocalReducedMotion.current
  val haptic = LocalHapticFeedback.current
  val bodyArrival = remember(slug, reduced) { Animatable(if (reduced) 1f else 0f) }
  LaunchedEffect(slug, reduced) {
    if (!reduced) {
      bodyArrival.snapTo(0f)
      bodyArrival.animateTo(1f, spring(dampingRatio = 0.86f, stiffness = 320f))
    }
  }
  var showHours by rememberSaveable(slug) { mutableStateOf(false) }
  var selectedHour by rememberSaveable(slug) { mutableStateOf<HourBucket?>(null) }
  var selectedSubgenre by rememberSaveable(slug) { mutableStateOf<String?>(null) }
  val stations = genrePage?.stations.orEmpty()
  val subgenres = genrePage?.subgenres.orEmpty()
  val activeSubgenre = subgenres.firstOrNull { it.name == selectedSubgenre }
  val filtered = remember(stations, activeSubgenre) {
    val ids = activeSubgenre?.stationIds?.toSet()
    if (ids == null) stations else stations.filter { it.uuid in ids }
  }
  val now = LocalNightClock.current ?: Instant.now()
  val clocks = remember(filtered, now.epochSecond / 60) {
    filtered.associateWith { it.localHourAndClock(now) }
  }
  val listed = remember(clocks, selectedHour) {
    filtered.filter { selectedHour == null || clocks[it]?.first == selectedHour }
      .sortedBy { clockMinutes(clocks[it]?.second) ?: Int.MAX_VALUE }
  }
  val title = genrePage?.genre?.name?.takeIf(String::isNotBlank) ?: slug.replace('-', ' ').replaceFirstChar(Char::uppercase)
  BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    val heroHeight = paneHeroHeight(maxWidth, maxHeight)
    val collapseState = rememberCollapsingHeaderState(expandedHeight = heroHeight, collapsedHeight = 56.dp)
    val firstStation = listed.firstOrNull()
    Column(
      Modifier.widthIn(max = 760.dp).fillMaxSize().nestedScroll(collapseState.connection),
    ) {
      CollapsingPageHero(
        title = title,
        eyebrow = if (stations.isNotEmpty()) "LIVE NOW · ${stations.size}" else null,
        onClose = onClose,
        state = collapseState,
        media = {
          GenreSleeveArtwork(genreSleeveKind(slug), slug, minOf(stations.size, 24), Modifier.fillMaxSize())
        },
        expandedAction = {
          if (firstStation != null) {
            Box(
              Modifier.heightIn(min = 48.dp).background(colors.lacquer)
                .clickable(role = Role.Button, onClickLabel = "Tune to ${firstStation.name}") { onTuneStation(firstStation) }
                .padding(horizontal = 22.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text("Tune in", style = MaterialTheme.typography.titleSmall, color = colors.onLacquer)
            }
          }
        },
        collapsedAction = {
          if (firstStation != null) {
            CompactHeroAction(label = "Tune in", onClick = { onTuneStation(firstStation) })
          }
        },
      )
      LazyColumn(
        Modifier
          .weight(1f)
          .fillMaxWidth()
          .graphicsLayer {
            val a = bodyArrival.value
            alpha = 0.70f + 0.30f * a
            translationY = (1f - a) * 14.dp.toPx()
          },
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
      ) {
    if (genrePage == null) {
      item(key = "status", contentType = "message") {
        if (!errorMessage.isNullOrBlank()) EmptyNote(errorMessage)
        else if (isLoading) EmptyNote("Loading stations…")
      }
    }
    if (subgenres.isNotEmpty()) {
      stickyHeader(key = "sounds", contentType = "choices") {
        Column(Modifier.fillMaxWidth().background(colors.ink.copy(alpha = 0.96f))) {
          Row(Modifier.horizontalScroll(rememberScrollState())) {
            GenreChoice("All sounds", activeSubgenre == null) { selectedSubgenre = null; selectedHour = null }
            subgenres.forEach { sub ->
              GenreChoice(sub.name, sub == activeSubgenre) {
                selectedSubgenre = if (sub == activeSubgenre) null else sub.name
                selectedHour = null
              }
            }
          }
          HorizontalDivider(color = colors.rule)
        }
      }
    }
    if (clocks.values.any { it != null } || selectedHour != null) {
      item(key = "hours", contentType = "choices") {
        val times = remember(clocks) { clocks.values.filterNotNull() }
        Row(
          Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .clickable(role = Role.Button) { showHours = !showHours }
            .semantics { stateDescription = if (showHours) "Expanded" else "Collapsed" },
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(selectedHour?.let { "Local hour · ${it.label}" } ?: "Local hour", Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium, color = colors.foilText)
          // A day runs left to right. Only stations with a reported local time leave a mark.
          Canvas(Modifier.size(width = 120.dp, height = 18.dp)) {
            times.forEach { (bucket, clock) ->
              val minute = clockMinutes(clock) ?: return@forEach
              val x = size.width * minute / 1440f
              drawLine(colors.hourColor(bucket), Offset(x, 0f), Offset(x, size.height), 2.dp.toPx())
            }
          }
          Text(if (showHours) "−" else "+", color = colors.foilText)
        }
        if (showHours) {
          Row(Modifier.horizontalScroll(rememberScrollState())) {
            GenreChoice("Any hour", selectedHour == null) { selectedHour = null }
            HourBucket.entries.filter { hour -> times.any { it.first == hour } || hour == selectedHour }.forEach { hour ->
              GenreChoice(hour.label, selectedHour == hour) { selectedHour = if (selectedHour == hour) null else hour }
            }
          }
        }
      }
    }
    if (listed.isNotEmpty()) {
      items(listed, key = { "station-${it.uuid}" }, contentType = { "station" }) { station ->
        val current = roomState.station?.uuid == station.uuid
        val interactionSource = remember { MutableInteractionSource() }
        val pressed by interactionSource.collectIsPressedAsState()
        val scale by animateFloatAsState(
          targetValue = if (pressed) 0.985f else 1f,
          animationSpec = tween(durationMillis = 120),
          label = "genreStationPress",
        )
        Row(
          Modifier.fillMaxWidth().heightIn(min = 64.dp)
            .graphicsLayer {
              scaleX = scale
              scaleY = scale
            }
            .then(if (pressed) Modifier.border(1.dp, colors.foilLine) else Modifier)
            .combinedClickable(
              interactionSource = interactionSource,
              indication = null,
              role = Role.Button,
              onClickLabel = "Tune to ${station.name}",
              onLongClickLabel = "Station details",
              onLongClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onPeek(station)
              },
              onClick = { onTuneStation(station) },
            )
            .semantics { if (current) stateDescription = "Current station" },
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          StationPlate(station, 40.dp)
          Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
            Text(
              station.name,
              style = MaterialTheme.typography.titleSmall,
              color = if (current) colors.foilText else colors.bone,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              station.placeLabel,
              style = MaterialTheme.typography.bodySmall,
              color = colors.dust,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          clocks[station]?.let { (hour, clock) ->
            SectionLabel(clock, color = colors.hourColor(hour))
          }
        }
      }
    } else if (genrePage != null) {
      item(key = "empty", contentType = "message") {
        EmptyNote(if (selectedHour == null) "No stations listed for this sound." else "No stations match this hour.")
      }
    }
    val others = genrePage?.others.orEmpty()
    if (others.isNotEmpty()) {
      item(key = "more", contentType = "heading") {
        SectionLabel("Other sounds", Modifier.padding(top = 18.dp, bottom = 6.dp))
      }
      items(others, key = { "sound-${it.slug}" }, contentType = { "sound" }) { other ->
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button) { onOpenGenre(other.slug) },
          horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
          GenreSleeveArtwork(genreSleeveKind(other.slug), other.slug, minOf(other.count, 24), Modifier.size(32.dp))
          Text(other.name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = colors.foilText)
          Text("${other.count}", style = MaterialTheme.typography.bodySmall, color = colors.dust)
        }
      }
    }
      }
    }
  }
}

@Composable
private fun GenreChoice(label: String, selected: Boolean, onClick: () -> Unit) {
  val colors = LocalElsewhereColors.current
  Box(
    Modifier
      .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
      .then(
        if (selected) {
          Modifier.background(colors.glideFillBrush()).border(1.dp, colors.glideBorderBrush(), RectangleShape)
        } else {
          Modifier
        },
      )
      .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
      .padding(horizontal = 10.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(label, style = MaterialTheme.typography.bodyMedium,
      fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, color = if (selected) colors.bone else colors.dust)
  }
}
