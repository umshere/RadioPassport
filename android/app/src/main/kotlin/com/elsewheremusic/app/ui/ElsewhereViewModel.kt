package com.elsewheremusic.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.elsewheremusic.app.audio.PlaybackHopBridge
import com.elsewheremusic.app.audio.RadioPlayerController
import com.elsewheremusic.app.audio.RoomState
import com.elsewheremusic.app.audio.SignalState
import com.elsewheremusic.app.data.CountryItem
import com.elsewheremusic.app.data.ElsewhereApi
import com.elsewheremusic.app.data.HourBucket
import com.elsewheremusic.app.data.KeeperAskFacts
import com.elsewheremusic.app.data.KeeperAskHour
import com.elsewheremusic.app.data.KeeperAskRequest
import com.elsewheremusic.app.data.KeeperAskStation
import com.elsewheremusic.app.data.KeeperAskTrack
import com.elsewheremusic.app.data.StampStore
import com.elsewheremusic.app.data.StampedStationRecord
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.data.extractTicketUuid
import java.time.Instant
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ActiveOverlay {
  NONE,
  DESK,
  ATLAS,
  PASSPORT,
}

data class KeeperPostcard(
  val topic: String,
  val fact: String,
  val kind: String,
)

data class KeeperExchange(
  val question: String,
  val answer: String,
  val fromNotebook: Boolean,
)

data class StampToast(
  val id: Long,
  val city: String,
  val stationName: String,
)

data class HallUiState(
  val isLoading: Boolean = true,
  val errorMessage: String? = null,
  val catalogStations: List<Station> = emptyList(),
  val searchResults: List<Station>? = null,
  val isSearching: Boolean = false,
  val countries: List<CountryItem> = emptyList(),
  val searchQuery: String = "",
  val selectedHour: HourBucket? = null,
  val selectedCountry: String? = null,
  val stampedIds: Set<String> = emptySet(),
  val stampedRecords: List<StampedStationRecord> = emptyList(),
  val arrivalStation: Station? = null,
  val isDarkAtmosphere: Boolean = true,
  val activeOverlay: ActiveOverlay = ActiveOverlay.NONE,
  val keeperNotice: String? = null,
  val keeperPostcard: KeeperPostcard? = null,
  val isLoadingPostcard: Boolean = false,
  val keeperHistory: List<KeeperExchange> = emptyList(),
  val isAskingKeeper: Boolean = false,
  val stampToast: StampToast? = null,
) {
  val visibleStations: List<Station>
    get() {
      val base = searchResults ?: catalogStations
      return base.filter { station ->
        val matchesCountry = selectedCountry == null ||
          station.country.equals(selectedCountry, ignoreCase = true)
        val matchesHour = selectedHour == null ||
          station.localHourAndClock()?.first == selectedHour
        matchesCountry && matchesHour
      }
    }

  val resolvedPassportRecords: List<StampedStationRecord>
    get() {
      val recordsById = stampedRecords.associateBy { it.station.uuid }
      val catalogById = (catalogStations + (searchResults ?: emptyList()) + listOfNotNull(arrivalStation))
        .associateBy { it.uuid }
      val ordered = stampedRecords.toMutableList()
      stampedIds.forEach { id ->
        if (id !in recordsById) {
          catalogById[id]?.let { ordered.add(StampedStationRecord(station = it)) }
        }
      }
      return ordered
    }

  val stampedStations: List<Station>
    get() = resolvedPassportRecords.map { it.station }
}

class ElsewhereViewModel(application: Application) : AndroidViewModel(application) {
  private val api = ElsewhereApi()
  private val stampStore = StampStore(application)
  private val playerController = RadioPlayerController(
    context = application,
    api = api,
    scope = viewModelScope,
    onAutoStampReached = { station -> markStamped(station, fromAutoStamp = true) },
  )

  private val _uiState = MutableStateFlow(
    run {
      val initialRecords = stampStore.loadStampedRecords()
      val legacyIds = stampStore.loadStampedIds()
      val mergedIds = legacyIds + initialRecords.map { it.station.uuid }
      if (mergedIds != legacyIds) {
        stampStore.saveStampedIds(mergedIds)
      }
      val cached = stampStore.loadCachedCatalog()
      val cachedCountries = cached?.countries.orEmpty()
        .filter { it.name.isNotBlank() && it.stationcount > 0 }
        .sortedByDescending { it.stationcount }
      val cachedStations = cached?.stations.orEmpty()
      HallUiState(
        isLoading = cachedStations.isEmpty(),
        catalogStations = cachedStations,
        countries = cachedCountries,
        arrivalStation = pickArrivalStation(cachedStations),
        stampedIds = mergedIds,
        stampedRecords = initialRecords,
        isDarkAtmosphere = stampStore.loadDarkAtmosphere(defaultDark = true),
      )
    },
  )
  val uiState: StateFlow<HallUiState> = _uiState.asStateFlow()
  val roomState: StateFlow<RoomState> = playerController.roomState

  private var searchJob: Job? = null
  private var postcardJob: Job? = null
  private var toastJob: Job? = null
  private var postcardCycleIndex: Int = 0

  init {
    PlaybackHopBridge.onHopRequest = { delta -> hopStation(delta) }
    migrateLegacyStamps(_uiState.value.catalogStations)
    refreshCatalog()
  }

  fun refreshCatalog() {
    viewModelScope.launch {
      if (_uiState.value.catalogStations.isEmpty()) {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
      }
      api.fetchCatalog(limit = 300)
        .onSuccess { response ->
          val sortedCountries = response.countries
            .filter { it.name.isNotBlank() && it.stationcount > 0 }
            .sortedByDescending { it.stationcount }
          if (response.stations.isNotEmpty()) {
            stampStore.saveCachedCatalog(response)
            migrateLegacyStamps(response.stations)
          }
          val featured = pickArrivalStation(response.stations)
          _uiState.update { state ->
            val hasStations = response.stations.isNotEmpty() || state.catalogStations.isNotEmpty()
            state.copy(
              isLoading = false,
              catalogStations = if (response.stations.isNotEmpty()) response.stations else state.catalogStations,
              countries = if (sortedCountries.isNotEmpty()) sortedCountries else state.countries,
              arrivalStation = state.arrivalStation ?: featured,
              errorMessage = if (!hasStations) "Signal lost — no departures on the board." else null,
            )
          }
        }
        .onFailure { err ->
          _uiState.update { state ->
            if (state.catalogStations.isNotEmpty()) {
              state.copy(
                isLoading = false,
                errorMessage = null,
                keeperNotice = state.keeperNotice ?: "Offline — showing your last departures board.",
              )
            } else {
              state.copy(
                isLoading = false,
                errorMessage = err.localizedMessage ?: "Signal lost — unable to reach elsewheremusic.com",
              )
            }
          }
        }
    }
  }

  private fun migrateLegacyStamps(stations: List<Station>) {
    if (stations.isEmpty()) return
    _uiState.update { state ->
      val existingIds = state.stampedRecords.map { it.station.uuid }.toSet()
      val missingIds = state.stampedIds - existingIds
      if (missingIds.isEmpty()) return@update state
      val byId = stations.associateBy { it.uuid }
      val migrated = missingIds.mapNotNull { id ->
        byId[id]?.let { StampedStationRecord(station = it) }
      }
      if (migrated.isEmpty()) return@update state
      val updatedRecords = state.stampedRecords + migrated
      stampStore.saveStampedRecords(updatedRecords)
      state.copy(stampedRecords = updatedRecords)
    }
  }

  fun handleDeepLinkUri(uriString: String?) {
    val uuid = extractTicketUuid(uriString) ?: return
    viewModelScope.launch {
      val localMatch = (_uiState.value.catalogStations + (_uiState.value.searchResults ?: emptyList()))
        .firstOrNull { it.uuid.equals(uuid, ignoreCase = true) }
      val target = localMatch ?: api.fetchStationByUuid(uuid).getOrNull()
      if (target != null) {
        tune(target)
        _uiState.update { it.copy(activeOverlay = ActiveOverlay.DESK) }
      } else {
        _uiState.update { it.copy(keeperNotice = "That ticket’s station isn’t on the board right now.") }
      }
    }
  }

  fun hopStation(delta: Int) {
    val pool = _uiState.value.visibleStations
      .ifEmpty { _uiState.value.catalogStations }
      .filter { it.playableUrl != null }
    if (pool.isEmpty()) return
    val currentId = roomState.value.station?.uuid ?: _uiState.value.arrivalStation?.uuid
    val idx = pool.indexOfFirst { it.uuid == currentId }
    val nextIdx = if (idx == -1) {
      0
    } else {
      ((idx + delta) % pool.size + pool.size) % pool.size
    }
    tune(pool[nextIdx])
  }

  fun startSleepTimer(minutes: Int) = playerController.startSleepTimer(minutes)

  fun cancelSleepTimer() = playerController.cancelSleepTimer()

  fun dismissStampToast() {
    toastJob?.cancel()
    _uiState.update { it.copy(stampToast = null) }
  }

  fun dealFreshBoard() {
    _uiState.update { state ->
      if (state.catalogStations.isEmpty()) return@update state
      val shuffled = state.catalogStations.shuffled()
      val nextArrival = pickArrivalStation(shuffled)
      state.copy(
        catalogStations = shuffled,
        arrivalStation = nextArrival ?: state.arrivalStation,
        keeperNotice = "Leave it with me. Fresh departures on the board.",
      )
    }
  }

  fun surpriseMe() {
    val pool = _uiState.value.visibleStations.ifEmpty { _uiState.value.catalogStations }
    val picked = pool.filter { it.hasCoordinates && it.playableUrl != null }.randomOrNull()
      ?: pool.firstOrNull { it.playableUrl != null }
      ?: return
    tune(picked)
  }

  fun onSearchQueryChange(query: String) {
    _uiState.update { it.copy(searchQuery = query, keeperNotice = null) }
    searchJob?.cancel()
    val trimmed = query.trim()
    if (trimmed.length < 2) {
      _uiState.update { it.copy(searchResults = null, isSearching = false) }
      return
    }
    searchJob = viewModelScope.launch {
      delay(350L)
      _uiState.update { it.copy(isSearching = true) }
      api.fetchCatalog(query = trimmed)
        .onSuccess { response ->
          _uiState.update {
            it.copy(
              searchResults = response.stations,
              isSearching = false,
            )
          }
        }
        .onFailure {
          _uiState.update { it.copy(isSearching = false) }
        }
    }
  }

  fun toggleHour(bucket: HourBucket) {
    _uiState.update { state ->
      val nextHour = if (state.selectedHour == bucket) null else bucket
      val nextArrival = if (nextHour != null) {
        state.catalogStations.firstOrNull { it.localHourAndClock()?.first == nextHour }
          ?: state.arrivalStation
      } else {
        state.arrivalStation
      }
      state.copy(
        selectedHour = nextHour,
        arrivalStation = nextArrival,
        keeperNotice = nextHour?.let { "Off we go: somewhere it’s ${it.word}." },
      )
    }
  }

  fun selectCountry(countryName: String?) {
    _uiState.update { state ->
      val nextArrival = if (countryName != null) {
        state.catalogStations.firstOrNull { it.country.equals(countryName, ignoreCase = true) }
          ?: state.arrivalStation
      } else {
        state.arrivalStation
      }
      state.copy(
        selectedCountry = countryName,
        arrivalStation = nextArrival,
        activeOverlay = ActiveOverlay.NONE,
        keeperNotice = countryName?.let { "Departures for $it." },
      )
    }
  }

  fun openOverlay(overlay: ActiveOverlay) {
    if (overlay == ActiveOverlay.DESK && roomState.value.station == null) return
    _uiState.update { it.copy(activeOverlay = overlay) }
  }

  fun closeOverlay() {
    _uiState.update { it.copy(activeOverlay = ActiveOverlay.NONE) }
  }

  fun toggleStamp(station: Station) {
    var added = false
    _uiState.update { state ->
      val nextIds = state.stampedIds.toMutableSet()
      added = nextIds.add(station.uuid)
      val nextRecords = if (added) {
        val dateStamp = Instant.now().toString().take(10)
        val postcard = if (roomState.value.station?.uuid == station.uuid) state.keeperPostcard?.fact else null
        listOf(StampedStationRecord(station = station, stampedAt = dateStamp, postcardFact = postcard)) +
          state.stampedRecords.filterNot { it.station.uuid == station.uuid }
      } else {
        nextIds.remove(station.uuid)
        state.stampedRecords.filterNot { it.station.uuid == station.uuid }
      }
      stampStore.saveStampedIds(nextIds)
      stampStore.saveStampedRecords(nextRecords)
      state.copy(
        stampedIds = nextIds,
        stampedRecords = nextRecords,
        keeperNotice = if (added) "Stamped. ${station.primaryCity} is in your passport now." else null,
      )
    }
    if (added) {
      triggerStampToast(station)
    }
  }

  private fun markStamped(station: Station, fromAutoStamp: Boolean) {
    var added = false
    _uiState.update { state ->
      if (station.uuid in state.stampedIds) return@update state
      added = true
      val nextIds = state.stampedIds + station.uuid
      val dateStamp = Instant.now().toString().take(10)
      val postcard = if (roomState.value.station?.uuid == station.uuid) state.keeperPostcard?.fact else null
      val nextRecords = listOf(StampedStationRecord(station = station, stampedAt = dateStamp, postcardFact = postcard)) +
        state.stampedRecords.filterNot { it.station.uuid == station.uuid }
      stampStore.saveStampedIds(nextIds)
      stampStore.saveStampedRecords(nextRecords)
      state.copy(
        stampedIds = nextIds,
        stampedRecords = nextRecords,
        keeperNotice = if (fromAutoStamp) "Stamped. ${station.primaryCity} is in your passport now." else state.keeperNotice,
      )
    }
    if (added) {
      triggerStampToast(station)
    }
  }

  private fun triggerStampToast(station: Station) {
    val toastId = System.currentTimeMillis()
    val toast = StampToast(id = toastId, city = station.primaryCity, stationName = station.name)
    _uiState.update { it.copy(stampToast = toast) }
    toastJob?.cancel()
    toastJob = viewModelScope.launch {
      delay(4_000L)
      _uiState.update { state ->
        if (state.stampToast?.id == toastId) state.copy(stampToast = null) else state
      }
    }
  }

  fun toggleAtmosphere() {
    _uiState.update { state ->
      val next = !state.isDarkAtmosphere
      stampStore.saveDarkAtmosphere(next)
      state.copy(isDarkAtmosphere = next)
    }
  }

  fun tune(station: Station) {
    postcardCycleIndex = 0
    _uiState.update {
      it.copy(
        arrivalStation = station,
        keeperNotice = "Landed in ${station.primaryCity}. Papers in order.",
        keeperPostcard = null,
        keeperHistory = emptyList(),
      )
    }
    playerController.tune(station)
    loadKeeperPostcard(station, cycleOffset = 0)
  }

  fun loadAnotherPostcard() {
    val station = roomState.value.station ?: _uiState.value.arrivalStation ?: return
    postcardCycleIndex += 1
    loadKeeperPostcard(station, cycleOffset = postcardCycleIndex)
  }

  private fun loadKeeperPostcard(station: Station, cycleOffset: Int) {
    val candidates = buildList {
      val cityName = station.primaryCity.takeIf { it.length >= 2 && it != "Elsewhere" }
      if (cityName != null) add("place" to cityName)
      station.country.takeIf { it.length >= 2 && !it.equals(cityName, ignoreCase = true) }?.let {
        add("country" to it)
      }
      station.language?.split(",")?.firstOrNull()?.trim()?.takeIf { it.length >= 2 }?.let {
        add("language" to it)
      }
      station.resolvedTags.firstOrNull { it.length >= 2 }?.let {
        add("genre" to it)
      }
    }
    if (candidates.isEmpty()) return

    postcardJob?.cancel()
    postcardJob = viewModelScope.launch {
      _uiState.update { it.copy(isLoadingPostcard = true) }
      var resolved: KeeperPostcard? = null
      for (step in candidates.indices) {
        val (kind, name) = candidates[(cycleOffset + step) % candidates.size]
        val res = api.fetchKeeperFact(kind, name).getOrNull()
        val fact = res?.fact?.trim()?.takeIf { it.isNotBlank() }
        if (fact != null) {
          resolved = KeeperPostcard(
            topic = res.topic?.takeIf { it.isNotBlank() } ?: name,
            fact = fact,
            kind = kind,
          )
          break
        }
      }
      _uiState.update { current ->
        val updatedRecords = if (resolved != null && current.stampedRecords.any { it.station.uuid == station.uuid && it.postcardFact == null }) {
          val next = current.stampedRecords.map { rec ->
            if (rec.station.uuid == station.uuid && rec.postcardFact == null) {
              rec.copy(postcardFact = resolved.fact)
            } else {
              rec
            }
          }
          stampStore.saveStampedRecords(next)
          next
        } else {
          current.stampedRecords
        }
        if (roomState.value.station?.uuid == station.uuid || _uiState.value.arrivalStation?.uuid == station.uuid) {
          current.copy(
            keeperPostcard = resolved ?: current.keeperPostcard,
            stampedRecords = updatedRecords,
            isLoadingPostcard = false,
          )
        } else {
          current.copy(stampedRecords = updatedRecords, isLoadingPostcard = false)
        }
      }
    }
  }

  fun askKeeper(rawQuestion: String) {
    val question = rawQuestion.replace(Regex("\\s+"), " ").trim()
    val station = roomState.value.station ?: return
    if (question.isBlank() || _uiState.value.isAskingKeeper) return

    val room = roomState.value
    val solar = station.solarSky()
    val trackTitle = room.nowPlayingTrackTitle
    val trackArtist = room.nowPlayingArtist
    val hasTrack = !trackTitle.isNullOrBlank() || !room.nowPlayingTitle.isNullOrBlank()
    val titlesState = when {
      hasTrack -> "sent"
      room.signal == SignalState.LIVE && room.listenSeconds < 12 -> "waiting"
      else -> "none"
    }

    val facts = KeeperAskFacts(
      station = KeeperAskStation(
        name = station.name,
        country = station.country,
        language = station.language,
        bitrate = station.bitrate.takeIf { it > 0 },
        codec = station.codec,
        tags = station.resolvedTags.take(8),
      ),
      city = station.primaryCity,
      hour = solar?.let {
        KeeperAskHour(
          clock = it.clock,
          localHour = it.localHour,
          solar = it.bucket.word,
        )
      },
      titles = titlesState,
      track = if (hasTrack) {
        KeeperAskTrack(
          artist = trackArtist,
          title = trackTitle ?: room.nowPlayingTitle,
        )
      } else {
        null
      },
      dossier = null,
    )

    viewModelScope.launch {
      _uiState.update { it.copy(isAskingKeeper = true) }
      val response = api.askKeeper(KeeperAskRequest(question = question, facts = facts)).getOrNull()
      val answer = response?.answer?.trim()?.takeIf { it.isNotBlank() }
        ?: "The desk is quiet right now; the radio’s still on."
      val fromNotebook = response?.basis == "knowledge"
      _uiState.update { state ->
        state.copy(
          isAskingKeeper = false,
          keeperHistory = listOf(KeeperExchange(question = question, answer = answer, fromNotebook = fromNotebook)) +
            state.keeperHistory.take(5),
        )
      }
    }
  }

  fun togglePlayPause() {
    playerController.togglePlayPause()
  }

  fun stopPlayback() {
    postcardJob?.cancel()
    toastJob?.cancel()
    playerController.stop()
    _uiState.update {
      it.copy(
        activeOverlay = if (it.activeOverlay == ActiveOverlay.DESK) ActiveOverlay.NONE else it.activeOverlay,
        keeperNotice = null,
        keeperPostcard = null,
        keeperHistory = emptyList(),
        stampToast = null,
      )
    }
  }

  private fun pickArrivalStation(stations: List<Station>): Station? =
    stations.firstOrNull { it.hasCoordinates && !it.city.isNullOrBlank() && it.playableUrl != null }
      ?: stations.firstOrNull { it.hasCoordinates && it.playableUrl != null }
      ?: stations.firstOrNull { it.playableUrl != null }

  override fun onCleared() {
    PlaybackHopBridge.onHopRequest = null
    playerController.release()
    super.onCleared()
  }
}
