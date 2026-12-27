package com.elsewheremusic.app.data

import java.net.URI
import java.net.URISyntaxException
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

private fun parseUri(value: String): URI? = try {
  URI(value)
} catch (_: URISyntaxException) {
  null
}

private fun URI.isHttpNetworkUri(): Boolean =
  (scheme.equals("http", ignoreCase = true) || scheme.equals("https", ignoreCase = true)) &&
    host != null && rawUserInfo == null && (port == -1 || port in 1..65535)

internal fun httpUrlOrNull(value: String?): String? {
  val url = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
  val absoluteUrl = if (url.startsWith("//")) "https:$url" else url
  val uri = parseUri(absoluteUrl) ?: return null
  if (uri.isHttpNetworkUri()) return absoluteUrl

  // Some station hosts use DNS labels with underscores, which URI.getHost
  // rejects. Keep addresses accepted by the HTTP parser with a real authority.
  val authority = uri.rawAuthority ?: return null
  if ('@' in authority) return null
  return absoluteUrl.takeIf { it.toHttpUrlOrNull() != null }
}

private val ELSEWHERE_LINK_HOSTS = setOf("elsewheremusic.com", "www.elsewheremusic.com")

internal fun elsewhereLinkUri(value: String?, allowRelative: Boolean = false): URI? {
  val link = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
  val uri = parseUri(link) ?: return null
  if (allowRelative && link.startsWith("/") && !link.startsWith("//") &&
    uri.scheme == null && uri.rawAuthority == null
  ) return uri
  if (!uri.isHttpNetworkUri() || uri.host?.lowercase() !in ELSEWHERE_LINK_HOSTS) return null
  val defaultPort = if (uri.scheme.equals("https", ignoreCase = true)) 443 else 80
  return uri.takeIf { it.port == -1 || it.port == defaultPort }
}

@Serializable
data class CountryItem(
  val name: String = "",
  @SerialName("iso_3166_1") val isoCode: String = "",
  val stationcount: Int = 0,
)

data class SolarSkyInfo(
  val bucket: HourBucket,
  val clock: String,
  val localHour: Int,
  val localMinute: Int,
  val isMoon: Boolean,
  /** Horizontal position 0..1 across the sky lane (east to west). */
  val bodyX: Float,
  /** Vertical elevation 0..1 above the horizon line. */
  val bodyY: Float,
)

@Serializable
data class Station(
  val uuid: String = "",
  val name: String = "",
  val url: String = "",
  val streamUrl: String? = null,
  val favicon: String = "",
  val country: String = "",
  val countryCode: String? = null,
  val state: String? = null,
  val city: String? = null,
  val latitude: Double? = null,
  val longitude: Double? = null,
  val language: String? = null,
  val tags: String? = null,
  val tagList: List<String> = emptyList(),
  val bitrate: Int = 0,
  val codec: String? = null,
  val homepage: String? = null,
  val hls: Boolean? = null,
  val clickCount: Int? = null,
) {
  @Transient
  val playableUrl: String? = httpUrlOrNull(streamUrl) ?: httpUrlOrNull(url)

  internal fun withNetworkUrls(): Station = copy(
    url = httpUrlOrNull(url).orEmpty(),
    streamUrl = httpUrlOrNull(streamUrl),
    favicon = httpUrlOrNull(favicon).orEmpty(),
  )

  /** Primary display city/place for the sky flap and passport stamps. */
  val primaryCity: String
    get() = city?.takeIf { it.isNotBlank() }
      ?: state?.takeIf { it.isNotBlank() }
      ?: country.takeIf { it.isNotBlank() }
      ?: "Elsewhere"

  val placeLabel: String
    get() {
      val locality = city?.takeIf { it.isNotBlank() } ?: state?.takeIf { it.isNotBlank() }
      return when {
        locality != null && country.isNotBlank() -> "$locality, $country"
        country.isNotBlank() -> country
        locality != null -> locality
        else -> "Elsewhere"
      }
    }

  /** City or state only: a nearby card already shares the country. */
  val localityLabel: String?
    get() = city?.takeIf { it.isNotBlank() } ?: state?.takeIf { it.isNotBlank() }

  val hasCoordinates: Boolean
    get() = latitude != null && longitude != null

  val resolvedTags: List<String>
    get() = if (tagList.isNotEmpty()) {
      tagList
    } else {
      tags.orEmpty().split(",").map { it.trim() }.filter { it.isNotBlank() }
    }

  fun ticketShareUrl(): String = "https://elsewheremusic.com/t/$uuid"

  fun ticketShareText(): String =
    "Come and land in $primaryCity with me. $name, live on Elsewhere.\n${ticketShareUrl()}"

  /**
   * Computes the local civil clock and an approximate sky arc.
   * Stations without coordinates receive no clock and no sky body.
   */
  fun solarSky(nowUtc: Instant = Instant.now()): SolarSkyInfo? {
    val lon = longitude?.takeIf { it in -180.0..180.0 } ?: return null
    if (latitude?.let { it in -90.0..90.0 } != true) return null
    val zone = StationTimeZone.resolve(countryCode, lon) ?: ZoneOffset.ofTotalSeconds(
      ((lon / 15.0) * 3600.0).roundToInt().coerceIn(-43200, 50400),
    )
    val localDateTime = nowUtc.atZone(zone)
    val hour = localDateTime.hour
    val minute = localDateTime.minute
    val bucket = HourBucket.forHour(hour)
    val fractionalHour = hour + minute / 60.0
    val isDaytime = fractionalHour in 6.0..18.5
    val progress = if (isDaytime) {
      ((fractionalHour - 6.0) / 12.5).coerceIn(0.0, 1.0)
    } else {
      val nightHours = if (fractionalHour >= 18.5) fractionalHour - 18.5 else fractionalHour + 5.5
      (nightHours / 11.5).coerceIn(0.0, 1.0)
    }
    val elevation = sin(progress * PI).toFloat().coerceIn(0.08f, 0.92f)
    return SolarSkyInfo(
      bucket = bucket,
      clock = CLOCK_FORMATTER.format(localDateTime),
      localHour = hour,
      localMinute = minute,
      isMoon = !isDaytime,
      bodyX = progress.toFloat(),
      bodyY = elevation,
    )
  }

  fun localHourAndClock(nowUtc: Instant = Instant.now()): Pair<HourBucket, String>? =
    solarSky(nowUtc)?.let { it.bucket to it.clock }

  companion object {
    private val CLOCK_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
  }
}

enum class HourBucket(val label: String, val word: String) {
  DAWN("Dawn", "dawn"),
  MIDDAY("Midday", "midday"),
  DUSK("Dusk", "dusk"),
  NIGHT("Night", "night");

  companion object {
    /** The bucket for a local hour, cut by the hour bands in the shared vocabulary. */
    fun forHour(hour: Int): HourBucket {
      val band = Vocabulary.hours.first { if (it.start < it.end) hour >= it.start && hour < it.end else hour >= it.start || hour < it.end }
      return entries.first { it.label == band.bucket }
    }
  }
}

@Serializable
data class CatalogResponse(
  val stations: List<Station> = emptyList(),
  val countries: List<CountryItem> = emptyList(),
  val fetchedAt: String? = null,
  val error: String? = null,
)

@Serializable
data class SingleStationResponse(
  val station: Station? = null,
)

@Serializable
data class StampedStationRecord(
  val station: Station,
  val stampedAt: String = "",
  val postcardFact: String? = null,
)

@Serializable
data class NowPlayingTrack(
  val raw: String? = null,
  val title: String? = null,
  val artist: String? = null,
  val source: String? = null,
  val fetchedAt: String? = null,
) {
  val displayText: String?
    get() = when {
      !artist.isNullOrBlank() && !title.isNullOrBlank() -> "$artist — $title"
      !title.isNullOrBlank() -> title
      !raw.isNullOrBlank() -> raw
      else -> null
    }
}

@Serializable
data class NowPlayingResponse(
  val status: String = "empty",
  val track: NowPlayingTrack? = null,
  val reason: String? = null,
)

@Serializable
data class KeeperFactRequest(
  val kind: String,
  val name: String,
)

@Serializable
data class KeeperFactResponse(
  val fact: String? = null,
  val topic: String? = null,
  val kind: String? = null,
  val source: String? = null,
  val error: String? = null,
)

@Serializable
data class KeeperAskStation(
  val name: String,
  val country: String,
  val language: String? = null,
  val bitrate: Int? = null,
  val codec: String? = null,
  val tags: List<String> = emptyList(),
)

@Serializable
data class KeeperAskHour(
  val clock: String,
  val localHour: Int,
  val solar: String,
)

@Serializable
data class KeeperAskTrack(
  val artist: String? = null,
  val title: String? = null,
)

@Serializable
data class KeeperAskFacts(
  val station: KeeperAskStation,
  val city: String,
  val hour: KeeperAskHour? = null,
  val titles: String,
  val track: KeeperAskTrack? = null,
  val dossier: String? = null,
)

@Serializable
data class KeeperAskRequest(
  val question: String,
  val facts: KeeperAskFacts,
  /** What was last talked about, so "he" and "tell me more" have a subject. */
  val about: KeeperAskAbout? = null,
  val can: List<String> = listOf("act"),
)

@Serializable
data class KeeperAskAbout(
  val topic: String,
  val kind: String,
)

@Serializable
data class KeeperSubjectRequest(val name: String)

@Serializable
data class KeeperSubjectResponse(val subject: KeeperSubject? = null)

@Serializable
data class KeeperSubject(val title: String = "")

@Serializable
data class KeeperAskFind(
  val query: String = "",
  val label: String = "",
  val country: String? = null,
)

@Serializable
data class KeeperAskAction(
  val kind: String = "",
  val hour: String? = null,
)

@Serializable
data class KeeperAskResponse(
  val answer: String? = null,
  val state: String? = null,
  val intent: String? = null,
  val basis: String? = null,
  val source: String? = null,
  val error: String? = null,
  val topic: String? = null,
  val act: String? = null,
  val find: KeeperAskFind? = null,
  val action: KeeperAskAction? = null,
)

@Serializable
data class GenreTile(
  val slug: String = "",
  val name: String = "",
  val count: Int = 0,
)

@Serializable
data class HomeIndexResponse(
  val countries: List<CountryItem> = emptyList(),
  val stations: List<Station> = emptyList(),
  val genres: List<GenreTile> = emptyList(),
  val localSounds: List<LocalSoundTile> = emptyList(),
)

@Serializable
data class GenreInfo(
  val slug: String = "",
  val family: String = "",
  val name: String = "",
)

@Serializable
data class SubgenreFilter(
  val name: String = "",
  val stationIds: List<String> = emptyList(),
)

@Serializable
data class GenrePageResponse(
  val genre: GenreInfo = GenreInfo(),
  val stations: List<Station> = emptyList(),
  val subgenres: List<SubgenreFilter> = emptyList(),
  val others: List<GenreTile> = emptyList(),
)

@Serializable
data class ArtistRouteStop(
  val station: Station = Station(),
  val name: String = "",
  val reason: String = "",
  val sourceLabel: String = "",
  val sourceUrl: String = "",
)

@Serializable
data class ArtistRouteData(
  val id: String = "",
  val group: String = "",
  val label: String = "",
  val title: String = "",
  val intro: String = "",
  val stops: List<ArtistRouteStop> = emptyList(),
)

@Serializable
data class ArtistPhoto(
  val small: String? = null,
  val large: String? = null,
  val page: String? = null,
  val license: String? = null,
  val author: String? = null,
)

@Serializable
data class ArtistNotebook(
  val cards: List<String> = emptyList(),
  val pageUrl: String? = null,
)

@Serializable
data class RelatedArtist(
  val id: String = "",
  val label: String = "",
  val photo: String? = null,
)

@Serializable
data class ArtistPageResponse(
  val route: ArtistRouteData = ArtistRouteData(),
  val photo: ArtistPhoto? = null,
  val notebook: ArtistNotebook? = null,
  val sound: List<Station> = emptyList(),
  val others: List<RelatedArtist> = emptyList(),
)

data class ArtistChipSeed(
  val id: String,
  val label: String,
  val group: String,
  val photoPath: String,
  val station: Station,
)

enum class SleeveKind {
  PULSE, SMOKE, HALFTONE, BLOOM, GROOVES, WEAVE, MARQUEE, STAVES,
  BARS, MOSAIC, HORIZON, SHARD, PAPEL, RANSOM, HALO, AURORA,
}

/** The sound slugs, in shelf order, from the vocabulary shared with the web app. */
val GENRE_SLUGS: List<String> = Vocabulary.soundSlugs

private val SOUND_ICON_PATHS: Map<String, String> = mapOf(
  "pop" to "M-6 -20 h12 v14 a6 6 0 0 1 -12 0 Z M-11 -4 a11 11 0 0 0 22 0 M0 7 V16 M-7 16 H7",
  "rock" to "M-12 2 C-20 4 -20 18 -8 18 C2 18 4 10 0 6 C4 4 6 -2 0 -2 C-4 -2 -6 0 -12 2 Z M-4 6 L16 -16 M13 -19 L19 -13 M-9 9 a2 2 0 1 0 4 0 a2 2 0 1 0 -4 0",
  "electronic" to "M-17 -10 H17 a3 3 0 0 1 3 3 V7 a3 3 0 0 1 -3 3 H-17 a3 3 0 0 1 -3 -3 V-7 a3 3 0 0 1 3 -3 Z M-10 -10 V10 M0 -10 V10 M10 -10 V10 M-14 -10 V1 M-6 -10 V1 M4 -10 V1 M14 -10 V1",
  "jazz" to "M6 -20 V6 Q6 18 -4 18 Q-14 18 -14 6 M-19 4 H-9 M6 -20 L11 -22 M4.5 -11 h3 M4.5 -4 h3 M4.5 3 h3",
  "hiphop-rnb" to "M-17 -17 H17 a3 3 0 0 1 3 3 V14 a3 3 0 0 1 -3 3 H-17 a3 3 0 0 1 -3 -3 V-14 a3 3 0 0 1 3 -3 Z M-15 0 a11 11 0 1 0 22 0 a11 11 0 1 0 -22 0 M-6 0 a2 2 0 1 0 4 0 a2 2 0 1 0 -4 0 M14 -11 L12 7 L5 10",
  "oldies" to "M-19 0 a19 19 0 1 0 38 0 a19 19 0 1 0 -38 0 M-12 0 a12 12 0 1 0 24 0 a12 12 0 1 0 -24 0 M-5 0 a5 5 0 1 0 10 0 a5 5 0 1 0 -10 0",
  "classical" to "M0 -12 C-9 -12 -9 -3 -4 -1 C-11 1 -11 16 0 16 C11 16 11 1 4 -1 C9 -3 9 -12 0 -12 Z M0 -12 V-22 M-17 -16 L17 14 M-4 4 V8 M4 4 V8",
  "folk" to "M-3 -4 C-9 -4 -10 2 -7 4 C-13 6 -12 18 0 18 C12 18 13 6 7 4 C10 2 9 -4 3 -4 Z M-2 -4 V-20 H2 V-4 M-4 -22 H4 M-3 8 a3 3 0 1 0 6 0 a3 3 0 1 0 -6 0",
  "film" to "M-18 -4 H18 V18 H-18 Z M-18 -6 L16 -16 L18 -10 L-16 -1 Z M-9 -9 L-6 -3 M0 -11 L3 -5 M9 -14 L12 -8",
  "eclectic" to "M-8 10 V-12 L12 -17 V5 M-8 -6 L12 -11 M-17 10 a5 4 0 1 0 10 0 a5 4 0 1 0 -10 0 M3 5 a5 4 0 1 0 10 0 a5 4 0 1 0 -10 0",
  "country" to "M-12 8 a12 12 0 1 0 24 0 a12 12 0 1 0 -24 0 M-8 8 a8 8 0 1 0 16 0 a8 8 0 1 0 -16 0 M-2 -4 V-22 H2 V-4 M-2 -16 H-6 M2 -18 H6",
  "metal" to "M4 -20 L-10 2 H0 L-4 20 L12 -4 H2 Z",
  "latin" to "M-14 -8 a7 9 0 1 0 14 0 a7 9 0 1 0 -14 0 M1 -6 a7 9 0 1 0 14 0 a7 9 0 1 0 -14 0 M-6 1 L-3 18 M8 3 L5 18",
  "punk" to "M-13 15 L13 -11 A4 4 0 0 1 18 -6 L-8 20 M-10 12 L14 -12 M-16 17 a3 3 0 1 0 6 0 a3 3 0 1 0 -6 0",
  "christian" to "M-17 18 V-2 M-9 18 V-10 M-1 18 V-18 M7 18 V-10 M15 18 V-2 M-20 18 H18 M-19 4 H-15 M-11 -2 H-7 M-3 -8 H1 M5 -2 H9 M13 4 H17",
  "trance" to "M-20 0 C-14 -16 -8 -16 -2 0 C4 16 10 16 16 0 M-20 -9 C-14 -22 -8 -22 -2 -9 C4 4 10 4 16 -9 M-20 9 C-14 -4 -8 -4 -2 9 C4 22 10 22 16 9",
)

fun soundIconPath(slug: String): String? = SOUND_ICON_PATHS[slug]

@Serializable
data class RadioBrowserRawStation(
  val stationuuid: String = "",
  val name: String = "",
  val url: String = "",
  @SerialName("url_resolved") val urlResolved: String? = null,
  val favicon: String = "",
  val country: String = "",
  val countrycode: String? = null,
  val state: String? = null,
  @SerialName("geo_lat") val geoLat: Double? = null,
  @SerialName("geo_long") val geoLong: Double? = null,
  val language: String? = null,
  val tags: String? = null,
  val bitrate: Int = 0,
  val codec: String? = null,
  val homepage: String? = null,
  val hls: Int = 0,
  val clickcount: Int = 0,
  val lastcheckok: Int = 1,
  @SerialName("ssl_error") val sslError: Int = 0,
) {
  fun toStation(): Station? {
    val id = stationuuid.trim()
    val stationName = name.trim()
    if (id.isBlank() || stationName.isBlank()) return null
    val rawUrl = httpUrlOrNull(urlResolved) ?: httpUrlOrNull(url) ?: return null
    if (lastcheckok == 0 || sslError == 1) return null

    val hasValidCoords = geoLat != null && geoLong != null && !(geoLat == 0.0 && geoLong == 0.0)
    val parsedTags = tags.orEmpty().split(",").map { it.trim() }.filter { it.isNotBlank() }
    return Station(
      uuid = id,
      name = stationName,
      url = rawUrl,
      streamUrl = rawUrl,
      favicon = httpUrlOrNull(favicon).orEmpty(),
      country = country.trim(),
      countryCode = countrycode?.trim()?.takeIf { it.isNotBlank() },
      state = state?.trim()?.takeIf { it.isNotBlank() },
      latitude = if (hasValidCoords) geoLat else null,
      longitude = if (hasValidCoords) geoLong else null,
      language = language?.trim()?.takeIf { it.isNotBlank() },
      tags = tags?.trim()?.takeIf { it.isNotBlank() },
      tagList = parsedTags,
      bitrate = bitrate,
      codec = codec?.trim()?.takeIf { it.isNotBlank() },
      homepage = homepage?.trim()?.takeIf { it.isNotBlank() },
      hls = hls == 1,
      clickCount = clickcount,
    )
  }
}

private val LANGUAGE_ALIASES: Map<String, String> = mapOf(
  "en" to "English", "eng" to "English", "english" to "English",
  "american english" to "English", "british english" to "English",
  "english (us)" to "English", "english (uk)" to "English", "en-us" to "English", "en-gb" to "English",
  "de" to "German", "ger" to "German", "deu" to "German", "german" to "German", "deutsch" to "German",
  "fr" to "French", "fre" to "French", "fra" to "French", "french" to "French", "francais" to "French", "français" to "French", "française" to "French",
  "es" to "Spanish", "spa" to "Spanish", "spanish" to "Spanish", "espanol" to "Spanish", "español" to "Spanish", "castellano" to "Spanish",
  "pt" to "Portuguese", "por" to "Portuguese", "portuguese" to "Portuguese", "portugues" to "Portuguese", "português" to "Portuguese", "pt-br" to "Portuguese",
  "it" to "Italian", "ita" to "Italian", "italian" to "Italian", "italiano" to "Italian",
  "nl" to "Dutch", "dut" to "Dutch", "nld" to "Dutch", "dutch" to "Dutch", "nederlands" to "Dutch",
  "el" to "Greek", "gre" to "Greek", "ell" to "Greek", "greek" to "Greek", "ελληνικά" to "Greek",
  "ru" to "Russian", "rus" to "Russian", "russian" to "Russian", "русский" to "Russian",
  "uk" to "Ukrainian", "ukr" to "Ukrainian", "ukrainian" to "Ukrainian", "українська" to "Ukrainian",
  "pl" to "Polish", "pol" to "Polish", "polish" to "Polish", "polski" to "Polish",
  "cs" to "Czech", "ces" to "Czech", "cze" to "Czech", "czech" to "Czech", "čeština" to "Czech",
  "sk" to "Slovak", "slo" to "Slovak", "slk" to "Slovak", "slovak" to "Slovak",
  "hu" to "Hungarian", "hun" to "Hungarian", "hungarian" to "Hungarian", "magyar" to "Hungarian",
  "ro" to "Romanian", "ron" to "Romanian", "rum" to "Romanian", "romanian" to "Romanian", "română" to "Romanian",
  "bg" to "Bulgarian", "bul" to "Bulgarian", "bulgarian" to "Bulgarian",
  "sr" to "Serbian", "srp" to "Serbian", "serbian" to "Serbian", "srpski" to "Serbian",
  "hr" to "Croatian", "hrv" to "Croatian", "croatian" to "Croatian", "hrvatski" to "Croatian",
  "tr" to "Turkish", "tur" to "Turkish", "turkish" to "Turkish", "türkçe" to "Turkish", "turkce" to "Turkish",
  "ar" to "Arabic", "ara" to "Arabic", "arabic" to "Arabic", "العربية" to "Arabic",
  "he" to "Hebrew", "heb" to "Hebrew", "hebrew" to "Hebrew",
  "fa" to "Persian", "per" to "Persian", "fas" to "Persian", "persian" to "Persian", "farsi" to "Persian",
  "hi" to "Hindi", "hin" to "Hindi", "hindi" to "Hindi", "हिन्दी" to "Hindi",
  "ur" to "Urdu", "urd" to "Urdu", "urdu" to "Urdu",
  "bn" to "Bengali", "ben" to "Bengali", "bengali" to "Bengali", "bangla" to "Bengali",
  "pa" to "Punjabi", "pan" to "Punjabi", "punjabi" to "Punjabi", "panjabi" to "Punjabi",
  "ta" to "Tamil", "tam" to "Tamil", "tamil" to "Tamil",
  "te" to "Telugu", "tel" to "Telugu", "telugu" to "Telugu",
  "ml" to "Malayalam", "mal" to "Malayalam", "malayalam" to "Malayalam",
  "kn" to "Kannada", "kan" to "Kannada", "kannada" to "Kannada",
  "mr" to "Marathi", "mar" to "Marathi", "marathi" to "Marathi",
  "gu" to "Gujarati", "guj" to "Gujarati", "gujarati" to "Gujarati",
  "ne" to "Nepali", "nep" to "Nepali", "nepali" to "Nepali",
  "si" to "Sinhala", "sin" to "Sinhala", "sinhala" to "Sinhala", "sinhalese" to "Sinhala",
  "zh" to "Chinese", "chi" to "Chinese", "zho" to "Chinese", "chinese" to "Chinese",
  "mandarin" to "Mandarin", "cantonese" to "Cantonese",
  "ja" to "Japanese", "jpn" to "Japanese", "japanese" to "Japanese", "日本語" to "Japanese",
  "ko" to "Korean", "kor" to "Korean", "korean" to "Korean", "한국어" to "Korean",
  "vi" to "Vietnamese", "vie" to "Vietnamese", "vietnamese" to "Vietnamese",
  "th" to "Thai", "tha" to "Thai", "thai" to "Thai",
  "id" to "Indonesian", "ind" to "Indonesian", "indonesian" to "Indonesian", "bahasa indonesia" to "Indonesian",
  "ms" to "Malay", "may" to "Malay", "msa" to "Malay", "malay" to "Malay", "bahasa melayu" to "Malay",
  "fil" to "Filipino", "filipino" to "Filipino", "tl" to "Tagalog", "tgl" to "Tagalog", "tagalog" to "Tagalog",
  "sv" to "Swedish", "swe" to "Swedish", "swedish" to "Swedish", "svenska" to "Swedish",
  "no" to "Norwegian", "nor" to "Norwegian", "norwegian" to "Norwegian", "norsk" to "Norwegian",
  "da" to "Danish", "dan" to "Danish", "danish" to "Danish", "dansk" to "Danish",
  "fi" to "Finnish", "fin" to "Finnish", "finnish" to "Finnish", "suomi" to "Finnish",
  "ca" to "Catalan", "cat" to "Catalan", "catalan" to "Catalan", "català" to "Catalan",
  "eu" to "Basque", "basque" to "Basque", "euskara" to "Basque",
  "gl" to "Galician", "galician" to "Galician", "galego" to "Galician",
  "cy" to "Welsh", "welsh" to "Welsh", "cymraeg" to "Welsh",
  "ga" to "Irish", "irish" to "Irish", "gaeilge" to "Irish",
  "sw" to "Swahili", "swa" to "Swahili", "swahili" to "Swahili",
  "af" to "Afrikaans", "afr" to "Afrikaans", "afrikaans" to "Afrikaans",
  "hy" to "Armenian", "armenian" to "Armenian",
  "ka" to "Georgian", "georgian" to "Georgian",
)

fun normalizeLanguages(raw: String?): List<String> {
  if (raw.isNullOrBlank()) return emptyList()
  val seen = LinkedHashSet<String>()
  val result = mutableListOf<String>()
  raw.split(Regex("[,;|/·•]+")).forEach { part ->
    var value = part.trim()
    val colon = value.indexOf(':')
    if (colon in 1 until value.length - 1) {
      val prefix = value.substring(0, colon).trim().lowercase()
      if (prefix == "lang" || prefix == "language" || prefix == "sprache" || prefix == "idioma" || prefix == "язык") {
        value = value.substring(colon + 1).trim()
      }
    }
    var key = value.lowercase()
      .replace(Regex("^[\\s\"'“”‘’(.–—-]+"), "")
      .replace(Regex("[\\s\"'“”‘’).,;:!–—-]+$"), "")
      .replace(Regex("\\s+"), " ")
      .trim()
    if (key.length < 2 || key.all { it.isDigit() } || ':' in key) return@forEach
    val mapped = LANGUAGE_ALIASES[key] ?: run {
      val stripped = key.replace(Regex("\\s*\\([^)]*\\)\\s*"), " ").replace(Regex("\\s+"), " ").trim()
      LANGUAGE_ALIASES[stripped]
    }
    if (mapped != null && seen.add(mapped.lowercase())) {
      result.add(mapped)
    }
  }
  return result
}

/** ISO 639-1 code for the station's first known language, or null when we cannot say. */
fun canonicalLanguageCode(raw: String?): String? {
  val label = normalizeLanguages(raw).firstOrNull() ?: return null
  return LANGUAGE_ALIASES.entries
    .firstOrNull { (key, value) -> key.length == 2 && value.equals(label, ignoreCase = true) }
    ?.key
}

fun languageLabel(raw: String?): String? = normalizeLanguages(raw).firstOrNull()

fun stationSpeaksLanguage(station: Station, language: String): Boolean {
  val wanted = language.trim().lowercase()
  if (wanted.isBlank()) return true
  return normalizeLanguages(station.language).any { it.equals(wanted, ignoreCase = true) }
}

fun languageChipsFromStations(stations: List<Station>, limit: Int = 14): List<Pair<String, Int>> {
  if (stations.isEmpty()) return emptyList()
  val counts = LinkedHashMap<String, Int>()
  stations.forEach { station ->
    normalizeLanguages(station.language).forEach { lang ->
      counts[lang] = (counts[lang] ?: 0) + 1
    }
  }
  return counts.entries
    .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
    .take(limit)
    .map { it.key to it.value }
}

fun mergeStationsDeduped(vararg lists: List<Station>): List<Station> {
  val seen = LinkedHashSet<String>()
  val merged = mutableListOf<Station>()
  lists.forEach { list ->
    list.forEach { station ->
      if (station.uuid.isNotBlank() && seen.add(station.uuid)) {
        merged.add(station)
      }
    }
  }
  return merged
}

fun genreSleeveKind(slug: String): SleeveKind = when (slug) {
  "pop" -> SleeveKind.BLOOM
  "rock" -> SleeveKind.HALFTONE
  "electronic" -> SleeveKind.PULSE
  "jazz" -> SleeveKind.SMOKE
  "hiphop-rnb" -> SleeveKind.BARS
  "oldies" -> SleeveKind.GROOVES
  "classical" -> SleeveKind.STAVES
  "folk" -> SleeveKind.WEAVE
  "film" -> SleeveKind.MARQUEE
  "eclectic" -> SleeveKind.MOSAIC
  "country" -> SleeveKind.HORIZON
  "metal" -> SleeveKind.SHARD
  "latin" -> SleeveKind.PAPEL
  "punk" -> SleeveKind.RANSOM
  "christian" -> SleeveKind.HALO
  "trance" -> SleeveKind.AURORA
  else -> SleeveKind.MOSAIC
}

data class SkyPoint(val x: Float, val y: Float)

private val CLOCK_REGEX = Regex("^(\\d{1,2}):(\\d{2})$")

fun clockMinutes(clock: String?): Int? {
  val match = clock?.let { CLOCK_REGEX.matchEntire(it.trim()) } ?: return null
  val h = match.groupValues[1].toIntOrNull() ?: return null
  val m = match.groupValues[2].toIntOrNull() ?: return null
  if (h !in 0..23 || m !in 0..59) return null
  return h * 60 + m
}

fun skyX(clock: String?): Float? {
  val minutes = clockMinutes(clock) ?: return null
  return ((minutes / 1440.0) * 10000.0).roundToInt() / 100f
}

fun skyY(uuid: String): Float {
  var hash = 2166136261L
  for (ch in uuid) {
    hash = hash xor ch.code.toLong()
    hash = (hash * 16777619L) and 0xFFFFFFFFL
  }
  return 6f + (hash % 8800L).toFloat() / 100f
}

fun spreadLights(
  points: List<SkyPoint>,
  minGap: Float = 26f,
  width: Float = 360f,
  height: Float = 130f,
): List<SkyPoint> {
  val placed = mutableListOf<SkyPoint>()
  fun free(x: Float, y: Float): Boolean = placed.all { p ->
    hypot(((p.x - x) / 100f) * width, ((p.y - y) / 100f) * height) >= minGap
  }
  val offsets = intArrayOf(0, 2, -2, 4, -4, 6, -6, 8, -8)
  for (pt in points) {
    val wantY = pt.y.coerceIn(0f, 100f)
    var chosen: SkyPoint? = if (free(pt.x, wantY)) SkyPoint(pt.x, wantY) else null
    if (chosen == null) {
      val yCandidates = (0..100 step 5).map { it.toFloat() }.sortedBy { abs(it - wantY) }
      outer@ for (dx in offsets) {
        val cx = (pt.x + dx).coerceIn(0f, 100f)
        for (cy in yCandidates) {
          if (free(cx, cy)) {
            chosen = SkyPoint(cx, cy)
            break@outer
          }
        }
      }
    }
    placed.add(chosen ?: SkyPoint(pt.x, wantY))
  }
  return placed
}

private val TAG_SOUND_RULES: List<Pair<String, Regex>> = listOf(
  "film" to Regex("\\b(soundtracks?|films?|filmi|movies?|cinema|bollywood|tollywood|kollywood|scores?)\\b"),
  "classical" to Regex("\\b(classical|baroque|opera|symphon\\w*|orchestra\\w*|chamber|choral)\\b"),
  "christian" to Regex("\\b(christian|gospel|worship|praise|ccm|religious|catholic|church|hymns?)\\b"),
  "hiphop-rnb" to Regex("\\b(hip ?hop|hiphop|rap|r ?& ?b|rnb|rhythm and blues|new jack( swing)?|trap|urban|neo ?soul|grime|drill)\\b"),
  "metal" to Regex("\\b(metal|metalcore|thrash|deathcore|grindcore|doom|nwobhm)\\b"),
  "punk" to Regex("\\b(punk|ska punk|crust|riot grrrl)\\b"),
  "trance" to Regex("\\b(trance|psytrance|goa)\\b"),
  "rock" to Regex("\\b(rock|rocks|grunge|alternative|indie|progressive|prog|emo|shoegaze|britpop)\\b"),
  "oldies" to Regex("\\b((19)?[5-9]0s|2000s|00s|oldies|oldie|classic hits|retro|golden|disco|decades|evergreens?|nostalgi\\w*)\\b"),
  "electronic" to Regex("\\b(electronic\\w*|electro|edm|dance|house|techno|trance|dubstep|drum (and|&|n) bass|dnb|ambient|chill\\w*|lounge|downtempo|club|synth\\w*|breakbeat)\\b"),
  "jazz" to Regex("\\b(jazz\\w*|blues|soul|motown|swing|bebop|funk\\w*)\\b"),
  "country" to Regex("\\b(country|bluegrass|americana|honky ?tonk|western|outlaw)\\b"),
  "latin" to Regex("\\b(latin\\w*|salsa|cumbia|reggaeton|bachata|merengue|ranchera|banda|norte(n|ñ)o|tropical|vallenato|tango)\\b"),
  "folk" to Regex("\\b(folk|traditional|world|celtic|reggae\\w*|flamenco|afro\\w*|african|regional|carnatic|hindustani|bossa|samba)\\b"),
  "pop" to Regex("\\b(pop|top ?40|charts?|hits|adult contemporary|easy listening)\\b"),
)

fun tagGenreSlug(tag: String): String? {
  val text = tag.lowercase()
    .replace("[’'`]".toRegex(), "")
    .replace("[-_/]+".toRegex(), " ")
    .replace("\\s+".toRegex(), " ")
    .trim()
  if (text.isBlank()) return null
  return TAG_SOUND_RULES.firstOrNull { (_, pattern) -> pattern.containsMatchIn(text) }?.first
}

fun artistGroupLabel(group: String): String = when (group) {
  "rock-pop" -> "Rock and pop"
  "jazz-soul" -> "Jazz and soul"
  "latin" -> "Latin"
  "roots-world" -> "Roots and world"
  "indian-film" -> "Indian film"
  "malayalam" -> "Malayalam"
  else -> ""
}

private val STATION_LINK_UUID = Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}", RegexOption.IGNORE_CASE)
private val CURATED_LINK_ID = Regex("ew-curated-[a-z0-9-]{1,80}")
private val COLLECTION_LINK_SLUG = Regex("[a-z0-9]+(?:-[a-z0-9]+)*")

private fun extractPathSegment(uriString: String?, prefix: String): String? {
  val path = elsewhereLinkUri(uriString)?.rawPath ?: return null
  if (!path.startsWith(prefix)) return null
  return path.removePrefix(prefix).removeSuffix("/").takeIf { it.length in 1..128 }
}

fun extractTicketUuid(uriString: String?): String? =
  extractPathSegment(uriString, "/t/")?.takeIf { STATION_LINK_UUID.matches(it) || CURATED_LINK_ID.matches(it) }

fun extractArtistId(uriString: String?): String? =
  extractPathSegment(uriString, "/artist/")?.takeIf(COLLECTION_LINK_SLUG::matches)

fun extractGenreSlug(uriString: String?): String? =
  extractPathSegment(uriString, "/genre/")?.takeIf(COLLECTION_LINK_SLUG::matches)
