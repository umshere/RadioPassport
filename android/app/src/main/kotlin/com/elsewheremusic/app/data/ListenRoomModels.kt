package com.elsewheremusic.app.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

val LISTEN_ROOM_CODE_REGEX = Regex("^[a-z0-9][a-z0-9-]{2,22}[a-z0-9]$")
private val ROOM_COUNTRY_CODE_REGEX = Regex("^[a-zA-Z]{2}$")
private val LISTEN_ROOM_PATH_REGEX = Regex("^/r/([a-zA-Z0-9-]+)/?$")

internal fun normalizeListenRoomCode(value: String?): String? =
  value?.trim()?.lowercase()?.takeIf(LISTEN_ROOM_CODE_REGEX::matches)

@Serializable
data class ListenRoomStation(
  val uuid: String,
  val name: String,
  val url: String,
  val streamUrl: String? = null,
  val favicon: String? = null,
  val city: String? = null,
  val state: String? = null,
  val country: String = "",
  val longitude: Double? = null,
  val language: String? = null,
  val bitrate: Int? = null,
  val codec: String? = null,
  val tags: String? = null,
  val latitude: Double? = null,
  val countryCode: String? = null,
  val hls: Boolean? = null,
) {
  fun toStation(): Station = Station(
    uuid = uuid,
    name = name,
    url = url,
    streamUrl = streamUrl,
    favicon = favicon.orEmpty(),
    country = country,
    state = state,
    city = city,
    longitude = longitude,
    latitude = latitude,
    countryCode = countryCode,
    hls = hls,
    language = language,
    tags = tags,
    bitrate = bitrate ?: 0,
    codec = codec,
  )
}

fun Station.toListenRoomStation(): ListenRoomStation? {
  val cleanUuid = uuid.trim()
  val cleanName = name.trim()
  if (cleanUuid.isEmpty() || cleanName.isEmpty()) return null
  val normalizedStream = roomHttpUrl(streamUrl)
  val normalizedUrl = roomHttpUrl(url) ?: normalizedStream ?: return null
  return ListenRoomStation(
    uuid = cleanUuid.take(128),
    name = cleanName.take(160),
    url = normalizedUrl,
    streamUrl = normalizedStream,
    favicon = roomHttpUrl(favicon),
    city = city?.trim()?.takeIf { it.isNotEmpty() }?.take(120),
    state = state?.trim()?.takeIf { it.isNotEmpty() }?.take(120),
    country = country.trim().take(120),
    longitude = longitude?.takeIf { it in -180.0..180.0 },
    latitude = latitude?.takeIf { it in -90.0..90.0 },
    countryCode = roomCountryCode(countryCode),
    hls = hls,
    language = language?.trim()?.takeIf { it.isNotEmpty() }?.take(160),
    bitrate = bitrate.takeIf { it in 0..10_000 },
    codec = codec?.trim()?.takeIf { it.isNotEmpty() }?.take(32),
    tags = tags?.trim()?.takeIf { it.isNotEmpty() }?.take(320)
      ?: tagList.takeIf { it.isNotEmpty() }?.joinToString(", ")?.take(320),
  )
}

private fun roomCountryCode(value: String?): String? =
  value?.trim()?.takeIf(ROOM_COUNTRY_CODE_REGEX::matches)?.uppercase()

private fun roomHttpUrl(value: String?): String? =
  httpUrlOrNull(value)?.takeIf { it.length <= 2048 }

@Serializable
data class ListenRoomSnapshot(
  val code: String,
  val station: ListenRoomStation,
  val listeners: Int = 1,
  val updatedAt: Long = 0L,
)

/** Normalize all room input before a guest can hand it to playback or artwork loading. */
internal fun ListenRoomSnapshot.validated(expectedCode: String? = null): ListenRoomSnapshot? {
  val normalizedCode = normalizeListenRoomCode(code) ?: return null
  if (expectedCode != null && normalizedCode != expectedCode) return null
  val stream = roomHttpUrl(station.streamUrl)
  val url = roomHttpUrl(station.url) ?: stream ?: return null
  return copy(
    code = normalizedCode,
    station = station.copy(
      url = url,
      streamUrl = stream,
      favicon = roomHttpUrl(station.favicon),
      longitude = station.longitude?.takeIf { it in -180.0..180.0 },
      latitude = station.latitude?.takeIf { it in -90.0..90.0 },
      countryCode = roomCountryCode(station.countryCode),
    ),
  )
}

@Serializable
data class ListenRoomCreateResponse(
  val code: String,
  val hostToken: String,
  val room: ListenRoomSnapshot,
  val path: String = "/r/$code",
)

@Serializable
data class ListenRoomStateResponse(
  val room: ListenRoomSnapshot,
)

@Serializable
data class ListenRoomCreateRequest(
  val station: ListenRoomStation? = null,
  val uuid: String? = null,
)

@Serializable
data class ListenRoomTuneRequest(
  val hostToken: String,
  val station: ListenRoomStation,
)

enum class ListenRoomRole { NONE, HOST, GUEST }

enum class ListenRoomStatus { IDLE, CREATING, CONNECTING, CONNECTED, RECONNECTING, ERROR }

data class ListenRoomUiState(
  val code: String? = null,
  val role: ListenRoomRole = ListenRoomRole.NONE,
  val status: ListenRoomStatus = ListenRoomStatus.IDLE,
  val listeners: Int = 0,
  val station: Station? = null,
  val updatedAt: Long = 0L,
  val error: String? = null,
) {
  val isActive: Boolean
    get() = code != null && status != ListenRoomStatus.IDLE

  val shareUrl: String?
    get() = code?.let { "https://elsewheremusic.com/r/$it" }

  val shortUrl: String?
    get() = code?.let { "elsewheremusic.com/r/$it" }
}

data class IncomingRoomInvite(
  val code: String,
  val station: Station,
  val listeners: Int = 1,
)

sealed interface ListenRoomServerMessage {
  data object Pong : ListenRoomServerMessage
  data class State(val room: ListenRoomSnapshot) : ListenRoomServerMessage
  data class Error(val message: String) : ListenRoomServerMessage
}

/** Extracts a valid Listen Together room code from `/r/<code>` or `?room=<code>`. */
fun extractRoomCode(uriString: String?): String? {
  val uri = elsewhereLinkUri(uriString, allowRelative = true) ?: return null
  val path = uri.rawPath.orEmpty()
  if (path != "/" && path.isNotEmpty()) {
    return normalizeListenRoomCode(LISTEN_ROOM_PATH_REGEX.matchEntire(path)?.groupValues?.get(1))
  }
  val roomParam = uri.rawQuery.orEmpty().split('&').firstOrNull { it.startsWith("room=") }
  return normalizeListenRoomCode(roomParam?.substringAfter('='))
}

private val protocolJson = Json {
  ignoreUnknownKeys = true
  encodeDefaults = false
}

fun parseListenRoomServerMessage(raw: String): ListenRoomServerMessage? {
  if (raw.isBlank() || raw.length > 65_536) return null
  return runCatching {
    val obj = protocolJson.parseToJsonElement(raw).jsonObject
    when (obj["type"]?.jsonPrimitive?.content) {
      "pong" -> ListenRoomServerMessage.Pong
      "state" -> {
        val roomElement = obj["room"] ?: return null
        val snapshot = protocolJson.decodeFromJsonElement(ListenRoomSnapshot.serializer(), roomElement)
          .validated() ?: return null
        ListenRoomServerMessage.State(snapshot)
      }
      "error" -> {
        val message = obj["message"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: "Room error"
        ListenRoomServerMessage.Error(message)
      }
      else -> null
    }
  }.getOrNull()
}

fun encodeListenRoomTuneMessage(hostToken: String, station: ListenRoomStation): String =
  buildJsonObject {
    put("type", "tune")
    put("hostToken", hostToken)
    put("station", protocolJson.encodeToJsonElement(ListenRoomStation.serializer(), station))
  }.toString()

fun listenRoomShareText(code: String, station: Station): String {
  val place = station.primaryCity.takeIf { it.isNotBlank() && it != "Elsewhere" } ?: station.country.ifBlank { "elsewhere" }
  return "Pull up a chair in $place. Listening live to ${station.name} on Elsewhere.\nhttps://elsewheremusic.com/r/$code"
}
