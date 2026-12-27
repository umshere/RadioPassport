package com.elsewheremusic.app.ui.night.hall

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elsewheremusic.app.audio.RoomState
import com.elsewheremusic.app.data.HourBucket
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.ui.HallUiState
import com.elsewheremusic.app.ui.night.AdaptiveTwoPane
import com.elsewheremusic.app.ui.night.CountryFlag
import com.elsewheremusic.app.ui.night.ElsewhereMark
import com.elsewheremusic.app.ui.night.HallLayout
import com.elsewheremusic.app.ui.night.LocalNightClock
import com.elsewheremusic.app.ui.night.LocalReducedMotion
import com.elsewheremusic.app.ui.night.NightActions
import com.elsewheremusic.app.ui.night.SectionLabel
import com.elsewheremusic.app.ui.night.SettleEasing
import com.elsewheremusic.app.ui.night.StationPlate
import com.elsewheremusic.app.ui.night.StationRow
import com.elsewheremusic.app.ui.night.foilText
import com.elsewheremusic.app.ui.night.hourColor
import com.elsewheremusic.app.ui.theme.AzeretMonoFamily
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors
import java.time.Instant

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HallScreen(
  uiState: HallUiState,
  roomState: RoomState,
  actions: NightActions,
  onPeek: (Station) -> Unit,
  modifier: Modifier = Modifier,
  searchTick: Int = 0,
  layout: HallLayout = HallLayout.Compact,
  hingeBounds: Rect? = null,
) {
  val now = LocalNightClock.current ?: Instant.now()
  val reducedMotion = LocalReducedMotion.current
  val seeking = uiState.searchQuery.trim().length >= 2
  val country = uiState.selectedCountry
  val board = when {
    seeking -> uiState.searchResults.orEmpty()
    country != null -> uiState.countryVisibleStations
    else -> uiState.catalogStations
  }
  val boardHours = remember(board, now) {
    board.distinctBy(Station::uuid).associateWith { it.localHourAndClock(now)?.first }
  }
  val counts = remember(boardHours) { boardHours.values.filterNotNull().groupingBy { it }.eachCount() }
  val selectedHour = uiState.selectedHour
  val departures = remember(boardHours, selectedHour, seeking) {
    boardHours.filterValues { hour -> seeking || selectedHour == null || selectedHour == hour }.keys.toList()
  }
  var fullBoard by rememberSaveable(selectedHour, country, uiState.selectedLanguage, uiState.selectedState) {
    mutableStateOf(false)
  }
  val shownDepartures = if (seeking || fullBoard) departures else departures.take(6)
  val activeId = roomState.station?.uuid
  val places = remember(uiState.arrivalStation, uiState.resumeStation, uiState.keptStations, uiState.catalogStations, selectedHour, country) {
    val featured = if (selectedHour == null && country == null) {
      listOfNotNull(uiState.resumeStation, uiState.arrivalStation)
    } else {
      listOfNotNull(uiState.arrivalStation, uiState.resumeStation)
    }
    (featured + uiState.keptStations.filter { it.playableUrl != null }.take(2) + uiState.catalogStations)
      .asSequence()
      .filter { it.playableUrl != null }
      .distinctBy(Station::uuid)
      .take(6)
      .toList()
  }
  val loading = if (seeking) uiState.isSearching else
    uiState.isLoading || uiState.isLoadingCountry || uiState.isLoadingLanguage || uiState.isLoadingState
  val error = if (country != null) uiState.countryError else uiState.errorMessage
  val cachedNotice = uiState.keeperNotice?.takeIf { !seeking && it.startsWith("Offline") }
  val retry = {
    when {
      seeking -> actions.onSearchQueryChange(uiState.searchQuery)
      country != null -> actions.onSelectCountry(country)
      else -> actions.onRefresh()
    }
  }
  val keptIds = remember(uiState.keptStations) { uiState.keptIds }
  val keptStations = remember(uiState.keptStations) { keptShelfStations(uiState.keptStations) }

  val listState = androidx.compose.foundation.lazy.rememberLazyListState()
  val searchFocus = remember { androidx.compose.ui.focus.FocusRequester() }
  var searchOpen by rememberSaveable { mutableStateOf(false) }
  val searchIndex = (if (!seeking && places.isNotEmpty()) 1 else 0) +
    (if (!seeking && keptStations.isNotEmpty()) 1 else 0) +
    (if (!seeking) 2 else 0)
  val caption = remember(places, departures, selectedHour, now) { hallCaption(places, boardHours.size, selectedHour, now) }
  // The header search icon lands here: bring the field into view and open the keyboard.
  androidx.compose.runtime.LaunchedEffect(searchTick, layout) {
    if (searchTick > 0) {
      searchOpen = true
      kotlinx.coroutines.yield()
      if (layout == HallLayout.Compact) {
        listState.scrollToItem(searchIndex)
      }
      runCatching { searchFocus.requestFocus() }
    }
  }

  val boardContent: LazyListScope.() -> Unit = {
    item(key = "departures-heading") {
      val heading = if (seeking) "Search results" else "Departures"
      Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        SectionLabel(
          if (loading && departures.isEmpty()) heading else if (seeking) "$heading · ${departures.size}" else "$heading · ${departures.size} on air",
          Modifier.weight(1f),
        )
        if (!seeking) {
          Text(
            "Hold a row to peek",
            style = MaterialTheme.typography.bodySmall,
            fontSize = 12.sp,
            color = LocalElsewhereColors.current.dust,
            modifier = Modifier.padding(end = 12.dp),
          )
        }
      }
    }
    if (loading || error != null || cachedNotice != null || departures.isEmpty()) {
      item(key = "board-status") {
        when {
          loading -> HallStatus(if (seeking) "Looking for stations…" else "Checking the departures board…")
          error != null -> HallStatus("Signal lost", error, retry)
          cachedNotice != null -> HallStatus("Offline", "Showing your last departures board.", retry)
          seeking -> HallStatus("No stations found", "Try a station, place or sound.", retry)
          selectedHour != null -> HallStatus("No departures at this hour", "Choose another hour or clear the filter.")
          else -> HallStatus("No departures on the board", onRetry = retry)
        }
      }
    }
    if (!seeking || !loading) {
      stationItems("departure", shownDepartures, keptIds, activeId, { actions.onTuneFrom(it, departures) }, onPeek, reducedMotion)
    }
    if (!seeking) {
      if (!fullBoard && shownDepartures.size < departures.size) {
        item(key = "more-departures") {
          HallTextButton(
            "All ${departures.size} departures",
            modifier = Modifier.padding(start = 16.dp, top = 8.dp),
            onClick = { fullBoard = true },
          )
        }
      }
      item(key = "surprise") {
        HallTextButton("Surprise me", modifier = Modifier.padding(start = 16.dp, top = 4.dp), onClick = actions.onSurpriseMe)
      }
      if (uiState.genres.isNotEmpty()) {
        item(key = "genres") { HallGenres(uiState.genres, actions.onOpenGenre) }
      }
      if (uiState.localSounds.isNotEmpty()) {
        item(key = "local-sounds", contentType = "sleeve-shelf") {
          HomeLocalSounds(uiState.localSounds, actions.onOpenLocalSound)
        }
      }
      item(key = "artists") { HallArtists(activeId, actions.onOpenArtist) }
      if (uiState.recentStations.isNotEmpty()) {
        item(key = "recent-heading") { ShelfHeading("Recently played") }
        stationItems("recent", uiState.recentStations, keptIds, activeId, { actions.onTuneFrom(it, uiState.recentStations) }, onPeek, reducedMotion)
      }
    }
  }

  when (layout) {
    HallLayout.Expanded -> {
      AdaptiveTwoPane(
        hingeBounds = hingeBounds,
        defaultLeadingWeight = 0.46f,
        modifier = modifier.fillMaxSize(),
        leading = {
          Column(
            modifier = Modifier
              .fillMaxSize()
              .verticalScroll(rememberScrollState())
              .padding(bottom = 24.dp),
          ) {
            if (!seeking && places.isNotEmpty()) {
              HallPlacePager(places, now, roomState, uiState.stampedIds, actions, onPeek, selectedHour to country)
            }
            if (!seeking) {
              HallHourRail(selectedHour, counts, actions.onToggleHour)
              HallCaption(caption)
            }
            if (searchOpen || uiState.searchQuery.isNotEmpty()) {
              HallSearch(uiState.searchQuery, actions.onSearchQueryChange, searchFocus)
            }
            if (country != null || uiState.selectedLanguage != null || uiState.selectedState != null) {
              HallFilters(uiState, actions)
            }
          }
        },
        trailing = {
          LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp),
          ) {
            if (!seeking && keptStations.isNotEmpty()) {
              item(key = "kept-strip") {
                HallKeptStrip(
                  stations = keptStations,
                  activeId = activeId,
                  now = now,
                  onTune = { actions.onTuneFrom(it, keptStations) },
                  onPeek = onPeek,
                )
              }
            }
            boardContent()
          }
        },
      )
    }
    HallLayout.Compact -> {
      LazyColumn(state = listState, modifier = modifier, contentPadding = PaddingValues(bottom = 28.dp)) {
        if (!seeking && places.isNotEmpty()) {
          item(key = "place-pager") {
            HallPlacePager(places, now, roomState, uiState.stampedIds, actions, onPeek, selectedHour to country)
          }
        }
        if (!seeking && keptStations.isNotEmpty()) {
          item(key = "kept-strip") {
            HallKeptStrip(
              stations = keptStations,
              activeId = activeId,
              now = now,
              onTune = { actions.onTuneFrom(it, keptStations) },
              onPeek = onPeek,
            )
          }
        }
        if (!seeking) {
          stickyHeader(key = "hours", contentType = "hours") {
            HallHourRail(selectedHour, counts, actions.onToggleHour, pinned = true)
          }
        }
        if (!seeking) {
          item(key = "caption") { HallCaption(caption) }
        }
        if (searchOpen || uiState.searchQuery.isNotEmpty()) {
          item(key = "search") { HallSearch(uiState.searchQuery, actions.onSearchQueryChange, searchFocus) }
        }
        if (country != null || uiState.selectedLanguage != null || uiState.selectedState != null) {
          item(key = "filters") { HallFilters(uiState, actions) }
        }
        boardContent()
      }
    }
  }
}

private fun LazyListScope.stationItems(
  section: String,
  stations: List<Station>,
  keptIds: Set<String>,
  activeId: String?,
  onTune: (Station) -> Unit,
  onPeek: (Station) -> Unit,
  reducedMotion: Boolean,
) {
  items(stations.distinctBy(Station::uuid), key = { "$section-${it.uuid}" }, contentType = { "station" }) { station ->
    val motion = if (reducedMotion) Modifier else Modifier.animateItem(
      fadeInSpec = tween(240, easing = SettleEasing),
      placementSpec = tween(440, easing = SettleEasing),
      fadeOutSpec = tween(160, easing = SettleEasing),
    )
    StationRow(
      station = station,
      kept = station.uuid in keptIds,
      active = station.uuid == activeId,
      onClick = { onTune(station) },
      onPeek = { onPeek(station) },
      modifier = motion.padding(start = 4.dp, end = 4.dp),
    )
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HallKeptStrip(
  stations: List<Station>,
  activeId: String?,
  now: Instant,
  onTune: (Station) -> Unit,
  onPeek: (Station) -> Unit,
) {
  val colors = LocalElsewhereColors.current
  Column(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 6.dp)) {
    SectionLabel(
      "Kept · ${stations.size}",
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
      color = colors.dust,
    )
    LazyRow(
      contentPadding = PaddingValues(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      items(stations, key = { "kept-${it.uuid}" }, contentType = { "kept-card" }) { station ->
        val active = station.uuid == activeId
        val time = remember(station, now.epochSecond / 60L) { station.localHourAndClock(now) }
        Row(
          modifier = Modifier
            .width(204.dp)
            .heightIn(min = 64.dp)
            .background(colors.hide.copy(alpha = 0.90f))
            .border(1.dp, if (active) colors.foil else colors.rule)
            .combinedClickable(
              role = Role.Button,
              onClickLabel = "Tune to ${station.name}",
              onLongClickLabel = "Station details",
              onLongClick = { onPeek(station) },
              onClick = { onTune(station) },
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
          horizontalArrangement = Arrangement.spacedBy(9.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          StationPlate(station, 40.dp)
          Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
              horizontalArrangement = Arrangement.spacedBy(4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              CountryFlag(station.countryCode)
              Text(
                station.primaryCity,
                style = MaterialTheme.typography.titleSmall,
                fontSize = 13.sp,
                color = colors.bone,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
              )
              Icon(Icons.Filled.Bookmark, contentDescription = null, modifier = Modifier.size(12.dp), tint = colors.foil)
            }
            Text(
              station.name,
              style = MaterialTheme.typography.bodySmall,
              fontSize = 12.sp,
              color = colors.dust,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          if (time != null) {
            Text(
              time.second,
              style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = AzeretMonoFamily,
                fontSize = 11.sp,
                letterSpacing = 0.sp,
                fontFeatureSettings = "tnum",
              ),
              color = colors.hourColor(time.first),
              maxLines = 1,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun HallHourRail(
  selectedHour: HourBucket?,
  counts: Map<HourBucket, Int>,
  onSelect: (HourBucket) -> Unit,
  pinned: Boolean = false,
) {
  val colors = LocalElsewhereColors.current
  Column(
    Modifier
      .fillMaxWidth()
      .padding(top = if (pinned) 0.dp else 10.dp)
      .background(colors.ink.copy(alpha = 0.96f)),
  ) {
    HorizontalDivider(color = colors.rule.copy(alpha = 0.55f))
    Row(
      Modifier.fillMaxWidth().padding(horizontal = 6.dp).selectableGroup(),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      HourBucket.entries.forEach { hour ->
        HourTile(hour, counts[hour] ?: 0, selectedHour == hour, { onSelect(hour) }, Modifier.weight(1f))
      }
    }
    HorizontalDivider(color = colors.rule)
  }
}

@Composable
private fun HourTile(hour: HourBucket, count: Int, selected: Boolean, onSelect: () -> Unit, modifier: Modifier) {
  val colors = LocalElsewhereColors.current
  val tint = colors.hourColor(hour)
  val empty = count == 0 && !selected
  val underline by animateFloatAsState(
    targetValue = if (selected) 1f else 0f,
    animationSpec = if (LocalReducedMotion.current) snap() else tween(350, easing = SettleEasing),
    label = "hourUnderline",
  )
  Box(
    modifier
      .heightIn(min = 54.dp)
      .background(if (selected) tint.copy(alpha = 0.12f) else colors.ink.copy(alpha = 0f))
      .selectable(selected = selected, role = Role.Tab, onClick = onSelect)
      .semantics { contentDescription = "${hour.label}, $count stations" }
      .alpha(if (empty) 0.44f else 1f),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(2.dp),
      modifier = Modifier.padding(vertical = 8.dp, horizontal = 2.dp),
    ) {
      Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        HourGlyph(hour, Modifier.size(14.dp))
        Text(
          hour.label,
          style = MaterialTheme.typography.bodyMedium.copy(
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
          ),
          color = if (selected) colors.bone else colors.dust,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Text(
        text = if (count > 0) "$count" else "—",
        style = MaterialTheme.typography.labelSmall.copy(
          fontFamily = AzeretMonoFamily,
          fontSize = 11.sp,
          lineHeight = 13.sp,
          letterSpacing = 0.sp,
          fontFeatureSettings = "tnum",
        ),
        color = if (selected) tint else colors.dust.copy(alpha = 0.72f),
        maxLines = 1,
      )
    }
    Canvas(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(2.dp)) {
      val half = size.width * 0.36f * underline
      drawLine(tint, Offset(center.x - half, center.y), Offset(center.x + half, center.y), size.height)
    }
  }
}

@Composable
private fun HourGlyph(hour: HourBucket, modifier: Modifier) {
  val tint = LocalElsewhereColors.current.hourColor(hour)
  Canvas(modifier) {
    val stroke = 1.3.dp.toPx()
    val r = size.minDimension
    fun point(x: Float, y: Float) = Offset(r * x, r * y)
    when (hour) {
      HourBucket.DAWN, HourBucket.DUSK -> {
        drawArc(tint, 180f, 180f, false, point(.26f, .43f), Size(r * .48f, r * .48f), style = Stroke(stroke))
        drawLine(tint, point(.08f, .67f), point(.92f, .67f), stroke)
        if (hour == HourBucket.DAWN) {
          drawLine(tint, point(.5f, .17f), point(.5f, .32f), stroke)
          drawLine(tint, point(.21f, .31f), point(.29f, .39f), stroke)
          drawLine(tint, point(.79f, .31f), point(.71f, .39f), stroke)
        } else {
          drawLine(tint, point(.21f, .83f), point(.79f, .83f), stroke)
          drawLine(tint, point(.5f, .12f), point(.5f, .33f), stroke)
        }
      }
      HourBucket.MIDDAY -> {
        drawCircle(tint, r * .21f, style = Stroke(stroke))
        drawLine(tint, point(.50f, .04f), point(.50f, .19f), stroke)
        drawLine(tint, point(.50f, .81f), point(.50f, .96f), stroke)
        drawLine(tint, point(.04f, .50f), point(.19f, .50f), stroke)
        drawLine(tint, point(.81f, .50f), point(.96f, .50f), stroke)
      }
      HourBucket.NIGHT -> {
        drawArc(tint, 12f, 258f, false, point(.13f, .13f), Size(r * .73f, r * .73f), style = Stroke(stroke))
        drawArc(tint, 75f, 111f, false, point(.47f, .06f), Size(r * .58f, r * .58f), style = Stroke(stroke))
      }
    }
  }
}

@Composable
private fun HallSearch(query: String, onQueryChange: (String) -> Unit, focusRequester: androidx.compose.ui.focus.FocusRequester) {
  val colors = LocalElsewhereColors.current
  val focus = LocalFocusManager.current
  Row(
    Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp)
      .background(colors.hide).border(1.dp, colors.rule).heightIn(min = 48.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(Icons.Filled.Search, null, Modifier.padding(horizontal = 12.dp).size(20.dp), tint = colors.foilText)
    BasicTextField(
      value = query,
      onValueChange = onQueryChange,
      modifier = Modifier.weight(1f).focusRequester(focusRequester).semantics { contentDescription = "Search stations" },
      textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.bone),
      cursorBrush = SolidColor(colors.foilText),
      singleLine = true,
      keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
      keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
      decorationBox = { input ->
        Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(end = 8.dp), contentAlignment = Alignment.CenterStart) {
          if (query.isEmpty()) {
            Text("Search stations, places or sounds", style = MaterialTheme.typography.bodyMedium, color = colors.dust)
          }
          input()
        }
      },
    )
    if (query.isNotEmpty()) {
      IconButton(onClick = { onQueryChange("") }, modifier = Modifier.size(48.dp)) {
        Icon(Icons.Filled.Close, "Clear search", tint = colors.dust)
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HallFilters(uiState: HallUiState, actions: NightActions) {
  FlowRow(
    Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    uiState.selectedCountry?.let { FilterChip(it) { actions.onSelectCountry(null) } }
    uiState.selectedLanguage?.let { FilterChip(it) { actions.onSelectCountryLanguage(null) } }
    uiState.selectedState?.let { FilterChip(it) { actions.onSelectCountryState(null) } }
  }
}

@Composable
private fun FilterChip(label: String, onClear: () -> Unit) {
  val colors = LocalElsewhereColors.current
  Row(
    Modifier.heightIn(min = 48.dp).background(colors.leather).border(1.dp, colors.foilLine)
      .clickable(role = Role.Button, onClickLabel = "Remove $label filter", onClick = onClear)
      .padding(horizontal = 10.dp, vertical = 6.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(label, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.bodySmall, color = colors.bone)
    Icon(Icons.Filled.Close, null, Modifier.size(14.dp), tint = colors.foilText)
  }
}

@Composable
internal fun ShelfHeading(text: String, modifier: Modifier = Modifier) {
  Text(
    text, modifier.padding(start = 16.dp, top = 24.dp, bottom = 10.dp),
    style = MaterialTheme.typography.headlineSmall,
    color = LocalElsewhereColors.current.bone,
  )
}

@Composable
private fun HallStatus(title: String, detail: String? = null, onRetry: (() -> Unit)? = null) {
  val colors = LocalElsewhereColors.current
  Column(
    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
      .background(colors.leather).border(1.dp, colors.foilLine)
      .semantics { liveRegion = LiveRegionMode.Polite }.padding(14.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      ElsewhereMark(16.dp)
      Text(title, style = MaterialTheme.typography.headlineSmall, color = colors.bone)
    }
    if (detail != null) Text(detail, style = MaterialTheme.typography.bodyMedium, color = colors.dust)
    if (onRetry != null) {
      HallTextButton("Try again", onClick = onRetry)
    }
  }
}

@Composable
private fun HallTextButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
  val colors = LocalElsewhereColors.current
  Box(
    modifier.heightIn(min = 48.dp)
      .clickable(role = Role.Button, onClick = onClick).padding(end = 12.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.foilText)
  }
}


@Composable
private fun HallCaption(text: String) {
  val colors = LocalElsewhereColors.current
  if (text.isBlank()) return
  Text(
    text,
    style = MaterialTheme.typography.bodyMedium.copy(
      fontFamily = com.elsewheremusic.app.ui.theme.NewsreaderFamily,
      fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
      fontSize = 16.sp,
      lineHeight = 22.sp,
    ),
    color = colors.bone,
    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp),
  )
}

private fun hallCaption(places: List<Station>, onAir: Int, selected: HourBucket?, now: Instant): String {
  if (selected != null) return when (selected) {
    HourBucket.DAWN -> "Where the day is beginning."
    HourBucket.MIDDAY -> "Where the sun is high."
    HourBucket.DUSK -> "Where the light is going."
    HourBucket.NIGHT -> "Where the night is deep."
  }
  val seen = LinkedHashMap<HourBucket, String>()
  for (station in places) {
    val hour = station.localHourAndClock(now)?.first ?: continue
    if (hour !in seen) seen[hour] = station.primaryCity
    if (seen.size == 2) break
  }
  if (seen.size < 2 || onAir == 0) return ""
  val parts = seen.map { (hour, city) ->
    val lead = when (hour) {
      HourBucket.DAWN -> "morning"
      HourBucket.MIDDAY -> "midday"
      HourBucket.DUSK -> "evening"
      HourBucket.NIGHT -> "the small hours"
    }
    "$lead in $city"
  }
  return "$onAir stations on the air: ${parts.joinToString(", ")}."
}
