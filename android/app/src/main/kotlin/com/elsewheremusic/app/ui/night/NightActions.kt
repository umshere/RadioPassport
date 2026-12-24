package com.elsewheremusic.app.ui.night

import com.elsewheremusic.app.data.HourBucket
import com.elsewheremusic.app.data.KeeperJourneyIntent
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.data.ThemePreference
import com.elsewheremusic.app.ui.ActiveOverlay

data class KeeperJourneyActions(
  val onVisit: (Boolean) -> Unit = {},
  val onSurfaceBlocked: (Boolean) -> Unit = {},
  val onInputFocused: (Boolean) -> Unit = {},
  val onCarSurface: (Boolean) -> Unit = {},
  val onDismissOffer: () -> Unit = {},
  val onOpenTicket: () -> Unit = {},
  val onStay: () -> Unit = {},
  val onBack: () -> Unit = {},
  val onChoice: (KeeperJourneyIntent) -> Unit = {},
  val onClarify: (String) -> Unit = {},
  val onSwitch: (Station) -> Unit = {},
  val onReturn: () -> Unit = {},
  val onRetry: () -> Unit = {},
  val onOfferVisibility: (Float) -> Unit = {},
)

data class NightActions(
  val onSearchQueryChange: (String) -> Unit = {},
  val onToggleHour: (HourBucket) -> Unit = {},
  val onSelectCountry: (String?) -> Unit = {},
  val onOpenOverlay: (ActiveOverlay) -> Unit = {},
  val onCloseOverlay: () -> Unit = {},
  val onTuneStation: (Station) -> Unit = {},
  /** A tap inside a list: that list becomes what Next and Previous walk. */
  val onTuneFrom: (Station, List<Station>) -> Unit = { _, _ -> },
  val onOpenSwipePlayer: () -> Unit = {},
  val onTogglePlayPause: () -> Unit = {},
  val onStopPlayback: () -> Unit = {},
  val onToggleKeep: (Station) -> Unit = {},
  val onToggleAtmosphere: () -> Unit = {},
  val onSetThemePreference: (ThemePreference) -> Unit = {},
  val onDealFreshBoard: () -> Unit = {},
  val onSurpriseMe: () -> Unit = {},
  val onRefresh: () -> Unit = {},
  val onAskKeeper: (String) -> Unit = {},
  val onAnotherPostcard: () -> Unit = {},
  val onConfirmArtist: (String) -> Unit = {},
  val onShareTicket: (Station) -> Unit = {},
  val onStartHostRoom: (Station?) -> Unit = {},
  val onShareRoomInvite: (String, Station) -> Unit = { _, _ -> },
  val onLeaveListenRoom: () -> Unit = {},
  val onAcceptIncomingRoom: () -> Unit = {},
  val onDismissIncomingRoom: () -> Unit = {},
  val onHopStation: (Int) -> Unit = {},
  val onStartSleepTimer: (Int) -> Unit = {},
  val onCancelSleepTimer: () -> Unit = {},
  val onDismissStampToast: () -> Unit = {},
  val onAcceptIncomingTicket: () -> Unit = {},
  val onDismissIncomingTicket: () -> Unit = {},
  val onOpenArtist: (String) -> Unit = {},
  val onOpenGenre: (String) -> Unit = {},
  val onStartTour: () -> Unit = {},
  val onNextTourStep: () -> Unit = {},
  val onPrevTourStep: () -> Unit = {},
  val onDismissTour: () -> Unit = {},
  val onPokeKeeper: () -> Unit = {},
  val onDismissMurmur: () -> Unit = {},
  val onToggleKeeperHush: () -> Unit = {},
  val onOpenCastPicker: () -> Unit = {},
  val onSelectCountryLanguage: (String?) -> Unit = {},
  val onSelectCountryState: (String?) -> Unit = {},
  val onRetryPlayback: () -> Unit = {},
  val onTryNextStation: () -> Unit = {},
  val keeperJourney: KeeperJourneyActions = KeeperJourneyActions(),
)
