package com.elsewheremusic.app

import android.Manifest
import android.app.SearchManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.data.listenRoomShareText
import com.elsewheremusic.app.ui.ElsewhereViewModel
import com.elsewheremusic.app.ui.night.KeeperJourneyActions
import com.elsewheremusic.app.ui.night.LaunchShaderOverlay
import com.elsewheremusic.app.ui.night.LaunchShaderSession
import com.elsewheremusic.app.ui.night.shouldShowFirstLaunchShader
import com.elsewheremusic.app.ui.screens.ElsewhereApp
import com.elsewheremusic.app.ui.theme.ElsewhereTheme
import com.elsewheremusic.app.update.InAppUpdateController

class MainActivity : AppCompatActivity() {
  private val viewModel: ElsewhereViewModel by viewModels()
  private lateinit var inAppUpdateController: InAppUpdateController
  private var notificationPromptAttempted = false

  private val requestNotificationsPermission = registerForActivityResult(
    ActivityResultContracts.RequestPermission(),
  ) { /* Notification permission is optional; playback continues regardless. */ }

  private val appUpdateLauncher = registerForActivityResult(
    ActivityResultContracts.StartIntentSenderForResult(),
  ) { /* InstallStateUpdatedListener handles download completion. */ }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    inAppUpdateController = InAppUpdateController(this)
    inAppUpdateController.register()
    inAppUpdateController.checkAndPrompt(appUpdateLauncher)

    val handledExternalTarget = dispatchLaunchIntent(intent, restoredInstance = savedInstanceState != null)
    val showLaunchShaderInitially = shouldShowFirstLaunchShader(
      hasSeenLaunchShader = LaunchShaderSession.hasShownInProcess,
      isRestoredInstance = savedInstanceState != null,
      hasShortcutOrDeepLink = handledExternalTarget,
    )

    setContent {
      val uiState by viewModel.uiState.collectAsStateWithLifecycle()
      val roomState by viewModel.roomState.collectAsStateWithLifecycle()
      val updateReadyToInstall by inAppUpdateController.updateReadyToInstall.collectAsStateWithLifecycle()
      val systemIsDark = isSystemInDarkTheme()
      var showLaunchShader by rememberSaveable { mutableStateOf(showLaunchShaderInitially) }
      var mountApp by remember { mutableStateOf(!showLaunchShaderInitially) }
      SideEffect { viewModel.onSystemThemeChanged(systemIsDark) }

      LaunchedEffect(Unit) {
        if (!mountApp) {
          withFrameNanos {}
          mountApp = true
        }
      }

      LaunchedEffect(showLaunchShader) {
        if (!showLaunchShader && !notificationPromptAttempted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          notificationPromptAttempted = true
          val granted = ContextCompat.checkSelfPermission(
            this@MainActivity,
            Manifest.permission.POST_NOTIFICATIONS,
          ) == PackageManager.PERMISSION_GRANTED
          if (!granted) {
            requestNotificationsPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
          }
        }
      }

      LaunchedEffect(uiState.isDarkAtmosphere, showLaunchShader) {
        if (uiState.isDarkAtmosphere || showLaunchShader) {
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

      ElsewhereTheme(darkTheme = uiState.isDarkAtmosphere) {
        Surface(
          modifier = Modifier.fillMaxSize(),
          color = MaterialTheme.colorScheme.background,
        ) {
          Box(Modifier.fillMaxSize()) {
            if (mountApp) {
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
            onTuneStation = { viewModel.tune(it) },
            onTuneFrom = viewModel::tune,
            onTogglePlayPause = viewModel::togglePlayPause,
            onStopPlayback = viewModel::stopPlayback,
            onRetryPlayback = viewModel::retryCurrentStation,
            onTryNextStation = viewModel::tryNextNearbyLiveStation,
            onToggleKeep = viewModel::toggleKept,
            onToggleAtmosphere = viewModel::toggleAtmosphere,
            onSetThemePreference = viewModel::setThemePreference,
            onDealFreshBoard = viewModel::dealFreshBoard,
            onSurpriseMe = viewModel::surpriseMe,
            onRefresh = viewModel::refreshCatalog,
            onAskKeeper = viewModel::askKeeper,
            onKeeperTryAnother = viewModel::tryAnotherKeeperStation,
            onKeeperBackToPrevious = viewModel::returnFromKeeperMove,
            onAnotherPostcard = viewModel::loadAnotherPostcard,
            onConfirmArtist = viewModel::confirmKeeperArtist,
            onShareTicket = ::shareStationTicket,
            onStartHostRoom = viewModel::startHostRoom,
            onShareRoomInvite = ::shareRoomInvite,
            onLeaveListenRoom = viewModel::leaveListenRoom,
            onAcceptIncomingRoom = viewModel::acceptIncomingRoom,
            onDismissIncomingRoom = viewModel::dismissIncomingRoom,
            onHopStation = viewModel::hopStation,
            onStartSleepTimer = viewModel::startSleepTimer,
            onCancelSleepTimer = viewModel::cancelSleepTimer,
            onDismissStampToast = viewModel::dismissStampToast,
            onAcceptIncomingTicket = viewModel::acceptIncomingTicket,
            onDismissIncomingTicket = viewModel::dismissIncomingTicket,
            onOpenArtist = { id -> viewModel.openArtist(id, autoPlay = false) },
            onOpenGenre = viewModel::openGenre,
            onOpenLocalSound = viewModel::openLocalSound,
            onStartTour = viewModel::startTour,
            onNextTourStep = viewModel::nextTourStep,
            onPrevTourStep = viewModel::prevTourStep,
            onDismissTour = viewModel::dismissTour,
            onPokeKeeper = viewModel::pokeKeeper,
            onDismissMurmur = viewModel::dismissMurmur,
            onToggleKeeperHush = viewModel::toggleKeeperHush,
            onOpenCastPicker = { viewModel.openCastPicker(this@MainActivity) },
            updateReadyToInstall = updateReadyToInstall,
            onCompleteAppUpdate = inAppUpdateController::completeUpdate,
            onDismissAppUpdate = inAppUpdateController::dismissBanner,
            keeperJourney = KeeperJourneyActions(
              onVisit = viewModel::onKeeperVisit,
              onOfferVisibility = viewModel::onKeeperOfferVisibility,
              onSurfaceBlocked = viewModel::onKeeperSurfaceBlocked,
              onInputFocused = viewModel::onKeeperInputFocused,
              onCarSurface = viewModel::onKeeperCarSurface,
              onDismissOffer = viewModel::onKeeperDismissOffer,
              onOpenTicket = viewModel::onKeeperOpenTicket,
              onStay = viewModel::onKeeperStay,
              onBack = viewModel::onKeeperBack,
              onChoice = viewModel::onKeeperChoice,
              onClarify = viewModel::onKeeperClarify,
              onSwitch = viewModel::onSwitch,
                onReturn = viewModel::onReturn,
                onRetry = viewModel::onRetry,
              ),
            )
            }
            if (showLaunchShader) {
              LaunchShaderOverlay(
                onFinished = {
                  LaunchShaderSession.hasShownInProcess = true
                  showLaunchShader = false
                },
              )
            }
          }
        }
      }
    }
  }

  override fun onStart() {
    super.onStart()
    viewModel.onAppForeground(true)
  }

  override fun onStop() {
    viewModel.onAppForeground(false)
    super.onStop()
  }

  override fun onResume() {
    super.onResume()
    if (BuildConfig.KEEPER_JOURNEY) viewModel.onKeeperForeground(true)
    if (::inAppUpdateController.isInitialized) inAppUpdateController.checkIfDownloaded()
  }

  override fun onDestroy() {
    if (::inAppUpdateController.isInitialized) inAppUpdateController.unregister()
    super.onDestroy()
  }

  override fun onPause() {
    if (BuildConfig.KEEPER_JOURNEY) viewModel.onKeeperForeground(false)
    super.onPause()
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    dispatchLaunchIntent(intent, restoredInstance = false)
  }

  /**
   * Shortcuts arrive only through [LauncherShortcutHandoff], never from this activity's own intent:
   * MainActivity is exported, so shortcut-looking data or extras here are ignored.
   */
  private fun dispatchLaunchIntent(intent: Intent?, restoredInstance: Boolean): Boolean {
    val shortcut = LauncherShortcutHandoff.take()
    if (shortcut != null) {
      viewModel.handleLauncherShortcut(shortcut)
      return true
    }
    val launchedFromHistory = (intent?.flags ?: 0) and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
    if (!shouldHandleWebDeepLink(restoredInstance, launchedFromHistory)) return false
    // The platform's "play this on that app" request, which assistants send to a media app.
    if (intent?.action == MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH) {
      viewModel.playFromVoice(intent.getStringExtra(SearchManager.QUERY).orEmpty())
      return true
    }
    return intent?.action == Intent.ACTION_VIEW && viewModel.handleDeepLinkUri(intent.dataString)
  }

  private fun shareStationTicket(station: Station) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
      type = "text/plain"
      putExtra(Intent.EXTRA_SUBJECT, "Elsewhere — ${station.primaryCity}")
      putExtra(Intent.EXTRA_TEXT, station.ticketShareText())
    }
    startActivity(Intent.createChooser(sendIntent, "Send a ticket"))
  }

  private fun shareRoomInvite(code: String, station: Station) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
      type = "text/plain"
      putExtra(Intent.EXTRA_SUBJECT, "Listen together — ${station.primaryCity}")
      putExtra(Intent.EXTRA_TEXT, listenRoomShareText(code, station))
    }
    startActivity(Intent.createChooser(sendIntent, "Invite to your room"))
  }
}
