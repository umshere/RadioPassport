package com.elsewheremusic.app.ui.night.atlas

import com.elsewheremusic.app.data.CountryItem
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.data.StationTimeZone
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale
import kotlin.math.roundToInt

/** Short English country name from the ISO code. The catalog name is what selection uses. */
internal fun CountryItem.shortName(): String {
  val code = isoCode.trim().uppercase(Locale.ROOT)
  val fromIso = if (code.length == 2 && code.all { it in 'A'..'Z' }) {
    runCatching {
      Locale.Builder().setRegion(code).build().getDisplayCountry(Locale.ENGLISH)
    }.getOrNull()?.takeIf { it.isNotBlank() && !it.equals(code, ignoreCase = true) }
  } else {
    null
  }
  val base = fromIso ?: name.trim()
  return base.removePrefix("The ").removePrefix("the ").trim().ifBlank { code.ifBlank { name } }
}

internal fun shortCountryLabel(name: String, countries: List<CountryItem>): String {
  val match = countries.firstOrNull { it.name.equals(name, ignoreCase = true) }
  if (match != null) return match.shortName()
  return name.removePrefix("The ").removePrefix("the ").trim().ifBlank { name }
}

internal fun stationCountLabel(count: Int): String {
  val n = count.coerceAtLeast(0)
  return if (n == 1) "1 station" else "${java.text.NumberFormat.getIntegerInstance().format(n)} stations"
}

internal data class CityGroup(
  val key: String,
  val title: String,
  val stations: List<Station>,
  /**
   * Zone printed on this city heading. Null when the country has a single zone
   * (that clock sits in the header) or an earlier city already printed this zone.
   * The Elsewhere group never carries a clock.
   */
  val clockZone: ZoneId?,
)

internal data class CountryLayout(
  val groups: List<CityGroup>,
  /** One zone for the whole register: show it once, above the cities. */
  val headerZone: ZoneId?,
  val hasElsewhere: Boolean,
)

internal fun layoutCountry(countryLabel: String, stations: List<Station>): CountryLayout {
  val withCity = LinkedHashMap<String, MutableList<Station>>()
  val titles = HashMap<String, String>()
  val withoutCity = mutableListOf<Station>()
  for (station in stations) {
    val city = station.city?.trim().orEmpty()
    if (city.isEmpty()) {
      withoutCity.add(station)
    } else {
      val key = city.lowercase(Locale.ROOT)
      withCity.getOrPut(key) { mutableListOf() }.add(station)
      titles.putIfAbsent(key, city)
    }
  }

  val cities = withCity
    .map { (key, list) ->
      Triple(key, titles[key] ?: key, list to list.firstNotNullOfOrNull { stationZone(it) })
    }
    .sortedBy { it.second.lowercase(Locale.ROOT) }

  val zones = buildList {
    cities.forEach { (_, _, pair) -> pair.second?.let(::add) }
    withoutCity.firstNotNullOfOrNull { stationZone(it) }?.let(::add)
  }.distinct()
  val headerZone = zones.singleOrNull()
  val seen = HashSet<ZoneId>()
  val groups = cities.map { (key, title, pair) ->
    val (list, zone) = pair
    val show = headerZone == null && zone != null && seen.add(zone)
    CityGroup(key, title, list, if (show) zone else null)
  }
  val elsewhere = if (withoutCity.isNotEmpty()) {
    listOf(CityGroup(key = "elsewhere", title = "Elsewhere in $countryLabel", stations = withoutCity, clockZone = null))
  } else {
    emptyList()
  }
  return CountryLayout(groups + elsewhere, headerZone, hasElsewhere = withoutCity.isNotEmpty())
}

internal fun countryNote(layout: CountryLayout, stationCount: Int): String? {
  if (stationCount == 0) return null
  val clock = when {
    layout.headerZone != null -> "One time zone: one clock, above."
    layout.groups.any { it.clockZone != null } -> "One clock for each time zone."
    else -> "No clock: coordinates were not reported."
  }
  val rest = if (layout.hasElsewhere) "Stations that report no city sit under Elsewhere." else null
  return listOfNotNull(clock, rest).joinToString(" ")
}

/** Language and tags the station actually sent. Null when it sent neither. */
internal fun stationFacts(station: Station): String? {
  val language = station.language?.trim()?.takeIf { it.isNotEmpty() }?.let(::readableToken)
  val tags = station.resolvedTags.take(2).map(::readableToken)
  return (listOfNotNull(language) + tags).distinct().take(3).joinToString(" · ").takeIf { it.isNotEmpty() }
}

internal fun artistInitials(label: String): String {
  val parts = label.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }
  return when {
    parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}".uppercase(Locale.ROOT)
    parts.size == 1 -> parts[0].first().uppercaseChar().toString()
    else -> "·"
  }
}

private fun readableToken(raw: String): String =
  raw.trim().replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }

private fun stationZone(station: Station): ZoneId? {
  val lon = station.longitude?.takeIf { it in -180.0..180.0 } ?: return null
  if (station.latitude?.let { it in -90.0..90.0 } != true) return null
  return StationTimeZone.resolve(station.countryCode, lon)
    ?: ZoneOffset.ofTotalSeconds(((lon / 15.0) * 3600.0).roundToInt().coerceIn(-43200, 50400))
}
