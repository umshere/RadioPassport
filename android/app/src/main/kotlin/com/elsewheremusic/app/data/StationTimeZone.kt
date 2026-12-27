package com.elsewheremusic.app.data

import java.time.ZoneId
import java.util.Locale
import kotlin.math.abs

/** IANA reference locations index the device's zone rules by ISO country code. */
internal object StationTimeZone {
  private data class Reference(val zone: ZoneId, val longitude: Double, val comment: String)

  private val mostAreas = Regex("\\bmost\\b", RegexOption.IGNORE_CASE)

  private val byCountry: Map<String, List<Reference>> by lazy {
    val availableIds = ZoneId.getAvailableZoneIds()
    val stream = StationTimeZone::class.java.getResourceAsStream("/elsewhere/zone.tab")
      ?: return@lazy emptyMap()
    stream.bufferedReader()
      .useLines { lines ->
        lines.filter { it.isNotBlank() && !it.startsWith('#') }
          .mapNotNull { line ->
            val parts = line.split('\t')
            if (parts.size < 3) return@mapNotNull null
            val country = parts[0]
            val coordinates = parts[1]
            val id = parts[2]
            if (id !in availableIds) return@mapNotNull null
            val longitudeStart = coordinates.indexOfAny(charArrayOf('+', '-'), startIndex = 1)
            if (longitudeStart < 0) return@mapNotNull null
            val degrees = coordinates.substring(longitudeStart + 1, longitudeStart + 4).toInt()
            val minutes = coordinates.substring(longitudeStart + 4, longitudeStart + 6).toInt()
            val seconds = coordinates.substring(longitudeStart + 6).toIntOrNull() ?: 0
            val sign = if (coordinates[longitudeStart] == '-') -1 else 1
            country to Reference(
              zone = ZoneId.of(id),
              longitude = sign * (degrees + minutes / 60.0 + seconds / 3600.0),
              comment = parts.getOrElse(3) { "" },
            )
          }
          .groupBy({ it.first }, { it.second })
      }
  }

  fun resolve(countryCode: String?, longitude: Double): ZoneId? {
    val code = countryCode?.trim()?.uppercase(Locale.ROOT)?.takeIf { it.isNotEmpty() } ?: return null
    val zones = byCountry[code] ?: return null
    return zones.singleOrNull()?.zone ?: zones.minByOrNull { reference ->
      val delta = abs(reference.longitude - longitude) % 360
      minOf(delta, 360 - delta)
    }?.zone
  }

  /** Zones listed for this ISO code, in zone.tab order. Empty when the code is unknown. */
  fun zones(countryCode: String?): List<ZoneId> {
    val code = countryCode?.trim()?.uppercase(Locale.ROOT)?.takeIf { it.isNotEmpty() } ?: return emptyList()
    return byCountry[code].orEmpty().map { it.zone }
  }

  /**
   * One zone to stand for the country. A single listed zone is used as-is.
   * Otherwise the zone whose note says "most", closest to the median longitude
   * of every listed place. Null when the code is not in zone.tab.
   */
  fun representativeZone(countryCode: String?): ZoneId? {
    val code = countryCode?.trim()?.uppercase(Locale.ROOT)?.takeIf { it.isNotEmpty() } ?: return null
    val listed = byCountry[code] ?: return null
    if (listed.size == 1) return listed.first().zone
    val marked = listed.filter { mostAreas.containsMatchIn(it.comment) }
    val pool = if (marked.isNotEmpty()) marked else listed
    val longitudes = listed.map { it.longitude }.sorted()
    val mid = longitudes.size / 2
    val median = if (longitudes.size % 2 == 1) {
      longitudes[mid]
    } else {
      (longitudes[mid - 1] + longitudes[mid]) / 2.0
    }
    val order = listed.withIndex().associate { it.value.zone.id to it.index }
    return pool.minWith(
      compareBy<Reference>({ abs(it.longitude - median) }, { order[it.zone.id] ?: 0 }),
    ).zone
  }
}
