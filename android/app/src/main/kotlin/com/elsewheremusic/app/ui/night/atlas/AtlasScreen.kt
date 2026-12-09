package com.elsewheremusic.app.ui.night.atlas

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elsewheremusic.app.audio.RoomState
import com.elsewheremusic.app.ui.HallUiState
import com.elsewheremusic.app.ui.night.LocalReducedMotion
import com.elsewheremusic.app.ui.night.NightActions
import com.elsewheremusic.app.ui.night.NightPageStack
import com.elsewheremusic.app.ui.night.NightTravel
import com.elsewheremusic.app.ui.night.NightTravelContent
import com.elsewheremusic.app.ui.night.PredictiveNightBack
import com.elsewheremusic.app.ui.night.TravelMove
import com.elsewheremusic.app.ui.night.TravelStyle
import com.elsewheremusic.app.ui.night.nightSwipe
import com.elsewheremusic.app.ui.night.nightSwipeEdges
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors

private val AtlasTabs = listOf("Places", "Sounds", "Artists")

@Composable
internal fun AtlasScreen(
  uiState: HallUiState,
  roomState: RoomState,
  actions: NightActions,
  panes: NightPageStack<Int>,
  active: Boolean,
  onSelectPane: (Int) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val reduced = LocalReducedMotion.current
  val selected = panes.top ?: 0
  val previous = panes.previous
  val travel = remember { NightTravel(selected) }
  val edges = nightSwipeEdges()
  val paneState = rememberSaveableStateHolder()
  var previousDepth by remember { mutableIntStateOf(panes.entries.size) }

  PredictiveNightBack(active && previous != null, reduced, travel, previous ?: selected, onBack)
  Column(modifier.fillMaxSize()) {
    AtlasHeader()
    AtlasTabRow(selected, travel, onSelectPane)
    NightTravelContent(
      travel = travel,
      destination = selected,
      reduced = reduced,
      moveTo = { next ->
        val popping = panes.entries.size < previousDepth
        previousDepth = panes.entries.size
        if (popping) TravelMove(next, 1, TravelStyle.POP)
        else TravelMove(next, if (next > travel.current) -1 else 1, TravelStyle.PAGER)
      },
      modifier = Modifier.weight(1f).fillMaxWidth().nightSwipe(
        travel = travel,
        enabled = active,
        reduced = reduced,
        destination = { x, width, direction ->
          when {
            edges.left(x) && direction > 0 && previous != null -> TravelMove(previous, 1, TravelStyle.POP)
            edges.left(x) || edges.right(x, width) -> null
            else -> (selected - direction).takeIf { it in AtlasTabs.indices }
              ?.let { TravelMove(it, direction, TravelStyle.PAGER) }
          }
        },
        onCommit = { move ->
          if (move.style == TravelStyle.POP) onBack() else onSelectPane(move.destination)
        },
      ),
    ) { page ->
      paneState.SaveableStateProvider(page) {
        when (page) {
          0 -> PlacesPane(
            countries = uiState.countries,
            isLoading = uiState.isLoading,
            errorMessage = uiState.errorMessage,
            onSelectCountry = { actions.onSelectCountry(it) },
            onRetry = actions.onRefresh,
            modifier = Modifier.fillMaxSize(),
          )
          1 -> SoundsPane(
            genres = uiState.genres,
            isLoading = uiState.isLoading,
            errorMessage = uiState.errorMessage,
            onOpenGenre = actions.onOpenGenre,
            onRetry = actions.onRefresh,
            modifier = Modifier.fillMaxSize(),
          )
          else -> ArtistsPane(
            playingId = roomState.station?.uuid,
            onOpenArtist = actions.onOpenArtist,
            modifier = Modifier.fillMaxSize(),
          )
        }
      }
    }
  }
}

@Composable
private fun AtlasHeader() {
  val colors = LocalElsewhereColors.current
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(start = 16.dp, end = 16.dp, top = 2.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.Bottom,
  ) {
    Text(
      text = "Atlas",
      color = colors.bone,
      style = MaterialTheme.typography.displaySmall.copy(fontSize = 34.sp, lineHeight = 42.sp),
      modifier = Modifier.semantics { heading() },
    )
    Text(
      text = "PLACES · SOUNDS · ARTISTS",
      color = colors.dust,
      style = MaterialTheme.typography.labelSmall.copy(
        fontFamily = com.elsewheremusic.app.ui.theme.AzeretMonoFamily,
        fontSize = 11.sp,
        letterSpacing = 2.sp,
      ),
      modifier = Modifier.padding(bottom = 8.dp).semantics { hideFromAccessibility() },
    )
  }
}

@Composable
private fun AtlasTabRow(selectedPage: Int, travel: NightTravel<Int>, onSelect: (Int) -> Unit) {
  val colors = LocalElsewhereColors.current
  Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
    Row(
      Modifier
        .fillMaxWidth()
        .heightIn(min = 48.dp)
        .selectableGroup(),
    ) {
      AtlasTabs.forEachIndexed { index, label ->
        val selected = selectedPage == index
        Box(
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .selectable(
              selected = selected,
              onClick = { onSelect(index) },
              role = Role.Tab,
            ),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = label,
            color = if (selected) colors.bone else colors.dust,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            maxLines = 1,
          )
        }
      }
    }
    Box(
      Modifier
        .align(Alignment.BottomStart)
        .fillMaxWidth()
        .height(1.dp)
        .background(colors.rule),
    )
    TabIndicator(travel, Modifier.align(Alignment.BottomStart))
  }
}

@Composable
private fun TabIndicator(travel: NightTravel<Int>, modifier: Modifier = Modifier) {
  Box(
    modifier
      .fillMaxWidth(1f / AtlasTabs.size)
      .height(2.dp)
      .graphicsLayer {
        val frame = travel.frame
        val fraction = if (frame == null) travel.current.toFloat() else {
          frame.from + (frame.move.destination - frame.from) * travel.progress
        }
        translationX = fraction * size.width
      }
      .background(LocalElsewhereColors.current.foil),
  )
}
