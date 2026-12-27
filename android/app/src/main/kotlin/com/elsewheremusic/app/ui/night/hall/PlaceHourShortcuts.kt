package com.elsewheremusic.app.ui.night.hall

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.RectangleShape
import com.elsewheremusic.app.ui.theme.glideBorderBrush
import com.elsewheremusic.app.ui.theme.glideFillBrush
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elsewheremusic.app.data.HourBucket
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.ui.night.LocalNightClock
import com.elsewheremusic.app.ui.night.SectionLabel
import com.elsewheremusic.app.ui.night.hourColor
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors
import java.time.Instant
import java.util.Locale

internal enum class PlaceHour(val label: String, val bucket: HourBucket) {
  BREAKFAST("Breakfast", HourBucket.DAWN),
  LUNCH("Lunch", HourBucket.MIDDAY),
  EVENING("Evening", HourBucket.DUSK),
  LATE_NIGHT("Late night", HourBucket.NIGHT),
}

/** One playable station per named place whose own clock is in the selected Atlas bucket. */
internal fun placeHourStations(
  stations: List<Station>,
  hour: PlaceHour,
  now: Instant,
): List<Station> {
  val seenPlaces = HashSet<String>()
  return stations.asSequence()
    .filter {
      it.playableUrl != null &&
        (it.localityLabel != null || it.country.isNotBlank()) &&
        it.localHourAndClock(now)?.first == hour.bucket
    }
    .filter { station ->
      val place = "${station.primaryCity.trim().lowercase(Locale.ROOT)}|${station.country.trim().lowercase(Locale.ROOT)}"
      seenPlaces.add(place)
    }
    .toList()
}

@Composable
internal fun PlaceHourShortcuts(
  stations: List<Station>,
  selected: PlaceHour,
  onSelect: (PlaceHour) -> Unit,
  onTune: (Station) -> Unit,
  now: Instant = LocalNightClock.current ?: Instant.now(),
) {
  val colors = LocalElsewhereColors.current
  Column(Modifier.fillMaxWidth().padding(top = 14.dp)) {
    Row(
      Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      SectionLabel("Somewhere it is ${selected.label.lowercase(Locale.ROOT)}", Modifier.weight(1f))
    }
    LazyRow(
      modifier = Modifier.fillMaxWidth().selectableGroup(),
      contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 2.dp),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      items(PlaceHour.entries, key = PlaceHour::name) { hour ->
        val isSelected = hour == selected
        Text(
          text = hour.label,
          style = MaterialTheme.typography.bodyMedium,
          color = if (isSelected) colors.bone else colors.dust,
          modifier = Modifier
            .heightIn(min = 48.dp)
            .then(
              if (isSelected) {
                Modifier.background(colors.glideFillBrush()).border(1.dp, colors.glideBorderBrush(), RectangleShape)
              } else {
                Modifier
              },
            )
            .selectable(selected = isSelected, role = Role.RadioButton) { onSelect(hour) }
            .semantics { this.selected = isSelected }
            .padding(horizontal = 12.dp, vertical = 14.dp),
        )
      }
    }

    val matches = placeHourStations(stations, selected, now)
    if (matches.isEmpty()) {
      Text(
        "No places in this hour just now",
        style = MaterialTheme.typography.bodySmall,
        color = colors.dust,
        modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 8.dp),
      )
    } else {
      LazyRow(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
      ) {
        items(matches, key = Station::uuid) { station ->
          val label = "${selected.label} in ${station.primaryCity}"
          Column(
            modifier = Modifier.width(144.dp).heightIn(min = 52.dp)
              .clickable(role = Role.Button, onClickLabel = "Tune to $label") { onTune(station) }
              .semantics { contentDescription = "Tune to $label, ${station.country}" }
              .padding(vertical = 6.dp),
            verticalArrangement = Arrangement.Center,
          ) {
            Text(
              station.primaryCity,
              style = MaterialTheme.typography.titleSmall,
              color = colors.hourColor(selected.bucket),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              station.country.ifBlank { station.name },
              style = MaterialTheme.typography.bodySmall,
              fontSize = 12.sp,
              color = colors.dust,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}
