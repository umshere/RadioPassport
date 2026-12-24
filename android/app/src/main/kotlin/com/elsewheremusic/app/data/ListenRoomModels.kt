package com.elsewheremusic.app.data

import java.net.URI
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

val LISTEN_ROOM_CODE_REGEX = Regex("^[a-z0-9][a-z0-9-]{2,22}[a-z0-9]$")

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
    language = language,
    tags = tags,
    bitrate = bitrate ?: 0,
    codec = codec,
  )
}

fun Station.toListenRoomStation(): ListenRoomStation? {
  val cleanUuid = uuid.trim()
  val cleanName = name.trim()
  val rawUrl = url.trim().ifBlank { streamUrl?.trim().orEmpty() }
  if (cleanUuid.isEmpty() || cleanName.isEmpty() || rawUrl.isEmpty()) return null
  val normalizedUrl = if (rawUrl.startsWith("//")) "https:$rawUrl" else rawUrl
  if (!normalizedUrl.startsWith("http://", ignoreCase = true) &&
    !normalizedUrl.startsWith("https://", ignoreCase = true)
  ) {
    return null
  }
  val normalizedStream = streamUrl?.trim()?.takeIf { it.isNotEmpty() }?.let {
    if (it.startsWith("//")) "https:$it" else it
  }?.takeIf {
    it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
  }
  val normalizedFavicon = favicon.trim().takeIf { it.isNotEmpty() }?.let {
    if (it.startsWith("//")) "https:$it" else it
  }?.takeIf {
    it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
  }
  return ListenRoomStation(
    uuid = cleanUuid.take(128),
    name = cleanName.take(160),
    url = normalizedUrl.take(2048),
    streamUrl = normalizedStream?.take(2048),
    favicon = normalizedFavicon?.take(2048),
    city = city?.trim()?.takeIf { it.isNotEmpty() }?.take(120),
    state = state?.trim()?.takeIf { it.isNotEmpty() }?.take(120),
    country = country.trim().take(120),
    longitude = longitude?.takeIf { it.isFinite() && it in -180.0..180.0 },
    language = language?.trim()?.takeIf { it.isNotEmpty() }?.take(160),
    bitrate = bitrate.takeIf { it in 0..10_000 },
    codec = codec?.trim()?.takeIf { it.isNotEmpty() }?.take(32),
    tags = tags?.trim()?.takeIf { it.isNotEmpty() }?.take(320)
      ?: tagList.takeIf { it.isNotEmpty() }?.joinToString(", ")?.take(320),
  )
}

@Serializable
data class ListenRoomSnapshot(
  val code: String,
  val station: ListenRoomStation,
  val listeners: Int = 1,
  val updatedAt: Long = 0L,
)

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
  val raw = uriString?.trim().orEmpty()
  if (raw.isEmpty()) return null
  val candidate = runCatching {
    val uri = URI(raw)
    val host = uri.host?.lowercase().orEmpty()
    val allowedHost = host.isEmpty() || host == "elsewheremusic.com" || host == "www.elsewheremusic.com"
    if (!allowedHost) return null

    val path = uri.path.orEmpty()
    val pathMatch = Regex("^/r/([^/?#]+)").find(path)?.groupValues?.getOrNull(1)
    if (!pathMatch.isNullOrBlank()) return@runCatching pathMatch

    val query = uri.rawQuery.orEmpty()
    query.split("&")
      .mapNotNull { part ->
        val idx = part.indexOf('=')
        if (idx <= 0) null else part.substring(0, idx) to part.substring(idx + 1)
      }
      .firstOrNull { (k, _) -> k == "room" }
      ?.second
  }.getOrNull() ?: Regex("(?i)(?:^|/|\\?|&)r/([a-z0-9-]+)").find(raw)?.groupValues?.getOrNull(1)

  val normalized = candidate?.trim()?.lowercase() ?: return null
  return normalized.takeIf { LISTEN_ROOM_CODE_REGEX.matches(it) }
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
