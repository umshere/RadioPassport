package com.elsewheremusic.app.audio

import android.content.ComponentName
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.elsewheremusic.app.data.ElsewhereApi
import com.elsewheremusic.app.data.Station
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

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
  /** Continuous seconds listened to the active station (60s completes a passport stamp). */
  val listenSeconds: Int = 0,
  val sleepMinutesSelected: Int? = null,
  val sleepEndsAtMs: Long? = null,
  val sleepMinutesLeft: Int? = null,
  val isReconnecting: Boolean = false,
  val retryAttempt: Int = 0,
  val castStatus: CastStatus = CastStatus.OFF,
  val castDeviceName: String? = null,
) {
  val stampProgress: Float
    get() = (listenSeconds / 60f).coerceIn(0f, 1f)
}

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
  private val onExternalStation: (Station) -> Unit = {},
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
  private var autoStampedStationId: String? = null
  private var recordedLiveForCurrentTune = false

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
      // Our own tunes set the room first, so only a change from elsewhere differs here.
      if (item.mediaId.isBlank() || item.mediaId == current.station?.uuid) return
      if (connected.currentMediaItem?.mediaId != item.mediaId) return
      follow(connected, item)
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
        reconnectJob = scope.launch {
          delay(reconnectDelayMs(nextAttempt))
          val latest = _roomState.value
          if (latest.station?.uuid == activeStation.uuid && latest.isReconnecting && activeController.playWhenReady) {
            playOnController(activeController, activeStation, recordAttemptStart = false)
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

  private fun follow(connected: MediaController, item: MediaItem) {
    val station = resolveStation(item.mediaId) ?: stationFromMediaItem(item)
    reconnectJob?.cancel()
    autoStampedStationId = null
    // It may have gone live with no UI to see it, so record it now; recording twice is harmless.
    recordedLiveForCurrentTune = connected.isPlaying
    healthTracker.recordAttemptStart(station.uuid)
    if (connected.isPlaying) onStationLive(station)
    val previous = _roomState.value
    _roomState.value = RoomState(
      station = station,
      sleepMinutesSelected = previous.sleepMinutesSelected,
      sleepEndsAtMs = previous.sleepEndsAtMs,
      sleepMinutesLeft = previous.sleepMinutesLeft,
      castStatus = previous.castStatus,
      castDeviceName = previous.castDeviceName,
    )
    station.playableUrl?.let(::startNowPlayingPoll)
    onExternalStation(station)
    updateSignalFromPlayer()
  }

  fun tune(station: Station) {
    reconnectJob?.cancel()
    val streamUrl = station.playableUrl
    val current = _roomState.value
    if (streamUrl == null) {
      recordedLiveForCurrentTune = false
      healthTracker.recordFailure(station.uuid)
      _roomState.value = RoomState(
        station = station,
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
      signal = SignalState.BUFFERING,
      nowPlayingTitle = null,
      nowPlayingArtist = null,
      nowPlayingTrackTitle = null,
      errorMessage = null,
      listenSeconds = if (isSameStation) current.listenSeconds else 0,
      sleepMinutesSelected = current.sleepMinutesSelected,
      sleepEndsAtMs = current.sleepEndsAtMs,
      sleepMinutesLeft = current.sleepMinutesLeft,
      isReconnecting = false,
      retryAttempt = 0,
      castStatus = current.castStatus,
      castDeviceName = current.castDeviceName,
    )

    val activeController = controller
    if (activeController != null) {
      activeController.volume = 1f
      playOnController(activeController, station, recordAttemptStart = false)
    } else {
      pendingStation = station
    }

    startNowPlayingPoll(streamUrl)
  }

  fun tuneForCast(station: Station) {
    reconnectJob?.cancel()
    pendingStation = null
    controller?.pause()
    val streamUrl = station.playableUrl
    val current = _roomState.value
    if (streamUrl == null) {
      recordedLiveForCurrentTune = false
      healthTracker.recordFailure(station.uuid)
      _roomState.value = RoomState(
        station = station,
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
      signal = SignalState.BUFFERING,
      listenSeconds = if (isSameStation) current.listenSeconds else 0,
      sleepMinutesSelected = current.sleepMinutesSelected,
      sleepEndsAtMs = current.sleepEndsAtMs,
      sleepMinutesLeft = current.sleepMinutesLeft,
      castStatus = current.castStatus,
      castDeviceName = current.castDeviceName,
    )
    startNowPlayingPoll(streamUrl)
  }

  fun pauseLocalForCast() {
    reconnectJob?.cancel()
    pendingStation = null
    controller?.pause()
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

  /** [isPlaying] includes buffering; only [isConfirmed] counts as having listened. */
  fun syncRemoteSignal(isPlaying: Boolean, isConfirmed: Boolean) {
    val active = _roomState.value.station
    if (isConfirmed && active != null && _roomState.value.castStatus == CastStatus.CONNECTED && !recordedLiveForCurrentTune) {
      markLive(active)
    }
    _roomState.update { current ->
      if (current.station == null || current.castStatus != CastStatus.CONNECTED) current
      else current.copy(
        signal = if (isPlaying) SignalState.LIVE else SignalState.PAUSED,
        errorMessage = if (isPlaying) null else current.errorMessage,
      )
    }
  }

  private fun playOnController(
    mediaController: MediaController,
    station: Station,
    recordAttemptStart: Boolean = true,
  ) {
    val streamUrl = station.playableUrl ?: return
    if (recordAttemptStart) {
      recordedLiveForCurrentTune = false
      healthTracker.recordAttemptStart(station.uuid)
    }
    val metadata = MediaMetadata.Builder()
      .setTitle(station.name)
      .setArtist(station.placeLabel)
      .setStation(station.name)
      .apply {
        station.favicon.takeIf { it.isNotBlank() }?.let { setArtworkUri(Uri.parse(it)) }
      }
      .build()

    val item = MediaItem.Builder()
      .setUri(streamUrl)
      .setMediaId(station.uuid)
      .setMediaMetadata(metadata)
      .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(Uri.parse(streamUrl)).build())
      .build()

    mediaController.volume = 1f
    mediaController.setMediaItem(item)
    mediaController.prepare()
    mediaController.play()
  }

  fun togglePlayPause() {
    val current = _roomState.value.station ?: return
    val activeController = controller ?: return
    if (activeController.isPlaying) {
      reconnectJob?.cancel()
      activeController.pause()
      _roomState.update { it.copy(signal = SignalState.PAUSED, isReconnecting = false) }
    } else if (_roomState.value.signal == SignalState.ERROR) {
      tune(current)
    } else {
      activeController.volume = 1f
      activeController.play()
      updateSignalFromPlayer()
    }
  }

  fun startSleepTimer(minutes: Int) {
    controller?.volume = 1f
    SleepTimer.start(minutes)
    showSleep(SleepTimer.setting.value)
  }

  fun cancelSleepTimer() {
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
          val nextSeconds = current.listenSeconds + 1
          _roomState.update {
            if (it.station?.uuid == activeStation.uuid) {
              it.copy(listenSeconds = nextSeconds)
            } else {
              it
            }
          }
          if (nextSeconds >= 60 && autoStampedStationId != activeStation.uuid) {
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

  private fun updateSignalFromPlayer() {
    val current = _roomState.value
    if (current.castStatus == CastStatus.CONNECTED) return
    val active = current.station ?: return
    val activeController = controller ?: return
    val nextSignal = when {
      activeController.playerError != null -> if (_roomState.value.isReconnecting) SignalState.BUFFERING else SignalState.ERROR
      activeController.playbackState == Player.STATE_BUFFERING -> SignalState.BUFFERING
      activeController.isPlaying -> SignalState.LIVE
      activeController.playbackState == Player.STATE_READY -> SignalState.PAUSED
      activeController.playbackState == Player.STATE_IDLE -> SignalState.IDLE
      else -> _roomState.value.signal
    }
    if (nextSignal == SignalState.LIVE && !recordedLiveForCurrentTune) {
      markLive(active)
    }
    _roomState.update {
      if (it.station?.uuid == active.uuid) {
        it.copy(
          signal = nextSignal,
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

  private fun startNowPlayingPoll(streamUrl: String) {
    nowPlayingPollJob?.cancel()
    nowPlayingPollJob = scope.launch {
      while (isActive) {
        val response = api.fetchNowPlaying(streamUrl).getOrNull()
        val track = if (response?.status == "ok") response.track else null
        val display = track?.displayText
        if (!display.isNullOrBlank()) {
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
        delay(25_000L)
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
