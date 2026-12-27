package com.elsewheremusic.app.data

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private val VOLATILE_STREAM_QUERY_KEYS = setOf(
  "icy",
  "nocache",
  "_",
  "zs",
  "zt",
  "listenerid",
  "awparams",
  "listening-from-radio-garden",
  "cb",
  "rand",
  "cachebuster",
)

private val REGION_NOISE_WORDS = setOf(
  "unknown",
  "none",
  "null",
  "n/a",
  "na",
  "other",
  "all",
  "global",
  "worldwide",
  "online",
  "internet",
  "web",
  "radio",
)

private val REGION_LOWERCASE_CONNECTORS = setOf(
  "of",
  "and",
  "de",
  "du",
  "des",
  "da",
  "do",
  "la",
  "le",
  "el",
)

private const val FAILED_STATION_PENALTY = 100_000
private const val NEARBY_MAX_RADIUS_KM = 600.0
private const val EARTH_RADIUS_KM = 6371.0

/**
 * Produces a canonical stream key by stripping scheme, default ports, trailing slashes,
 * and transient cache-busting query parameters so duplicate feeds collapse cleanly.
 */
fun normalizeStreamKey(url: String?): String {
  val trimmed = url?.trim().orEmpty()
  if (trimmed.isEmpty()) return ""

  val withoutFragment = trimmed.substringBefore('#').trim()
  val withoutScheme = when {
    withoutFragment.startsWith("https://", ignoreCase = true) -> withoutFragment.substring(8)
    withoutFragment.startsWith("http://", ignoreCase = true) -> withoutFragment.substring(7)
    else -> withoutFragment
  }.trim()
  if (withoutScheme.isEmpty()) return ""

  val querySplitIndex = withoutScheme.indexOf('?')
  val basePart = if (querySplitIndex >= 0) withoutScheme.substring(0, querySplitIndex) else withoutScheme
  val rawQuery = if (querySplitIndex >= 0) withoutScheme.substring(querySplitIndex + 1) else ""

  val slashIndex = basePart.indexOf('/')
  val rawAuthority = if (slashIndex >= 0) basePart.substring(0, slashIndex) else basePart
  val rawPath = if (slashIndex >= 0) basePart.substring(slashIndex) else ""

  val authority = rawAuthority
    .trim()
    .lowercase()
    .removeSuffix(":80")
    .removeSuffix(":443")
  if (authority.isEmpty()) return ""

  val normalizedPath = rawPath
    .replace(Regex("/{2,}"), "/")
    .trimEnd('/')
    .lowercase()

  val keptParams = if (rawQuery.isBlank()) {
    emptyList()
  } else {
    rawQuery
      .split('&')
      .map { it.trim() }
      .filter { it.isNotEmpty() }
      .filterNot { param ->
        val key = param.substringBefore('=').trim().lowercase()
        key.isEmpty() || key in VOLATILE_STREAM_QUERY_KEYS || key.startsWith("utm_")
      }
      .map { it.lowercase() }
      .sorted()
  }

  return buildString {
    append(authority)
    append(normalizedPath)
    if (keptParams.isNotEmpty()) {
      append('?')
      append(keptParams.joinToString("&"))
    }
  }
}

/**
 * Computes a deterministic stream-quality score favoring HTTPS, healthy bitrates,
 * Android-friendly codecs, verified popularity, and city/state metadata, while pushing
 * any station in [failedIds] firmly to the bottom.
 */
fun stationQualityScore(station: Station, failedIds: Set<String> = emptySet()): Int {
  var score = 0
  val playable = station.playableUrl?.trim().orEmpty()
  val isHls = station.hls == true || playable.contains(".m3u8", ignoreCase = true)

  score += when {
    playable.isEmpty() -> -50_000
    playable.startsWith("https://", ignoreCase = true) -> 200
    playable.startsWith("http://", ignoreCase = true) -> 40
    else -> 0
  }

  if (station.uuid.startsWith("ew-curated-")) {
    score += 120
  }

  val effectiveBitrate = when {
    station.bitrate in 1..2000 -> station.bitrate
    station.bitrate > 2000 -> station.bitrate / 1000
    else -> 0
  }
  score += when {
    effectiveBitrate >= 256 -> 140
    effectiveBitrate >= 192 -> 125
    effectiveBitrate >= 128 -> 110
    effectiveBitrate >= 96 -> 85
    effectiveBitrate >= 64 -> 60
    effectiveBitrate >= 32 -> 30
    effectiveBitrate > 0 -> 10
    isHls -> 70
    else -> 0
  }

  val codec = station.codec?.trim()?.lowercase().orEmpty()
  score += when {
    isHls -> 80
    codec.contains("aac") -> 90
    codec.contains("mp3") || codec.contains("mpeg") -> 80
    codec.contains("ogg") || codec.contains("opus") || codec.contains("vorbis") -> 75
    codec.contains("flac") -> 65
    codec.contains("wma") || codec.contains("asf") || codec.contains("flv") -> -150
    else -> 0
  }

  val clicks = (station.clickCount ?: 0).coerceAtLeast(0)
  if (clicks > 0) {
    score += (ln((clicks + 1).toDouble()) * 35.0).roundToInt().coerceAtMost(350)
  }

  if (!station.city.isNullOrBlank()) score += 45
  if (!station.state.isNullOrBlank()) score += 35
  if (station.hasCoordinates) score += 30
  if (!station.language.isNullOrBlank()) score += 20
  if (station.resolvedTags.isNotEmpty()) score += 15

  if (station.uuid in failedIds) {
    score -= FAILED_STATION_PENALTY
  }

  return score
}

private data class RankedEntry(
  val station: Station,
  val qualityScore: Int,
  val listIndex: Int,
  val positionInList: Int,
  val insertionOrder: Int,
)

/**
 * Merges station lists, deduplicating by both UUID and normalized stream key (retaining
 * the higher quality-scored entry when two stations share a stream URL), then orders
 * results to balance upstream relevance and stream health while sinking [failedIds].
 */
fun rankAndMergeStations(
  vararg lists: List<Station>,
  failedIds: Set<String> = emptySet(),
): List<Station> {
  val entries = mutableListOf<RankedEntry>()
  val indexByUuid = HashMap<String, Int>()
  val indexByStreamKey = HashMap<String, Int>()
  var seq = 0

  lists.forEachIndexed { listIndex, list ->
    list.forEachIndexed { positionInList, station ->
      val uuid = station.uuid.trim()
      if (uuid.isEmpty()) return@forEachIndexed

      val streamKey = normalizeStreamKey(station.playableUrl)
      val quality = stationQualityScore(station, failedIds)
      val existingSlot = indexByUuid[uuid]
        ?: streamKey.takeIf { it.isNotEmpty() }?.let { indexByStreamKey[it] }

      if (existingSlot == null) {
        val slot = entries.size
        entries.add(
          RankedEntry(
            station = station,
            qualityScore = quality,
            listIndex = listIndex,
            positionInList = positionInList,
            insertionOrder = seq++,
          ),
        )
        indexByUuid[uuid] = slot
        if (streamKey.isNotEmpty()) {
          indexByStreamKey[streamKey] = slot
        }
      } else {
        val current = entries[existingSlot]
        if (quality > current.qualityScore) {
          entries[existingSlot] = current.copy(
            station = station,
            qualityScore = quality,
          )
        }
        indexByUuid[uuid] = existingSlot
        if (streamKey.isNotEmpty()) {
          indexByStreamKey[streamKey] = existingSlot
        }
      }
    }
  }

  return entries
    .sortedWith(
      compareBy<RankedEntry> { it.station.uuid in failedIds }
        .thenByDescending { entry ->
          val listBonus = (3 - entry.listIndex).coerceAtLeast(0) * 60
          val posBonus = (120 - entry.positionInList * 4).coerceAtLeast(0)
          entry.qualityScore + listBonus + posBonus
        }
        .thenBy { it.insertionOrder },
    )
    .map { it.station }
}

/**
 * Extracts clean state/city region chips from [stations], preferring [Station.state]
 * with fallback to [Station.city], filtering noisy values and country name repeats.
 */
fun regionChipsFromStations(
  stations: List<Station>,
  minCount: Int = 2,
  maxChips: Int = 14,
): List<Pair<String, Int>> {
  if (stations.isEmpty() || maxChips <= 0) return emptyList()

  val knownCountries = buildSet {
    stations.forEach { station ->
      val country = station.country.trim().lowercase()
      if (country.isNotEmpty()) {
        add(country)
        add(country.removePrefix("the ").trim())
      }
      station.countryCode?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }?.let(::add)
    }
  }

  val countsByKey = LinkedHashMap<String, Int>()
  val labelByKey = HashMap<String, String>()

  stations.forEach { station ->
    val candidate = cleanRegionLabel(station.state, station.country, knownCountries)
      ?: cleanRegionLabel(station.city, station.country, knownCountries)
      ?: return@forEach

    val key = candidate.lowercase()
    countsByKey[key] = (countsByKey[key] ?: 0) + 1
    labelByKey.putIfAbsent(key, candidate)
  }

  if (countsByKey.isEmpty()) return emptyList()

  val meetingMin = countsByKey.entries.filter { it.value >= minCount }
  val selected = if (meetingMin.size >= 2) {
    meetingMin
  } else {
    countsByKey.entries.filter { it.value >= 1 }
  }

  return selected
    .map { (key, count) -> (labelByKey[key] ?: key) to count }
    .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first })
    .take(maxChips)
}

/**
 * Case-insensitive match checking whether [station] belongs to [region] by state or city.
 */
fun stationMatchesRegion(station: Station, region: String): Boolean {
  val wanted = normalizeRegionForMatch(region, station.country)
  if (wanted.isEmpty()) return true

  return fieldMatchesRegion(station.state, station.country, wanted) ||
    fieldMatchesRegion(station.city, station.country, wanted)
}

/**
 * Computes great-circle distance in kilometers using the Haversine formula.
 */
fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
  val dLat = Math.toRadians(lat2 - lat1)
  val dLon = Math.toRadians(lon2 - lon1)
  val rLat1 = Math.toRadians(lat1)
  val rLat2 = Math.toRadians(lat2)
  val sinLat = sin(dLat / 2.0)
  val sinLon = sin(dLon / 2.0)
  val a = (sinLat * sinLat + cos(rLat1) * cos(rLat2) * sinLon * sinLon).coerceIn(0.0, 1.0)
  val c = 2.0 * atan2(sqrt(a), sqrt(1.0 - a))
  return EARTH_RADIUS_KM * c
}

/**
 * Formats a distance in kilometers into a compact display label such as "< 5 km" or "42 km".
 */
fun formatDistanceLabel(km: Double): String {
  if (!km.isFinite() || km < 0.0) return ""
  return if (km < 5.0) {
    "< 5 km"
  } else {
    "${km.roundToInt()} km"
  }
}

private val TRAILING_REGION = Regex(""",\s*[a-z]{2}\s*$""")
private val CODEC_NOTE = Regex("""[(\[][^)\]]*(?:\d+\s*k|aac|mp3|opus|ogg)[^)\]]*[)\]]""")
private val DIAL_POSITION = Regex("""\b\d{2,3}[.,]\d\s*(?:fm|mhz)?\b""")
private val FM_WORD = Regex("""\bfm\b""")
private val NOT_A_WORD = Regex("""[^\p{L}\p{M}\p{N}]+""")

private fun words(text: String): List<String> = text.split(NOT_A_WORD).filter { it.isNotEmpty() }

/** A station's name without its dial position, codec or trailing place. */
private fun broadcasterName(station: Station, places: Set<String>): String {
  val cleaned = station.name.lowercase()
    .replace(TRAILING_REGION, "")
    .replace(CODEC_NOTE, " ")
    .replace(DIAL_POSITION, " ")
    .replace(FM_WORD, " ")
  val kept = words(cleaned).toMutableList()
  while (kept.size > 1 && kept.last() in places) kept.removeAt(kept.lastIndex)
  return kept.joinToString(" ")
}

/** The same broadcaster listed twice, usually on another stream address. */
fun sameBroadcaster(a: Station, b: Station): Boolean {
  val codeA = a.countryCode.orEmpty()
  val codeB = b.countryCode.orEmpty()
  if (codeA.isNotBlank() && codeB.isNotBlank() && !codeA.equals(codeB, ignoreCase = true)) return false
  val latA = a.latitude
  val lonA = a.longitude
  val latB = b.latitude
  val lonB = b.longitude
  if (latA != null && lonA != null && latB != null && lonB != null &&
    distanceKm(latA, lonA, latB, lonB) > 50
  ) {
    return false
  }
  val places = listOfNotNull(a.city, a.state, b.city, b.state)
    .flatMap { words(it.lowercase()) }
    .toSet()
  val name = broadcasterName(a, places)
  return name.isNotEmpty() && name == broadcasterName(b, places)
}

/**
 * Finds stations near [target] from [pool], excluding [target] and deduplicating by
 * stream key. Stations in [failedIds] are skipped unless needed as a last resort.
 *
 * Ordering:
 * 1. Stations with coordinates within 600 km (closest first, tie-broken by quality score).
 * 2. Same-state or same-city stations.
 * 3. Same-country and same-language stations.
 * 4. Same-country stations.
 */
fun nearbyStations(
  target: Station,
  pool: List<Station>,
  limit: Int = 8,
  failedIds: Set<String> = emptySet(),
): List<Station> {
  if (limit <= 0 || pool.isEmpty()) return emptyList()

  val targetUuid = target.uuid.trim()
  val targetStreamKey = normalizeStreamKey(target.playableUrl)

  val dedupedByKey = LinkedHashMap<String, Pair<Station, Int>>()
  val seenUuids = HashMap<String, String>()

  pool.forEach { station ->
    val uuid = station.uuid.trim()
    if (uuid.isEmpty() || uuid == targetUuid || sameBroadcaster(station, target)) return@forEach

    val streamKey = normalizeStreamKey(station.playableUrl)
    if (targetStreamKey.isNotEmpty() && streamKey == targetStreamKey) return@forEach

    val dedupKey = streamKey.ifEmpty { "uuid:$uuid" }
    val quality = stationQualityScore(station, failedIds)
    val existingKey = seenUuids[uuid] ?: dedupKey
    val existing = dedupedByKey[existingKey]

    if (existing == null || quality > existing.second) {
      dedupedByKey[existingKey] = station to quality
    }
    seenUuids[uuid] = existingKey
  }

  val allCandidates = dedupedByKey.values.map { it.first }
  val working = allCandidates.filterNot { it.uuid in failedIds }
  val failed = allCandidates.filter { it.uuid in failedIds }

  val result = mutableListOf<Station>()
  val pickedUuids = HashSet<String>()
  val pickedKeys = HashSet<String>()

  fun tryAdd(station: Station): Boolean {
    if (result.size >= limit) return false
    val key = normalizeStreamKey(station.playableUrl)
    if (station.uuid in pickedUuids) return false
    if (key.isNotEmpty() && key in pickedKeys) return false
    if (result.any { sameBroadcaster(it, station) }) return false
    result.add(station)
    pickedUuids.add(station.uuid)
    if (key.isNotEmpty()) pickedKeys.add(key)
    return true
  }

  fun collectFrom(candidates: List<Station>) {
    if (candidates.isEmpty() || result.size >= limit) return

    val targetLat = target.latitude
    val targetLon = target.longitude
    if (targetLat != null && targetLon != null) {
      candidates
        .mapNotNull { candidate ->
          val lat = candidate.latitude ?: return@mapNotNull null
          val lon = candidate.longitude ?: return@mapNotNull null
          val km = distanceKm(targetLat, targetLon, lat, lon)
          if (km <= NEARBY_MAX_RADIUS_KM) candidate to km else null
        }
        .sortedWith(
          compareBy<Pair<Station, Double>> { it.second }
            .thenByDescending { stationQualityScore(it.first, failedIds) },
        )
        .forEach { (station, _) ->
          if (result.size >= limit) return
          tryAdd(station)
        }
    }

    if (result.size >= limit) return

    val targetCity = normalizeRegionForMatch(target.city.orEmpty(), target.country)
    val targetState = normalizeRegionForMatch(target.state.orEmpty(), target.country)
    if (targetCity.isNotEmpty() || targetState.isNotEmpty()) {
      candidates
        .filter { candidate ->
          sameCountryOrUnknown(target, candidate) && (
            (targetCity.isNotEmpty() && fieldMatchesRegion(candidate.city, candidate.country, targetCity)) ||
              (targetState.isNotEmpty() && fieldMatchesRegion(candidate.state, candidate.country, targetState)) ||
              (targetCity.isNotEmpty() && fieldMatchesRegion(candidate.state, candidate.country, targetCity)) ||
              (targetState.isNotEmpty() && fieldMatchesRegion(candidate.city, candidate.country, targetState))
            )
        }
        .sortedByDescending { stationQualityScore(it, failedIds) }
        .forEach { station ->
          if (result.size >= limit) return
          tryAdd(station)
        }
    }

    if (result.size >= limit) return

    val targetCountry = target.country.trim()
    val targetLangs = normalizeLanguages(target.language).map { it.lowercase() }.toSet()
    if (targetCountry.isNotEmpty() && targetLangs.isNotEmpty()) {
      candidates
        .filter { candidate ->
          candidate.country.equals(targetCountry, ignoreCase = true) &&
            normalizeLanguages(candidate.language).any { it.lowercase() in targetLangs }
        }
        .sortedByDescending { stationQualityScore(it, failedIds) }
        .forEach { station ->
          if (result.size >= limit) return
          tryAdd(station)
        }
    }

    if (result.size >= limit) return

    if (targetCountry.isNotEmpty()) {
      candidates
        .filter { candidate -> candidate.country.equals(targetCountry, ignoreCase = true) }
        .sortedByDescending { stationQualityScore(it, failedIds) }
        .forEach { station ->
          if (result.size >= limit) return
          tryAdd(station)
        }
    }
  }

  collectFrom(working)
  if (result.size < limit && failed.isNotEmpty()) {
    collectFrom(failed)
  }

  return result
}

private fun sameCountryOrUnknown(a: Station, b: Station): Boolean {
  val ca = a.country.trim()
  val cb = b.country.trim()
  return ca.isEmpty() || cb.isEmpty() || ca.equals(cb, ignoreCase = true)
}

private fun cleanRegionLabel(
  raw: String?,
  stationCountry: String,
  knownCountries: Set<String>,
): String? {
  if (raw.isNullOrBlank()) return null

  var cleaned = raw
    .trim()
    .replace(Regex("^[\\s.,;:\\-_/|()\\[\\]\"']+"), "")
    .replace(Regex("[\\s.,;:\\-_/|()\\[\\]\"']+$"), "")
    .replace(Regex("\\s+"), " ")
    .trim()

  val trimmedCountry = stationCountry.trim()
  if (trimmedCountry.isNotEmpty()) {
    val suffix = ", $trimmedCountry"
    if (cleaned.endsWith(suffix, ignoreCase = true)) {
      cleaned = cleaned.dropLast(suffix.length).trim()
    }
  }

  if (cleaned.length < 2) return null
  if (cleaned.all { it.isDigit() || !it.isLetter() }) return null

  val lower = cleaned.lowercase()
  if (lower in REGION_NOISE_WORDS) return null
  if (lower in knownCountries) return null
  if (lower.removePrefix("the ").trim() in knownCountries) return null

  return toTitleCaseRegion(cleaned)
}

private fun toTitleCaseRegion(value: String): String {
  val words = value.split(' ').filter { it.isNotEmpty() }
  return words.mapIndexed { wordIndex, word ->
    word.split('-').mapIndexed { partIndex, part ->
      if (part.isEmpty()) {
        ""
      } else {
        val lower = part.lowercase()
        val isFirst = wordIndex == 0 && partIndex == 0
        if (!isFirst && lower in REGION_LOWERCASE_CONNECTORS) {
          lower
        } else {
          lower.replaceFirstChar { ch -> ch.titlecase() }
        }
      }
    }.joinToString("-")
  }.joinToString(" ")
}

private fun normalizeRegionForMatch(raw: String, stationCountry: String): String {
  var cleaned = raw
    .trim()
    .replace(Regex("^[\\s.,;:\\-_/|()\\[\\]\"']+"), "")
    .replace(Regex("[\\s.,;:\\-_/|()\\[\\]\"']+$"), "")
    .replace(Regex("\\s+"), " ")
    .trim()
  val trimmedCountry = stationCountry.trim()
  if (trimmedCountry.isNotEmpty()) {
    val suffix = ", $trimmedCountry"
    if (cleaned.endsWith(suffix, ignoreCase = true)) {
      cleaned = cleaned.dropLast(suffix.length).trim()
    }
  }
  return cleaned.lowercase()
}

private fun fieldMatchesRegion(field: String?, stationCountry: String, normalizedWanted: String): Boolean {
  if (field.isNullOrBlank()) return false
  val full = normalizeRegionForMatch(field, stationCountry)
  if (full == normalizedWanted) return true
  if (',' in field) {
    return field.split(',').any { part ->
      normalizeRegionForMatch(part, stationCountry) == normalizedWanted
    }
  }
  return false
}
