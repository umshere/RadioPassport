package com.elsewheremusic.app.data

import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

@kotlinx.serialization.Serializable
private data class TrailResponse(val stations: List<String> = emptyList())

@kotlinx.serialization.Serializable
private data class TrailRecordRequest(val from: String, val to: String)

@kotlinx.serialization.Serializable
private data class UsageBeaconRequest(val event: String, val source: String? = null)

internal inline fun <T> runApiCatching(block: () -> T): Result<T> =
  try {
    Result.success(block())
  } catch (cancelled: CancellationException) {
    throw cancelled
  } catch (error: Exception) {
    Result.failure(error)
  }

class ElsewhereApi(
  private val baseUrl: String = "https://elsewheremusic.com",
) {
  private val json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
  }

  private val journeyJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    encodeDefaults = true
  }

  @Volatile
  private var cachedRbMirror: String? = null

  private val countryCache = TtlCache<List<Station>>(ttlMs = CACHE_TTL_MS, maxEntries = CACHE_MAX_ENTRIES)
  private val countryLanguageCache = TtlCache<List<Station>>(ttlMs = CACHE_TTL_MS, maxEntries = CACHE_MAX_ENTRIES)
  private val countryStateCache = TtlCache<List<Station>>(ttlMs = CACHE_TTL_MS, maxEntries = CACHE_MAX_ENTRIES)
  private val searchCache = TtlCache<List<Station>>(ttlMs = CACHE_TTL_MS, maxEntries = CACHE_MAX_ENTRIES)

  suspend fun fetchCatalog(query: String? = null, limit: Int = 250): Result<CatalogResponse> =
    withContext(Dispatchers.IO) {
      runApiCatching {
        val trimmed = query?.trim().orEmpty()
        val (endpoint, timeoutMs) = if (trimmed.length >= 2) {
          val encoded = encodeQuery(trimmed)
          "$baseUrl/api/radio-catalog?stations=$CATALOG_QUERY_LIMIT&q=$encoded" to CATALOG_QUERY_TIMEOUT_MS
        } else {
          "$baseUrl/api/radio-catalog?stations=$limit" to DEFAULT_HTTP_TIMEOUT_MS
        }
        val body = httpGet(endpoint, timeoutMs = timeoutMs)
        json.decodeFromString(CatalogResponse.serializer(), body)
      }
    }

  suspend fun fetchCountryStations(country: String, limit: Int = 1000): Result<List<Station>> =
    withContext(Dispatchers.IO) {
      runApiCatching {
        val trimmed = country.trim()
        if (trimmed.isEmpty()) return@runApiCatching emptyList()

        val cacheKey = "${trimmed.lowercase()}|$limit"
        countryCache.get(cacheKey)?.let { return@runApiCatching it }

        val encoded = encodePathSegment(trimmed)
        val path = "/json/stations/bycountry/$encoded?limit=$limit&hidebroken=true&order=clickcount&reverse=true"
        val stations = runApiCatching { rbFetchStations(path) }
          .getOrElse {
            val fallback = fetchCatalog(query = trimmed, limit = limit).getOrThrow()
            fallback.stations.filter { it.country.equals(trimmed, ignoreCase = true) }
          }
        if (stations.isNotEmpty()) {
          countryCache.put(cacheKey, stations)
        }
        stations
      }
    }

  suspend fun fetchCountryLanguageStations(
    country: String,
    language: String,
    limit: Int = 400,
  ): Result<List<Station>> =
    withContext(Dispatchers.IO) {
      runApiCatching {
        val trimmedCountry = country.trim()
        val trimmedLang = language.trim()
        if (trimmedCountry.isEmpty() || trimmedLang.isEmpty()) return@runApiCatching emptyList()

        val cacheKey = "${trimmedCountry.lowercase()}|${trimmedLang.lowercase()}|$limit"
        countryLanguageCache.get(cacheKey)?.let { return@runApiCatching it }

        val encCountry = encodeQuery(trimmedCountry)
        val encLang = encodeQuery(trimmedLang.lowercase())
        val path = "/json/stations/search?country=$encCountry&language=$encLang&hidebroken=true&order=clickcount&reverse=true&limit=$limit"
        val stations = rbFetchStations(path)
        if (stations.isNotEmpty()) {
          countryLanguageCache.put(cacheKey, stations)
        }
        stations
      }
    }

  suspend fun fetchCountryStateStations(
    country: String,
    state: String,
    limit: Int = 400,
  ): Result<List<Station>> =
    withContext(Dispatchers.IO) {
      runApiCatching {
        val trimmedCountry = country.trim()
        val trimmedState = state.trim()
        if (trimmedState.isEmpty()) return@runApiCatching emptyList()

        val cacheKey = "${trimmedCountry.lowercase()}|${trimmedState.lowercase()}|$limit"
        countryStateCache.get(cacheKey)?.let { return@runApiCatching it }

        val expandedStates = SearchAliases.expandSearchTerms(trimmedState, maxTerms = 2)
        val encCountry = encodeQuery(trimmedCountry)

        val statePaths = expandedStates.map { term ->
          if (trimmedCountry.isNotBlank()) {
            val encState = encodeQuery(term)
            "/json/stations/search?country=$encCountry&state=$encState&hidebroken=true&order=clickcount&reverse=true&limit=$limit"
          } else {
            val encStatePath = encodePathSegment(term)
            "/json/stations/bystate/$encStatePath?limit=$limit&hidebroken=true&order=clickcount&reverse=true"
          }
        }

        val stateResults = fetchPathsConcurrently(statePaths, timeoutMs = SEARCH_ENDPOINT_TIMEOUT_MS)
        val stateStations = mergeStationsDeduped(*stateResults.mapNotNull { it.getOrNull() }.toTypedArray())

        val finalStations = if (stateStations.isNotEmpty() || trimmedCountry.isBlank()) {
          if (stateStations.isEmpty() && stateResults.all { it.isFailure }) {
            throw stateResults.firstNotNullOf { it.exceptionOrNull() }
          }
          stateStations
        } else {
          // City names in Radio Browser are sometimes indexed in station name rather than state.
          val namePaths = expandedStates.map { term ->
            val encName = encodeQuery(term)
            "/json/stations/search?country=$encCountry&name=$encName&hidebroken=true&order=clickcount&reverse=true&limit=$limit"
          }
          val nameResults = fetchPathsConcurrently(namePaths, timeoutMs = SEARCH_ENDPOINT_TIMEOUT_MS)
          val nameStations = mergeStationsDeduped(*nameResults.mapNotNull { it.getOrNull() }.toTypedArray())
          if (nameStations.isEmpty() && stateResults.all { it.isFailure } && nameResults.all { it.isFailure }) {
            throw nameResults.firstNotNullOfOrNull { it.exceptionOrNull() }
              ?: stateResults.firstNotNullOf { it.exceptionOrNull() }
          }
          nameStations
        }.take(limit)

        if (finalStations.isNotEmpty()) {
          countryStateCache.put(cacheKey, finalStations)
        }
        finalStations
      }
    }

  suspend fun searchStations(query: String, limit: Int = 180): Result<List<Station>> =
    withContext(Dispatchers.IO) {
      runApiCatching {
        val trimmed = query.trim().replace(Regex("\\s+"), " ")
        if (trimmed.isEmpty()) return@runApiCatching emptyList()

        val cacheKey = "${trimmed.lowercase()}|$limit"
        searchCache.get(cacheKey)?.let { return@runApiCatching it }

        val terms = SearchAliases.expandSearchTerms(trimmed)
        val primary = terms.first()

        val paths = buildList {
          val encName = encodeQuery(primary)
          val encPath = encodePathSegment(primary)
          val encLowerPath = encodePathSegment(primary.lowercase())

          add("/json/stations/search?name=$encName&limit=120&hidebroken=true&order=clickcount&reverse=true")
          add("/json/stations/bystate/$encPath?limit=100&hidebroken=true&order=clickcount&reverse=true")
          add("/json/stations/bylanguage/$encLowerPath?limit=120&hidebroken=true&order=clickcount&reverse=true")
          add("/json/stations/bytag/$encLowerPath?limit=100&hidebroken=true&order=clickcount&reverse=true")
          add("/json/stations/bycountry/$encPath?limit=120&hidebroken=true&order=clickcount&reverse=true")

          if (terms.size > 1) {
            val secondary = terms[1]
            val secName = encodeQuery(secondary)
            val secPath = encodePathSegment(secondary)
            val secLowerPath = encodePathSegment(secondary.lowercase())
            add("/json/stations/search?name=$secName&limit=120&hidebroken=true&order=clickcount&reverse=true")
            add("/json/stations/bystate/$secPath?limit=100&hidebroken=true&order=clickcount&reverse=true")
            add("/json/stations/bylanguage/$secLowerPath?limit=120&hidebroken=true&order=clickcount&reverse=true")
            add("/json/stations/bycountry/$secPath?limit=120&hidebroken=true&order=clickcount&reverse=true")
          }

          if (terms.size > 2) {
            val tertiary = terms[2]
            val terName = encodeQuery(tertiary)
            val terPath = encodePathSegment(tertiary)
            add("/json/stations/search?name=$terName&limit=120&hidebroken=true&order=clickcount&reverse=true")
            add("/json/stations/bystate/$terPath?limit=100&hidebroken=true&order=clickcount&reverse=true")
          }
        }

        val rbResults = fetchPathsConcurrently(paths, timeoutMs = SEARCH_ENDPOINT_TIMEOUT_MS)
        val anyRbSucceeded = rbResults.any { it.isSuccess }
        val merged = mergeStationsDeduped(*rbResults.mapNotNull { it.getOrNull() }.toTypedArray())

        val ranked = if (merged.isNotEmpty()) {
          SearchAliases.fuzzyRankSearchResults(trimmed, merged).take(limit)
        } else {
          val fallbackResult = fetchCatalog(query = trimmed, limit = limit.coerceAtMost(CATALOG_QUERY_LIMIT))
          if (fallbackResult.isSuccess) {
            val fallbackStations = fallbackResult.getOrThrow().stations
            SearchAliases.fuzzyRankSearchResults(trimmed, fallbackStations).take(limit)
          } else if (anyRbSucceeded) {
            emptyList()
          } else {
            throw fallbackResult.exceptionOrNull()
              ?: rbResults.firstNotNullOfOrNull { it.exceptionOrNull() }
              ?: IllegalStateException("Search failed for $trimmed")
          }
        }

        if (ranked.isNotEmpty()) {
          searchCache.put(cacheKey, ranked)
        }
        ranked
      }
    }

  private suspend fun fetchPathsConcurrently(
    paths: List<String>,
    timeoutMs: Long,
  ): List<Result<List<Station>>> = coroutineScope {
    paths.map { path ->
      async(Dispatchers.IO) {
        val deadlineMs = System.currentTimeMillis() + timeoutMs
        runApiCatching {
          withTimeoutOrNull(timeoutMs) {
            rbFetchStations(
              path = path,
              timeoutMs = SEARCH_MIRROR_ATTEMPT_TIMEOUT_MS,
              maxMirrors = SEARCH_MAX_MIRRORS,
              deadlineMs = deadlineMs,
            )
          } ?: throw SocketTimeoutException("Station search timed out")
        }
      }
    }.awaitAll()
  }

  private suspend fun rbFetchStations(
    path: String,
    timeoutMs: Int = 6_500,
    maxMirrors: Int = RADIO_BROWSER_MIRRORS.size,
    deadlineMs: Long? = null,
  ): List<Station> {
    val preferred = cachedRbMirror
    val orderedMirrors = buildList {
      if (preferred != null) add(preferred)
      RADIO_BROWSER_MIRRORS.forEach { if (it != preferred) add(it) }
    }.take(maxMirrors.coerceAtLeast(1))

    var lastError: Exception? = null
    for (mirror in orderedMirrors) {
      currentCoroutineContext().ensureActive()
      val effectiveTimeout = if (deadlineMs != null) {
        val remaining = (deadlineMs - System.currentTimeMillis()).toInt()
        if (remaining < 400) break
        remaining.coerceAtMost(timeoutMs)
      } else {
        timeoutMs
      }

      try {
        val body = httpGet("$mirror$path", timeoutMs = effectiveTimeout)
        val raw = json.decodeFromString(ListSerializer(RadioBrowserRawStation.serializer()), body)
        cachedRbMirror = mirror
        return mergeStationsDeduped(raw.mapNotNull { it.toStation() })
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (error: Exception) {
        lastError = error
      }
    }
    throw lastError ?: IllegalStateException("All Radio Browser mirrors failed for $path")
  }

  private fun encodeQuery(value: String): String =
    URLEncoder.encode(value, "UTF-8")

  private fun encodePathSegment(value: String): String =
    URLEncoder.encode(value, "UTF-8").replace("+", "%20")

  private class TtlCache<V>(
    private val ttlMs: Long,
    private val maxEntries: Int,
  ) {
    private data class Entry<V>(val value: V, val expiresAtMs: Long)

    private val map = object : LinkedHashMap<String, Entry<V>>(maxEntries + 1, 0.75f, true) {
      override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Entry<V>>?): Boolean {
        return size > maxEntries
      }
    }

    @Synchronized
    fun get(key: String): V? {
      val entry = map[key] ?: return null
      if (System.currentTimeMillis() > entry.expiresAtMs) {
        map.remove(key)
        return null
      }
      return entry.value
    }

    @Synchronized
    fun put(key: String, value: V) {
      map[key] = Entry(value = value, expiresAtMs = System.currentTimeMillis() + ttlMs)
    }
  }

  suspend fun fetchHomeIndex(): Result<HomeIndexResponse> =
    withContext(Dispatchers.IO) {
      runApiCatching {
        val body = httpGet("$baseUrl/?_data=routes%2F_index")
        json.decodeFromString(HomeIndexResponse.serializer(), body)
      }
    }

  suspend fun fetchArtistPage(artistId: String): Result<ArtistPageResponse> =
    withContext(Dispatchers.IO) {
      runApiCatching {
        val encoded = URLEncoder.encode(artistId.trim(), "UTF-8")
        val body = httpGet("$baseUrl/artist/$encoded?_data=routes%2Fartist.%24id")
        json.decodeFromString(ArtistPageResponse.serializer(), body)
      }
    }

  suspend fun fetchGenrePage(slug: String): Result<GenrePageResponse> =
    withContext(Dispatchers.IO) {
      runApiCatching {
        val encoded = URLEncoder.encode(slug.trim(), "UTF-8")
        val body = httpGet("$baseUrl/genre/$encoded?_data=routes%2Fgenre.%24slug")
        json.decodeFromString(GenrePageResponse.serializer(), body)
      }
    }

  // The web loader performs the Radio Browser tagExact lookup for this tradition.
  internal suspend fun fetchLocalSound(id: String): Result<LocalSoundResponse> =
    withContext(Dispatchers.IO) {
      runCatching {
        require(isLocalSoundId(id))
        val body = httpGet("$baseUrl/sound/$id?_data=routes%2Fsound.%24id")
        val response = json.decodeFromString(LocalSoundResponse.serializer(), body)
        require(response.tradition.id == id)
        response.copy(
          stations = response.exactStations(),
          others = response.others.validLocalSounds().filterNot { it.id == id },
        )
      }
    }

  suspend fun fetchStationByUuid(uuid: String): Result<Station?> =
    withContext(Dispatchers.IO) {
      runApiCatching {
        val encoded = URLEncoder.encode(uuid.trim(), "UTF-8")
        val body = httpGet("$baseUrl/api/station?uuid=$encoded")
        val wrapped = runApiCatching {
          json.decodeFromString(SingleStationResponse.serializer(), body).station
        }.getOrNull()
        val station = wrapped ?: runApiCatching {
          json.decodeFromString(Station.serializer(), body).takeIf { it.uuid.isNotBlank() }
        }.getOrNull()
        station?.withNetworkUrls()
      }
    }

  suspend fun fetchNowPlaying(
    streamUrl: String,
    stationName: String? = null,
    country: String? = null,
    language: String? = null,
    prev: String? = null,
  ): Result<NowPlayingResponse> =
    withContext(Dispatchers.IO) {
      runApiCatching {
        val params = buildList {
          add("url=" + URLEncoder.encode(streamUrl, "UTF-8"))
          stationName?.trim()?.takeIf { it.isNotEmpty() }?.let { add("station=" + URLEncoder.encode(it, "UTF-8")) }
          country?.trim()?.takeIf { it.isNotEmpty() }?.let { add("country=" + URLEncoder.encode(it, "UTF-8")) }
          language?.trim()?.takeIf { it.isNotEmpty() }?.let { add("language=" + URLEncoder.encode(it, "UTF-8")) }
          prev?.trim()?.takeIf { it.isNotEmpty() }?.let { add("prev=" + URLEncoder.encode(it, "UTF-8")) }
        }.joinToString("&")
        val endpoint = "$baseUrl/api/now-playing?$params"
        val body = httpGet(endpoint, timeoutMs = 10_000)
        json.decodeFromString(NowPlayingResponse.serializer(), body)
      }
    }

  /** Anonymous collective listener trail: top next station UUIDs after `fromId`. */
  suspend fun fetchTrail(fromId: String): List<String> =
    withContext(Dispatchers.IO) {
      runApiCatching {
        val encoded = URLEncoder.encode(fromId.trim(), "UTF-8")
        val body = httpGet("$baseUrl/api/trail?from=$encoded", timeoutMs = 2_500)
        json.decodeFromString(TrailResponse.serializer(), body).stations
      }.getOrDefault(emptyList())
    }

  /** Record one anonymous station A -> station B transition after lingering >= 90s on A. */
  suspend fun recordTrail(fromId: String, toId: String) {
    if (fromId.isBlank() || toId.isBlank() || fromId == toId) return
    withContext(Dispatchers.IO) {
      runApiCatching {
        val payload = json.encodeToString(TrailRecordRequest.serializer(), TrailRecordRequest(from = fromId, to = toId))
        postForStatus("$baseUrl/api/trail", payload, timeoutMs = 2_500)
      }
    }
  }

  /** Send one anonymous usage counter beacon to /api/usage (no ID, no station, no text). */
  suspend fun logUsage(event: String, source: String? = null) {
    if (event.isBlank()) return
    withContext(Dispatchers.IO) {
      runApiCatching {
        val payload = json.encodeToString(UsageBeaconRequest.serializer(), UsageBeaconRequest(event = event, source = source))
        postForStatus("$baseUrl/api/usage", payload, timeoutMs = 2_500)
      }
    }
  }

  suspend fun fetchKeeperFact(kind: String, name: String): Result<KeeperFactResponse> =
    withContext(Dispatchers.IO) {
      runApiCatching {
        val payload = json.encodeToString(KeeperFactRequest.serializer(), KeeperFactRequest(kind = kind, name = name))
        val body = httpPostJson("$baseUrl/api/keeper/fact", payload)
        json.decodeFromString(KeeperFactResponse.serializer(), body)
      }
    }

  /** Is this name a person or a group Wikipedia knows? */
  suspend fun findKeeperSubject(name: String): Result<KeeperSubjectResponse> =
    withContext(Dispatchers.IO) {
      runApiCatching {
        val payload = json.encodeToString(KeeperSubjectRequest.serializer(), KeeperSubjectRequest(name))
        json.decodeFromString(KeeperSubjectResponse.serializer(), httpPostJson("$baseUrl/api/keeper/subject", payload))
      }
    }

  suspend fun askKeeper(request: KeeperAskRequest): Result<KeeperAskResponse> =
    withContext(Dispatchers.IO) {
      runApiCatching {
        val payload = json.encodeToString(KeeperAskRequest.serializer(), request)
        val body = httpPostJson("$baseUrl/api/keeper/ask", payload)
        json.decodeFromString(KeeperAskResponse.serializer(), body)
      }
    }

  /**
   * POST /api/keeper/journey. A non-200, a timeout, or a version other than 1 is a failure.
   * Callers must not tune on failure. The body of an error is never surfaced.
   */
  suspend fun requestKeeperJourney(request: KeeperJourneyRequest): Result<KeeperJourneyResponse> =
    withContext(Dispatchers.IO) {
      runApiCatching {
        val payload = journeyJson.encodeToString(KeeperJourneyRequest.serializer(), request)
        val response = postForStatus("$baseUrl/api/keeper/journey", payload, timeoutMs = 12_000)
        if (!keeperJourneyHttpAccepted(response.code)) error("journey ${response.code}")
        val parsed = journeyJson.decodeFromString(KeeperJourneyResponse.serializer(), response.body)
        if (parsed.v != KEEPER_JOURNEY_VERSION) error("journey version")
        parsed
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

  private data class HttpText(val code: Int, val body: String)

  private fun postForStatus(urlString: String, jsonBody: String, timeoutMs: Int): HttpText {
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
      return HttpText(code, text)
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

  private companion object {
    const val CACHE_TTL_MS = 10L * 60L * 1000L
    const val CACHE_MAX_ENTRIES = 60
    const val CATALOG_QUERY_LIMIT = 250
    const val CATALOG_QUERY_TIMEOUT_MS = 10_000
    const val DEFAULT_HTTP_TIMEOUT_MS = 15_000
    const val SEARCH_ENDPOINT_TIMEOUT_MS = 5_000L
    const val SEARCH_MIRROR_ATTEMPT_TIMEOUT_MS = 3_500
    const val SEARCH_MAX_MIRRORS = 2

    val RADIO_BROWSER_MIRRORS = listOf(
      "https://de1.api.radio-browser.info",
      "https://nl1.api.radio-browser.info",
      "https://at1.api.radio-browser.info",
      "https://de2.api.radio-browser.info",
      "https://fi1.api.radio-browser.info",
      "https://fr1.api.radio-browser.info",
      "https://gb1.api.radio-browser.info",
      "https://us1.api.radio-browser.info",
      "https://all.api.radio-browser.info",
    )
  }
}
