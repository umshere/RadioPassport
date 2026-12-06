package com.elsewheremusic.app.data

import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

class ElsewhereApi(
  private val baseUrl: String = "https://elsewheremusic.com",
) {
  private val json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
  }

  suspend fun fetchCatalog(query: String? = null, limit: Int = 250): Result<CatalogResponse> =
    withContext(Dispatchers.IO) {
      runCatching {
        val trimmed = query?.trim().orEmpty()
        val endpoint = if (trimmed.length >= 2) {
          val encoded = URLEncoder.encode(trimmed, "UTF-8")
          "$baseUrl/api/radio-catalog?q=$encoded"
        } else {
          "$baseUrl/api/radio-catalog?stations=$limit"
        }
        val body = httpGet(endpoint)
        json.decodeFromString(CatalogResponse.serializer(), body)
      }
    }

  suspend fun fetchStationByUuid(uuid: String): Result<Station?> =
    withContext(Dispatchers.IO) {
      runCatching {
        val encoded = URLEncoder.encode(uuid.trim(), "UTF-8")
        val body = httpGet("$baseUrl/api/station?uuid=$encoded")
        val wrapped = runCatching {
          json.decodeFromString(SingleStationResponse.serializer(), body).station
        }.getOrNull()
        wrapped ?: runCatching {
          json.decodeFromString(Station.serializer(), body).takeIf { it.uuid.isNotBlank() }
        }.getOrNull()
      }
    }

  suspend fun fetchNowPlaying(streamUrl: String): Result<NowPlayingResponse> =
    withContext(Dispatchers.IO) {
      runCatching {
        val encoded = URLEncoder.encode(streamUrl, "UTF-8")
        val endpoint = "$baseUrl/api/now-playing?url=$encoded"
        val body = httpGet(endpoint, timeoutMs = 10_000)
        json.decodeFromString(NowPlayingResponse.serializer(), body)
      }
    }

  suspend fun fetchKeeperFact(kind: String, name: String): Result<KeeperFactResponse> =
    withContext(Dispatchers.IO) {
      runCatching {
        val payload = json.encodeToString(KeeperFactRequest.serializer(), KeeperFactRequest(kind = kind, name = name))
        val body = httpPostJson("$baseUrl/api/keeper/fact", payload)
        json.decodeFromString(KeeperFactResponse.serializer(), body)
      }
    }

  suspend fun askKeeper(request: KeeperAskRequest): Result<KeeperAskResponse> =
    withContext(Dispatchers.IO) {
      runCatching {
        val payload = json.encodeToString(KeeperAskRequest.serializer(), request)
        val body = httpPostJson("$baseUrl/api/keeper/ask", payload)
        json.decodeFromString(KeeperAskResponse.serializer(), body)
      }
    }

  private fun httpGet(urlString: String, timeoutMs: Int = 15_000): String {
    val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
      requestMethod = "GET"
      connectTimeout = timeoutMs
      readTimeout = timeoutMs
      setRequestProperty("Accept", "application/json")
      setRequestProperty("User-Agent", "ElsewhereAndroid/1.0")
    }
    try {
      val code = connection.responseCode
      val stream = if (code in 200..299) connection.inputStream else connection.errorStream
      val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
      if (code !in 200..299) {
        error("HTTP $code from $urlString")
      }
      return text
    } finally {
      connection.disconnect()
    }
  }

  private fun httpPostJson(urlString: String, jsonBody: String, timeoutMs: Int = 12_000): String {
    val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
      requestMethod = "POST"
      doOutput = true
      connectTimeout = timeoutMs
      readTimeout = timeoutMs
      setRequestProperty("Content-Type", "application/json; charset=utf-8")
      setRequestProperty("Accept", "application/json")
      setRequestProperty("User-Agent", "ElsewhereAndroid/1.0")
    }
    try {
      connection.outputStream.use { out ->
        out.write(jsonBody.toByteArray(Charsets.UTF_8))
      }
      val code = connection.responseCode
      val stream = if (code in 200..299) connection.inputStream else connection.errorStream
      val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
      if (code !in 200..299 && text.isBlank()) {
        error("HTTP $code from $urlString")
      }
      return text
    } finally {
      connection.disconnect()
    }
  }
}
