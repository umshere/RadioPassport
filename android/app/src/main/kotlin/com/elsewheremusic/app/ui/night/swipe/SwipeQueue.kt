package com.elsewheremusic.app.ui.night.swipe

import com.elsewheremusic.app.data.HourBucket
import com.elsewheremusic.app.data.Station
import java.time.Instant

internal enum class SwipeQueueSource { SOUND, PLACE, ELSEWHERE }

/** Builds a stable, playable station run for the vertical player. */
internal fun buildSwipeQueue(
  stations: List<Station>,
  source: SwipeQueueSource,
  now: Instant,
  currentStation: Station? = null,
): List<Station> {
  val unique = stations.asSequence()
    .filter { it.uuid.isNotBlank() && it.playableUrl != null }
    .distinctBy(Station::uuid)
  val contextual = when (source) {
    SwipeQueueSource.SOUND -> unique.toList()
    SwipeQueueSource.PLACE -> unique.toList().sortedBy { it.localHourAndClock(now)?.second.toMinutesOrLast() ?: Int.MAX_VALUE }
    SwipeQueueSource.ELSEWHERE -> unique
      .filter { it.localHourAndClock(now)?.first == HourBucket.DAWN }
      .toList()
      .sortedBy { it.localHourAndClock(now)?.second.toMinutesOrLast() ?: Int.MAX_VALUE }
  }
  val current = currentStation?.takeIf { it.uuid.isNotBlank() && it.playableUrl != null }
  return if (current == null) contextual else listOf(current) + contextual.filterNot { it.uuid == current.uuid }
}

private fun String?.toMinutesOrLast(): Int = this?.let { value ->
  runCatching {
    val parts = value.split(':')
    parts[0].toInt() * 60 + parts[1].toInt()
  }.getOrNull()
} ?: Int.MAX_VALUE
