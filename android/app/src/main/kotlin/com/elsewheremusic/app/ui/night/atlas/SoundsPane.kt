package com.elsewheremusic.app.ui.night.atlas

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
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
import com.elsewheremusic.app.data.GenreTile
import com.elsewheremusic.app.data.genreSleeveKind
import com.elsewheremusic.app.ui.night.LocalMorphOriginReporter
import com.elsewheremusic.app.ui.night.MorphOrigin
import com.elsewheremusic.app.ui.night.normalizedMorphPivot
import com.elsewheremusic.app.ui.screens.GenreSleeveArtwork
import com.elsewheremusic.app.ui.theme.AzeretMonoFamily
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors

@Composable
internal fun SoundsPane(
  genres: List<GenreTile>,
  isLoading: Boolean,
  errorMessage: String?,
  onOpenGenre: (String) -> Unit,
  onRetry: () -> Unit,
  modifier: Modifier = Modifier,
) {
  when {
    genres.isEmpty() && isLoading -> {
      RegisterSkeleton(rows = 6, plate = true, modifier = modifier.fillMaxSize())
    }
    genres.isEmpty() -> {
      AtlasMessage(
        message = errorMessage ?: "No listening files in the register yet.",
        actionLabel = if (errorMessage != null) "Try again" else null,
        onAction = if (errorMessage != null) onRetry else null,
        modifier = modifier,
      )
    }
    else -> {
      LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 156.dp),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 28.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        if (!errorMessage.isNullOrBlank()) {
          item(key = "error", span = { GridItemSpan(maxLineSpan) }, contentType = "message") {
            AtlasMessage(message = errorMessage, actionLabel = "Try again", onAction = onRetry)
          }
        }
        items(
          items = genres,
          key = { genre -> genre.slug.ifBlank { genre.name } },
          contentType = { "genre" },
        ) { genre ->
          ListeningFile(genre = genre, onOpen = { if (genre.slug.isNotBlank()) onOpenGenre(genre.slug) })
        }
      }
    }
  }
}

@Composable
private fun ListeningFile(genre: GenreTile, onOpen: () -> Unit) {
  val colors = LocalElsewhereColors.current
  val count = stationCountLabel(genre.count)
  val interaction = remember { MutableInteractionSource() }
  val scale = rememberPressScale(interaction)
  val reportMorphOrigin = LocalMorphOriginReporter.current
  val originHolder = remember { object { var origin = MorphOrigin() } }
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
        contentDescription = "${genre.name}, $count"
        onClick {
          reportMorphOrigin?.invoke(originHolder.origin)
          onOpen()
          true
        }
      },
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    GenreSleeveArtwork(
      kind = genreSleeveKind(genre.slug),
      slug = genre.slug,
      liveCount = genre.count,
      modifier = Modifier.fillMaxWidth().aspectRatio(1f),
    )
    Text(
      text = genre.name,
      color = colors.bone,
      style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
    )
    Text(
      text = count,
      color = colors.dust,
      style = MaterialTheme.typography.bodySmall.copy(
        fontFamily = AzeretMonoFamily,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.sp,
      ),
      maxLines = 1,
    )
  }
}
