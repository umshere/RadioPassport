package com.elsewheremusic.app.ui.night.passport

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.drawText
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.elsewheremusic.app.data.StampedStationRecord
import com.elsewheremusic.app.ui.night.LocalReducedMotion
import com.elsewheremusic.app.ui.night.SectionLabel
import com.elsewheremusic.app.ui.night.SettleEasing
import com.elsewheremusic.app.ui.night.foilText
import com.elsewheremusic.app.ui.theme.ElsewherePalette
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors
import com.elsewheremusic.app.ui.theme.NewsreaderFamily
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal enum class StampShape { Round, Rect, Oval }

internal val stampRotations = floatArrayOf(-6f, 4f, -3f, 7f, -8f, 2f, 5f, -4f)
private val easeOut = androidx.compose.animation.core.CubicBezierEasing(0f, 0f, 0.2f, 1f)
private const val RestAlpha = 0.92f

internal fun formatStampDate(raw: String): String? {
  val trimmed = raw.trim()
  if (trimmed.isEmpty()) return null
  val parsed = runCatching { LocalDate.parse(trimmed.take(10)) }.getOrNull()
  return if (parsed != null) {
    parsed.format(DateTimeFormatter.ofPattern("EEE d MMM uuuu", Locale.getDefault()))
  } else {
    trimmed
  }
}

internal fun stampCountryLine(countryCode: String?, country: String): String {
  val code = countryCode?.trim()?.takeIf { it.length == 2 }?.uppercase(Locale.ROOT)
  val name = country.trim().takeIf { it.isNotBlank() }
  return when {
    code != null && name != null -> "$code · $name"
    name != null -> name
    code != null -> code
    else -> "No country reported"
  }
}

private fun faceFor(index: Int, count: Int, colors: ElsewherePalette): Triple<StampShape, Float, Color> {
  val age = (count - 1 - index).coerceAtLeast(0)
  val shape = when (age % 3) {
    0 -> StampShape.Round
    1 -> StampShape.Rect
    else -> StampShape.Oval
  }
  val ink = if (colors.isDark) {
    when (age % 3) {
      0 -> colors.foil
      1 -> colors.lacquerText
      else -> colors.ether
    }
  } else {
    when (age % 3) {
      0 -> colors.passportInk0
      1 -> colors.passportInk2
      else -> colors.passportInk1
    }
  }
  return Triple(shape, stampRotations[age % stampRotations.size], ink)
}

@Composable
internal fun StampCell(
  record: StampedStationRecord,
  index: Int,
  count: Int,
  landing: Boolean,
  fresh: Boolean,
  listeningLabel: String?,
  onOpen: () -> Unit,
  onLandingStart: () -> Unit,
  onLandingFinished: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = LocalElsewhereColors.current
  val labelInk = if (colors.isDark) colors.foilText else colors.passportInk2
  val bodyInk = if (colors.isDark) colors.dust else colors.passportInk1
  val reduced = LocalReducedMotion.current
  val station = record.station
  val city = station.primaryCity.ifBlank { "Elsewhere" }
  val country = stampCountryLine(station.countryCode, station.country)
  val stationName = station.name.ifBlank { "No name reported" }
  val date = remember(record.stampedAt) { formatStampDate(record.stampedAt) }
  val fact = record.postcardFact?.trim()?.takeIf { it.isNotEmpty() }
  val (shape, rotation, ink) = faceFor(index, count, colors)
  val nudgeX = if (index % 2 == 0) -2.dp else 2.dp
  val nudgeY = if (index % 3 == 0) 1.dp else (-1).dp
  val description = remember(city, country, stationName, date, fact, fresh, listeningLabel) {
    buildString {
      if (fresh) append("New stamp. ")
      append("Stamp for ")
      append(city)
      append(", ")
      append(country)
      append(", ")
      append(stationName)
      if (date != null) append(", ").append(date)
      if (fact != null) append(". Notebook: ").append(fact)
      if (listeningLabel != null) append(". ").append(listeningLabel)
    }
  }
  val interaction = remember { MutableInteractionSource() }
  val pressed by interaction.collectIsPressedAsState()
  val press = animateFloatAsState(
    targetValue = if (pressed && !reduced && !landing) 0.98f else 1f,
    animationSpec = if (reduced) snap() else tween(180, easing = SettleEasing),
    label = "stampPress",
  )
  val travel = landing && !reduced
  val scale = remember { Animatable(if (travel) 1.9f else 1f) }
  val extraRot = remember { Animatable(if (travel) -14f else 0f) }
  val fade = remember { Animatable(if (travel) 0f else RestAlpha) }
  val ring = remember { Animatable(0f) }

  LaunchedEffect(landing, reduced) {
    if (!landing) {
      scale.snapTo(1f)
      extraRot.snapTo(0f)
      fade.snapTo(RestAlpha)
      ring.snapTo(0f)
      return@LaunchedEffect
    }
    onLandingStart()
    if (reduced) {
      scale.snapTo(1f)
      extraRot.snapTo(0f)
      fade.snapTo(RestAlpha)
      ring.snapTo(0f)
      onLandingFinished()
      return@LaunchedEffect
    }
    scale.snapTo(1.9f)
    extraRot.snapTo(-14f)
    fade.snapTo(0f)
    ring.snapTo(0f)
    coroutineScope {
      launch {
        scale.animateTo(
          1f,
          keyframes {
            durationMillis = 560
            1.9f at 0 using SettleEasing
            0.94f at 308 using SettleEasing
            1.03f at 420 using SettleEasing
            1f at 560 using SettleEasing
          },
        )
      }
      launch {
        extraRot.animateTo(
          0f,
          keyframes {
            durationMillis = 560
            -14f at 0 using SettleEasing
            1f at 308 using SettleEasing
            0f at 420 using SettleEasing
            0f at 560 using SettleEasing
          },
        )
      }
      launch {
        fade.animateTo(
          RestAlpha,
          keyframes {
            durationMillis = 560
            0f at 0 using SettleEasing
            0.95f at 308 using SettleEasing
            RestAlpha at 560 using SettleEasing
          },
        )
      }
      launch {
        delay(300)
        ring.animateTo(1f, tween(700, easing = easeOut))
      }
    }
    onLandingFinished()
  }

  Column(
    modifier
      .fillMaxWidth()
      .zIndex(if (landing) 1f else 0f)
      .clickable(
        interactionSource = interaction,
        indication = null,
        role = Role.Button,
        onClickLabel = "Open the station slip",
        onClick = onOpen,
      )
      .semantics { contentDescription = description }
      .padding(horizontal = 4.dp, vertical = 6.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    if (fresh || listeningLabel != null) {
      Row(Modifier.fillMaxWidth().padding(bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        if (listeningLabel != null) {
          SectionLabel(
            listeningLabel,
            modifier = Modifier.weight(1f).clearAndSetSemantics {},
            color = labelInk,
          )
        } else {
          Box(Modifier.weight(1f))
        }
        if (fresh) {
          SectionLabel("New", modifier = Modifier.clearAndSetSemantics {}, color = labelInk)
        }
      }
    }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
      BoxWithStamp(
        shape = shape,
        ink = ink,
        city = city,
        country = country.uppercase(Locale.getDefault()),
        stationName = stationName.uppercase(Locale.getDefault()),
        date = date?.uppercase(Locale.getDefault()),
        seed = station.uuid.hashCode(),
        ring = ring,
        modifier = Modifier.graphicsLayer {
          val p = press.value
          scaleX = scale.value * p
          scaleY = scale.value * p
          rotationZ = rotation + extraRot.value
          translationX = nudgeX.toPx()
          translationY = nudgeY.toPx()
          alpha = fade.value
        },
      )
    }
    if (fact != null) {
      Column(Modifier.fillMaxWidth().padding(top = 6.dp, start = 4.dp, end = 4.dp)) {
        SectionLabel("Notebook", modifier = Modifier.clearAndSetSemantics {}, color = labelInk)
        Text(
          text = fact,
          modifier = Modifier.clearAndSetSemantics {},
          style = MaterialTheme.typography.bodySmall.copy(
            fontFamily = NewsreaderFamily,
            fontStyle = FontStyle.Italic,
            fontSize = 13.sp,
            lineHeight = 17.sp,
          ),
          color = bodyInk,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun BoxWithStamp(
  shape: StampShape,
  ink: Color,
  city: String,
  country: String,
  stationName: String,
  date: String?,
  seed: Int,
  ring: Animatable<Float, AnimationVector1D>,
  modifier: Modifier = Modifier,
) {
  val textMeasurer = rememberTextMeasurer()
  val mono = MaterialTheme.typography.labelLarge.copy(
    color = ink,
    fontSize = 11.sp,
    lineHeight = 13.sp,
    letterSpacing = 0.8.sp,
    textAlign = TextAlign.Center,
  )
  val cityStyle = MaterialTheme.typography.headlineSmall.copy(
    color = ink,
    fontSize = 22.sp,
    lineHeight = 24.sp,
    textAlign = TextAlign.Center,
  )
  val cityStyleSmall = cityStyle.copy(fontSize = 16.sp, lineHeight = 18.sp)
  Box(Modifier.fillMaxWidth().padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
    BoxWithConstraints(Modifier.fillMaxWidth(0.92f)) {
      val width = maxWidth
      val height = when (shape) {
        StampShape.Round -> width
        StampShape.Rect -> width * (116f / 158f)
        StampShape.Oval -> width * (122f / 160f)
      }
      Box(Modifier.size(width, height)) {
        Canvas(Modifier.fillMaxSize()) {
          val t = ring.value
          if (t > 0f) {
            val grow = 0.7f + 0.8f * t
            drawCircle(
              color = ink.copy(alpha = 0.5f * (1f - t)),
              radius = size.minDimension * 0.46f * grow,
              style = Stroke(width = 2.dp.toPx()),
            )
          }
        }
        Canvas(Modifier.fillMaxSize().then(modifier)) {
          drawRoughStamp(
            shape = shape,
            ink = ink,
            seed = seed,
            textMeasurer = textMeasurer,
            mono = mono,
            cityStyle = cityStyle,
            cityStyleSmall = cityStyleSmall,
            city = city,
            country = country,
            stationName = stationName,
            date = date,
          )
        }
      }
    }
  }
}

private fun DrawScope.drawRoughStamp(
  shape: StampShape,
  ink: Color,
  seed: Int,
  textMeasurer: TextMeasurer,
  mono: TextStyle,
  cityStyle: TextStyle,
  cityStyleSmall: TextStyle,
  city: String,
  country: String,
  stationName: String,
  date: String?,
) {
  val outer = stampPath(shape, size.width, size.height, inset = 2.dp.toPx(), seed = seed, wobble = 0.028f)
  val inner = stampPath(shape, size.width, size.height, inset = 6.dp.toPx(), seed = seed + 19, wobble = 0.02f)
  val stain = stampPath(shape, size.width, size.height, inset = 1.dp.toPx(), seed = seed + 5, wobble = 0.04f)
  drawPath(stain, color = ink.copy(alpha = 0.12f), style = Stroke(width = 7.dp.toPx()))
  translate(left = 0.9.dp.toPx(), top = 0.55.dp.toPx()) {
    drawPath(outer, color = ink.copy(alpha = 0.22f), style = Stroke(width = 3.4.dp.toPx()))
  }
  drawPath(inner, color = ink.copy(alpha = 0.07f))
  drawPath(outer, color = ink, style = Stroke(width = 2.2.dp.toPx()))
  drawPath(inner, color = ink.copy(alpha = 0.85f), style = Stroke(width = 1.1.dp.toPx()))
  repeat(8) { i ->
    val angle = (noise(seed, 80 + i) * 0.5f + 0.5f) * (PI.toFloat() * 2f)
    val reach = size.minDimension * (0.42f + noise(seed, 120 + i) * 0.05f)
    val radius = (0.7f + noise(seed, 160 + i) * 0.5f).coerceAtLeast(0.4f) * 1.1.dp.toPx()
    drawCircle(
      color = ink.copy(alpha = 0.35f + noise(seed, 200 + i) * 0.15f),
      radius = radius,
      center = Offset(
        size.width / 2f + cos(angle) * reach,
        size.height / 2f + sin(angle) * reach * if (shape == StampShape.Rect) 0.72f else 1f,
      ),
    )
  }

  val pad = 12.dp.toPx()
  val innerWidth = (size.width - pad * 2f).toInt().coerceAtLeast(1)
  val gap = 3.dp.toPx()
  fun measure(text: String, style: TextStyle, lines: Int) = textMeasurer.measure(
    text = AnnotatedString(text),
    style = style,
    overflow = TextOverflow.Ellipsis,
    maxLines = lines,
    constraints = Constraints(maxWidth = innerWidth),
  )
  val countryLayout = measure(country, mono, 2)
  var cityLayout = measure(city, cityStyle, 2)
  val stationLayout = measure(stationName, mono, 2)
  val dateLayout = date?.let { measure(it, mono, 1) }
  val ruleGap = if (dateLayout != null) 4.dp.toPx() else 0f
  fun stackHeight(cityBlock: TextLayoutResult) =
    countryLayout.size.height + gap + cityBlock.size.height + gap + stationLayout.size.height +
      (dateLayout?.let { ruleGap + 3.dp.toPx() + it.size.height } ?: 0f)
  if (stackHeight(cityLayout) > size.height - pad) {
    cityLayout = measure(city, cityStyleSmall, 2)
  }
  var y = (size.height - stackHeight(cityLayout)) / 2f
  fun drawInk(layout: TextLayoutResult, top: Float) {
    val origin = Offset(pad, top)
    drawText(layout, color = ink.copy(alpha = 0.32f), topLeft = origin + Offset(0.7f, 0.45f))
    drawText(layout, color = ink, topLeft = origin)
  }
  drawInk(countryLayout, y)
  y += countryLayout.size.height + gap
  drawInk(cityLayout, y)
  y += cityLayout.size.height + gap
  drawInk(stationLayout, y)
  if (dateLayout != null) {
    y += stationLayout.size.height + ruleGap
    val rule = innerWidth * 0.62f
    val ruleStart = Offset((size.width - rule) / 2f, y)
    val ruleEnd = Offset((size.width + rule) / 2f, y)
    drawLine(color = ink.copy(alpha = 0.8f), start = ruleStart, end = ruleEnd, strokeWidth = 1.dp.toPx())
    val bleed = Offset(0.7.dp.toPx(), 1.1.dp.toPx())
    drawLine(
      color = ink.copy(alpha = 0.28f),
      start = ruleStart + bleed,
      end = ruleEnd + bleed,
      strokeWidth = 1.dp.toPx(),
    )
    drawInk(dateLayout, y + 3.dp.toPx())
  }
}

private fun stampPath(shape: StampShape, width: Float, height: Float, inset: Float, seed: Int, wobble: Float): Path {
  return if (shape == StampShape.Rect) {
    roughRect(width, height, inset, seed, wobble)
  } else {
    roughOval(width, height, inset, seed, wobble)
  }
}

private fun roughOval(width: Float, height: Float, inset: Float, seed: Int, wobble: Float): Path {
  val path = Path()
  val cx = width / 2f
  val cy = height / 2f
  val rx = (width / 2f - inset).coerceAtLeast(1f)
  val ry = (height / 2f - inset).coerceAtLeast(1f)
  val steps = 52
  for (i in 0..steps) {
    val angle = i / steps.toFloat() * (PI.toFloat() * 2f)
    val j = 1f + noise(seed, i) * wobble
    val x = cx + cos(angle) * rx * j
    val y = cy + sin(angle) * ry * (1f + noise(seed, i + 7) * wobble)
    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
  }
  path.close()
  return path
}

private fun roughRect(width: Float, height: Float, inset: Float, seed: Int, wobble: Float): Path {
  val path = Path()
  if (width <= inset * 2f || height <= inset * 2f) return path
  val left = inset
  val top = inset
  val right = width - inset
  val bottom = height - inset
  val amp = min(width, height) * wobble
  val perEdge = 7
  fun edge(x0: Float, y0: Float, x1: Float, y1: Float, nx: Float, ny: Float, edgeIndex: Int) {
    for (step in 0..perEdge) {
      val t = step / perEdge.toFloat()
      val n = noise(seed, edgeIndex * 20 + step) * amp
      val x = x0 + (x1 - x0) * t + nx * n
      val y = y0 + (y1 - y0) * t + ny * n
      if (edgeIndex == 0 && step == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
  }
  edge(left, top, right, top, 0f, -1f, 0)
  edge(right, top, right, bottom, 1f, 0f, 1)
  edge(right, bottom, left, bottom, 0f, 1f, 2)
  edge(left, bottom, left, top, -1f, 0f, 3)
  path.close()
  return path
}

private fun noise(seed: Int, index: Int): Float {
  var n = seed xor (index * 0x5bd1e995)
  n = n xor (n ushr 13)
  n *= 0x5bd1e995
  n = n xor (n ushr 15)
  return ((n and 0xFFFF) / 65535f) * 2f - 1f
}
