package com.elsewheremusic.app.ui.night.desk

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elsewheremusic.app.R
import com.elsewheremusic.app.audio.CastStatus
import com.elsewheremusic.app.audio.RoomState
import com.elsewheremusic.app.audio.SignalState
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.ui.night.LocalAnimatedVisibilityScope
import com.elsewheremusic.app.ui.night.LocalReducedMotion
import com.elsewheremusic.app.ui.night.LocalSharedTransitionScope
import com.elsewheremusic.app.ui.night.NightActions
import com.elsewheremusic.app.ui.night.SettleEasing
import com.elsewheremusic.app.ui.night.StationPlate
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors
import com.elsewheremusic.app.ui.theme.solarSignalStops
import com.elsewheremusic.app.ui.night.LocalNightClock
import java.time.Instant
import kotlin.math.PI
import kotlin.math.sin

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun DeskPlate(station: Station, size: Dp) {
  val shared = LocalSharedTransitionScope.current
  val visibility = LocalAnimatedVisibilityScope.current
  val modifier = if (shared != null && visibility != null) with(shared) {
    Modifier.sharedElement(
      rememberSharedContentState("art-${station.uuid}"),
      visibility,
      boundsTransform = { _, _ -> tween(480, easing = SettleEasing) },
      zIndexInOverlay = 1f,
    )
  } else Modifier
  StationPlate(station, size, modifier)
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun Modifier.deskPanelBounds(): Modifier {
  val shared = LocalSharedTransitionScope.current
  val visibility = LocalAnimatedVisibilityScope.current
  return if (shared != null && visibility != null) with(shared) {
    sharedBounds(
      rememberSharedContentState("desk-panel"),
      visibility,
      boundsTransform = { _, _ -> tween(480, easing = SettleEasing) },
    )
  } else this
}

internal val RoomState.hasFailed: Boolean
  get() = signal == SignalState.ERROR && !isReconnecting

internal val RoomState.isTuning: Boolean
  get() = isReconnecting || signal == SignalState.BUFFERING

internal val RoomState.signalLabel: String
  get() = when {
    isReconnecting -> "Reconnecting"
    signal == SignalState.BUFFERING -> "Tuning"
    signal == SignalState.LIVE -> "Playing · live"
    signal == SignalState.PAUSED -> "Paused"
    signal == SignalState.ERROR -> "Signal lost"
    else -> "Ready to listen"
  }

@Composable
internal fun PlaySeal(
  room: RoomState,
  stamped: Boolean,
  actions: NightActions,
  large: Boolean = false,
) {
  val colors = LocalElsewhereColors.current
  val reducedMotion = LocalReducedMotion.current
  val enabled = !room.isTuning || room.castStatus == CastStatus.CONNECTED
  val (icon, label) = when {
    room.hasFailed -> Icons.Filled.Refresh to "Retry playback"
    room.isTuning -> null to if (enabled) "Pause playback" else room.signalLabel
    room.signal == SignalState.LIVE -> Icons.Filled.Pause to "Pause playback"
    else -> Icons.Filled.PlayArrow to "Play live"
  }
  val diameter = if (large) 88.dp else 48.dp
  val core = if (large) 70.dp else 36.dp
  val now = LocalNightClock.current ?: Instant.now()
  val stationHour = room.station?.localHourAndClock(now)?.first
  val (signalStart, signalEnd) = solarSignalStops(stationHour, colors.isDark)
  val tuningSweepAngle = if (room.isTuning && !reducedMotion) {
    val transition = rememberInfiniteTransition(label = "playSealTuning")
    val angle by transition.animateFloat(
      initialValue = 0f,
      targetValue = 360f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 1000, easing = LinearEasing),
        repeatMode = RepeatMode.Restart,
      ),
      label = "playSealAngle",
    )
    angle
  } else {
    -90f
  }
  val tuningDotPhase = if (room.isTuning && !reducedMotion) {
    val transition = rememberInfiniteTransition(label = "playSealDots")
    val p by transition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 900, easing = LinearEasing),
        repeatMode = RepeatMode.Restart,
      ),
      label = "playSealDotPhase",
    )
    p
  } else {
    0f
  }
  val progress = key(room.station?.uuid) {
    animateFloatAsState(
      targetValue = if (stamped) 1f else room.stampProgress,
      animationSpec = if (reducedMotion || room.listenSeconds == 0 || stamped) snap()
      else tween(1000, easing = LinearEasing),
      label = "stampProgress",
    )
  }

  Box(
    modifier = Modifier.size(diameter)
      .clickable(
        enabled = enabled, role = Role.Button,
        onClick = if (room.hasFailed) actions.onRetryPlayback else actions.onTogglePlayPause,
      )
      .semantics {
        contentDescription = label
        stateDescription = if (stamped) "Stamped"
        else "${room.listenSeconds.coerceIn(0, 60)} of 60 seconds toward stamp"
      },
    contentAlignment = Alignment.Center,
  ) {
    Canvas(Modifier.fillMaxSize()) {
      val inset = 2.dp.toPx()
      val stroke = Stroke(2.dp.toPx())
      val span = Size(size.width - inset * 2, size.height - inset * 2)
      drawCircle(colors.rule, radius = span.width / 2, style = stroke)
      if (room.isTuning) {
        drawArc(
          color = androidx.compose.ui.graphics.lerp(signalStart, signalEnd, 0.35f),
          startAngle = tuningSweepAngle,
          sweepAngle = 110f,
          useCenter = false,
          topLeft = Offset(inset, inset),
          size = span,
          style = stroke,
        )
      } else {
        drawArc(colors.foil, -90f, progress.value * 360f, false, Offset(inset, inset), span, style = stroke)
      }
    }
    Box(
      Modifier.size(core).background(colors.lacquer, CircleShape)
        .border(if (large) 3.dp else 2.dp, colors.ink.copy(alpha = 0.26f), CircleShape)
        .padding(if (large) 5.dp else 3.dp)
        .border(1.dp, colors.onLacquer.copy(alpha = 0.25f), CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      if (icon != null) {
        Icon(icon, null, modifier = Modifier.size(if (large) 30.dp else 19.dp), tint = colors.onLacquer)
      } else {
        // 3 staggered breathing dots inside the wax seal while tuning — zero hourglass icon.
        val dotSize = if (large) 28.dp else 18.dp
        Canvas(Modifier.size(dotSize)) {
          val dotRadius = if (large) 3.dp.toPx() else 2.dp.toPx()
          val spacing = size.width / 3f
          for (i in 0..2) {
            val wave = if (reducedMotion) 1f else {
              val offset = ((tuningDotPhase - i * 0.22f) % 1f + 1f) % 1f
              0.42f + 0.58f * ((sin(offset * 2.0 * PI) + 1.0) / 2.0).toFloat()
            }
            val cx = center.x + (i - 1) * spacing
            drawCircle(
              color = colors.onLacquer.copy(alpha = wave),
              radius = dotRadius * (0.82f + 0.22f * wave),
              center = Offset(cx, center.y),
            )
          }
        }
      }
    }
  }
}

@Composable
internal fun DeskButton(
  label: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  icon: ImageVector? = null,
  enabled: Boolean = true,
  tint: Color = LocalElsewhereColors.current.bone,
  line: Color? = null,
  fill: Color = Color.Transparent,
) {
  Row(
    modifier = modifier.widthIn(min = 48.dp).heightIn(min = 48.dp)
      .background(fill).then(if (line != null) Modifier.border(1.dp, line) else Modifier)
      .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
      .padding(horizontal = 8.dp, vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    val contentColor = if (enabled) tint else tint.copy(alpha = 0.60f)
    if (icon != null) Icon(icon, null, Modifier.size(17.dp), tint = contentColor)
    Text(label, style = MaterialTheme.typography.bodySmall, color = contentColor, textAlign = TextAlign.Center)
  }
}

@Composable
internal fun StationTitle(
  title: String?,
  textAlign: TextAlign = TextAlign.Center,
  horizontalPadding: Dp = 8.dp,
) {
  val colors = LocalElsewhereColors.current
  Text(
    title ?: "No title from this station",
    style = MaterialTheme.typography.headlineSmall,
    fontSize = 17.sp,
    lineHeight = 22.sp,
    color = if (title == null) colors.dust else colors.bone,
    textAlign = textAlign,
    maxLines = 2,
    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
    modifier = Modifier.fillMaxWidth().padding(horizontal = horizontalPadding),
  )
}

@Composable
internal fun KeeperPixel(modifier: Modifier = Modifier) {
  val image = ImageBitmap.imageResource(R.drawable.keeper_listening)
  val painter = remember(image) {
    BitmapPainter(image, filterQuality = FilterQuality.None)
  }
  Image(painter, "The Keeper, listening", modifier)
}
