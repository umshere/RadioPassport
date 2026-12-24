package com.elsewheremusic.app.ui.night.passport

import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.elsewheremusic.app.audio.RadioPlayerController
import com.elsewheremusic.app.audio.RoomState
import com.elsewheremusic.app.ui.ActiveOverlay
import com.elsewheremusic.app.ui.HallUiState
import com.elsewheremusic.app.ui.night.LocalReducedMotion
import com.elsewheremusic.app.ui.night.NightActions
import com.elsewheremusic.app.ui.night.foilText
import com.elsewheremusic.app.ui.night.SectionLabel
import com.elsewheremusic.app.ui.night.SettleEasing
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors
import com.elsewheremusic.app.data.ThemePreference

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
  uiState: HallUiState,
  roomState: RoomState,
  actions: NightActions,
  motionReduced: Boolean,
  onMotionReduced: (Boolean) -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = LocalElsewhereColors.current
  val context = LocalContext.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val version = remember(context) { appVersionName(context) }
  val density = LocalDensity.current
  val containerHeightPx = LocalWindowInfo.current.containerSize.height
  val sheetCap = with(density) { (containerHeightPx * 0.92f).toDp() }.coerceAtLeast(320.dp)
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = colors.leather,
    contentColor = colors.bone,
    scrimColor = colors.onPaper().copy(alpha = 0.62f),
    shape = RoundedCornerShape(0.dp),
    tonalElevation = 0.dp,
    dragHandle = { SettingsGrabber() },
  ) {
    Column(
      Modifier
        .fillMaxWidth()
        .heightIn(max = sheetCap)
        .verticalScroll(rememberScrollState()),
    ) {
      Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 28.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text("Settings", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, color = colors.bone)
          IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Filled.Close, contentDescription = "Close settings", tint = colors.bone)
          }
        }
        SegmentedChoice(
          label = "Theme",
          options = listOf("Night", "Day", "Follow phone"),
          selectedIndex = when (uiState.themePreference) {
            ThemePreference.NIGHT -> 0
            ThemePreference.DAY -> 1
            ThemePreference.FOLLOW_PHONE -> 2
          },
          onSelect = { index -> actions.onSetThemePreference(ThemePreference.entries[index]) },
        )
        SettingsToggle(
          title = "Quiet Keeper",
          checked = uiState.keeperHushed,
          onCheckedChange = { actions.onToggleKeeperHush() },
        )
        SleepChoice(roomState, actions)
        SegmentedChoice(
          label = "Motion",
          hint = "Your phone setting wins",
          options = listOf("Full", "Reduced"),
          selectedIndex = if (motionReduced) 1 else 0,
          onSelect = { index -> onMotionReduced(index == 1) },
        )
        SettingsLink(
          title = "About",
          onClick = {
            onDismiss()
            actions.onOpenOverlay(ActiveOverlay.ABOUT)
          },
        )
        SettingsLink(
          title = "Show me around",
          onClick = {
            onDismiss()
            actions.onStartTour()
          },
        )
        if (!version.isNullOrBlank()) {
          SectionLabel(version, Modifier.padding(top = 8.dp), color = colors.dust)
        }
      }
    }
  }
}

@Composable
private fun SettingsToggle(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
  val colors = LocalElsewhereColors.current
  Row(
    Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(top = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = colors.bone)
    androidx.compose.material3.Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.heightIn(min = 48.dp),
    )
  }
}

@Composable
private fun SettingsGrabber() {
  val colors = LocalElsewhereColors.current
  Box(Modifier.fillMaxWidth().height(28.dp), contentAlignment = Alignment.Center) {
    Box(Modifier.width(40.dp).height(4.dp).background(colors.dust.copy(alpha = 0.5f)))
  }
}

@Composable
private fun SleepChoice(roomState: RoomState, actions: NightActions) {
  val minutes = buildList<Int?> {
    add(null)
    addAll(RadioPlayerController.SLEEP_CHOICES.map { it as Int? })
  }
  val left = roomState.sleepMinutesLeft
  SegmentedChoice(
    label = "Sleep timer",
    hint = left?.let { "$it min left" },
    options = minutes.map { if (it == null) "Off" else "$it min" },
    selectedIndex = minutes.indexOf(roomState.sleepMinutesSelected),
    onSelect = { index ->
      val choice = minutes[index]
      when {
        choice == null && roomState.sleepMinutesSelected != null -> actions.onCancelSleepTimer()
        choice != null && choice != roomState.sleepMinutesSelected -> actions.onStartSleepTimer(choice)
      }
    },
  )
}

@Composable
private fun SegmentedChoice(
  label: String,
  hint: String? = null,
  options: List<String>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
) {
  val colors = LocalElsewhereColors.current
  val reduced = LocalReducedMotion.current
  val fraction = animateFloatAsState(
    targetValue = selectedIndex.coerceAtLeast(0).toFloat(),
    animationSpec = if (reduced || selectedIndex < 0) snap() else tween(350, easing = SettleEasing),
    label = "segment",
  )
  Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
    Row(
      Modifier.fillMaxWidth().padding(bottom = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = label,
        modifier = Modifier.weight(1f),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = colors.bone,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      if (hint != null) Text(
        text = hint,
        modifier = Modifier.widthIn(max = 168.dp).padding(start = 12.dp),
        style = MaterialTheme.typography.bodySmall,
        color = colors.dust,
        textAlign = TextAlign.End,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }
    Box(
      Modifier
        .fillMaxWidth()
        .background(colors.hide),
    ) {
      if (selectedIndex >= 0) {
        Box(Modifier.matchParentSize()) {
          Box(
            Modifier
              .fillMaxHeight()
              .fillMaxWidth(1f / options.size)
              .graphicsLayer { translationX = fraction.value * size.width }
              .background(colors.foilWash),
          )
        }
      }
      Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).selectableGroup()) {
        options.forEachIndexed { index, option ->
          val selected = index == selectedIndex
          Box(
            Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = { onSelect(index) },
              )
              .padding(horizontal = 2.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = option,
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
              color = if (selected) colors.foilText else colors.dust,
              textAlign = TextAlign.Center,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun SettingsLink(title: String, onClick: () -> Unit) {
  val colors = LocalElsewhereColors.current
  Row(
    Modifier
      .fillMaxWidth()
      .heightIn(min = 48.dp)
      .clickable(role = Role.Button, onClick = onClick)
      .padding(vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = colors.foilText)
    Text(
      text = "→",
      modifier = Modifier.padding(start = 8.dp).clearAndSetSemantics {},
      style = MaterialTheme.typography.titleMedium,
      color = colors.foil,
    )
  }
}

@Suppress("DEPRECATION")
private fun appVersionName(context: Context): String? =
  runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull()
