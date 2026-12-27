package com.elsewheremusic.app.ui.night.pages

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import com.elsewheremusic.app.data.LocalSoundTile
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.ui.LocalSoundDetailState
import com.elsewheremusic.app.ui.night.StationRow
import com.elsewheremusic.app.ui.night.foilText
import com.elsewheremusic.app.ui.night.hall.HomeLocalSounds
import com.elsewheremusic.app.ui.night.hall.LocalSoundArtwork
import com.elsewheremusic.app.ui.night.rememberCollapsingHeaderState
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors

@Composable
internal fun LocalSoundDetailOverlay(
  detail: LocalSoundDetailState,
  keptIds: Set<String>,
  activeId: String?,
  onClose: () -> Unit,
  onTune: (Station) -> Unit,
  onPeek: (Station) -> Unit,
  onOpenSound: (LocalSoundTile) -> Unit,
) {
  val sound = detail.sound
  val stations = detail.stations
  BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    val collapse = rememberCollapsingHeaderState(
      expandedHeight = paneHeroHeight(maxWidth, maxHeight),
      collapsedHeight = 56.dp,
    )
    Column(Modifier.widthIn(max = 760.dp).fillMaxSize().nestedScroll(collapse.connection)) {
      CollapsingPageHero(
        title = sound.label,
        eyebrow = sound.country.takeIf(String::isNotBlank),
        onClose = onClose,
        state = collapse,
        media = { LocalSoundArtwork(sound.id, Modifier.fillMaxSize()) },
      )
      LazyColumn(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        contentPadding = PaddingValues(bottom = 28.dp),
      ) {
        if (detail.others.isNotEmpty()) {
          item(key = "other-sounds", contentType = "sleeve-shelf") {
            OtherLocalSounds(detail.others, onOpenSound)
          }
        }
        when {
          detail.failed -> item(key = "status", contentType = "message") {
            EmptyNote("Could not load these stations.")
            SoundTextButton("Try again") { onOpenSound(sound) }
          }
          stations == null -> item(key = "status", contentType = "message") {
            EmptyNote("Loading stations…")
          }
          stations.isEmpty() -> item(key = "status", contentType = "message") {
            EmptyNote("No stations are listed for this sound.")
          }
          else -> items(stations, key = { "station-${it.uuid}" }, contentType = { "station" }) { station ->
            StationRow(
              station = station,
              kept = station.uuid in keptIds,
              active = station.uuid == activeId,
              onClick = { onTune(station) },
              onPeek = { onPeek(station) },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun OtherLocalSounds(sounds: List<LocalSoundTile>, onOpenSound: (LocalSoundTile) -> Unit) {
  var expanded by rememberSaveable { mutableStateOf(false) }
  if (expanded) {
    HomeLocalSounds(
      sounds = sounds,
      onOpenSound = onOpenSound,
      title = "Other local sounds",
      headerAction = { SoundTextButton("Hide") { expanded = false } },
    )
  } else {
    SoundTextButton("Other local sounds") { expanded = true }
  }
}

@Composable
private fun SoundTextButton(label: String, onClick: () -> Unit) {
  TextButton(onClick = onClick, modifier = Modifier.heightIn(min = 48.dp)) {
    Text(label, color = LocalElsewhereColors.current.foilText)
  }
}
