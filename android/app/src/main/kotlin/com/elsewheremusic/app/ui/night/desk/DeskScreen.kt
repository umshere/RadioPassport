package com.elsewheremusic.app.ui.night.desk

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.elsewheremusic.app.audio.RoomState
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.ui.ActiveOverlay
import com.elsewheremusic.app.ui.HallUiState
import com.elsewheremusic.app.ui.night.NightActions
import com.elsewheremusic.app.ui.night.SectionLabel
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors

@Suppress("UNUSED_PARAMETER")
@Composable
fun DeskScreen(
  uiState: HallUiState,
  roomState: RoomState,
  actions: NightActions,
  onClose: () -> Unit,
  onPeek: (Station) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = LocalElsewhereColors.current
  Column(modifier) {
    TextButton(onClick = onClose) { Text("Close", color = colors.bone) }
    SectionLabel("Desk")
    TextButton(onClick = { actions.onOpenOverlay(ActiveOverlay.KEEPER_SHEET) }) {
      Text("The Keeper", color = colors.bone)
    }
  }
}
