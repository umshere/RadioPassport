package com.elsewheremusic.app.data

import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener

internal class ListenRoomClosedException : IllegalStateException("That room has closed.")
internal class ListenRoomHostRejectedException : IllegalStateException("Only the host can tune this room.")

class ListenRoomClient(
  private val baseUrl: String = "https://elsewheremusic.com",
  private val wsBaseUrl: String = "wss://elsewheremusic.com",
) {
  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = false
  }

  private val httpClient: OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(12, TimeUnit.SECONDS)
    .readTimeout(12, TimeUnit.SECONDS)
    .writeTimeout(12, TimeUnit.SECONDS)
    .build()

  private val wsClient: OkHttpClient = httpClient.newBuilder()
    .readTimeout(0, TimeUnit.MILLISECONDS)
    .pingInterval(25, TimeUnit.SECONDS)
    .build()

  private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

  suspend fun createRoom(station: Station): Result<ListenRoomCreateResponse> =
    withContext(Dispatchers.IO) {
      runApiCatching {
        val roomStation = station.toListenRoomStation()
        val requestPayload = if (roomStation != null) {
          ListenRoomCreateRequest(station = roomStation)
        } else {
          ListenRoomCreateRequest(uuid = station.uuid.trim())
        }
        val body = json.encodeToString(ListenRoomCreateRequest.serializer(), requestPayload)
          .toRequestBody(jsonMediaType)
        val request = Request.Builder()
          .url("$baseUrl/api/listen-room")
          .post(body)
          .header("Accept", "application/json")
          .header("User-Agent", "ElsewhereAndroid/1.0")
          .build()
        httpClient.newCall(request).execute().use { response ->
          val text = response.body?.string().orEmpty()
          if (!response.isSuccessful) {
            error("HTTP ${response.code} creating room")
          }
          val created = json.decodeFromString(ListenRoomCreateResponse.serializer(), text)
          val code = requireNotNull(normalizeListenRoomCode(created.code)) { "Invalid room code" }
          val room = requireNotNull(created.room.validated(code)) { "Invalid room station" }
          created.copy(code = code, room = room)
        }
      }
    }

  suspend fun fetchRoom(code: String): Result<ListenRoomSnapshot> =
    withContext(Dispatchers.IO) {
      runApiCatching {
        val clean = requireNotNull(normalizeListenRoomCode(code)) { "Invalid room code" }
        val request = Request.Builder()
          .url("$baseUrl/api/listen-room/$clean")
          .get()
          .header("Accept", "application/json")
          .header("User-Agent", "ElsewhereAndroid/1.0")
          .build()
        httpClient.newCall(request).execute().use { response ->
          val text = response.body?.string().orEmpty()
          if (response.code == 404) throw ListenRoomClosedException()
          if (!response.isSuccessful) error("HTTP ${response.code} reading room")
          val received = json.decodeFromString(ListenRoomStateResponse.serializer(), text).room
          requireNotNull(received.validated(clean)) { "Invalid room station" }
        }
      }
    }

  suspend fun tuneRoom(code: String, hostToken: String, station: Station): Result<ListenRoomSnapshot> =
    withContext(Dispatchers.IO) {
      runApiCatching {
        val clean = requireNotNull(normalizeListenRoomCode(code)) { "Invalid room code" }
        val roomStation = station.toListenRoomStation() ?: error("Station has no stream URL")
        val body = json.encodeToString(
          ListenRoomTuneRequest.serializer(),
          ListenRoomTuneRequest(hostToken = hostToken, station = roomStation),
        ).toRequestBody(jsonMediaType)
        val request = Request.Builder()
          .url("$baseUrl/api/listen-room/$clean")
          .post(body)
          .header("Accept", "application/json")
          .header("User-Agent", "ElsewhereAndroid/1.0")
          .build()
        httpClient.newCall(request).execute().use { response ->
          val text = response.body?.string().orEmpty()
          if (response.code == 403) throw ListenRoomHostRejectedException()
          if (response.code == 404) throw ListenRoomClosedException()
          if (!response.isSuccessful) error("HTTP ${response.code} updating room")
          val received = json.decodeFromString(ListenRoomStateResponse.serializer(), text).room
          requireNotNull(received.validated(clean)) { "Invalid room station" }
        }
      }
    }

  fun connectWebSocket(
    code: String,
    clientId: String,
    onOpen: (WebSocket) -> Unit,
    onMessage: (WebSocket, ListenRoomServerMessage) -> Unit,
    onDisconnected: (WebSocket, Boolean) -> Unit,
  ): WebSocket {
    val clean = requireNotNull(normalizeListenRoomCode(code)) { "Invalid room code" }
    val request = Request.Builder()
      .url("$wsBaseUrl/api/listen-room/$clean/ws?clientId=$clientId")
      .header("User-Agent", "ElsewhereAndroid/1.0")
      .build()
    return wsClient.newWebSocket(
      request,
      object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
          onOpen(webSocket)
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
          val parsed = parseListenRoomServerMessage(text) ?: return
          onMessage(webSocket, parsed)
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
          onDisconnected(webSocket, response?.code == 404)
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
          webSocket.close(1000, null)
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
          onDisconnected(webSocket, code == 4001)
        }
      },
    )
  }

  fun shutdown() {
    runCatching { wsClient.dispatcher.executorService.shutdown() }
    runCatching { httpClient.dispatcher.executorService.shutdown() }
    runCatching { httpClient.connectionPool.evictAll() }
  }
}
