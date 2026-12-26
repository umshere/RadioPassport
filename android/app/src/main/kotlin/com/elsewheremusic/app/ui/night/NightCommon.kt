package com.elsewheremusic.app.ui.night

import android.database.ContentObserver
import android.graphics.Paint
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.elsewheremusic.app.data.HourBucket
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.ui.theme.ElsewherePalette
import com.elsewheremusic.app.ui.theme.EwPaperHourDawn
import com.elsewheremusic.app.ui.theme.EwPaperHourDusk
import com.elsewheremusic.app.ui.theme.EwPaperHourMidday
import com.elsewheremusic.app.ui.theme.EwPaperHourNight
import com.elsewheremusic.app.ui.theme.EwPaperMute
import com.elsewheremusic.app.ui.components.LiveLevelBars
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors
import java.time.Instant
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow

val SettleEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
val PlayfulSnapSpring = spring<Float>(dampingRatio = 0.56f, stiffness = 360f)
val LocalReducedMotion = staticCompositionLocalOf { false }
val LocalNightClock = compositionLocalOf<Instant?> { null }

/**
 * The mini player and Desk receive both scopes from the root. Match their artwork
 * with the same shared key, "art-" followed by the station UUID.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransitionScope = staticCompositionLocalOf<SharedTransitionScope?> { null }
val LocalAnimatedVisibilityScope = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

@Composable
fun rememberSystemReducedMotion(): Boolean {
  val resolver = LocalContext.current.contentResolver
  val setting = Settings.Global.ANIMATOR_DURATION_SCALE
  fun isDisabled() = Settings.Global.getFloat(resolver, setting, 1f) == 0f

  return produceState(initialValue = isDisabled(), resolver) {
    val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
      override fun onChange(selfChange: Boolean) {
        value = isDisabled()
      }
    }
    resolver.registerContentObserver(Settings.Global.getUriFor(setting), false, observer)
    value = isDisabled()
    awaitDispose { resolver.unregisterContentObserver(observer) }
  }.value
}

/** Phone animator scale wins. The Settings switch can only add reduced motion. */
internal fun resolveReducedMotion(systemAnimatorOff: Boolean, inAppReduced: Boolean): Boolean =
  systemAnimatorOff || inAppReduced

/** Hour of the Hall pager's current page. Null when the Hall is not on screen. */
class HallFocusHour {
  var hour by mutableStateOf<HourBucket?>(null)
    private set

  fun report(next: HourBucket?) {
    if (hour != next) hour = next
  }
}

val LocalHallFocusHour = staticCompositionLocalOf<HallFocusHour?> { null }

/** Count of in-flight gestures. The band reads [depth]; it does not read drag offsets. */
class RoomGestures {
  var depth by mutableIntStateOf(0)
    private set

  fun begin() {
    depth += 1
  }

  fun end() {
    depth = (depth - 1).coerceAtLeast(0)
  }
}

val LocalRoomGestures = staticCompositionLocalOf { RoomGestures() }

@Composable
fun ReportRoomGesture(active: Boolean) {
  val gestures = LocalRoomGestures.current
  DisposableEffect(active) {
    if (active) gestures.begin()
    onDispose { if (active) gestures.end() }
  }
}

/** Progress of a predictive-back gesture, read from a graphicsLayer, not composition. */
class PredictiveTravel {
  val offset = Animatable(0f)
  var edge by mutableIntStateOf(BackEventCompat.EDGE_LEFT)
    private set

  fun noteEdge(value: Int) {
    edge = value
  }
}

@Composable
fun rememberPredictiveTravel(
  enabled: Boolean,
  gestures: RoomGestures,
  onCommit: () -> Unit,
): PredictiveTravel {
  val travel = remember { PredictiveTravel() }
  val commit by rememberUpdatedState(onCommit)
  PredictiveBackHandler(enabled) { progress: Flow<BackEventCompat> ->
    gestures.begin()
    var committed = false
    try {
      try {
        progress.collect { event ->
          travel.noteEdge(event.swipeEdge)
          travel.offset.snapTo(event.progress)
        }
        committed = true
        travel.offset.animateTo(1f, tween(180, easing = SettleEasing))
        commit()
      } catch (cancelled: CancellationException) {
        if (!committed) travel.offset.animateTo(0f, tween(300, easing = SettleEasing))
      }
    } finally {
      gestures.end()
    }
  }
  LaunchedEffect(enabled) {
    if (!enabled) travel.offset.snapTo(0f)
  }
  return travel
}

fun Modifier.predictiveTravel(travel: PredictiveTravel): Modifier = graphicsLayer {
  val p = travel.offset.value.coerceIn(0f, 1f)
  if (p == 0f) return@graphicsLayer
  val sign = if (travel.edge == BackEventCompat.EDGE_RIGHT) -1f else 1f
  translationX = sign * p * size.width
  val scale = 1f - 0.04f * p
  scaleX = scale
  scaleY = scale
  transformOrigin = TransformOrigin(if (sign > 0f) 0f else 1f, 0.5f)
}

private val isoCountries = Locale.getISOCountries().toSet()

@Composable
fun CountryFlag(countryCode: String?, modifier: Modifier = Modifier) {
  val code = countryCode?.trim()?.uppercase(Locale.ROOT)?.takeIf { it in isoCountries }
  val flag = remember(code) {
    code?.let {
      String(it.map { letter -> 0x1F1E6 + (letter - 'A') }.toIntArray(), 0, it.length)
    }?.takeIf { Paint().hasGlyph(it) }
  }
  val description = code?.let { Locale.Builder().setRegion(it).build().displayCountry }
    ?: "Country unavailable"

  if (flag == null) {
    ElsewhereMark(18.dp, modifier.semantics { contentDescription = description })
  } else {
    Text(
      text = flag,
      style = MaterialTheme.typography.bodyLarge,
      modifier = modifier.clearAndSetSemantics { contentDescription = description },
    )
  }
}

@Composable
internal fun ElsewhereMark(size: Dp, modifier: Modifier = Modifier) {
  val colors = LocalElsewhereColors.current
  Canvas(modifier.size(size)) {
    val radius = this.size.minDimension / 2
    drawCircle(colors.foil, radius = radius - 1.dp.toPx(), style = Stroke(1.dp.toPx()))
    drawCircle(colors.lacquer, radius = radius * 0.44f)
  }
}

@Composable
fun StationPlate(station: Station, size: Dp = 44.dp, modifier: Modifier = Modifier) {
  val colors = LocalElsewhereColors.current
  val shape = RoundedCornerShape(2.dp)
  val initials = remember(station.name) {
    station.name.split(Regex("[^\\p{L}\\p{N}]+"))
      .filter { it.isNotEmpty() }
      .take(2)
      .joinToString("") { it.first().uppercase() }
  }

  Box(
    modifier = modifier.size(size).clip(shape).background(colors.hide).border(1.dp, colors.foilLine, shape),
    contentAlignment = Alignment.Center,
  ) {
    Canvas(Modifier.fillMaxSize()) {
      val span = this.size.minDimension
      drawCircle(colors.ink, radius = span * 0.43f)
      for (radius in listOf(0.43f, 0.39f, 0.35f)) {
        drawCircle(colors.foilLine, radius = span * radius, style = Stroke(0.5.dp.toPx()))
      }
      drawCircle(colors.leather, radius = span * 0.29f)
      drawCircle(colors.foilLine, radius = span * 0.29f, style = Stroke(1.dp.toPx()))
    }
    Text(
      text = initials,
      color = colors.foilText,
      style = MaterialTheme.typography.labelLarge,
      fontSize = (size.value * 0.24f).coerceAtLeast(11f).sp,
      maxLines = 1,
      modifier = Modifier.clearAndSetSemantics {},
    )
    if (station.favicon.isNotBlank()) {
      AsyncImage(
        model = station.favicon,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StationRow(
  station: Station,
  kept: Boolean,
  active: Boolean,
  onClick: () -> Unit,
  onPeek: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = LocalElsewhereColors.current
  val time = station.localHourAndClock(LocalNightClock.current ?: Instant.now())
  val interaction = remember { MutableInteractionSource() }
  val pressed by interaction.collectIsPressedAsState()
  val reducedMotion = LocalReducedMotion.current
  val scale by animateFloatAsState(
    targetValue = if (pressed && !reducedMotion) 0.97f else 1f,
    animationSpec = if (reducedMotion) snap() else tween(180, easing = SettleEasing),
    label = "stationPress",
  )

  Column(modifier.fillMaxWidth()) {
    HorizontalDivider(color = colors.rule)
    Row(
      modifier = Modifier.background(if (active) lerp(colors.ink, colors.foil, 0.03f) else colors.ink),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        modifier = Modifier
          .weight(1f)
          .heightIn(min = 72.dp)
          .combinedClickable(
            interactionSource = interaction,
            indication = null,
            onClick = onClick,
            onLongClickLabel = "Station details",
            onLongClick = onPeek,
          )
          .semantics { if (active) stateDescription = "Current station" }
          .padding(start = 12.dp, top = 8.dp, bottom = 8.dp)
          .graphicsLayer {
            scaleX = scale
            scaleY = scale
          },
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        StationPlate(station, 48.dp)
        Column(Modifier.weight(1f)) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            CountryFlag(station.countryCode)
            Text(
              station.primaryCity,
              style = MaterialTheme.typography.titleSmall,
              color = colors.bone,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false),
            )
            if (kept) {
              Icon(Icons.Filled.Bookmark, "Kept", Modifier.size(14.dp), tint = colors.foil)
            }
          }
          Text(
            station.name,
            style = MaterialTheme.typography.bodySmall,
            color = colors.dust,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        if (active) {
          LiveLevelBars(
            bucket = time?.first,
            playing = true,
            reducedMotion = reducedMotion,
            modifier = Modifier.padding(end = 6.dp),
          )
        }
        if (time != null) {
          Column(horizontalAlignment = Alignment.End) {
            Text(
              time.second,
              style = MaterialTheme.typography.labelLarge,
              fontSize = 17.sp,
              lineHeight = 22.sp,
              color = colors.hourColor(time.first),
              maxLines = 1,
            )
            SectionLabel(time.first.label, color = colors.dust)
          }
        }
      }
      IconButton(onClick = onPeek, modifier = Modifier.size(48.dp)) {
        Icon(Icons.Filled.MoreHoriz, "Details for ${station.name}", tint = colors.dust)
      }
    }
  }
}

@Composable
fun SectionLabel(
  text: String,
  modifier: Modifier = Modifier,
  color: Color = LocalElsewhereColors.current.foilText,
) {
  Text(text.uppercase(Locale.ROOT), modifier = modifier, style = MaterialTheme.typography.labelLarge, color = color)
}

internal fun ElsewherePalette.hourColor(hour: HourBucket) = when (hour) {
  HourBucket.DAWN -> hourDawn
  HourBucket.MIDDAY -> hourMidday
  HourBucket.DUSK -> hourDusk
  HourBucket.NIGHT -> hourNight
}

/** Hour colour darkened for passport paper. The room's hour tokens fail contrast on this page. */
internal fun ElsewherePalette.paperHourColor(hour: HourBucket) = when (hour) {
  HourBucket.DAWN -> EwPaperHourDawn
  HourBucket.MIDDAY -> EwPaperHourMidday
  HourBucket.DUSK -> EwPaperHourDusk
  HourBucket.NIGHT -> EwPaperHourNight
}

internal val ElsewherePalette.paperMuted: Color
  get() = EwPaperMute

internal val ElsewherePalette.foilText: Color
  get() = if (isDark) foil else lerp(foil, bone, 0.25f)
