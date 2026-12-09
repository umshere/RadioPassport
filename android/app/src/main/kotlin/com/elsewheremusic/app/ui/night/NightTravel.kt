package com.elsewheremusic.app.ui.night

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal enum class TravelStyle { PUSH, POP, PAGER }

internal data class TravelMove<T>(
  val destination: T,
  // Sign of the horizontal motion: -1 moves left, +1 moves right.
  val direction: Int,
  val style: TravelStyle,
)

internal class TravelFrame<T>(val from: T, val move: TravelMove<T>)

private const val TravelDuration = 360
private const val FadeDuration = 140
private const val SwipeThreshold = 0.28f
private const val UnderPageTravel = 0.13f
private val GestureSettle = spring<Float>(
  dampingRatio = Spring.DampingRatioNoBouncy,
  stiffness = Spring.StiffnessMediumLow,
)

/** A scene pair changes at the start or end of travel. Only its layers read frame progress. */
internal class NightTravel<T>(initial: T) {
  var current by mutableStateOf(initial)
    private set
  var frame by mutableStateOf<TravelFrame<T>?>(null)
    private set
  var progress by mutableFloatStateOf(0f)
    private set

  fun begin(move: TravelMove<T>): TravelFrame<T> {
    val next = TravelFrame(current, move)
    progress = 0f
    frame = next
    return next
  }

  fun seek(active: TravelFrame<T>, fraction: Float) {
    if (frame === active) progress = fraction.coerceIn(0f, 1f)
  }

  fun cancel(active: TravelFrame<T>) {
    if (frame === active) frame = null
  }

  suspend fun show(move: TravelMove<T>, reduced: Boolean) {
    if (current == move.destination) return
    val preview = frame?.takeIf { it.move.destination == move.destination }
    // Take ownership of a matching preview at its current progress, even if it was rolling back.
    val transition = if (preview == null) begin(move) else {
      TravelFrame(preview.from, preview.move).also { frame = it }
    }
    val spec = when {
      reduced -> tween(FadeDuration, easing = LinearEasing)
      preview != null -> GestureSettle
      else -> tween(TravelDuration, easing = SettleEasing)
    }
    current = move.destination
    try {
      animate(progress, 1f, animationSpec = spec) { value, _ ->
        seek(transition, value)
      }
    } finally {
      cancel(transition)
    }
  }

  suspend fun rollback(active: TravelFrame<T>) {
    if (frame !== active) return
    try {
      animate(progress, 0f, animationSpec = GestureSettle) { value, _ -> seek(active, value) }
    } finally {
      cancel(active)
    }
  }
}

@Composable
internal fun <T> NightTravelContent(
  travel: NightTravel<T>,
  destination: T,
  reduced: Boolean,
  moveTo: (T) -> TravelMove<T>,
  modifier: Modifier = Modifier,
  content: @Composable (T) -> Unit,
) {
  LaunchedEffect(destination) { travel.show(moveTo(destination), reduced) }

  val frame = travel.frame
  // A detail host can use null for its root scene, so keep null as an actual scene key.
  val scenes = if (frame == null) listOf(travel.current) else listOf(frame.from, frame.move.destination)
  Box(modifier.clipToBounds()) {
    scenes.forEachIndexed { index, scene ->
      key(scene) {
        val incoming = index == 1
        val obscured = scene != destination
        val layer = if (frame == null) Modifier else {
          Modifier
            .zIndex(if (incoming == (reduced || frame.move.style != TravelStyle.POP)) 1f else 0f)
            .graphicsLayer {
              val p = travel.progress
              val direction = frame.move.direction
              if (reduced) {
                alpha = if (incoming) p else 1f - p
              } else {
                translationX = direction * size.width * when (frame.move.style) {
                  TravelStyle.PUSH -> if (incoming) p - 1f else UnderPageTravel * p
                  TravelStyle.POP -> if (incoming) -UnderPageTravel * (1f - p) else p
                  TravelStyle.PAGER -> if (incoming) p - 1f else p
                }
                alpha = when (frame.move.style) {
                  TravelStyle.PUSH -> if (incoming) 0.55f + 0.45f * p else 1f - p
                  TravelStyle.POP -> if (incoming) (3f * p).coerceAtMost(1f) else 1f - 0.25f * p
                  TravelStyle.PAGER -> 1f
                }
              }
            }
        }
        Box(Modifier.fillMaxSize().then(layer).then(
          if (obscured) Modifier.semantics { hideFromAccessibility() } else Modifier,
        )) {
          content(scene)
        }
      }
    }
    // The initiating pointer already has a hit path. Block new touches until both scenes settle.
    if (frame != null) {
      Box(Modifier.matchParentSize().zIndex(2f).pointerInput(Unit) {
        awaitPointerEventScope {
          while (true) awaitPointerEvent().changes.forEach { it.consume() }
        }
      })
    }
  }
}

@Composable
internal fun <T> PredictiveNightBack(
  enabled: Boolean,
  reduced: Boolean,
  travel: NightTravel<T>,
  destination: T,
  previous: T,
  gestures: RoomGestures,
  onCommit: () -> Unit,
) {
  val scope = rememberCoroutineScope()
  val enabledNow by rememberUpdatedState(enabled)
  val destinationNow by rememberUpdatedState(destination)
  val previousNow by rememberUpdatedState(previous)
  val commit by rememberUpdatedState(onCommit)
  PredictiveBackHandler(enabled) { events ->
    if (!enabledNow) return@PredictiveBackHandler
    val source = destinationNow
    val target = previousNow
    fun isCurrent() = enabledNow && destinationNow == source && previousNow == target
    var active: TravelFrame<T>? = null
    gestures.begin()
    try {
      events.collect { event ->
        if (!reduced && isCurrent() && travel.current == source) {
          val direction = if (event.swipeEdge == BackEventCompat.EDGE_RIGHT) -1 else 1
          val frame = active ?: travel.begin(TravelMove(target, direction, TravelStyle.POP)).also { active = it }
          travel.seek(frame, event.progress)
        }
      }
      if (isCurrent() && (active == null || travel.frame === active)) {
        // Button Back and accessibility Back can complete without any progress events.
        commit()
      } else {
        active?.let(travel::cancel)
      }
    } catch (cancelled: CancellationException) {
      // The Activity may cancel its collection job. Settle in the surviving composition scope.
      active?.let { frame -> scope.launch { travel.rollback(frame) } }
      throw cancelled
    } finally {
      gestures.end()
    }
  }
}

internal data class SwipeEdges(val leftInset: Float, val rightInset: Float, val width: Float) {
  fun left(x: Float): Boolean = x >= leftInset && x < leftInset + width
  fun right(x: Float, screenWidth: Int): Boolean = screenWidth - x in rightInset..(rightInset + width)
}

@Composable
internal fun nightSwipeEdges(): SwipeEdges {
  val density = LocalDensity.current
  val layout = LocalLayoutDirection.current
  val system = WindowInsets.systemGestures
  val applied = WindowInsets.safeDrawing
  return SwipeEdges(
    leftInset = (system.getLeft(density, layout) - applied.getLeft(density, layout)).coerceAtLeast(0).toFloat(),
    rightInset = (system.getRight(density, layout) - applied.getRight(density, layout)).coerceAtLeast(0).toFloat(),
    width = with(density) { 32.dp.toPx() },
  )
}

/** Wait in the Main pass so a nested carousel, slider or horizontal list can take the drag. */
@Composable
internal fun <T> Modifier.nightSwipe(
  travel: NightTravel<T>,
  enabled: Boolean,
  reduced: Boolean,
  destination: (x: Float, width: Int, direction: Int) -> TravelMove<T>?,
  onCommit: (TravelMove<T>) -> Unit,
): Modifier {
  val scope = rememberCoroutineScope()
  val gestures = LocalRoomGestures.current
  val findMove by rememberUpdatedState(destination)
  val enabledNow by rememberUpdatedState(enabled)
  val commit by rememberUpdatedState(onCommit)
  if (!enabled) return this
  return pointerInput(travel, reduced) {
    awaitEachGesture {
      val down = awaitFirstDown(requireUnconsumed = false)
      val source = travel.current
      var move: TravelMove<T>? = null
      var active: TravelFrame<T>? = null
      var distance = 0f
      var released = false
      try {
        val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, overSlop ->
          val direction = if (overSlop > 0f) 1 else -1
          val next = if (travel.frame == null && travel.current == source) {
            findMove(down.position.x, size.width, direction)
          } else null
          if (next != null && size.width > 0) {
            move = next
            if (!reduced) active = travel.begin(next)
            gestures.begin()
            distance = change.position.x - down.position.x
            change.consume()
          }
        }
        val next = move
        if (drag != null && next != null) {
          val direction = next.direction
          active?.let { travel.seek(it, distance * direction / size.width) }
          released = horizontalDrag(drag.id) { change ->
            distance += change.positionChange().x
            active?.let { travel.seek(it, distance * direction / size.width) }
            change.consume()
          }
        }
      } finally {
        move?.let { next ->
          gestures.end()
          val accepted = released && enabledNow && travel.current == source && travel.frame === active &&
            distance * next.direction >= size.width * SwipeThreshold
          if (accepted) {
            commit(next)
          } else {
            active?.let { frame -> scope.launch { travel.rollback(frame) } }
          }
        }
      }
    }
  }
}
