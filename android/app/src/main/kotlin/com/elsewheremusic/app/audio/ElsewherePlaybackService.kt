package com.elsewheremusic.app.audio

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.elsewheremusic.app.MainActivity
import com.elsewheremusic.app.data.LibraryStore
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.data.StampStore
import com.google.android.gms.cast.framework.CastContext

class ElsewherePlaybackService : MediaSessionService() {
  private var mediaSession: MediaSession? = null
  private val mainHandler = Handler(Looper.getMainLooper())

  /** A station hopped to from the notification; it joins history only once it actually plays. */
  private var hopAwaitingLive: Station? = null

  private var sleepTick: Runnable? = null

  @OptIn(UnstableApi::class)
  override fun onCreate() {
    super.onCreate()
    val exoPlayer = ExoPlayer.Builder(this)
      .setAudioAttributes(
        AudioAttributes.Builder()
          .setUsage(C.USAGE_MEDIA)
          .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
          .build(),
        true,
      )
      .setHandleAudioBecomingNoisy(true)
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

    sleepTick = object : Runnable {
      override fun run() {
        enforceSleepTimer(exoPlayer)
        mainHandler.postDelayed(this, 1_000L)
      }
    }.also(mainHandler::post)

    mediaSession = MediaSession.Builder(this, hoppingPlayer)
      .setSessionActivity(sessionActivity)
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
    // Fallback when UI was swiped away: hop directly using the cached catalog on disk.
    val stations = StampStore(this)
      .loadCachedCatalog()
      ?.stations
      ?.filter { it.playableUrl != null }
      .orEmpty()
    if (stations.isEmpty()) return
    val currentId = exoPlayer.currentMediaItem?.mediaId
    val idx = stations.indexOfFirst { it.uuid == currentId }
    val nextIdx = if (idx == -1) 0 else ((idx + delta) % stations.size + stations.size) % stations.size
    val station = stations[nextIdx]
    val streamUrl = station.playableUrl ?: return
    hopAwaitingLive = station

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
      .build()

    exoPlayer.volume = 1f
    exoPlayer.setMediaItem(item)
    exoPlayer.prepare()
    exoPlayer.play()
    // Put a running fade back on the new station at once, not on the next tick.
    enforceSleepTimer(exoPlayer)
  }

  override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

  override fun onTaskRemoved(rootIntent: Intent?) {
    val player = mediaSession?.player
    if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
      stopSelf()
    }
  }

  override fun onDestroy() {
    sleepTick?.let(mainHandler::removeCallbacks)
    SleepTimer.cancel()
    mediaSession?.run {
      player.release()
      release()
      mediaSession = null
    }
    super.onDestroy()
  }
}
