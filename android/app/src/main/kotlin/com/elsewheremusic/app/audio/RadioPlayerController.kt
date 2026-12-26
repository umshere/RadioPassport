package com.elsewheremusic.app.audio

import android.content.ComponentName
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.elsewheremusic.app.BuildConfig
import com.elsewheremusic.app.data.ElsewhereApi
import com.elsewheremusic.app.data.Station
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos

/** Smooth cosine-eased volume ramp in [0f, 1f] for swift station switch-overs. */
internal fun audioSwitchVolumeCurve(step: Int, totalSteps: Int, fadeIn: Boolean): Float {
  if (totalSteps <= 0) return if (fadeIn) 1f else 0f
  val t = (step.toFloat() / totalSteps.toFloat()).coerceIn(0f, 1f)
  val eased = 0.5f - 0.5f * cos(t * PI).toFloat()
  return if (fadeIn) eased else 1f - eased
}

private const val KEEPER_ATTEMPT = "com.elsewheremusic.app.keeperAttempt"

internal val MediaItem.keeperGeneration: Long
  get() = requestMetadata.extras?.getLong(KEEPER_ATTEMPT) ?: 0L

enum class SignalState {
  IDLE,
  BUFFERING,
  LIVE,
  PAUSED,
  ERROR,
}

data class RoomState(
  val station: Station? = null,
  val signal: SignalState = SignalState.IDLE,
  val nowPlayingTitle: String? = null,
  val nowPlayingArtist: String? = null,
  val nowPlayingTrackTitle: String? = null,
  val errorMessage: String? = null,
  /** Existing stamp credit. Ordinary stations retain this across pauses. */
  val listenSeconds: Int = 0,
  val sleepMinutesSelected: Int? = null,
  val sleepEndsAtMs: Long? = null,
  val sleepMinutesLeft: Int? = null,
  val isReconnecting: Boolean = false,
  val retryAttempt: Int = 0,
  val castStatus: CastStatus = CastStatus.OFF,
  val castDeviceName: String? = null,
  val playbackGeneration: Long = 0,
  val continuousSeconds: Int = 0,
) {
  val stampProgress: Float
    get() = (listenSeconds / 60f).coerceIn(0f, 1f)
}

/** Only trip-owned items use the stricter clock for stamp credit. */
internal fun RoomState.liveTick(continuous: Int) = copy(
  listenSeconds = if (playbackGeneration != 0L) continuous else listenSeconds + 1,
  continuousSeconds = continuous,
)

class RadioPlayerController(
  context: Context,
  private val api: ElsewhereApi,
  private val scope: CoroutineScope,
  private val onAutoStampReached: (Station) -> Unit = {},
  /** Called once per tune, when the stream actually goes live. The one place listening history is recorded. */
  private val onStationLive: (Station) -> Unit = {},
  /** Finds a station by uuid, so a new controller can adopt what the playback service is already playing. */
  private val resolveStation: (String) -> Station? = { null },
  /** The player moved to a station this controller did not tune: a car, or a session already playing. */
  private val onExternalStation: (Station, Boolean) -> Unit = { _, _ -> },
  private val healthTracker: StreamHealthTracker = StreamHealthTracker(),
) {
  private val appContext = context.applicationContext
  private val mainExecutor = ContextCompat.getMainExecutor(appContext)
  private val _roomState = MutableStateFlow(RoomState())
  val roomState: StateFlow<RoomState> = _roomState.asStateFlow()
  val failedStationIds: StateFlow<Set<String>> = healthTracker.failedIds

  private var nowPlayingPollJob: Job? = null
  private var stampTickerJob: Job? = null
  private var reconnectJob: Job? = null
  private var sleepWatchJob: Job? = null
  private var audioTransitionJob: Job? = null
  private var awaitingFadeInForStationId: String? = null
  private var autoStampedStationId: String? = null
  private var recordedLiveForCurrentTune = false
  private val journeyClock = JourneyListenClock()

  private var controller: MediaController? = null
  private var pendingStation: Station? = null
  private val controllerFuture: ListenableFuture<MediaController>

  private val connectivityManager: ConnectivityManager? =
    appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
  private var networkCallbackRegistered = false

  private val networkCallback = object : ConnectivityManager.NetworkCallback() {
    override fun onAvailable(network: Network) {
      mainExecutor.execute {
        val current = _roomState.value
        val activeStation = current.station
        val activeController = controller
        if (BuildConfig.KEEPER_JOURNEY && (current.castStatus == CastStatus.CONNECTED || current.playbackGeneration != 0L)) {
          return@execute // An exhausted journey attempt needs an explicit retry.
        }
        if (activeStation != null && current.signal == SignalState.ERROR && activeController?.playWhenReady == true) {
          reconnectJob?.cancel()
          _roomState.update {
            it.copy(
              signal = SignalState.BUFFERING,
              isReconnecting = true,
              retryAttempt = 0,
              errorMessage = "Reconnecting…",
            )
          }
          playOnController(activeController, activeStation)
        }
      }
    }
  }

  private val listener = object : Player.Listener {
    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
      val connected = controller ?: return
      val item = mediaItem ?: return
      val current = _roomState.value
      if (pendingStation != null || current.castStatus == CastStatus.CONNECTED) return
      if (BuildConfig.KEEPER_JOURNEY && item.keeperGeneration != 0L) return
      // Our own tunes set the room first, so only a change from elsewhere differs here.
      if (item.mediaId.isBlank() || (item.mediaId == current.station?.uuid && current.playbackGeneration == 0L)) return
      if (connected.currentMediaItem?.mediaId != item.mediaId) return
      if (BuildConfig.KEEPER_JOURNEY && connected.currentMediaItem?.keeperGeneration != item.keeperGeneration) return
      follow(connected, item, automatic = reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO)
    }

    override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
      if (!BuildConfig.KEEPER_JOURNEY || _roomState.value.castStatus == CastStatus.CONNECTED) return
      journeyClock.reset()
      updateSignalFromPlayer()
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
      updateSignalFromPlayer()
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
      updateSignalFromPlayer()
    }

    override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
      val activeStationName = _roomState.value.station?.name
      val title = mediaMetadata.title?.toString()?.trim()?.takeIf { it.isNotBlank() }
      val artist = mediaMetadata.artist?.toString()?.trim()?.takeIf { it.isNotBlank() }
      // Our own station label is not a song title.
      if (title != null && (title == mediaMetadata.station?.toString() ||
          title == activeStationName && artist == _roomState.value.station?.placeLabel)) {
        return
      }
      val formatted = when {
        artist != null && title != null -> "$artist — $title"
        title != null -> title
        else -> null
      }
      if (formatted != null) {
        _roomState.update {
          it.copy(
            nowPlayingTitle = formatted,
            nowPlayingArtist = artist,
            nowPlayingTrackTitle = title,
          )
        }
      }
    }

    override fun onPlayerError(error: PlaybackException) {
      val current = _roomState.value
      val activeStation = current.station
      val activeController = controller
      if (BuildConfig.KEEPER_JOURNEY && (current.castStatus == CastStatus.CONNECTED || !matchesItem(current))) return
      if (BuildConfig.KEEPER_JOURNEY) journeyClock.reset()
      // Paused, by the listener or the sleep timer: retrying would start audio unasked.
      if (activeController?.playWhenReady == false) {
        reconnectJob?.cancel()
        _roomState.update {
          it.copy(signal = SignalState.ERROR, isReconnecting = false, errorMessage = formatPlaybackError(error))
        }
        return
      }
      if (activeStation != null && activeController != null && current.retryAttempt < MAX_AUTO_RETRIES) {
        val nextAttempt = current.retryAttempt + 1
        _roomState.update {
          it.copy(
            signal = SignalState.BUFFERING,
            isReconnecting = true,
            retryAttempt = nextAttempt,
            errorMessage = "Reconnecting…",
          )
        }
        reconnectJob?.cancel()
        audioTransitionJob?.cancel()
        awaitingFadeInForStationId = null
        reconnectJob = scope.launch {
          delay(reconnectDelayMs(nextAttempt))
          val latest = _roomState.value
          if (latest.station?.uuid == activeStation.uuid && latest.isReconnecting && activeController.playWhenReady) {
            playOnController(activeController, activeStation, recordAttemptStart = false, initialVolume = 1f)
          }
        }
      } else {
        recordedLiveForCurrentTune = false
        activeStation?.let { healthTracker.recordFailure(it.uuid) }
        _roomState.update {
          it.copy(
            signal = SignalState.ERROR,
            isReconnecting = false,
            errorMessage = formatPlaybackError(error),
          )
        }
      }
    }
  }

  init {
    val sessionToken = SessionToken(appContext, ComponentName(appContext, ElsewherePlaybackService::class.java))
    controllerFuture = MediaController.Builder(appContext, sessionToken).buildAsync()
    controllerFuture.addListener(
      {
        runCatching { controllerFuture.get() }
          .onSuccess { connected ->
            controller = connected
            connected.addListener(listener)
            pendingStation?.let { queued ->
              pendingStation = null
              playOnController(connected, queued, recordAttemptStart = false)
            } ?: run {
              adoptSessionItem(connected)
              updateSignalFromPlayer()
            }
          }
          .onFailure { err ->
            _roomState.update {
              it.copy(
                signal = SignalState.ERROR,
                isReconnecting = false,
                errorMessage = err.localizedMessage ?: "Audio service unavailable",
              )
            }
          }
      },
      mainExecutor,
    )
    runCatching {
      connectivityManager?.registerDefaultNetworkCallback(networkCallback)
      networkCallbackRegistered = connectivityManager != null
    }
    startStampTicker()
    watchSleepTimer()
  }

  fun clearStationFailure(uuid: String) = healthTracker.clearFailure(uuid)

  /**
   * The activity can be recreated while the service keeps playing. Take over the session's
   * current station and play state as they are: nothing is restarted or started.
   */
  private fun adoptSessionItem(connected: MediaController) {
    val item = connected.currentMediaItem ?: return
    if (!shouldAdoptSessionItem(_roomState.value.station?.uuid, item.mediaId)) return
    follow(connected, item)
  }

  private fun follow(connected: MediaController, item: MediaItem, automatic: Boolean = false) {
    val station = resolveStation(item.mediaId) ?: stationFromMediaItem(item)
    reconnectJob?.cancel()
    autoStampedStationId = null
    // It may have gone live with no UI to see it, so record it now; recording twice is harmless.
    recordedLiveForCurrentTune = connected.isPlaying
    healthTracker.recordAttemptStart(station.uuid)
    if (connected.isPlaying) onStationLive(station)
    val previous = _roomState.value
    // A recreated controller can adopt an item issued by a previous ViewModel.
    // Match its media callbacks without recreating that ViewModel's return snapshot.
    val generation = if (BuildConfig.KEEPER_JOURNEY) item.keeperGeneration else 0L
    if (BuildConfig.KEEPER_JOURNEY) journeyClock.reset()
    _roomState.value = RoomState(
      station = station,
      playbackGeneration = generation,
      sleepMinutesSelected = previous.sleepMinutesSelected,
      sleepEndsAtMs = previous.sleepEndsAtMs,
      sleepMinutesLeft = previous.sleepMinutesLeft,
      castStatus = previous.castStatus,
      castDeviceName = previous.castDeviceName,
    )
    station.playableUrl?.let { url -> startNowPlayingPoll(station, url) }
    onExternalStation(station, automatic)
    updateSignalFromPlayer()
  }

  fun tune(station: Station, playbackGeneration: Long = 0) {
    reconnectJob?.cancel()
    if (BuildConfig.KEEPER_JOURNEY) journeyClock.reset()
    val streamUrl = station.playableUrl
    val current = _roomState.value
    if (streamUrl == null) {
      recordedLiveForCurrentTune = false
      healthTracker.recordFailure(station.uuid)
      _roomState.value = RoomState(
        station = station,
        playbackGeneration = playbackGeneration,
        signal = SignalState.ERROR,
        errorMessage = "No stream URL for this station",
        castStatus = current.castStatus,
        castDeviceName = current.castDeviceName,
      )
      return
    }

    val isSameStation = current.station?.uuid == station.uuid
    if (!isSameStation) {
      autoStampedStationId = null
    }
    recordedLiveForCurrentTune = false
    healthTracker.recordAttemptStart(station.uuid)
    _roomState.value = RoomState(
      station = station,
      playbackGeneration = playbackGeneration,
      signal = SignalState.BUFFERING,
      nowPlayingTitle = null,
      nowPlayingArtist = null,
      nowPlayingTrackTitle = null,
      errorMessage = null,
      listenSeconds = if (isSameStation && playbackGeneration == 0L) current.listenSeconds else 0,
      sleepMinutesSelected = current.sleepMinutesSelected,
      sleepEndsAtMs = current.sleepEndsAtMs,
      sleepMinutesLeft = current.sleepMinutesLeft,
      isReconnecting = false,
      retryAttempt = 0,
      castStatus = current.castStatus,
      castDeviceName = current.castDeviceName,
    )

    val activeController = controller
    audioTransitionJob?.cancel()
    awaitingFadeInForStationId = null
    if (activeController != null) {
      if (!isSameStation && activeController.isPlaying && current.castStatus != CastStatus.CONNECTED) {
        audioTransitionJob = scope.launch(Dispatchers.Main.immediate) {
          val startVol = activeController.volume.coerceIn(0f, 1f)
          val fadeOutSteps = 8
          for (step in 1..fadeOutSteps) {
            delay(20L)
            if (_roomState.value.station?.uuid != station.uuid) return@launch
            activeController.volume = startVol * audioSwitchVolumeCurve(step, fadeOutSteps, fadeIn = false)
          }
          if (_roomState.value.station?.uuid != station.uuid) return@launch
          awaitingFadeInForStationId = station.uuid
          playOnController(activeController, station, recordAttemptStart = false, initialVolume = 0f)
        }
      } else {
        playOnController(activeController, station, recordAttemptStart = false, initialVolume = 1f)
      }
    } else {
      pendingStation = station
    }

    startNowPlayingPoll(station, streamUrl)
  }

  fun tuneForCast(station: Station, playbackGeneration: Long = 0) {
    reconnectJob?.cancel()
    audioTransitionJob?.cancel()
    awaitingFadeInForStationId = null
    pendingStation = null
    controller?.pause()
    if (BuildConfig.KEEPER_JOURNEY) journeyClock.reset()
    val streamUrl = station.playableUrl
    val current = _roomState.value
    if (streamUrl == null) {
      recordedLiveForCurrentTune = false
      healthTracker.recordFailure(station.uuid)
      _roomState.value = RoomState(
        station = station,
        playbackGeneration = playbackGeneration,
        signal = SignalState.ERROR,
        errorMessage = "No stream URL for this station",
        castStatus = current.castStatus,
        castDeviceName = current.castDeviceName,
      )
      return
    }
    val isSameStation = current.station?.uuid == station.uuid
    if (!isSameStation) {
      autoStampedStationId = null
    }
    recordedLiveForCurrentTune = false
    healthTracker.recordAttemptStart(station.uuid)
    _roomState.value = RoomState(
      station = station,
      playbackGeneration = playbackGeneration,
      signal = SignalState.BUFFERING,
      listenSeconds = if (isSameStation && playbackGeneration == 0L) current.listenSeconds else 0,
      sleepMinutesSelected = current.sleepMinutesSelected,
      sleepEndsAtMs = current.sleepEndsAtMs,
      sleepMinutesLeft = current.sleepMinutesLeft,
      castStatus = current.castStatus,
      castDeviceName = current.castDeviceName,
    )
    startNowPlayingPoll(station, streamUrl)
  }

  fun pauseLocalForCast() {
    reconnectJob?.cancel()
    pendingStation = null
    controller?.stop()
    controller?.clearMediaItems()
  }

  fun setCastUiState(status: CastStatus, deviceName: String?, notice: String? = null) {
    _roomState.update {
      it.copy(
        castStatus = status,
        castDeviceName = deviceName,
        errorMessage = notice ?: it.errorMessage,
      )
    }
  }

  fun castDisconnected(generation: Long) {
    val room = _roomState.value
    if (!BuildConfig.KEEPER_JOURNEY || generation != room.playbackGeneration) return
    journeyClock.reset()
    if (generation == 0L) {
      if (room.station != null) _roomState.value = room.copy(signal = SignalState.PAUSED, continuousSeconds = 0)
      return
    }
    // Leaving a healthy speaker isn't evidence that the station is down.
    val signal = if (recordedLiveForCurrentTune) SignalState.PAUSED else SignalState.ERROR
    _roomState.value = room.copy(signal = signal, listenSeconds = 0)
  }

  fun failCastAttempt(generation: Long, message: String? = null) {
    val room = _roomState.value
    if (room.playbackGeneration != generation || room.castStatus != CastStatus.CONNECTED) return
    room.station?.let { healthTracker.recordFailure(it.uuid) }
    journeyClock.reset()
    _roomState.update {
      it.copy(
        signal = SignalState.ERROR,
        listenSeconds = if (generation != 0L) 0 else it.listenSeconds,
        isReconnecting = false,
        errorMessage = message ?: it.errorMessage ?: "Speaker couldn’t play this station.",
      )
    }
  }

  /** [isPlaying] includes buffering; only [isConfirmed] counts as having listened. */
  fun syncRemoteSignal(isPlaying: Boolean, isConfirmed: Boolean, generation: Long = 0) {
    val room = _roomState.value
    if (BuildConfig.KEEPER_JOURNEY && generation != room.playbackGeneration) return
    val active = room.station
    val signal = remoteSignal(isPlaying, isConfirmed, BuildConfig.KEEPER_JOURNEY)
    if (generation != 0L && room.signal == SignalState.ERROR) return
    val continuous = if (BuildConfig.KEEPER_JOURNEY && room.castStatus == CastStatus.CONNECTED) {
      journeyClock.signal(signal, SystemClock.elapsedRealtime())
    } else 0
    if (isConfirmed && active != null && _roomState.value.castStatus == CastStatus.CONNECTED && !recordedLiveForCurrentTune) {
      markLive(active)
    }
    _roomState.update { current ->
      if (current.station == null || current.castStatus != CastStatus.CONNECTED) current
      else current.copy(
        signal = signal,
        continuousSeconds = continuous,
        listenSeconds = if (generation != 0L && !isConfirmed) 0 else current.listenSeconds,
        errorMessage = if (isPlaying) null else current.errorMessage,
      )
    }
  }

  private fun playOnController(
    mediaController: MediaController,
    station: Station,
    recordAttemptStart: Boolean = true,
    initialVolume: Float = 1f,
  ) {
    val streamUrl = station.playableUrl ?: return
    if (recordAttemptStart) {
      recordedLiveForCurrentTune = false
      healthTracker.recordAttemptStart(station.uuid)
    }
    val metadata = MediaMetadata.Builder()
      .setTitle(station.name)
      .setArtist(station.placeLabel)
      .setAlbumTitle("Elsewhere")
      .setStation(station.name)
      .setArtworkUri(stationArtworkUri(appContext, station.favicon))
      .build()

    val item = MediaItem.Builder()
      .setUri(streamUrl)
      .setMediaId(station.uuid)
      .setMediaMetadata(metadata)
      .setRequestMetadata(
        MediaItem.RequestMetadata.Builder().setMediaUri(Uri.parse(streamUrl)).apply {
          val generation = _roomState.value.playbackGeneration
          if (generation != 0L) setExtras(Bundle().apply { putLong(KEEPER_ATTEMPT, generation) })
        }.build(),
      )
      .build()

    mediaController.volume = initialVolume.coerceIn(0f, 1f)
    mediaController.setMediaItem(item)
    mediaController.prepare()
    mediaController.play()
  }

  fun pause() {
    val activeController = controller ?: return
    if (_roomState.value.station == null) return
    audioTransitionJob?.cancel()
    awaitingFadeInForStationId = null
    reconnectJob?.cancel()
    if (activeController.isPlaying || _roomState.value.signal == SignalState.BUFFERING) {
      activeController.pause()
      if (BuildConfig.KEEPER_JOURNEY) journeyClock.reset()
      _roomState.update { it.copy(signal = SignalState.PAUSED, isReconnecting = false) }
    }
  }

  fun resume() {
    val current = _roomState.value.station ?: return
    val activeController = controller ?: return
    audioTransitionJob?.cancel()
    awaitingFadeInForStationId = null
    if (_roomState.value.signal == SignalState.ERROR) {
      tune(current)
      return
    }
    if (!activeController.isPlaying) {
      val room = _roomState.value
      if (room.playbackGeneration != 0L && !matchesItem(room)) {
        tune(current, room.playbackGeneration)
        return
      }
      activeController.volume = 1f
      activeController.play()
      updateSignalFromPlayer()
    }
  }

  fun togglePlayPause() {
    val current = _roomState.value.station ?: return
    val activeController = controller ?: return
    audioTransitionJob?.cancel()
    awaitingFadeInForStationId = null
    if (activeController.isPlaying) {
      reconnectJob?.cancel()
      activeController.pause()
      if (BuildConfig.KEEPER_JOURNEY) journeyClock.reset()
      _roomState.update { it.copy(signal = SignalState.PAUSED, isReconnecting = false) }
    } else if (_roomState.value.signal == SignalState.ERROR) {
      tune(current)
    } else {
      val room = _roomState.value
      if (room.playbackGeneration != 0L && !matchesItem(room)) {
        // The speaker was detached. Resume the selected item, never the old local source.
        tune(current, room.playbackGeneration)
        return
      }
      activeController.volume = 1f
      activeController.play()
      updateSignalFromPlayer()
    }
  }

  fun startSleepTimer(minutes: Int) {
    audioTransitionJob?.cancel()
    awaitingFadeInForStationId = null
    controller?.volume = 1f
    SleepTimer.start(minutes)
    showSleep(SleepTimer.setting.value)
  }

  fun cancelSleepTimer() {
    audioTransitionJob?.cancel()
    awaitingFadeInForStationId = null
    controller?.volume = 1f
    SleepTimer.cancel()
    showSleep(null)
  }

  private fun showSleep(setting: SleepSetting?) {
    _roomState.update {
      it.copy(
        sleepMinutesSelected = setting?.minutes,
        sleepEndsAtMs = setting?.endsAtMs,
        sleepMinutesLeft = setting?.minutesLeft(System.currentTimeMillis()),
      )
    }
  }

  /** The service pauses the audio; the UI only mirrors the timer and stops any pending retry. */
  private fun watchSleepTimer() {
    sleepWatchJob = scope.launch {
      var previous: SleepSetting? = null
      SleepTimer.setting.collect { setting ->
        if (setting == null && previous?.isDue(System.currentTimeMillis()) == true) {
          reconnectJob?.cancel()
          if (BuildConfig.KEEPER_JOURNEY) journeyClock.reset()
          _roomState.update {
            it.copy(
              signal = if (it.station != null) SignalState.PAUSED else it.signal,
              isReconnecting = false,
            )
          }
        }
        previous = setting
        showSleep(setting)
      }
    }
  }

  fun stop() {
    SleepTimer.cancel()
    nowPlayingPollJob?.cancel()
    reconnectJob?.cancel()
    audioTransitionJob?.cancel()
    awaitingFadeInForStationId = null
    pendingStation = null
    controller?.let {
      it.volume = 1f
      it.stop()
      it.clearMediaItems()
    }
    autoStampedStationId = null
    recordedLiveForCurrentTune = false
    val current = _roomState.value
    _roomState.value = RoomState(
      castStatus = current.castStatus,
      castDeviceName = current.castDeviceName,
    )
  }

  fun release() {
    nowPlayingPollJob?.cancel()
    stampTickerJob?.cancel()
    reconnectJob?.cancel()
    sleepWatchJob?.cancel()
    audioTransitionJob?.cancel()
    awaitingFadeInForStationId = null
    if (networkCallbackRegistered) {
      runCatching { connectivityManager?.unregisterNetworkCallback(networkCallback) }
      networkCallbackRegistered = false
    }
    controller?.removeListener(listener)
    MediaController.releaseFuture(controllerFuture)
  }

  private fun startStampTicker() {
    stampTickerJob?.cancel()
    stampTickerJob = scope.launch {
      while (isActive) {
        delay(1_000L)
        val current = _roomState.value
        val activeStation = current.station
        if (activeStation != null && current.signal == SignalState.LIVE) {
          val continuous = if (BuildConfig.KEEPER_JOURNEY) journeyClock.seconds(SystemClock.elapsedRealtime()) else 0
          val next = current.liveTick(continuous)
          _roomState.update {
            if (it.station?.uuid == activeStation.uuid) {
              it.copy(listenSeconds = next.listenSeconds, continuousSeconds = continuous)
            } else it
          }
          if (next.listenSeconds >= 60 && autoStampedStationId != activeStation.uuid) {
            autoStampedStationId = activeStation.uuid
            onAutoStampReached(activeStation)
          }
        }

        SleepTimer.setting.value?.let { setting ->
          val minutesLeft = setting.minutesLeft(System.currentTimeMillis())
          if (_roomState.value.sleepMinutesLeft != minutesLeft) {
            _roomState.update { it.copy(sleepMinutesLeft = minutesLeft) }
          }
        }
      }
    }
  }

  /** Read only the selected local item. Stamp seconds and receiver state are not playhead evidence. */
  internal fun confirmedJourneyPositionMs(): Long? {
    val room = _roomState.value
    val player = controller ?: return null
    if (room.castStatus == CastStatus.CONNECTED || room.playbackGeneration == 0L ||
      !matchesItem(room) || !player.isPlaying || player.playerError != null) return null
    return player.currentPosition
  }

  private fun matchesItem(room: RoomState): Boolean {
    val item = controller?.currentMediaItem ?: return false
    return item.mediaId == room.station?.uuid && item.keeperGeneration == room.playbackGeneration
  }

  private fun updateSignalFromPlayer() {
    val current = _roomState.value
    if (current.castStatus == CastStatus.CONNECTED) return
    val active = current.station ?: return
    val activeController = controller ?: return
    if (BuildConfig.KEEPER_JOURNEY && !matchesItem(current)) return
    val nextSignal = when {
      activeController.playerError != null -> if (_roomState.value.isReconnecting) SignalState.BUFFERING else SignalState.ERROR
      activeController.playbackState == Player.STATE_BUFFERING -> SignalState.BUFFERING
      activeController.isPlaying -> SignalState.LIVE
      activeController.playbackState == Player.STATE_READY -> SignalState.PAUSED
      current.playbackGeneration != 0L && activeController.playbackState == Player.STATE_ENDED -> SignalState.ERROR
      BuildConfig.KEEPER_JOURNEY && activeController.playbackState == Player.STATE_ENDED -> SignalState.IDLE
      activeController.playbackState == Player.STATE_IDLE -> SignalState.IDLE
      else -> _roomState.value.signal
    }
    val continuous = if (BuildConfig.KEEPER_JOURNEY) journeyClock.signal(nextSignal, SystemClock.elapsedRealtime()) else 0
    if (nextSignal == SignalState.LIVE && !recordedLiveForCurrentTune) {
      markLive(active)
    }
    if (nextSignal == SignalState.LIVE && awaitingFadeInForStationId == active.uuid) {
      awaitingFadeInForStationId = null
      audioTransitionJob?.cancel()
      audioTransitionJob = scope.launch(Dispatchers.Main.immediate) {
        val fadeInSteps = 14
        for (step in 1..fadeInSteps) {
          delay(20L)
          if (_roomState.value.station?.uuid != active.uuid || !activeController.isPlaying) break
          activeController.volume = audioSwitchVolumeCurve(step, fadeInSteps, fadeIn = true)
        }
        if (_roomState.value.station?.uuid == active.uuid && activeController.isPlaying) {
          activeController.volume = 1f
        }
      }
    }
    _roomState.update {
      if (it.station?.uuid == active.uuid) {
        it.copy(
          signal = nextSignal,
          continuousSeconds = continuous,
          listenSeconds = if (current.playbackGeneration != 0L && nextSignal != SignalState.LIVE) 0 else it.listenSeconds,
          isReconnecting = if (nextSignal == SignalState.LIVE) false else it.isReconnecting,
          retryAttempt = if (nextSignal == SignalState.LIVE) 0 else it.retryAttempt,
          errorMessage = if (nextSignal == SignalState.LIVE) null else it.errorMessage,
        )
      } else {
        it
      }
    }
  }

  private fun markLive(station: Station) {
    recordedLiveForCurrentTune = true
    healthTracker.recordLive(station.uuid)
    onStationLive(station)
  }

  private fun startNowPlayingPoll(station: Station, streamUrl: String) {
    nowPlayingPollJob?.cancel()
    nowPlayingPollJob = scope.launch {
      var prevRaw: String? = null
      while (isActive) {
        val response = api.fetchNowPlaying(
          streamUrl = streamUrl,
          stationName = station.name,
          country = station.country,
          language = station.language,
          prev = prevRaw,
        ).getOrNull()
        val track = if (response?.status == "ok") response.track else null
        val display = track?.displayText
        if (!display.isNullOrBlank()) {
          prevRaw = track?.raw?.takeIf { it.isNotBlank() } ?: display
          _roomState.update { current ->
            if (current.station?.playableUrl == streamUrl) {
              current.copy(
                nowPlayingTitle = display,
                nowPlayingArtist = track.artist?.takeIf { it.isNotBlank() },
                nowPlayingTrackTitle = track.title?.takeIf { it.isNotBlank() } ?: track.raw?.takeIf { it.isNotBlank() },
              )
            } else {
              current
            }
          }
        }
        delay(18_000L)
      }
    }
  }

  companion object {
    /** Adopt only when this controller has nothing of its own and the session holds a real item. */
    fun shouldAdoptSessionItem(currentStationId: String?, sessionMediaId: String?): Boolean =
      currentStationId == null && !sessionMediaId.isNullOrBlank()

    /** First match by uuid across the pools, in order. */
    fun resolveStationById(uuid: String, vararg pools: List<Station>): Station? =
      pools.asSequence().flatten().firstOrNull { it.uuid.equals(uuid, ignoreCase = true) }

    /** Last resort when no list knows the station: enough to show it and control the stream. */
    fun stationFromMediaItem(item: MediaItem): Station {
      val metadata = item.mediaMetadata
      val uri = item.localConfiguration?.uri ?: item.requestMetadata.mediaUri
      return Station(
        uuid = item.mediaId,
        name = metadata.station?.toString() ?: metadata.title?.toString().orEmpty(),
        url = uri?.toString().orEmpty(),
        favicon = metadata.artworkUri?.toString().orEmpty(),
      )
    }

    val SLEEP_CHOICES = listOf(15, 30, 60)
    const val SLEEP_FADE_MS = 30_000L
    const val MAX_AUTO_RETRIES = 2

    fun reconnectDelayMs(attempt: Int): Long = when (attempt) {
      1 -> 2_000L
      2 -> 5_000L
      else -> 8_000L
    }

    fun computeSleepVolumeShare(remainingMs: Long, fadeMs: Long = SLEEP_FADE_MS): Float {
      if (remainingMs >= fadeMs) return 1f
      if (remainingMs <= 0L) return 0f
      return (remainingMs.toFloat() / fadeMs.toFloat()).coerceIn(0f, 1f)
    }

    fun formatPlaybackError(error: PlaybackException): String = when (error.errorCode) {
      PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED -> "No network connection right now."
      PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> "Station timed out. Try again shortly."
      PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
      PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
      -> "Station stream is offline right now."
      PlaybackException.ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED -> "Stream blocked by security policy."
      PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
      PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
      PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED,
      PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
      -> "Unsupported stream format."
      else -> {
        val raw = error.localizedMessage?.trim()
        val isGeneric = raw.isNullOrBlank() ||
          raw.equals("Source error", ignoreCase = true) ||
          raw.equals("Playback failed", ignoreCase = true) ||
          raw.equals("Unexpected runtime error", ignoreCase = true) ||
          raw.startsWith("ERROR_CODE_") ||
          raw.length > 80
        if (isGeneric) "Station unreachable right now." else raw
      }
    }
  }
}

/** A ticker can fire just after a tune. Only whole, uninterrupted live seconds count. */
internal class JourneyListenClock {
  private var since: Long? = null

  fun reset() { since = null }

  fun signal(signal: SignalState, now: Long): Int {
    since = if (signal == SignalState.LIVE) since ?: now else null
    return seconds(now)
  }

  fun seconds(now: Long): Int = since?.let { ((now - it) / 1000L).toInt().coerceAtLeast(0) } ?: 0
}

internal fun remoteSignal(active: Boolean, confirmed: Boolean, journeyEnabled: Boolean): SignalState = when {
  !active -> SignalState.PAUSED
  journeyEnabled && !confirmed -> SignalState.BUFFERING
  else -> SignalState.LIVE
}
