package com.elsewheremusic.app.ui.night.desk

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elsewheremusic.app.R
import com.elsewheremusic.app.data.KeeperDetour
import com.elsewheremusic.app.data.KeeperJourneyIntent
import com.elsewheremusic.app.data.classifyJourneyQuestion
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.data.canonicalLanguageCode
import com.elsewheremusic.app.data.languageLabel
import com.elsewheremusic.app.data.keeperPrompts
import com.elsewheremusic.app.ui.keeperAbout
import androidx.compose.runtime.LaunchedEffect
import com.elsewheremusic.app.data.verifiedCity
import com.elsewheremusic.app.ui.HallUiState
import com.elsewheremusic.app.ui.night.NightActions
import com.elsewheremusic.app.ui.night.SectionLabel
import androidx.compose.runtime.remember
import com.elsewheremusic.app.ui.night.LocalNightClock
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors

@Composable
internal fun KeeperPostcardPanel(station: Station, state: HallUiState, actions: NightActions) {
  val colors = LocalElsewhereColors.current
  val now = LocalNightClock.current ?: java.time.Instant.now()
  val there = remember(station, now) { station.localHourAndClock(now) }
  val here = remember(now) {
    java.time.ZonedDateTime.ofInstant(now, java.time.ZoneId.systemDefault())
      .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
  }
  val note = remember(station, there, here) {
    there?.let {
      val phrase = when (it.first) {
        com.elsewheremusic.app.data.HourBucket.DAWN -> "Dawn there"
        com.elsewheremusic.app.data.HourBucket.MIDDAY -> "Midday there"
        com.elsewheremusic.app.data.HourBucket.DUSK -> "Dusk there"
        com.elsewheremusic.app.data.HourBucket.NIGHT -> "Small hours there"
      }
      "It\u2019s ${it.second} in ${station.primaryCity}. $phrase. Meanwhile it\u2019s $here where you are."
    }
  }
  Column(
    Modifier.fillMaxWidth().background(colors.leather).border(1.dp, colors.foilLine).padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    if (!state.keeperHushed) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        KeeperPixel(Modifier.size(60.dp))
        Column(
          Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          SectionLabel("Out of my notebook", color = colors.foil)
          if (note != null) {
            Text(note, style = MaterialTheme.typography.headlineSmall, fontSize = 16.sp, lineHeight = 21.sp, color = colors.bone)
          }
        }
      }
    }
    if (!state.keeperHushed) Text(
      when {
        state.isLoadingPostcard -> "Reading up on ${station.primaryCity}…"
        else -> state.keeperPostcard?.fact
          ?: "No postcards from ${station.primaryCity} yet. Ask me something and I\u2019ll go looking."
      },
      style = MaterialTheme.typography.headlineSmall,
      fontSize = 15.sp,
      lineHeight = 20.sp,
      color = colors.dust,
      modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
    androidx.compose.material3.TextButton(
      onClick = actions.onAnotherPostcard,
      enabled = !state.isLoadingPostcard,
      modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp),
    ) {
      Text("Another postcard", color = colors.foil, style = MaterialTheme.typography.bodyMedium)
    }
  }
}

@Composable
internal fun KeeperQuestionPanel(
  station: Station,
  state: HallUiState,
  actions: NightActions,
  songArtist: String?,
  questionFocus: FocusRequester,
  onTypedQuestion: () -> Unit,
  languageFocus: FocusRequester,
  cityFocus: FocusRequester,
  onJourneyChoice: (KeeperJourneyIntent) -> Unit = actions.keeperJourney.onChoice,
) {
  val colors = LocalElsewhereColors.current
  val focus = LocalFocusManager.current
  var question by rememberSaveable(station.uuid) { mutableStateOf("") }
  val journey = state.keeperJourney
  val canPropose = !journey.pending && journey.ticket == null && journey.detour is KeeperDetour.Idle
  val adjustment = journey.enabled && classifyJourneyQuestion(question) != null
  val tooLong = adjustment && question.trim().length > 200
  val canAsk = !state.isAskingKeeper && question.isNotBlank() && (!adjustment || (canPropose && !tooLong))
  LaunchedEffect(songArtist) { songArtist?.let(actions.onConfirmArtist) }
  fun ask() {
    if (!canAsk) return
    if (adjustment) onTypedQuestion()
    actions.onAskKeeper(question.trim())
    question = ""
    focus.clearFocus()
  }

  Column(
    Modifier.fillMaxWidth().background(colors.leather).border(1.dp, colors.rule).padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    SectionLabel("Ask the Keeper")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      keeperPrompts(
        station.primaryCity,
        songArtist?.let(state.keeperArtists::get),
        state.keeperAbout(station.uuid),
        cityKnown = state.keeperPostcard?.topic?.equals(station.primaryCity, ignoreCase = true) == true,
      ).forEach { prompt ->
        DeskButton(prompt, { actions.onAskKeeper(prompt) }, enabled = !state.isAskingKeeper)
      }
      if (state.keeperJourney.enabled) {
        val language = languageLabel(station.language)
        val city = verifiedCity(station)
        if (language != null && canonicalLanguageCode(station.language) != null) {
          DeskButton(
            stringResource(R.string.keeper_chip_language, language),
            { focus.clearFocus(); onJourneyChoice(KeeperJourneyIntent.LANGUAGE_ABROAD) },
            Modifier.focusRequester(languageFocus),
            enabled = canPropose,
          )
        }
        if (city != null) {
          DeskButton(
            stringResource(R.string.keeper_chip_city, city),
            { focus.clearFocus(); onJourneyChoice(KeeperJourneyIntent.CITY_MUSIC) },
            Modifier.focusRequester(cityFocus),
            enabled = canPropose,
          )
        }
      }
    }
    if (journey.enabled) {
      KeeperReplySlot(journey, actions.keeperJourney.onClarify, actions.keeperJourney.onDismissOffer)
    }
    Row(
      Modifier.fillMaxWidth(),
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
        keyboardActions = KeyboardActions(onSend = { ask() }),
        modifier = Modifier
          .weight(1f)
          .background(colors.ink)
          .border(1.dp, colors.foilLine)
          .focusRequester(questionFocus)
          .onFocusChanged { actions.keeperJourney.onInputFocused(it.isFocused) },
        decorationBox = { input ->
          Box(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 10.dp, vertical = 8.dp),
            contentAlignment = Alignment.CenterStart,
          ) {
            if (question.isEmpty()) Text("Ask me: where, when, who…", style = MaterialTheme.typography.bodyMedium, color = colors.dust)
            input()
          }
        },
      )
      DeskButton("Ask", ::ask, enabled = canAsk)
    }
    if (tooLong) {
      Text(stringResource(R.string.keeper_question_length), color = colors.lacquerText, style = MaterialTheme.typography.bodySmall)
    }
    if (state.isAskingKeeper) {
      Text(
        "The Keeper is looking…", style = MaterialTheme.typography.bodySmall, color = colors.dust,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
      )
    }
    Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arrangement.spacedBy(8.dp)) {
      state.keeperHistory.forEach { exchange ->
        Column(
          Modifier.fillMaxWidth().background(colors.hide).border(1.dp, colors.rule).padding(10.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(exchange.question, style = MaterialTheme.typography.bodySmall, color = colors.dust)
          if (exchange.fromNotebook) SectionLabel("Out of my notebook")
          Text(
            exchange.answer, style = MaterialTheme.typography.headlineSmall,
            fontSize = 16.sp, lineHeight = 21.sp, color = colors.bone,
          )
        }
      }
    }
  }
}
