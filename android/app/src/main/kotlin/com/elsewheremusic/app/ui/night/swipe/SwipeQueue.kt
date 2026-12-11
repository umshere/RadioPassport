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
): List<Station> {
  val unique = stations.asSequence()
    .filter { it.uuid.isNotBlank() && it.playableUrl != null }
    .distinctBy(Station::uuid)
  return when (source) {
    SwipeQueueSource.SOUND -> unique.toList()
    SwipeQueueSource.PLACE -> unique.toList().sortedBy { it.localHourAndClock(now)?.second.toMinutesOrLast() ?: Int.MAX_VALUE }
    SwipeQueueSource.ELSEWHERE -> unique
      .filter { it.localHourAndClock(now)?.first == HourBucket.DAWN }
      .toList()
      .sortedBy { it.localHourAndClock(now)?.second.toMinutesOrLast() ?: Int.MAX_VALUE }
  }
}

private fun String?.toMinutesOrLast(): Int = this?.let { value ->
  runCatching {
    val parts = value.split(':')
    parts[0].toInt() * 60 + parts[1].toInt()
  }.getOrNull()
} ?: Int.MAX_VALUE
