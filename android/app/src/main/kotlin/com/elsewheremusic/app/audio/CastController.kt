package com.elsewheremusic.app.audio

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.fragment.app.FragmentActivity
import androidx.mediarouter.app.MediaRouteChooserDialogFragment
import androidx.mediarouter.app.MediaRouteControllerDialogFragment
import androidx.mediarouter.media.MediaControlIntent
import androidx.mediarouter.media.MediaRouteSelector
import androidx.mediarouter.media.MediaRouter
import com.elsewheremusic.app.BuildConfig
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.data.normalizeStreamKey
import com.google.android.gms.cast.CastMediaControlIntent
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaLoadRequestData
import com.google.android.gms.cast.MediaMetadata
import com.google.android.gms.cast.MediaStatus
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.SessionManagerListener
import com.google.android.gms.cast.framework.media.RemoteMediaClient
import com.google.android.gms.common.images.WebImage
import java.net.URL

enum class CastStatus {
  OFF,
  READY,
  AVAILABLE,
  CONNECTING,
  CONNECTED,
}

data class CastUiState(
  val status: CastStatus = CastStatus.OFF,
  val deviceName: String? = null,
  val notice: String? = null,
)

data class CastStreamPlan(
  val ok: Boolean,
  val url: String = "",
  val contentType: String = "audio/mpeg",
  val title: String = "",
  val subtitle: String = "",
  val artworkUrl: String = FALLBACK_CAST_ARTWORK,
  val upgradedFromHttp: Boolean = false,
  val errorMessage: String? = null,
)

private const val KEEPER_LOAD = "elsewhereKeeperLoad"
private const val FALLBACK_CAST_ARTWORK = "https://elsewheremusic.com/icons/artwork-512.png"
private const val CAST_LOAD_TIMEOUT_MS = 15_000L
private val BARE_IPV4 = Regex("^\\d+\\.\\d+\\.\\d+\\.\\d+$")

internal fun formatCastTitle(station: Station): String {
  val base = station.name.trim().ifBlank { station.primaryCity }
  val formattedName = if (base.any { it.isLetter() } && base == base.lowercase()) {
    base.split(" ").joinToString(" ") { word ->
      word.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }
  } else {
    base
  }
  val place = station.placeLabel.trim()
  return if (place.isNotBlank() && !formattedName.contains(place, ignoreCase = true)) {
    "$formattedName · $place"
  } else {
    formattedName
  }
}

fun buildCastStreamPlan(station: Station): CastStreamPlan {
  val raw = station.playableUrl?.trim().orEmpty()
  if (raw.isBlank()) {
    return CastStreamPlan(ok = false, errorMessage = "This station isn’t available right now.")
  }

  val parsed = runCatching { URL(raw) }.getOrNull()
    ?: return CastStreamPlan(ok = false, errorMessage = "This station can’t play on the speaker.")

  val host = parsed.host.orEmpty().lowercase()
  if (BARE_IPV4.matches(host) || host == "localhost") {
    return CastStreamPlan(
      ok = false,
      errorMessage = "This station can’t play on the speaker.",
    )
  }

  val pathLower = parsed.path.orEmpty().lowercase()
  if (pathLower.endsWith(".pls") || pathLower.endsWith(".m3u")) {
    return CastStreamPlan(
      ok = false,
      errorMessage = "This station can’t play on the speaker.",
    )
  }

  val upgradedFromHttp = raw.startsWith("http://", ignoreCase = true)
  val safeUrl = if (upgradedFromHttp) {
    "https://" + raw.substring(7)
  } else if (raw.startsWith("https://", ignoreCase = true)) {
    raw
  } else {
    return CastStreamPlan(ok = false, errorMessage = "This station can’t play on the speaker.")
  }

  val codecLower = station.codec.orEmpty().lowercase()
  val contentType = when {
    station.hls == true || pathLower.endsWith(".m3u8") -> "application/x-mpegURL"
    codecLower.contains("aac") || pathLower.endsWith(".aac") -> "audio/aac"
    codecLower.contains("ogg") || codecLower.contains("opus") || pathLower.endsWith(".ogg") -> "audio/ogg"
    codecLower.contains("flac") || pathLower.endsWith(".flac") -> "audio/flac"
    else -> "audio/mpeg"
  }

  return CastStreamPlan(
    ok = true,
    url = safeUrl,
    contentType = contentType,
    title = formatCastTitle(station),
    subtitle = station.placeLabel,
    artworkUrl = FALLBACK_CAST_ARTWORK,
    upgradedFromHttp = upgradedFromHttp,
  )
}

internal fun canPlayJourneyStation(station: Station, status: CastStatus, connected: Boolean): Boolean {
  if (status == CastStatus.CONNECTING) return false
  val url = runCatching { URL(station.playableUrl ?: return false) }.getOrNull() ?: return false
  if (url.protocol !in setOf("http", "https") || url.host.isBlank() ||
    url.path.lowercase().let { it.endsWith(".m3u") || it.endsWith(".pls") }) return false
  if (station.codec?.lowercase() !in setOf("aac", "aac+", "mp3", "ogg", "opus", "vorbis", "flac")) return false
  return if (status == CastStatus.CONNECTED || connected) connected && buildCastStreamPlan(station).ok else true
}

internal fun pickCastFallbackStation(
  failed: Station,
  candidates: List<Station>,
  failedIds: Set<String>,
): Station? {
  val failedStream = normalizeStreamKey(failed.playableUrl)
  val failedLang = failed.language?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
  val failedCountry = failed.country.trim().lowercase().takeIf { it.isNotBlank() }
  val seenIds = mutableSetOf<String>()
  val seenStreams = mutableSetOf<String>()

  var best: Station? = null
  var bestTier = Int.MAX_VALUE

  for (candidate in candidates) {
    if (candidate.uuid == failed.uuid || candidate.uuid in failedIds || !seenIds.add(candidate.uuid)) continue
    val streamKey = normalizeStreamKey(candidate.playableUrl)
    if (streamKey.isBlank() || streamKey == failedStream || !seenStreams.add(streamKey)) continue
    val plan = buildCastStreamPlan(candidate)
    if (!plan.ok || plan.upgradedFromHttp) continue

    val isDirect = candidate.hls != true && plan.contentType != "application/x-mpegURL"
    val sameLang = failedLang != null && candidate.language?.trim()?.lowercase() == failedLang
    val sameCountry = failedCountry != null && candidate.country.trim().lowercase() == failedCountry
    val tier = when {
      sameLang && isDirect -> 0
      sameLang -> 1
      sameCountry && isDirect -> 2
      isDirect -> 3
      else -> 4
    }
    if (tier < bestTier) {
      best = candidate
      bestTier = tier
      if (tier == 0) break
    }
  }
  return best
}

/** A previous load can still be playing while a receiver buffers a replacement. */
internal fun matchesCastLoad(expected: Long, expectedUrl: String?, received: Long, url: String?): Boolean =
  expected == received && (expected == 0L || (expectedUrl != null && expectedUrl == url))

/** Receiver status, before the room and the detour can credit an arrival. */
internal fun castLoadSignal(
  expected: Long, expectedUrl: String?, received: Long, url: String?, state: Int, idleReason: Int,
): SignalState? {
  if (!matchesCastLoad(expected, expectedUrl, received, url)) return null
  if (state == MediaStatus.PLAYER_STATE_IDLE &&
    (idleReason == MediaStatus.IDLE_REASON_ERROR || (expected != 0L && idleReason == MediaStatus.IDLE_REASON_FINISHED))) {
    return SignalState.ERROR
  }
  return when (state) {
    MediaStatus.PLAYER_STATE_PLAYING -> SignalState.LIVE
    MediaStatus.PLAYER_STATE_BUFFERING -> SignalState.BUFFERING
    else -> SignalState.PAUSED
  }
}

class CastController(
  context: Context,
  private val onUiStateChanged: (CastUiState) -> Unit,
  private val onSessionConnected: (CastController, String) -> Unit,
  private val onSessionDisconnected: (Long) -> Unit,
  private val onRemotePlayStateChanged: (isActive: Boolean, isConfirmed: Boolean, generation: Long) -> Unit,
  private val onLoadFailed: (Long, String?) -> Unit,
) {
  private val appContext = context.applicationContext
  private val mainHandler = Handler(Looper.getMainLooper())
  private var castContext: CastContext? = null
  private var mediaRouter: MediaRouter? = null
  private var currentSession: CastSession? = null
  private var currentState = CastUiState(status = CastStatus.OFF)
  private var loadGeneration = 0L
  private var loadUrl: String? = null
  private var loadSeq = 0L
  private var loadWasUpgradedFromHttp = false
  private var loadTitle: String? = null
  private var loadTimeoutRunnable: Runnable? = null

  private val castSelector = MediaRouteSelector.Builder()
    .addControlCategory(
      CastMediaControlIntent.categoryForCast("CC1AD845"),
    )
    .build()

  private val remoteMediaCallback = object : RemoteMediaClient.Callback() {
    override fun onStatusUpdated() {
      val client = currentSession?.remoteMediaClient ?: return
      val state = client.playerState
      if (state == MediaStatus.PLAYER_STATE_PLAYING) {
        cancelLoadTimeout()
      }
      if (BuildConfig.KEEPER_JOURNEY) {
        val info = client.mediaInfo
        val generation = info?.metadata?.getString(KEEPER_LOAD)?.toLongOrNull() ?: 0L
        val signal = castLoadSignal(loadGeneration, loadUrl, generation, info?.contentId, state, client.idleReason) ?: return
        if (signal == SignalState.ERROR) {
          cancelLoadTimeout()
          onLoadFailed(generation, castFailureMessage(timedOut = false))
        } else {
          onRemotePlayStateChanged(signal != SignalState.PAUSED, signal == SignalState.LIVE, generation)
        }
        return
      }
      if (state == MediaStatus.PLAYER_STATE_IDLE && client.idleReason == MediaStatus.IDLE_REASON_ERROR && loadUrl != null) {
        cancelLoadTimeout()
        onLoadFailed(loadGeneration, castFailureMessage(timedOut = false))
        return
      }
      val active = state == MediaStatus.PLAYER_STATE_PLAYING || state == MediaStatus.PLAYER_STATE_BUFFERING
      onRemotePlayStateChanged(active, state == MediaStatus.PLAYER_STATE_PLAYING, loadGeneration)
    }
  }

  private val mediaRouterCallback = object : MediaRouter.Callback() {
    override fun onRouteAdded(router: MediaRouter, route: MediaRouter.RouteInfo) = refreshRouteAvailability()
    override fun onRouteRemoved(router: MediaRouter, route: MediaRouter.RouteInfo) = refreshRouteAvailability()
    override fun onRouteChanged(router: MediaRouter, route: MediaRouter.RouteInfo) = refreshRouteAvailability()
  }

  private val sessionManagerListener = object : SessionManagerListener<CastSession> {
    override fun onSessionStarting(session: CastSession) {
      updateState(CastUiState(status = CastStatus.CONNECTING, deviceName = session.castDevice?.friendlyName))
    }

    override fun onSessionStarted(session: CastSession, sessionId: String) {
      attachSession(session)
    }

    override fun onSessionStartFailed(session: CastSession, error: Int) {
      detachSession(notifyDisconnect = false, notice = "Couldn’t reach the speaker.")
    }

    override fun onSessionEnding(session: CastSession) {
      detachSession(notifyDisconnect = true)
    }

    override fun onSessionEnded(session: CastSession, error: Int) {
      detachSession(notifyDisconnect = true)
    }

    override fun onSessionResuming(session: CastSession, sessionId: String) {
      updateState(CastUiState(status = CastStatus.CONNECTING, deviceName = session.castDevice?.friendlyName))
    }

    override fun onSessionResumed(session: CastSession, wasSuspended: Boolean) {
      attachSession(session)
    }

    override fun onSessionResumeFailed(session: CastSession, error: Int) {
      detachSession(notifyDisconnect = false)
    }

    override fun onSessionSuspended(session: CastSession, reason: Int) = Unit
  }

  init {
    runCatching {
      val ctx = CastContext.getSharedInstance(appContext)
      castContext = ctx
      ctx.sessionManager.addSessionManagerListener(sessionManagerListener, CastSession::class.java)

      val router = MediaRouter.getInstance(appContext)
      mediaRouter = router
      router.addCallback(castSelector, mediaRouterCallback, MediaRouter.CALLBACK_FLAG_REQUEST_DISCOVERY)

      val existing = ctx.sessionManager.currentCastSession
      if (existing != null && existing.isConnected) {
        attachSession(existing)
      } else {
        refreshRouteAvailability()
      }
    }.onFailure {
      updateState(CastUiState(status = CastStatus.OFF))
    }
  }

  val isConnected: Boolean
    get() = currentState.status == CastStatus.CONNECTED && currentSession?.isConnected == true

  private fun attachSession(session: CastSession) {
    currentSession?.remoteMediaClient?.unregisterCallback(remoteMediaCallback)
    currentSession = session
    session.remoteMediaClient?.registerCallback(remoteMediaCallback)
    val name = session.castDevice?.friendlyName?.takeIf { it.isNotBlank() } ?: "Google speaker"
    updateState(CastUiState(status = CastStatus.CONNECTED, deviceName = name))
    onSessionConnected(this, name)
  }

  private fun detachSession(notifyDisconnect: Boolean, notice: String? = null) {
    cancelLoadTimeout()
    currentSession?.remoteMediaClient?.unregisterCallback(remoteMediaCallback)
    val disconnected = loadGeneration
    loadGeneration = 0L
    loadUrl = null
    loadWasUpgradedFromHttp = false
    loadTitle = null
    currentSession = null
    refreshRouteAvailability(notice = notice)
    if (notifyDisconnect || disconnected != 0L) {
      onSessionDisconnected(disconnected)
    }
  }

  private fun refreshRouteAvailability(notice: String? = null) {
    if (castContext == null) {
      updateState(CastUiState(status = CastStatus.OFF))
      return
    }
    if (currentSession?.isConnected == true) return
    val routes = mediaRouter?.routes.orEmpty().filter { route ->
      !route.isDefault &&
        route.matchesSelector(castSelector) &&
        route.connectionState != MediaRouter.RouteInfo.CONNECTION_STATE_DISCONNECTED ||
        (!route.isDefault && route.matchesSelector(castSelector))
    }
    val status = if (routes.isNotEmpty()) CastStatus.AVAILABLE else CastStatus.READY
    updateState(CastUiState(status = status, deviceName = null, notice = notice))
  }

  private fun updateState(next: CastUiState) {
    currentState = next
    onUiStateChanged(next)
  }

  private fun cancelLoadTimeout() {
    loadTimeoutRunnable?.let(mainHandler::removeCallbacks)
    loadTimeoutRunnable = null
  }

  private fun castFailureMessage(timedOut: Boolean): String = when {
    timedOut ->
      "${loadTitle ?: "This station"} is taking too long on the speaker."
    else ->
      "${loadTitle ?: "This station"} isn’t reaching the speaker."
  }

  fun loadStation(station: Station, generation: Long = 0): Result<Unit> {
    val client = currentSession?.remoteMediaClient
      ?: return Result.failure(IllegalStateException("No speaker session connected."))
    val plan = buildCastStreamPlan(station)
    if (!plan.ok) {
      return Result.failure(IllegalArgumentException(plan.errorMessage ?: "Stream cannot be cast."))
    }

    cancelLoadTimeout()
    loadSeq += 1
    val seq = loadSeq
    loadWasUpgradedFromHttp = plan.upgradedFromHttp
    loadTitle = plan.title

    val metadata = MediaMetadata(MediaMetadata.MEDIA_TYPE_MUSIC_TRACK).apply {
      if (generation != 0L) putString(KEEPER_LOAD, generation.toString())
      putString(MediaMetadata.KEY_TITLE, plan.title)
      putString(MediaMetadata.KEY_SUBTITLE, plan.subtitle)
      putString(MediaMetadata.KEY_ARTIST, plan.subtitle)
      putString(MediaMetadata.KEY_ALBUM_TITLE, "Elsewhere")
      addImage(WebImage(Uri.parse(plan.artworkUrl)))
    }
    val mediaInfo = MediaInfo.Builder(plan.url)
      .setStreamType(MediaInfo.STREAM_TYPE_LIVE)
      .setContentType(plan.contentType)
      .setMetadata(metadata)
      .build()

    val request = MediaLoadRequestData.Builder()
      .setMediaInfo(mediaInfo)
      .setAutoplay(true)
      .build()

    loadGeneration = generation
    loadUrl = plan.url
    val pending = client.load(request)
    pending.setResultCallback { result ->
      if (client === currentSession?.remoteMediaClient && seq == loadSeq && !result.status.isSuccess) {
        cancelLoadTimeout()
        onLoadFailed(generation, castFailureMessage(timedOut = false))
      }
    }
    val timeout = Runnable {
      if (seq == loadSeq && currentSession?.remoteMediaClient?.playerState != MediaStatus.PLAYER_STATE_PLAYING) {
        loadTimeoutRunnable = null
        onLoadFailed(generation, castFailureMessage(timedOut = true))
      }
    }
    loadTimeoutRunnable = timeout
    mainHandler.postDelayed(timeout, CAST_LOAD_TIMEOUT_MS)
    return Result.success(Unit)
  }

  fun pause() {
    val client = currentSession?.remoteMediaClient ?: return
    if (client.isPlaying || client.isBuffering) {
      client.pause()
      onRemotePlayStateChanged(false, false, loadGeneration)
    }
  }

  fun resume(activeStation: Station?) {
    val client = currentSession?.remoteMediaClient ?: return
    if (client.isPlaying || client.isBuffering) return
    if (loadGeneration != 0L) {
      client.play()
    } else if (activeStation != null) {
      loadStation(activeStation)
    } else {
      client.play()
      onRemotePlayStateChanged(true, false, loadGeneration)
    }
  }

  fun togglePlayPause(activeStation: Station?) {
    val client = currentSession?.remoteMediaClient ?: return
    if (client.isPlaying || client.isBuffering) {
      client.pause()
      onRemotePlayStateChanged(false, false, loadGeneration)
    } else if (loadGeneration != 0L) {
      client.play()
    } else if (activeStation != null) {
      loadStation(activeStation)
    } else {
      client.play()
      onRemotePlayStateChanged(true, false, loadGeneration)
    }
  }

  fun stopRemote() {
    cancelLoadTimeout()
    runCatching { currentSession?.remoteMediaClient?.stop() }
  }

  fun openDevicePicker(activity: FragmentActivity) {
    if (castContext == null) return
    val fm = activity.supportFragmentManager
    if (fm.isStateSaved) return
    if (isConnected) {
      if (fm.findFragmentByTag("elsewhere_cast_controller") == null) {
        MediaRouteControllerDialogFragment().show(fm, "elsewhere_cast_controller")
      }
    } else {
      if (fm.findFragmentByTag("elsewhere_cast_chooser") == null) {
        MediaRouteChooserDialogFragment().apply {
          routeSelector = castSelector
        }.show(fm, "elsewhere_cast_chooser")
      }
    }
  }

  fun release() {
    cancelLoadTimeout()
    runCatching {
      currentSession?.remoteMediaClient?.unregisterCallback(remoteMediaCallback)
      castContext?.sessionManager?.removeSessionManagerListener(sessionManagerListener, CastSession::class.java)
      mediaRouter?.removeCallback(mediaRouterCallback)
    }
    currentSession = null
    castContext = null
    mediaRouter = null
  }
}
