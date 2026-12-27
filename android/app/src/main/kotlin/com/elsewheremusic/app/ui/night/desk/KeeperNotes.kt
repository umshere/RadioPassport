package com.elsewheremusic.app.ui.night.desk

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elsewheremusic.app.R
import com.elsewheremusic.app.data.KeeperDetour
import com.elsewheremusic.app.data.KeeperJourneyIntent
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.data.canonicalLanguageCode
import com.elsewheremusic.app.data.classifyJourneyQuestion
import com.elsewheremusic.app.data.keeperPrompts
import com.elsewheremusic.app.data.languageLabel
import com.elsewheremusic.app.data.verifiedCity
import com.elsewheremusic.app.ui.HallUiState
import com.elsewheremusic.app.ui.KeeperMoveState
import com.elsewheremusic.app.ui.keeperAbout
import com.elsewheremusic.app.ui.night.LocalNightClock
import com.elsewheremusic.app.ui.night.NightActions
import com.elsewheremusic.app.ui.night.SectionLabel
import com.elsewheremusic.app.ui.night.foilText
import com.elsewheremusic.app.ui.night.hourColor
import com.elsewheremusic.app.ui.theme.AzeretMonoFamily
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors
import com.elsewheremusic.app.ui.theme.NewsreaderFamily
import java.time.Instant

internal fun formatKeeperNoteSummary(
  fact: String?,
  isLoading: Boolean,
  city: String,
): String {
  val place = city.trim().ifBlank { "this place" }
  return when {
    isLoading -> "Reading up on $place\u2026"
    !fact.isNullOrBlank() -> fact.trim()
    else -> "Ask about $place, the music on air, or where to land next."
  }
}

internal fun shouldAutoDismissKeeperSheet(
  ticketOpen: Boolean,
  isSheetOpen: Boolean,
): Boolean = ticketOpen && isSheetOpen

@Composable
internal fun KeeperDeskCard(
  station: Station,
  state: HallUiState,
  actions: NightActions,
  songArtist: String?,
  offerFocus: FocusRequester,
  languageFocus: FocusRequester,
  cityFocus: FocusRequester,
  offerVisibilityModifier: Modifier = Modifier,
  onOpenOfferTicket: () -> Unit,
  onJourneyChoice: (KeeperJourneyIntent) -> Unit,
  onOpenSheet: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = LocalElsewhereColors.current
  val now = LocalNightClock.current ?: Instant.now()
  val activeHourColor = remember(station, now, colors) {
    station.localHourAndClock(now)?.first?.let { colors.hourColor(it) } ?: colors.foil
  }
  val journey = state.keeperJourney
  val canPropose = !journey.pending && journey.ticket == null && journey.detour is KeeperDetour.Idle
  val prompts = remember(station.primaryCity, songArtist, state.keeperArtists, state.keeperHistory, state.keeperPostcard) {
    keeperPrompts(
      station.primaryCity,
      songArtist?.let(state.keeperArtists::get),
      state.keeperAbout(station.uuid),
      cityKnown = state.keeperPostcard?.topic?.equals(station.primaryCity, ignoreCase = true) == true,
    )
  }
  val language = remember(station.language) {
    if (canonicalLanguageCode(station.language) != null) languageLabel(station.language) else null
  }
  val city = remember(station) { verifiedCity(station) }
  val cityName = station.primaryCity.ifBlank { "this place" }

  LaunchedEffect(songArtist) { songArtist?.let(actions.onConfirmArtist) }

  val cardBackground = if (colors.isDark) {
    Brush.verticalGradient(listOf(colors.leather, colors.hide))
  } else {
    Brush.verticalGradient(listOf(colors.passportPaper, colors.leather))
  }

  Column(
    modifier = modifier
      .fillMaxWidth()
      .background(cardBackground)
      .drawBehind {
        drawRect(
          brush = Brush.radialGradient(
            0f to activeHourColor.copy(alpha = if (colors.isDark) 0.16f else 0.10f),
            0.7f to Color.Transparent,
            center = Offset(size.width * 0.90f, size.height * 0.08f),
            radius = size.maxDimension * 0.78f,
          ),
        )
      }
      .border(1.dp, colors.foilLine)
      .padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    // Compact header: Keeper mark, notebook label, city, and inline postcard refresh.
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier
          .size(34.dp)
          .background(colors.ink.copy(alpha = 0.6f))
          .border(1.dp, colors.foilLine),
        contentAlignment = Alignment.Center,
      ) {
        KeeperPixel(Modifier.size(28.dp))
      }
      Column(modifier = Modifier.weight(1f)) {
        SectionLabel("Keeper\u2019s notebook", color = colors.foilText)
        Text(
          text = cityName,
          style = MaterialTheme.typography.bodySmall,
          color = colors.dust,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (!state.keeperHushed) {
        IconButton(
          onClick = actions.onAnotherPostcard,
          enabled = !state.isLoadingPostcard,
          modifier = Modifier.size(44.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.Refresh,
            contentDescription = "Another postcard",
            tint = if (!state.isLoadingPostcard) colors.foilText else colors.dust,
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }

    if (!state.keeperHushed) {
      Text(
        text = formatKeeperNoteSummary(state.keeperPostcard?.fact, state.isLoadingPostcard, station.primaryCity),
        style = MaterialTheme.typography.headlineSmall.copy(
          fontFamily = NewsreaderFamily,
          fontStyle = FontStyle.Italic,
          fontSize = 15.sp,
          lineHeight = 20.sp,
        ),
        color = colors.bone,
        maxLines = 4,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
      )
    }

    val move = state.keeperMove
    if (move != null) {
      KeeperMoveStrip(
        move = move,
        onTryAnother = actions.onKeeperTryAnother,
        onBack = actions.onKeeperBackToPrevious,
      )
    }

    // Inline Journey invitation strip inside the unified card.
    val offer = journey.offer
    if (journey.enabled && journey.offerVisible && offer != null) {
      val line = when (offer.intent) {
        KeeperJourneyIntent.LANGUAGE_ABROAD ->
          stringResource(R.string.keeper_invite_language, offer.languageLabel, offer.toPlace)
        KeeperJourneyIntent.CITY_MUSIC ->
          stringResource(R.string.keeper_invite_city_music, offer.city ?: offer.toPlace)
      }
      Row(
        modifier = offerVisibilityModifier
          .fillMaxWidth()
          .background(colors.foilWash)
          .drawBehind {
            drawRect(color = colors.foil, size = size.copy(width = 2.dp.toPx()))
          }
          .padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(
          modifier = Modifier
            .weight(1f)
            .focusRequester(offerFocus)
            .clickable(
              role = Role.Button,
              onClickLabel = stringResource(R.string.keeper_open_ticket),
              onClick = onOpenOfferTicket,
            )
            .padding(vertical = 4.dp),
          verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          Text(
            text = line,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 17.sp),
            color = colors.bone,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "Open ticket \u2192",
            style = MaterialTheme.typography.labelSmall.copy(
              fontFamily = AzeretMonoFamily,
              fontSize = 10.sp,
              letterSpacing = 0.8.sp,
            ),
            color = colors.foilText,
          )
        }
        IconButton(
          onClick = actions.keeperJourney.onDismissOffer,
          modifier = Modifier.size(48.dp),
        ) {
          Icon(
            imageVector = Icons.Default.Close,
            contentDescription = stringResource(R.string.keeper_dismiss_invitation),
            tint = colors.dust,
            modifier = Modifier.size(16.dp),
          )
        }
      }
    }

    // Single-row horizontal prompt strip (never wraps into a multi-row wall).
    if (prompts.isNotEmpty() || (journey.enabled && (language != null || city != null))) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        prompts.forEach { prompt ->
          KeeperPromptChip(
            label = prompt,
            enabled = !state.isAskingKeeper,
            onClick = {
              actions.onAskKeeper(prompt)
              onOpenSheet()
            },
          )
        }
        if (journey.enabled && language != null) {
          KeeperPromptChip(
            label = stringResource(R.string.keeper_chip_language, language),
            enabled = canPropose,
            modifier = Modifier.focusRequester(languageFocus),
            onClick = { onJourneyChoice(KeeperJourneyIntent.LANGUAGE_ABROAD) },
          )
        }
        if (journey.enabled && city != null) {
          KeeperPromptChip(
            label = stringResource(R.string.keeper_chip_city, city),
            enabled = canPropose,
            modifier = Modifier.focusRequester(cityFocus),
            onClick = { onJourneyChoice(KeeperJourneyIntent.CITY_MUSIC) },
          )
        }
      }
    }

    if (journey.enabled && (journey.notice != null || journey.pending)) {
      KeeperReplySlot(journey, actions.keeperJourney.onClarify, actions.keeperJourney.onDismissOffer)
    }

    // Compact bottom trigger to open the full Keeper Q&A sheet.
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 44.dp)
        .background(colors.ink.copy(alpha = 0.72f))
        .border(1.dp, colors.foilLine)
        .clickable(role = Role.Button, onClickLabel = "Ask the Keeper", onClick = onOpenSheet)
        .padding(horizontal = 12.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "Ask about $cityName or this broadcast\u2026",
        style = MaterialTheme.typography.bodySmall,
        color = colors.dust,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      if (state.keeperHistory.isNotEmpty()) {
        Text(
          text = state.keeperHistory.size.toString(),
          style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = AzeretMonoFamily,
            fontSize = 11.sp,
            fontFeatureSettings = "tnum",
          ),
          color = colors.foilText,
          modifier = Modifier
            .background(colors.foilWash)
            .border(1.dp, colors.foilLine)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        )
      }
      Icon(
        imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
        contentDescription = null,
        tint = colors.foilText,
        modifier = Modifier.size(16.dp),
      )
    }
  }
}

@Composable
private fun KeeperMoveStrip(
  move: KeeperMoveState,
  onTryAnother: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = LocalElsewhereColors.current
  val canTryAnother = move.candidates.size > 1
  val backPlace = move.previousStation.primaryCity.ifBlank { move.previousStation.name }
  Column(
    modifier = modifier
      .fillMaxWidth()
      .background(colors.foilWash)
      .drawBehind {
        drawRect(color = colors.foil, size = size.copy(width = 2.dp.toPx()))
      }
      .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    SectionLabel(
      text = "Landed via Keeper \u00b7 ${move.label}",
      color = colors.foilText,
    )
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Box(
        modifier = Modifier
          .weight(1f)
          .heightIn(min = 48.dp)
          .background(colors.ink.copy(alpha = 0.72f))
          .border(1.dp, if (canTryAnother) colors.foilLine else colors.rule)
          .clickable(enabled = canTryAnother, role = Role.Button, onClick = onTryAnother)
          .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = "Try another",
          style = MaterialTheme.typography.labelMedium,
          color = if (canTryAnother) colors.bone else colors.dust,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Box(
        modifier = Modifier
          .weight(1f)
          .heightIn(min = 48.dp)
          .background(colors.ink.copy(alpha = 0.72f))
          .border(1.dp, colors.foilLine)
          .clickable(role = Role.Button, onClick = onBack)
          .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = "Back to $backPlace",
          style = MaterialTheme.typography.labelMedium,
          color = colors.foilText,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun KeeperPromptChip(
  label: String,
  enabled: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = LocalElsewhereColors.current
  Box(
    modifier = modifier
      .heightIn(min = 40.dp)
      .background(colors.ink.copy(alpha = 0.55f))
      .border(1.dp, if (enabled) colors.foilLine else colors.rule)
      .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
      .padding(horizontal = 10.dp, vertical = 6.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = if (enabled) colors.bone else colors.dust,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun KeeperDeskSheet(
  station: Station,
  state: HallUiState,
  actions: NightActions,
  songArtist: String?,
  questionFocus: FocusRequester,
  onTypedQuestion: () -> Unit,
  onJourneyChoice: (KeeperJourneyIntent) -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = LocalElsewhereColors.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    shape = RectangleShape,
    containerColor = colors.ink,
    scrimColor = colors.ink.copy(alpha = 0.72f),
    dragHandle = null,
  ) {
    KeeperDeskSheetContent(
      station = station,
      state = state,
      actions = actions,
      songArtist = songArtist,
      questionFocus = questionFocus,
      onTypedQuestion = onTypedQuestion,
      onJourneyChoice = onJourneyChoice,
      onDismiss = onDismiss,
    )
  }
}

@Composable
internal fun KeeperDeskSheetContent(
  station: Station,
  state: HallUiState,
  actions: NightActions,
  songArtist: String?,
  questionFocus: FocusRequester,
  onTypedQuestion: () -> Unit,
  onJourneyChoice: (KeeperJourneyIntent) -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = LocalElsewhereColors.current
  val focus = LocalFocusManager.current
  val now = LocalNightClock.current ?: Instant.now()
  val activeHourColor = remember(station, now, colors) {
    station.localHourAndClock(now)?.first?.let { colors.hourColor(it) } ?: colors.foil
  }
  var question by rememberSaveable(station.uuid) { mutableStateOf("") }
  val journey = state.keeperJourney
  val canPropose = !journey.pending && journey.ticket == null && journey.detour is KeeperDetour.Idle
  val adjustment = journey.enabled && classifyJourneyQuestion(question) != null
  val tooLong = adjustment && question.trim().length > 200
  val canAsk = !state.isAskingKeeper && question.isNotBlank() && (!adjustment || (canPropose && !tooLong))
  val prompts = remember(station.primaryCity, songArtist, state.keeperArtists, state.keeperHistory, state.keeperPostcard) {
    keeperPrompts(
      station.primaryCity,
      songArtist?.let(state.keeperArtists::get),
      state.keeperAbout(station.uuid),
      cityKnown = state.keeperPostcard?.topic?.equals(station.primaryCity, ignoreCase = true) == true,
    )
  }
  val language = remember(station.language) {
    if (canonicalLanguageCode(station.language) != null) languageLabel(station.language) else null
  }
  val city = remember(station) { verifiedCity(station) }
  val cityName = station.primaryCity.ifBlank { "this place" }

  fun submit() {
    if (!canAsk) return
    if (adjustment) onTypedQuestion()
    actions.onAskKeeper(question.trim())
    question = ""
    focus.clearFocus()
  }

  Column(
    modifier = modifier
      .fillMaxWidth()
      .background(colors.ink)
      .imePadding()
      .navigationBarsPadding(),
  ) {
    // Header with subtle hour-tinted gradient wash.
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .background(
          Brush.horizontalGradient(
            listOf(activeHourColor.copy(alpha = if (colors.isDark) 0.16f else 0.10f), colors.leather),
          ),
        )
        .padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier
          .size(38.dp)
          .background(colors.ink.copy(alpha = 0.65f))
          .border(1.dp, colors.foilLine),
        contentAlignment = Alignment.Center,
      ) {
        KeeperPixel(Modifier.size(32.dp))
      }
      Column(modifier = Modifier.weight(1f)) {
        SectionLabel("Keeper\u2019s notebook", color = colors.foilText)
        Text(
          text = "$cityName \u00b7 ${station.name}",
          style = MaterialTheme.typography.bodySmall,
          color = colors.dust,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
        Icon(
          imageVector = Icons.Default.Close,
          contentDescription = "Close Keeper",
          tint = colors.bone,
        )
      }
    }
    HorizontalDivider(color = colors.foilLine)

    // Scrollable postcard context + structured Q&A thread.
    Column(
      modifier = Modifier
        .weight(1f, fill = false)
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      if (!state.keeperHushed) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .background(colors.leather)
            .border(1.dp, colors.rule)
            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = formatKeeperNoteSummary(state.keeperPostcard?.fact, state.isLoadingPostcard, station.primaryCity),
            style = MaterialTheme.typography.bodySmall.copy(
              fontFamily = NewsreaderFamily,
              fontStyle = FontStyle.Italic,
              fontSize = 14.sp,
              lineHeight = 19.sp,
            ),
            color = colors.bone,
            modifier = Modifier
              .weight(1f)
              .semantics { liveRegion = LiveRegionMode.Polite },
          )
          IconButton(
            onClick = actions.onAnotherPostcard,
            enabled = !state.isLoadingPostcard,
            modifier = Modifier.size(44.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.Refresh,
              contentDescription = "Another postcard",
              tint = if (!state.isLoadingPostcard) colors.foilText else colors.dust,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }

      val move = state.keeperMove
      if (move != null) {
        KeeperMoveStrip(
          move = move,
          onTryAnother = actions.onKeeperTryAnother,
          onBack = actions.onKeeperBackToPrevious,
        )
      }

      if (journey.enabled && (journey.notice != null || journey.pending)) {
        KeeperReplySlot(journey, actions.keeperJourney.onClarify, actions.keeperJourney.onDismissOffer)
      }

      if (state.keeperHistory.isEmpty() && !state.isAskingKeeper) {
        Column(Modifier.fillMaxWidth()) {
          SectionLabel("Quick questions", color = colors.dust, modifier = Modifier.padding(bottom = 6.dp))
          prompts.forEach { prompt ->
            KeeperQuickRow(
              label = prompt,
              enabled = !state.isAskingKeeper,
              onClick = { actions.onAskKeeper(prompt) },
            )
          }
          if (journey.enabled && language != null) {
            KeeperQuickRow(
              label = stringResource(R.string.keeper_chip_language, language),
              enabled = canPropose,
              onClick = {
                focus.clearFocus()
                onJourneyChoice(KeeperJourneyIntent.LANGUAGE_ABROAD)
              },
            )
          }
          if (journey.enabled && city != null) {
            KeeperQuickRow(
              label = stringResource(R.string.keeper_chip_city, city),
              enabled = canPropose,
              onClick = {
                focus.clearFocus()
                onJourneyChoice(KeeperJourneyIntent.CITY_MUSIC)
              },
            )
          }
        }
      } else {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          if (state.isAskingKeeper) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .background(colors.hide)
                .border(1.dp, colors.foilLine)
                .padding(horizontal = 12.dp, vertical = 10.dp),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "The Keeper is looking\u2026",
                style = MaterialTheme.typography.bodySmall,
                color = colors.dust,
              )
            }
          }
          state.keeperHistory.forEach { exchange ->
            Column(
              modifier = Modifier.fillMaxWidth(),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = exchange.question,
                style = MaterialTheme.typography.bodySmall,
                color = colors.dust,
              )
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .background(colors.hide)
                  .drawBehind {
                    drawRect(color = colors.foil, size = size.copy(width = 2.dp.toPx()))
                  }
                  .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
              ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  if (exchange.fromNotebook) {
                    SectionLabel("Out of my notebook", color = colors.foilText)
                  }
                  Text(
                    text = exchange.answer,
                    style = MaterialTheme.typography.headlineSmall.copy(
                      fontFamily = NewsreaderFamily,
                      fontStyle = FontStyle.Italic,
                      fontSize = 16.sp,
                      lineHeight = 21.sp,
                    ),
                    color = colors.bone,
                  )
                }
              }
            }
          }
        }
      }
    }

    HorizontalDivider(color = colors.rule)

    // Anchored bottom composer.
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .background(colors.leather)
        .padding(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      if (state.keeperHistory.isNotEmpty() && (prompts.isNotEmpty() || (journey.enabled && (language != null || city != null)))) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          prompts.forEach { prompt ->
            KeeperPromptChip(
              label = prompt,
              enabled = !state.isAskingKeeper,
              onClick = { actions.onAskKeeper(prompt) },
            )
          }
          if (journey.enabled && language != null) {
            KeeperPromptChip(
              label = stringResource(R.string.keeper_chip_language, language),
              enabled = canPropose,
              onClick = {
                focus.clearFocus()
                onJourneyChoice(KeeperJourneyIntent.LANGUAGE_ABROAD)
              },
            )
          }
          if (journey.enabled && city != null) {
            KeeperPromptChip(
              label = stringResource(R.string.keeper_chip_city, city),
              enabled = canPropose,
              onClick = {
                focus.clearFocus()
                onJourneyChoice(KeeperJourneyIntent.CITY_MUSIC)
              },
            )
          }
        }
      }
      if (tooLong) {
        Text(
          text = stringResource(R.string.keeper_question_length),
          color = colors.lacquerText,
          style = MaterialTheme.typography.bodySmall,
        )
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        BasicTextField(
          value = question,
          onValueChange = { question = it },
          singleLine = true,
          textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.bone),
          cursorBrush = SolidColor(colors.foil),
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
          keyboardActions = KeyboardActions(onSend = { submit() }),
          modifier = Modifier
            .weight(1f)
            .background(colors.ink)
            .border(1.dp, colors.foilLine)
            .focusRequester(questionFocus)
            .onFocusChanged { actions.keeperJourney.onInputFocused(it.isFocused) },
          decorationBox = { input ->
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(horizontal = 12.dp, vertical = 8.dp),
              contentAlignment = Alignment.CenterStart,
            ) {
              if (question.isEmpty()) {
                Text(
                  text = "Ask me: where, when, who\u2026",
                  style = MaterialTheme.typography.bodyMedium,
                  color = colors.dust,
                )
              }
              input()
            }
          },
        )
        Box(
          modifier = Modifier
            .heightIn(min = 48.dp)
            .background(if (canAsk) colors.lacquer else colors.hide)
            .border(1.dp, if (canAsk) colors.lacquer else colors.rule)
            .clickable(enabled = canAsk, role = Role.Button, onClick = ::submit)
            .padding(horizontal = 18.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = "Ask",
            style = MaterialTheme.typography.labelLarge,
            color = if (canAsk) colors.onLacquer else colors.dust,
          )
        }
      }
    }
  }
}

@Composable
private fun KeeperQuickRow(
  label: String,
  enabled: Boolean,
  onClick: () -> Unit,
) {
  val colors = LocalElsewhereColors.current
  Column(Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 48.dp)
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
        .semantics { contentDescription = label }
        .padding(vertical = 8.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.bodyMedium,
        color = if (enabled) colors.bone else colors.dust,
        modifier = Modifier.weight(1f),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      Icon(
        imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
        contentDescription = null,
        tint = if (enabled) colors.foilText else colors.dust,
        modifier = Modifier.size(16.dp),
      )
    }
    HorizontalDivider(color = colors.rule)
  }
}
