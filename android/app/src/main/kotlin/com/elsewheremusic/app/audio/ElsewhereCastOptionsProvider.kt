package com.elsewheremusic.app.audio

import android.content.Context
import com.elsewheremusic.app.MainActivity
import com.elsewheremusic.app.R
import com.google.android.gms.cast.framework.CastOptions
import com.google.android.gms.cast.framework.OptionsProvider
import com.google.android.gms.cast.framework.SessionProvider
import com.google.android.gms.cast.framework.media.CastMediaOptions
import com.google.android.gms.cast.framework.media.MediaIntentReceiver
import com.google.android.gms.cast.framework.media.NotificationOptions

class ElsewhereCastOptionsProvider : OptionsProvider {
  override fun getCastOptions(context: Context): CastOptions {
    val notificationOptions = NotificationOptions.Builder()
      .setActions(
        listOf(
          MediaIntentReceiver.ACTION_TOGGLE_PLAYBACK,
          MediaIntentReceiver.ACTION_STOP_CASTING,
        ),
        intArrayOf(0, 1),
      )
      .setSmallIconDrawableResId(R.drawable.ic_notification_elsewhere)
      .setTargetActivityClassName(MainActivity::class.java.name)
      .build()

    val mediaOptions = CastMediaOptions.Builder()
      .setNotificationOptions(notificationOptions)
      .build()

    return CastOptions.Builder()
      .setReceiverApplicationId("CC1AD845")
      .setCastMediaOptions(mediaOptions)
      .setStopReceiverApplicationWhenEndingSession(true)
      .build()
  }

  override fun getAdditionalSessionProviders(context: Context): List<SessionProvider>? = null
}
