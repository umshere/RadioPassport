package com.elsewheremusic.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.ui.ActiveOverlay
import com.elsewheremusic.app.ui.ElsewhereViewModel
import com.elsewheremusic.app.ui.screens.ElsewhereApp
import com.elsewheremusic.app.ui.theme.ElsewhereTheme

class MainActivity : AppCompatActivity() {
  private val viewModel: ElsewhereViewModel by viewModels()

  private val requestNotificationsPermission = registerForActivityResult(
    ActivityResultContracts.RequestPermission(),
  ) { /* Notification permission is optional; playback continues regardless. */ }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val granted = ContextCompat.checkSelfPermission(
        this,
        Manifest.permission.POST_NOTIFICATIONS,
      ) == PackageManager.PERMISSION_GRANTED
      if (!granted) {
        requestNotificationsPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
      }
    }

    dispatchLaunchIntent(intent, restoredInstance = savedInstanceState != null)

    setContent {
      val uiState by viewModel.uiState.collectAsStateWithLifecycle()
      val roomState by viewModel.roomState.collectAsStateWithLifecycle()

      LaunchedEffect(uiState.isDarkAtmosphere) {
        if (uiState.isDarkAtmosphere) {
          enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
          )
        } else {
          enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
              android.graphics.Color.TRANSPARENT,
              android.graphics.Color.TRANSPARENT,
            ),
            navigationBarStyle = SystemBarStyle.light(
              android.graphics.Color.TRANSPARENT,
              android.graphics.Color.TRANSPARENT,
            ),
          )
        }
      }

      BackHandler(enabled = uiState.tourStep != null || uiState.activeOverlay != ActiveOverlay.NONE) {
        if (uiState.tourStep != null) {
          viewModel.dismissTour()
        } else {
          viewModel.closeOverlay()
        }
      }

      ElsewhereTheme(darkTheme = uiState.isDarkAtmosphere) {
        Surface(
          modifier = Modifier.fillMaxSize(),
          color = MaterialTheme.colorScheme.background,
        ) {
          ElsewhereApp(
            uiState = uiState,
            roomState = roomState,
            onSearchQueryChange = viewModel::onSearchQueryChange,
            onToggleHour = viewModel::toggleHour,
            onSelectCountry = viewModel::selectCountry,
            onSelectCountryLanguage = viewModel::selectCountryLanguage,
            onSelectCountryState = viewModel::selectCountryState,
            onOpenOverlay = viewModel::openOverlay,
            onCloseOverlay = viewModel::closeOverlay,
            onTuneStation = viewModel::tune,
            onTogglePlayPause = viewModel::togglePlayPause,
            onStopPlayback = viewModel::stopPlayback,
            onRetryPlayback = viewModel::retryCurrentStation,
            onTryNextStation = viewModel::tryNextNearbyLiveStation,
            onToggleStamp = viewModel::toggleStamp,
            onToggleAtmosphere = viewModel::toggleAtmosphere,
            onDealFreshBoard = viewModel::dealFreshBoard,
            onSurpriseMe = viewModel::surpriseMe,
            onRefresh = viewModel::refreshCatalog,
            onAskKeeper = viewModel::askKeeper,
            onAnotherPostcard = viewModel::loadAnotherPostcard,
            onShareTicket = ::shareStationTicket,
            onHopStation = viewModel::hopStation,
            onStartSleepTimer = viewModel::startSleepTimer,
            onCancelSleepTimer = viewModel::cancelSleepTimer,
            onDismissStampToast = viewModel::dismissStampToast,
            onOpenArtist = { id -> viewModel.openArtist(id, autoPlay = true) },
            onOpenGenre = viewModel::openGenre,
            onStartTour = viewModel::startTour,
            onNextTourStep = viewModel::nextTourStep,
            onPrevTourStep = viewModel::prevTourStep,
            onDismissTour = viewModel::dismissTour,
            onPokeKeeper = viewModel::pokeKeeper,
            onDismissMurmur = viewModel::dismissMurmur,
            onToggleKeeperHush = viewModel::toggleKeeperHush,
            onOpenCastPicker = { viewModel.openCastPicker(this@MainActivity) },
          )
        }
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    dispatchLaunchIntent(intent, restoredInstance = false)
  }

  /** Shortcut intents replay on rotation. Run them once, on the original delivery. Web links stay on the deep-link path. */
  private fun dispatchLaunchIntent(intent: Intent?, restoredInstance: Boolean) {
    val extra = intent?.getStringExtra(LauncherShortcut.EXTRA_KEY)
    val dataString = intent?.dataString
    val shortcut = launcherShortcutToRun(dataString, extra, restoredInstance)
    if (shortcut != null) {
      viewModel.handleLauncherShortcut(shortcut)
      intent?.removeExtra(LauncherShortcut.EXTRA_KEY)
      intent?.data = null
      return
    }
    if (parseLauncherShortcut(dataString, extra) != null) return
    viewModel.handleDeepLinkUri(dataString)
  }

  private fun shareStationTicket(station: Station) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
      type = "text/plain"
      putExtra(Intent.EXTRA_SUBJECT, "Elsewhere — ${station.primaryCity}")
      putExtra(Intent.EXTRA_TEXT, station.ticketShareText())
    }
    startActivity(Intent.createChooser(sendIntent, "Send a ticket"))
  }
}
