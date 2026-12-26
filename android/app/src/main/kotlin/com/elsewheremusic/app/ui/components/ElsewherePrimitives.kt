package com.elsewheremusic.app.ui.components

import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.State
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import coil.compose.SubcomposeAsyncImage
import com.elsewheremusic.app.R
import com.elsewheremusic.app.audio.RoomState
import com.elsewheremusic.app.audio.SignalState
import com.elsewheremusic.app.data.HourBucket
import com.elsewheremusic.app.data.SolarSkyInfo
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.ui.theme.AzeretMonoFamily
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors
import com.elsewheremusic.app.ui.theme.NewsreaderFamily
import com.elsewheremusic.app.ui.theme.solarSignalBrush
import com.elsewheremusic.app.ui.theme.solarSignalStops
import com.elsewheremusic.app.ui.night.desk.CheckStampIcon

@Composable
fun ElsewhereSeal(size: Dp = 22.dp, modifier: Modifier = Modifier) {
  val ew = LocalElsewhereColors.current
  Box(
    modifier = modifier
      .size(size)
      .clip(CircleShape)
      .border(1.5.dp, ew.foil, CircleShape)
      .padding(3.dp)
      .clip(CircleShape)
      .background(ew.lacquer),
  )
}

private const val SOLARI_DRUM = " ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789.,:;!?-'’&()"
private const val SOLARI_MAX_SPIN = 7
private const val SOLARI_FLIP_MS = 60L
private const val SOLARI_STAGGER_MS = 35L

private fun solariIndex(ch: Char): Int {
  val idx = SOLARI_DRUM.indexOf(ch.uppercaseChar())
  return if (idx < 0) 0 else idx
}

@Composable
fun FlipBoard(
  text: String,
  modifier: Modifier = Modifier,
  cellWidth: Dp = 18.dp,
  cellHeight: Dp = 26.dp,
  fontSize: TextUnit = 15.sp,
  textColor: Color = LocalElsewhereColors.current.bone,
  borderColor: Color = LocalElsewhereColors.current.rule,
  tileBg: Color = LocalElsewhereColors.current.ink.copy(alpha = 0.78f),
  maxChars: Int = 20,
  animate: Boolean = false,
) {
  val ew = LocalElsewhereColors.current
  val normalized = text.trim().uppercase().take(maxChars)
  var displayed by remember { mutableStateOf(normalized) }

  if (animate) {
    LaunchedEffect(normalized) {
      val prev = displayed
      if (prev == normalized) return@LaunchedEffect
      val width = maxOf(prev.length, normalized.length, 1)
      val fromPadded = prev.padEnd(width, ' ')
      val toPadded = normalized.padEnd(width, ' ')
      val stepsPerCol = IntArray(width)
      val startMsPerCol = LongArray(width)
      val startIdxPerCol = IntArray(width)
      var totalDurationMs = 0L

      for (i in 0 until width) {
        val f = fromPadded[i]
        val t = toPadded[i]
        val dist = (solariIndex(t) - solariIndex(f) + SOLARI_DRUM.length) % SOLARI_DRUM.length
        val steps = if (f == t) 0 else dist.coerceIn(1, SOLARI_MAX_SPIN)
        stepsPerCol[i] = steps
        startMsPerCol[i] = i * SOLARI_STAGGER_MS
        startIdxPerCol[i] = (solariIndex(t) - steps + SOLARI_DRUM.length) % SOLARI_DRUM.length
        if (steps > 0) {
          totalDurationMs = maxOf(totalDurationMs, startMsPerCol[i] + steps * SOLARI_FLIP_MS)
        }
      }

      if (totalDurationMs > 0L) {
        val t0 = System.currentTimeMillis()
        while (true) {
          val elapsed = System.currentTimeMillis() - t0
          val chars = CharArray(width) { col ->
            val steps = stepsPerCol[col]
            if (steps == 0) {
              toPadded[col]
            } else {
              val colElapsed = elapsed - startMsPerCol[col]
              if (colElapsed <= 0L) {
                fromPadded[col]
              } else {
                val stepped = (colElapsed / SOLARI_FLIP_MS).toInt()
                if (stepped >= steps) {
                  toPadded[col]
                } else {
                  SOLARI_DRUM[(startIdxPerCol[col] + stepped) % SOLARI_DRUM.length]
                }
              }
            }
          }
          displayed = String(chars).trimEnd()
          if (elapsed >= totalDurationMs) break
          delay(40L)
        }
      }
      displayed = normalized
    }
  } else {
    displayed = normalized
  }

  Row(
    modifier = modifier,
    horizontalArrangement = Arrangement.spacedBy(2.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    displayed.forEach { ch ->
      if (ch == ' ') {
        Spacer(modifier = Modifier.width(cellWidth * 0.42f))
      } else {
        Box(
          modifier = Modifier
            .size(width = cellWidth, height = cellHeight)
            .background(tileBg)
            .border(1.dp, borderColor),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = ch.toString(),
            fontFamily = AzeretMonoFamily,
            fontSize = fontSize,
            fontWeight = FontWeight.Medium,
            color = textColor,
            maxLines = 1,
          )
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(1.dp)
              .background(ew.rule)
              .align(Alignment.Center),
          )
        }
      }
    }
  }
}

@Composable
fun ElsewhereSky(
  station: Station?,
  roomState: RoomState,
  searchQuery: String,
  keeperNotice: String?,
  onLand: () -> Unit,
  onOpenDesk: () -> Unit,
  onSurpriseMe: () -> Unit,
  onToggleAtmosphere: () -> Unit,
  keeperPokeTick: Int = 0,
  isAskingKeeper: Boolean = false,
  onStartTour: () -> Unit = {},
  onOpenAbout: () -> Unit = {},
  onOpenKeeperSheet: () -> Unit = {},
  onPokeKeeper: () -> Unit = {},
  canResume: Boolean = false,
) {
  val ew = LocalElsewhereColors.current
  val activeStation = roomState.station ?: station
  val isPlayingActive = roomState.station != null &&
    (roomState.signal == SignalState.LIVE || roomState.signal == SignalState.BUFFERING)
  val seeking = searchQuery.trim().length >= 2

  val solar: SolarSkyInfo? = activeStation?.solarSky()
  val skyTint = when (solar?.bucket) {
    HourBucket.DAWN -> ew.hourDawn
    HourBucket.MIDDAY -> ew.hourMidday
    HourBucket.DUSK -> ew.hourDusk
    HourBucket.NIGHT -> ew.hourNight
    null -> ew.foil
  }
  val skyTop = lerp(ew.ink, skyTint, if (solar == null) ew.skyMixLow else ew.skyMix)
  val skyMid = lerp(ew.ink, skyTint, ew.skyMixLow)

  val cityText = activeStation?.primaryCity ?: "Elsewhere"
  val countryText = activeStation?.country?.takeIf { it.isNotBlank() && !it.equals(cityText, ignoreCase = true) }
  val subParts = buildList {
    if (countryText != null) add(countryText)
    if (solar != null) add("${solar.bucket.label} there")
  }

  val keeperPose = resolveKeeperPose(
    isSeeking = seeking,
    isAsking = isAskingKeeper,
    isPlaying = isPlayingActive,
    hasMurmur = !keeperNotice.isNullOrBlank(),
    isDelight = false,
  )

  val keeperSpeech = when {
    seeking -> "Checking the board for “${searchQuery.trim()}”."
    !keeperNotice.isNullOrBlank() -> keeperNotice
    activeStation != null && isPlayingActive -> "It’s ${solar?.clock ?: "live"} in $cityText. Stay a minute and I’ll stamp it."
    else -> "You are not here. Pick a city and press play."
  }

  Box(
    modifier = Modifier
      .fillMaxWidth()
      .background(
        Brush.verticalGradient(
          0.0f to skyTop,
          0.72f to skyMid,
          1.0f to ew.ink,
        ),
      ),
  ) {
    // Atmospheric sky canvas: stars, dotted horizon line, pixel sun/moon.
    Canvas(modifier = Modifier.matchParentSize()) {
      val horizonY = size.height * 0.72f

      // Stars in night, dusk, or unknown skies
      if (solar == null || solar.bucket == HourBucket.NIGHT || solar.bucket == HourBucket.DUSK) {
        val alpha = when (solar?.bucket) {
          HourBucket.NIGHT -> if (ew.isDark) 0.50f else 0.24f
          else -> 0.18f
        }
        val starCoords = listOf(
          0.08f to 0.12f, 0.19f to 0.28f, 0.27f to 0.09f, 0.38f to 0.22f,
          0.49f to 0.14f, 0.61f to 0.31f, 0.72f to 0.11f, 0.83f to 0.25f,
          0.92f to 0.16f, 0.14f to 0.45f, 0.44f to 0.42f, 0.79f to 0.48f,
        )
        starCoords.forEachIndexed { idx, (fx, fy) ->
          val r = if (idx % 3 == 0) 1.5.dp.toPx() else 1.dp.toPx()
          drawCircle(
            color = ew.bone.copy(alpha = alpha),
            radius = r,
            center = Offset(size.width * fx, horizonY * fy),
          )
        }
      }

      // Dotted horizon rule
      drawLine(
        color = ew.rule.copy(alpha = (ew.rule.alpha * 1.8f).coerceAtMost(0.45f)),
        start = Offset(0f, horizonY),
        end = Offset(size.width, horizonY),
        strokeWidth = 1.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 8f), 0f),
      )

      // Pixel-stepped sun or crescent moon in the upper-right sky zone, clear of flaps
      if (solar != null && !seeking) {
        val bodySize = 26.dp.toPx()
        val cx = size.width * (0.58f + solar.bodyX * 0.30f)
        val cy = horizonY * (0.48f - solar.bodyY * 0.28f)
        if (solar.isMoon) {
          drawCircle(
            color = ew.bone.copy(alpha = 0.82f),
            radius = bodySize * 0.46f,
            center = Offset(cx, cy),
          )
          drawCircle(
            color = lerp(skyTop, skyMid, 0.35f),
            radius = bodySize * 0.38f,
            center = Offset(cx + bodySize * 0.22f, cy - bodySize * 0.14f),
          )
        } else {
          // Stepped pixel sun
          val unit = bodySize / 5f
          val left = cx - bodySize / 2f
          val top = cy - bodySize / 2f
          drawRect(
            color = ew.hourDawn,
            topLeft = Offset(left + unit, top),
            size = Size(unit * 3f, bodySize),
          )
          drawRect(
            color = ew.hourDawn,
            topLeft = Offset(left, top + unit),
            size = Size(bodySize, unit * 3f),
          )
          drawRect(
            color = ew.hourMidday.copy(alpha = 0.55f),
            topLeft = Offset(left + unit * 1.5f, top + unit * 1.5f),
            size = Size(unit * 2f, unit * 2f),
          )
        }
      }
    }

    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 0.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      // Sky status header + Day/Night atmosphere toggle
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Box(
            modifier = Modifier
              .size(7.dp)
              .background(if (isPlayingActive) ew.ether else ew.dust),
          )
          Text(
            text = when {
              isPlayingActive -> "ON AIR"
              canResume -> "PAUSED"
              else -> "LEAVING NOW"
            },
            style = MaterialTheme.typography.labelSmall,
            color = if (isPlayingActive) ew.ether else ew.dust,
          )
        }

        Box(
          modifier = Modifier
            .border(1.dp, ew.rule)
            .clickable(onClick = onToggleAtmosphere)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
          Text(
            text = if (ew.isDark) "DAY EDITION" else "NIGHT EDITION",
            style = MaterialTheme.typography.labelSmall,
            color = ew.dust,
          )
        }
      }

      if (seeking) {
        Column(
          modifier = Modifier.padding(bottom = 14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FlipBoard(
            text = searchQuery.trim(),
            cellWidth = 18.dp,
            cellHeight = 26.dp,
            fontSize = 14.sp,
            textColor = ew.bone,
            borderColor = ew.rule,
            maxChars = 16,
          )
          Text(
            text = keeperSpeech,
            fontFamily = NewsreaderFamily,
            fontStyle = FontStyle.Italic,
            fontSize = 15.sp,
            color = ew.dust,
          )
        }
      } else {
        // Clock flap or honest unknown-hour copy
        if (solar != null) {
          FlipBoard(
            text = solar.clock,
            cellWidth = 22.dp,
            cellHeight = 32.dp,
            fontSize = 18.sp,
            textColor = ew.bone,
            borderColor = ew.rule,
            maxChars = 5,
            animate = true,
          )
        } else {
          Text(
            text = "HOUR UNKNOWN",
            style = MaterialTheme.typography.labelSmall,
            color = ew.dust,
          )
        }

        // City display: split-flap for <=13 chars (fits cleanly on 1080px phone), italic Newsreader otherwise
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
          val cleanCity = cityText.trim()
          if (cleanCity.length <= 13) {
            val dynamicCellWidth = ((maxWidth.value - (cleanCity.length * 2f)) / cleanCity.length.coerceAtLeast(6))
              .coerceIn(19f, 26f).dp
            FlipBoard(
              text = cleanCity,
              cellWidth = dynamicCellWidth,
              cellHeight = 38.dp,
              fontSize = 21.sp,
              textColor = ew.bone,
              borderColor = ew.rule,
              maxChars = 13,
              animate = true,
            )
          } else {
            Text(
              text = cleanCity,
              fontFamily = NewsreaderFamily,
              fontStyle = FontStyle.Italic,
              fontSize = 36.sp,
              lineHeight = 38.sp,
              color = ew.bone,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        Text(
          text = if (canResume && activeStation != null) {
            activeStation.name
          } else {
            subParts.joinToString(" · ").ifBlank { "Live radio from someone else’s now" }
          },
          style = MaterialTheme.typography.bodySmall,
          color = ew.dust,
        )

        if (isPlayingActive && !roomState.nowPlayingTitle.isNullOrBlank()) {
          Text(
            text = roomState.nowPlayingTitle,
            style = MaterialTheme.typography.bodyMedium,
            color = ew.bone,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }

        // Bottom horizon row: Lacquer Land Stamp + Surprise left, Keeper + speech bubble right
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.Bottom,
        ) {
          Column(
            modifier = Modifier
              .weight(1f)
              .padding(bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            if (isPlayingActive) {
              Box(
                modifier = Modifier
                  .border(1.dp, ew.foilLine)
                  .background(ew.ink.copy(alpha = 0.65f))
                  .clickable(onClick = onOpenDesk)
                  .padding(horizontal = 14.dp, vertical = 10.dp),
              ) {
                Text(
                  text = "OPEN THE DESK →",
                  style = MaterialTheme.typography.labelLarge,
                  color = ew.bone,
                )
              }
            } else if (activeStation != null) {
              // The Lacquer Customs Land Stamp (.ew-land)
              Box(
                modifier = Modifier
                  .width(IntrinsicSize.Max)
                  .background(ew.lacquer)
                  .clickable(onClick = onLand)
                  .padding(3.dp),
              ) {
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ew.onLacquer.copy(alpha = 0.6f))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                  verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                  Text(
                    text = "EW · ARRIVAL",
                    fontFamily = AzeretMonoFamily,
                    fontSize = 10.sp,
                    letterSpacing = 1.4.sp,
                    color = ew.onLacquer.copy(alpha = 0.85f),
                  )
                  Text(
                    text = if (canResume) "Resume listening" else "Listen live →",
                    fontFamily = NewsreaderFamily,
                    fontStyle = FontStyle.Italic,
                    fontSize = 20.sp,
                    color = ew.onLacquer,
                  )
                }
              }
            }

            Box(
              modifier = Modifier
                .border(1.dp, ew.rule)
                .clickable(onClick = onSurpriseMe)
                .padding(horizontal = 10.dp, vertical = 7.dp),
            ) {
              Text(
                text = "SURPRISE ME",
                style = MaterialTheme.typography.labelSmall,
                color = ew.dust,
              )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              if (!isPlayingActive) {
                Box(
                  modifier = Modifier
                    .border(1.dp, ew.rule)
                    .clickable(onClick = onStartTour)
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                ) {
                  Text(
                    text = "TOUR",
                    fontFamily = AzeretMonoFamily,
                    fontSize = 9.sp,
                    color = ew.foil,
                  )
                }
              }
              Box(
                modifier = Modifier
                  .border(1.dp, ew.rule)
                  .clickable(onClick = onOpenKeeperSheet)
                  .padding(horizontal = 8.dp, vertical = 5.dp),
              ) {
                Text(
                  text = "ASK KEEPER",
                  fontFamily = AzeretMonoFamily,
                  fontSize = 9.sp,
                  color = ew.dust,
                )
              }
              Box(
                modifier = Modifier
                  .border(1.dp, ew.rule)
                  .clickable(onClick = onOpenAbout)
                  .padding(horizontal = 8.dp, vertical = 5.dp),
              ) {
                Text(
                  text = "GUIDE",
                  fontFamily = AzeretMonoFamily,
                  fontSize = 9.sp,
                  color = ew.dust,
                )
              }
            }
          }

          Spacer(modifier = Modifier.width(10.dp))

          // Keeper standing on the horizon with his speech line (tap bubble to ask, tap Keeper to poke)
          Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Box(
              modifier = Modifier
                .width(164.dp)
                .background(ew.leather.copy(alpha = 0.9f))
                .border(1.dp, ew.foilLine)
                .clickable(onClick = onOpenKeeperSheet)
                .padding(horizontal = 10.dp, vertical = 7.dp),
            ) {
              Text(
                text = keeperSpeech,
                fontFamily = NewsreaderFamily,
                fontStyle = FontStyle.Italic,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = ew.bone,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
              )
            }
            AnimatedKeeper(
              pose = keeperPose,
              size = 86.dp,
              pokeTick = keeperPokeTick,
              showPlate = true,
              onClick = onPokeKeeper,
            )
          }
        }
      }
    }

    // Bottom 1px foil hairline under the sky
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(1.dp)
        .background(ew.foilLine)
        .align(Alignment.BottomCenter),
    )
  }
}

@Composable
fun CompactHourRail(
  selectedHour: HourBucket?,
  onToggleHour: (HourBucket) -> Unit,
  modifier: Modifier = Modifier,
) {
  val ew = LocalElsewhereColors.current
  Box(
    modifier = modifier
      .fillMaxWidth()
      .height(48.dp),
  ) {
    // One 1px foil line linking the four hour stops
    Box(
      modifier = Modifier
        .fillMaxWidth(0.75f)
        .padding(top = 13.dp)
        .height(1.dp)
        .background(ew.foilLine)
        .align(Alignment.TopCenter),
    )

    Row(modifier = Modifier.fillMaxSize()) {
      HourBucket.entries.forEach { bucket ->
        val isSelected = selectedHour == bucket
        val stopHue = when (bucket) {
          HourBucket.DAWN -> ew.hourDawn
          HourBucket.MIDDAY -> ew.hourMidday
          HourBucket.DUSK -> ew.hourDusk
          HourBucket.NIGHT -> ew.hourNight
        }
        Column(
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .clickable { onToggleHour(bucket) }
            .padding(top = 9.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Box(
            modifier = Modifier
              .size(if (isSelected) 9.dp else 7.dp)
              .background(if (isSelected) stopHue else ew.ink)
              .border(1.dp, stopHue),
          )
          Text(
            text = bucket.label.uppercase(),
            fontFamily = AzeretMonoFamily,
            fontSize = 10.sp,
            letterSpacing = 1.4.sp,
            color = if (isSelected) stopHue else ew.dust,
          )
        }
      }
    }
  }
}

@Composable
fun StationPlate(
  faviconUrl: String,
  size: Dp = 44.dp,
  modifier: Modifier = Modifier,
) {
  val ew = LocalElsewhereColors.current
  val fallback: @Composable () -> Unit = {
    Box(
      modifier = Modifier
        .size(size)
        .background(Color(0xFF1A1410))
        .border(1.dp, ew.rule),
      contentAlignment = Alignment.Center,
    ) {
      ElsewhereSeal(size = size * 0.48f)
    }
  }

  if (faviconUrl.isBlank()) {
    Box(modifier = modifier) { fallback() }
  } else {
    SubcomposeAsyncImage(
      model = faviconUrl,
      contentDescription = null,
      contentScale = ContentScale.Crop,
      modifier = modifier
        .size(size)
        .background(Color(0xFF1A1410))
        .border(1.dp, ew.rule),
      loading = { fallback() },
      error = { fallback() },
    )
  }
}

@Composable
fun StampPlayDisc(
  signal: SignalState,
  isStamped: Boolean,
  stampProgress: Float,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val ew = LocalElsewhereColors.current
  val transition = rememberInfiniteTransition(label = "discNeedle")
  val needleAngle by transition.animateFloat(
    initialValue = 0f,
    targetValue = 360f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 4000, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "needleAngle",
  )

  val label = when (signal) {
    SignalState.LIVE -> "Pause"
    SignalState.BUFFERING -> "Tuning"
    else -> "Play"
  }

  Box(
    modifier = modifier
      .size(48.dp)
      .clip(CircleShape)
      .background(if (isStamped) ew.lacquer else ew.ink)
      .border(1.5.dp, ew.foil, CircleShape)
      .clickable(onClick = onClick)
      .semantics { contentDescription = label },
    contentAlignment = Alignment.Center,
  ) {
    // Growing lacquer ink heart over 60 seconds while unstamped
    if (!isStamped && stampProgress > 0f) {
      val fillSize = (8f + stampProgress * 40f).dp
      Box(
        modifier = Modifier
          .size(fillSize)
          .clip(CircleShape)
          .background(ew.lacquer),
      )
    }

    // Rotating rim needle while live
    if (signal == SignalState.LIVE) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        rotate(needleAngle) {
          drawRect(
            color = ew.onLacquer.copy(alpha = 0.85f),
            topLeft = Offset(size.width / 2f - 1.dp.toPx(), 2.dp.toPx()),
            size = Size(2.dp.toPx(), 7.dp.toPx()),
          )
        }
      }
    }

    when (signal) {
      SignalState.BUFFERING -> CircularProgressIndicator(
        modifier = Modifier.size(18.dp),
        strokeWidth = 2.dp,
        color = ew.onLacquer,
      )
      SignalState.LIVE -> Icon(
        imageVector = Icons.Default.Pause,
        contentDescription = null,
        tint = ew.onLacquer,
        modifier = Modifier.size(20.dp),
      )
      else -> Icon(
        imageVector = Icons.Default.PlayArrow,
        contentDescription = null,
        tint = if (isStamped) ew.onLacquer else ew.bone,
        modifier = Modifier.size(22.dp),
      )
    }
  }
}

@Composable
fun StampCountdownRing(
  isStamped: Boolean,
  stampProgress: Float,
  secondsLeft: Int,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val ew = LocalElsewhereColors.current
  Box(
    modifier = modifier
      .size(44.dp)
      .clip(CircleShape)
      .clickable(onClick = onClick)
      .semantics {
        contentDescription = if (isStamped) "Passport stamped" else "Passport stamp in ${secondsLeft}s"
      },
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val strokePx = 2.dp.toPx()
      drawCircle(
        color = ew.ink,
        radius = size.minDimension / 2f - strokePx,
      )
      drawCircle(
        color = if (isStamped) ew.foil else ew.rule,
        style = Stroke(width = strokePx),
      )
      if (!isStamped && stampProgress > 0f) {
        drawArc(
          color = ew.lacquer,
          startAngle = -90f,
          sweepAngle = (stampProgress * 360f).coerceIn(0f, 360f),
          useCenter = false,
          style = Stroke(width = strokePx, cap = StrokeCap.Butt),
        )
      }
    }
    if (isStamped) {
      Box(
        modifier = Modifier
          .size(9.dp)
          .clip(CircleShape)
          .background(ew.lacquer),
      )
    } else {
      Text(
        text = "${secondsLeft}s",
        fontFamily = AzeretMonoFamily,
        fontSize = 10.sp,
        color = ew.foil,
      )
    }
  }
}

@Composable
fun RoomLightOverlay(
  hour: HourBucket?,
  isPlaying: Boolean,
  modifier: Modifier = Modifier,
  reducedMotion: Boolean = false,
  gestureActive: Boolean = false,
  topStage: Boolean = false,
  bandTop: androidx.compose.ui.unit.Dp = (-24).dp,
  bandScale: Float = 1f,
  beamScale: Float = 0.6f,
) {
  val ew = LocalElsewhereColors.current
  val hourTint = when (hour) {
    HourBucket.DAWN -> ew.hourDawn
    HourBucket.MIDDAY -> ew.hourMidday
    HourBucket.DUSK -> ew.hourDusk
    HourBucket.NIGHT -> ew.hourNight
    null -> ew.foil
  }
  // 900 ms, keyed by the hour the caller derived from the current page.
  val tintColor by animateColorAsState(
    targetValue = if (ew.isDark) hourTint else lerp(hourTint, ew.bone, 0.45f),
    animationSpec = if (reducedMotion) snap() else tween(
      durationMillis = 900,
      easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f),
    ),
    label = "hourTint",
  )
  // The band stays upright; the hour only leans the stage a few degrees, as 15-env.css does.
  val targetAngle = when (hour) {
    HourBucket.DAWN -> -4f
    HourBucket.MIDDAY -> 0f
    HourBucket.DUSK -> 4f
    HourBucket.NIGHT -> -2f
    null -> 0f
  }

  // Landing & hour change: the stage light settles into the hour over 1.8s.
  val lean = remember { Animatable(targetAngle + 8f) }
  val bloom = remember { Animatable(1.5f) }
  LaunchedEffect(hour, ew.isDark, reducedMotion) {
    if (reducedMotion) return@LaunchedEffect
    lean.snapTo(targetAngle + 8f)
    bloom.snapTo(1.5f)
    coroutineScope {
      launch { lean.animateTo(targetAngle, tween(durationMillis = 1800, easing = FastOutSlowInEasing)) }
      launch { bloom.animateTo(1f, tween(durationMillis = 1800, easing = FastOutSlowInEasing)) }
    }
  }

  // The band breathes only while a station plays or a gesture runs, and a little
  // quicker while playing. Reduced motion leaves it still. Nothing listens to the audio.
  val awake = !reducedMotion && (isPlaying || gestureActive)
  val live by animateFloatAsState(
    targetValue = if (awake) 1f else 0f,
    animationSpec = if (reducedMotion) snap() else tween(durationMillis = 1600),
    label = "stageLive",
  )
  // No frame is requested once the band has settled. `live` only flips this boolean.
  val moving by remember(awake, reducedMotion) { derivedStateOf { awake || (!reducedMotion && live > 0f) } }
  var sway: State<Float> = remember { mutableFloatStateOf(0f) }
  var beam: State<Float> = remember { mutableFloatStateOf(0f) }
  if (moving) {
    val swayMs = if (isPlaying) 2_600 else 3_600
    val beamMs = if (isPlaying) 4_400 else 5_300
    val motion = rememberInfiniteTransition(label = "stageMotion")
    sway = motion.animateFloat(
      initialValue = -1f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(tween(durationMillis = swayMs, easing = FastOutSlowInEasing), RepeatMode.Reverse),
      label = "sway",
    )
    beam = motion.animateFloat(
      initialValue = -1f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(tween(durationMillis = beamMs, easing = FastOutSlowInEasing), RepeatMode.Reverse),
      label = "beam",
    )
  }

  val tint = ColorFilter.tint(tintColor, BlendMode.SrcIn)
  // Dark 0.20 keeps dust ≥ 4.6:1 on a midday wash at the 1.5 landing bloom, under the 0.55 scrim.
  // topStage is the Hall: the band hangs from the top edge behind the header and the card, at the design's strength.
  val bandAlpha = if (topStage) (if (ew.isDark) 0.36f else 0.22f) * bandScale else if (ew.isDark) 0.20f else 0.11f
  val beamAlpha = if (topStage) (if (ew.isDark) 0.36f else 0.22f) * beamScale else if (ew.isDark) 0.12f else 0.045f

  val angle = { if (reducedMotion) targetAngle else lean.value }
  val intensity = { if (reducedMotion) 1f else bloom.value }
  val liveMotion = { if (reducedMotion) 0f else live }

  Box(modifier = modifier.fillMaxSize()) {
    Image(
      painter = painterResource(R.drawable.env_band_far),
      contentDescription = null,
      contentScale = ContentScale.Crop,
      colorFilter = tint,
      modifier = Modifier
        .fillMaxSize()
        .graphicsLayer {
          compositingStrategy = CompositingStrategy.ModulateAlpha
          alpha = (beamAlpha * intensity() * (1f + 0.35f * beam.value * liveMotion())).coerceIn(0f, 1f)
          rotationZ = angle() + beam.value * liveMotion() * 1.5f
          scaleX = 1.12f
          scaleY = 1.12f
        },
    )
    // Full width. On the Hall it hangs from the top edge; elsewhere it sits low so the list stays readable.
    Image(
      painter = painterResource(R.drawable.env_band_near),
      contentDescription = null,
      contentScale = ContentScale.FillWidth,
      colorFilter = tint,
      modifier = Modifier
        .align(if (topStage) Alignment.TopCenter else Alignment.BottomCenter)
        .fillMaxWidth()
        .aspectRatio(1f)
        .graphicsLayer {
          compositingStrategy = CompositingStrategy.ModulateAlpha
          alpha = (bandAlpha * intensity()).coerceIn(0f, 1f)
          transformOrigin = if (topStage) TransformOrigin(0.5f, 0f) else TransformOrigin(0.5f, 0.82f)
          rotationZ = angle() * 0.35f + sway.value * liveMotion() * 0.9f
          val breathe = (if (topStage) 1.44f else 1.14f) + 0.012f * beam.value * liveMotion()
          scaleX = breathe
          scaleY = breathe
          translationX = (sway.value * liveMotion() * 4f).dp.toPx()
          translationY = if (topStage) bandTop.toPx() else -0.62f * size.height
        },
    )
  }
}

/** Thin 2dp oscilloscope sweep along the MiniPlayer top edge while buffering. */
@Composable
fun SignalReturnBar(
  bucket: HourBucket?,
  active: Boolean,
  reducedMotion: Boolean,
  modifier: Modifier = Modifier,
) {
  val colors = LocalElsewhereColors.current
  val alpha by animateFloatAsState(
    targetValue = if (active) 1f else 0f,
    animationSpec = if (reducedMotion) snap() else tween(260, easing = FastOutSlowInEasing),
    label = "signalReturnAlpha",
  )
  if (alpha <= 0.01f && !active) return
  val sweep = if (!reducedMotion && active) {
    val transition = rememberInfiniteTransition(label = "signalReturnSweep")
    val x by transition.animateFloat(
      initialValue = -0.35f,
      targetValue = 1.0f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 1250, easing = LinearEasing),
        repeatMode = RepeatMode.Restart,
      ),
      label = "signalReturnX",
    )
    x
  } else {
    0.25f
  }
  val (startColor, endColor) = solarSignalStops(bucket, colors.isDark)
  Canvas(
    modifier = modifier
      .height(2.dp)
      .graphicsLayer { this.alpha = alpha },
  ) {
    drawRect(color = colors.rule.copy(alpha = 0.45f))
    val pulseWidth = if (reducedMotion) size.width else size.width * 0.36f
    val left = if (reducedMotion) 0f else sweep * size.width
    drawRect(
      brush = Brush.horizontalGradient(
        0f to Color.Transparent,
        0.3f to startColor,
        0.7f to endColor,
        1f to Color.Transparent,
        startX = left,
        endX = left + pulseWidth,
      ),
      topLeft = Offset(left, 0f),
      size = Size(pulseWidth, size.height),
    )
  }
}

/** Subtle 4s breathing dot beside live station headers. */
@Composable
fun BreathOrb(
  bucket: HourBucket?,
  live: Boolean,
  reducedMotion: Boolean,
  modifier: Modifier = Modifier,
) {
  val colors = LocalElsewhereColors.current
  val (startColor, endColor) = solarSignalStops(bucket, colors.isDark)
  val orbColor = if (live) lerp(startColor, endColor, 0.35f) else colors.dust
  val phase = if (live && !reducedMotion) {
    val transition = rememberInfiniteTransition(label = "breathOrb")
    val p by transition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 4000, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse,
      ),
      label = "breathOrbP",
    )
    p
  } else {
    0.5f
  }
  val orbScale = if (live && !reducedMotion) 0.88f + 0.26f * phase else 1f
  val orbAlpha = if (live && !reducedMotion) 0.52f + 0.48f * phase else if (live) 1f else 0.55f
  Box(
    modifier = modifier
      .size(7.dp)
      .graphicsLayer {
        scaleX = orbScale
        scaleY = orbScale
        alpha = orbAlpha
      }
      .clip(CircleShape)
      .background(orbColor),
  )
}

/** 4 thin vertical bars dancing in the station's bright two-stop solar-hour gradient. */
@Composable
fun LiveLevelBars(
  bucket: HourBucket?,
  playing: Boolean,
  reducedMotion: Boolean,
  modifier: Modifier = Modifier,
) {
  val colors = LocalElsewhereColors.current
  val animate = playing && !reducedMotion
  val heights: List<Float> = if (animate) {
    val transition = rememberInfiniteTransition(label = "liveLevelBars")
    val b0 by transition.animateFloat(0.28f, 0.96f, infiniteRepeatable(tween(520, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "b0")
    val b1 by transition.animateFloat(0.88f, 0.32f, infiniteRepeatable(tween(640, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "b1")
    val b2 by transition.animateFloat(0.38f, 1.0f, infiniteRepeatable(tween(460, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "b2")
    val b3 by transition.animateFloat(0.76f, 0.26f, infiniteRepeatable(tween(590, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "b3")
    listOf(b0, b1, b2, b3)
  } else if (playing) {
    listOf(0.55f, 0.92f, 0.42f, 0.74f)
  } else {
    listOf(0.24f, 0.24f, 0.24f, 0.24f)
  }
  val brush = colors.solarSignalBrush(bucket)
  Canvas(modifier = modifier.size(width = 16.dp, height = 14.dp)) {
    val barWidth = 2.5.dp.toPx()
    val gap = 2.dp.toPx()
    heights.forEachIndexed { idx, frac ->
      val barHeight = (size.height * frac).coerceAtLeast(2.dp.toPx())
      drawRect(
        brush = brush,
        topLeft = Offset(idx * (barWidth + gap), size.height - barHeight),
        size = Size(barWidth, barHeight),
      )
    }
  }
}

/** Heart glyph with squash/rebound spring, lacquer ring burst, and 6 brass rays when kept. */
@Composable
fun LikeBurstGlyph(
  liked: Boolean,
  tint: Color,
  reducedMotion: Boolean,
  modifier: Modifier = Modifier,
  size: Dp = 18.dp,
) {
  val colors = LocalElsewhereColors.current
  val scale = remember { Animatable(1f) }
  val burst = remember { Animatable(0f) }
  var previous by remember { mutableStateOf(liked) }

  LaunchedEffect(liked, reducedMotion) {
    if (liked && !previous && !reducedMotion) {
      burst.snapTo(0f)
      scale.snapTo(0.76f)
      launch { burst.animateTo(1f, tween(480, easing = FastOutSlowInEasing)) }
      scale.animateTo(1.24f, tween(130, easing = FastOutSlowInEasing))
      scale.animateTo(0.96f, tween(110, easing = FastOutSlowInEasing))
      scale.animateTo(1f, tween(120, easing = FastOutSlowInEasing))
    } else if (reducedMotion) {
      scale.snapTo(1f)
      burst.snapTo(0f)
    }
    previous = liked
  }

  Canvas(
    modifier = modifier
      .size(size)
      .graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
      },
  ) {
    val s = this.size.minDimension / 24f
    val b = burst.value
    if (b > 0f && b < 1f) {
      val ringAlpha = (1f - b) * 0.72f
      drawCircle(
        color = colors.lacquer.copy(alpha = ringAlpha),
        radius = (7f + b * 9f) * s,
        center = center,
        style = Stroke(width = 1.4f * s),
      )
      for (i in 0 until 6) {
        val angle = (i * 60.0) * Math.PI / 180.0
        val r0 = (8.5f + b * 5f) * s
        val r1 = (11.5f + b * 7.5f) * s
        drawLine(
          color = colors.foil.copy(alpha = ringAlpha),
          start = Offset(center.x + (kotlin.math.cos(angle) * r0).toFloat(), center.y + (kotlin.math.sin(angle) * r0).toFloat()),
          end = Offset(center.x + (kotlin.math.cos(angle) * r1).toFloat(), center.y + (kotlin.math.sin(angle) * r1).toFloat()),
          strokeWidth = 1.3f * s,
          cap = StrokeCap.Square,
        )
      }
    }
    val heart = androidx.compose.ui.graphics.Path().apply {
      moveTo(12f * s, 20.2f * s)
      cubicTo(5.6f * s, 15.8f * s, 3f * s, 12.1f * s, 3f * s, 8.6f * s)
      cubicTo(3f * s, 5.7f * s, 5.2f * s, 3.8f * s, 7.8f * s, 3.8f * s)
      cubicTo(9.6f * s, 3.8f * s, 11.1f * s, 4.7f * s, 12f * s, 6.2f * s)
      cubicTo(12.9f * s, 4.7f * s, 14.4f * s, 3.8f * s, 16.2f * s, 3.8f * s)
      cubicTo(18.8f * s, 3.8f * s, 21f * s, 5.7f * s, 21f * s, 8.6f * s)
      cubicTo(21f * s, 12.1f * s, 18.4f * s, 15.8f * s, 12f * s, 20.2f * s)
      close()
    }
    if (liked) {
      drawPath(heart, color = tint)
    } else {
      drawPath(heart, color = tint, style = Stroke(width = 1.6f * s, cap = StrokeCap.Square))
    }
  }
}

/** Outlined square button that morphs icon to drawn checkmark and holds [copiedLabel] for 2s. */
@Composable
fun CopyMomentButton(
  label: String,
  copiedLabel: String = "COPIED",
  icon: @Composable (Color) -> Unit,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  compactVertical: Boolean = false,
) {
  val colors = LocalElsewhereColors.current
  val reduced = com.elsewheremusic.app.ui.night.LocalReducedMotion.current
  var copyTick by remember { mutableIntStateOf(0) }
  var copied by remember { mutableStateOf(false) }
  val checkProgress = remember { Animatable(0f) }

  LaunchedEffect(copyTick, reduced) {
    if (copyTick <= 0) return@LaunchedEffect
    copied = true
    if (reduced) {
      checkProgress.snapTo(1f)
    } else {
      checkProgress.snapTo(0f)
      checkProgress.animateTo(1f, tween(240, easing = FastOutSlowInEasing))
    }
    delay(2000L)
    copied = false
    checkProgress.snapTo(0f)
  }

  val tint = if (copied) colors.foil else colors.bone
  val borderColor = if (copied) colors.foil else colors.foilLine
  Box(
    modifier = modifier
      .height(if (compactVertical) 56.dp else 48.dp)
      .background(if (copied) colors.foilWash else Color.Transparent)
      .border(1.dp, borderColor)
      .clickable(role = androidx.compose.ui.semantics.Role.Button) {
        copyTick++
        onClick()
      }
      .padding(horizontal = 10.dp),
    contentAlignment = Alignment.Center,
  ) {
    if (compactVertical) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        if (copied) CheckStampIcon(tint = tint, size = 17.dp, progress = checkProgress.value)
        else icon(tint)
        Text(
          text = if (copied) copiedLabel else label,
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, letterSpacing = 0.8.sp),
          color = tint,
          maxLines = 1,
        )
      }
    } else {
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (copied) CheckStampIcon(tint = tint, size = 17.dp, progress = checkProgress.value)
        else icon(tint)
        Text(
          text = if (copied) copiedLabel else label,
          style = MaterialTheme.typography.labelLarge,
          color = tint,
          maxLines = 1,
        )
      }
    }
  }
}
