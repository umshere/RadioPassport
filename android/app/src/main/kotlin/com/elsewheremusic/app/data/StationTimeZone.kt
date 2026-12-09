package com.elsewheremusic.app.data

import java.time.ZoneId
import java.util.Locale
import kotlin.math.abs

/** IANA reference locations index the device's zone rules by ISO country code. */
internal object StationTimeZone {
  private data class Reference(val zone: ZoneId, val longitude: Double)

  private val byCountry: Map<String, List<Reference>> by lazy {
    val availableIds = ZoneId.getAvailableZoneIds()
    requireNotNull(StationTimeZone::class.java.getResourceAsStream("/elsewhere/zone.tab"))
      .bufferedReader()
      .useLines { lines ->
        lines.filter { it.isNotBlank() && !it.startsWith('#') }
          .mapNotNull { line ->
            val (country, coordinates, id) = line.split('\t', limit = 4)
            if (id !in availableIds) return@mapNotNull null
            val longitudeStart = coordinates.indexOfAny(charArrayOf('+', '-'), startIndex = 1)
            val degrees = coordinates.substring(longitudeStart + 1, longitudeStart + 4).toInt()
            val minutes = coordinates.substring(longitudeStart + 4, longitudeStart + 6).toInt()
            val seconds = coordinates.substring(longitudeStart + 6).toIntOrNull() ?: 0
            val sign = if (coordinates[longitudeStart] == '-') -1 else 1
            country to Reference(ZoneId.of(id), sign * (degrees + minutes / 60.0 + seconds / 3600.0))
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
}
