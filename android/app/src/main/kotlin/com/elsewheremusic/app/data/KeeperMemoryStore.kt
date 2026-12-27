package com.elsewheremusic.app.data

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.util.Locale

@Serializable
data class KeeperVisitRecord(
  val stationId: String,
  val stationName: String = "",
  val place: String = "",
  val country: String = "",
  val language: String = "",
  val at: Long = 0L,
  val count: Int = 1,
)

@Serializable
data class KeeperTrackRecord(
  val stationId: String,
  val stationName: String = "",
  val artist: String? = null,
  val title: String? = null,
  val raw: String,
  val at: Long = 0L,
)

data class KeeperPreviousStop(
  val stationName: String,
  val place: String,
  val country: String,
  val language: String,
)

data class KeeperMemoryContext(
  val stationVisits: Int = 1,
  val placeVisits: Int = 1,
  val daysSinceLast: Int? = null,
  val previousStop: KeeperPreviousStop? = null,
  val recentArtists: List<String> = emptyList(),
)

private const val MEMORY_MAX_VISITS = 24
private const val MEMORY_MAX_TRACKS = 12
const val KEEPER_DETOUR_WINDOW_MS = 2L * 60L * 60L * 1000L
const val KEEPER_TRAIL_LINGER_MS = 90_000L
private const val DAY_MS = 86_400_000L

private fun foldPlace(value: String?): String =
  value.orEmpty().trim().lowercase(Locale.ROOT)

private fun primaryLang(value: String?): String =
  foldPlace(value?.split(',', '/', ';')?.firstOrNull())

/** Derive verified repeat-visit and detour context before recording the current landing. */
fun describeKeeperMemory(
  visits: List<KeeperVisitRecord>,
  tracks: List<KeeperTrackRecord>,
  stationId: String,
  place: String?,
  country: String?,
  language: String? = null,
  artist: String? = null,
  nowMs: Long = System.currentTimeMillis(),
): KeeperMemoryContext {
  val placeKey = foldPlace(place?.takeIf { it.isNotBlank() } ?: country)
  var priorStation = 0
  var priorPlace = 0
  var lastMatchedAt: Long? = null
  var previousStop: KeeperPreviousStop? = null

  for (i in visits.indices.reversed()) {
    val v = visits[i]
    val count = v.count.coerceAtLeast(1)
    val sameStation = v.stationId == stationId
    val visitPlaceKey = foldPlace(v.place.takeIf { it.isNotBlank() } ?: v.country)
    val samePlace = placeKey.isNotEmpty() && visitPlaceKey.isNotEmpty() && visitPlaceKey == placeKey

    if (sameStation) priorStation += count
    if (samePlace) priorPlace += count
    if ((sameStation || samePlace) && (lastMatchedAt == null || v.at > lastMatchedAt)) {
      lastMatchedAt = v.at
    }
    if (previousStop == null && !sameStation && nowMs >= v.at && nowMs - v.at <= KEEPER_DETOUR_WINDOW_MS) {
      if (v.place.isNotBlank() || v.country.isNotBlank() || v.stationName.isNotBlank()) {
        previousStop = KeeperPreviousStop(
          stationName = v.stationName,
          place = v.place,
          country = v.country,
          language = v.language,
        )
      }
    }
  }

  val daysSinceLast = if (lastMatchedAt != null && nowMs - lastMatchedAt >= DAY_MS) {
    ((nowMs - lastMatchedAt) / DAY_MS).toInt()
  } else {
    null
  }

  val currentArtistKey = foldPlace(artist)
  val seen = HashSet<String>().apply { if (currentArtistKey.isNotEmpty()) add(currentArtistKey) }
  val recentArtists = mutableListOf<String>()
  for (i in tracks.indices.reversed()) {
    if (recentArtists.size >= 3) break
    val name = tracks[i].artist?.trim().orEmpty()
    val key = foldPlace(name)
    if (key.isEmpty() || !seen.add(key)) continue
    recentArtists.add(name)
  }

  return KeeperMemoryContext(
    stationVisits = priorStation + 1,
    placeVisits = priorPlace + 1,
    daysSinceLast = daysSinceLast,
    previousStop = previousStop,
    recentArtists = recentArtists,
  )
}

/** Wry, grounded arrival line matching web's Keeper voice when memory warrants it. */
fun memoryArrivalLine(
  placeLabel: String,
  country: String?,
  language: String?,
  listenerHour: Int,
  memory: KeeperMemoryContext,
): String {
  val visits = maxOf(memory.stationVisits, memory.placeVisits)
  if (visits >= 2) {
    if (listenerHour < 5 || listenerHour >= 23) {
      return "Late-night $placeLabel again. The desk lamp was already on for you."
    }
    val days = memory.daysSinceLast
    if (days != null && days >= 2) {
      val unit = if (days == 1) "day" else "days"
      return "Back in $placeLabel after $days $unit. It kept the dial warm without you."
    }
    return if (visits <= 2) {
      "Back in $placeLabel. I kept your seat warm."
    } else {
      "Back in $placeLabel — stop number $visits. Some habits are worth keeping."
    }
  }
  val prev = memory.previousStop
  if (prev != null) {
    val from = prev.place.takeIf { it.isNotBlank() }
      ?: prev.country.takeIf { it.isNotBlank() }
      ?: prev.stationName
    val diffCountry = prev.country.isNotBlank() && !country.isNullOrBlank() &&
      foldPlace(prev.country) != foldPlace(country)
    val diffLang = primaryLang(prev.language).isNotEmpty() && primaryLang(language).isNotEmpty() &&
      primaryLang(prev.language) != primaryLang(language)
    if (from.isNotBlank() && foldPlace(from) != foldPlace(placeLabel) && (diffCountry || diffLang)) {
      return "From $from straight to $placeLabel. I respect the detour."
    }
  }
  return "Landed in $placeLabel. Papers in order."
}

/** Promote stations real listeners actually lingered on next to the front of a candidate list. */
fun boostStationsByTrail(
  currentId: String,
  base: List<Station>,
  pool: List<Station>,
  trailIds: List<String>,
  limit: Int = base.size.coerceAtLeast(3),
): List<Station> {
  if (trailIds.isEmpty()) return base
  val byId = HashMap<String, Station>()
  for (s in pool) {
    if (s.uuid != currentId && s.playableUrl != null && s.uuid !in byId) {
      byId[s.uuid] = s
    }
  }
  val followed = trailIds.mapNotNull { byId[it] }
  if (followed.isEmpty()) return base
  val seen = followed.mapTo(HashSet()) { it.uuid }
  return (followed + base.filterNot { it.uuid in seen }).take(limit)
}

class KeeperMemoryStore(context: Context) {
  private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  private val json = Json {
    ignoreUnknownKeys = true
    isLenient = true
  }

  fun loadVisits(): List<KeeperVisitRecord> =
    runCatching {
      val raw = prefs.getString(KEY_VISITS, null).orEmpty()
      if (raw.isBlank()) return emptyList()
      json.decodeFromString(ListSerializer(KeeperVisitRecord.serializer()), raw)
        .takeLast(MEMORY_MAX_VISITS)
    }.getOrDefault(emptyList())

  fun saveVisits(visits: List<KeeperVisitRecord>) {
    runCatching {
      val encoded = json.encodeToString(
        ListSerializer(KeeperVisitRecord.serializer()),
        visits.takeLast(MEMORY_MAX_VISITS),
      )
      prefs.edit().putString(KEY_VISITS, encoded).apply()
    }
  }

  fun recordVisit(
    stationId: String,
    stationName: String,
    place: String,
    country: String,
    language: String,
    nowMs: Long = System.currentTimeMillis(),
  ) {
    if (stationId.isBlank()) return
    val current = loadVisits()
    val existing = current.lastOrNull { it.stationId == stationId }
    val next = current.filterNot { it.stationId == stationId } + KeeperVisitRecord(
      stationId = stationId,
      stationName = stationName,
      place = place,
      country = country,
      language = language,
      at = nowMs,
      count = (existing?.count ?: 0) + 1,
    )
    saveVisits(next)
  }

  fun loadTracks(): List<KeeperTrackRecord> =
    runCatching {
      val raw = prefs.getString(KEY_TRACKS, null).orEmpty()
      if (raw.isBlank()) return emptyList()
      json.decodeFromString(ListSerializer(KeeperTrackRecord.serializer()), raw)
        .takeLast(MEMORY_MAX_TRACKS)
    }.getOrDefault(emptyList())

  fun recordTrack(
    stationId: String,
    stationName: String,
    artist: String?,
    title: String?,
    raw: String,
    nowMs: Long = System.currentTimeMillis(),
  ) {
    val key = raw.trim().lowercase(Locale.ROOT)
    if (key.isEmpty()) return
    val next = loadTracks().filterNot { it.raw.trim().lowercase(Locale.ROOT) == key } + KeeperTrackRecord(
      stationId = stationId,
      stationName = stationName,
      artist = artist,
      title = title,
      raw = raw,
      at = nowMs,
    )
    runCatching {
      val encoded = json.encodeToString(
        ListSerializer(KeeperTrackRecord.serializer()),
        next.takeLast(MEMORY_MAX_TRACKS),
      )
      prefs.edit().putString(KEY_TRACKS, encoded).apply()
    }
  }

  fun lastVisitDay(): String? = prefs.getString(KEY_VISIT_DAY, null)

  fun saveVisitDay(day: String) {
    prefs.edit().putString(KEY_VISIT_DAY, day).apply()
  }

  companion object {
    private const val PREFS_NAME = "elsewhere_keeper_memory"
    private const val KEY_VISITS = "visits"
    private const val KEY_TRACKS = "tracks"
    private const val KEY_VISIT_DAY = "visit_day"
  }
}
