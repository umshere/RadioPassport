package com.elsewheremusic.app.ui.night.passport

import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elsewheremusic.app.audio.RadioPlayerController
import com.elsewheremusic.app.audio.RoomState
import com.elsewheremusic.app.ui.ActiveOverlay
import com.elsewheremusic.app.ui.HallUiState
import com.elsewheremusic.app.ui.night.LocalReducedMotion
import com.elsewheremusic.app.ui.night.NightActions
import com.elsewheremusic.app.ui.night.SectionLabel
import com.elsewheremusic.app.ui.night.SettleEasing
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors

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
  val sheetCap = LocalConfiguration.current.screenHeightDp.dp * 0.92f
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
      HorizontalDivider(thickness = 1.dp, color = colors.foilLine)
      Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 28.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
              text = "Settings",
              style = MaterialTheme.typography.headlineMedium.copy(fontSize = 30.sp, lineHeight = 36.sp),
              color = colors.bone,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
            SectionLabel("One place", Modifier.padding(top = 2.dp), color = colors.dust)
          }
          IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Filled.Close, contentDescription = "Close settings", tint = colors.bone)
          }
        }
        Box(
          Modifier
            .padding(top = 12.dp)
            .fillMaxWidth()
            .height(1.dp)
            .background(colors.foil),
        )
        SegmentedChoice(
          label = "Day or night",
          hint = "Night is the house style",
          options = listOf("Night", "Day"),
          selectedIndex = if (uiState.isDarkAtmosphere) 0 else 1,
          leadRule = false,
          onSelect = { index ->
            val wantNight = index == 0
            if (wantNight != uiState.isDarkAtmosphere) actions.onToggleAtmosphere()
          },
        )
        SegmentedChoice(
          label = "The Keeper",
          hint = "He never touches playback",
          options = listOf("Speaks", "Quiet"),
          selectedIndex = if (uiState.keeperHushed) 1 else 0,
          onSelect = { index ->
            val wantQuiet = index == 1
            if (wantQuiet != uiState.keeperHushed) actions.onToggleKeeperHush()
          },
        )
        SleepChoice(roomState, actions)
        SegmentedChoice(
          label = "Motion",
          hint = "Your phone setting wins",
          options = listOf("Full", "Reduced"),
          selectedIndex = if (motionReduced) 1 else 0,
          onSelect = { index -> onMotionReduced(index == 1) },
        )
        Box(
          Modifier
            .padding(top = 20.dp, bottom = 6.dp)
            .fillMaxWidth()
            .height(1.dp)
            .background(colors.foil),
        )
        SettingsLink(
          title = "About",
          hint = "How it works",
          onClick = {
            onDismiss()
            actions.onOpenOverlay(ActiveOverlay.ABOUT)
          },
        )
        SettingsLink(
          title = "Show me around",
          hint = "A short tour, on the hall",
          onClick = {
            onDismiss()
            actions.onStartTour()
          },
        )
        SectionLabel(
          text = if (version.isNullOrBlank()) "Always free" else "$version · Always free",
          modifier = Modifier.padding(top = 16.dp),
          color = colors.dust,
        )
      }
    }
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
    hint = if (left != null) "$left min left" else "Fades out, then stops",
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
  hint: String,
  options: List<String>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
  leadRule: Boolean = true,
) {
  val colors = LocalElsewhereColors.current
  val reduced = LocalReducedMotion.current
  val fraction = animateFloatAsState(
    targetValue = selectedIndex.coerceAtLeast(0).toFloat(),
    animationSpec = if (reduced || selectedIndex < 0) snap() else tween(350, easing = SettleEasing),
    label = "segment",
  )
  Column(Modifier.fillMaxWidth().padding(top = if (leadRule) 14.dp else 16.dp)) {
    if (leadRule) HorizontalDivider(thickness = 1.dp, color = colors.rule)
    Row(
      Modifier.fillMaxWidth().padding(top = if (leadRule) 14.dp else 0.dp, bottom = 8.dp),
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
      Text(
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
        .background(colors.hide)
        .border(1.dp, colors.foilLine),
    ) {
      if (selectedIndex >= 0) {
        Box(Modifier.matchParentSize()) {
          Box(
            Modifier
              .fillMaxHeight()
              .fillMaxWidth(1f / options.size)
              .graphicsLayer { translationX = fraction.value * size.width }
              .background(colors.foil),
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
              .then(if (selected) Modifier.background(colors.foil) else Modifier)
              .padding(horizontal = 2.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = option,
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
              color = if (selected) colors.ink else colors.dust,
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
private fun SettingsLink(title: String, hint: String, onClick: () -> Unit) {
  val colors = LocalElsewhereColors.current
  Row(
    Modifier
      .fillMaxWidth()
      .heightIn(min = 48.dp)
      .clickable(role = Role.Button, onClick = onClick)
      .padding(vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = colors.bone,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = hint,
        style = MaterialTheme.typography.bodySmall,
        color = colors.dust,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }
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
