package com.elsewheremusic.app.ui.night.atlas

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.elsewheremusic.app.data.ARTIST_CHIPS
import com.elsewheremusic.app.data.ArtistChipSeed
import com.elsewheremusic.app.ui.night.LocalMorphOriginReporter
import com.elsewheremusic.app.ui.night.MorphOrigin
import com.elsewheremusic.app.ui.night.foilText
import com.elsewheremusic.app.ui.night.normalizedMorphPivot
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors

private const val PortraitHost = "https://elsewheremusic.com"
private val portraitTone = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.88f) })

@Composable
internal fun ArtistsPane(
  playingId: String?,
  onOpenArtist: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val artists = ARTIST_CHIPS
  if (artists.isEmpty()) {
    AtlasMessage(message = "No artist streams in the catalog.", modifier = modifier)
    return
  }
  LazyVerticalGrid(
    columns = GridCells.Adaptive(minSize = 104.dp),
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 28.dp),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    items(
      items = artists,
      key = { it.id },
      contentType = { "artist" },
    ) { artist ->
      ArtistTile(
        artist = artist,
        playing = playingId != null && playingId == artist.station.uuid,
        onOpen = { onOpenArtist(artist.id) },
      )
    }

  }
}

@Composable
private fun ArtistTile(artist: ArtistChipSeed, playing: Boolean, onOpen: () -> Unit) {
  val colors = LocalElsewhereColors.current
  val initials = remember(artist.label) { artistInitials(artist.label) }
  val interaction = remember { MutableInteractionSource() }
  val scale = rememberPressScale(interaction)
  val reportMorphOrigin = LocalMorphOriginReporter.current
  val originHolder = remember { object { var origin = MorphOrigin() } }
  val description = buildString {
    append("Open ")
    append(artist.label)
    if (artist.station.name.isNotBlank()) {
      append(", ")
      append(artist.station.name)
    }
    if (playing) append(", on the air now")
  }
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .onGloballyPositioned { coords ->
        val rootSize = coords.findRootCoordinates().size
        val bounds = coords.boundsInRoot()
        originHolder.origin = normalizedMorphPivot(
          bounds.center.x,
          bounds.center.y,
          rootSize.width.toFloat(),
          rootSize.height.toFloat(),
        )
      }
      .pressScale(scale)
      .clickable(
        interactionSource = interaction,
        indication = null,
        role = Role.Button,
        onClick = {
          reportMorphOrigin?.invoke(originHolder.origin)
          onOpen()
        },
      )
      .clearAndSetSemantics {
        role = Role.Button
        contentDescription = description
        onClick {
          reportMorphOrigin?.invoke(originHolder.origin)
          onOpen()
          true
        }
      },
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .aspectRatio(1f)
        .border(
          width = if (playing) 2.dp else 1.dp,
          color = if (playing) colors.foil else colors.foilLine,
          shape = AtlasCorner,
        )
        .clip(AtlasCorner)
        .background(colors.hide),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = initials,
        color = colors.foil,
        style = MaterialTheme.typography.displaySmall.copy(
          fontSize = if (initials.length > 1) 28.sp else 40.sp,
          lineHeight = 40.sp,
        ),
      )
      if (artist.photoPath.isNotBlank()) {
        AsyncImage(
          model = PortraitHost + artist.photoPath,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          colorFilter = portraitTone,
          modifier = Modifier.fillMaxSize(),
        )
      }
    }
    Text(
      text = artist.label,
      color = if (playing) colors.foilText else colors.bone,
      style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold),
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
    )
    if (artist.station.name.isNotBlank()) {
      Text(
        text = artist.station.name,
        color = colors.dust,
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
