package com.elsewheremusic.app.update

import android.content.Context
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

internal fun shouldOfferFlexibleUpdate(
  availability: Int,
  flexibleAllowed: Boolean,
  alreadyPrompted: Boolean,
): Boolean =
  !alreadyPrompted && availability == UpdateAvailability.UPDATE_AVAILABLE && flexibleAllowed

internal fun isUpdateReadyToInstall(installStatus: Int): Boolean =
  installStatus == InstallStatus.DOWNLOADED

/**
 * Checks Google Play for a newer Elsewhere release and downloads it quietly in the background
 * (Flexible mode) while radio playback continues uninterrupted. All Play Core calls are guarded
 * so sideloaded, preview, or Play-less installs silently no-op.
 */
class InAppUpdateController(context: Context) {
  private val appUpdateManager: AppUpdateManager? = runCatching {
    AppUpdateManagerFactory.create(context.applicationContext)
  }.getOrNull()

  private val _updateReadyToInstall = MutableStateFlow(false)
  val updateReadyToInstall: StateFlow<Boolean> = _updateReadyToInstall.asStateFlow()

  private var promptedThisSession = false
  private var registered = false

  private val installListener = InstallStateUpdatedListener { state ->
    if (isUpdateReadyToInstall(state.installStatus())) {
      _updateReadyToInstall.value = true
    }
  }

  fun register() {
    val manager = appUpdateManager ?: return
    if (registered) return
    runCatching {
      manager.registerListener(installListener)
      registered = true
    }
  }

  fun unregister() {
    val manager = appUpdateManager ?: return
    if (!registered) return
    runCatching {
      manager.unregisterListener(installListener)
    }
    registered = false
  }

  fun checkAndPrompt(launcher: ActivityResultLauncher<IntentSenderRequest>) {
    val manager = appUpdateManager ?: return
    runCatching {
      manager.appUpdateInfo.addOnSuccessListener { info ->
        if (isUpdateReadyToInstall(info.installStatus())) {
          _updateReadyToInstall.value = true
          return@addOnSuccessListener
        }
        val shouldPrompt = shouldOfferFlexibleUpdate(
          availability = info.updateAvailability(),
          flexibleAllowed = info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE),
          alreadyPrompted = promptedThisSession,
        )
        if (!shouldPrompt) return@addOnSuccessListener
        promptedThisSession = true
        runCatching {
          manager.startUpdateFlowForResult(
            info,
            launcher,
            AppUpdateOptions.newBuilder(AppUpdateType.FLEXIBLE).build(),
          )
        }
      }
    }
  }

  fun checkIfDownloaded() {
    val manager = appUpdateManager ?: return
    runCatching {
      manager.appUpdateInfo.addOnSuccessListener { info ->
        if (isUpdateReadyToInstall(info.installStatus())) {
          _updateReadyToInstall.value = true
        }
      }
    }
  }

  fun completeUpdate() {
    _updateReadyToInstall.value = false
    runCatching { appUpdateManager?.completeUpdate() }
  }

  fun dismissBanner() {
    _updateReadyToInstall.value = false
  }
}
