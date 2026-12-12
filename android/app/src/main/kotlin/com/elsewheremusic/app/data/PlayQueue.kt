package com.elsewheremusic.app.data

/**
 * The line Next and Previous walk. It belongs to what is playing, not to the screen being browsed:
 * it is set when a station is picked and stays until a station outside it is picked.
 */
fun buildPlayQueue(station: Station, from: List<Station>?, pool: List<Station>): List<Station> {
  fun List<Station>.playable() = filter { it.uuid.isNotBlank() && it.playableUrl != null }.distinctBy(Station::uuid)

  val tapped = from.orEmpty().playable()
  if (tapped.size > 1 && tapped.any { it.uuid == station.uuid }) return tapped
  // No list to speak of: the station's own country, or the whole board if it is alone there.
  val all = pool.playable()
  val country = station.country.trim()
  val neighbours = all.filter { country.isNotEmpty() && it.country.trim().equals(country, ignoreCase = true) }
  val line = if (neighbours.any { it.uuid != station.uuid }) neighbours else all
  return if (line.any { it.uuid == station.uuid }) line else listOf(station) + line
}

/** The station [delta] steps along the queue, passing over failed ones. Null for an empty queue. */
fun stepInQueue(queue: List<Station>, currentId: String?, delta: Int, failedIds: Set<String> = emptySet()): Station? {
  if (queue.isEmpty()) return null
  val step = if (delta >= 0) 1 else -1
  val at = queue.indexOfFirst { it.uuid == currentId }
  val start = when {
    at >= 0 -> at + delta
    step > 0 -> 0
    else -> queue.lastIndex
  }
  val line = queue.indices.map { queue[Math.floorMod(start + it * step, queue.size)] }
  return line.firstOrNull { it.uuid !in failedIds && it.uuid != currentId } ?: line.first()
}
