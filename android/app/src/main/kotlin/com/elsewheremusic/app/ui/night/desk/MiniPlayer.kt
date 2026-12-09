package com.elsewheremusic.app.ui.night.desk

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.elsewheremusic.app.audio.RoomState
import com.elsewheremusic.app.ui.HallUiState
import com.elsewheremusic.app.ui.night.NightActions
import com.elsewheremusic.app.ui.night.StationPlate
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors

@Suppress("UNUSED_PARAMETER")
@Composable
fun MiniPlayer(
  uiState: HallUiState,
  roomState: RoomState,
  actions: NightActions,
  onOpen: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val station = roomState.station ?: return
  val colors = LocalElsewhereColors.current
  Row(
    modifier.background(colors.hide).border(1.dp, colors.foilLine).heightIn(min = 64.dp)
      .clickable(role = Role.Button, onClickLabel = "Open Desk", onClick = onOpen)
      .padding(8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    StationPlate(station)
    Text(station.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
  }
}
