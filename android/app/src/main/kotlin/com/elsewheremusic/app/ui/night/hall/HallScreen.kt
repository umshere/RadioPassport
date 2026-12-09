package com.elsewheremusic.app.ui.night.hall

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.elsewheremusic.app.audio.RoomState
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.ui.HallUiState
import com.elsewheremusic.app.ui.night.NightActions
import com.elsewheremusic.app.ui.night.SectionLabel

@Suppress("UNUSED_PARAMETER")
@Composable
fun HallScreen(
  uiState: HallUiState,
  roomState: RoomState,
  actions: NightActions,
  onPeek: (Station) -> Unit,
  modifier: Modifier = Modifier,
) {
  SectionLabel("Hall", modifier)
}
