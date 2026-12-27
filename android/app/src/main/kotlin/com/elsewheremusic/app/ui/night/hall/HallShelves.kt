package com.elsewheremusic.app.ui.night.hall

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.elsewheremusic.app.data.ARTIST_CHIPS
import com.elsewheremusic.app.data.GenreTile
import com.elsewheremusic.app.data.LocalSoundTile
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.data.genreSleeveKind
import com.elsewheremusic.app.ui.art.localSoundDrawableRes
import com.elsewheremusic.app.ui.night.LocalReducedMotion
import com.elsewheremusic.app.ui.night.SectionLabel
import com.elsewheremusic.app.ui.night.foilText
import com.elsewheremusic.app.ui.screens.GenreSleeveArtwork
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors
import kotlinx.coroutines.launch

/** Keeps saved order while dropping duplicate or untunable entries from the Hall shelf. */
internal fun keptShelfStations(stations: List<Station>): List<Station> =
  stations.asSequence()
    .filter { it.playableUrl != null }
    .distinctBy(Station::uuid)
    .toList()

@Composable
internal fun HallGenres(genres: List<GenreTile>, onOpenGenre: (String) -> Unit) {
  Shelf("By sound", genres.distinctBy(GenreTile::slug), GenreTile::slug) { genre ->
    val colors = LocalElsewhereColors.current
    Column(
      Modifier.width(132.dp).clickable(role = Role.Button) { onOpenGenre(genre.slug) },
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      GenreSleeve(genre)
      Text(genre.name, style = MaterialTheme.typography.titleSmall, color = colors.bone)
      SectionLabel("${genre.count} stations", color = colors.dust)
    }
  }
}

@Composable
internal fun HallArtists(activeId: String?, onOpenArtist: (String) -> Unit) {
  Shelf("Made for one artist", ARTIST_CHIPS, { it.id }) { artist ->
    val colors = LocalElsewhereColors.current
    val current = activeId == artist.station.uuid
    val shape = RoundedCornerShape(2.dp)
    val initials = remember(artist.label) {
      artist.label.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }
    }
    Column(
      Modifier.width(112.dp).clickable(role = Role.Button) { onOpenArtist(artist.id) },
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Box(Modifier.size(112.dp).clip(shape).background(colors.hide), contentAlignment = Alignment.Center) {
        Text(initials, style = MaterialTheme.typography.displaySmall, fontSize = 40.sp, color = colors.foilText)
        if (artist.photoPath.isNotBlank()) {
          AsyncImage(
            model = "https://elsewheremusic.com${artist.photoPath}",
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        }
        Box(Modifier.matchParentSize().border(if (current) 2.dp else 1.dp, if (current) colors.foil else colors.foilLine, shape))
      }
      Text(artist.label, style = MaterialTheme.typography.titleSmall, color = colors.bone,
        maxLines = 2, overflow = TextOverflow.Ellipsis)
      Text(artist.station.name, style = MaterialTheme.typography.bodySmall, color = colors.dust,
        maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
  }
}

@Composable
internal fun HomeLocalSounds(
  sounds: List<LocalSoundTile>,
  onOpenSound: (LocalSoundTile) -> Unit,
  title: String = "Local sounds",
  headerAction: (@Composable () -> Unit)? = null,
) {
  if (sounds.isEmpty()) return
  Shelf(title, sounds, LocalSoundTile::id, headerAction) { sound ->
    val colors = LocalElsewhereColors.current
    Column(
      Modifier.width(132.dp).clickable(role = Role.Button) { onOpenSound(sound) },
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      LocalSoundArtwork(sound.id, Modifier.size(132.dp).clip(RoundedCornerShape(2.dp)))
      Text(sound.label, style = MaterialTheme.typography.titleSmall, color = colors.bone,
        maxLines = 2, overflow = TextOverflow.Ellipsis)
      if (sound.country.isNotBlank()) {
        SectionLabel(sound.country, color = colors.dust)
      }
    }
  }
}

@Composable
internal fun LocalSoundArtwork(id: String, modifier: Modifier = Modifier) {
  AsyncImage(
    model = localSoundDrawableRes(id),
    contentDescription = null,
    contentScale = ContentScale.Crop,
    modifier = modifier,
  )
}

@Composable
private fun <T> Shelf(
  title: String,
  entries: List<T>,
  key: (T) -> String,
  headerAction: (@Composable () -> Unit)? = null,
  tile: @Composable (T) -> Unit,
) {
  val list = rememberLazyListState()
  val scope = rememberCoroutineScope()
  val reducedMotion = LocalReducedMotion.current
  fun scroll(direction: Int) {
    val target = (list.firstVisibleItemIndex + direction).coerceIn(0, entries.lastIndex)
    scope.launch {
      if (reducedMotion) list.scrollToItem(target) else list.animateScrollToItem(target)
    }
  }
  Column(Modifier.fillMaxWidth().padding(top = 20.dp)) {
    Row(Modifier.fillMaxWidth().padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
      Text(title, Modifier.weight(1f).padding(start = 16.dp),
        style = MaterialTheme.typography.headlineSmall, color = LocalElsewhereColors.current.bone)
      headerAction?.invoke()
      if (entries.size > 1) {
        HallArrow("Previous in $title", forward = false, enabled = list.canScrollBackward) { scroll(-1) }
        HallArrow("Next in $title", forward = true, enabled = list.canScrollForward) { scroll(1) }
      }
    }
    LazyRow(
      state = list,
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      items(entries, key = key) { tile(it) }
    }
  }
}

@Composable
internal fun HallArrow(label: String, forward: Boolean, enabled: Boolean, onClick: () -> Unit) {
  val colors = LocalElsewhereColors.current
  val tint = if (enabled) colors.bone else colors.dust.copy(alpha = 0.45f)
  IconButton(
    onClick = onClick,
    enabled = enabled,
    modifier = Modifier.size(48.dp).semantics { contentDescription = label },
  ) {
    Canvas(Modifier.size(20.dp)) {
      val sign = if (forward) 1f else -1f
      val tip = Offset(center.x + size.width * 0.16f * sign, center.y)
      val reach = size.width * 0.24f
      val startX = tip.x - reach * sign
      drawLine(tint, Offset(startX, center.y - reach), tip, 1.5.dp.toPx(), cap = StrokeCap.Round)
      drawLine(tint, tip, Offset(startX, center.y + reach), 1.5.dp.toPx(), cap = StrokeCap.Round)
    }
  }
}

@Composable
private fun GenreSleeve(genre: GenreTile) {
  GenreSleeveArtwork(
    kind = genreSleeveKind(genre.slug),
    slug = genre.slug,
    liveCount = genre.count,
    modifier = Modifier.size(132.dp).clip(RoundedCornerShape(2.dp)),
  )
}
