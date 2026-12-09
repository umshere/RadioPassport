package com.elsewheremusic.app.ui.night.passport

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.elsewheremusic.app.audio.RoomState
import com.elsewheremusic.app.ui.ActiveOverlay
import com.elsewheremusic.app.ui.HallUiState
import com.elsewheremusic.app.ui.night.NightActions
import com.elsewheremusic.app.ui.night.SectionLabel
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors

@Suppress("UNUSED_PARAMETER")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
  uiState: HallUiState,
  roomState: RoomState,
  actions: NightActions,
  onDismiss: () -> Unit,
) {
  val colors = LocalElsewhereColors.current
  ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.leather, contentColor = colors.bone) {
    SectionLabel("Settings", Modifier.padding(horizontal = 16.dp))
    TextButton(onClick = {
      onDismiss()
      actions.onOpenOverlay(ActiveOverlay.ABOUT)
    }) { Text("About", color = colors.bone) }
    TextButton(onClick = onDismiss) { Text("Close", color = colors.bone) }
  }
}
