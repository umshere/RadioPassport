package com.elsewheremusic.app.ui.night

import android.graphics.RuntimeShader
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elsewheremusic.app.R
import com.elsewheremusic.app.ui.theme.AzeretMonoFamily
import com.elsewheremusic.app.ui.theme.EwHourDuskDark
import com.elsewheremusic.app.ui.theme.EwHourNightDark
import com.elsewheremusic.app.ui.theme.EwLacquer
import com.elsewheremusic.app.ui.theme.EwNightBone
import com.elsewheremusic.app.ui.theme.EwNightDust
import com.elsewheremusic.app.ui.theme.EwNightEther
import com.elsewheremusic.app.ui.theme.EwNightFoil
import com.elsewheremusic.app.ui.theme.EwNightInk
import com.elsewheremusic.app.ui.theme.EwNightLeather
import com.elsewheremusic.app.ui.theme.EwOnLacquer
import com.elsewheremusic.app.ui.theme.NewsreaderFamily
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal const val LAUNCH_SHADER_DURATION_MS = 2250
internal const val LAUNCH_SHADER_REDUCED_DURATION_MS = 800

internal object LaunchShaderSession {
  @Volatile var hasShownInProcess: Boolean = false
}

internal fun shouldShowFirstLaunchShader(
  hasSeenLaunchShader: Boolean,
  isRestoredInstance: Boolean,
  hasShortcutOrDeepLink: Boolean,
): Boolean = !hasSeenLaunchShader && !isRestoredInstance && !hasShortcutOrDeepLink

internal data class LaunchShaderState(
  val ringRadius: Float,
  val ringIntensity: Float,
  val ignitionAlpha: Float,
  val emblemAlpha: Float,
  val emblemScale: Float,
  val wordmarkAlpha: Float,
  val wordmarkOffsetDp: Float,
  val overlayAlpha: Float,
  val overlayScale: Float,
)

private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
  val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
  return t * t * (3f - 2f * t)
}

internal fun launchShaderStateAt(
  progress: Float,
  reducedMotion: Boolean = false,
): LaunchShaderState {
  val p = progress.coerceIn(0f, 1f)
  if (reducedMotion) {
    return LaunchShaderState(
      ringRadius = 0.42f,
      ringIntensity = 0.55f,
      ignitionAlpha = 0.35f,
      emblemAlpha = 1f,
      emblemScale = 1f,
      wordmarkAlpha = smoothstep(0.08f, 0.28f, p),
      wordmarkOffsetDp = 0f,
      overlayAlpha = 1f - smoothstep(0.72f, 1f, p),
      overlayScale = 1f,
    )
  }
  val wordmarkReveal = smoothstep(0.08f, 0.30f, p)
  val fadeOut = smoothstep(0.78f, 1f, p)
  return LaunchShaderState(
    ringRadius = (p - 0.06f).coerceAtLeast(0f) / 0.90f,
    ringIntensity = smoothstep(0.06f, 0.22f, p) * (1f - smoothstep(0.76f, 0.98f, p)),
    ignitionAlpha = smoothstep(0f, 0.14f, p) * (1f - smoothstep(0.30f, 0.54f, p)),
    emblemAlpha = 1f,
    emblemScale = 1f,
    wordmarkAlpha = wordmarkReveal,
    wordmarkOffsetDp = 10f * (1f - wordmarkReveal),
    overlayAlpha = 1f - fadeOut,
    overlayScale = 1f + 0.035f * fadeOut,
  )
}

private const val LAUNCH_RING_AGSL = """
uniform float2 uResolution;
uniform float uRadius;
uniform float uIntensity;
uniform float uIgnition;
uniform float3 uInk;
uniform float3 uLeather;
uniform float3 uLacquer;
uniform float3 uDusk;
uniform float3 uFoil;
uniform float3 uPeak;
uniform float3 uEther;
uniform float3 uNight;

half4 main(float2 fragCoord) {
  float minDim = max(min(uResolution.x, uResolution.y), 1.0);
  float2 p = (fragCoord - 0.5 * uResolution) / minDim;

  // Diagonal fluted-glass slats running top-left to bottom-right (~50 deg).
  float slatPos = dot(p, float2(0.766, 0.643)) * 13.0;
  float slatId = floor(slatPos);
  float slatF = fract(slatPos);

  float3 bg = mix(uInk, uLeather, (1.0 - slatF) * 0.48);

  // Per-slat radial refraction step so the expanding ring facets across bands.
  float rOffset = (slatF - 0.5) * 0.085 + sin(slatId * 1.9) * 0.028;
  float r = length(p) + rOffset;
  float wave = uRadius * 1.45;

  float dOuter = (r - (wave + 0.055)) / 0.052;
  float dPeak  = (r - wave) / 0.026;
  float dInner = (r - (wave - 0.052)) / 0.048;
  float dEcho  = (r - (wave - 0.19)) / 0.056;

  float outerBand = exp(-dOuter * dOuter);
  float peakBand  = exp(-dPeak * dPeak);
  float innerBand = exp(-dInner * dInner);
  float echoBand  = exp(-dEcho * dEcho) * 0.38;

  float slatHighlight = 0.72 + 0.45 * (1.0 - slatF);
  float3 ringColor =
    outerBand * mix(uLacquer, mix(uDusk, uFoil, 0.55), clamp((wave + 0.055 - r) * 10.0 + 0.5, 0.0, 1.0)) +
    peakBand * uPeak * 1.15 +
    innerBand * mix(uNight, uEther, clamp((r - (wave - 0.075)) * 14.0, 0.0, 1.0)) +
    echoBand * mix(uFoil, uEther, 0.5);

  float emberDist = length(p) / 0.24;
  float ember = exp(-emberDist * emberDist) * uIgnition;

  float3 col = bg + ringColor * (uIntensity * slatHighlight) + uLacquer * (ember * 0.85);
  return half4(clamp(col, 0.0, 1.0), 1.0);
}
"""

@Composable
fun LaunchShaderOverlay(
  onFinished: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val reducedMotion = rememberSystemReducedMotion()
  val progress = remember { Animatable(0f) }
  val scope = rememberCoroutineScope()
  var skipping by remember { mutableStateOf(false) }

  fun skipNow() {
    if (skipping) return
    skipping = true
    scope.launch {
      if (reducedMotion || progress.value >= 0.96f) {
        onFinished()
      } else {
        val start = progress.value.coerceAtLeast(0.78f)
        if (progress.value < start) progress.snapTo(start)
        progress.animateTo(1f, tween(durationMillis = 180, easing = LinearEasing))
        onFinished()
      }
    }
  }

  LaunchedEffect(reducedMotion) {
    if (skipping) return@LaunchedEffect
    // Let frame 1 settle on older devices before starting the animation clock.
    withFrameNanos {}
    withFrameNanos {}
    delay(120L)
    if (skipping) return@LaunchedEffect
    val duration = if (reducedMotion) LAUNCH_SHADER_REDUCED_DURATION_MS else LAUNCH_SHADER_DURATION_MS
    progress.animateTo(1f, tween(durationMillis = duration, easing = LinearEasing))
    if (!skipping) onFinished()
  }

  BackHandler(enabled = !skipping) { skipNow() }

  LaunchShaderFrame(
    progress = progress.value,
    reducedMotion = reducedMotion,
    modifier = modifier
      .fillMaxSize()
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        role = Role.Button,
        onClick = ::skipNow,
      )
      .semantics { contentDescription = "Elsewhere opening. Tap to enter." },
  )
}

@Composable
internal fun LaunchShaderFrame(
  progress: Float,
  reducedMotion: Boolean,
  modifier: Modifier = Modifier,
) {
  val state = launchShaderStateAt(progress, reducedMotion)
  val useAgsl = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !LocalInspectionMode.current

  Box(
    modifier = modifier
      .background(EwNightInk)
      .graphicsLayer {
        alpha = state.overlayAlpha
        scaleX = state.overlayScale
        scaleY = state.overlayScale
      },
    contentAlignment = Alignment.Center,
  ) {
    if (useAgsl) {
      AgslLaunchShaderBackground(state = state, modifier = Modifier.fillMaxSize())
    } else {
      CanvasLaunchShaderBackground(state = state, modifier = Modifier.fillMaxSize())
    }

    // Quiet center pool so the wax seal floats concentrically inside the radiating ring.
    Canvas(modifier = Modifier.fillMaxSize()) {
      val vignetteRadius = 110.dp.toPx()
      drawCircle(
        brush = Brush.radialGradient(
          0f to EwNightInk.copy(alpha = 0.90f),
          0.62f to EwNightInk.copy(alpha = 0.52f),
          1f to Color.Transparent,
          center = center,
          radius = vignetteRadius,
        ),
        radius = vignetteRadius,
        center = center,
      )
    }

    // Wax & gold seal locked to exact screen center so the shader wave radiates from its gold ring.
    Box(
      modifier = Modifier
        .size(138.dp)
        .graphicsLayer {
          alpha = state.emblemAlpha
          scaleX = state.emblemScale
          scaleY = state.emblemScale
        }
        .clip(CircleShape)
        .background(EwNightInk),
      contentAlignment = Alignment.Center,
    ) {
      Image(
        painter = painterResource(R.drawable.elsewhere_seal),
        contentDescription = "Elsewhere emblem",
        contentScale = ContentScale.Crop,
        modifier = Modifier
          .fillMaxSize()
          .graphicsLayer {
            scaleX = 1.20f
            scaleY = 1.20f
          },
      )
    }

    // Wordmark anchored cleanly near the lower dark field, clear of the glowing ring.
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(6.dp),
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .padding(bottom = 104.dp, start = 24.dp, end = 24.dp)
        .graphicsLayer {
          alpha = state.wordmarkAlpha
          translationY = state.wordmarkOffsetDp.dp.toPx()
        },
    ) {
      Text(
        text = "ELSEWHERE",
        style = MaterialTheme.typography.labelLarge.copy(
          fontFamily = AzeretMonoFamily,
          fontSize = 15.sp,
          letterSpacing = 5.sp,
        ),
        color = EwNightBone,
      )
      Text(
        text = "Live radio from someone else\u2019s now.",
        style = MaterialTheme.typography.bodyMedium.copy(
          fontFamily = NewsreaderFamily,
          fontStyle = FontStyle.Italic,
          fontSize = 14.sp,
        ),
        color = EwNightDust,
      )
    }
  }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun AgslLaunchShaderBackground(
  state: LaunchShaderState,
  modifier: Modifier = Modifier,
) {
  val shader = remember { RuntimeShader(LAUNCH_RING_AGSL) }
  val brush = remember(shader) { ShaderBrush(shader) }
  Canvas(modifier = modifier) {
    shader.setFloatUniform("uResolution", size.width, size.height)
    shader.setFloatUniform("uRadius", state.ringRadius)
    shader.setFloatUniform("uIntensity", state.ringIntensity)
    shader.setFloatUniform("uIgnition", state.ignitionAlpha)
    shader.setFloatUniform("uInk", EwNightInk.red, EwNightInk.green, EwNightInk.blue)
    shader.setFloatUniform("uLeather", EwNightLeather.red, EwNightLeather.green, EwNightLeather.blue)
    shader.setFloatUniform("uLacquer", EwLacquer.red, EwLacquer.green, EwLacquer.blue)
    shader.setFloatUniform("uDusk", EwHourDuskDark.red, EwHourDuskDark.green, EwHourDuskDark.blue)
    shader.setFloatUniform("uFoil", EwNightFoil.red, EwNightFoil.green, EwNightFoil.blue)
    shader.setFloatUniform("uPeak", EwOnLacquer.red, EwOnLacquer.green, EwOnLacquer.blue)
    shader.setFloatUniform("uEther", EwNightEther.red, EwNightEther.green, EwNightEther.blue)
    shader.setFloatUniform("uNight", EwHourNightDark.red, EwHourNightDark.green, EwHourNightDark.blue)
    drawRect(brush = brush)
  }
}

@Composable
private fun CanvasLaunchShaderBackground(
  state: LaunchShaderState,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier) {
    drawRect(color = EwNightInk)

    val minDim = size.minDimension.coerceAtLeast(1f)
    val span = hypot(size.width, size.height) + 48.dp.toPx()
    val slatCount = 18
    val slatWidth = span / slatCount
    val halfSpan = span * 0.5f
    val waveRadius = state.ringRadius * minDim * 0.72f
    val intensity = state.ringIntensity.coerceIn(0f, 1f)
    val outerSpread = 52.dp.toPx()
    val innerSpread = 72.dp.toPx()

    // Central crimson ember pulse during ignition.
    if (state.ignitionAlpha > 0.01f) {
      val emberRadius = minDim * 0.36f
      drawCircle(
        brush = Brush.radialGradient(
          0f to EwLacquer.copy(alpha = 0.78f * state.ignitionAlpha),
          0.48f to EwHourDuskDark.copy(alpha = 0.30f * state.ignitionAlpha),
          1f to Color.Transparent,
          center = center,
          radius = emberRadius,
        ),
        radius = emberRadius,
        center = center,
      )
    }

    // Diagonal fluted-glass louver slats running top-left to bottom-right (~50 deg).
    translate(left = center.x, top = center.y) {
      rotate(degrees = -40f, pivot = Offset.Zero) {
        val totalSlats = ceil(span / slatWidth).toInt()
        val startX = -halfSpan
        for (i in 0 until totalSlats) {
          val x = startX + i * slatWidth
          val bevelAlpha = 0.42f + 0.18f * sin(i * 0.85f)
          drawRect(
            brush = Brush.horizontalGradient(
              0f to EwNightLeather.copy(alpha = bevelAlpha),
              0.24f to EwNightLeather.copy(alpha = bevelAlpha * 0.42f),
              1f to EwNightInk,
              startX = x,
              endX = x + slatWidth,
            ),
            topLeft = Offset(x, -halfSpan),
            size = Size(slatWidth, span),
          )

          if (intensity > 0.01f && waveRadius > 4f) {
            val stepOffset = (((i % 3) - 1) * 14f + sin(i * 2.1f) * 8f) * density
            val peakR = (waveRadius + stepOffset).coerceAtLeast(24f)
            val outerR = peakR + outerSpread
            val slatBoost = 0.78f + 0.30f * (0.5f + 0.5f * sin(i * 1.4f))
            val a = (intensity * slatBoost).coerceIn(0f, 1f)

            fun frac(radius: Float): Float = (radius / outerR).coerceIn(0f, 1f)

            clipRect(
              left = x,
              top = -halfSpan,
              right = x + slatWidth,
              bottom = halfSpan,
            ) {
              // Feathered chromatic dispersion ring — soft optical glow, never hard flat stripes.
              drawCircle(
                brush = Brush.radialGradient(
                  frac(peakR - innerSpread) to Color.Transparent,
                  frac(peakR - 46.dp.toPx()) to EwNightFoil.copy(alpha = 0.16f * a),
                  frac(peakR - 30.dp.toPx()) to EwHourNightDark.copy(alpha = 0.46f * a),
                  frac(peakR - 15.dp.toPx()) to EwNightEther.copy(alpha = 0.84f * a),
                  frac(peakR) to EwOnLacquer.copy(alpha = 0.98f * a),
                  frac(peakR + 10.dp.toPx()) to EwNightFoil.copy(alpha = 0.90f * a),
                  frac(peakR + 24.dp.toPx()) to EwHourDuskDark.copy(alpha = 0.68f * a),
                  frac(peakR + 39.dp.toPx()) to EwLacquer.copy(alpha = 0.36f * a),
                  1f to Color.Transparent,
                  center = Offset.Zero,
                  radius = outerR,
                ),
                radius = outerR,
                center = Offset.Zero,
                blendMode = BlendMode.Plus,
              )
              // Extra hot white-ivory specular ridge on the leading edge of each slat.
              drawCircle(
                brush = Brush.radialGradient(
                  frac(peakR - 8.dp.toPx()) to Color.Transparent,
                  frac(peakR) to EwOnLacquer.copy(alpha = 0.58f * a),
                  frac(peakR + 9.dp.toPx()) to Color.Transparent,
                  center = Offset.Zero,
                  radius = outerR,
                ),
                radius = outerR,
                center = Offset.Zero,
                blendMode = BlendMode.Plus,
              )
            }
          }

          // Whisper-fine glass edge line between diagonal slats.
          drawLine(
            color = EwNightBone.copy(alpha = 0.05f),
            start = Offset(x, -halfSpan),
            end = Offset(x, halfSpan),
            strokeWidth = 0.8.dp.toPx(),
          )
        }
      }
    }
  }
}
