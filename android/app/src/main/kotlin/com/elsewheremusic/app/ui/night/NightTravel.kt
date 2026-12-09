package com.elsewheremusic.app.ui.night

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal enum class TravelStyle { PUSH, POP, PAGER }

internal data class TravelMove<T>(
  val destination: T,
  val direction: Int,
  val style: TravelStyle,
)

internal class TravelFrame<T>(val from: T, val move: TravelMove<T>)

private const val TravelDuration = 360
private const val FadeDuration = 140
private const val SwipeThreshold = 0.28f
private const val UnderPageTravel = 0.13f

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
    val active = frame
    if (active != null && active.move.destination == move.destination && progress == 1f) {
      current = move.destination
      frame = null
      return
    }

    val transition = begin(move)
    current = move.destination
    try {
      animate(0f, 1f, animationSpec = tween(if (reduced) FadeDuration else TravelDuration, easing = SettleEasing)) { value, _ ->
        seek(transition, value)
      }
    } finally {
      cancel(transition)
    }
  }

  suspend fun settle(active: TravelFrame<T>, commit: Boolean): Boolean {
    if (frame !== active) return false
    val end = if (commit) 1f else 0f
    try {
      animate(
        initialValue = progress,
        targetValue = end,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
      ) { value, _ -> seek(active, value) }
      if (frame !== active) return false
      if (commit) seek(active, 1f) else cancel(active)
      return commit
    } catch (cancelled: CancellationException) {
      cancel(active)
      throw cancelled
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
            .zIndex(if (incoming == (frame.move.style != TravelStyle.POP)) 1f else 0f)
            .graphicsLayer {
              val p = travel.progress
              val direction = frame.move.direction
              if (reduced) {
                alpha = if (incoming) p else 1f - p
              } else {
                translationX = direction * size.width * when (frame.move.style) {
                  TravelStyle.PUSH -> if (incoming) 1f - p else -UnderPageTravel * p
                  TravelStyle.POP -> if (incoming) -UnderPageTravel * (1f - p) else p
                  TravelStyle.PAGER -> if (incoming) p - 1f else p
                }
                alpha = when (frame.move.style) {
                  TravelStyle.PUSH -> if (incoming) 0.5f + 0.5f * p else 1f
                  TravelStyle.POP -> if (incoming) 1f else 1f - 0.25f * p
                  TravelStyle.PAGER -> 1f
                }
              }
            }
        }
        Box(Modifier.fillMaxSize().then(layer).then(
          if (obscured) Modifier.clearAndSetSemantics { } else Modifier,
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
  previous: T,
  onCommit: () -> Unit,
) {
  val scope = rememberCoroutineScope()
  val enabledNow by rememberUpdatedState(enabled)
  val commit by rememberUpdatedState(onCommit)
  val gestures = LocalRoomGestures.current
  PredictiveBackHandler(enabled) { events ->
    if (!enabledNow) return@PredictiveBackHandler
    var active: TravelFrame<T>? = null
    gestures.begin()
    try {
      events.collect { event ->
        if (!reduced) {
          val direction = if (event.swipeEdge == BackEventCompat.EDGE_RIGHT) -1 else 1
          val frame = active ?: travel.begin(TravelMove(previous, direction, TravelStyle.POP)).also { active = it }
          travel.seek(frame, event.progress)
        }
      }
    } catch (cancelled: CancellationException) {
      // The Activity may cancel its collection job. Settle in the surviving composition scope.
      active?.let { frame -> scope.launch { travel.settle(frame, commit = false) } }
      throw cancelled
    } finally {
      gestures.end()
    }
    val frame = active
    if (!enabledNow) {
      frame?.let(travel::cancel)
    } else if (frame == null || travel.settle(frame, commit = true)) {
      commit()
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
      var active: TravelFrame<T>? = null
      var distance = 0f
      var released = false
      try {
        val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, overSlop ->
          val direction = if (overSlop > 0f) 1 else -1
          val move = if (travel.frame == null) findMove(down.position.x, size.width, direction) else null
          if (move != null && size.width > 0) {
            active = travel.begin(move)
            gestures.begin()
            distance = change.position.x - down.position.x
            change.consume()
          }
        }
        val frame = active
        if (drag != null && frame != null) {
          val direction = frame.move.direction
          if (!reduced) travel.seek(frame, distance * direction / size.width)
          released = horizontalDrag(drag.id) { change ->
            distance += change.positionChange().x
            if (!reduced) travel.seek(frame, distance * direction / size.width)
            change.consume()
          }
        }
      } finally {
        active?.let { frame ->
          gestures.end()
          val accepted = released && enabledNow && distance * frame.move.direction >= size.width * SwipeThreshold
          if (reduced) {
            travel.cancel(frame)
            if (accepted) commit(frame.move)
          } else {
            scope.launch {
              if (travel.settle(frame, commit = accepted)) {
                if (enabledNow) commit(frame.move) else travel.cancel(frame)
              }
            }
          }
        }
      }
    }
  }
}
