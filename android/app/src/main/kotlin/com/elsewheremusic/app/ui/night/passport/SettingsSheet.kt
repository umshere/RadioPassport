package com.elsewheremusic.app.ui.night.passport

import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MotionPhotosOn
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WbSunny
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeCap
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
import androidx.compose.ui.unit.sp
import com.elsewheremusic.app.audio.RadioPlayerController
import com.elsewheremusic.app.audio.RoomState
import com.elsewheremusic.app.data.ThemePreference
import com.elsewheremusic.app.ui.ActiveOverlay
import com.elsewheremusic.app.ui.HallUiState
import com.elsewheremusic.app.ui.night.LocalReducedMotion
import com.elsewheremusic.app.ui.night.NightActions
import com.elsewheremusic.app.ui.night.PlayfulSnapSpring
import com.elsewheremusic.app.ui.night.SectionLabel
import com.elsewheremusic.app.ui.night.desk.PaperPlaneGlyph
import com.elsewheremusic.app.ui.night.desk.paperPlaneHandoffDelayMs
import com.elsewheremusic.app.ui.night.foilText
import com.elsewheremusic.app.ui.theme.AzeretMonoFamily
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors
import com.elsewheremusic.app.ui.theme.glideBorderBrush
import com.elsewheremusic.app.ui.theme.glideFillBrush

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
  val density = LocalDensity.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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
    SettingsSheetContent(
      uiState = uiState,
      roomState = roomState,
      actions = actions,
      motionReduced = motionReduced,
      onMotionReduced = onMotionReduced,
      onDismiss = onDismiss,
      modifier = Modifier.heightIn(max = sheetCap),
    )
  }
}

@Composable
internal fun SettingsSheetContent(
  uiState: HallUiState,
  roomState: RoomState,
  actions: NightActions,
  motionReduced: Boolean,
  onMotionReduced: (Boolean) -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = LocalElsewhereColors.current
  val context = LocalContext.current
  val reduced = LocalReducedMotion.current
  val scope = rememberCoroutineScope()
  val version = remember(context) { appVersionName(context) }
  var tourTick by remember { mutableIntStateOf(0) }
  var tourLaunching by remember { mutableStateOf(false) }

  Column(
    modifier
      .fillMaxWidth()
      .background(colors.leather)
      .verticalScroll(rememberScrollState()),
  ) {
    Column(
      Modifier.padding(horizontal = 16.dp).padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Editorial header with 34dp dial tile beside serif title + mono subtitle.
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        SettingsIconTile(active = true) { tint ->
          Icon(Icons.Outlined.Tune, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        }
        Column(Modifier.weight(1f)) {
          Text("Settings", style = MaterialTheme.typography.headlineSmall, color = colors.bone)
          Text(
            "For this phone.",
            style = MaterialTheme.typography.labelSmall.copy(
              fontFamily = AzeretMonoFamily,
              fontSize = 10.sp,
              letterSpacing = 1.sp,
            ),
            color = colors.dust,
          )
        }
        IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
          Icon(Icons.Filled.Close, contentDescription = "Close settings", tint = colors.bone)
        }
      }
      HorizontalDivider(color = colors.foilLine)

      // Theme with 3D Flip Coin (Moon <-> Sun)
      val themeSubtitle = when (uiState.themePreference) {
        ThemePreference.NIGHT -> "Ink, brass, and low evening light"
        ThemePreference.DAY -> "Warm paper for bright rooms"
        ThemePreference.FOLLOW_PHONE -> "Follows your phone\u2019s light setting"
      }
      SegmentedChoice(
        label = "Theme",
        subtitle = themeSubtitle,
        leading = {
          ThemeFlipCoin(isDark = uiState.isDarkAtmosphere)
        },
        options = listOf("Night", "Day", "Follow phone"),
        selectedIndex = when (uiState.themePreference) {
          ThemePreference.NIGHT -> 0
          ThemePreference.DAY -> 1
          ThemePreference.FOLLOW_PHONE -> 2
        },
        onSelect = { index -> actions.onSetThemePreference(ThemePreference.entries[index]) },
      )

      HorizontalDivider(color = colors.rule)

      // Quiet Keeper with Tactile Brass Rocker Switch
      val keeperSubtitle = if (uiState.keeperHushed) {
        "Hushed \u2014 tap the Keeper anytime to speak up"
      } else {
        "Speaks up as you tune and wander"
      }
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 56.dp)
          .toggleable(
            value = uiState.keeperHushed,
            role = Role.Switch,
            onValueChange = { actions.onToggleKeeperHush() },
          ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        SettingsIconTile(active = uiState.keeperHushed) { tint ->
          Icon(
            if (uiState.keeperHushed) Icons.AutoMirrored.Outlined.VolumeOff else Icons.AutoMirrored.Outlined.VolumeUp,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp),
          )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            "Quiet Keeper",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = colors.bone,
          )
          Text(
            keeperSubtitle,
            style = MaterialTheme.typography.bodySmall,
            color = colors.dust,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
        BrassRockerSwitch(
          checked = uiState.keeperHushed,
        )
      }

      HorizontalDivider(color = colors.rule)

      SleepChoice(roomState, actions)

      HorizontalDivider(color = colors.rule)

      SegmentedChoice(
        label = "Motion",
        subtitle = "Your phone setting wins",
        leading = {
          SettingsIconTile(active = !motionReduced) { tint ->
            Icon(Icons.Outlined.MotionPhotosOn, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
          }
        },
        options = listOf("Full", "Reduced"),
        selectedIndex = if (motionReduced) 1 else 0,
        onSelect = { index -> onMotionReduced(index == 1) },
      )

      HorizontalDivider(color = colors.rule)

      SettingsLink(
        title = "How it works",
        subtitle = "Free live radio, no tracking, no accounts",
        icon = { tint ->
          Icon(Icons.Outlined.Info, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        },
        trailing = {
          Text(
            text = "\u2192",
            style = MaterialTheme.typography.titleMedium,
            color = colors.foilText,
            modifier = Modifier.clearAndSetSemantics {},
          )
        },
        onClick = {
          onDismiss()
          actions.onOpenOverlay(ActiveOverlay.ABOUT)
        },
      )

      SettingsLink(
        title = "Show me around",
        subtitle = "Replay the short Hall guide",
        icon = { tint ->
          PaperPlaneGlyph(tint = tint, size = 17.dp, triggerTick = tourTick, reducedMotion = reduced)
        },
        trailing = {
          Text(
            text = "\u2192",
            style = MaterialTheme.typography.titleMedium,
            color = colors.foilText,
            modifier = Modifier.clearAndSetSemantics {},
          )
        },
        onClick = {
          if (tourLaunching) return@SettingsLink
          tourLaunching = true
          tourTick++
          val waitMs = paperPlaneHandoffDelayMs(reduced)
          if (waitMs <= 0L) {
            tourLaunching = false
            onDismiss()
            actions.onStartTour()
          } else {
            scope.launch {
              delay(waitMs)
              tourLaunching = false
              onDismiss()
              actions.onStartTour()
            }
          }
        },
      )

      if (!version.isNullOrBlank()) {
        SectionLabel("Version $version", Modifier.padding(top = 4.dp), color = colors.dust)
      }
    }
  }
}

@Composable
private fun SettingsIconTile(
  active: Boolean,
  content: @Composable (Color) -> Unit,
) {
  val colors = LocalElsewhereColors.current
  val borderModifier = if (active) {
    Modifier
      .background(colors.glideFillBrush())
      .border(1.dp, colors.glideBorderBrush(), RectangleShape)
  } else {
    Modifier
      .background(colors.hide)
      .border(1.dp, colors.rule, RectangleShape)
  }
  Box(
    modifier = Modifier.size(34.dp).then(borderModifier),
    contentAlignment = Alignment.Center,
  ) {
    content(if (active) colors.foilText else colors.dust)
  }
}

@Composable
private fun ThemeFlipCoin(isDark: Boolean) {
  val colors = LocalElsewhereColors.current
  val reduced = LocalReducedMotion.current
  val rotation by animateFloatAsState(
    targetValue = if (isDark) 0f else 180f,
    animationSpec = if (reduced) snap() else PlayfulSnapSpring,
    label = "themeCoinFlip",
  )
  val density = LocalDensity.current.density
  val showSun = rotation > 90f
  Box(
    modifier = Modifier
      .size(34.dp)
      .graphicsLayer {
        rotationY = rotation
        cameraDistance = 12f * density
      }
      .background(colors.glideFillBrush())
      .border(1.dp, colors.glideBorderBrush(), RectangleShape),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      imageVector = if (showSun) Icons.Outlined.WbSunny else Icons.Outlined.Bedtime,
      contentDescription = null,
      tint = colors.foilText,
      modifier = Modifier
        .size(18.dp)
        .graphicsLayer { if (showSun) rotationY = 180f },
    )
  }
}

/** Tactile 64x36 square brass rocker switch with etched I/0 track marks. */
@Composable
private fun BrassRockerSwitch(
  checked: Boolean,
  modifier: Modifier = Modifier,
) {
  val colors = LocalElsewhereColors.current
  val reduced = LocalReducedMotion.current
  val interaction = remember { MutableInteractionSource() }
  val pressed by interaction.collectIsPressedAsState()
  val thumbProgress by animateFloatAsState(
    targetValue = if (checked) 1f else 0f,
    animationSpec = if (reduced) snap() else PlayfulSnapSpring,
    label = "brassRockerThumb",
  )
  val stretchX by animateFloatAsState(
    targetValue = if (pressed && !reduced) 1.14f else 1f,
    animationSpec = if (reduced) snap() else PlayfulSnapSpring,
    label = "brassRockerStretch",
  )
  val housingBorder = if (checked) colors.glideBorderBrush() else Brush.linearGradient(listOf(colors.rule, colors.rule))
  val housingFill = if (checked) colors.glideFillBrush() else Brush.linearGradient(listOf(colors.ink, colors.ink))
  Box(
    modifier = modifier
      .size(width = 64.dp, height = 36.dp)
      .background(housingFill)
      .border(1.dp, housingBorder, RectangleShape)
      .padding(3.dp),
  ) {
    // Etched I / 0 track marks
    Canvas(Modifier.matchParentSize()) {
      val cy = size.height / 2f
      val markColor = colors.dust.copy(alpha = 0.55f)
      // Left 'I'
      drawLine(
        color = if (checked) colors.foilText else markColor,
        start = Offset(size.width * 0.23f, cy - 5.dp.toPx()),
        end = Offset(size.width * 0.23f, cy + 5.dp.toPx()),
        strokeWidth = 1.5.dp.toPx(),
        cap = StrokeCap.Square,
      )
      // Right '0'
      drawRect(
        color = if (!checked) colors.bone.copy(alpha = 0.7f) else markColor,
        topLeft = Offset(size.width * 0.72f - 4.dp.toPx(), cy - 5.dp.toPx()),
        size = androidx.compose.ui.geometry.Size(8.dp.toPx(), 10.dp.toPx()),
        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx()),
      )
    }
    // Sliding square brass thumb
    Box(
      modifier = Modifier
        .fillMaxHeight()
        .width(28.dp)
        .graphicsLayer {
          translationX = thumbProgress * (30.dp.toPx())
          scaleX = stretchX
        }
        .background(if (checked) colors.foil else colors.hide)
        .border(1.dp, if (checked) colors.foil else colors.foilLine, RectangleShape),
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
    subtitle = left?.let { "$it min left before quiet pause" } ?: "Keeps playing until you stop",
    leading = {
      SettingsIconTile(active = roomState.sleepMinutesSelected != null) { tint ->
        Icon(Icons.Outlined.Bedtime, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
      }
    },
    options = minutes.map { if (it == null) "Off" else "$it m" },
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
  subtitle: String? = null,
  leading: (@Composable () -> Unit)? = null,
  options: List<String>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
) {
  val colors = LocalElsewhereColors.current
  val reduced = LocalReducedMotion.current
  val fraction = animateFloatAsState(
    targetValue = selectedIndex.coerceAtLeast(0).toFloat(),
    animationSpec = if (reduced || selectedIndex < 0) snap() else PlayfulSnapSpring,
    label = "segment",
  )
  Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(
      Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      if (leading != null) leading()
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = label,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          color = colors.bone,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (subtitle != null) {
          Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = colors.dust,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
    Box(
      Modifier
        .fillMaxWidth()
        .background(colors.hide)
        .border(1.dp, colors.rule, RectangleShape),
    ) {
      if (selectedIndex >= 0) {
        Box(Modifier.matchParentSize()) {
          Box(
            Modifier
              .fillMaxHeight()
              .fillMaxWidth(1f / options.size)
              .graphicsLayer { translationX = fraction.value * size.width }
              .background(colors.glideFillBrush())
              .border(1.dp, colors.glideBorderBrush(), RectangleShape),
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
              .padding(horizontal = 4.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = option,
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
              color = if (selected) colors.bone else colors.dust,
              textAlign = TextAlign.Center,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun SettingsLink(
  title: String,
  subtitle: String,
  icon: @Composable (Color) -> Unit,
  trailing: @Composable () -> Unit,
  onClick: () -> Unit,
) {
  val colors = LocalElsewhereColors.current
  Row(
    Modifier
      .fillMaxWidth()
      .heightIn(min = 52.dp)
      .clickable(role = Role.Button, onClick = onClick)
      .padding(vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    SettingsIconTile(active = false, content = icon)
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = colors.bone)
      Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.dust, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    trailing()
  }
}

@Suppress("DEPRECATION")
private fun appVersionName(context: Context): String? =
  runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull()
