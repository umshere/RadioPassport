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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import coil.compose.SubcomposeAsyncImage
import com.elsewheremusic.app.audio.RoomState
import com.elsewheremusic.app.audio.SignalState
import com.elsewheremusic.app.data.ARTIST_CHIPS
import com.elsewheremusic.app.data.ArtistPageResponse
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.data.artistGroupLabel
import com.elsewheremusic.app.data.tagGenreSlug
import com.elsewheremusic.app.ui.night.CountryFlag
import com.elsewheremusic.app.ui.night.SectionLabel
import com.elsewheremusic.app.ui.night.StationPlate
import com.elsewheremusic.app.ui.night.LocalNightClock
import com.elsewheremusic.app.ui.night.foilText
import com.elsewheremusic.app.ui.night.paperMuted
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors
import java.time.Instant

private const val BASE_URL = "https://elsewheremusic.com"

@Composable
fun ArtistPage(
  artistId: String,
  artistPage: ArtistPageResponse?,
  isLoading: Boolean,
  errorMessage: String?,
  roomState: RoomState,
  keptIds: Set<String>,
  onClose: () -> Unit,
  onTuneStation: (Station) -> Unit,
  onTogglePlayPause: () -> Unit,
  onToggleKeep: (Station) -> Unit,
  onOpenGenre: (String) -> Unit,
  onSelectArtist: (String) -> Unit,
) {
  val colors = LocalElsewhereColors.current
  val seed = remember(artistId) { ARTIST_CHIPS.firstOrNull { it.id == artistId } }
  val label = artistPage?.route?.label?.takeIf(String::isNotBlank) ?: seed?.label ?: artistId
  val groupName = artistGroupLabel(artistPage?.route?.group?.takeIf(String::isNotBlank) ?: seed?.group.orEmpty())
  val station = artistPage?.route?.stops?.firstOrNull()?.station?.takeIf { it.uuid.isNotBlank() } ?: seed?.station
  val isOurs = station != null && roomState.station?.uuid == station.uuid
  val playing = isOurs && roomState.signal in setOf(SignalState.LIVE, SignalState.BUFFERING)
  val kept = station != null && station.uuid in keptIds
  val photo = (artistPage?.photo?.large ?: artistPage?.photo?.small ?: seed?.photoPath)?.let {
    if (it.startsWith("http")) it else "$BASE_URL$it"
  }
  Column(
    Modifier.fillMaxSize().background(colors.ink).verticalScroll(rememberScrollState())
      .padding(horizontal = 16.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(18.dp),
  ) {
    PageHeader("ARTIST ROUTE", "BACK", onClose)
    Row(Modifier.fillMaxWidth().background(colors.leather).border(1.dp, colors.foilLine).padding(14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
      Box(Modifier.size(112.dp).clip(RoundedCornerShape(2.dp)).background(colors.hide).border(1.dp, colors.foilLine), contentAlignment = Alignment.Center) {
        if (photo != null) SubcomposeAsyncImage(model = photo, contentDescription = "Photo of $label", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(), error = { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { ArtistInitial(label) } }) else ArtistInitial(label)
      }
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (groupName.isNotBlank()) SectionLabel("MADE FOR ONE ARTIST · $groupName", color = colors.foilText)
        Text(label, style = MaterialTheme.typography.headlineMedium.copy(fontStyle = FontStyle.Italic), color = colors.bone)
        if (station != null) {
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            CountryFlag(station.countryCode)
            Text(station.placeLabel, style = MaterialTheme.typography.bodySmall, color = colors.dust, maxLines = 2, overflow = TextOverflow.Ellipsis)
          }
        } else SectionLabel("ROUTE UNAVAILABLE", color = colors.dust)
      }
    }
    if (station != null) {
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.weight(1f).heightIn(min = 52.dp).background(colors.lacquer).clickable { if (isOurs) onTogglePlayPause() else onTuneStation(station) }, contentAlignment = Alignment.Center) {
          Text(if (playing) "PAUSE THIS STATION" else "TUNE TO THIS STATION", style = MaterialTheme.typography.labelLarge, color = colors.onLacquer)
        }
        Box(Modifier.heightIn(min = 52.dp).border(1.dp, if (kept) colors.foil else colors.foilLine).background(if (kept) colors.foilWash else colors.leather).clickable { onToggleKeep(station) }.padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Bookmark, null, Modifier.size(16.dp), tint = if (kept) colors.foilText else colors.dust)
            Text(if (kept) "KEPT" else "KEEP", style = MaterialTheme.typography.labelLarge, color = if (kept) colors.foilText else colors.bone)
          }
        }
      }
      if (isOurs && !roomState.nowPlayingTitle.isNullOrBlank()) {
        Column(Modifier.fillMaxWidth().background(colors.hide).padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          SectionLabel("ON AIR NOW", color = colors.ether)
          Text(roomState.nowPlayingTitle!!, style = MaterialTheme.typography.bodyMedium, color = colors.bone)
        }
      }
    }
    val tags = station?.resolvedTags?.filterNot { it.equals("exclusive", true) }?.take(6).orEmpty()
    if (tags.isNotEmpty()) {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel("HOW THE STATION DESCRIBES ITSELF")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          tags.forEach { tag -> val slug = tagGenreSlug(tag); Box(Modifier.border(1.dp, if (slug != null) colors.foilLine else colors.rule).then(if (slug != null) Modifier.clickable { onOpenGenre(slug) } else Modifier).padding(horizontal = 12.dp, vertical = 10.dp)) { Text(if (slug != null) "$tag ↗" else tag, style = MaterialTheme.typography.bodySmall, color = if (slug != null) colors.foilText else colors.dust) } }
        }
      }
    }
    Column(Modifier.fillMaxWidth().background(colors.passportPaper).border(1.dp, colors.passportPaperEdge).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      SectionLabel("THE KEEPER’S NOTEBOOK · NOT THE STATION’S WORD", color = colors.paperMuted)
      Text("A whole station given to $label. Anything else comes from my notebook.", style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic), color = colors.passportInk1)
      when {
        isLoading && artistPage == null -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) { CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = colors.passportInk1); Text("Opening the notebook…", style = MaterialTheme.typography.bodyMedium, color = colors.passportInk1) }
        !artistPage?.notebook?.cards.isNullOrEmpty() -> artistPage!!.notebook!!.cards.forEach { Text(it, style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic), color = colors.passportInk0) }
        !errorMessage.isNullOrBlank() -> Text(errorMessage, style = MaterialTheme.typography.bodyMedium, color = colors.passportInk2)
        artistPage != null -> Text("No notebook notes are available for this artist yet.", style = MaterialTheme.typography.bodyMedium, color = colors.passportInk2)
      }
      artistPage?.photo?.let { p -> if (!p.author.isNullOrBlank() && !p.license.isNullOrBlank()) Text("Photo: ${p.author} · ${p.license} · Notebook words from Wikipedia, CC BY-SA 4.0", style = MaterialTheme.typography.labelMedium, color = colors.passportInk2) }
    }
    val related = artistPage?.sound.orEmpty()
    if (related.isNotEmpty()) {
      Column { SectionLabel("${(groupName.ifBlank { label }).uppercase()} LIVE RIGHT NOW · ${related.size} STATIONS", Modifier.padding(bottom = 8.dp)); related.take(12).forEach { st ->
        val active = roomState.station?.uuid == st.uuid
        Row(Modifier.fillMaxWidth().background(if (active) colors.hide else colors.ink).border(1.dp, colors.rule), verticalAlignment = Alignment.CenterVertically) {
          Row(Modifier.weight(1f).heightIn(min = 72.dp).clickable { if (active) onTogglePlayPause() else onTuneStation(st) }.padding(start = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            StationPlate(st, 48.dp)
            Column(Modifier.weight(1f)) {
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) { CountryFlag(st.countryCode); Text(st.primaryCity, style = MaterialTheme.typography.titleSmall, color = colors.bone, maxLines = 1, overflow = TextOverflow.Ellipsis) }
              Text(st.name, style = MaterialTheme.typography.bodySmall, color = colors.dust, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            SectionLabel(if (active && playing) "PAUSE" else "TUNE", color = if (active) colors.foilText else colors.dust)
          }
          IconButton(onClick = { onToggleKeep(st) }, modifier = Modifier.size(48.dp)) { Icon(Icons.Filled.Bookmark, if (st.uuid in keptIds) "Remove ${st.name} from kept stations" else "Keep ${st.name}", tint = if (st.uuid in keptIds) colors.foil else colors.dust) }
        }
      } }
    } else if (artistPage != null) EmptyNote("No related stations are listed right now.")
    artistPage?.others?.takeIf { it.isNotEmpty() }?.let { others ->
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel("SAME SOUND, OTHER FACES")
        others.forEach { other -> Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).background(colors.leather).border(1.dp, colors.rule).clickable { onSelectArtist(other.id) }.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) { Text(other.label, style = MaterialTheme.typography.titleSmall.copy(fontStyle = FontStyle.Italic), color = colors.bone); SectionLabel("OPEN →") } }
      }
    }
  }
}

@Composable
private fun ArtistInitial(label: String) { val colors = LocalElsewhereColors.current; Text(label.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "·", style = MaterialTheme.typography.displaySmall.copy(fontStyle = FontStyle.Italic), color = colors.foilText) }

@Composable
internal fun PageHeader(title: String, backLabel: String, onClose: () -> Unit) {
  val colors = LocalElsewhereColors.current
  Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      Box(Modifier.heightIn(min = 48.dp).border(1.dp, colors.foilLine).clickable(onClick = onClose).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) { Text("← $backLabel", style = MaterialTheme.typography.labelLarge, color = colors.foilText) }
      SectionLabel(title, color = colors.dust)
    }
    IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) { Icon(Icons.Filled.Close, "Close page", tint = colors.bone) }
  }
}

@Composable
internal fun EmptyNote(text: String) { val colors = LocalElsewhereColors.current; Box(Modifier.fillMaxWidth().background(colors.leather).border(1.dp, colors.rule).padding(14.dp)) { Text(text, style = MaterialTheme.typography.bodyMedium, color = colors.dust) } }
