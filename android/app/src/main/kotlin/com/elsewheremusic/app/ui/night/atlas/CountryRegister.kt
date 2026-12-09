package com.elsewheremusic.app.ui.night.atlas

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elsewheremusic.app.data.CountryItem
import com.elsewheremusic.app.data.HourBucket
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.ui.night.CountryFlag
import com.elsewheremusic.app.ui.night.LocalNightClock
import com.elsewheremusic.app.ui.night.LocalReducedMotion
import com.elsewheremusic.app.ui.night.SettleEasing
import com.elsewheremusic.app.ui.night.StationPlate
import com.elsewheremusic.app.ui.night.foilText
import com.elsewheremusic.app.ui.night.hourColor
import com.elsewheremusic.app.ui.theme.AzeretMonoFamily
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ClockFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun CountryRegister(
  countryName: String,
  countries: List<CountryItem>,
  stations: List<Station>,
  languages: List<Pair<String, Int>>,
  selectedLanguage: String?,
  regions: List<Pair<String, Int>>,
  selectedRegion: String?,
  isLoading: Boolean,
  errorMessage: String?,
  keptIds: Set<String>,
  playingId: String?,
  isLive: Boolean,
  onBack: () -> Unit,
  onSelectLanguage: (String?) -> Unit,
  onSelectRegion: (String?) -> Unit,
  onTune: (Station) -> Unit,
  onPeek: (Station) -> Unit,
  onRetry: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = LocalElsewhereColors.current
  val label = shortCountryLabel(countryName, countries)
  val iso = countries.firstOrNull { it.name.equals(countryName, ignoreCase = true) }?.isoCode
    ?: stations.firstNotNullOfOrNull { it.countryCode?.takeIf { code -> code.isNotBlank() } }
  val catalogCount = countries.firstOrNull { it.name.equals(countryName, ignoreCase = true) }?.stationcount ?: 0
  val shownCount = when {
    stations.isNotEmpty() -> stations.size
    isLoading -> catalogCount
    else -> 0
  }
  val layout = remember(stations, label) { layoutCountry(label, stations) }
  val note = if (stations.isNotEmpty()) countryNote(layout, stations.size) else null

  Box(
    modifier
      .fillMaxSize()
      .background(colors.ink)
      .semantics { contentDescription = "$label register" },
  ) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().imePadding(),
      contentPadding = PaddingValues(bottom = 28.dp),
    ) {
      stickyHeader(key = "header", contentType = "header") {
        RegisterHeader(
          name = label,
          iso = iso,
          countLabel = stationCountLabel(shownCount),
          headerZone = if (stations.isNotEmpty()) layout.headerZone else null,
          isLoading = isLoading,
          onBack = onBack,
        )
      }
      if (note != null) {
        item(key = "note", contentType = "note") {
          Text(
            text = note,
            color = colors.dust,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 18.sp),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
          )
        }
      }
      if (languages.isNotEmpty()) {
        item(key = "languages", contentType = "chips") {
          FilterStrip(
            title = "Language",
            allLabel = "All languages",
            allSelected = selectedLanguage == null,
            onAll = { onSelectLanguage(null) },
            chips = languages,
            selected = selectedLanguage,
            onSelect = onSelectLanguage,
          )
        }
      }
      if (regions.isNotEmpty()) {
        item(key = "regions", contentType = "chips") {
          FilterStrip(
            title = "Region",
            allLabel = "All regions",
            allSelected = selectedRegion == null,
            onAll = { onSelectRegion(null) },
            chips = regions,
            selected = selectedRegion,
            onSelect = onSelectRegion,
          )
        }
      }
      when {
        isLoading && stations.isEmpty() -> {
          item(key = "loading", contentType = "loading") { RegisterSkeleton(rows = 6, plate = true) }
        }
        !errorMessage.isNullOrBlank() && stations.isEmpty() -> {
          item(key = "error", contentType = "message") {
            AtlasMessage(message = errorMessage, actionLabel = "Try again", onAction = onRetry)
          }
        }
        stations.isEmpty() -> {
          item(key = "empty", contentType = "message") {
            AtlasMessage(message = "No matching stations in $label right now.")
          }
        }
        else -> {
          if (!errorMessage.isNullOrBlank()) {
            item(key = "stale-error", contentType = "message") {
              AtlasMessage(message = errorMessage, actionLabel = "Try again", onAction = onRetry)
            }
          }
          layout.groups.forEach { group ->
            item(key = "head-${group.key}", contentType = "heading") {
              CityHeading(title = group.title, zone = group.clockZone)
            }
            itemsIndexed(
              items = group.stations,
              key = { index, station ->
                val id = station.uuid.ifBlank { "${group.key}-$index-${station.name}" }
                "st-$id"
              },
              contentType = { _, _ -> "station" },
            ) { _, station ->
              CountryStationRow(
                station = station,
                kept = station.uuid in keptIds,
                active = playingId != null && playingId == station.uuid,
                live = isLive && playingId != null && playingId == station.uuid,
                onTune = onTune,
                onPeek = onPeek,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun RegisterHeader(
  name: String,
  iso: String?,
  countLabel: String,
  headerZone: ZoneId?,
  isLoading: Boolean,
  onBack: () -> Unit,
) {
  val colors = LocalElsewhereColors.current
  Column(
    Modifier
      .fillMaxWidth()
      .background(colors.ink)
      .padding(start = 4.dp, end = 16.dp, top = 4.dp, bottom = 8.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back to Atlas", tint = colors.bone)
      }
      TravellingFlag(iso)
      Column(Modifier.weight(1f).padding(start = 10.dp)) {
        Text(
          text = name,
          color = colors.bone,
          style = MaterialTheme.typography.headlineMedium.copy(fontSize = 30.sp, lineHeight = 36.sp),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.semantics { heading() },
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(2.dp),
          itemVerticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = countLabel.uppercase(Locale.ROOT),
            color = colors.dust,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          if (headerZone != null) {
            ZoneClock(zone = headerZone, withWord = true)
          }
          if (isLoading) {
            CircularProgressIndicator(
              modifier = Modifier.size(14.dp),
              color = colors.foil,
              strokeWidth = 1.5.dp,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun TravellingFlag(code: String?) {
  val reduced = LocalReducedMotion.current
  var arrived by remember(code) { mutableStateOf(reduced) }
  LaunchedEffect(code) { arrived = true }
  val scale by animateFloatAsState(
    targetValue = if (arrived) 1f else 0.6f,
    animationSpec = if (reduced) snap() else tween(500, easing = SettleEasing),
    label = "flagScale",
  )
  val shift by animateFloatAsState(
    targetValue = if (arrived) 0f else -36f,
    animationSpec = if (reduced) snap() else tween(500, easing = SettleEasing),
    label = "flagShift",
  )
  val density = LocalDensity.current
  Box(Modifier.size(width = 36.dp, height = 28.dp), contentAlignment = Alignment.Center) {
    CountryFlag(
      countryCode = code,
      modifier = Modifier.graphicsLayer {
        scaleX = scale
        scaleY = scale
        translationX = with(density) { shift.dp.toPx() }
      },
    )
  }
}

@Composable
private fun FilterStrip(
  title: String,
  allLabel: String,
  allSelected: Boolean,
  onAll: () -> Unit,
  chips: List<Pair<String, Int>>,
  selected: String?,
  onSelect: (String) -> Unit,
) {
  val colors = LocalElsewhereColors.current
  Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
    Text(
      text = title.uppercase(Locale.ROOT),
      color = colors.foilText,
      style = MaterialTheme.typography.labelLarge,
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState())
        .padding(horizontal = 16.dp)
        .padding(bottom = 4.dp),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      AtlasChip(label = allLabel, selected = allSelected, onClick = onAll)
      chips.forEach { (name, count) ->
        AtlasChip(
          label = "$name · $count",
          selected = selected.equals(name, ignoreCase = true),
          onClick = { onSelect(name) },
        )
      }
    }
  }
}

@Composable
private fun CityHeading(title: String, zone: ZoneId?) {
  val colors = LocalElsewhereColors.current
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 8.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = title.uppercase(Locale.ROOT),
      color = colors.foilText,
      style = MaterialTheme.typography.labelLarge,
      modifier = Modifier.weight(1f),
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
    )
    if (zone != null) {
      ZoneClock(zone = zone, withWord = false, modifier = Modifier.padding(start = 12.dp))
    }
  }
}

/** Reads the minute clock only here, so a tick does not rebuild the register. */
@Composable
private fun ZoneClock(zone: ZoneId, withWord: Boolean, modifier: Modifier = Modifier) {
  val colors = LocalElsewhereColors.current
  val now = LocalNightClock.current ?: Instant.now()
  val local = now.atZone(zone)
  val bucket = when (local.hour) {
    in 5..8 -> HourBucket.DAWN
    in 9..16 -> HourBucket.MIDDAY
    in 17..20 -> HourBucket.DUSK
    else -> HourBucket.NIGHT
  }
  val clock = ClockFormat.format(local)
  val tint = colors.hourColor(bucket)
  Row(
    modifier = modifier,
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Text(
      text = clock,
      color = tint,
      style = MaterialTheme.typography.bodyLarge.copy(
        fontFamily = AzeretMonoFamily,
        fontSize = 15.sp,
        lineHeight = 18.sp,
        letterSpacing = (-0.2).sp,
      ),
      modifier = Modifier.semantics { contentDescription = "Local time $clock" },
    )
    if (withWord) {
      Text(
        text = bucket.label.lowercase(Locale.ROOT),
        color = tint,
        style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.2.sp),
        maxLines = 1,
      )
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CountryStationRow(
  station: Station,
  kept: Boolean,
  active: Boolean,
  live: Boolean,
  onTune: (Station) -> Unit,
  onPeek: (Station) -> Unit,
) {
  val colors = LocalElsewhereColors.current
  val facts = remember(station) { stationFacts(station) }
  val name = station.name.ifBlank { "Name not sent" }
  val codec = station.codec?.trim()?.takeIf { it.isNotEmpty() }
  val interaction = remember { MutableInteractionSource() }
  val scale = rememberPressScale(interaction)
  val tune = remember(station, onTune) { { onTune(station) } }
  val peek = remember(station, onPeek) { { onPeek(station) } }
  Column(Modifier.fillMaxWidth()) {
    Box(Modifier.fillMaxWidth().height(1.dp).background(colors.rule))
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .background(if (active) lerp(colors.ink, colors.foil, 0.06f) else colors.ink),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        modifier = Modifier
          .weight(1f)
          .heightIn(min = 72.dp)
          .pressScale(scale)
          .combinedClickable(
            interactionSource = interaction,
            indication = null,
            onClick = tune,
            onLongClickLabel = "Station details",
            onLongClick = peek,
          )
          .clearAndSetSemantics {
            role = Role.Button
            contentDescription = buildString {
              append(name)
              if (facts != null) {
                append(", ")
                append(facts)
              }
              if (kept) append(", kept")
              if (live) append(", playing")
            }
            onClick(label = "Listen") { tune(); true }
          }
          .padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        StationPlate(station, 48.dp)
        Column(Modifier.weight(1f)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = name,
              color = colors.bone,
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false),
            )
            if (kept) {
              Icon(Icons.Filled.Bookmark, contentDescription = null, modifier = Modifier.size(14.dp), tint = colors.foil)
            }
          }
          if (facts != null) {
            Text(
              text = facts,
              color = colors.dust,
              style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 16.sp),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
        if (live || codec != null) {
          Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (live) LiveSignal()
            if (codec != null) {
              Text(
                text = codec,
                color = colors.dust,
                style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 0.4.sp),
                maxLines = 1,
              )
            }
          }
        }
      }
      IconButton(onClick = peek, modifier = Modifier.size(48.dp)) {
        Icon(Icons.Filled.MoreHoriz, contentDescription = "Details for $name", tint = colors.dust)
      }
    }
  }
}

@Composable
private fun LiveSignal() {
  val reduced = LocalReducedMotion.current
  if (reduced) {
    SignalBars(phase = 1f)
  } else {
    val transition = rememberInfiniteTransition(label = "liveBars")
    val phase by transition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
      label = "barPhase",
    )
    SignalBars(phase = phase)
  }
}

@Composable
private fun SignalBars(phase: Float) {
  val color = LocalElsewhereColors.current.ether
  Canvas(
    Modifier
      .size(width = 14.dp, height = 12.dp)
      .semantics { contentDescription = "Playing" },
  ) {
    val gap = 2.dp.toPx()
    val barWidth = 2.dp.toPx()
    val bases = floatArrayOf(0.45f, 1f, 0.7f)
    for (index in bases.indices) {
      val wobble = 0.4f + 0.6f * if (index == 1) phase else 1f - phase
      val barHeight = size.height * bases[index] * wobble
      drawRect(
        color = color,
        topLeft = Offset(index * (barWidth + gap), size.height - barHeight),
        size = Size(barWidth, barHeight),
      )
    }
  }
}

