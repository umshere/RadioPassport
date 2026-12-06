package com.elsewheremusic.app.data

import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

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
  val playableUrl: String?
    get() = (streamUrl?.takeIf { it.isNotBlank() } ?: url.takeIf { it.isNotBlank() })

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

  val hasCoordinates: Boolean
    get() = latitude != null && longitude != null

  val resolvedTags: List<String>
    get() = if (tagList.isNotEmpty()) {
      tagList
    } else {
      tags.orEmpty().split(",").map { it.trim() }.filter { it.isNotBlank() }
    }

  fun ticketShareText(): String =
    "Come and land in $primaryCity with me. $name, live on Elsewhere.\nhttps://elsewheremusic.com/t/$uuid"

  /**
   * Computes approximate solar local time and sky arc from station longitude.
   * Stations without coordinates receive no clock and no sky body.
   */
  fun solarSky(nowUtc: Instant = Instant.now()): SolarSkyInfo? {
    val lon = longitude ?: return null
    if (latitude == null) return null
    val offsetSeconds = ((lon / 15.0) * 3600.0).roundToInt().coerceIn(-43200, 50400)
    val localDateTime = nowUtc.atOffset(ZoneOffset.ofTotalSeconds(offsetSeconds))
    val hour = localDateTime.hour
    val minute = localDateTime.minute
    val bucket = when (hour) {
      in 5..8 -> HourBucket.DAWN
      in 9..16 -> HourBucket.MIDDAY
      in 17..20 -> HourBucket.DUSK
      else -> HourBucket.NIGHT
    }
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
  NIGHT("Night", "night"),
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
)

@Serializable
data class KeeperAskResponse(
  val answer: String? = null,
  val state: String? = null,
  val intent: String? = null,
  val basis: String? = null,
  val source: String? = null,
  val error: String? = null,
)

fun extractTicketUuid(uriString: String?): String? {
  if (uriString.isNullOrBlank()) return null
  val withoutQuery = uriString.substringBefore('?').substringBefore('#').trimEnd('/')
  val marker = "/t/"
  val idx = withoutQuery.indexOf(marker)
  if (idx == -1) return null
  val candidate = withoutQuery.substring(idx + marker.length).substringBefore('/').trim()
  return candidate.takeIf { it.isNotBlank() && it.length >= 4 }
}
