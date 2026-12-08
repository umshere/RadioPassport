package com.elsewheremusic.app.data

/**
 * Live-verified, high-reliability public radio feeds kept on hand so key regional
 * rooms (Kerala / Malayalam, India) and independent global stations remain tunable
 * even when upstream directory mirrors thin out or drop entries.
 *
 * Coordinates are set strictly at verified city level; regional/online feeds without
 * a single studio city leave latitude and longitude null.
 */
object CuratedStations {

  val all: List<Station> = listOf(
    Station(
      uuid = "ew-curated-air-malayalam-thiruvananthapuram",
      name = "AIR Malayalam",
      url = "https://air.pc.cdn.bitgravity.com/air/live/pbaudio230/chunklist.m3u8",
      streamUrl = "https://air.pc.cdn.bitgravity.com/air/live/pbaudio230/chunklist.m3u8",
      country = "India",
      countryCode = "IN",
      state = "Kerala",
      city = "Thiruvananthapuram",
      latitude = 8.5241,
      longitude = 76.9366,
      language = "Malayalam",
      tags = "malayalam,akashvani,all india radio,kerala,public radio",
      tagList = listOf("malayalam", "akashvani", "all india radio", "kerala", "public radio"),
      bitrate = 96,
      codec = "AAC",
      homepage = "https://akashvani.gov.in/radio/live.php",
      hls = true,
      clickCount = 120,
    ),
    Station(
      uuid = "ew-curated-ananthapuri-fm-thiruvananthapuram",
      name = "Ananthapuri FM",
      url = "https://air.pc.cdn.bitgravity.com/air/live/pbaudio229/chunklist.m3u8",
      streamUrl = "https://air.pc.cdn.bitgravity.com/air/live/pbaudio229/chunklist.m3u8",
      country = "India",
      countryCode = "IN",
      state = "Kerala",
      city = "Thiruvananthapuram",
      latitude = 8.5241,
      longitude = 76.9366,
      language = "Malayalam",
      tags = "malayalam,fm,akashvani,thiruvananthapuram,kerala,film",
      tagList = listOf("malayalam", "fm", "akashvani", "thiruvananthapuram", "kerala", "film"),
      bitrate = 96,
      codec = "AAC",
      homepage = "https://akashvani.gov.in/radio/live.php",
      hls = true,
      clickCount = 110,
    ),
    Station(
      uuid = "ew-curated-akashvani-kochi",
      name = "Akashvani Kochi",
      url = "https://radio.wavespb.com/live/70400e7510e87cdf/70400e7510e87cdf.m3u8",
      streamUrl = "https://radio.wavespb.com/live/70400e7510e87cdf/70400e7510e87cdf.m3u8",
      country = "India",
      countryCode = "IN",
      state = "Kerala",
      city = "Kochi",
      latitude = 9.9312,
      longitude = 76.2673,
      language = "Malayalam",
      tags = "malayalam,akashvani,all india radio,kochi,kerala,public radio",
      tagList = listOf("malayalam", "akashvani", "all india radio", "kochi", "kerala", "public radio"),
      bitrate = 96,
      codec = "AAC",
      homepage = "https://akashvani.gov.in/radio/live.php",
      hls = true,
      clickCount = 95,
    ),
    Station(
      uuid = "ew-curated-radio-kochi",
      name = "Radio Kochi 90 FM",
      url = "https://d3caeelfr0kslf.cloudfront.net/radiokochi.m3u8",
      streamUrl = "https://d3caeelfr0kslf.cloudfront.net/radiokochi.m3u8",
      country = "India",
      countryCode = "IN",
      state = "Kerala",
      city = "Kochi",
      latitude = 9.9312,
      longitude = 76.2673,
      language = "Malayalam",
      tags = "malayalam,kochi,kerala,community,film,hits",
      tagList = listOf("malayalam", "kochi", "kerala", "community", "film", "hits"),
      bitrate = 96,
      codec = "AAC",
      homepage = "https://www.radiokochi.com/",
      hls = true,
      clickCount = 90,
    ),
    Station(
      uuid = "ew-curated-akashvani-kannur",
      name = "Akashvani Kannur",
      url = "https://radio.wavespb.com/live/b82c91a395fc4a7d/b82c91a395fc4a7d.m3u8",
      streamUrl = "https://radio.wavespb.com/live/b82c91a395fc4a7d/b82c91a395fc4a7d.m3u8",
      country = "India",
      countryCode = "IN",
      state = "Kerala",
      city = "Kannur",
      latitude = 11.8745,
      longitude = 75.3704,
      language = "Malayalam",
      tags = "malayalam,akashvani,all india radio,kannur,malabar,kerala",
      tagList = listOf("malayalam", "akashvani", "all india radio", "kannur", "malabar", "kerala"),
      bitrate = 96,
      codec = "AAC",
      homepage = "https://akashvani.gov.in/radio/live.php",
      hls = true,
      clickCount = 80,
    ),
    Station(
      uuid = "ew-curated-radio-digital-malayali",
      name = "Radio Digital Malayali",
      url = "https://radio.digitalmalayali.in/listen/stream/radio.mp3",
      streamUrl = "https://radio.digitalmalayali.in/listen/stream/radio.mp3",
      country = "India",
      countryCode = "IN",
      state = "Kerala",
      city = null,
      latitude = null,
      longitude = null,
      language = "Malayalam",
      tags = "malayalam,mollywood,lofi,indie,kerala",
      tagList = listOf("malayalam", "mollywood", "lofi", "indie", "kerala"),
      bitrate = 128,
      codec = "MP3",
      homepage = "https://radio.digitalmalayali.in/",
      hls = false,
      clickCount = 105,
    ),
    Station(
      uuid = "ew-curated-radio-keral",
      name = "Radio Keral",
      url = "https://ice31.securenetsystems.net/RADIOKERAL",
      streamUrl = "https://ice31.securenetsystems.net/RADIOKERAL",
      country = "India",
      countryCode = "IN",
      state = "Kerala",
      city = null,
      latitude = null,
      longitude = null,
      language = "Malayalam",
      tags = "malayalam,kerala,film,melodies,hits",
      tagList = listOf("malayalam", "kerala", "film", "melodies", "hits"),
      bitrate = 192,
      codec = "AAC",
      homepage = "https://ice31.securenetsystems.net/RADIOKERAL",
      hls = false,
      clickCount = 85,
    ),
    Station(
      uuid = "ew-curated-radio-malabar",
      name = "Radio Malabar",
      url = "https://d98pmgd7by0qx.cloudfront.net/radiomalabar.m3u8",
      streamUrl = "https://d98pmgd7by0qx.cloudfront.net/radiomalabar.m3u8",
      country = "India",
      countryCode = "IN",
      state = "Kerala",
      city = null,
      latitude = null,
      longitude = null,
      language = "Malayalam",
      tags = "malayalam,malabar,kerala,film,music",
      tagList = listOf("malayalam", "malabar", "kerala", "film", "music"),
      bitrate = 96,
      codec = "AAC",
      homepage = "https://www.radiomalabar.in/",
      hls = true,
      clickCount = 78,
    ),
    Station(
      uuid = "ew-curated-luminous-radio",
      name = "Luminous Radio",
      url = "https://patmos.cdnstream.com/proxy/luminous/?mp=/stream",
      streamUrl = "https://patmos.cdnstream.com/proxy/luminous/?mp=/stream",
      country = "India",
      countryCode = "IN",
      state = "Kerala",
      city = null,
      latitude = null,
      longitude = null,
      language = "Malayalam",
      tags = "malayalam,kerala,devotional,spiritual,music",
      tagList = listOf("malayalam", "kerala", "devotional", "spiritual", "music"),
      bitrate = 128,
      codec = "MP3",
      homepage = "https://www.luminousradio.com/",
      hls = false,
      clickCount = 75,
    ),
    Station(
      uuid = "ew-curated-air-vividh-bharati-mumbai",
      name = "Akashvani Vividh Bharati",
      url = "https://air.pc.cdn.bitgravity.com/air/live/pbaudio001/chunklist.m3u8",
      streamUrl = "https://air.pc.cdn.bitgravity.com/air/live/pbaudio001/chunklist.m3u8",
      country = "India",
      countryCode = "IN",
      state = "Maharashtra",
      city = "Mumbai",
      latitude = 19.0760,
      longitude = 72.8777,
      language = "Hindi",
      tags = "hindi,classic,film,akashvani,all india radio,mumbai",
      tagList = listOf("hindi", "classic", "film", "akashvani", "all india radio", "mumbai"),
      bitrate = 96,
      codec = "AAC",
      homepage = "https://akashvani.gov.in/radio/live.php",
      hls = true,
      clickCount = 240,
    ),
    Station(
      uuid = "ew-curated-kexp-seattle",
      name = "KEXP 90.3 FM",
      url = "https://kexp.streamguys1.com/kexp160.aac",
      streamUrl = "https://kexp.streamguys1.com/kexp160.aac",
      country = "United States",
      countryCode = "US",
      state = "Washington",
      city = "Seattle",
      latitude = 47.6205,
      longitude = -122.3493,
      language = "English",
      tags = "indie,alternative,rock,live,eclectic,seattle",
      tagList = listOf("indie", "alternative", "rock", "live", "eclectic", "seattle"),
      bitrate = 160,
      codec = "AAC",
      homepage = "https://www.kexp.org/",
      hls = false,
      clickCount = 420,
    ),
    Station(
      uuid = "ew-curated-radio-paradise-main",
      name = "Radio Paradise",
      url = "https://stream.radioparadise.com/aac-320",
      streamUrl = "https://stream.radioparadise.com/aac-320",
      country = "United States",
      countryCode = "US",
      state = "California",
      city = null,
      latitude = null,
      longitude = null,
      language = "English",
      tags = "eclectic,indie,rock,folk,world,listener-supported",
      tagList = listOf("eclectic", "indie", "rock", "folk", "world", "listener-supported"),
      bitrate = 320,
      codec = "AAC",
      homepage = "https://radioparadise.com/",
      hls = false,
      clickCount = 520,
    ),
    Station(
      uuid = "ew-curated-fip-paris",
      name = "FIP",
      url = "https://icecast.radiofrance.fr/fip-hifi.aac",
      streamUrl = "https://icecast.radiofrance.fr/fip-hifi.aac",
      country = "France",
      countryCode = "FR",
      state = "Île-de-France",
      city = "Paris",
      latitude = 48.8566,
      longitude = 2.3522,
      language = "French",
      tags = "eclectic,jazz,groove,world,chanson,paris,radio france",
      tagList = listOf("eclectic", "jazz", "groove", "world", "chanson", "paris", "radio france"),
      bitrate = 192,
      codec = "AAC",
      homepage = "https://www.radiofrance.fr/fip",
      hls = false,
      clickCount = 380,
    ),
    Station(
      uuid = "ew-curated-nts-london",
      name = "NTS Radio 1",
      url = "https://stream-relay-geo.ntslive.net/stream",
      streamUrl = "https://stream-relay-geo.ntslive.net/stream",
      country = "United Kingdom",
      countryCode = "GB",
      state = "England",
      city = "London",
      latitude = 51.5072,
      longitude = -0.1276,
      language = "English",
      tags = "electronic,underground,eclectic,ambient,post-punk,london",
      tagList = listOf("electronic", "underground", "eclectic", "ambient", "post-punk", "london"),
      bitrate = 128,
      codec = "MP3",
      homepage = "https://www.nts.live/",
      hls = false,
      clickCount = 360,
    ),
  )

  fun forCountry(country: String): List<Station> {
    val wanted = normalizeCountryLookup(country)
    if (wanted.isEmpty()) return emptyList()
    return all.filter { station -> matchesCountry(station, wanted) }
  }

  fun forCountryAndLanguage(country: String, language: String): List<Station> {
    val countryPool = if (country.isBlank()) all else forCountry(country)
    val wantedLang = language.trim()
    if (wantedLang.isEmpty()) return countryPool
    return countryPool.filter { station ->
      stationSpeaksLanguage(station, wantedLang) ||
        station.language.orEmpty().contains(wantedLang, ignoreCase = true)
    }
  }

  fun matchingQuery(terms: List<String>): List<Station> {
    val cleanedTerms = terms
      .map { it.trim().lowercase().replace(Regex("\\s+"), " ") }
      .filter { it.isNotEmpty() }
      .distinct()
    if (cleanedTerms.isEmpty()) return emptyList()

    val scored = all.mapNotNull { station ->
      val score = matchScore(station, cleanedTerms)
      if (score > 0) station to score else null
    }
    return scored
      .sortedWith(
        compareByDescending<Pair<Station, Int>> { it.second }
          .thenByDescending { it.first.clickCount ?: 0 },
      )
      .map { it.first }
  }

  private fun matchesCountry(station: Station, normalizedWanted: String): Boolean {
    val stationCountry = normalizeCountryLookup(station.country)
    if (stationCountry == normalizedWanted) return true
    val code = station.countryCode?.trim()?.lowercase().orEmpty()
    if (code.isNotEmpty() && code == normalizedWanted) return true
    val wantedCode = COUNTRY_CODE_ALIASES[normalizedWanted]
    return wantedCode != null && code.equals(wantedCode, ignoreCase = true)
  }

  private fun normalizeCountryLookup(raw: String): String {
    val cleaned = raw.trim().lowercase().replace(Regex("\\s+"), " ")
    return cleaned.removePrefix("the ").trim()
  }

  private fun matchScore(station: Station, terms: List<String>): Int {
    val fields = buildList {
      add(station.name.lowercase())
      station.city?.lowercase()?.let(::add)
      station.state?.lowercase()?.let(::add)
      add(station.country.lowercase())
      station.countryCode?.lowercase()?.let(::add)
      station.language?.lowercase()?.let(::add)
      normalizeLanguages(station.language).forEach { add(it.lowercase()) }
      station.tags?.lowercase()?.let(::add)
      station.resolvedTags.forEach { add(it.lowercase()) }
    }.filter { it.isNotBlank() }

    val combined = fields.joinToString(" ")
    var total = 0

    terms.forEachIndexed { index, term ->
      val priorityWeight = (3 - index).coerceAtLeast(1)
      val exactField = fields.any { it == term }
      val substringMatch = !exactField && fields.any { it.contains(term) }
      val tokenMatch = if (!exactField && !substringMatch && ' ' in term) {
        val tokens = term.split(' ').filter { it.isNotBlank() }
        tokens.isNotEmpty() && tokens.all { token -> combined.contains(token) }
      } else {
        false
      }

      total += when {
        exactField -> 40 * priorityWeight
        substringMatch -> 20 * priorityWeight
        tokenMatch -> 12 * priorityWeight
        else -> 0
      }
    }
    return total
  }

  private val COUNTRY_CODE_ALIASES: Map<String, String> = mapOf(
    "india" to "in",
    "in" to "in",
    "united states" to "us",
    "united states of america" to "us",
    "usa" to "us",
    "us" to "us",
    "united kingdom" to "gb",
    "great britain" to "gb",
    "uk" to "gb",
    "gb" to "gb",
    "france" to "fr",
    "fr" to "fr",
  )
}
