package com.elsewheremusic.app.audio

import android.content.Context
import com.google.android.gms.cast.framework.CastOptions
import com.google.android.gms.cast.framework.OptionsProvider
import com.google.android.gms.cast.framework.SessionProvider

class ElsewhereCastOptionsProvider : OptionsProvider {
  override fun getCastOptions(context: Context): CastOptions =
    CastOptions.Builder()
      .setReceiverApplicationId("CC1AD845")
      .build()

  override fun getAdditionalSessionProviders(context: Context): List<SessionProvider>? = null
}
