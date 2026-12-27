package com.elsewheremusic.app.audio

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import com.google.common.collect.ImmutableList
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.elsewheremusic.app.BuildConfig
import com.elsewheremusic.app.data.voiceQuery
import com.elsewheremusic.app.data.voiceMatches
import com.elsewheremusic.app.data.CuratedStations
import com.google.common.util.concurrent.SettableFuture
import com.elsewheremusic.app.MainActivity
import com.elsewheremusic.app.R
import com.elsewheremusic.app.data.LibraryStore
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.data.ElsewhereApi
import com.elsewheremusic.app.data.CatalogResponse
import com.elsewheremusic.app.data.StampStore
import com.elsewheremusic.app.data.buildPlayQueue
import com.elsewheremusic.app.data.stepInQueue
import com.google.android.gms.cast.framework.CastContext
import java.security.MessageDigest
import java.util.concurrent.Executors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

// Release certificates from Android's UAMP sample and Android Automotive Assistant integration.
private val GOOGLE_MEDIA_SIGNERS = mapOf(
  "com.google.android.projection.gearhead" to "fdb00c43dbde8b51cb312aa81d3b5fa17713adb94b28f598d77f8eb89daceedf",
  "com.google.android.wearable.app" to "85cd5973541be6f477d847a0bcc6aa2527684b819cd5968529664cb07157b6fe",
  "com.google.android.googlequicksearchbox" to "f0fd6c5b410f25cb25c3b53346c8972fae30f8ee7411df910480ad6b2d60db83",
  "com.google.android.carassistant" to "74b6fbf710e8d90d44d340125889b42306a62c4379d0e5a66220e3a68abf90e2",
).mapValues { (_, fingerprint) -> fingerprint.chunked(2).map { it.toInt(16).toByte() }.toByteArray() }

class ElsewherePlaybackService : MediaLibraryService() {
  private var mediaSession: MediaLibrarySession? = null
  private val mainHandler = Handler(Looper.getMainLooper())
  private val browseExecutor = Executors.newSingleThreadExecutor { task ->
    Thread(task, "auto-catalog-loader").apply { isDaemon = true }
  }
  @Volatile private var browseStations: List<Station> = emptyList()
  private lateinit var autoCatalogLoader: AutoCatalogLoader<CatalogResponse>

  /** A station hopped to from the notification; it joins history only once it actually plays. */
  private var hopAwaitingLive: Station? = null

  private var sleepWatchJob: Job? = null

  @OptIn(UnstableApi::class)
  override fun onCreate() {
    super.onCreate()
    val stampStore = StampStore(this)
    autoCatalogLoader = AutoCatalogLoader(
      executor = browseExecutor,
      hasItems = { it.stations.isNotEmpty() },
      readCache = stampStore::loadCachedCatalog,
      fetch = { runBlocking { ElsewhereApi().fetchCatalog(limit = 300) } },
      writeCache = { catalog ->
        stampStore.saveCachedCatalog(catalog)
        browseStations = catalog.stations
      },
    )
    val exoPlayer = ExoPlayer.Builder(this)
      .setAudioAttributes(
        AudioAttributes.Builder()
          .setUsage(C.USAGE_MEDIA)
          .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
          .build(),
        true,
      )
      .setHandleAudioBecomingNoisy(true)
      .setWakeMode(C.WAKE_MODE_NETWORK)
      .setMediaSourceFactory(
        DefaultMediaSourceFactory(DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true)),
      )
      .build()
    exoPlayer.addListener(
      object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
          val hopped = hopAwaitingLive ?: return
          if (!isPlaying || exoPlayer.currentMediaItem?.mediaId != hopped.uuid) return
          hopAwaitingLive = null
          LibraryStore(this@ElsewherePlaybackService).recordBoarding(hopped)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
          if (mediaItem?.mediaId != hopAwaitingLive?.uuid) hopAwaitingLive = null
        }
      },
    )

    val hoppingPlayer = object : ForwardingPlayer(exoPlayer) {
      override fun getAvailableCommands(): Player.Commands =
        super.getAvailableCommands().buildUpon()
          .addAll(
            Player.COMMAND_SEEK_TO_NEXT,
            Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
            Player.COMMAND_SEEK_TO_PREVIOUS,
            Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
          )
          .build()

      override fun isCommandAvailable(command: Int): Boolean =
        when (command) {
          Player.COMMAND_SEEK_TO_NEXT,
          Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
          Player.COMMAND_SEEK_TO_PREVIOUS,
          Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
          -> true
          else -> super.isCommandAvailable(command)
        }

      override fun hasNextMediaItem(): Boolean = true

      override fun hasPreviousMediaItem(): Boolean = true

      override fun seekToNext() {
        hopFromService(exoPlayer, +1)
      }

      override fun seekToNextMediaItem() {
        hopFromService(exoPlayer, +1)
      }

      override fun seekToPrevious() {
        hopFromService(exoPlayer, -1)
      }

      override fun seekToPreviousMediaItem() {
        hopFromService(exoPlayer, -1)
      }
    }

    val launchIntent = Intent(this, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val sessionActivity = PendingIntent.getActivity(
      this,
      0,
      launchIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    sleepWatchJob = CoroutineScope(Dispatchers.Main.immediate).launch {
      SleepTimer.setting.collectLatest { setting ->
        if (setting == null) return@collectLatest
        while (isActive && SleepTimer.setting.value == setting) {
          enforceSleepTimer(exoPlayer)
          delay(1_000L)
        }
      }
    }

    val browserCallback = object : MediaLibrarySession.Callback {
      override fun onConnect(
        session: MediaSession,
        controller: MediaSession.ControllerInfo,
      ): MediaSession.ConnectionResult {
        if (!canConnect(controller)) return MediaSession.ConnectionResult.reject()
        return MediaSession.ConnectionResult.AcceptedResultBuilder(session).build()
      }

      override fun onGetLibraryRoot(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        params: MediaLibraryService.LibraryParams?,
      ): ListenableFuture<LibraryResult<MediaItem>> {
        ensureBrowseCatalog()
        return Futures.immediateFuture(LibraryResult.ofItem(folder(browseTree()), params))
      }

      override fun onGetChildren(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        parentId: String,
        page: Int,
        pageSize: Int,
        params: MediaLibraryService.LibraryParams?,
      ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
        ensureBrowseCatalog()
        val tree = browseTree()
        val entry = findEntry(tree, parentId)
        val items = entry?.children.orEmpty().drop(page * pageSize).take(pageSize).map(::mediaItem)
        return Futures.immediateFuture(LibraryResult.ofItemList(items, params))
      }

      // A car host picks a station by id only: Media3 hides the stream URL from
      // outside controllers, so resolve each id back to the full item here.
      override fun onAddMediaItems(
        mediaSession: MediaSession,
        controller: MediaSession.ControllerInfo,
        mediaItems: MutableList<MediaItem>,
      ): ListenableFuture<MutableList<MediaItem>> {
        // Only the in-process player controller can submit a complete item, including its stream
        // URL and Keeper attempt. Remote callers can select station IDs from our browse tree.
        if (isOwnController(controller)) return Futures.immediateFuture(mediaItems)
        ensureBrowseCatalog()
        // A spoken request (car or assistant) arrives as words only, with no station id.
        mediaItems.singleOrNull()
          ?.takeIf { it.mediaId.isEmpty() && it.localConfiguration == null }
          ?.requestMetadata?.searchQuery
          ?.let { return spokenPick(it) }
        val tree = browseTree()
        val entries = mediaItems.map { item ->
          findEntry(tree, item.mediaId)?.takeIf(AutoBrowseEntry::isPlayable)
            ?: return Futures.immediateFailedFuture(IllegalArgumentException("Unknown station"))
        }
        entries.singleOrNull()?.let { saveCarQueue(tree, it) }
        val stations = entries.mapNotNull(AutoBrowseEntry::station)
        if (BuildConfig.KEEPER_JOURNEY && stations.isNotEmpty()) {
          if (stations.size > 1) {
            LibraryStore(this@ElsewherePlaybackService).saveQueue(stations.distinctBy(Station::uuid))
          }
          // A new folder can select the same UUID and never emit a station change.
          PlaybackHopBridge.onQueueReplaced?.invoke()
        }
        return Futures.immediateFuture(stations.map(::playerItem).toMutableList())
      }

      override fun onGetItem(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        mediaId: String,
      ): ListenableFuture<LibraryResult<MediaItem>> {
        ensureBrowseCatalog()
        val tree = browseTree()
        return Futures.immediateFuture(findEntry(tree, mediaId)?.let { LibraryResult.ofItem(mediaItem(it), null) }
          ?: LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE))
      }
    }

    setMediaNotificationProvider(
      DefaultMediaNotificationProvider.Builder(this).build().apply {
        setSmallIcon(R.drawable.ic_notification_elsewhere)
      },
    )

    mediaSession = MediaLibrarySession.Builder(this, hoppingPlayer, browserCallback)
      .setSessionActivity(sessionActivity)
      .build()
  }

  /** Finds the station asked for and queues the other matches behind Next. Fails if there is none. */
  private fun spokenPick(spoken: String): ListenableFuture<MutableList<MediaItem>> {
    val result = SettableFuture.create<MutableList<MediaItem>>()
    browseExecutor.execute {
      runCatching {
        val library = LibraryStore(this)
        val query = voiceQuery(spoken)
        val local = library.loadKept() + library.loadRecent() + CuratedStations.all + browseStations
        val matches = if (query.isEmpty()) {
          listOfNotNull(library.loadLast() ?: CuratedStations.all.randomOrNull())
        } else {
          voiceMatches(query, local).ifEmpty {
            runBlocking { ElsewhereApi().searchStations(query) }.getOrNull().orEmpty()
              .filter { it.playableUrl != null }
          }
        }
        matches to checkNotNull(matches.firstOrNull()) { "No station for that request" }
      }.onSuccess { (matches, first) ->
        mainHandler.post {
          if (matches.size > 1) LibraryStore(this).saveQueue(matches)
          if (BuildConfig.KEEPER_JOURNEY) PlaybackHopBridge.onQueueReplaced?.invoke()
          result.set(mutableListOf(playerItem(first)))
        }
      }.onFailure(result::setException)
    }
    return result
  }

  private fun findEntry(entry: AutoBrowseEntry, id: String): AutoBrowseEntry? =
    if (entry.id == id) entry else entry.children.firstNotNullOfOrNull { findEntry(it, id) }

  /** Next in the car walks the folder the station was picked from. */
  private fun saveCarQueue(tree: AutoBrowseEntry, picked: AutoBrowseEntry) {
    val station = picked.station ?: return
    val folder = findParent(tree, picked.id)?.children.orEmpty().mapNotNull { it.station }
    LibraryStore(this).saveQueue(buildPlayQueue(station, folder, browseStations))
  }

  private fun findParent(entry: AutoBrowseEntry, id: String): AutoBrowseEntry? =
    if (entry.children.any { it.id == id }) entry
    else entry.children.firstNotNullOfOrNull { findParent(it, id) }

  /** The same shape the app sends: the media id is the station's uuid, everywhere. */
  private fun playerItem(station: Station): MediaItem =
    MediaItem.Builder()
      .setUri(station.playableUrl)
      .apply { if (station.hls == true) setMimeType(MimeTypes.APPLICATION_M3U8) }
      .setMediaId(station.uuid)
      .setMediaMetadata(stationMediaMetadata(this, station))
      .build()

  private fun browseTree(): AutoBrowseEntry {
    // Cheap local reads, as before: the kept list and the cached catalog are always current.
    if (browseStations.isEmpty()) {
      StampStore(this).loadCachedCatalog()?.stations?.takeIf { it.isNotEmpty() }?.let { browseStations = it }
    }
    return AndroidAutoBrowseTree.build(
      LibraryStore(this).loadKept(),
      browseStations,
      java.time.Instant.now(),
    )
  }

  private fun ensureBrowseCatalog() {
    if (browseStations.isEmpty()) {
      StampStore(this).loadCachedCatalog()?.stations?.takeIf { it.isNotEmpty() }?.let { browseStations = it }
    }
    if (!::autoCatalogLoader.isInitialized || browseStations.isNotEmpty()) return
    autoCatalogLoader.requestIfNeeded { result ->
      result.onSuccess { catalog ->
        if (catalog != null) browseStations = catalog.stations
      }.onFailure { error ->
        Log.w("ElsewherePlayback", "Android Auto catalog load failed", error)
      }
      if (result.isSuccess && result.getOrNull()?.stations?.isNotEmpty() == true) {
        notifyBrowseTreeChanged()
      }
    }
  }

  private fun notifyBrowseTreeChanged() {
    mainHandler.post {
      val session = mediaSession ?: return@post
      listOf(
        AndroidAutoBrowseTree.ROOT,
        AndroidAutoBrowseTree.KEPT,
        AndroidAutoBrowseTree.LIVE_NOW,
        AndroidAutoBrowseTree.SOUNDS,
      ).forEach { parentId ->
        val childCount = findEntry(browseTree(), parentId)?.children?.size ?: 0
        session.notifyChildrenChanged(parentId, childCount, null)
      }
    }
  }

  private fun folder(entry: AutoBrowseEntry): MediaItem = mediaItem(entry)

  private fun mediaItem(entry: AutoBrowseEntry): MediaItem {
    val station = entry.station
    val metadata = MediaMetadata.Builder()
      .setTitle(entry.title)
      .setSubtitle(station?.placeLabel)
      .setIsBrowsable(!entry.isPlayable)
      .setIsPlayable(entry.isPlayable)
      .apply {
        if (station != null) {
          setAlbumTitle("Elsewhere")
          setArtworkUri(stationArtworkUri(this@ElsewherePlaybackService, station.favicon))
        }
      }
      .build()
    return MediaItem.Builder()
      .setMediaId(entry.id)
      .setUri(station?.playableUrl)
      .setMediaMetadata(metadata)
      .build()
  }

  private fun enforceSleepTimer(exoPlayer: ExoPlayer) {
    val setting = SleepTimer.setting.value ?: return
    val now = System.currentTimeMillis()
    if (setting.isDue(now)) {
      exoPlayer.pause()
      exoPlayer.volume = 1f
      // A speaker plays on its own, so it has to be told too.
      runCatching {
        CastContext.getSharedInstance(this).sessionManager.currentCastSession?.remoteMediaClient?.pause()
      }
      SleepTimer.cancel()
    } else {
      exoPlayer.volume = RadioPlayerController.computeSleepVolumeShare(setting.endsAtMs - now)
    }
  }

  private fun hopFromService(exoPlayer: ExoPlayer, delta: Int) {
    val activeHandler = PlaybackHopBridge.onHopRequest
    if (activeHandler != null) {
      hopAwaitingLive = null
      mainHandler.post { activeHandler(delta) }
      return
    }
    // Fallback when UI was swiped away: walk the saved queue, or the cached catalog without one.
    val queue = LibraryStore(this).loadQueue().takeIf { it.size > 1 }
      ?: StampStore(this).loadCachedCatalog()?.stations.orEmpty().filter { it.playableUrl != null }
    val station = stepInQueue(queue, exoPlayer.currentMediaItem?.mediaId, delta) ?: return
    if (station.playableUrl == null) return
    hopAwaitingLive = station
    val item = playerItem(station)

    exoPlayer.volume = 1f
    exoPlayer.setMediaItem(item)
    exoPlayer.prepare()
    exoPlayer.play()
    // Put a running fade back on the new station at once, not on the next tick.
    enforceSleepTimer(exoPlayer)
  }

  private fun isOwnController(controller: MediaSession.ControllerInfo): Boolean =
    controller.uid == Process.myUid() && controller.packageName == packageName

  private fun canConnect(controller: MediaSession.ControllerInfo): Boolean {
    if (isOwnController(controller) || controller.uid == Process.SYSTEM_UID || controller.isTrusted) return true
    if (controller.uid < 0) return false
    val callerPackage = controller.packageName
    val signer = GOOGLE_MEDIA_SIGNERS[callerPackage] ?: return false
    return try {
      packageManager.getPackageUid(callerPackage, 0) == controller.uid &&
        hasMediaSigningCertificate(callerPackage, signer)
    } catch (_: PackageManager.NameNotFoundException) {
      false
    }
  }

  @Suppress("DEPRECATION")
  private fun hasMediaSigningCertificate(callerPackage: String, signer: ByteArray): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      packageManager.hasSigningCertificate(callerPackage, signer, PackageManager.CERT_INPUT_SHA256)
    } else {
      val signature = packageManager.getPackageInfo(callerPackage, PackageManager.GET_SIGNATURES)
        .signatures?.singleOrNull()
      signature != null && MessageDigest.getInstance("SHA-256").digest(signature.toByteArray()).contentEquals(signer)
    }

  override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? {
    // Media3 opens the legacy browser binder with an anonymous placeholder. Its actual controller
    // still has to pass onConnect before it receives library commands.
    val legacyBootstrap = controllerInfo.uid == -1 &&
      controllerInfo.controllerVersion == MediaSession.ControllerInfo.LEGACY_CONTROLLER_VERSION &&
      controllerInfo.packageName == MediaSession.ControllerInfo.LEGACY_CONTROLLER_PACKAGE_NAME
    return mediaSession.takeIf { legacyBootstrap || canConnect(controllerInfo) }
  }

  override fun onTaskRemoved(rootIntent: Intent?) {
    val player = mediaSession?.player
    if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
      stopSelf()
    }
  }

  override fun onDestroy() {
    sleepWatchJob?.cancel()
    browseExecutor.shutdownNow()
    SleepTimer.cancel()
    mediaSession?.run {
      player.release()
      release()
      mediaSession = null
    }
    super.onDestroy()
  }
}

internal fun stationMediaMetadata(context: Context, station: Station): MediaMetadata =
  MediaMetadata.Builder()
    .setTitle(station.name)
    .setSubtitle(station.placeLabel)
    .setAlbumTitle("Elsewhere")
    .setStation(station.name)
    .setArtworkUri(stationArtworkUri(context, station.favicon))
    .build()

internal fun stationArtworkUri(context: Context, favicon: String): Uri {
  return Uri.parse("android.resource://${context.packageName}/${R.drawable.elsewhere_seal}")
}
