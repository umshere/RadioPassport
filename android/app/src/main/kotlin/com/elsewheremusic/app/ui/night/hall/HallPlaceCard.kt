package com.elsewheremusic.app.ui.night.hall

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.elsewheremusic.app.audio.RoomState
import com.elsewheremusic.app.audio.SignalState
import com.elsewheremusic.app.data.HourBucket
import com.elsewheremusic.app.data.SolarSkyInfo
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.data.StationTimeZone
import com.elsewheremusic.app.ui.night.CountryFlag
import com.elsewheremusic.app.ui.night.LocalHallFocusHour
import com.elsewheremusic.app.ui.night.LocalReducedMotion
import com.elsewheremusic.app.ui.night.NightActions
import com.elsewheremusic.app.ui.night.ReportRoomGesture
import com.elsewheremusic.app.ui.night.SectionLabel
import com.elsewheremusic.app.ui.night.SettleEasing
import com.elsewheremusic.app.ui.night.StationPlate
import com.elsewheremusic.app.ui.night.foilText
import com.elsewheremusic.app.ui.night.hourColor
import com.elsewheremusic.app.ui.night.warpCardTransform
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors
import java.time.Instant
import java.time.ZoneOffset
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
internal fun HallPlacePager(
  places: List<Station>,
  now: Instant,
  room: RoomState,
  stampedIds: Set<String>,
  actions: NightActions,
  onPeek: (Station) -> Unit,
  filters: Pair<HourBucket?, String?>,
) {
  val reducedMotion = LocalReducedMotion.current
  val pager = rememberPagerState { places.size }
  val scope = rememberCoroutineScope()
  val settle = if (reducedMotion) snap() else tween<Float>(460, easing = SettleEasing)
  // A new country or hour promotes the ViewModel's arrival to the first page.
  var previousFilters by remember { mutableStateOf(filters) }
  LaunchedEffect(filters) {
    if (filters != previousFilters) pager.scrollToPage(0)
    previousFilters = filters
  }
  fun show(index: Int) {
    scope.launch {
      if (reducedMotion) pager.scrollToPage(index) else pager.animateScrollToPage(index, animationSpec = settle)
    }
  }
  val focus = LocalHallFocusHour.current
  val page = pager.currentPage.coerceIn(0, places.lastIndex)
  val pageHour = places[page].solarSky(now)?.bucket
  SideEffect { focus?.report(pageHour) }
  DisposableEffect(focus) { onDispose { focus?.report(null) } }
  ReportRoomGesture(pager.isScrollInProgress)

  val colors = LocalElsewhereColors.current
  val glowColor = pageHour?.let { colors.hourColor(it) } ?: colors.foil

  Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
    // Top atmospheric glow bloom that illuminates warmly when a city locks centered.
    Canvas(Modifier.fillMaxWidth().height(16.dp).padding(horizontal = 24.dp)) {
      val glowAlpha = if (reducedMotion) 0.42f else warpCardTransform(pager.currentPageOffsetFraction).glowAlpha
      if (glowAlpha > 0.02f) {
        val midY = size.height * 0.55f
        drawRect(
          brush = Brush.horizontalGradient(
            0f to Color.Transparent,
            0.25f to colors.ether.copy(alpha = glowAlpha * 0.24f),
            0.5f to glowColor.copy(alpha = glowAlpha * 0.62f),
            0.75f to colors.ether.copy(alpha = glowAlpha * 0.24f),
            1f to Color.Transparent,
          ),
          topLeft = Offset(0f, midY - 4.dp.toPx()),
          size = Size(size.width, 8.dp.toPx()),
          blendMode = BlendMode.Plus,
        )
        drawRect(
          brush = Brush.horizontalGradient(
            0f to Color.Transparent,
            0.5f to colors.onLacquer.copy(alpha = glowAlpha * 0.36f),
            1f to Color.Transparent,
          ),
          topLeft = Offset(size.width * 0.16f, midY - 1.dp.toPx()),
          size = Size(size.width * 0.68f, 2.dp.toPx()),
          blendMode = BlendMode.Plus,
        )
      }
    }
    HorizontalPager(
      state = pager,
      key = { places[it].uuid },
      contentPadding = PaddingValues(horizontal = 44.dp),
      pageSpacing = 8.dp,
      beyondViewportPageCount = 2,
      flingBehavior = PagerDefaults.flingBehavior(state = pager, snapAnimationSpec = settle),
      modifier = Modifier.fillMaxWidth(),
    ) { index ->
      val station = places[index]
      val signal = room.signal.takeIf { room.station?.uuid == station.uuid } ?: SignalState.IDLE
      val cardHourColor = remember(station, now, colors) {
        station.solarSky(now)?.bucket?.let { colors.hourColor(it) } ?: colors.foil
      }
      Box(
        Modifier
          .fillMaxWidth()
          .graphicsLayer {
            if (!reducedMotion) {
              val pageOffset = (pager.currentPage - index) + pager.currentPageOffsetFraction
              val warp = warpCardTransform(pageOffset, maxRotationDeg = 60f)
              cameraDistance = 8.5f * density
              transformOrigin = TransformOrigin(warp.pivotX, 0.5f)
              rotationY = warp.rotationDeg
              scaleX = warp.scaleX
              scaleY = warp.scaleY
              translationX = warp.translationXFraction * size.width
              alpha = warp.alpha
              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val blurPx = warp.blurRadiusDp.dp.toPx()
                renderEffect = if (blurPx > 0.5f) {
                  RenderEffect.createBlurEffect(blurPx, blurPx * 0.25f, Shader.TileMode.CLAMP)
                    .asComposeRenderEffect()
                } else null
              }
            }
          },
      ) {
        PlaceCard(
          station = station,
          now = now,
          indexLabel = "${index + 1} / ${places.size}",
          signal = signal,
          stampProgress = if (signal == SignalState.LIVE && station.uuid !in stampedIds) room.stampProgress else 0f,
          roomHasStation = room.station != null,
          onPeek = {
            if (index != pager.currentPage) show(index) else onPeek(station)
          },
          onPlay = {
            if (index != pager.currentPage) {
              show(index)
              return@PlaceCard
            }
            when (signal) {
              SignalState.LIVE, SignalState.PAUSED -> actions.onTogglePlayPause()
              SignalState.BUFFERING -> Unit
              SignalState.ERROR -> actions.onRetryPlayback()
              SignalState.IDLE -> actions.onTuneStation(station)
            }
          },
        )
        // Curved frosted-glass veil + stretched prism streaks (API 26–36, draw-phase only).
        Canvas(Modifier.matchParentSize()) {
          if (reducedMotion) return@Canvas
          val pageOffset = (pager.currentPage - index) + pager.currentPageOffsetFraction
          val warp = warpCardTransform(pageOffset, maxRotationDeg = 60f)
          val veil = warp.glassVeilAlpha
          if (veil <= 0.02f) return@Canvas
          val isRightFlank = pageOffset < 0f
          val startEdge = if (isRightFlank) size.width else 0f
          val endEdge = if (isRightFlank) 0f else size.width

          // 1. Frosted curved-glass wash from outer edge inward.
          drawRect(
            brush = Brush.horizontalGradient(
              0f to cardHourColor.copy(alpha = veil * 0.42f),
              0.38f to colors.ether.copy(alpha = veil * 0.28f),
              0.78f to colors.ink.copy(alpha = veil * 0.24f),
              1f to colors.ink.copy(alpha = veil * 0.08f),
              startX = startEdge,
              endX = endEdge,
            ),
          )
          // 2. Stretched horizontal luminous prism smear simulating wide-angle glass optics.
          drawRect(
            brush = Brush.horizontalGradient(
              0f to colors.onLacquer.copy(alpha = veil * 0.30f),
              0.24f to colors.foil.copy(alpha = veil * 0.42f),
              0.55f to cardHourColor.copy(alpha = veil * 0.32f),
              0.86f to colors.ether.copy(alpha = veil * 0.22f),
              1f to Color.Transparent,
              startX = startEdge,
              endX = endEdge,
            ),
            topLeft = Offset(0f, size.height * 0.08f),
            size = Size(size.width, size.height * 0.24f),
            blendMode = BlendMode.Plus,
          )
          drawRect(
            brush = Brush.horizontalGradient(
              0f to colors.ether.copy(alpha = veil * 0.38f),
              0.42f to cardHourColor.copy(alpha = veil * 0.28f),
              0.85f to colors.foil.copy(alpha = veil * 0.16f),
              1f to Color.Transparent,
              startX = startEdge,
              endX = endEdge,
            ),
            topLeft = Offset(0f, size.height * 0.62f),
            size = Size(size.width, size.height * 0.26f),
            blendMode = BlendMode.Plus,
          )
          // 3. Crisp glowing specular rim along the inner edge facing center.
          val rimX = if (isRightFlank) 0.75.dp.toPx() else size.width - 0.75.dp.toPx()
          drawLine(
            brush = Brush.verticalGradient(
              0f to Color.Transparent,
              0.25f to colors.ether.copy(alpha = veil * 0.85f),
              0.52f to colors.bone.copy(alpha = veil * 0.90f),
              0.78f to colors.foil.copy(alpha = veil * 0.72f),
              1f to Color.Transparent,
            ),
            start = Offset(rimX, 0f),
            end = Offset(rimX, size.height),
            strokeWidth = 1.5.dp.toPx(),
          )
        }
      }
    }
    // Bottom atmospheric glow bloom.
    Canvas(Modifier.fillMaxWidth().height(16.dp).padding(horizontal = 24.dp)) {
      val glowAlpha = if (reducedMotion) 0.30f else warpCardTransform(pager.currentPageOffsetFraction).glowAlpha
      if (glowAlpha > 0.02f) {
        val midY = size.height * 0.45f
        drawRect(
          brush = Brush.horizontalGradient(
            0f to Color.Transparent,
            0.25f to colors.ether.copy(alpha = glowAlpha * 0.20f),
            0.5f to glowColor.copy(alpha = glowAlpha * 0.50f),
            0.75f to colors.ether.copy(alpha = glowAlpha * 0.20f),
            1f to Color.Transparent,
          ),
          topLeft = Offset(0f, midY - 4.dp.toPx()),
          size = Size(size.width, 8.dp.toPx()),
          blendMode = BlendMode.Plus,
        )
        drawRect(
          brush = Brush.horizontalGradient(
            0f to Color.Transparent,
            0.5f to colors.onLacquer.copy(alpha = glowAlpha * 0.28f),
            1f to Color.Transparent,
          ),
          topLeft = Offset(size.width * 0.20f, midY - 1.dp.toPx()),
          size = Size(size.width * 0.60f, 2.dp.toPx()),
          blendMode = BlendMode.Plus,
        )
      }
    }
    if (places.size > 1) {
      Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        HallArrow("Previous place", forward = false, enabled = pager.currentPage > 0) {
          show(pager.currentPage - 1)
        }
        BoxWithConstraints(Modifier.weight(1f), contentAlignment = Alignment.Center) {
          val dotsFit = maxWidth >= 48.dp * places.size
          Row(
            modifier = if (dotsFit) Modifier.selectableGroup() else Modifier,
            horizontalArrangement = if (dotsFit) Arrangement.Center else Arrangement.spacedBy(9.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            places.forEachIndexed { index, station ->
              val selected = index == pager.currentPage
              val dot = @Composable {
                val colors = LocalElsewhereColors.current
                Box(
                  Modifier.size(if (selected) 18.dp else 6.dp, 6.dp)
                    .background(if (selected) colors.foil else colors.dust.copy(alpha = 0.58f)),
                )
              }
              if (dotsFit) {
                Box(
                  Modifier.size(48.dp)
                    .selectable(selected = selected, role = Role.Tab, onClick = { show(index) })
                    .semantics { contentDescription = "Show ${station.primaryCity}, ${station.name}" },
                  contentAlignment = Alignment.Center,
                ) { dot() }
              } else {
                dot()
              }
            }
          }
        }
        HallArrow("Next place", forward = true, enabled = pager.currentPage < places.lastIndex) {
          show(pager.currentPage + 1)
        }
      }
    }
  }
}

@Composable
private fun PlaceCard(
  station: Station,
  now: Instant,
  indexLabel: String,
  signal: SignalState,
  stampProgress: Float,
  roomHasStation: Boolean,
  onPeek: () -> Unit,
  onPlay: () -> Unit,
) {
  val colors = LocalElsewhereColors.current
  val sky = remember(station, now) { station.solarSky(now) }
  val offset = remember(station, sky, now) { sky?.let { station.offsetAt(now) } }
  val dateLine = remember(station, now) { station.localDateLabel(now) }
  val placeLine = listOfNotNull(station.country.takeIf(String::isNotBlank), dateLine, offset).joinToString(" · ")
  val playing = signal == SignalState.LIVE
  val status = when (signal) {
    SignalState.LIVE -> "Playing now"
    SignalState.BUFFERING -> "Tuning"
    SignalState.PAUSED -> "Paused"
    SignalState.ERROR -> "Signal lost"
    SignalState.IDLE -> "Tune in"
  }
  val statusTint = if (playing) colors.ether else colors.dust
  Box(
    Modifier.fillMaxWidth()
      .background(
        Brush.verticalGradient(
          0f to Color.Transparent,
          0.44f to Color.Transparent,
          0.66f to colors.leather.copy(alpha = 0.8f),
          1f to colors.hide.copy(alpha = 0.94f),
        ),
      )
      .border(1.dp, colors.foilLine),
  ) {
    if (sky != null) {
      PlaceSky(sky, Modifier.fillMaxWidth().height(200.dp))
    }
    Column(Modifier.padding(horizontal = 16.dp).padding(top = 14.dp, bottom = 10.dp)) {
      Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
          Canvas(Modifier.size(7.dp)) {
            if (playing) drawCircle(statusTint) else drawCircle(statusTint, style = Stroke(1.dp.toPx()))
          }
          SectionLabel(status, color = statusTint)
        }
        SectionLabel(indexLabel, color = colors.dust)
      }
      if (sky != null) {
        PlaceClock(sky, Modifier.padding(top = 10.dp))
      }
      Text(
        station.primaryCity,
        style = MaterialTheme.typography.displaySmall,
        fontSize = 40.sp,
        lineHeight = 44.sp,
        color = colors.bone,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(top = if (sky == null) 18.dp else 0.dp),
      )
      if (placeLine.isNotEmpty()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          CountryFlag(station.countryCode)
          Text(placeLine, color = colors.dust, style = MaterialTheme.typography.bodySmall)
        }
      }
      HorizontalDivider(Modifier.padding(top = 10.dp), color = colors.rule)
      Row(
        Modifier.padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          Modifier.weight(1f).heightIn(min = 52.dp)
            .clickable(role = Role.Button, onClickLabel = "Station details", onClick = onPeek),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          // This plate lives inside the pager, a lazy layout. The shared art stays on
          // the mini player, which is outside the list, and travels into the Desk.
          StationPlate(station, 44.dp)
          Column {
            Text(station.name, color = colors.bone, style = MaterialTheme.typography.titleSmall,
              maxLines = 2, overflow = TextOverflow.Ellipsis)
            val details = (listOfNotNull(station.language?.substringBefore(',')?.trim()) + station.resolvedTags)
              .filter(String::isNotBlank).distinct().take(3).joinToString(" · ")
            if (details.isNotEmpty()) {
              Text(details, color = colors.dust, style = MaterialTheme.typography.bodySmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
          }
        }
        PlaySeal(station.name, signal, stampProgress, roomHasStation, onPlay)
      }
    }
  }
}

@Composable
private fun PlaceClock(sky: SolarSkyInfo, modifier: Modifier = Modifier) {
  val colors = LocalElsewhereColors.current
  BoxWithConstraints(modifier.fillMaxWidth().heightIn(min = 162.dp)) {
    val available = with(LocalDensity.current) { maxWidth.toSp().value }
    val clockSize = (available / 3.05f).coerceIn(11f, 78f)
    Column {
      Box(
        Modifier.drawBehind {
          val y = size.height * 0.52f
          drawLine(colors.ink.copy(alpha = 0.26f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
        },
      ) {
        Text(
          sky.clock,
          style = MaterialTheme.typography.bodyLarge.copy(fontFamily = com.elsewheremusic.app.ui.theme.SchibstedGroteskFamily),
          color = colors.bone,
          fontSize = clockSize.sp,
          lineHeight = (clockSize * 1.04f).sp,
          letterSpacing = (-0.05).em,
          softWrap = false,
          modifier = Modifier.semantics { contentDescription = "Local time ${sky.clock}" },
        )
      }
      SectionLabel("${sky.bucket.label} · ${sky.bucket.phrase}", color = colors.hourColor(sky.bucket))
    }
  }
}

internal val HourBucket.phrase: String
  get() = when (this) {
    HourBucket.DAWN -> "Sun just up"
    HourBucket.MIDDAY -> "Sun high"
    HourBucket.DUSK -> "Light going"
    HourBucket.NIGHT -> "Small hours"
  }

internal fun Station.localDateLabel(now: Instant): String? {
  val lon = longitude ?: return null
  val zone = StationTimeZone.resolve(countryCode, lon) ?: ZoneOffset.ofTotalSeconds(
    ((lon / 15.0) * 3600.0).roundToInt().coerceIn(-43200, 50400),
  )
  return now.atZone(zone).format(java.time.format.DateTimeFormatter.ofPattern("EEE d MMM", java.util.Locale.getDefault()))
}

internal fun Station.offsetAt(now: Instant): String? {
  val lon = longitude ?: return null
  val zone = StationTimeZone.resolve(countryCode, lon) ?: ZoneOffset.ofTotalSeconds(
    ((lon / 15.0) * 3600.0).roundToInt().coerceIn(-43200, 50400),
  )
  val offset = zone.rules.getOffset(now)
  return if (offset == ZoneOffset.UTC) "UTC±00:00" else "UTC${offset.id}"
}

@Composable
private fun PlaySeal(name: String, signal: SignalState, progress: Float, roomHasStation: Boolean, onPlay: () -> Unit) {
  val colors = LocalElsewhereColors.current
  val reduced = LocalReducedMotion.current
  val buffering = signal == SignalState.BUFFERING
  val glyph = if (roomHasStation) colors.bone else colors.onLacquer
  val label = when (signal) {
    SignalState.LIVE -> "Pause $name"
    SignalState.BUFFERING -> "Tuning $name"
    SignalState.ERROR -> "Retry $name"
    SignalState.PAUSED -> "Resume $name"
    SignalState.IDLE -> "Listen to $name"
  }
  val tuningAngle = if (buffering && !reduced) {
    val transition = rememberInfiniteTransition(label = "hallSealTuning")
    val a by transition.animateFloat(
      initialValue = 0f,
      targetValue = 360f,
      animationSpec = infiniteRepeatable(tween(1000, easing = LinearEasing), RepeatMode.Restart),
      label = "hallSealAngle",
    )
    a
  } else {
    -90f
  }
  val dotPhase = if (buffering && !reduced) {
    val transition = rememberInfiniteTransition(label = "hallSealDots")
    val p by transition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
      label = "hallSealDotPhase",
    )
    p
  } else {
    0f
  }
  Canvas(
    Modifier.size(52.dp).clickable(enabled = !buffering, role = Role.Button, onClick = onPlay)
      .semantics { contentDescription = label },
  ) {
    val r = size.minDimension / 2f
    // One red object per view: the mini player owns the lacquer while anything is on.
    if (roomHasStation) {
      drawCircle(colors.foilLine, radius = r * 0.91f, style = Stroke(1.5.dp.toPx()))
    } else {
      drawCircle(colors.lacquer, radius = r * 0.91f)
    }
    drawCircle(colors.ink.copy(alpha = 0.30f), radius = r * 0.79f, style = Stroke(2.dp.toPx()))
    drawCircle(glyph.copy(alpha = 0.23f), radius = r * 0.70f, style = Stroke(1.dp.toPx()))
    if (buffering) {
      val inset = 1.dp.toPx()
      drawArc(colors.foil, tuningAngle, 110f, false,
        topLeft = Offset(inset, inset),
        size = Size(size.width - 2 * inset, size.height - 2 * inset),
        style = Stroke(2.dp.toPx()))
    } else if (progress > 0f) {
      val inset = 1.dp.toPx()
      drawArc(colors.foil, -90f, progress * 360f, false,
        topLeft = Offset(inset, inset),
        size = Size(size.width - 2 * inset, size.height - 2 * inset),
        style = Stroke(1.5.dp.toPx()))
    }
    if (buffering) {
      listOf(-0.25f, 0f, 0.25f).forEachIndexed { idx, x ->
        val wave = if (reduced) 1f else {
          val off = ((dotPhase - idx * 0.22f) % 1f + 1f) % 1f
          0.42f + 0.58f * ((kotlin.math.sin(off * 2.0 * kotlin.math.PI) + 1.0) / 2.0).toFloat()
        }
        drawCircle(
          glyph.copy(alpha = wave),
          radius = 1.6.dp.toPx() * (0.85f + 0.2f * wave),
          center = center + Offset(r * x, 0f),
        )
      }
    } else if (signal == SignalState.LIVE) {
      for (x in listOf(-0.15f, 0.15f)) {
        drawLine(glyph, center + Offset(r * x, -r * 0.27f), center + Offset(r * x, r * 0.27f), 3.dp.toPx())
      }
    } else {
      val triangle = Path().apply {
        moveTo(center.x - r * 0.16f, center.y - r * 0.29f)
        lineTo(center.x + r * 0.32f, center.y)
        lineTo(center.x - r * 0.16f, center.y + r * 0.29f)
        close()
      }
      drawPath(triangle, glyph)
    }
  }
}

private val buildings = listOf(
  Triple(0, 14, 174), Triple(14, 22, 166), Triple(22, 34, 174), Triple(34, 40, 158),
  Triple(40, 46, 150), Triple(46, 52, 158), Triple(52, 70, 172), Triple(70, 84, 162),
  Triple(84, 98, 172), Triple(98, 101, 146), Triple(101, 104, 138), Triple(104, 108, 146),
  Triple(108, 128, 172), Triple(128, 146, 164), Triple(146, 156, 172), Triple(156, 170, 156),
  Triple(170, 192, 172), Triple(192, 204, 166), Triple(204, 220, 172), Triple(220, 230, 160),
  Triple(230, 248, 172), Triple(248, 256, 152), Triple(256, 270, 172), Triple(270, 290, 165),
  Triple(290, 310, 172), Triple(310, 322, 168), Triple(322, 330, 158), Triple(330, 356, 172),
)

@Composable
private fun PlaceSky(sky: SolarSkyInfo, modifier: Modifier) {
  val colors = LocalElsewhereColors.current
  val tint = colors.hourColor(sky.bucket)
  val silhouette = lerp(colors.ink, colors.bone, if (colors.isDark) 0.02f else 0.76f)
  Box(modifier.drawWithCache {
    val sx = size.width / 356f
    val sy = size.height / 200f
    fun point(x: Float, y: Float) = Offset(x * sx, y * sy)
    val horizon = 186f * sy
    val x = when (sky.bucket) {
      HourBucket.DAWN -> 272f
      HourBucket.MIDDAY -> 288f
      HourBucket.DUSK -> 252f
      HourBucket.NIGHT -> 288f
    }
    val y = when (sky.bucket) {
      HourBucket.DAWN -> 188f
      HourBucket.MIDDAY -> 68f
      HourBucket.DUSK -> 184f
      HourBucket.NIGHT -> 66f
    }
    val body = point(x, y)
    val bodyScale = minOf(sx, sy)
    val radius = when (sky.bucket) {
      HourBucket.DAWN -> 30f
      HourBucket.DUSK -> 40f
      else -> 17f
    } * bodyScale
    val glow = Brush.radialGradient(
      listOf(tint.copy(alpha = if (colors.isDark) 0.43f else 0.24f), tint.copy(alpha = 0f)),
      center = body,
      radius = size.width * 0.70f,
    )
    val skyline = Path().apply {
      moveTo(0f, horizon)
      buildings.forEach { (left, right, top) ->
        lineTo(left * sx, top * sy)
        lineTo(right * sx, top * sy)
      }
      lineTo(size.width, horizon)
      close()
    }
    val moon = if (sky.bucket == HourBucket.NIGHT) {
      val disk = Path().apply { addOval(Rect(body, radius)) }
      val cut = Path().apply {
        addOval(Rect(body + Offset(8f * sx, -6f * sy), radius * 0.82f))
      }
      Path.combine(PathOperation.Difference, disk, cut)
    } else null
    val halo = Brush.radialGradient(
      listOf(tint.copy(alpha = if (colors.isDark) 0.34f else 0.2f), tint.copy(alpha = 0f)),
      center = body,
      radius = radius * 3.6f,
    )
    // Lit from the upper left: a pale core falling to the hour colour, so the disc reads as a lamp, not a sticker.
    val lit = lerp(tint, Color.White, if (colors.isDark) 0.62f else 0.35f)
    val discBrush = Brush.radialGradient(
      0f to lit,
      0.55f to tint,
      1f to lerp(tint, colors.ink, 0.35f),
      center = body + Offset(-radius * 0.28f, -radius * 0.3f),
      radius = radius * 1.35f,
    )
    onDrawBehind {
      drawRect(glow)
      drawCircle(halo, radius * 3.6f, body)
      clipRect(bottom = horizon) {
        if (moon != null) {
          drawCircle(tint.copy(alpha = 0.10f), radius, body)
          drawCircle(tint.copy(alpha = 0.28f), radius, body, style = Stroke(0.75.dp.toPx()))
          drawPath(moon, tint)
          drawCircle(tint.copy(alpha = 0.22f), radius * 2.1f, body, style = Stroke(0.75.dp.toPx()))
          for ((starX, starY) in listOf(196f to 34f, 230f to 88f, 330f to 104f, 250f to 22f, 168f to 96f, 320f to 20f)) {
            drawCircle(colors.bone.copy(alpha = 0.72f), radius = 1.1.dp.toPx(), center = point(starX, starY))
          }
        } else {
          drawCircle(discBrush, radius, body)
          if (sky.bucket == HourBucket.DUSK) {
            val cutout = Path().apply { addOval(Rect(body, radius)) }
            clipPath(cutout) {
              for (band in 0..2) {
                val stripe = y - 14f + band * 7f
                drawLine(colors.leather, point(x - 40f, stripe), point(x + 40f, stripe), 1.5.dp.toPx())
              }
            }
          } else {
            drawCircle(tint.copy(alpha = 0.34f), radius * 1.5f, body, style = Stroke(0.75.dp.toPx()))
            // Dial ticks, like an instrument bezel: every 15 degrees, longer on the quarters.
            for (i in 0 until 24) {
              val a = Math.toRadians(i * 15.0)
              val long = i % 6 == 0
              val r1 = radius * 2.0f
              val r2 = r1 + radius * (if (long) 0.34f else 0.16f)
              drawLine(
                tint.copy(alpha = if (long) 0.5f else 0.28f),
                body + Offset((Math.cos(a) * r1).toFloat(), (Math.sin(a) * r1).toFloat()),
                body + Offset((Math.cos(a) * r2).toFloat(), (Math.sin(a) * r2).toFloat()),
                0.75.dp.toPx(),
              )
            }
          }
        }
      }
      drawPath(skyline, silhouette)
      if (moon != null) {
        for ((windowX, windowY) in listOf(38f to 162f, 100f to 151f, 160f to 162f, 251f to 160f, 325f to 164f)) {
          drawRect(tint.copy(alpha = 0.76f), point(windowX, windowY), Size(2 * sx, 2 * sy))
        }
      }
      drawLine(tint.copy(alpha = 0.53f), Offset(0f, horizon), Offset(size.width, horizon), 1.dp.toPx())
    }
  })
}
