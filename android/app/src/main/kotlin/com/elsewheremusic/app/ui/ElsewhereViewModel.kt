package com.elsewheremusic.app.ui

import android.app.Application
import android.widget.Toast
import android.os.SystemClock
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.elsewheremusic.app.BuildConfig
import com.elsewheremusic.app.LauncherShortcut
import com.elsewheremusic.app.data.voiceQuery
import com.elsewheremusic.app.data.voiceMatches
import com.elsewheremusic.app.audio.CastController
import com.elsewheremusic.app.audio.CastStatus
import com.elsewheremusic.app.audio.canPlayJourneyStation
import com.elsewheremusic.app.audio.pickCastFallbackStation
import com.elsewheremusic.app.audio.PlaybackHopBridge
import com.elsewheremusic.app.audio.RadioPlayerController
import com.elsewheremusic.app.audio.RoomState
import com.elsewheremusic.app.audio.SignalState
import com.elsewheremusic.app.data.ARTIST_CHIPS
import com.elsewheremusic.app.data.ArtistPageResponse
import com.elsewheremusic.app.data.CountryItem
import com.elsewheremusic.app.data.CuratedStations
import com.elsewheremusic.app.data.ElsewhereApi
import com.elsewheremusic.app.data.GenrePageResponse
import com.elsewheremusic.app.data.GenreTile
import com.elsewheremusic.app.data.HourBucket
import com.elsewheremusic.app.data.InMemoryKeeperSink
import com.elsewheremusic.app.data.KeeperDetour
import com.elsewheremusic.app.data.KeeperJourneyClient
import com.elsewheremusic.app.data.KeeperJourneyController
import com.elsewheremusic.app.data.KeeperJourneyCopy
import com.elsewheremusic.app.data.KeeperJourneyFixture
import com.elsewheremusic.app.data.KeeperJourneyIntent
import com.elsewheremusic.app.data.KeeperJourneyStep
import com.elsewheremusic.app.data.KeeperJourneyTransport
import com.elsewheremusic.app.data.KeeperJourneyUi
import com.elsewheremusic.app.data.KeeperMeasurement
import com.elsewheremusic.app.data.KEEPER_TRAIL_LINGER_MS
import com.elsewheremusic.app.data.KeeperMemoryContext
import com.elsewheremusic.app.data.KeeperMemoryStore
import com.elsewheremusic.app.data.boostStationsByTrail
import com.elsewheremusic.app.data.describeKeeperMemory
import com.elsewheremusic.app.data.memoryArrivalLine
import com.elsewheremusic.app.data.KeeperResponseOutcome
import com.elsewheremusic.app.data.KeeperSignal
import com.elsewheremusic.app.data.KeeperTextRoute
import com.elsewheremusic.app.data.ApiKeeperJourneyClient
import com.elsewheremusic.app.data.KeeperAskFacts
import com.elsewheremusic.app.data.KeeperAskHour
import com.elsewheremusic.app.data.KeeperAskAbout
import com.elsewheremusic.app.data.KeeperAskRequest
import com.elsewheremusic.app.data.keeperTopicKind
import com.elsewheremusic.app.data.KeeperAskStation
import com.elsewheremusic.app.data.KeeperAskTrack
import com.elsewheremusic.app.data.KeeperFindContext
import com.elsewheremusic.app.data.KeeperLocalPlan
import com.elsewheremusic.app.data.KeeperPage
import com.elsewheremusic.app.data.KeeperStationQuery
import com.elsewheremusic.app.data.planKeeperCommand
import com.elsewheremusic.app.data.rankKeeperMoveCandidates
import com.elsewheremusic.app.data.SearchAliases
import com.elsewheremusic.app.data.LibraryStore
import com.elsewheremusic.app.data.IncomingRoomInvite
import com.elsewheremusic.app.data.ListenRoomClient
import com.elsewheremusic.app.data.ListenRoomClosedException
import com.elsewheremusic.app.data.ListenRoomHostRejectedException
import com.elsewheremusic.app.data.ListenRoomRole
import com.elsewheremusic.app.data.ListenRoomServerMessage
import com.elsewheremusic.app.data.ListenRoomSnapshot
import com.elsewheremusic.app.data.ListenRoomStatus
import com.elsewheremusic.app.data.ListenRoomUiState
import com.elsewheremusic.app.data.StampStore
import com.elsewheremusic.app.data.ThemePreference
import com.elsewheremusic.app.data.StampedStationRecord
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.data.buildPlayQueue
import com.elsewheremusic.app.data.stepInQueue
import com.elsewheremusic.app.data.extractArtistId
import com.elsewheremusic.app.data.extractGenreSlug
import com.elsewheremusic.app.data.extractRoomCode
import com.elsewheremusic.app.data.extractTicketUuid
import com.elsewheremusic.app.data.normalizeListenRoomCode
import okhttp3.WebSocket
import com.elsewheremusic.app.data.keeperRecoveryStation
import com.elsewheremusic.app.data.languageLabel
import com.elsewheremusic.app.data.languageChipsFromStations
import com.elsewheremusic.app.data.nearbyStations
import com.elsewheremusic.app.data.rankAndMergeStations
import com.elsewheremusic.app.data.regionChipsFromStations
import com.elsewheremusic.app.data.stationMatchesRegion
import com.elsewheremusic.app.data.curatedJourneyStation
import com.elsewheremusic.app.data.normalizeStreamKey
import com.elsewheremusic.app.data.routeKeeperQuestion
import com.elsewheremusic.app.data.stationSpeaksLanguage
import com.elsewheremusic.app.data.toggleKeptList
import com.elsewheremusic.app.data.usesKeeperJourneyFixture
import java.time.Instant
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID
import kotlinx.coroutines.launch
import com.elsewheremusic.app.data.LocalSoundTile
import com.elsewheremusic.app.data.isLocalSoundId
import com.elsewheremusic.app.data.validLocalSounds

enum class ActiveOverlay {
  NONE,
  DESK,
  ATLAS,
  PASSPORT,
  ARTIST,
  GENRE,
  LOCAL_SOUND,
  ABOUT,
  KEEPER_SHEET,
}

enum class KeeperMoodPose {
  IDLE,
  LISTENING,
  THINKING,
  SPEAKING,
  SLEEPING,
  DELIGHT,
  TRAVEL,
}

data class KeeperMurmur(
  val id: Long,
  val text: String,
  val fromNotebook: Boolean = false,
)

data class KeeperPostcard(
  val topic: String,
  val fact: String,
  val kind: String,
)

/** What "he" or "tell me more" refers to: the latest topic asked about on this station. */
fun HallUiState.keeperAbout(stationId: String): KeeperAskAbout? =
  keeperHistory.firstOrNull { it.about != null && it.stationId == stationId }?.about

data class KeeperExchange(
  val question: String,
  val answer: String,
  val fromNotebook: Boolean,
  /** The topic the answer was about, and the station it was asked on. */
  val about: KeeperAskAbout? = null,
  val stationId: String? = null,
)

data class KeeperMoveState(
  val label: String,
  val candidates: List<Station>,
  val currentIndex: Int,
  val previousStation: Station,
  val previousQueue: List<Station>,
)

internal fun dismissStalePromptsOnTune(state: HallUiState): HallUiState =
  state.copy(
    incomingTicket = null,
    incomingRoom = null,
    tourStep = null,
    hasSeenTour = if (state.tourStep != null) true else state.hasSeenTour,
  )

data class StampToast(
  val id: Long,
  val city: String,
  val stationName: String,
)

data class LocalSoundDetailState(
  val sound: LocalSoundTile,
  val stations: List<Station>? = null,
  val others: List<LocalSoundTile> = emptyList(),
  val failed: Boolean = false,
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
  val countryStations: List<Station> = emptyList(),
  val isLoadingCountry: Boolean = false,
  val selectedLanguage: String? = null,
  val isLoadingLanguage: Boolean = false,
  val countryError: String? = null,
  val stampedIds: Set<String> = emptySet(),
  val stampedRecords: List<StampedStationRecord> = emptyList(),
  val keptStations: List<Station> = emptyList(),
  val recentStations: List<Station> = emptyList(),
  val arrivalStation: Station? = null,
  val isDarkAtmosphere: Boolean = true,
  val themePreference: ThemePreference = ThemePreference.NIGHT,
  val activeOverlay: ActiveOverlay = ActiveOverlay.NONE,
  val genres: List<GenreTile> = emptyList(),
  val localSounds: List<LocalSoundTile> = emptyList(),
  val localSoundDetail: LocalSoundDetailState? = null,
  val selectedArtistId: String? = null,
  val artistPage: ArtistPageResponse? = null,
  val isLoadingArtist: Boolean = false,
  val artistError: String? = null,
  val selectedGenreSlug: String? = null,
  val genrePage: GenrePageResponse? = null,
  val isLoadingGenre: Boolean = false,
  val genreError: String? = null,
  val keeperNotice: String? = null,
  /** A station from a friend's ticket link. Nothing plays until the listener lands. */
  val incomingTicket: Station? = null,
  /** A friend's live Listen Together room invite. Nothing plays until the listener joins. */
  val incomingRoom: IncomingRoomInvite? = null,
  /** Active Listen Together room state (hosting or listening as a guest). */
  val listenRoom: ListenRoomUiState = ListenRoomUiState(),
  val keeperPostcard: KeeperPostcard? = null,
  val isLoadingPostcard: Boolean = false,
  val keeperHistory: List<KeeperExchange> = emptyList(),
  val isAskingKeeper: Boolean = false,
  val keeperMove: KeeperMoveState? = null,
  val keeperShareTick: Int = 0,
  val keeperCloseDeskTick: Int = 0,
  /** Song artists Wikipedia has confirmed, by the name the station sent. */
  val keeperArtists: Map<String, String> = emptyMap(),
  val keeperHushed: Boolean = false,
  val keeperMurmur: KeeperMurmur? = null,
  val keeperPokeTick: Int = 0,
  val keeperDelightUntilMs: Long = 0L,
  val tourStep: Int? = null,
  val hasSeenTour: Boolean = true,
  val stampToast: StampToast? = null,
  val selectedState: String? = null,
  val isLoadingState: Boolean = false,
  val failedStationIds: Set<String> = emptySet(),
  val nearbyStations: List<Station> = emptyList(),
  val resumeStation: Station? = null,
  /** What Next and Previous walk; also the swipe player's pages. */
  val playQueue: List<Station> = emptyList(),
  /** Empty unless BuildConfig.KEEPER_JOURNEY is on. The desk draws nothing from the default. */
  val keeperJourney: KeeperJourneyUi = KeeperJourneyUi(),
) {
  val isAnyLoading: Boolean
    get() = isLoading || isSearching || isLoadingArtist || isLoadingGenre || isAskingKeeper || isLoadingCountry || isLoadingLanguage || isLoadingState

  val activeCountryPool: List<Station>
    get() {
      val selected = selectedCountry ?: return emptyList()
      val curated = CuratedStations.forCountry(selected)
      val catalogMatches = catalogStations.filter { it.country.equals(selected, ignoreCase = true) }
      return if (countryStations.isNotEmpty()) {
        rankAndMergeStations(countryStations, curated, catalogMatches, failedIds = failedStationIds)
      } else {
        rankAndMergeStations(catalogMatches, curated, failedIds = failedStationIds)
      }
    }

  val availableCountryLanguages: List<Pair<String, Int>>
    get() = languageChipsFromStations(activeCountryPool)

  val availableCountryStates: List<Pair<String, Int>>
    get() {
      val base = activeCountryPool
      val lang = selectedLanguage
      val scoped = if (lang != null) base.filter { stationSpeaksLanguage(it, lang) } else base
      return regionChipsFromStations(scoped)
    }

  val countryVisibleStations: List<Station>
    get() {
      val base = activeCountryPool
      val afterLang = selectedLanguage?.let { lang -> base.filter { stationSpeaksLanguage(it, lang) } } ?: base
      val afterState = selectedState?.let { region -> afterLang.filter { stationMatchesRegion(it, region) } } ?: afterLang
      return rankAndMergeStations(afterState, failedIds = failedStationIds)
    }

  val visibleStations: List<Station>
    get() {
      val results = searchResults
      if (results != null) return results
      val base = if (selectedCountry != null) countryVisibleStations else catalogStations
      return base.filter { station ->
        selectedHour == null || station.localHourAndClock()?.first == selectedHour
      }
    }

  val resolvedPassportRecords: List<StampedStationRecord>
    get() {
      val recordsById = stampedRecords.associateBy { it.station.uuid }
      val catalogById = (catalogStations + countryStations + (searchResults ?: emptyList()) + listOfNotNull(arrivalStation))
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

  /** Hearts show kept state, never stamped state. */
  val keptIds: Set<String>
    get() = keptStations.mapTo(HashSet()) { it.uuid }
}

private const val MAX_CAST_AUTO_SKIPS = 3
private val ROOM_RECONNECT_DELAYS_MS = longArrayOf(1_500L, 3_000L, 6_000L)

class ElsewhereViewModel(application: Application) : AndroidViewModel(application), KeeperJourneyTransport {
  private val api = ElsewhereApi()
  private val listenRoomClient = ListenRoomClient()
  private var activeRoomHostToken: String? = null
  private var activeRoomSocket: WebSocket? = null
  private var roomPollJob: Job? = null
  private var roomReconnectJob: Job? = null
  private var roomReconnectAttempt = 0
  private var roomSessionGen: Long = 0L
  private var roomClientId = ""
  private var roomRevision: Long? = null
  private var roomForeground = false
  private var roomSuspended = false
  private val hostTuneMutex = Mutex()
  private var hostTuneSequence = 0L
  private var tuningFromRoomHost: Boolean = false
  private val askedArtists = mutableSetOf<String>()
  private val stampStore = StampStore(application)
  private val libraryStore = LibraryStore(application)
  private val keeperMemory = KeeperMemoryStore(application)
  private var lastTrailAnchor: Pair<String, Long>? = null
  private var lastMemoryContext: KeeperMemoryContext = KeeperMemoryContext()
  private var lastStampNoticeAtMs: Long = 0L
  private val playerController = RadioPlayerController(
    context = application,
    api = api,
    scope = viewModelScope,
    onAutoStampReached = { station -> markStamped(station, fromAutoStamp = true) },
    onStationLive = { station -> recordListened(station) },
    resolveStation = { uuid ->
      val state = _uiState.value
      RadioPlayerController.resolveStationById(
        uuid,
        libraryStore.loadQueue(),
        state.recentStations,
        state.keptStations,
        state.catalogStations,
        state.stampedRecords.map { it.station },
        CuratedStations.all,
        ARTIST_CHIPS.map { it.station },
      )
    },
    onExternalStation = ::followStation,
  )

  private val _uiState = MutableStateFlow(
    run {
      val legacyIds = stampStore.loadStampedIds()
      val seenTour = stampStore.loadHasSeenTour()
      val hushed = stampStore.loadKeeperHushed()
      val themePref = stampStore.loadThemePreference()
      HallUiState(
        isLoading = true,
        stampedIds = legacyIds,
        isDarkAtmosphere = themePref.resolve(systemIsDark = true),
        themePreference = themePref,
        keeperHushed = hushed,
        hasSeenTour = seenTour,
      )
    },
  )
  val uiState: StateFlow<HallUiState> = _uiState.asStateFlow()
  // Keep the last scene on screen during a journey load. The transport always
  // reads its own real item, including for a notification hop during connection.
  private val journeyRoom = if (BuildConfig.KEEPER_JOURNEY) MutableStateFlow(playerController.roomState.value) else null
  val roomState: StateFlow<RoomState> = journeyRoom ?: playerController.roomState
  private var castAutoSkipCount = 0

  // Attaching an already-connected receiver can synchronously publish UI state.
  private val castController: CastController = CastController(
    context = application,
    onUiStateChanged = { castUi ->
      playerController.setCastUiState(castUi.status, castUi.deviceName, castUi.notice)
      if (!castUi.notice.isNullOrBlank()) {
        _uiState.update { it.copy(keeperNotice = castUi.notice) }
      }
    },
    onSessionConnected = { receiver, deviceName ->
      playerController.pauseLocalForCast()
      val room = playerController.roomState.value
      val activeStation = room.station
      if (activeStation != null) {
        playerController.tuneForCast(activeStation, room.playbackGeneration)
        receiver.loadStation(activeStation, room.playbackGeneration)
          .onFailure { err ->
            handleCastFailure(activeStation, room.playbackGeneration, err.message)
          }
      } else {
        _uiState.update { it.copy(keeperNotice = "Speaker ready on $deviceName. Pick a station to cast.") }
      }
    },
    onSessionDisconnected = { generation ->
      castAutoSkipCount = 0
      playerController.castDisconnected(generation)
      _uiState.update { it.copy(keeperNotice = "Speaker disconnected. Paused on this device.") }
      playerController.syncRemoteSignal(isPlaying = false, isConfirmed = false)
    },
    onRemotePlayStateChanged = { isPlaying, isConfirmed, generation ->
      if (isConfirmed) castAutoSkipCount = 0
      playerController.syncRemoteSignal(isPlaying, isConfirmed, generation)
    },
    onLoadFailed = { generation, message ->
      handleCastFailure(playerController.roomState.value.station, generation, message)
    },
  )

  private val keeperJourney: KeeperJourneyController? = if (BuildConfig.KEEPER_JOURNEY) {
    KeeperJourneyController(
      libraryStore::loadQueue, ::availableDestination, ::curatedJourneyStation,
      measurement = KeeperMeasurement(
        sink = InMemoryKeeperSink(),
        allowed = { !_uiState.value.keeperHushed },
        casting = { castController.isConnected || playerController.roomState.value.castStatus == CastStatus.CONNECTED },
        nowMs = SystemClock::elapsedRealtime,
        positionMs = playerController::confirmedJourneyPositionMs,
      ),
    )
  } else {
    null
  }
  private val keeperJourneyRemote: KeeperJourneyClient? = if (!BuildConfig.KEEPER_JOURNEY) {
    null
  } else if (usesKeeperJourneyFixture(getApplication<Application>().packageName, enabled = true)) {
    KeeperJourneyFixture
  } else {
    ApiKeeperJourneyClient(api)
  }
  private var connectingFrom: Station? = null
  private var bypassKeeperJourney = false
  private var journeyJob: Job? = null

  override val detour: KeeperDetour
    get() = _uiState.value.keeperJourney.detour

  private var searchJob: Job? = null
  private var postcardJob: Job? = null
  private var toastJob: Job? = null
  private var murmurJob: Job? = null
  private var artistJob: Job? = null
  private var genreJob: Job? = null
  private var localSoundJob: Job? = null
  private var countryJob: Job? = null
  private var languageJob: Job? = null
  private var stateJob: Job? = null
  private var nearbyJob: Job? = null
  private var shortcutJob: Job? = null
  private val countryCache = mutableMapOf<String, List<Station>>()
  private val countryLanguageCache = mutableMapOf<String, List<Station>>()
  private val countryStateCache = mutableMapOf<String, List<Station>>()
  private var postcardCycleIndex: Int = 0
  private var pokeLineIndex: Int = 0
  /** Set while an artist page without a preset station is loading and will start one. */
  private var pendingArtistAutoPlay: String? = null
  /** The station whose queue was made up from its country, so a later fetch may fill it out. */
  private var defaultQueueFor: String? = null

  init {
    PlaybackHopBridge.onHopRequest = { delta -> hopStation(delta) }
    viewModelScope.launch {
      playerController.failedStationIds.collect { failed ->
        keeperJourney?.let { applyJourney(it.revalidate()) }
        val activeStation = roomState.value.station
        _uiState.update { state ->
          state.copy(
            failedStationIds = failed,
            nearbyStations = if (activeStation != null) {
              computeNearbyFor(activeStation, state, failedIds = failed)
            } else {
              state.nearbyStations
            },
          )
        }
      }
    }
    val todayUtc = Instant.now().toString().take(10)
    if (keeperMemory.lastVisitDay() != todayUtc) {
      keeperMemory.saveVisitDay(todayUtc)
      viewModelScope.launch { api.logUsage("visit") }
    }
    viewModelScope.launch {
      val hydrated = withContext(Dispatchers.IO) {
        val records = stampStore.loadStampedRecords()
        val legacyIds = stampStore.loadStampedIds()
        val mergedIds = legacyIds + records.map { it.station.uuid }
        if (mergedIds != legacyIds) {
          stampStore.saveStampedIds(mergedIds)
        }
        val cached = stampStore.loadCachedCatalog()
        val cachedCountries = cached?.countries.orEmpty()
          .filter { it.name.isNotBlank() && it.stationcount > 0 }
          .sortedByDescending { it.stationcount }
        val cachedStations = cached?.stations.orEmpty()
        val cachedGenres = stampStore.loadCachedGenres()
        val recent = libraryStore.loadRecent()
        val kept = libraryStore.loadKept()
        val queue = libraryStore.loadQueue()
        Pair(
          Triple(records, mergedIds, cachedStations),
          Pair(Triple(cachedCountries, cachedGenres, recent), Pair(kept, queue)),
        )
      }
      val (records, mergedIds, cachedStations) = hydrated.first
      val (cachedCountries, cachedGenres, recent) = hydrated.second.first
      val (kept, queue) = hydrated.second.second
      val migrationPool = _uiState.value.catalogStations.ifEmpty { cachedStations }
      _uiState.update { state ->
        val stations = state.catalogStations.ifEmpty { cachedStations }
        val countries = state.countries.ifEmpty { cachedCountries }
        val genres = state.genres.ifEmpty { cachedGenres }
        val arrival = state.arrivalStation ?: pickArrivalStation(stations)
        state.copy(
          isLoading = stations.isEmpty(),
          catalogStations = stations,
          countries = countries,
          genres = genres,
          arrivalStation = arrival,
          stampedIds = state.stampedIds + mergedIds,
          stampedRecords = state.stampedRecords.ifEmpty { records },
          keptStations = state.keptStations.ifEmpty { kept },
          recentStations = state.recentStations.ifEmpty { recent },
          resumeStation = state.resumeStation ?: recent.firstOrNull { it.playableUrl != null },
          playQueue = state.playQueue.ifEmpty { queue },
          tourStep = state.tourStep ?: if (!state.hasSeenTour && stations.isNotEmpty()) 0 else null,
        )
      }
      migrateLegacyStamps(migrationPool)
    }
    refreshCatalog()
    viewModelScope.launch {
      playerController.roomState.map { it.signal }.distinctUntilChanged().collect {
        refreshRoomConnection()
      }
    }
    val journey = keeperJourney
    if (journey != null) {
      PlaybackHopBridge.onQueueReplaced = {
        retireJourney()
        _uiState.update { it.copy(playQueue = libraryStore.loadQueue()) }
      }
      _uiState.update { it.copy(keeperJourney = journey.ui) }
      viewModelScope.launch {
        playerController.roomState.collect { room ->
          val before = journey.ui.detour
          val previous = journeyRoom?.value
          val step = journey.onRoom(
            station = room.station,
            signal = room.signal.toKeeperSignal(),
            seconds = room.continuousSeconds,
            reconnecting = room.isReconnecting,
            quiet = _uiState.value.keeperHushed,
            playbackGeneration = room.playbackGeneration,
          )
          applyJourney(step)
          val after = journey.ui.detour
          journeyRoom?.value = journeyPresentation(room, after, connectingFrom)
          if (after is KeeperDetour.Away || after is KeeperDetour.Idle) connectingFrom = null
          if (before is KeeperDetour.Connecting && (after is KeeperDetour.Away || step.queue != null)) {
            room.station?.let(::showArrival)
          }
          if (before !is KeeperDetour.Failed && after is KeeperDetour.Failed) {
            reportJourneyFailure(after.target)
          } else if (after is KeeperDetour.Idle && room.signal == SignalState.ERROR && !room.isReconnecting &&
            (previous?.signal != SignalState.ERROR || previous.station?.uuid != room.station?.uuid)) {
            room.station?.let { reportJourneyFailure(it, notify = false) }
          }
        }
      }
    }
  }

  fun refreshCatalog() {
    viewModelScope.launch {
      if (_uiState.value.catalogStations.isEmpty()) {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
      }
      val indexResult = api.fetchHomeIndex()
      val fetchedLocalSounds = indexResult.getOrNull()?.localSounds?.validLocalSounds()
      val resolvedCatalog = if (indexResult.isSuccess) {
        val index = indexResult.getOrThrow()
        if (index.genres.isNotEmpty()) {
          stampStore.saveCachedGenres(index.genres)
        }
        Result.success(
          com.elsewheremusic.app.data.CatalogResponse(
            stations = index.stations,
            countries = index.countries,
          ) to index.genres,
        )
      } else {
        api.fetchCatalog(limit = 300).map { it to _uiState.value.genres }
      }

      resolvedCatalog
        .onSuccess { (response, fetchedGenres) ->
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
            val showTourNow = !state.hasSeenTour && state.tourStep == null && hasStations
            state.copy(
              isLoading = false,
              catalogStations = if (response.stations.isNotEmpty()) response.stations else state.catalogStations,
              countries = if (sortedCountries.isNotEmpty()) sortedCountries else state.countries,
              genres = if (fetchedGenres.isNotEmpty()) fetchedGenres else state.genres,
              localSounds = fetchedLocalSounds ?: state.localSounds,
              arrivalStation = state.arrivalStation ?: featured,
              tourStep = if (showTourNow) 0 else state.tourStep,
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

  fun handleDeepLinkUri(uriString: String?): Boolean {
    val roomCode = extractRoomCode(uriString)
    if (roomCode != null) {
      viewModelScope.launch {
        listenRoomClient.fetchRoom(roomCode)
          .onSuccess { snapshot ->
            _uiState.update {
              it.copy(
                incomingRoom = IncomingRoomInvite(
                  code = snapshot.code,
                  station = snapshot.station.toStation(),
                  listeners = snapshot.listeners,
                ),
              )
            }
          }
          .onFailure {
            _uiState.update { it.copy(keeperNotice = "That room has closed.") }
          }
      }
      return true
    }
    val artistId = extractArtistId(uriString)
    val genreSlug = extractGenreSlug(uriString)
    val uuid = extractTicketUuid(uriString)
    if (artistId != null) {
      openArtist(artistId, autoPlay = false)
      return true
    }
    if (genreSlug != null) {
      openGenre(genreSlug)
      return true
    }
    if (uuid == null) return false
    viewModelScope.launch {
      val state = _uiState.value
      val localMatch = (state.catalogStations + state.searchResults.orEmpty() + state.recentStations + CuratedStations.all)
        .firstOrNull { it.uuid.equals(uuid, ignoreCase = true) }
      val target = localMatch ?: api.fetchStationByUuid(uuid).getOrNull()
      if (target != null) {
        _uiState.update { it.copy(incomingTicket = target) }
      } else {
        _uiState.update { it.copy(keeperNotice = "That ticket’s station isn’t on the board right now.") }
      }
    }
    return true
  }

  fun openArtist(artistId: String, autoPlay: Boolean = false) {
    val seed = ARTIST_CHIPS.firstOrNull { it.id == artistId }
    if (autoPlay && seed != null && roomState.value.station?.uuid != seed.station.uuid) {
      tune(seed.station)
    }
    artistJob?.cancel()
    pendingArtistAutoPlay = artistId.takeIf { autoPlay && seed == null }
    _uiState.update {
      it.copy(
        activeOverlay = ActiveOverlay.ARTIST,
        selectedArtistId = artistId,
        artistPage = if (it.artistPage?.route?.id == artistId) it.artistPage else null,
        isLoadingArtist = true,
        artistError = null,
      )
    }
    artistJob = viewModelScope.launch {
      api.fetchArtistPage(artistId)
        .onSuccess { page ->
          // Skipped if the listener picked or stopped something while the page loaded.
          if (pendingArtistAutoPlay == artistId) {
            pendingArtistAutoPlay = null
            page.route.stops.firstOrNull()?.station?.let { st ->
              if (roomState.value.station?.uuid != st.uuid) tune(st, listOf(st) + page.sound)
            }
          }
          _uiState.update { state ->
            if (state.selectedArtistId == artistId) {
              state.copy(artistPage = page, isLoadingArtist = false, artistError = null)
            } else {
              state
            }
          }
        }
        .onFailure { err ->
          _uiState.update { state ->
            if (state.selectedArtistId == artistId) {
              state.copy(
                isLoadingArtist = false,
                artistError = err.localizedMessage ?: "Could not load this artist’s page.",
              )
            } else {
              state
            }
          }
        }
    }
  }

  fun openLocalSound(sound: LocalSoundTile) {
    if (!isLocalSoundId(sound.id)) return
    localSoundJob?.cancel()
    _uiState.update { it.copy(
      activeOverlay = ActiveOverlay.LOCAL_SOUND,
      localSoundDetail = LocalSoundDetailState(sound, others = it.localSounds.filterNot { tile -> tile.id == sound.id }),
    ) }
    localSoundJob = viewModelScope.launch {
      val result = api.fetchLocalSound(sound.id)
      val page = result.getOrNull()
      _uiState.update { state ->
        val detail = state.localSoundDetail
        if (state.activeOverlay != ActiveOverlay.LOCAL_SOUND || detail?.sound?.id != sound.id) return@update state
        state.copy(localSoundDetail = detail.copy(
          stations = page?.stations,
          others = page?.others ?: detail.others,
          failed = result.isFailure,
        ))
      }
    }
  }

  fun openGenre(slug: String) {
    genreJob?.cancel()
    _uiState.update {
      it.copy(
        activeOverlay = ActiveOverlay.GENRE,
        selectedGenreSlug = slug,
        genrePage = if (it.genrePage?.genre?.slug == slug) it.genrePage else null,
        isLoadingGenre = true,
        genreError = null,
      )
    }
    genreJob = viewModelScope.launch {
      api.fetchGenrePage(slug)
        .onSuccess { page ->
          _uiState.update { state ->
            if (state.selectedGenreSlug == slug) {
              state.copy(genrePage = page, isLoadingGenre = false, genreError = null)
            } else {
              state
            }
          }
        }
        .onFailure { err ->
          _uiState.update { state ->
            if (state.selectedGenreSlug == slug) {
              state.copy(
                isLoadingGenre = false,
                genreError = err.localizedMessage ?: "Could not reach that sound’s sky.",
              )
            } else {
              state
            }
          }
        }
    }
  }

  fun startTour() {
    _uiState.update {
      it.copy(
        activeOverlay = ActiveOverlay.NONE,
        tourStep = 0,
      )
    }
  }

  fun nextTourStep() {
    _uiState.update { state ->
      val current = state.tourStep ?: return@update state
      if (current >= 4) {
        stampStore.saveHasSeenTour(true)
        state.copy(tourStep = null, hasSeenTour = true)
      } else {
        state.copy(tourStep = current + 1)
      }
    }
  }

  fun prevTourStep() {
    _uiState.update { state ->
      val current = state.tourStep ?: return@update state
      if (current > 0) state.copy(tourStep = current - 1) else state
    }
  }

  fun dismissTour() {
    stampStore.saveHasSeenTour(true)
    _uiState.update { it.copy(tourStep = null, hasSeenTour = true) }
  }

  fun pokeKeeper() {
    val line = POKE_LINES[pokeLineIndex % POKE_LINES.size]
    pokeLineIndex += 1
    val now = System.currentTimeMillis()
    _uiState.update {
      it.copy(
        keeperPokeTick = it.keeperPokeTick + 1,
        keeperDelightUntilMs = now + 2600L,
        keeperNotice = line,
        keeperMurmur = if (it.keeperHushed) it.keeperMurmur else KeeperMurmur(id = now, text = line, fromNotebook = false),
      )
    }
  }

  fun dismissMurmur() {
    _uiState.update { it.copy(keeperMurmur = null) }
  }

  fun toggleKeeperHush() {
    _uiState.update { state ->
      val nextHushed = !state.keeperHushed
      stampStore.saveKeeperHushed(nextHushed)
      val line = if (nextHushed) {
        "Quiet it is. I’ll only speak when spoken to."
      } else {
        "Back at it. I’ll tell you things as I find them."
      }
      state.copy(
        keeperHushed = nextHushed,
        keeperMurmur = if (nextHushed) null else KeeperMurmur(id = System.currentTimeMillis(), text = line, fromNotebook = false),
        keeperNotice = line,
      )
    }
    keeperJourney?.let { applyJourney(it.setQuiet(_uiState.value.keeperHushed)) }
  }

  fun hopStation(delta: Int) {
    keeperJourney?.ownedHop(delta)?.let {
      applyJourney(it)
      return
    }
    val state = _uiState.value
    val current = playerController.roomState.value.station ?: state.arrivalStation
    var queue = libraryStore.loadQueue()
    if (queue.size < 2) {
      queue = buildPlayQueue(current ?: state.catalogStations.firstOrNull() ?: return, null, queuePool(current))
      saveQueue(queue)
    }
    val next = stepInQueue(queue, current?.uuid, delta, state.failedStationIds) ?: return
    tune(next)
  }

  private fun queuePool(station: Station?): List<Station> {
    val country = station?.country?.trim()?.lowercase().orEmpty()
    return rankAndMergeStations(
      countryCache[country].orEmpty(),
      _uiState.value.catalogStations,
      CuratedStations.all,
      failedIds = _uiState.value.failedStationIds,
    )
  }

  private fun saveQueue(queue: List<Station>) {
    libraryStore.saveQueue(queue)
    _uiState.update { it.copy(playQueue = queue) }
  }

  /** [from] is the list the station was tapped in. Without one, a station already queued keeps the queue. */
  private fun queueFor(station: Station, from: List<Station>?) {
    val saved = libraryStore.loadQueue()
    if (from == null && saved.size > 1 && saved.any { it.uuid == station.uuid }) {
      _uiState.update { it.copy(playQueue = saved) }
      return
    }
    val queue = buildPlayQueue(station, from, queuePool(station))
    val tappedList = from != null && from.size > 1 && from.any { it.uuid == station.uuid }
    defaultQueueFor = station.uuid.takeUnless { tappedList }
    saveQueue(queue)
  }

  fun startSleepTimer(minutes: Int) = playerController.startSleepTimer(minutes)

  fun cancelSleepTimer() = playerController.cancelSleepTimer()

  fun acceptIncomingTicket() {
    val station = _uiState.value.incomingTicket ?: return
    _uiState.update { it.copy(incomingTicket = null, activeOverlay = ActiveOverlay.DESK) }
    tune(station)
  }

  fun dismissIncomingTicket() {
    _uiState.update { it.copy(incomingTicket = null) }
  }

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

  fun handleLauncherShortcut(shortcut: LauncherShortcut) {
    shortcutJob?.cancel()
    shortcutJob = null
    when (shortcut) {
      LauncherShortcut.PASSPORT -> openOverlay(ActiveOverlay.PASSPORT)
      LauncherShortcut.LAST -> {
        val last = libraryStore.loadLast() ?: return
        tune(last)
      }
      LauncherShortcut.SURPRISE -> {
        shortcutJob = viewModelScope.launch {
          _uiState.first { !it.isLoading || it.catalogStations.isNotEmpty() }
          surpriseMe()
        }
      }
    }
  }

  /** "Play ... on Elsewhere", spoken to the phone's assistant. */
  fun playFromVoice(spoken: String) {
    cancelPendingBoarding()
    shortcutJob = viewModelScope.launch {
      val query = voiceQuery(spoken)
      if (query.isEmpty()) {
        val last = libraryStore.loadLast()
        if (last != null) {
          tune(last)
        } else {
          _uiState.first { !it.isLoading || it.catalogStations.isNotEmpty() }
          surpriseMe()
        }
        return@launch
      }
      val state = _uiState.value
      val local = state.keptStations + state.recentStations + CuratedStations.all + state.catalogStations
      val matches = voiceMatches(query, local, state.failedStationIds).ifEmpty {
        api.searchStations(query).getOrNull().orEmpty().filter { it.playableUrl != null }
      }
      val first = matches.firstOrNull()
      if (first == null) {
        // A pop-up, because the Hall does not show Keeper notices.
        Toast.makeText(getApplication(), "No station found for “$query”.", Toast.LENGTH_LONG).show()
        return@launch
      }
      tune(first, from = matches)
    }
  }

  fun onSearchQueryChange(query: String) {
    searchJob?.cancel()
    val trimmed = query.trim()
    if (trimmed.length >= 2) {
      countryJob?.cancel()
      languageJob?.cancel()
      stateJob?.cancel()
      _uiState.update {
        it.copy(
          searchQuery = query,
          keeperNotice = null,
          selectedHour = null,
          selectedCountry = null,
          selectedLanguage = null,
          selectedState = null,
          countryStations = emptyList(),
          isLoadingCountry = false,
          isLoadingLanguage = false,
          isLoadingState = false,
          countryError = null,
        )
      }
    } else {
      _uiState.update { it.copy(searchQuery = query, keeperNotice = null, searchResults = null, isSearching = false) }
      return
    }
    searchJob = viewModelScope.launch {
      delay(350L)
      _uiState.update { it.copy(isSearching = true) }
      val expandedTerms = SearchAliases.expandSearchTerms(trimmed)
      val curatedMatches = CuratedStations.matchingQuery(expandedTerms)
      api.searchStations(query = trimmed)
        .onSuccess { fetched ->
          val failedIds = _uiState.value.failedStationIds
          val merged = rankAndMergeStations(curatedMatches, fetched, failedIds = failedIds)
          val ranked = SearchAliases.fuzzyRankSearchResults(trimmed, merged, failedIds = failedIds)
          _uiState.update {
            it.copy(
              searchResults = ranked,
              isSearching = false,
            )
          }
        }
        .onFailure {
          val failedIds = _uiState.value.failedStationIds
          val fallback = if (curatedMatches.isNotEmpty()) {
            SearchAliases.fuzzyRankSearchResults(trimmed, curatedMatches, failedIds = failedIds)
          } else {
            null
          }
          _uiState.update { state ->
            state.copy(
              searchResults = fallback ?: state.searchResults,
              isSearching = false,
            )
          }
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
    countryJob?.cancel()
    languageJob?.cancel()
    stateJob?.cancel()
    val trimmed = countryName?.trim()?.takeIf { it.isNotBlank() }
    if (trimmed == null) {
      _uiState.update {
        it.copy(
          selectedCountry = null,
          selectedLanguage = null,
          selectedState = null,
          countryStations = emptyList(),
          isLoadingCountry = false,
          isLoadingLanguage = false,
          isLoadingState = false,
          countryError = null,
        )
      }
      return
    }

    val cacheKey = trimmed.lowercase()
    val failedIds = _uiState.value.failedStationIds
    val curatedForCountry = CuratedStations.forCountry(trimmed)
    val cached = countryCache[cacheKey]
    val fallbackStations = _uiState.value.catalogStations.filter {
      it.country.equals(trimmed, ignoreCase = true)
    }
    val initialStations = if (cached != null) {
      rankAndMergeStations(cached, curatedForCountry, failedIds = failedIds)
    } else {
      rankAndMergeStations(fallbackStations, curatedForCountry, failedIds = failedIds)
    }

    _uiState.update { state ->
      state.copy(
        selectedCountry = trimmed,
        selectedLanguage = null,
        selectedState = null,
        countryStations = initialStations,
        isLoadingCountry = cached == null,
        isLoadingLanguage = false,
        isLoadingState = false,
        countryError = null,
        arrivalStation = initialStations.firstOrNull { it.hasCoordinates }
          ?: initialStations.firstOrNull()
          ?: state.arrivalStation,
        keeperNotice = "Departures for $trimmed.",
      )
    }

    if (cached != null) return

    countryJob = viewModelScope.launch {
      api.fetchCountryStations(trimmed)
        .onSuccess { fetched ->
          val merged = rankAndMergeStations(
            fetched,
            curatedForCountry,
            fallbackStations,
            failedIds = _uiState.value.failedStationIds,
          )
          countryCache[cacheKey] = merged
          _uiState.update { state ->
            if (state.selectedCountry.equals(trimmed, ignoreCase = true)) {
              state.copy(
                countryStations = merged,
                isLoadingCountry = false,
                countryError = null,
                arrivalStation = merged.firstOrNull { it.hasCoordinates }
                  ?: merged.firstOrNull()
                  ?: state.arrivalStation,
              )
            } else {
              state
            }
          }
        }
        .onFailure { err ->
          _uiState.update { state ->
            if (state.selectedCountry.equals(trimmed, ignoreCase = true)) {
              state.copy(
                isLoadingCountry = false,
                countryError = if (state.activeCountryPool.isEmpty()) {
                  err.localizedMessage ?: "Could not load live stations for $trimmed."
                } else null,
              )
            } else {
              state
            }
          }
        }
    }
  }

  fun selectCountryLanguage(language: String?) {
    languageJob?.cancel()
    val country = _uiState.value.selectedCountry ?: return
    val normalizedTarget = language?.trim()?.takeIf { it.isNotBlank() }
    val currentlySelected = _uiState.value.selectedLanguage
    val nextLanguage = if (normalizedTarget != null && normalizedTarget.equals(currentlySelected, ignoreCase = true)) {
      null
    } else {
      normalizedTarget
    }

    if (nextLanguage == null) {
      _uiState.update { it.copy(selectedLanguage = null, isLoadingLanguage = false) }
      return
    }

    val cacheKey = country.trim().lowercase()
    val langKey = "$cacheKey|${nextLanguage.lowercase()}"
    val curatedForLang = CuratedStations.forCountryAndLanguage(country, nextLanguage)
    val cached = countryLanguageCache[langKey]
    if (cached != null) {
      val merged = rankAndMergeStations(
        _uiState.value.countryStations,
        cached,
        curatedForLang,
        failedIds = _uiState.value.failedStationIds,
      )
      countryCache[cacheKey] = merged
      _uiState.update {
        it.copy(
          selectedLanguage = nextLanguage,
          countryStations = merged,
          isLoadingLanguage = false,
        )
      }
      return
    }

    val immediateMerged = if (curatedForLang.isNotEmpty()) {
      rankAndMergeStations(
        _uiState.value.countryStations,
        curatedForLang,
        failedIds = _uiState.value.failedStationIds,
      )
    } else {
      _uiState.value.countryStations
    }
    _uiState.update {
      it.copy(
        selectedLanguage = nextLanguage,
        countryStations = immediateMerged,
        isLoadingLanguage = true,
      )
    }
    languageJob = viewModelScope.launch {
      api.fetchCountryLanguageStations(country, nextLanguage)
        .onSuccess { fetched ->
          countryLanguageCache[langKey] = fetched
          val merged = rankAndMergeStations(
            _uiState.value.countryStations,
            fetched,
            curatedForLang,
            failedIds = _uiState.value.failedStationIds,
          )
          countryCache[cacheKey] = merged
          _uiState.update { state ->
            if (state.selectedCountry.equals(country, ignoreCase = true)) {
              state.copy(
                countryStations = merged,
                isLoadingLanguage = false,
              )
            } else {
              state
            }
          }
        }
        .onFailure {
          _uiState.update { it.copy(isLoadingLanguage = false) }
        }
    }
  }

  fun selectCountryState(stateName: String?) {
    stateJob?.cancel()
    val country = _uiState.value.selectedCountry ?: return
    val normalizedTarget = stateName?.trim()?.takeIf { it.isNotBlank() }
    val currentlySelected = _uiState.value.selectedState
    val nextState = if (normalizedTarget != null && normalizedTarget.equals(currentlySelected, ignoreCase = true)) {
      null
    } else {
      normalizedTarget
    }

    if (nextState == null) {
      _uiState.update { it.copy(selectedState = null, isLoadingState = false) }
      return
    }

    val cacheKey = country.trim().lowercase()
    val stateKey = "$cacheKey|${nextState.lowercase()}"
    val curatedForState = CuratedStations.forCountry(country).filter { stationMatchesRegion(it, nextState) }
    val cached = countryStateCache[stateKey]
    if (cached != null) {
      val merged = rankAndMergeStations(
        _uiState.value.countryStations,
        cached,
        curatedForState,
        failedIds = _uiState.value.failedStationIds,
      )
      countryCache[cacheKey] = merged
      _uiState.update {
        it.copy(
          selectedState = nextState,
          countryStations = merged,
          isLoadingState = false,
        )
      }
      return
    }

    val immediateMerged = if (curatedForState.isNotEmpty()) {
      rankAndMergeStations(
        _uiState.value.countryStations,
        curatedForState,
        failedIds = _uiState.value.failedStationIds,
      )
    } else {
      _uiState.value.countryStations
    }
    _uiState.update {
      it.copy(
        selectedState = nextState,
        countryStations = immediateMerged,
        isLoadingState = true,
      )
    }
    stateJob = viewModelScope.launch {
      api.fetchCountryStateStations(country, nextState)
        .onSuccess { fetched ->
          countryStateCache[stateKey] = fetched
          val merged = rankAndMergeStations(
            _uiState.value.countryStations,
            fetched,
            curatedForState,
            failedIds = _uiState.value.failedStationIds,
          )
          countryCache[cacheKey] = merged
          _uiState.update { state ->
            if (state.selectedCountry.equals(country, ignoreCase = true)) {
              state.copy(
                countryStations = merged,
                isLoadingState = false,
              )
            } else {
              state
            }
          }
        }
        .onFailure {
          _uiState.update { it.copy(isLoadingState = false) }
        }
    }
  }

  fun openOverlay(overlay: ActiveOverlay) {
    if (overlay == ActiveOverlay.DESK && roomState.value.station == null) return
    if (overlay == ActiveOverlay.KEEPER_SHEET) {
      viewModelScope.launch { api.logUsage("keeper_open") }
    }
    _uiState.update { it.copy(activeOverlay = overlay) }
  }

  fun closeOverlay() {
    _uiState.update { it.copy(activeOverlay = ActiveOverlay.NONE) }
  }

  /** The heart. Keeps or un-keeps a station; it never adds or removes a passport stamp. */
  fun toggleKept(station: Station) {
    _uiState.update { state ->
      val next = toggleKeptList(state.keptStations, station)
      libraryStore.saveKept(next)
      state.copy(keptStations = next)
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
      if (fromAutoStamp) lastStampNoticeAtMs = System.currentTimeMillis()
      viewModelScope.launch { api.logUsage("stamp") }
      val now = System.currentTimeMillis()
      _uiState.update {
        it.copy(
          keeperPokeTick = it.keeperPokeTick + 1,
          keeperDelightUntilMs = now + 4500L,
          keeperMurmur = if (!it.keeperHushed && fromAutoStamp) {
            KeeperMurmur(
              id = now,
              text = "Stamped. ${station.primaryCity} is in your passport now.",
              fromNotebook = false,
            )
          } else {
            it.keeperMurmur
          },
        )
      }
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
    setThemePreference(if (_uiState.value.isDarkAtmosphere) ThemePreference.DAY else ThemePreference.NIGHT)
  }

  fun setThemePreference(preference: ThemePreference) {
    stampStore.saveThemePreference(preference)
    _uiState.update { it.copy(themePreference = preference, isDarkAtmosphere = preference.resolve(systemIsDark)) }
  }

  private var systemIsDark = true

  fun onSystemThemeChanged(isDark: Boolean) {
    systemIsDark = isDark
    _uiState.update { state ->
      if (state.themePreference == ThemePreference.FOLLOW_PHONE) {
        state.copy(isDarkAtmosphere = isDark)
      } else state
    }
  }

  private fun computeNearbyFor(
    station: Station,
    state: HallUiState = _uiState.value,
    failedIds: Set<String> = state.failedStationIds,
  ): List<Station> {
    val cachedCountry = station.country.trim().lowercase()
      .takeIf { it.isNotEmpty() }
      ?.let { countryCache[it] }
      .orEmpty()
    val pool = rankAndMergeStations(
      cachedCountry,
      state.countryStations,
      state.catalogStations,
      CuratedStations.all,
      failedIds = failedIds,
    )
    return nearbyStations(
      target = station,
      pool = pool,
      limit = 8,
      failedIds = failedIds,
    )
  }

  /** History only holds stations that actually played; a dead stream never replaces the last station. */
  private fun recordListened(station: Station) {
    if (station.playableUrl == null) return
    val updatedRecent = libraryStore.recordBoarding(station)
    _uiState.update { it.copy(recentStations = updatedRecent) }
  }

  fun onAppForeground(active: Boolean) {
    roomForeground = active
    castController.setDiscoveryActive(active)
    refreshRoomConnection()
  }

  private fun refreshRoomConnection() {
    val room = _uiState.value.listenRoom
    val code = room.code ?: return
    if (room.status == ListenRoomStatus.ERROR) return
    if (roomConnectionAllowed()) {
      if (roomSuspended) {
        roomSuspended = false
        _uiState.update { it.copy(listenRoom = it.listenRoom.copy(status = ListenRoomStatus.RECONNECTING)) }
        connectRoomSocket(code, roomSessionGen)
      }
    } else if (!roomSuspended) {
      roomSuspended = true
      pauseRoomConnection()
    }
  }

  private fun roomConnectionAllowed(): Boolean {
    val signal = playerController.roomState.value.signal
    return roomForeground || signal == SignalState.LIVE || signal == SignalState.BUFFERING
  }

  private fun pauseRoomConnection() {
    roomPollJob?.cancel()
    roomPollJob = null
    roomReconnectJob?.cancel()
    roomReconnectJob = null
    roomReconnectAttempt = 0
    val socket = activeRoomSocket
    activeRoomSocket = null
    socket?.close(1000, "inactive")
  }

  fun onKeeperForeground(active: Boolean) {
    keeperJourney?.let { applyJourney(it.setForeground(active)) }
  }

  fun onKeeperVisit(open: Boolean) {
    val journey = keeperJourney ?: return
    applyJourney(if (open) journey.openVisit() else journey.closeVisit())
  }

  fun onKeeperOfferVisibility(visibleFraction: Float) {
    keeperJourney?.onOfferVisibility(visibleFraction)
  }

  fun onKeeperSurfaceBlocked(blocked: Boolean) {
    val journey = keeperJourney ?: return
    applyJourney(journey.setSurfaceBlocked(blocked))
  }

  fun onKeeperInputFocused(focused: Boolean) {
    val journey = keeperJourney ?: return
    applyJourney(journey.setInputFocused(focused))
  }

  fun onKeeperCarSurface(car: Boolean) {
    val journey = keeperJourney ?: return
    applyJourney(journey.setCarSurface(car))
  }

  fun onKeeperDismissOffer() {
    val journey = keeperJourney ?: return
    applyJourney(journey.dismissOffer())
  }

  fun onKeeperOpenTicket() {
    val journey = keeperJourney ?: return
    applyJourney(journey.openTicket())
  }

  fun onKeeperStay() {
    val journey = keeperJourney ?: return
    applyJourney(journey.closeTicket())
  }

  fun onKeeperBack() {
    val journey = keeperJourney ?: return
    applyJourney(journey.closeTicket())
  }

  fun onKeeperChoice(intent: KeeperJourneyIntent) {
    val journey = keeperJourney ?: return
    val origin = roomState.value.station ?: _uiState.value.arrivalStation ?: return
    applyJourney(journey.manual(intent, origin, question = null))
  }

  fun onKeeperClarify(option: String) {
    val journey = keeperJourney ?: return
    applyJourney(journey.clarify(option))
  }

  override fun onSwitch(target: Station) {
    val journey = keeperJourney ?: return
    val ticket = journey.ui.ticket ?: return
    if (ticket.target != target || ticket.origin.uuid != playerController.roomState.value.station?.uuid) return
    applyJourney(journey.confirmSwitch(target))
  }

  override fun onReturn() {
    val journey = keeperJourney ?: return
    applyJourney(journey.confirmReturn { origin ->
      !canPlay(origin) || origin.uuid in playerController.failedStationIds.value
    })
  }

  override fun onRetry() {
    val journey = keeperJourney ?: return
    applyJourney(journey.confirmRetry())
  }

  private fun canPlay(station: Station): Boolean =
    canPlayJourneyStation(station, playerController.roomState.value.castStatus, castController.isConnected)

  private fun availableDestination(station: Station): Boolean {
    val failed = playerController.failedStationIds.value
    if (station.uuid in failed || !canPlay(station)) return false
    val stream = normalizeStreamKey(station.playableUrl)
    return CuratedStations.all.none { it.uuid in failed && normalizeStreamKey(it.playableUrl) == stream }
  }

  private fun reportJourneyFailure(station: Station, notify: Boolean = true) {
    val room = playerController.roomState.value
    val current = room.station
    val message = when {
      (room.castStatus == CastStatus.CONNECTED || room.castStatus == CastStatus.CONNECTING) &&
        !canPlay(station) -> KeeperJourneyCopy.CAST_UNSUPPORTED
      current != null && current.uuid != station.uuid && room.signal == SignalState.LIVE &&
        (detour as? KeeperDetour.Failed)?.returning == true -> KeeperJourneyCopy.originDown(station.name, current.name)
      else -> KeeperJourneyCopy.failed(station.name)
    }
    val nearby = computeNearbyFor(station)
    val other = keeperRecoveryStation(
      station, current, nearby + _uiState.value.playQueue + CuratedStations.all + _uiState.value.catalogStations,
      playerController.failedStationIds.value, ::canPlay,
    )
    val suggestion = other?.let { KeeperJourneyCopy.alternate(it.name, languageLabel(station.language).orEmpty()) }
    val answer = listOfNotNull(message, suggestion).joinToString(" ")
    // The existing Desk renders exchanges even when the Keeper is quiet.
    _uiState.update { state ->
      state.copy(
        keeperNotice = answer,
        keeperHistory = listOf(KeeperExchange(station.name, answer, fromNotebook = true)) + state.keeperHistory.take(5),
        nearbyStations = if (room.signal == SignalState.ERROR) nearby else state.nearbyStations,
      )
    }
    if (notify) Toast.makeText(getApplication<Application>(), message, Toast.LENGTH_LONG).show()
  }

  private fun applyJourney(step: KeeperJourneyStep) {
    step.queue?.let(::saveQueue)
    if (step.changed) publishKeeperJourney()
    launchKeeperJourney(step)
    step.unavailable?.let { reportJourneyFailure(it) }
    val next = step.tune ?: return
    if (!canPlay(next)) {
      keeperJourney?.failAttempt()
      publishKeeperJourney()
      reportJourneyFailure(next)
      return
    }
    defaultQueueFor = null
    nearbyJob?.cancel()
    connectingFrom = roomState.value.station
    cancelPendingBoarding()
    playStation(next, step.playbackGeneration)
  }

  private fun publishKeeperJourney() {
    val next = keeperJourney?.ui ?: return
    if (_uiState.value.keeperJourney == next) return
    _uiState.update { it.copy(keeperJourney = next) }
  }

  private fun launchKeeperJourney(step: KeeperJourneyStep) {
    val request = step.request ?: return
    val remote = keeperJourneyRemote ?: return
    val generation = step.generation
    val passThrough = step.passThroughQuestion
    journeyJob?.cancel()
    journeyJob = viewModelScope.launch {
      val result = try {
        withTimeout(12_000) { remote.request(request) }
      } catch (timeout: TimeoutCancellationException) {
        Result.failure(timeout)
      }
      val journey = keeperJourney ?: return@launch
      val outcome = journey.onResponse(generation, result)
      if (outcome is KeeperResponseOutcome.Rematch) {
        applyJourney(outcome.step)
        return@launch
      }
      publishKeeperJourney()
      if (outcome == KeeperResponseOutcome.PassThrough) {
        val question = passThrough?.trim().orEmpty()
        if (question.isNotEmpty()) {
          bypassKeeperJourney = true
          try {
            askKeeper(question)
          } finally {
            bypassKeeperJourney = false
          }
        }
      }
    }
  }

  /** Journey questions and an explicit return stay off the Ask path. Hour and fact shortcuts do not. */
  private fun dispatchKeeperQuestion(raw: String): Boolean {
    if (!BuildConfig.KEEPER_JOURNEY) return false
    val journey = keeperJourney ?: return false
    val question = raw.trim()
    if (question.isEmpty()) return false
    val detourActive = journey.ui.detour !is KeeperDetour.Idle
    return when (val route = routeKeeperQuestion(question, detourActive)) {
      KeeperTextRoute.Ask -> false
      KeeperTextRoute.LocalReturn -> {
        onReturn()
        true
      }
      is KeeperTextRoute.Journey -> {
        val origin = roomState.value.station ?: _uiState.value.arrivalStation ?: return false
        applyJourney(journey.manual(route.intent, origin, question))
        true
      }
    }
  }

  private fun retireJourney() {
    val journey = keeperJourney ?: return
    defaultQueueFor = null
    connectingFrom = null
    journeyJob?.cancel()
    journey.onUnrelatedTune()
    publishKeeperJourney()
  }

  fun tune(station: Station, from: List<Station>? = null) {
    castAutoSkipCount = 0
    retireJourney()
    cancelPendingBoarding()
    _uiState.update { dismissStalePromptsOnTune(it.copy(keeperMove = null)) }
    queueFor(station, from)
    showArrival(station)
    playStation(station)
  }

  private fun tuneFromKeeper(
    target: Station,
    queue: List<Station>,
    move: KeeperMoveState?,
    exchange: KeeperExchange,
  ) {
    castAutoSkipCount = 0
    retireJourney()
    cancelPendingBoarding()
    queueFor(target, queue)
    showArrival(target)
    _uiState.update {
      dismissStalePromptsOnTune(
        it.copy(
          isAskingKeeper = false,
          keeperMove = move,
          keeperHistory = listOf(exchange),
        ),
      )
    }
    playStation(target)
  }

  private fun cancelPendingBoarding() {
    // A newer choice wins over a Surprise me or an artist page still loading.
    shortcutJob?.cancel()
    shortcutJob = null
    pendingArtistAutoPlay = null
  }

  fun startHostRoom(station: Station? = null) {
    val target = station ?: roomState.value.station ?: _uiState.value.arrivalStation ?: return
    val current = _uiState.value.listenRoom
    val currentToken = activeRoomHostToken
    if (current.role == ListenRoomRole.HOST) {
      if (current.status == ListenRoomStatus.CREATING) return
      if (current.code != null && currentToken != null &&
        current.status in setOf(ListenRoomStatus.CONNECTING, ListenRoomStatus.CONNECTED, ListenRoomStatus.RECONNECTING)
      ) {
        if (current.station?.uuid != target.uuid || current.error != null) {
          syncHostStationToRoom(current.code, currentToken, target)
        }
        return
      }
    }

    tearDownRoomSession()
    val gen = roomSessionGen
    _uiState.update {
      it.copy(
        listenRoom = ListenRoomUiState(
          role = ListenRoomRole.HOST,
          status = ListenRoomStatus.CREATING,
          listeners = 1,
          station = target,
        ),
      )
    }
    viewModelScope.launch {
      listenRoomClient.createRoom(target)
        .onSuccess { created ->
          if (gen != roomSessionGen) return@onSuccess
          activeRoomHostToken = created.hostToken
          roomRevision = created.room.updatedAt
          val roomStation = created.room.station.toStation()
          _uiState.update {
            it.copy(
              listenRoom = ListenRoomUiState(
                code = created.code,
                role = ListenRoomRole.HOST,
                status = ListenRoomStatus.CONNECTING,
                listeners = created.room.listeners.coerceAtLeast(1),
                station = roomStation,
                updatedAt = created.room.updatedAt,
              ),
            )
          }
          viewModelScope.launch { api.logUsage("room_create") }
          connectRoomSocket(created.code, gen)
        }
        .onFailure { err ->
          if (gen != roomSessionGen) return@onFailure
          _uiState.update {
            it.copy(
              listenRoom = ListenRoomUiState(
                role = ListenRoomRole.HOST,
                status = ListenRoomStatus.ERROR,
                station = target,
                error = err.message ?: "Could not open a live line right now.",
              ),
            )
          }
        }
    }
  }

  fun acceptIncomingRoom() {
    val invite = _uiState.value.incomingRoom ?: return
    _uiState.update { it.copy(incomingRoom = null) }
    joinListenRoom(invite.code, initialStation = invite.station)
  }

  fun dismissIncomingRoom() {
    _uiState.update { it.copy(incomingRoom = null) }
  }

  fun joinListenRoom(code: String, initialStation: Station? = null) {
    val cleanCode = normalizeListenRoomCode(code) ?: return
    tearDownRoomSession()
    val gen = roomSessionGen
    _uiState.update {
      it.copy(
        listenRoom = ListenRoomUiState(
          code = cleanCode,
          role = ListenRoomRole.GUEST,
          status = ListenRoomStatus.CONNECTING,
          listeners = 1,
          station = initialStation,
        ),
      )
    }
    if (initialStation != null) {
      tuneFromRoomHost(initialStation)
      connectRoomSocket(cleanCode, gen)
    } else {
      viewModelScope.launch {
        listenRoomClient.fetchRoom(cleanCode)
          .onSuccess { snapshot ->
            if (gen != roomSessionGen) return@onSuccess
            applyRoomSnapshot(snapshot, gen, isGuest = true)
            connectRoomSocket(cleanCode, gen)
          }
          .onFailure { err ->
            if (gen != roomSessionGen) return@onFailure
            _uiState.update {
              it.copy(
                listenRoom = ListenRoomUiState(
                  code = cleanCode,
                  role = ListenRoomRole.GUEST,
                  status = ListenRoomStatus.ERROR,
                  error = err.message ?: "That room has closed.",
                ),
              )
            }
          }
      }
    }
  }

  /** Leaving a room never stops audio playback. */
  fun leaveListenRoom() {
    tearDownRoomSession()
    _uiState.update { it.copy(listenRoom = ListenRoomUiState()) }
  }

  private fun tearDownRoomSession() {
    roomSessionGen += 1L
    roomClientId = UUID.randomUUID().toString()
    roomRevision = null
    roomSuspended = false
    activeRoomHostToken = null
    pauseRoomConnection()
  }

  private fun tuneFromRoomHost(station: Station) {
    tuningFromRoomHost = true
    try {
      tune(station)
    } finally {
      tuningFromRoomHost = false
    }
  }

  private fun syncHostStationToRoom(code: String, hostToken: String, station: Station) {
    val gen = roomSessionGen
    val sequence = ++hostTuneSequence
    viewModelScope.launch {
      // Serialize host writes so a slow request cannot move guests back to an older choice.
      hostTuneMutex.withLock {
        if (gen != roomSessionGen || sequence != hostTuneSequence) return@withLock
        listenRoomClient.tuneRoom(code, hostToken, station)
          .onSuccess { snapshot ->
            if (gen == roomSessionGen && sequence == hostTuneSequence) {
              applyRoomSnapshot(snapshot, gen, isGuest = false)
              _uiState.update { it.copy(listenRoom = it.listenRoom.copy(error = null)) }
            }
          }
          .onFailure { err ->
            if (gen != roomSessionGen) return@onFailure
            if (err is ListenRoomClosedException || err is ListenRoomHostRejectedException) {
              endRoomConnection(err.message.orEmpty())
            } else if (sequence == hostTuneSequence) {
              _uiState.update {
                it.copy(listenRoom = it.listenRoom.copy(error = "Couldn’t send the station change to the room."))
              }
            }
          }
      }
    }
  }

  private fun endRoomConnection(message: String) {
    tearDownRoomSession()
    _uiState.update {
      it.copy(listenRoom = it.listenRoom.copy(status = ListenRoomStatus.ERROR, error = message))
    }
  }

  private fun applyRoomSnapshot(snapshot: ListenRoomSnapshot, gen: Long, isGuest: Boolean) {
    if (gen != roomSessionGen || _uiState.value.listenRoom.code != snapshot.code) return
    val previousRevision = roomRevision
    if (previousRevision != null && snapshot.updatedAt < previousRevision) return
    val stationChanged = previousRevision == null || snapshot.updatedAt > previousRevision
    val nextStation = if (stationChanged) snapshot.station.toStation() else null
    roomRevision = snapshot.updatedAt
    _uiState.update { state ->
      state.copy(
        listenRoom = state.listenRoom.copy(
          listeners = snapshot.listeners.coerceAtLeast(1),
          station = nextStation ?: state.listenRoom.station,
          updatedAt = snapshot.updatedAt,
        ),
      )
    }
    if (isGuest && previousRevision == null) viewModelScope.launch { api.logUsage("room_join") }
    val playing = playerController.roomState.value.station
    if (isGuest && nextStation != null &&
      (playing?.uuid != nextStation.uuid || playing.playableUrl != nextStation.playableUrl)
    ) {
      tuneFromRoomHost(nextStation)
    }
  }

  private fun connectRoomSocket(code: String, gen: Long) {
    if (gen != roomSessionGen || roomSuspended) return
    if (!roomConnectionAllowed()) {
      roomSuspended = true
      return
    }
    val previousSocket = activeRoomSocket
    activeRoomSocket = null
    previousSocket?.cancel()
    activeRoomSocket = listenRoomClient.connectWebSocket(
      code = code,
      clientId = roomClientId,
      onOpen = { socket ->
        viewModelScope.launch {
          if (gen != roomSessionGen || socket !== activeRoomSocket) return@launch
          roomReconnectAttempt = 0
          roomPollJob?.cancel()
          roomPollJob = null
          _uiState.update { state ->
            if (state.listenRoom.code != code) return@update state
            state.copy(
              listenRoom = state.listenRoom.copy(
                status = ListenRoomStatus.CONNECTED,
              ),
            )
          }
        }
      },
      onMessage = { socket, message ->
        viewModelScope.launch {
          if (gen != roomSessionGen || socket !== activeRoomSocket) return@launch
          when (message) {
            is ListenRoomServerMessage.Pong -> Unit
            is ListenRoomServerMessage.State -> {
              if (message.room.code != code) return@launch
              val isGuest = _uiState.value.listenRoom.role == ListenRoomRole.GUEST
              applyRoomSnapshot(message.room, gen, isGuest = isGuest)
            }
            is ListenRoomServerMessage.Error -> {
              _uiState.update { state ->
                if (state.listenRoom.code != code) return@update state
                state.copy(listenRoom = state.listenRoom.copy(error = message.message))
              }
            }
          }
        }
      },
      onDisconnected = { socket, expired ->
        viewModelScope.launch {
          if (gen != roomSessionGen || socket !== activeRoomSocket) return@launch
          activeRoomSocket = null
          if (expired) endRoomConnection("That room has closed.") else scheduleRoomReconnect(code, gen)
        }
      },
    )
  }

  private fun scheduleRoomReconnect(code: String, gen: Long) {
    if (gen != roomSessionGen || roomSuspended) return
    if (roomReconnectJob?.isActive == true) return
    val backoffMs = ROOM_RECONNECT_DELAYS_MS.getOrNull(roomReconnectAttempt)
    if (backoffMs != null) {
      roomReconnectAttempt += 1
      _uiState.update { state ->
        if (state.listenRoom.code != code) return@update state
        state.copy(listenRoom = state.listenRoom.copy(status = ListenRoomStatus.RECONNECTING))
      }
      roomReconnectJob = viewModelScope.launch {
        delay(Random.nextLong(backoffMs * 3 / 4, backoffMs * 5 / 4 + 1))
        roomReconnectJob = null
        connectRoomSocket(code, gen)
      }
    } else {
      startRoomHttpPolling(code, gen)
    }
  }

  private fun startRoomHttpPolling(code: String, gen: Long) {
    roomPollJob?.cancel()
    _uiState.update { state ->
      if (state.listenRoom.code != code) return@update state
      state.copy(listenRoom = state.listenRoom.copy(status = ListenRoomStatus.RECONNECTING))
    }
    roomPollJob = viewModelScope.launch {
      var pollDelay = 8_000L
      while (gen == roomSessionGen && !roomSuspended) {
        val result = listenRoomClient.fetchRoom(code)
        if (gen != roomSessionGen || roomSuspended) return@launch
        val snapshot = result.getOrNull()
        if (snapshot != null) {
          pollDelay = 8_000L
          val isGuest = _uiState.value.listenRoom.role == ListenRoomRole.GUEST
          _uiState.update { state ->
            state.copy(listenRoom = state.listenRoom.copy(status = ListenRoomStatus.CONNECTED))
          }
          applyRoomSnapshot(snapshot, gen, isGuest = isGuest)
        } else if (result.exceptionOrNull() is ListenRoomClosedException) {
          endRoomConnection("That room has closed.")
          return@launch
        } else {
          pollDelay = (pollDelay * 2).coerceAtMost(60_000L)
          _uiState.update { state ->
            state.copy(listenRoom = state.listenRoom.copy(status = ListenRoomStatus.RECONNECTING))
          }
        }
        delay(pollDelay)
      }
    }
  }

  private fun playStation(station: Station, generation: Long = 0) {
    if (!tuningFromRoomHost) {
      val room = _uiState.value.listenRoom
      val hostToken = activeRoomHostToken
      if (room.role == ListenRoomRole.HOST && room.code != null && hostToken != null) {
        syncHostStationToRoom(room.code, hostToken, station)
      }
    }
    if (castController.isConnected) {
      playerController.tuneForCast(station, generation)
      castController.loadStation(station, generation)
        .onFailure { err ->
          handleCastFailure(station, generation, err.message)
        }
    } else {
      playerController.tune(station, generation)
    }
  }

  private fun handleCastFailure(failedStation: Station?, generation: Long, fallbackMessage: String?) {
    playerController.failCastAttempt(generation, fallbackMessage)
    if (generation != 0L) return
    if (!castController.isConnected || failedStation == null) {
      _uiState.update { it.copy(keeperNotice = fallbackMessage ?: "Couldn’t reach the speaker right now.") }
      return
    }
    if (castAutoSkipCount < MAX_CAST_AUTO_SKIPS) {
      val state = _uiState.value
      val pool = libraryStore.loadQueue() + state.nearbyStations + CuratedStations.all + state.catalogStations
      val next = pickCastFallbackStation(
        failed = failedStation,
        candidates = pool,
        failedIds = playerController.failedStationIds.value + failedStation.uuid,
      )
      if (next != null) {
        castAutoSkipCount += 1
        showArrival(next)
        _uiState.update {
          it.copy(keeperNotice = "${failedStation.name} isn’t reaching the speaker — trying ${next.name}.")
        }
        playStation(next, generation = 0)
        return
      }
    }
    castAutoSkipCount = 0
    _uiState.update { it.copy(keeperNotice = "Couldn’t reach a live signal on the speaker right now.") }
  }

  /** An automatic Media3 transition isn't an explicit choice by the listener. */
  private fun followStation(station: Station, automatic: Boolean) {
    pendingArtistAutoPlay = null
    defaultQueueFor = null
    if (automatic && keeperJourney != null && detour !is KeeperDetour.Idle) {
      connectingFrom = null // The service really did substitute a different station.
      applyJourney(keeperJourney.failAttempt())
    } else {
      retireJourney()
      queueFor(station, null)
    }
    showArrival(station)
  }

  private fun showArrival(station: Station) {
    postcardCycleIndex = 0
    nearbyJob?.cancel()
    val nowMs = System.currentTimeMillis()
    val prevTrail = lastTrailAnchor
    if (prevTrail != null && prevTrail.first != station.uuid && nowMs - prevTrail.second >= KEEPER_TRAIL_LINGER_MS) {
      viewModelScope.launch { api.recordTrail(prevTrail.first, station.uuid) }
    }
    lastTrailAnchor = station.uuid to nowMs
    viewModelScope.launch { api.logUsage("land") }

    val place = station.primaryCity.takeIf { it.isNotBlank() && it != "Elsewhere" } ?: station.country
    val memoryCtx = describeKeeperMemory(
      visits = keeperMemory.loadVisits(),
      tracks = keeperMemory.loadTracks(),
      stationId = station.uuid,
      place = place,
      country = station.country,
      language = station.language,
      nowMs = nowMs,
    )
    lastMemoryContext = memoryCtx
    keeperMemory.recordVisit(
      stationId = station.uuid,
      stationName = station.name,
      place = place,
      country = station.country,
      language = station.language.orEmpty(),
      nowMs = nowMs,
    )
    val arrivalLine = memoryArrivalLine(
      placeLabel = place.ifBlank { station.name },
      country = station.country,
      language = station.language,
      listenerHour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY),
      memory = memoryCtx,
    )

    val initialNearby = computeNearbyFor(station)
    _uiState.update {
      it.copy(
        arrivalStation = station,
        resumeStation = null,
        nearbyStations = initialNearby,
        keeperNotice = arrivalLine,
        keeperPostcard = null,
        keeperHistory = emptyList(),
        keeperMurmur = null,
      )
    }
    loadKeeperPostcard(station, cycleOffset = 0)
    startMurmurLoop(station, arrivalLine)

    // Promote stations real listeners actually stayed on next (non-blocking).
    viewModelScope.launch {
      val trailIds = api.fetchTrail(station.uuid)
      if (trailIds.isNotEmpty() && roomState.value.station?.uuid == station.uuid) {
        _uiState.update { state ->
          if (roomState.value.station?.uuid != station.uuid) return@update state
          val pool = state.nearbyStations + state.catalogStations + state.countryStations + CuratedStations.all
          state.copy(nearbyStations = boostStationsByTrail(station.uuid, state.nearbyStations, pool, trailIds))
        }
      }
    }

    val stationCountry = station.country.trim()
    val countryKey = stationCountry.lowercase()
    if (stationCountry.isNotBlank() && countryCache[countryKey] == null) {
      nearbyJob = viewModelScope.launch {
        api.fetchCountryStations(stationCountry)
          .onSuccess { fetched ->
            val merged = rankAndMergeStations(
              fetched,
              CuratedStations.forCountry(stationCountry),
              failedIds = _uiState.value.failedStationIds,
            )
            countryCache[countryKey] = merged
            if (defaultQueueFor == station.uuid && roomState.value.station?.uuid == station.uuid) {
              saveQueue(buildPlayQueue(station, null, queuePool(station)))
            }
            if (roomState.value.station?.uuid == station.uuid) {
              _uiState.update { state ->
                if (roomState.value.station?.uuid == station.uuid) {
                  state.copy(nearbyStations = computeNearbyFor(station, state))
                } else {
                  state
                }
              }
            }
          }
      }
    }
  }

  fun retryCurrentStation() {
    if (keeperJourney != null && detour is KeeperDetour.Failed) return onRetry()
    val station = roomState.value.station ?: return
    playerController.clearStationFailure(station.uuid)
    tune(station)
  }

  fun tryNextNearbyLiveStation() {
    val state = _uiState.value
    val next = state.nearbyStations.firstOrNull { candidate ->
      candidate.uuid !in state.failedStationIds && candidate.playableUrl != null
    }
    if (next != null) {
      tune(next)
      _uiState.update { it.copy(keeperNotice = "Trying nearby: ${next.name}.") }
    } else {
      hopStation(+1)
    }
  }

  fun openCastPicker(activity: FragmentActivity) {
    castController.openDevicePicker(activity)
  }

  private fun startMurmurLoop(station: Station, arrivalLine: String? = null) {
    murmurJob?.cancel()
    murmurJob = viewModelScope.launch {
      delay(7_000L)
      if (roomState.value.station?.uuid != station.uuid) return@launch
      if (!_uiState.value.keeperHushed && _uiState.value.activeOverlay != ActiveOverlay.KEEPER_SHEET) {
        val solar = station.solarSky()
        val firstLine = when {
          arrivalLine != null && arrivalLine != "Landed in ${station.primaryCity}. Papers in order." -> arrivalLine
          solar != null -> "It’s ${solar.clock} in ${station.primaryCity} (${solar.bucket.word})."
          else -> arrivalLine ?: "Landed in ${station.primaryCity}. Stay a minute and I’ll stamp it."
        }
        _uiState.update {
          it.copy(keeperMurmur = KeeperMurmur(id = System.currentTimeMillis(), text = firstLine, fromNotebook = false))
        }
      }

      val factTopics = buildList {
        station.primaryCity.takeIf { it.length >= 2 && it != "Elsewhere" }?.let { add("place" to it) }
        station.country.takeIf { it.length >= 2 && !it.equals(station.primaryCity, ignoreCase = true) }?.let { add("country" to it) }
        station.resolvedTags.firstOrNull { it.length >= 2 }?.let { add("genre" to it) }
      }
      var step = 0
      while (step < 3 && roomState.value.station?.uuid == station.uuid) {
        delay(34_000L)
        if (roomState.value.station?.uuid != station.uuid) break
        if (_uiState.value.keeperHushed || _uiState.value.activeOverlay == ActiveOverlay.KEEPER_SHEET) {
          step += 1
          continue
        }
        if (System.currentTimeMillis() - lastStampNoticeAtMs < 9_000L) {
          continue
        }
        val topic = factTopics.getOrNull(step % factTopics.size.coerceAtLeast(1))
        val fact = topic?.let { (k, n) -> api.fetchKeeperFact(k, n).getOrNull()?.fact?.trim()?.takeIf { it.isNotBlank() } }
        val line = fact ?: station.language?.takeIf { it.isNotBlank() }?.let {
          "You’re hearing ${it.replaceFirstChar { c -> c.uppercase() }} from ${station.primaryCity}."
        }
        if (!line.isNullOrBlank()) {
          _uiState.update {
            it.copy(
              keeperMurmur = KeeperMurmur(
                id = System.currentTimeMillis(),
                text = line,
                fromNotebook = fact != null,
              ),
            )
          }
        }
        step += 1
      }
    }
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
    if (!bypassKeeperJourney && dispatchKeeperQuestion(rawQuestion)) return
    val question = rawQuestion.replace(Regex("\\s+"), " ").trim()
    val station = roomState.value.station ?: _uiState.value.arrivalStation
    if (question.isBlank() || _uiState.value.isAskingKeeper) return
    if (station == null) {
      _uiState.update {
        it.copy(
          keeperHistory = listOf(
            KeeperExchange(
              question = question,
              answer = "Land in a city first — pick any departure and I’ll answer from the desk.",
              fromNotebook = false,
            ),
          ) + it.keeperHistory.take(5),
        )
      }
      return
    }

    val currentUi = _uiState.value
    val localPlan = planKeeperCommand(
      question = question,
      context = KeeperFindContext(
        language = station.language,
        tags = station.resolvedTags,
        city = station.primaryCity,
        country = station.country,
      ),
      knownCountries = currentUi.countries.map { it.name },
      hasActiveMove = currentUi.keeperMove != null,
    )
    if (localPlan != null) {
      executeKeeperLocalPlan(question, localPlan, station)
      return
    }

    val room = roomState.value
    viewModelScope.launch { api.logUsage("keeper_ask") }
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
      val about = _uiState.value.keeperAbout(station.uuid)
      val response = api.askKeeper(
        KeeperAskRequest(
          question = question,
          facts = facts,
          about = about,
          can = listOf("act"),
        ),
      ).getOrNull()

      val find = response?.find?.takeIf { it.query.isNotBlank() }
      if (find != null) {
        executeKeeperFind(
          question = question,
          find = KeeperStationQuery(
            query = find.query,
            label = find.label.ifBlank { find.query },
            country = find.country,
          ),
          originStation = station,
        )
        return@launch
      }

      val act = response?.act?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
      if (act != null && executeKeeperAct(question, act, station)) {
        _uiState.update { it.copy(isAskingKeeper = false) }
        return@launch
      }

      val action = response?.action
      if (action?.kind == "hour_hop") {
        val bucket = parseKeeperHourBucket(action.hour)
        if (bucket != null) {
          hopToHourFromKeeper(question, bucket, station)
          return@launch
        }
      }

      val answer = response?.answer?.trim()?.takeIf { it.isNotBlank() }
        ?: "The desk is quiet right now; the radio’s still on."
      val fromNotebook = response?.basis == "knowledge"
      val talkedAbout = response?.topic?.takeIf { it.isNotBlank() }
        ?.let { KeeperAskAbout(it, keeperTopicKind(response.intent)) }
      _uiState.update { state ->
        state.copy(
          isAskingKeeper = false,
          keeperHistory = listOf(
            KeeperExchange(question, answer, fromNotebook, about = talkedAbout, stationId = station.uuid),
          ) + state.keeperHistory.take(5),
        )
      }
    }
  }

  private fun appendKeeperExchange(exchange: KeeperExchange) {
    _uiState.update { state ->
      state.copy(
        isAskingKeeper = false,
        keeperHistory = listOf(exchange) + state.keeperHistory.take(5),
      )
    }
  }

  private fun parseKeeperHourBucket(raw: String?): HourBucket? = when (raw?.trim()?.lowercase()) {
    "dawn" -> HourBucket.DAWN
    "midday" -> HourBucket.MIDDAY
    "dusk" -> HourBucket.DUSK
    "night" -> HourBucket.NIGHT
    else -> null
  }

  private fun hopToHourFromKeeper(question: String, bucket: HourBucket, station: Station) {
    _uiState.update { state ->
      val nextArrival = state.catalogStations.firstOrNull { it.localHourAndClock()?.first == bucket }
        ?: state.arrivalStation
      state.copy(
        isAskingKeeper = false,
        selectedHour = bucket,
        arrivalStation = nextArrival,
        activeOverlay = ActiveOverlay.NONE,
        keeperCloseDeskTick = state.keeperCloseDeskTick + 1,
        keeperNotice = "Off we go: somewhere it’s ${bucket.word}.",
        keeperHistory = listOf(
          KeeperExchange(
            question = question,
            answer = "Off we go: somewhere it’s ${bucket.word.lowercase()}. Opening that board.",
            fromNotebook = false,
            stationId = station.uuid,
          ),
        ) + state.keeperHistory.take(5),
      )
    }
  }

  private fun pauseFromKeeper() {
    if (castController.isConnected) {
      castController.pause()
    } else {
      playerController.pause()
    }
  }

  private fun resumeFromKeeper() {
    if (castController.isConnected) {
      castController.resume(playerController.roomState.value.station)
    } else {
      playerController.resume()
    }
  }

  private fun executeKeeperLocalPlan(question: String, plan: KeeperLocalPlan, station: Station) {
    when (plan) {
      is KeeperLocalPlan.Find -> viewModelScope.launch {
        executeKeeperFind(question, plan.find, station)
      }
      KeeperLocalPlan.TryAnother -> tryAnotherKeeperStation(question)
      KeeperLocalPlan.GoBack -> returnFromKeeperMove(question)
      KeeperLocalPlan.Pause -> {
        pauseFromKeeper()
        appendKeeperExchange(KeeperExchange(question, "Quiet now. Say play whenever you’re ready.", false, stationId = station.uuid))
      }
      KeeperLocalPlan.Resume -> {
        resumeFromKeeper()
        appendKeeperExchange(KeeperExchange(question, "Back on the air.", false, stationId = station.uuid))
      }
      KeeperLocalPlan.Next -> {
        hopStation(1)
        appendKeeperExchange(KeeperExchange(question, "Moving to the next station.", false, stationId = station.uuid))
      }
      KeeperLocalPlan.Share -> {
        _uiState.update { it.copy(keeperShareTick = it.keeperShareTick + 1) }
        appendKeeperExchange(KeeperExchange(question, "Opening the ticket sheet to share ${station.name}.", false, stationId = station.uuid))
      }
      is KeeperLocalPlan.Go -> {
        val targetOverlay = when (plan.page) {
          KeeperPage.PASSPORT -> ActiveOverlay.PASSPORT
          KeeperPage.ATLAS -> ActiveOverlay.ATLAS
          KeeperPage.DESK -> ActiveOverlay.DESK
          KeeperPage.HOME -> ActiveOverlay.NONE
        }
        val label = when (plan.page) {
          KeeperPage.PASSPORT -> "Passport"
          KeeperPage.ATLAS -> "Atlas"
          KeeperPage.DESK -> "Desk"
          KeeperPage.HOME -> "Hall"
        }
        _uiState.update { state ->
          state.copy(
            activeOverlay = targetOverlay,
            keeperCloseDeskTick = if (plan.page != KeeperPage.DESK) state.keeperCloseDeskTick + 1 else state.keeperCloseDeskTick,
            keeperHistory = listOf(
              KeeperExchange(question, "Opening your $label.", false, stationId = station.uuid),
            ) + state.keeperHistory.take(5),
          )
        }
      }
      is KeeperLocalPlan.HourHop -> hopToHourFromKeeper(question, plan.hour, station)
    }
  }

  private fun executeKeeperAct(question: String, act: String, station: Station): Boolean {
    return when (act) {
      "pause" -> {
        pauseFromKeeper()
        appendKeeperExchange(KeeperExchange(question, "Quiet now. Say play whenever you’re ready.", false, stationId = station.uuid))
        true
      }
      "resume" -> {
        resumeFromKeeper()
        appendKeeperExchange(KeeperExchange(question, "Back on the air.", false, stationId = station.uuid))
        true
      }
      "next" -> {
        hopStation(1)
        appendKeeperExchange(KeeperExchange(question, "Moving to the next station.", false, stationId = station.uuid))
        true
      }
      "share" -> {
        _uiState.update { it.copy(keeperShareTick = it.keeperShareTick + 1) }
        appendKeeperExchange(KeeperExchange(question, "Opening the ticket sheet to share ${station.name}.", false, stationId = station.uuid))
        true
      }
      "passport", "atlas", "desk", "home" -> {
        val page = when (act) {
          "passport" -> KeeperPage.PASSPORT
          "atlas" -> KeeperPage.ATLAS
          "desk" -> KeeperPage.DESK
          else -> KeeperPage.HOME
        }
        executeKeeperLocalPlan(question, KeeperLocalPlan.Go(page), station)
        true
      }
      else -> false
    }
  }

  private suspend fun executeKeeperFind(
    question: String,
    find: KeeperStationQuery,
    originStation: Station,
  ) {
    _uiState.update { it.copy(isAskingKeeper = true) }
    val state = _uiState.value
    val country = find.country?.trim()?.takeIf { it.isNotBlank() }
    val rawCandidates = if (country != null) {
      val curated = CuratedStations.forCountry(country)
      val local = state.catalogStations.filter { it.country.equals(country, ignoreCase = true) }
      val fetched = api.fetchCountryStations(country, limit = 120).getOrNull().orEmpty()
      val merged = rankAndMergeStations(curated, local, fetched, failedIds = state.failedStationIds)
      if (merged.isEmpty()) {
        val fallback = api.searchStations(find.query, limit = 120).getOrNull().orEmpty()
        rankAndMergeStations(merged, fallback, failedIds = state.failedStationIds)
      } else {
        merged
      }
    } else {
      val expandedTerms = SearchAliases.expandSearchTerms(find.query)
      val curated = CuratedStations.matchingQuery(expandedTerms)
      val local = SearchAliases.fuzzyRankSearchResults(find.query, state.catalogStations, failedIds = state.failedStationIds)
      val fetched = api.searchStations(find.query, limit = 120).getOrNull().orEmpty()
      rankAndMergeStations(curated, local, fetched, failedIds = state.failedStationIds)
    }

    val ranked = rankKeeperMoveCandidates(
      candidates = rawCandidates,
      find = find,
      currentStation = originStation,
      failedIds = state.failedStationIds,
    )
    val picked = ranked.firstOrNull()
    if (picked == null) {
      appendKeeperExchange(
        KeeperExchange(
          question = question,
          answer = "I couldn’t find a live station for ${find.label} right now. Still on ${originStation.name}.",
          fromNotebook = false,
          stationId = originStation.uuid,
        ),
      )
      return
    }

    val previousStation = state.keeperMove?.previousStation ?: originStation
    val previousQueue = state.keeperMove?.previousQueue ?: state.playQueue
    val move = KeeperMoveState(
      label = find.label,
      candidates = ranked,
      currentIndex = 0,
      previousStation = previousStation,
      previousQueue = previousQueue,
    )
    val placeLabel = picked.primaryCity.takeIf { it.isNotBlank() && it != "Elsewhere" } ?: find.label
    tuneFromKeeper(
      target = picked,
      queue = ranked,
      move = move,
      exchange = KeeperExchange(
        question = question,
        answer = "Landed in $placeLabel — now tuning ${picked.name}.",
        fromNotebook = false,
        stationId = picked.uuid,
      ),
    )
  }

  fun tryAnotherKeeperStation() = tryAnotherKeeperStation("Try another")

  private fun tryAnotherKeeperStation(question: String) {
    val state = _uiState.value
    val move = state.keeperMove ?: return
    val current = roomState.value.station ?: state.arrivalStation ?: move.previousStation
    if (move.candidates.size <= 1) {
      appendKeeperExchange(
        KeeperExchange(
          question = question,
          answer = "That’s the only live match I have for ${move.label} right now.",
          fromNotebook = false,
          stationId = current.uuid,
        ),
      )
      return
    }
    var nextIndex = (move.currentIndex + 1) % move.candidates.size
    var attempts = 0
    while (attempts < move.candidates.size) {
      val candidate = move.candidates[nextIndex]
      if (candidate.uuid != current.uuid && candidate.uuid !in state.failedStationIds && candidate.playableUrl != null) {
        val placeLabel = candidate.primaryCity.takeIf { it.isNotBlank() && it != "Elsewhere" } ?: move.label
        val nextMove = move.copy(currentIndex = nextIndex)
        tuneFromKeeper(
          target = candidate,
          queue = move.candidates,
          move = nextMove,
          exchange = KeeperExchange(
            question = question,
            answer = "Trying ${candidate.name} in $placeLabel.",
            fromNotebook = false,
            stationId = candidate.uuid,
          ),
        )
        return
      }
      nextIndex = (nextIndex + 1) % move.candidates.size
      attempts++
    }
    appendKeeperExchange(
      KeeperExchange(
        question = question,
        answer = "No other live matches for ${move.label} are answering just now.",
        fromNotebook = false,
        stationId = current.uuid,
      ),
    )
  }

  fun returnFromKeeperMove() = returnFromKeeperMove("Back to previous")

  private fun returnFromKeeperMove(question: String) {
    val move = _uiState.value.keeperMove ?: return
    tuneFromKeeper(
      target = move.previousStation,
      queue = move.previousQueue.ifEmpty { listOf(move.previousStation) },
      move = null,
      exchange = KeeperExchange(
        question = question,
        answer = "Back to ${move.previousStation.name}.",
        fromNotebook = false,
        stationId = move.previousStation.uuid,
      ),
    )
  }

  /** Checks a song's artist once, so the Keeper only offers to talk about someone real. */
  fun confirmKeeperArtist(name: String) {
    if (name.isBlank() || name in _uiState.value.keeperArtists || !askedArtists.add(name)) return
    viewModelScope.launch {
      val found = api.findKeeperSubject(name).getOrNull()?.subject?.title?.takeIf { it.isNotBlank() }
      if (found != null) _uiState.update { it.copy(keeperArtists = it.keeperArtists + (name to found)) }
    }
  }

  fun togglePlayPause() {
    val failed = detour as? KeeperDetour.Failed
    if (keeperJourney != null && failed != null && playerController.roomState.value.signal == SignalState.ERROR) {
      // The Desk shows the station the listener left, so Play goes back to it.
      return if (failed.returning) onRetry() else onReturn()
    }
    pendingArtistAutoPlay = null
    shortcutJob?.cancel()
    shortcutJob = null
    if (castController.isConnected) {
      castController.togglePlayPause(playerController.roomState.value.station)
    } else {
      playerController.togglePlayPause()
    }
  }

  fun stopPlayback() {
    retireJourney()
    pendingArtistAutoPlay = null
    postcardJob?.cancel()
    toastJob?.cancel()
    murmurJob?.cancel()
    nearbyJob?.cancel()
    if (castController.isConnected) {
      castController.stopRemote()
    }
    playerController.stop()
    _uiState.update {
      it.copy(
        activeOverlay = if (it.activeOverlay == ActiveOverlay.DESK) ActiveOverlay.NONE else it.activeOverlay,
        nearbyStations = emptyList(),
        keeperNotice = null,
        keeperPostcard = null,
        keeperHistory = emptyList(),
        keeperMurmur = null,
        stampToast = null,
      )
    }
  }

  private fun pickArrivalStation(stations: List<Station>): Station? =
    stations.firstOrNull { it.hasCoordinates && !it.city.isNullOrBlank() && it.playableUrl != null }
      ?: stations.firstOrNull { it.hasCoordinates && it.playableUrl != null }
      ?: stations.firstOrNull { it.playableUrl != null }

  override fun onCleared() {
    tearDownRoomSession()
    listenRoomClient.shutdown()
    PlaybackHopBridge.onHopRequest = null
    if (BuildConfig.KEEPER_JOURNEY) PlaybackHopBridge.onQueueReplaced = null
    castController.release()
    playerController.release()
    super.onCleared()
  }

  companion object {
    private val POKE_LINES = listOf(
      "Careful. That’s my antenna.",
      "Still here. Still listening.",
      "I don’t do tricks. I do stamps.",
      "If you’re restless, I know a station somewhere it’s morning.",
      "Shh. I think this is the good part.",
    )
  }
}

/** Display the last heard station through an unsuccessful load, never its replacement's metadata. */
internal fun journeyPresentation(room: RoomState, detour: KeeperDetour, held: Station?): RoomState {
  if (held == null || (detour !is KeeperDetour.Connecting && detour !is KeeperDetour.Failed)) return room
  return room.copy(
    station = held, nowPlayingTitle = null, nowPlayingArtist = null, nowPlayingTrackTitle = null,
    signal = when {
      detour is KeeperDetour.Failed && !detour.returning -> SignalState.PAUSED
      room.signal == SignalState.LIVE -> SignalState.BUFFERING
      else -> room.signal
    },
    errorMessage = if (detour is KeeperDetour.Failed && !detour.returning) null else room.errorMessage,
    listenSeconds = 0,
  )
}

internal fun SignalState.toKeeperSignal(): KeeperSignal = when (this) {
  SignalState.IDLE -> KeeperSignal.IDLE
  SignalState.BUFFERING -> KeeperSignal.BUFFERING
  SignalState.LIVE -> KeeperSignal.LIVE
  SignalState.PAUSED -> KeeperSignal.PAUSED
  SignalState.ERROR -> KeeperSignal.ERROR
}
