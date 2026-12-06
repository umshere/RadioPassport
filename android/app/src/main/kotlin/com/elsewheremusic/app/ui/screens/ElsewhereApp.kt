package com.elsewheremusic.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elsewheremusic.app.R
import com.elsewheremusic.app.audio.RadioPlayerController
import com.elsewheremusic.app.audio.RoomState
import com.elsewheremusic.app.audio.SignalState
import com.elsewheremusic.app.data.CountryItem
import com.elsewheremusic.app.data.HourBucket
import com.elsewheremusic.app.data.StampedStationRecord
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.ui.ActiveOverlay
import com.elsewheremusic.app.ui.HallUiState
import com.elsewheremusic.app.ui.KeeperExchange
import com.elsewheremusic.app.ui.KeeperPostcard
import com.elsewheremusic.app.ui.StampToast
import com.elsewheremusic.app.ui.components.CompactHourRail
import com.elsewheremusic.app.ui.components.ElsewhereSeal
import com.elsewheremusic.app.ui.components.ElsewhereSky
import com.elsewheremusic.app.ui.components.FlipBoard
import com.elsewheremusic.app.ui.components.RoomLightOverlay
import com.elsewheremusic.app.ui.components.StampCountdownRing
import com.elsewheremusic.app.ui.components.StampPlayDisc
import com.elsewheremusic.app.ui.components.StationPlate
import com.elsewheremusic.app.ui.theme.AzeretMonoFamily
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors
import com.elsewheremusic.app.ui.theme.NewsreaderFamily
import com.elsewheremusic.app.ui.theme.SchibstedGroteskFamily
import kotlin.math.abs

@Composable
fun ElsewhereApp(
  uiState: HallUiState,
  roomState: RoomState,
  onSearchQueryChange: (String) -> Unit,
  onToggleHour: (HourBucket) -> Unit,
  onSelectCountry: (String?) -> Unit,
  onOpenOverlay: (ActiveOverlay) -> Unit,
  onCloseOverlay: () -> Unit,
  onTuneStation: (Station) -> Unit,
  onTogglePlayPause: () -> Unit,
  onStopPlayback: () -> Unit,
  onToggleStamp: (Station) -> Unit,
  onToggleAtmosphere: () -> Unit,
  onDealFreshBoard: () -> Unit,
  onSurpriseMe: () -> Unit,
  onRefresh: () -> Unit,
  onAskKeeper: (String) -> Unit,
  onAnotherPostcard: () -> Unit,
  onShareTicket: (Station) -> Unit,
  onHopStation: (Int) -> Unit,
  onStartSleepTimer: (Int) -> Unit,
  onCancelSleepTimer: () -> Unit,
  onDismissStampToast: () -> Unit,
) {
  val ew = LocalElsewhereColors.current
  val activeStation = roomState.station
  val haptic = LocalHapticFeedback.current
  val activeSkyHour = uiState.selectedHour ?: (activeStation ?: uiState.arrivalStation)?.solarSky()?.bucket

  LaunchedEffect(uiState.stampToast?.id) {
    if (uiState.stampToast != null) {
      haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(ew.ink),
  ) {
    SiteBar(
      stampCount = uiState.stampedIds.size,
      activeOverlay = uiState.activeOverlay,
      onLogoClick = onCloseOverlay,
      onOpenAtlas = {
        if (uiState.activeOverlay == ActiveOverlay.ATLAS) onCloseOverlay()
        else onOpenOverlay(ActiveOverlay.ATLAS)
      },
      onOpenPassport = {
        if (uiState.activeOverlay == ActiveOverlay.PASSPORT) onCloseOverlay()
        else onOpenOverlay(ActiveOverlay.PASSPORT)
      },
    )

    Box(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .background(ew.ink),
    ) {
      DeparturesHall(
        uiState = uiState,
        roomState = roomState,
        onSearchQueryChange = onSearchQueryChange,
        onToggleHour = onToggleHour,
        onClearCountry = { onSelectCountry(null) },
        onOpenAtlas = { onOpenOverlay(ActiveOverlay.ATLAS) },
        onOpenDesk = { onOpenOverlay(ActiveOverlay.DESK) },
        onTuneStation = onTuneStation,
        onToggleStamp = onToggleStamp,
        onToggleAtmosphere = onToggleAtmosphere,
        onDealFreshBoard = onDealFreshBoard,
        onSurpriseMe = onSurpriseMe,
        onRefresh = onRefresh,
      )

      // Room's light: subtle hour-tinted foliage flecks across the active viewport
      RoomLightOverlay(hour = activeSkyHour)

      when (uiState.activeOverlay) {
        ActiveOverlay.DESK -> {
          if (activeStation != null) {
            DeskOverlay(
              roomState = roomState,
              isStamped = activeStation.uuid in uiState.stampedIds,
              keeperPostcard = uiState.keeperPostcard,
              isLoadingPostcard = uiState.isLoadingPostcard,
              keeperHistory = uiState.keeperHistory,
              isAskingKeeper = uiState.isAskingKeeper,
              onClose = onCloseOverlay,
              onTogglePlayPause = onTogglePlayPause,
              onStop = onStopPlayback,
              onToggleStamp = { onToggleStamp(activeStation) },
              onShareTicket = { onShareTicket(activeStation) },
              onAnotherPostcard = onAnotherPostcard,
              onAskKeeper = onAskKeeper,
            )
          }
        }
        ActiveOverlay.ATLAS -> {
          AtlasOverlay(
            countries = uiState.countries,
            selectedCountry = uiState.selectedCountry,
            isLoading = uiState.isLoading,
            onSelectCountry = onSelectCountry,
            onClose = onCloseOverlay,
          )
        }
        ActiveOverlay.PASSPORT -> {
          PassportOverlay(
            stampedRecords = uiState.resolvedPassportRecords,
            activeStationId = activeStation?.uuid,
            onTuneStation = { station ->
              onTuneStation(station)
              onCloseOverlay()
            },
            onToggleStamp = onToggleStamp,
            onClose = onCloseOverlay,
          )
        }
        ActiveOverlay.NONE -> Unit
      }

      // Fresh Stamp Toast (.rp-toast)
      val toast = uiState.stampToast
      if (toast != null) {
        FreshStampToast(
          toast = toast,
          onClick = {
            onDismissStampToast()
            onOpenOverlay(ActiveOverlay.PASSPORT)
          },
          modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(16.dp),
        )
      }
    }

    if (activeStation != null) {
      PlayerDock(
        roomState = roomState,
        isStamped = activeStation.uuid in uiState.stampedIds,
        onTogglePlayPause = onTogglePlayPause,
        onToggleStamp = { onToggleStamp(activeStation) },
        onHopStation = onHopStation,
        onStartSleepTimer = onStartSleepTimer,
        onCancelSleepTimer = onCancelSleepTimer,
        onOpenPassport = { onOpenOverlay(ActiveOverlay.PASSPORT) },
        onOpenDesk = {
          if (uiState.activeOverlay == ActiveOverlay.DESK) onCloseOverlay()
          else onOpenOverlay(ActiveOverlay.DESK)
        },
      )
    } else {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .background(ew.ink)
          .navigationBarsPadding(),
      )
    }
  }
}

@Composable
private fun SiteBar(
  stampCount: Int,
  activeOverlay: ActiveOverlay,
  onLogoClick: () -> Unit,
  onOpenAtlas: () -> Unit,
  onOpenPassport: () -> Unit,
) {
  val ew = LocalElsewhereColors.current
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .background(ew.ink)
      .statusBarsPadding(),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(52.dp)
        .padding(horizontal = 16.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        modifier = Modifier.clickable(onClick = onLogoClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        ElsewhereSeal(size = 20.dp)
        Text(
          text = "ELSEWHERE",
          fontFamily = AzeretMonoFamily,
          fontSize = 12.sp,
          fontWeight = FontWeight.Medium,
          letterSpacing = 2.4.sp,
          color = ew.foil,
        )
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Box(
          modifier = Modifier
            .border(1.dp, if (activeOverlay == ActiveOverlay.ATLAS) ew.foil else ew.rule)
            .background(if (activeOverlay == ActiveOverlay.ATLAS) ew.foilWash else ew.ink)
            .clickable(onClick = onOpenAtlas)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        ) {
          Text(
            text = "ATLAS",
            style = MaterialTheme.typography.labelSmall,
            color = if (activeOverlay == ActiveOverlay.ATLAS) ew.foil else ew.dust,
          )
        }

        val countLabel = String.format("%02d", stampCount)
        Box(
          modifier = Modifier
            .border(1.dp, if (activeOverlay == ActiveOverlay.PASSPORT) ew.foil else ew.foilLine)
            .background(if (activeOverlay == ActiveOverlay.PASSPORT) ew.foilWash else ew.ink)
            .clickable(onClick = onOpenPassport)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        ) {
          Text(
            text = "PASSPORT · $countLabel",
            style = MaterialTheme.typography.labelSmall,
            color = ew.foil,
          )
        }
      }
    }
    HorizontalDivider(thickness = 1.dp, color = ew.rule)
  }
}

@Composable
private fun DeparturesHall(
  uiState: HallUiState,
  roomState: RoomState,
  onSearchQueryChange: (String) -> Unit,
  onToggleHour: (HourBucket) -> Unit,
  onClearCountry: () -> Unit,
  onOpenAtlas: () -> Unit,
  onOpenDesk: () -> Unit,
  onTuneStation: (Station) -> Unit,
  onToggleStamp: (Station) -> Unit,
  onToggleAtmosphere: () -> Unit,
  onDealFreshBoard: () -> Unit,
  onSurpriseMe: () -> Unit,
  onRefresh: () -> Unit,
) {
  val ew = LocalElsewhereColors.current
  val visible = uiState.visibleStations
  val activeId = roomState.station?.uuid

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val isBookSpread = maxWidth >= 680.dp && maxHeight >= 500.dp

    if (isBookSpread) {
      Row(modifier = Modifier.fillMaxSize()) {
        // Left page · Tuning desk
        Column(
          modifier = Modifier
            .weight(0.45f)
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 8.dp),
        ) {
          ElsewhereSky(
            station = uiState.arrivalStation,
            roomState = roomState,
            searchQuery = uiState.searchQuery,
            keeperNotice = uiState.keeperNotice,
            onLand = {
              val target = uiState.arrivalStation ?: visible.firstOrNull()
              if (target != null) onTuneStation(target)
            },
            onOpenDesk = onOpenDesk,
            onSurpriseMe = onSurpriseMe,
            onToggleAtmosphere = onToggleAtmosphere,
          )
          GatesBand(
            uiState = uiState,
            onSearchQueryChange = onSearchQueryChange,
            onToggleHour = onToggleHour,
            onClearCountry = onClearCountry,
            onOpenAtlas = onOpenAtlas,
          )
        }

        VerticalDivider(thickness = 1.dp, color = ew.rule)

        // Right page · Departures
        LazyColumn(
          modifier = Modifier
            .weight(0.55f)
            .fillMaxHeight()
            .padding(horizontal = 8.dp),
          contentPadding = PaddingValues(bottom = 24.dp),
        ) {
          departuresBoardItems(
            uiState = uiState,
            visible = visible,
            activeId = activeId,
            onDealFreshBoard = onDealFreshBoard,
            onRefresh = onRefresh,
            onTuneStation = onTuneStation,
            onToggleStamp = onToggleStamp,
          )
        }
      }
    } else {
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
      ) {
        item(key = "sky") {
          ElsewhereSky(
            station = uiState.arrivalStation,
            roomState = roomState,
            searchQuery = uiState.searchQuery,
            keeperNotice = uiState.keeperNotice,
            onLand = {
              val target = uiState.arrivalStation ?: visible.firstOrNull()
              if (target != null) onTuneStation(target)
            },
            onOpenDesk = onOpenDesk,
            onSurpriseMe = onSurpriseMe,
            onToggleAtmosphere = onToggleAtmosphere,
          )
        }

        item(key = "gates") {
          GatesBand(
            uiState = uiState,
            onSearchQueryChange = onSearchQueryChange,
            onToggleHour = onToggleHour,
            onClearCountry = onClearCountry,
            onOpenAtlas = onOpenAtlas,
          )
        }

        departuresBoardItems(
          uiState = uiState,
          visible = visible,
          activeId = activeId,
          onDealFreshBoard = onDealFreshBoard,
          onRefresh = onRefresh,
          onTuneStation = onTuneStation,
          onToggleStamp = onToggleStamp,
        )
      }
    }
  }
}

@Composable
private fun GatesBand(
  uiState: HallUiState,
  onSearchQueryChange: (String) -> Unit,
  onToggleHour: (HourBucket) -> Unit,
  onClearCountry: () -> Unit,
  onOpenAtlas: () -> Unit,
) {
  val ew = LocalElsewhereColors.current
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .background(ew.ink)
      .padding(horizontal = 16.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      SquareSearchField(
        value = uiState.searchQuery,
        onValueChange = onSearchQueryChange,
        placeholder = "Search places, sounds, stations…",
        isBusy = uiState.isSearching,
        modifier = Modifier.weight(1f),
      )
      Box(
        modifier = Modifier
          .height(48.dp)
          .border(1.dp, ew.foilLine)
          .clickable(onClick = onOpenAtlas)
          .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = "ATLAS →",
          style = MaterialTheme.typography.labelMedium,
          color = ew.bone,
        )
      }
    }

    if (uiState.selectedCountry != null) {
      Row(
        modifier = Modifier
          .border(1.dp, ew.foilLine)
          .background(ew.foilWash)
          .clickable(onClick = onClearCountry)
          .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = uiState.selectedCountry.uppercase(),
          style = MaterialTheme.typography.labelSmall,
          color = ew.foil,
        )
        Text(
          text = "×",
          style = MaterialTheme.typography.labelSmall,
          color = ew.dust,
        )
      }
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(
        text = "CHOOSE AN HOUR",
        style = MaterialTheme.typography.labelSmall,
        color = ew.dust,
      )
      CompactHourRail(
        selectedHour = uiState.selectedHour,
        onToggleHour = onToggleHour,
      )
    }
  }
  HorizontalDivider(thickness = 1.dp, color = ew.rule)
}

private fun LazyListScope.departuresBoardItems(
  uiState: HallUiState,
  visible: List<Station>,
  activeId: String?,
  onDealFreshBoard: () -> Unit,
  onRefresh: () -> Unit,
  onTuneStation: (Station) -> Unit,
  onToggleStamp: (Station) -> Unit,
) {
  item(key = "board_head") {
    val ew = LocalElsewhereColors.current
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        FlipBoard(
          text = "DEPARTURES",
          cellWidth = 14.dp,
          cellHeight = 22.dp,
          fontSize = 13.sp,
          textColor = ew.foil,
          borderColor = ew.rule,
          maxChars = 12,
        )
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Box(
            modifier = Modifier
              .size(7.dp)
              .background(ew.ether),
          )
          Text(
            text = "${visible.size} LIVE NOW",
            style = MaterialTheme.typography.labelSmall,
            color = ew.dust,
          )
        }
        Box(
          modifier = Modifier
            .border(1.dp, ew.rule)
            .clickable(onClick = onDealFreshBoard)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        ) {
          Text(
            text = "FRESH",
            style = MaterialTheme.typography.labelSmall,
            color = ew.dust,
          )
        }
      }
    }
    HorizontalDivider(thickness = 1.dp, color = ew.rule)
  }

  when {
    uiState.isLoading && uiState.catalogStations.isEmpty() -> {
      item(key = "loading") {
        val ew = LocalElsewhereColors.current
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          CircularProgressIndicator(color = ew.foil, strokeWidth = 2.dp)
          Text(
            text = "Checking the departures board…",
            fontFamily = NewsreaderFamily,
            fontStyle = FontStyle.Italic,
            fontSize = 16.sp,
            color = ew.dust,
          )
        }
      }
    }

    uiState.errorMessage != null && uiState.catalogStations.isEmpty() -> {
      item(key = "error") {
        val ew = LocalElsewhereColors.current
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(
            text = uiState.errorMessage,
            fontFamily = NewsreaderFamily,
            fontStyle = FontStyle.Italic,
            fontSize = 17.sp,
            color = ew.bone,
          )
          Box(
            modifier = Modifier
              .border(1.dp, ew.foilLine)
              .clickable(onClick = onRefresh)
              .padding(horizontal = 14.dp, vertical = 10.dp),
          ) {
            Text(
              text = "TRY AGAIN",
              style = MaterialTheme.typography.labelMedium,
              color = ew.foil,
            )
          }
        }
      }
    }

    visible.isEmpty() -> {
      item(key = "empty") {
        val ew = LocalElsewhereColors.current
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = "No departures from this gate.",
            fontFamily = NewsreaderFamily,
            fontStyle = FontStyle.Italic,
            fontSize = 18.sp,
            color = ew.bone,
          )
          Text(
            text = "Clear your hour or search to bring the board back.",
            style = MaterialTheme.typography.bodySmall,
            color = ew.dust,
          )
        }
      }
    }

    else -> {
      items(visible, key = { it.uuid }) { station ->
        DepartureRow(
          station = station,
          isActive = station.uuid == activeId,
          isStamped = station.uuid in uiState.stampedIds,
          onClick = { onTuneStation(station) },
          onToggleStamp = { onToggleStamp(station) },
        )
      }
    }
  }
}

@Composable
private fun DepartureRow(
  station: Station,
  isActive: Boolean,
  isStamped: Boolean,
  onClick: () -> Unit,
  onToggleStamp: () -> Unit,
) {
  val ew = LocalElsewhereColors.current
  val solar = station.solarSky()
  val hourColor = when (solar?.bucket) {
    HourBucket.DAWN -> ew.hourDawn
    HourBucket.MIDDAY -> ew.hourMidday
    HourBucket.DUSK -> ew.hourDusk
    HourBucket.NIGHT -> ew.hourNight
    null -> ew.dust
  }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .background(if (isActive) ew.hide else ew.ink)
      .clickable(onClick = onClick),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 11.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      StationPlate(faviconUrl = station.favicon, size = 44.dp)
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
          text = station.name,
          style = MaterialTheme.typography.titleSmall,
          color = if (isActive) ew.lacquerText else ew.bone,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = station.placeLabel,
          style = MaterialTheme.typography.bodySmall,
          color = ew.dust,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (solar != null) {
        Spacer(modifier = Modifier.width(8.dp))
        FlipBoard(
          text = solar.clock,
          cellWidth = 11.dp,
          cellHeight = 18.dp,
          fontSize = 10.sp,
          textColor = hourColor,
          borderColor = ew.rule,
          tileBg = ew.leather,
          maxChars = 5,
        )
      }
      IconButton(onClick = onToggleStamp) {
        Icon(
          imageVector = if (isStamped) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
          contentDescription = if (isStamped) "Remove stamp" else "Stamp station",
          tint = if (isStamped) ew.lacquer else ew.dust,
          modifier = Modifier.size(18.dp),
        )
      }
    }
    HorizontalDivider(thickness = 1.dp, color = ew.rule)
  }
}

@Composable
private fun FreshStampToast(
  toast: StampToast,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val ew = LocalElsewhereColors.current
  Column(
    modifier = modifier
      .widthIn(min = 240.dp, max = 300.dp)
      .background(ew.leather)
      .border(1.dp, ew.rule)
      .clickable(onClick = onClick),
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(2.dp)
        .background(ew.foil),
    )
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text(
        text = "PASSPORT STAMPED",
        style = MaterialTheme.typography.labelSmall,
        color = ew.foil,
      )
      Text(
        text = toast.city,
        fontFamily = NewsreaderFamily,
        fontStyle = FontStyle.Italic,
        fontSize = 22.sp,
        lineHeight = 24.sp,
        color = ew.bone,
      )
      Text(
        text = "Stamped. ${toast.city} is in your passport now.",
        fontFamily = NewsreaderFamily,
        fontStyle = FontStyle.Italic,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        color = ew.dust,
      )
    }
  }
}

@Composable
private fun PlayerDock(
  roomState: RoomState,
  isStamped: Boolean,
  onTogglePlayPause: () -> Unit,
  onToggleStamp: () -> Unit,
  onHopStation: (Int) -> Unit,
  onStartSleepTimer: (Int) -> Unit,
  onCancelSleepTimer: () -> Unit,
  onOpenPassport: () -> Unit,
  onOpenDesk: () -> Unit,
) {
  val station = roomState.station ?: return
  val ew = LocalElsewhereColors.current
  var deckOpen by rememberSaveable { mutableStateOf(false) }
  val secondsLeft = (60 - roomState.listenSeconds).coerceAtLeast(0)

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .background(ew.leather)
      .navigationBarsPadding(),
  ) {
    HorizontalDivider(thickness = 1.dp, color = ew.foilLine)

    // Expandable Deck (.rp-dock-deck)
    AnimatedVisibility(visible = deckOpen) {
      Column(modifier = Modifier.fillMaxWidth()) {
        // Transport Row: Back / Keep / Play / Next / Passport
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          DockCell(label = "BACK", isOn = false) {
            IconButton(onClick = { onHopStation(-1) }) {
              Icon(
                imageVector = Icons.Default.SkipPrevious,
                contentDescription = "Previous station",
                tint = ew.dust,
                modifier = Modifier.size(24.dp),
              )
            }
          }

          DockCell(label = "KEEP", isOn = isStamped) {
            IconButton(onClick = onToggleStamp) {
              Icon(
                imageVector = if (isStamped) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                contentDescription = if (isStamped) "Remove stamp" else "Keep station",
                tint = if (isStamped) ew.foil else ew.dust,
                modifier = Modifier.size(22.dp),
              )
            }
          }

          DockCell(
            label = if (roomState.signal == SignalState.LIVE) "PAUSE" else "PLAY",
            isOn = roomState.signal == SignalState.LIVE,
          ) {
            Box(
              modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(ew.lacquer)
                .border(1.5.dp, ew.foil, CircleShape)
                .clickable(onClick = onTogglePlayPause),
              contentAlignment = Alignment.Center,
            ) {
              when (roomState.signal) {
                SignalState.BUFFERING -> CircularProgressIndicator(
                  modifier = Modifier.size(20.dp),
                  strokeWidth = 2.dp,
                  color = ew.onLacquer,
                )
                SignalState.LIVE -> Icon(
                  imageVector = Icons.Default.Pause,
                  contentDescription = "Pause",
                  tint = ew.onLacquer,
                  modifier = Modifier.size(24.dp),
                )
                else -> Icon(
                  imageVector = Icons.Default.PlayArrow,
                  contentDescription = "Play",
                  tint = ew.onLacquer,
                  modifier = Modifier.size(26.dp),
                )
              }
            }
          }

          DockCell(label = "NEXT", isOn = false) {
            IconButton(onClick = { onHopStation(+1) }) {
              Icon(
                imageVector = Icons.Default.SkipNext,
                contentDescription = "Next station",
                tint = ew.dust,
                modifier = Modifier.size(24.dp),
              )
            }
          }

          DockCell(label = "PASSPORT", isOn = isStamped) {
            StampCountdownRing(
              isStamped = isStamped,
              stampProgress = roomState.stampProgress,
              secondsLeft = secondsLeft,
              onClick = onOpenPassport,
            )
          }
        }

        HorizontalDivider(thickness = 1.dp, color = ew.rule)

        // Sleep Timer Row
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = if (roomState.sleepMinutesLeft != null) "SLEEP · ${roomState.sleepMinutesLeft}M" else "SLEEP",
            style = MaterialTheme.typography.labelSmall,
            color = if (roomState.sleepMinutesLeft != null) ew.foil else ew.dust,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SleepChip(
              label = "OFF",
              selected = roomState.sleepMinutesSelected == null,
              onClick = onCancelSleepTimer,
            )
            RadioPlayerController.SLEEP_CHOICES.forEach { minutes ->
              SleepChip(
                label = "${minutes}M",
                selected = roomState.sleepMinutesSelected == minutes,
                onClick = { onStartSleepTimer(minutes) },
              )
            }
          }
        }

        HorizontalDivider(thickness = 1.dp, color = ew.rule)
      }
    }

    // Compact Dock Row (with horizontal swipe-to-hop)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .pointerInput(station.uuid) {
          var drag = 0f
          detectHorizontalDragGestures(
            onDragStart = { drag = 0f },
            onHorizontalDrag = { _, delta -> drag += delta },
            onDragEnd = {
              if (abs(drag) > 90f) {
                if (drag < 0f) onHopStation(+1) else onHopStation(-1)
              }
            },
          )
        }
        .padding(horizontal = 16.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(modifier = Modifier.clickable(onClick = onOpenDesk)) {
        StationPlate(faviconUrl = station.favicon, size = 44.dp)
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column(
        modifier = Modifier
          .weight(1f)
          .clickable(onClick = onOpenDesk),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          if (roomState.signal == SignalState.LIVE) {
            Box(
              modifier = Modifier
                .size(6.dp)
                .background(ew.ether),
            )
          }
          Text(
            text = station.name,
            style = MaterialTheme.typography.titleSmall,
            color = ew.bone,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        val telemetry = buildString {
          append(station.primaryCity.uppercase())
          roomState.sleepMinutesLeft?.let { append(" · SLEEP ${it}M") }
        }
        Text(
          text = telemetry,
          style = MaterialTheme.typography.labelSmall,
          color = if (roomState.sleepMinutesLeft != null) ew.foil else ew.dust,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        val trackLine = when {
          roomState.isReconnecting -> "Reconnecting to ${station.primaryCity}…"
          roomState.signal == SignalState.BUFFERING -> "Tuning into ${station.primaryCity}…"
          roomState.signal == SignalState.ERROR -> roomState.errorMessage ?: "Signal lost"
          roomState.signal == SignalState.PAUSED -> "Paused. I’ll keep your place."
          roomState.signal == SignalState.LIVE -> roomState.nowPlayingTitle ?: "Live from ${station.primaryCity}. No track title from this station."
          else -> station.placeLabel
        }
        Text(
          text = trackLine,
          style = MaterialTheme.typography.bodySmall,
          color = if (roomState.signal == SignalState.ERROR) ew.lacquerText else ew.dust,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Spacer(modifier = Modifier.width(8.dp))
      StampPlayDisc(
        signal = roomState.signal,
        isStamped = isStamped,
        stampProgress = roomState.stampProgress,
        onClick = onTogglePlayPause,
      )
      IconButton(onClick = { deckOpen = !deckOpen }) {
        Icon(
          imageVector = if (deckOpen) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,
          contentDescription = if (deckOpen) "Close player controls" else "Open player controls",
          tint = if (deckOpen) ew.foil else ew.dust,
        )
      }
    }
  }
}

@Composable
private fun DockCell(
  label: String,
  isOn: Boolean,
  content: @Composable () -> Unit,
) {
  val ew = LocalElsewhereColors.current
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    content()
    Text(
      text = label,
      fontFamily = AzeretMonoFamily,
      fontSize = 10.sp,
      letterSpacing = 1.2.sp,
      color = if (isOn) ew.foil else ew.dust,
    )
  }
}

@Composable
private fun SleepChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
) {
  val ew = LocalElsewhereColors.current
  Box(
    modifier = Modifier
      .border(1.dp, if (selected) ew.foil else ew.rule)
      .background(if (selected) ew.foilWash else ew.ink)
      .clickable(onClick = onClick)
      .padding(horizontal = 10.dp, vertical = 6.dp),
  ) {
    Text(
      text = label,
      fontFamily = AzeretMonoFamily,
      fontSize = 10.sp,
      letterSpacing = 1.2.sp,
      color = if (selected) ew.foil else ew.dust,
    )
  }
}

@Composable
private fun DeskOverlay(
  roomState: RoomState,
  isStamped: Boolean,
  keeperPostcard: KeeperPostcard?,
  isLoadingPostcard: Boolean,
  keeperHistory: List<KeeperExchange>,
  isAskingKeeper: Boolean,
  onClose: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onStop: () -> Unit,
  onToggleStamp: () -> Unit,
  onShareTicket: () -> Unit,
  onAnotherPostcard: () -> Unit,
  onAskKeeper: (String) -> Unit,
) {
  val station = roomState.station ?: return
  val ew = LocalElsewhereColors.current
  val solar = station.solarSky()
  var questionDraft by remember(station.uuid) { mutableStateOf("") }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(ew.ink)
      .verticalScroll(rememberScrollState())
      .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "THE DESK",
        style = MaterialTheme.typography.labelMedium,
        color = ew.foil,
      )
      Box(
        modifier = Modifier
          .border(1.dp, ew.rule)
          .clickable(onClick = onClose)
          .padding(horizontal = 10.dp, vertical = 7.dp),
      ) {
        Text(
          text = "CLOSE ×",
          style = MaterialTheme.typography.labelSmall,
          color = ew.dust,
        )
      }
    }

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Image(
        painter = painterResource(R.drawable.keeper_listening),
        contentDescription = "The Keeper at the Desk",
        modifier = Modifier.size(64.dp),
        contentScale = ContentScale.Fit,
      )
      Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
          text = "YOU ARE NOT HERE",
          style = MaterialTheme.typography.labelSmall,
          color = ew.foil,
        )
        Text(
          text = if (isStamped) {
            "Stamped. ${station.primaryCity} is in your passport now."
          } else {
            val remaining = (60 - roomState.listenSeconds).coerceAtLeast(1)
            "Stay ${remaining}s more and I’ll stamp ${station.primaryCity}."
          },
          fontFamily = NewsreaderFamily,
          fontStyle = FontStyle.Italic,
          fontSize = 15.sp,
          color = ew.dust,
        )
      }
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(
        text = station.primaryCity,
        fontFamily = NewsreaderFamily,
        fontStyle = FontStyle.Italic,
        fontSize = 38.sp,
        lineHeight = 40.sp,
        color = ew.bone,
      )
      Text(
        text = station.name,
        style = MaterialTheme.typography.titleMedium,
        color = ew.foil,
      )
    }

    // On air box: strict honesty — never invent ICY titles
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .background(ew.leather)
        .border(1.dp, ew.foilLine)
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "ON AIR",
          style = MaterialTheme.typography.labelSmall,
          color = ew.foil,
        )
        Text(
          text = "SENT BY THE STATION",
          style = MaterialTheme.typography.labelSmall,
          color = ew.dust,
        )
      }
      Text(
        text = roomState.nowPlayingTitle ?: "Station did not send a track title",
        style = MaterialTheme.typography.bodyLarge,
        color = if (roomState.nowPlayingTitle != null) ew.bone else ew.dust,
      )
    }

    // Boarding pass hairline table
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .border(1.dp, ew.rule),
    ) {
      BoardingPassRow("TO", station.placeLabel)
      HorizontalDivider(thickness = 1.dp, color = ew.rule)
      BoardingPassRow(
        "LOCAL",
        solar?.let { "${it.clock} · ${it.bucket.label}" } ?: "Hour unknown",
      )
      HorizontalDivider(thickness = 1.dp, color = ew.rule)
      BoardingPassRow(
        "SIGNAL",
        listOfNotNull(
          when (roomState.signal) {
            SignalState.LIVE -> "On air"
            SignalState.BUFFERING -> "Tuning"
            SignalState.PAUSED -> "Paused"
            SignalState.ERROR -> "Signal lost"
            SignalState.IDLE -> "Idle"
          },
          station.codec?.uppercase()?.takeIf { it.isNotBlank() },
          station.bitrate.takeIf { it > 0 }?.let { "$it kbps" },
        ).joinToString(" · "),
      )
      HorizontalDivider(thickness = 1.dp, color = ew.rule)
      BoardingPassRow(
        "ABOARD",
        if (isStamped) "Stamped" else "${roomState.listenSeconds}s / 60s",
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Box(
        modifier = Modifier
          .weight(1f)
          .background(ew.lacquer)
          .clickable(onClick = onTogglePlayPause)
          .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = if (roomState.signal == SignalState.LIVE) "PAUSE" else "LISTEN LIVE",
          style = MaterialTheme.typography.labelLarge,
          color = ew.onLacquer,
        )
      }

      Box(
        modifier = Modifier
          .border(1.dp, ew.foilLine)
          .clickable(onClick = onToggleStamp)
          .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = if (isStamped) "STAMPED" else "STAMP",
          style = MaterialTheme.typography.labelLarge,
          color = ew.foil,
        )
      }

      Box(
        modifier = Modifier
          .border(1.dp, ew.rule)
          .clickable(onClick = onStop)
          .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = "STOP",
          style = MaterialTheme.typography.labelLarge,
          color = ew.dust,
        )
      }
    }

    // 1. Send a Ticket
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .border(1.dp, ew.foilLine)
        .clickable(onClick = onShareTicket)
        .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "SEND A TICKET →",
          style = MaterialTheme.typography.labelLarge,
          color = ew.foil,
        )
        Text(
          text = "elsewheremusic.com/t/…",
          fontFamily = AzeretMonoFamily,
          fontSize = 10.sp,
          color = ew.dust,
        )
      }
    }

    // 2. Postcards from <City> (warm paper, strictly labeled as Keeper's notebook)
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .background(ew.passportPaper)
        .border(1.dp, ew.passportPaperEdge)
        .padding(3.dp),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, ew.passportPaperEdge)
          .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = "POSTCARDS FROM ${station.primaryCity.uppercase()}",
          fontFamily = AzeretMonoFamily,
          fontSize = 10.sp,
          letterSpacing = 1.4.sp,
          color = ew.passportInk1,
        )
        Text(
          text = "OUT OF MY NOTEBOOK · NOT THE STATION’S WORD",
          fontFamily = AzeretMonoFamily,
          fontSize = 10.sp,
          letterSpacing = 1.1.sp,
          color = ew.passportInk2,
        )
        Text(
          text = when {
            isLoadingPostcard -> "Reading up on ${station.primaryCity}…"
            keeperPostcard != null -> keeperPostcard.fact
            else -> "No postcards from ${station.primaryCity} yet. Ask me something and I’ll go looking."
          },
          fontFamily = NewsreaderFamily,
          fontStyle = FontStyle.Italic,
          fontSize = 16.sp,
          lineHeight = 22.sp,
          color = ew.passportInk0,
        )
        Box(
          modifier = Modifier
            .border(1.dp, ew.passportInk1.copy(alpha = 0.45f))
            .clickable(enabled = !isLoadingPostcard, onClick = onAnotherPostcard)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        ) {
          Text(
            text = "ANOTHER POSTCARD",
            fontFamily = AzeretMonoFamily,
            fontSize = 10.sp,
            letterSpacing = 1.2.sp,
            color = ew.passportInk1,
          )
        }
      }
    }

    // 3. Ask the Keeper
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .border(1.dp, ew.rule)
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = "ASK THE KEEPER",
        style = MaterialTheme.typography.labelSmall,
        color = ew.foil,
      )

      val quickPrompts = listOf(
        "Where is this?",
        "What’s playing?",
        "Tell me about ${station.primaryCity}",
      )
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        quickPrompts.forEach { prompt ->
          Box(
            modifier = Modifier
              .border(1.dp, ew.foilLine)
              .clickable(enabled = !isAskingKeeper) { onAskKeeper(prompt) }
              .padding(horizontal = 10.dp, vertical = 7.dp),
          ) {
            Text(
              text = prompt,
              fontFamily = NewsreaderFamily,
              fontStyle = FontStyle.Italic,
              fontSize = 13.sp,
              color = ew.bone,
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .background(ew.ink)
            .border(1.dp, ew.foilLine)
            .padding(horizontal = 12.dp),
          contentAlignment = Alignment.CenterStart,
        ) {
          if (questionDraft.isEmpty()) {
            Text(
              text = "Ask me: where, when, who…",
              fontFamily = NewsreaderFamily,
              fontStyle = FontStyle.Italic,
              fontSize = 15.sp,
              color = ew.dust,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          BasicTextField(
            value = questionDraft,
            onValueChange = { questionDraft = it },
            singleLine = true,
            textStyle = TextStyle(
              fontFamily = SchibstedGroteskFamily,
              fontSize = 15.sp,
              color = ew.bone,
            ),
            cursorBrush = SolidColor(ew.foil),
            modifier = Modifier.fillMaxWidth(),
          )
        }
        Box(
          modifier = Modifier
            .height(48.dp)
            .border(1.dp, ew.foilLine)
            .background(ew.leather)
            .clickable(enabled = !isAskingKeeper && questionDraft.isNotBlank()) {
              val q = questionDraft
              questionDraft = ""
              onAskKeeper(q)
            }
            .padding(horizontal = 14.dp),
          contentAlignment = Alignment.Center,
        ) {
          if (isAskingKeeper) {
            CircularProgressIndicator(
              modifier = Modifier.size(16.dp),
              strokeWidth = 2.dp,
              color = ew.foil,
            )
          } else {
            Text(
              text = "ASK",
              style = MaterialTheme.typography.labelMedium,
              color = ew.foil,
            )
          }
        }
      }

      keeperHistory.forEach { exchange ->
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .background(ew.leather)
            .border(1.dp, ew.rule)
            .padding(10.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = exchange.question,
            style = MaterialTheme.typography.labelSmall,
            color = ew.dust,
          )
          if (exchange.fromNotebook) {
            Text(
              text = "OUT OF MY NOTEBOOK · NOT THE STATION’S WORD",
              fontFamily = AzeretMonoFamily,
              fontSize = 10.sp,
              letterSpacing = 1.0.sp,
              color = ew.foil,
            )
          }
          Text(
            text = exchange.answer,
            fontFamily = NewsreaderFamily,
            fontStyle = FontStyle.Italic,
            fontSize = 15.sp,
            lineHeight = 20.sp,
            color = ew.bone,
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(8.dp))
  }
}

@Composable
private fun BoardingPassRow(label: String, value: String) {
  val ew = LocalElsewhereColors.current
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 12.dp, vertical = 10.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = ew.dust,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.bodyMedium,
      color = ew.bone,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun AtlasOverlay(
  countries: List<CountryItem>,
  selectedCountry: String?,
  isLoading: Boolean,
  onSelectCountry: (String?) -> Unit,
  onClose: () -> Unit,
) {
  val ew = LocalElsewhereColors.current
  var filter by remember { mutableStateOf("") }
  val filtered = remember(countries, filter) {
    val q = filter.trim()
    if (q.isBlank()) countries else countries.filter {
      it.name.contains(q, ignoreCase = true) || it.isoCode.contains(q, ignoreCase = true)
    }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(ew.ink),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Image(
            painter = painterResource(R.drawable.keeper_atlas),
            contentDescription = null,
            modifier = Modifier.size(36.dp),
            contentScale = ContentScale.Fit,
          )
          FlipBoard(
            text = "ATLAS",
            cellWidth = 16.dp,
            cellHeight = 24.dp,
            fontSize = 14.sp,
            textColor = ew.foil,
            borderColor = ew.rule,
            maxChars = 8,
          )
        }
        Box(
          modifier = Modifier
            .border(1.dp, ew.rule)
            .clickable(onClick = onClose)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        ) {
          Text(
            text = "CLOSE ×",
            style = MaterialTheme.typography.labelSmall,
            color = ew.dust,
          )
        }
      }

      SquareSearchField(
        value = filter,
        onValueChange = { filter = it },
        placeholder = "Filter countries…",
        isBusy = false,
      )
    }

    HorizontalDivider(thickness = 1.dp, color = ew.rule)

    if (isLoading && countries.isEmpty()) {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = ew.foil, strokeWidth = 2.dp)
      }
    } else {
      LazyColumn(modifier = Modifier.fillMaxSize()) {
        if (selectedCountry != null) {
          item(key = "__all") {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .clickable { onSelectCountry(null) },
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = "All departures",
                  fontFamily = NewsreaderFamily,
                  fontStyle = FontStyle.Italic,
                  fontSize = 19.sp,
                  color = ew.foil,
                )
                Text(
                  text = "CLEAR",
                  style = MaterialTheme.typography.labelSmall,
                  color = ew.dust,
                )
              }
              HorizontalDivider(thickness = 1.dp, color = ew.rule)
            }
          }
        }
        items(filtered, key = { "${it.isoCode}-${it.name}" }) { country ->
          val active = country.name.equals(selectedCountry, ignoreCase = true)
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .background(if (active) ew.hide else ew.ink)
              .clickable { onSelectCountry(country.name) },
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 13.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Text(
                  text = country.isoCode.uppercase().ifBlank { "··" },
                  style = MaterialTheme.typography.labelMedium,
                  color = ew.foil,
                  modifier = Modifier.width(28.dp),
                )
                Text(
                  text = country.name,
                  fontFamily = NewsreaderFamily,
                  fontStyle = FontStyle.Italic,
                  fontSize = 19.sp,
                  color = if (active) ew.lacquerText else ew.bone,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Text(
                text = "${country.stationcount}",
                style = MaterialTheme.typography.labelSmall,
                color = ew.dust,
              )
            }
            HorizontalDivider(thickness = 1.dp, color = ew.rule)
          }
        }
      }
    }
  }
}

@Composable
private fun PassportOverlay(
  stampedRecords: List<StampedStationRecord>,
  activeStationId: String?,
  onTuneStation: (Station) -> Unit,
  onToggleStamp: (Station) -> Unit,
  onClose: () -> Unit,
) {
  val ew = LocalElsewhereColors.current
  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(ew.ink),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Image(
            painter = painterResource(R.drawable.keeper_passport),
            contentDescription = null,
            modifier = Modifier.size(40.dp),
            contentScale = ContentScale.Fit,
          )
          Text(
            text = "PASSPORT · ${String.format("%02d", stampedRecords.size)}",
            style = MaterialTheme.typography.labelLarge,
            color = ew.foil,
          )
        }
        Box(
          modifier = Modifier
            .border(1.dp, ew.rule)
            .clickable(onClick = onClose)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        ) {
          Text(
            text = "CLOSE ×",
            style = MaterialTheme.typography.labelSmall,
            color = ew.dust,
          )
        }
      }

      Text(
        text = "Listen to a station for a minute and I stamp its city in your passport. No scores. Just a record of where you’ve been.",
        fontFamily = NewsreaderFamily,
        fontStyle = FontStyle.Italic,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        color = ew.dust,
      )
    }

    HorizontalDivider(thickness = 1.dp, color = ew.rule)

    if (stampedRecords.isEmpty()) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .padding(32.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = "No stamps yet. Land somewhere and stay a minute.",
          fontFamily = NewsreaderFamily,
          fontStyle = FontStyle.Italic,
          fontSize = 18.sp,
          color = ew.dust,
        )
      }
    } else {
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        items(stampedRecords, key = { it.station.uuid }) { record ->
          val station = record.station
          val isActive = station.uuid == activeStationId
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .background(ew.passportPaper)
              .border(1.dp, ew.passportPaperEdge)
              .clickable { onTuneStation(station) }
              .padding(3.dp),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, if (isActive) ew.lacquer else ew.passportPaperEdge)
                .padding(horizontal = 14.dp, vertical = 12.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
              ) {
                val iso = station.countryCode?.uppercase()?.takeIf { it.isNotBlank() }
                val countryLine = listOfNotNull(
                  iso,
                  station.country.uppercase().takeIf { it.isNotBlank() },
                  record.stampedAt.takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                Text(
                  text = countryLine.ifBlank { "ELSEWHERE" },
                  fontFamily = AzeretMonoFamily,
                  fontSize = 10.sp,
                  letterSpacing = 1.4.sp,
                  color = ew.passportInk2,
                )
                Text(
                  text = station.primaryCity,
                  fontFamily = NewsreaderFamily,
                  fontStyle = FontStyle.Italic,
                  fontSize = 24.sp,
                  color = ew.passportInk0,
                )
                Text(
                  text = station.name,
                  style = MaterialTheme.typography.bodySmall,
                  color = ew.passportInk1,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                if (!record.postcardFact.isNullOrBlank()) {
                  Text(
                    text = record.postcardFact,
                    fontFamily = NewsreaderFamily,
                    fontStyle = FontStyle.Italic,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = ew.passportInk0.copy(alpha = 0.85f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
              IconButton(onClick = { onToggleStamp(station) }) {
                Icon(
                  imageVector = Icons.Default.Favorite,
                  contentDescription = "Remove stamp",
                  tint = ew.lacquer,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SquareSearchField(
  value: String,
  onValueChange: (String) -> Unit,
  placeholder: String,
  isBusy: Boolean,
  modifier: Modifier = Modifier,
) {
  val ew = LocalElsewhereColors.current
  Row(
    modifier = modifier
      .height(48.dp)
      .background(ew.ink)
      .border(1.dp, ew.foilLine)
      .padding(horizontal = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Icon(
      imageVector = Icons.Default.Search,
      contentDescription = null,
      tint = ew.dust,
      modifier = Modifier.size(18.dp),
    )
    Box(
      modifier = Modifier.weight(1f),
      contentAlignment = Alignment.CenterStart,
    ) {
      if (value.isEmpty()) {
        Text(
          text = placeholder,
          fontFamily = NewsreaderFamily,
          fontStyle = FontStyle.Italic,
          fontSize = 15.sp,
          color = ew.dust,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = TextStyle(
          fontFamily = SchibstedGroteskFamily,
          fontSize = 15.sp,
          color = ew.bone,
        ),
        cursorBrush = SolidColor(ew.foil),
        modifier = Modifier.fillMaxWidth(),
      )
    }
    if (isBusy) {
      CircularProgressIndicator(
        modifier = Modifier.size(16.dp),
        strokeWidth = 2.dp,
        color = ew.foil,
      )
    } else if (value.isNotEmpty()) {
      Icon(
        imageVector = Icons.Default.Close,
        contentDescription = "Clear search",
        tint = ew.dust,
        modifier = Modifier
          .size(18.dp)
          .clickable { onValueChange("") },
      )
    }
  }
}
