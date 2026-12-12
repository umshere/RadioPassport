package com.elsewheremusic.app.audio

import android.content.Context
import android.net.Uri
import androidx.fragment.app.FragmentActivity
import androidx.mediarouter.app.MediaRouteChooserDialogFragment
import androidx.mediarouter.app.MediaRouteControllerDialogFragment
import androidx.mediarouter.media.MediaControlIntent
import androidx.mediarouter.media.MediaRouteSelector
import androidx.mediarouter.media.MediaRouter
import com.elsewheremusic.app.BuildConfig
import com.elsewheremusic.app.data.Station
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
  val errorMessage: String? = null,
)

private const val KEEPER_LOAD = "elsewhereKeeperLoad"
private const val FALLBACK_CAST_ARTWORK = "https://elsewheremusic.com/icons/artwork-512.png"
private val BARE_IPV4 = Regex("^\\d+\\.\\d+\\.\\d+\\.\\d+$")

fun buildCastStreamPlan(station: Station): CastStreamPlan {
  val raw = station.playableUrl?.trim().orEmpty()
  if (raw.isBlank()) {
    return CastStreamPlan(ok = false, errorMessage = "This station has no playable stream URL.")
  }

  val parsed = runCatching { URL(raw) }.getOrNull()
    ?: return CastStreamPlan(ok = false, errorMessage = "Speaker couldn’t parse this stream address.")

  val host = parsed.host.orEmpty().lowercase()
  if (BARE_IPV4.matches(host) || host == "localhost") {
    return CastStreamPlan(
      ok = false,
      errorMessage = "Speakers need an encrypted public host (bare IP streams can’t be cast).",
    )
  }

  val pathLower = parsed.path.orEmpty().lowercase()
  if (pathLower.endsWith(".pls") || pathLower.endsWith(".m3u")) {
    return CastStreamPlan(
      ok = false,
      errorMessage = "Speakers need a direct audio stream rather than a .pls/.m3u playlist file.",
    )
  }

  val safeUrl = if (raw.startsWith("http://", ignoreCase = true)) {
    "https://" + raw.substring(7)
  } else if (raw.startsWith("https://", ignoreCase = true)) {
    raw
  } else {
    return CastStreamPlan(ok = false, errorMessage = "Speaker requires an HTTPS stream URL.")
  }

  val codecLower = station.codec.orEmpty().lowercase()
  val contentType = when {
    station.hls == true || pathLower.endsWith(".m3u8") -> "application/x-mpegURL"
    codecLower.contains("aac") || pathLower.endsWith(".aac") -> "audio/aac"
    codecLower.contains("ogg") || codecLower.contains("opus") || pathLower.endsWith(".ogg") -> "audio/ogg"
    else -> "audio/mpeg"
  }

  val artwork = station.favicon.trim().takeIf { it.startsWith("https://", ignoreCase = true) }
    ?: FALLBACK_CAST_ARTWORK

  return CastStreamPlan(
    ok = true,
    url = safeUrl,
    contentType = contentType,
    title = station.name.ifBlank { station.primaryCity },
    subtitle = station.placeLabel,
    artworkUrl = artwork,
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

/** A previous load can still be playing while a receiver buffers a replacement. */
internal fun matchesCastLoad(expected: Long, expectedUrl: String?, received: Long, url: String?): Boolean =
  expected == received && (expected == 0L || (expectedUrl != null && expectedUrl == url))

/** Receiver status, before the room and the detour can credit an arrival. */
internal fun castLoadSignal(
  expected: Long, expectedUrl: String?, received: Long, url: String?, state: Int, idleReason: Int,
): SignalState? {
  if (!matchesCastLoad(expected, expectedUrl, received, url)) return null
  if (expected != 0L && state == MediaStatus.PLAYER_STATE_IDLE &&
    (idleReason == MediaStatus.IDLE_REASON_ERROR || idleReason == MediaStatus.IDLE_REASON_FINISHED)) {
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
  private val onLoadFailed: (Long) -> Unit,
) {
  private val appContext = context.applicationContext
  private var castContext: CastContext? = null
  private var mediaRouter: MediaRouter? = null
  private var currentSession: CastSession? = null
  private var currentState = CastUiState(status = CastStatus.OFF)
  private var loadGeneration = 0L
  private var loadUrl: String? = null

  private val castSelector = MediaRouteSelector.Builder()
    .addControlCategory(
      CastMediaControlIntent.categoryForCast("CC1AD845"),
    )
    .build()

  private val remoteMediaCallback = object : RemoteMediaClient.Callback() {
    override fun onStatusUpdated() {
      val client = currentSession?.remoteMediaClient ?: return
      val state = client.playerState
      if (BuildConfig.KEEPER_JOURNEY) {
        val info = client.mediaInfo
        val generation = info?.metadata?.getString(KEEPER_LOAD)?.toLongOrNull() ?: 0L
        val signal = castLoadSignal(loadGeneration, loadUrl, generation, info?.contentId, state, client.idleReason) ?: return
        if (signal == SignalState.ERROR) onLoadFailed(generation)
        else onRemotePlayStateChanged(signal != SignalState.PAUSED, signal == SignalState.LIVE, generation)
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
      detachSession(notifyDisconnect = false, notice = "Could not connect to speaker.")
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
    currentSession?.remoteMediaClient?.unregisterCallback(remoteMediaCallback)
    val disconnected = loadGeneration
    loadGeneration = 0L
    loadUrl = null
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

  fun loadStation(station: Station, generation: Long = 0): Result<Unit> {
    val client = currentSession?.remoteMediaClient
      ?: return Result.failure(IllegalStateException("No speaker session connected."))
    val plan = buildCastStreamPlan(station)
    if (!plan.ok) {
      return Result.failure(IllegalArgumentException(plan.errorMessage ?: "Stream cannot be cast."))
    }

    val metadata = MediaMetadata(MediaMetadata.MEDIA_TYPE_MUSIC_TRACK).apply {
      if (generation != 0L) putString(KEEPER_LOAD, generation.toString())
      putString(MediaMetadata.KEY_TITLE, plan.title)
      putString(MediaMetadata.KEY_SUBTITLE, plan.subtitle)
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
    if (generation != 0L) {
      pending.setResultCallback { result ->
        if (client === currentSession?.remoteMediaClient && generation == loadGeneration && !result.status.isSuccess) {
          onLoadFailed(generation)
        }
      }
    }
    return Result.success(Unit)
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
