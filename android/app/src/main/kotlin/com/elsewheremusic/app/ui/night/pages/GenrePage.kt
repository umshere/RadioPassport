package com.elsewheremusic.app.ui.night.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elsewheremusic.app.audio.RoomState
import com.elsewheremusic.app.data.GenrePageResponse
import com.elsewheremusic.app.data.HourBucket
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.data.clockMinutes
import com.elsewheremusic.app.data.genreSleeveKind
import com.elsewheremusic.app.ui.night.LocalNightClock
import com.elsewheremusic.app.ui.night.SectionLabel
import com.elsewheremusic.app.ui.night.StationRow
import com.elsewheremusic.app.ui.night.foilText
import com.elsewheremusic.app.ui.screens.GenreSleeveArtwork
import com.elsewheremusic.app.ui.screens.GenreSkyDial
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors
import java.time.Instant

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
) {
  val colors = LocalElsewhereColors.current
  var selectedHour by rememberSaveable(slug) { mutableStateOf<HourBucket?>(null) }
  var selectedSubgenre by rememberSaveable(slug) { mutableStateOf<String?>(null) }
  val stations = genrePage?.stations.orEmpty()
  val now = LocalNightClock.current ?: Instant.now()
  val subgenres = genrePage?.subgenres.orEmpty()
  val activeSubgenre = subgenres.firstOrNull { it.name == selectedSubgenre }
  val filtered = remember(stations, activeSubgenre) {
    if (activeSubgenre == null) stations else stations.filter { it.uuid in activeSubgenre.stationIds.toSet() }
  }
  val listed = remember(filtered, selectedHour) {
    filtered.filter { selectedHour == null || it.localHourAndClock(now)?.first == selectedHour }
      .sortedBy { clockMinutes(it.localHourAndClock()?.second) ?: 9999 }
  }
  val title = genrePage?.genre?.name?.takeIf(String::isNotBlank) ?: slug.replace('-', ' ').replaceFirstChar(Char::uppercase)
  val countries = filtered.map { it.country.trim().lowercase() }.filter(String::isNotBlank).toSet().size
  Column(Modifier.fillMaxSize().background(colors.ink).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
    PageHeader("A SOUND · $countries COUNTRIES", "BACK", onClose)
    Row(Modifier.fillMaxWidth().background(colors.leather).border(1.dp, colors.foilLine).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
      GenreSleeveArtwork(genreSleeveKind(slug), slug, liveCount = minOf(filtered.size, 24), modifier = Modifier.size(132.dp))
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel("${filtered.size} STATIONS · $countries COUNTRIES", color = colors.foilText)
        Text(title, style = MaterialTheme.typography.headlineMedium.copy(fontStyle = FontStyle.Italic), color = colors.bone)
        Text("Live stations tagged with this sound.", style = MaterialTheme.typography.bodyMedium, color = colors.dust)
      }
    }
    when {
      isLoading && genrePage == null -> EmptyNote("The station register is opening…")
      !errorMessage.isNullOrBlank() && genrePage == null -> EmptyNote(errorMessage)
    }
    if (filtered.isNotEmpty()) {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel("THE 24-HOUR SKY")
        GenreSkyDial(stations = filtered, selectedHour = selectedHour, playingUuid = roomState.station?.uuid,
          onToggleHour = { hour -> selectedHour = if (selectedHour == hour) null else hour }, onTapStation = onTuneStation)
        Text("Each light marks a station’s local hour. Select an hour to narrow the list.", style = MaterialTheme.typography.bodySmall, color = colors.dust)
      }
    }
    if (subgenres.isNotEmpty()) {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel("SUBGENRES")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          GenreChoice("All of it · ${stations.size}", selectedSubgenre == null) { selectedSubgenre = null; selectedHour = null }
          subgenres.forEach { sub -> GenreChoice("${sub.name} · ${sub.stationIds.size}", selectedSubgenre == sub.name) { selectedSubgenre = if (selectedSubgenre == sub.name) null else sub.name; selectedHour = null } }
        }
      }
    }
    if (listed.isNotEmpty()) {
      Column { SectionLabel("LIVE NOW · ${listed.size}", Modifier.padding(bottom = 6.dp)); listed.take(24).forEach { st -> StationRow(station = st, kept = false, active = roomState.station?.uuid == st.uuid, onClick = { onTuneStation(st) }, onPeek = { onTuneStation(st) }) } }
    } else if (genrePage != null) {
      EmptyNote(if (filtered.isEmpty()) "No stations are listed for this sound right now." else "No listed stations match this hour.")
    }
    val others = genrePage?.others.orEmpty()
    if (others.isNotEmpty()) {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel("OTHER SKIES")
        others.forEach { other ->
          Row(Modifier.fillMaxWidth().heightIn(min = 58.dp).background(colors.leather).border(1.dp, colors.rule).clickable { onOpenGenre(other.slug) }.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            GenreSleeveArtwork(genreSleeveKind(other.slug), other.slug, liveCount = minOf(other.count, 24), modifier = Modifier.size(42.dp))
            Text(other.name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall.copy(fontStyle = FontStyle.Italic), color = colors.bone)
            SectionLabel("${other.count} · OPEN →")
          }
        }
      }
    }
  }
}

@Composable
private fun GenreChoice(label: String, selected: Boolean, onClick: () -> Unit) {
  val colors = LocalElsewhereColors.current
  Box(Modifier.heightIn(min = 48.dp).border(1.dp, if (selected) colors.foil else colors.rule).background(if (selected) colors.hide else colors.leather).clickable(onClick = onClick).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
    Text(label, style = MaterialTheme.typography.bodyMedium, color = if (selected) colors.foilText else colors.bone, maxLines = 1, overflow = TextOverflow.Ellipsis)
  }
}
