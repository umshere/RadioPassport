package com.elsewheremusic.app.ui.night.atlas

import com.elsewheremusic.app.data.CountryItem
import com.elsewheremusic.app.data.HourBucket
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.data.StationTimeZone
import java.time.Instant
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

internal fun stationCountNumber(count: Int): String =
  java.text.NumberFormat.getIntegerInstance().format(count.coerceAtLeast(0))

internal fun stationCountLabel(count: Int): String {
  val n = count.coerceAtLeast(0)
  val number = stationCountNumber(n)
  return if (n == 1) "1 station" else "$number stations"
}

/** Share of the busiest country in this list. Zero when nothing is on the air. */
internal fun countShare(count: Int, peak: Int): Float {
  if (peak <= 0) return 0f
  return (count.coerceAtLeast(0).toFloat() / peak.toFloat()).coerceIn(0f, 1f)
}

/** Same civil buckets as the Hall sky. */
internal fun hourBucketFor(zone: ZoneId, now: Instant): HourBucket {
  val hour = now.atZone(zone).hour
  return when (hour) {
    in 5..8 -> HourBucket.DAWN
    in 9..16 -> HourBucket.MIDDAY
    in 17..20 -> HourBucket.DUSK
    else -> HourBucket.NIGHT
  }
}

internal data class CountryHourCue(
  val bucket: HourBucket,
  /** True when every zone listed for the country is in [bucket] at this instant. */
  val wholeCountry: Boolean,
)

/** Null when zone.tab has no entry for the code. The clock stays at the row. */
internal fun countryHourCue(isoCode: String, now: Instant): CountryHourCue? {
  val zones = StationTimeZone.zones(isoCode)
  if (zones.isEmpty()) return null
  val zone = StationTimeZone.representativeZone(isoCode) ?: return null
  val bucket = hourBucketFor(zone, now)
  return CountryHourCue(bucket, wholeCountry = zones.all { hourBucketFor(it, now) == bucket })
}

internal data class PlaceSection(
  val key: String,
  val title: String,
  val countries: List<CountryItem>,
)

/**
 * Continent sections when the ISO map knows the code. Anything else sits under
 * its letter. The hour is not a section: it changes through the day, and the
 * row draws it.
 */
internal fun groupPlaces(countries: List<CountryItem>): List<PlaceSection> {
  if (countries.isEmpty()) return emptyList()
  val buckets = LinkedHashMap<String, MutableList<CountryItem>>()
  val titles = HashMap<String, String>()
  for (country in countries) {
    val continent = continentOf(country.isoCode)
    val key: String
    val title: String
    if (continent != null) {
      key = "c:$continent"
      title = continent
    } else {
      val letter = indexLetter(country.shortName())
      key = "l:$letter"
      title = letter
    }
    buckets.getOrPut(key) { mutableListOf() }.add(country)
    titles.putIfAbsent(key, title)
  }
  return buckets.entries
    .sortedBy { sectionRank(it.key) }
    .map { (key, list) ->
      PlaceSection(
        key = key,
        title = titles[key] ?: key,
        countries = list.sortedWith(
          compareBy({ it.shortName().lowercase(Locale.ROOT) }, { it.isoCode }, { it.name }),
        ),
      )
    }
}

/** Same ISO map as app/utils/geography.ts. Null means the code is not in it. */
internal fun continentOf(isoCode: String): String? {
  val code = isoCode.trim().uppercase(Locale.ROOT)
  if (code.length != 2) return null
  return ContinentMap[code]
}

private fun indexLetter(name: String): String {
  val letter = name.firstOrNull { it.isLetter() }?.uppercaseChar()
  return letter?.toString() ?: "#"
}

private fun sectionRank(key: String): Int {
  if (key.startsWith("c:")) {
    val name = key.removePrefix("c:")
    val index = ContinentOrder.indexOf(name)
    return if (index >= 0) index else ContinentOrder.size
  }
  val letter = key.removePrefix("l:")
  if (letter == "#") return 10_000
  return 1_000 + (letter.firstOrNull()?.code ?: 0)
}

private val ContinentOrder = listOf(
  "Africa",
  "Asia",
  "Europe",
  "North America",
  "South America",
  "Australia",
)

private val ContinentMap: Map<String, String> = mapOf(
  "DZ" to "Africa", "AO" to "Africa", "BJ" to "Africa", "BW" to "Africa",
  "BF" to "Africa", "BI" to "Africa", "CM" to "Africa", "CV" to "Africa",
  "CF" to "Africa", "TD" to "Africa", "KM" to "Africa", "CD" to "Africa",
  "CG" to "Africa", "CI" to "Africa", "DJ" to "Africa", "EG" to "Africa",
  "GQ" to "Africa", "ER" to "Africa", "SZ" to "Africa", "ET" to "Africa",
  "GA" to "Africa", "GM" to "Africa", "GH" to "Africa", "GN" to "Africa",
  "GW" to "Africa", "KE" to "Africa", "LS" to "Africa", "LR" to "Africa",
  "LY" to "Africa", "MG" to "Africa", "MW" to "Africa", "ML" to "Africa",
  "MR" to "Africa", "MU" to "Africa", "YT" to "Africa", "MA" to "Africa",
  "MZ" to "Africa", "NA" to "Africa", "NE" to "Africa", "NG" to "Africa",
  "RE" to "Africa", "RW" to "Africa", "SH" to "Africa", "ST" to "Africa",
  "SN" to "Africa", "SC" to "Africa", "SL" to "Africa", "SO" to "Africa",
  "ZA" to "Africa", "SS" to "Africa", "SD" to "Africa", "TZ" to "Africa",
  "TG" to "Africa", "TN" to "Africa", "UG" to "Africa", "EH" to "Africa",
  "ZM" to "Africa", "ZW" to "Africa", "AE" to "Asia", "AF" to "Asia",
  "AM" to "Asia", "AZ" to "Asia", "BH" to "Asia", "BD" to "Asia",
  "BT" to "Asia", "BN" to "Asia", "KH" to "Asia", "CN" to "Asia",
  "GE" to "Asia", "HK" to "Asia", "IN" to "Asia", "ID" to "Asia",
  "IR" to "Asia", "IQ" to "Asia", "IL" to "Asia", "JP" to "Asia",
  "JO" to "Asia", "KZ" to "Asia", "KW" to "Asia", "KG" to "Asia",
  "LA" to "Asia", "LB" to "Asia", "MO" to "Asia", "MY" to "Asia",
  "MV" to "Asia", "MN" to "Asia", "MM" to "Asia", "NP" to "Asia",
  "KP" to "Asia", "OM" to "Asia", "PK" to "Asia", "PH" to "Asia",
  "QA" to "Asia", "SA" to "Asia", "SG" to "Asia", "KR" to "Asia",
  "LK" to "Asia", "SY" to "Asia", "TW" to "Asia", "TJ" to "Asia",
  "TH" to "Asia", "TL" to "Asia", "TR" to "Asia", "TM" to "Asia",
  "UZ" to "Asia", "VN" to "Asia", "YE" to "Asia", "AL" to "Europe",
  "AD" to "Europe", "AT" to "Europe", "BY" to "Europe", "BE" to "Europe",
  "BA" to "Europe", "BG" to "Europe", "HR" to "Europe", "CY" to "Europe",
  "CZ" to "Europe", "DK" to "Europe", "EE" to "Europe", "FO" to "Europe",
  "FI" to "Europe", "FR" to "Europe", "DE" to "Europe", "GI" to "Europe",
  "GR" to "Europe", "VA" to "Europe", "HU" to "Europe", "IS" to "Europe",
  "IE" to "Europe", "IM" to "Europe", "IT" to "Europe", "XK" to "Europe",
  "LV" to "Europe", "LI" to "Europe", "LT" to "Europe", "LU" to "Europe",
  "MT" to "Europe", "MD" to "Europe", "MC" to "Europe", "ME" to "Europe",
  "NL" to "Europe", "MK" to "Europe", "NO" to "Europe", "PL" to "Europe",
  "PT" to "Europe", "RO" to "Europe", "RU" to "Europe", "SM" to "Europe",
  "RS" to "Europe", "SK" to "Europe", "SI" to "Europe", "ES" to "Europe",
  "SE" to "Europe", "CH" to "Europe", "UA" to "Europe", "GB" to "Europe",
  "AX" to "Europe", "AG" to "North America", "BS" to "North America", "BB" to "North America",
  "BZ" to "North America", "BM" to "North America", "CA" to "North America", "KY" to "North America",
  "CR" to "North America", "CU" to "North America", "DM" to "North America", "DO" to "North America",
  "SV" to "North America", "GL" to "North America", "GD" to "North America", "GP" to "North America",
  "GT" to "North America", "HT" to "North America", "HN" to "North America", "JM" to "North America",
  "MQ" to "North America", "MX" to "North America", "NI" to "North America", "PA" to "North America",
  "PR" to "North America", "KN" to "North America", "LC" to "North America", "PM" to "North America",
  "VC" to "North America", "TT" to "North America", "TC" to "North America", "US" to "North America",
  "VI" to "North America", "AS" to "Australia", "AU" to "Australia", "CK" to "Australia",
  "FJ" to "Australia", "PF" to "Australia", "GU" to "Australia", "KI" to "Australia",
  "MH" to "Australia", "FM" to "Australia", "NR" to "Australia", "NC" to "Australia",
  "NZ" to "Australia", "NU" to "Australia", "NF" to "Australia", "MP" to "Australia",
  "PW" to "Australia", "PG" to "Australia", "WS" to "Australia", "SB" to "Australia",
  "TK" to "Australia", "TO" to "Australia", "TV" to "Australia", "VU" to "Australia",
  "WF" to "Australia", "AR" to "South America", "BO" to "South America", "BR" to "South America",
  "CL" to "South America", "CO" to "South America", "EC" to "South America", "FK" to "South America",
  "GF" to "South America", "GY" to "South America", "PY" to "South America", "PE" to "South America",
  "SR" to "South America", "UY" to "South America", "VE" to "South America",
)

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
