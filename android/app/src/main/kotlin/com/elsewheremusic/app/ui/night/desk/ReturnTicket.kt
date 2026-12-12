package com.elsewheremusic.app.ui.night.desk

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elsewheremusic.app.R
import com.elsewheremusic.app.data.KEEPER_JOURNEY_MIN_TARGET_DP
import com.elsewheremusic.app.data.KeeperDetour
import com.elsewheremusic.app.data.KeeperJourneyUi
import com.elsewheremusic.app.data.KeeperNotice
import com.elsewheremusic.app.data.KeeperNoticeKind
import com.elsewheremusic.app.data.KeeperOffer
import com.elsewheremusic.app.data.KeeperTicket
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.data.keeperJourneyFadeMillis
import com.elsewheremusic.app.data.languageLabel
import com.elsewheremusic.app.ui.night.KeeperJourneyActions
import com.elsewheremusic.app.ui.night.LocalNightClock
import com.elsewheremusic.app.ui.night.LocalReducedMotion
import com.elsewheremusic.app.ui.night.SettleEasing
import com.elsewheremusic.app.ui.night.paperHourColor
import com.elsewheremusic.app.ui.night.paperMuted
import com.elsewheremusic.app.ui.theme.AzeretMonoFamily
import com.elsewheremusic.app.ui.theme.LocalElsewhereColors
import java.time.Instant
import java.util.Locale

private val TargetMin = KEEPER_JOURNEY_MIN_TARGET_DP.dp

@Composable
internal fun KeeperOfferSlot(
  journey: KeeperJourneyUi,
  offerFocus: FocusRequester,
  onOpen: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val offer = journey.offer
  if (journey.offerVisible && offer != null) KeeperInvitation(offer, offerFocus, onOpen, onDismiss, modifier)
}

/** Pending, no-match and clarify answer something the listener asked, so they sit by the chips. */
@Composable
fun KeeperReplySlot(
  journey: KeeperJourneyUi,
  onClarify: (String) -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val notice = journey.notice
  when {
    notice != null -> KeeperNoticeBlock(notice, onClarify, onDismiss, modifier)
    journey.pending -> KeeperPendingLine(modifier)
  }
}

@Composable
internal fun KeeperJourneyBottom(
  journey: KeeperJourneyUi,
  actions: KeeperJourneyActions,
  modifier: Modifier = Modifier,
) {
  val ticket = journey.ticket
  if (ticket != null) {
    KeeperTicketPanel(ticket, journey.detour, actions, modifier)
  } else if (journey.detour !is KeeperDetour.Idle) {
    KeeperDetourBar(journey.detour, actions, modifier)
  }
}

@Composable
fun KeeperDetourBar(
  detour: KeeperDetour,
  actions: KeeperJourneyActions,
  modifier: Modifier = Modifier,
) {
  if (detour is KeeperDetour.Idle) return
  val colors = LocalElsewhereColors.current
  val alpha = rememberJourneyAlpha(detour)
  Column(
    modifier
      .fillMaxWidth()
      .graphicsLayer { this.alpha = alpha }
      .background(colors.leather)
      .border(1.dp, colors.foilLine)
      .padding(horizontal = 16.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    when (detour) {
      is KeeperDetour.Connecting -> {
        Text(
          stringResource(R.string.keeper_connecting, detour.target.name.let(::tidyForBar)),
          style = MaterialTheme.typography.headlineSmall,
          fontSize = 16.sp,
          lineHeight = 21.sp,
          color = colors.bone,
        )
      }
      is KeeperDetour.Away -> {
        Text(
          if (detour.intent == com.elsewheremusic.app.data.KeeperJourneyIntent.CITY_MUSIC) {
            stringResource(R.string.keeper_away_city)
          } else {
            stringResource(R.string.keeper_away_language)
          },
          style = MaterialTheme.typography.headlineSmall,
          fontSize = 16.sp,
          lineHeight = 21.sp,
          color = colors.bone,
        )
        JourneyTextButton(
          stringResource(R.string.keeper_return, tidyForBar(detour.origin.name)),
          colors.foil,
          actions.onReturn,
        )
      }
      is KeeperDetour.Failed -> {
        Text(
          stringResource(R.string.keeper_failed, tidyForBar(detour.target.name)),
          style = MaterialTheme.typography.bodyMedium,
          color = colors.lacquerText,
        )
        JourneyTextButton(
          stringResource(R.string.keeper_retry, tidyForBar(detour.target.name)),
          colors.bone,
          actions.onRetry,
        )
        if (!detour.returning) {
          JourneyTextButton(
            stringResource(R.string.keeper_return, tidyForBar(detour.origin.name)),
            colors.foil,
            actions.onReturn,
          )
        }
      }
      KeeperDetour.Idle -> Unit
    }
  }
}

@Composable
private fun KeeperInvitation(
  offer: KeeperOffer,
  offerFocus: FocusRequester,
  onOpen: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier,
) {
  val colors = LocalElsewhereColors.current
  val line = when (offer.intent) {
    com.elsewheremusic.app.data.KeeperJourneyIntent.LANGUAGE_ABROAD ->
      stringResource(R.string.keeper_invite_language, offer.languageLabel, offer.toPlace)
    com.elsewheremusic.app.data.KeeperJourneyIntent.CITY_MUSIC ->
      stringResource(R.string.keeper_invite_city_music, offer.city ?: offer.toPlace)
  }
  val openLabel = stringResource(R.string.keeper_open_ticket)
  val dismissLabel = stringResource(R.string.keeper_dismiss_invitation)
  Column(
    modifier.fillMaxWidth().border(1.dp, colors.foilLine).padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 4.dp),
    verticalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    Text(
      line,
      style = MaterialTheme.typography.headlineSmall,
      fontSize = 16.sp,
      lineHeight = 21.sp,
      color = colors.bone,
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Text(
        stringResource(R.string.keeper_invite_action),
        modifier = Modifier
          .weight(1f)
          .heightIn(min = TargetMin)
          .focusRequester(offerFocus)
          .clickable(role = Role.Button, onClickLabel = openLabel, onClick = onOpen)
          .wrapContentHeight(Alignment.CenterVertically),
        style = MaterialTheme.typography.bodyMedium,
        color = colors.foil,
        textAlign = TextAlign.Start,
      )
      Text(
        stringResource(R.string.keeper_invite_dismiss),
        modifier = Modifier
          .widthIn(min = TargetMin)
          .heightIn(min = TargetMin)
          .clickable(role = Role.Button, onClickLabel = dismissLabel, onClick = onDismiss)
          .wrapContentHeight(Alignment.CenterVertically),
        style = MaterialTheme.typography.bodyMedium,
        color = colors.dust,
        textAlign = TextAlign.Center,
      )
    }
  }
}

@Composable
private fun KeeperNoticeBlock(
  notice: KeeperNotice,
  onClarify: (String) -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier,
) {
  val colors = LocalElsewhereColors.current
  val line = when (notice.kind) {
    KeeperNoticeKind.NO_MATCH_LANGUAGE -> {
      val language = notice.languageLabel
      val country = notice.country
      if (language.isNullOrBlank() || country.isNullOrBlank()) return
      stringResource(R.string.keeper_no_match_language, language, country)
    }
    KeeperNoticeKind.NO_MATCH_CITY -> {
      val city = notice.city ?: return
      stringResource(R.string.keeper_no_match_city, city)
    }
    KeeperNoticeKind.CLARIFY -> stringResource(R.string.keeper_clarify)
  }
  Column(
    modifier.fillMaxWidth().border(1.dp, colors.foilLine).padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(
      stringResource(R.string.keeper_ticket_eyebrow).uppercase(Locale.ROOT),
      style = MaterialTheme.typography.labelLarge,
      color = colors.foil,
    )
    Text(line, style = MaterialTheme.typography.headlineSmall, fontSize = 16.sp, lineHeight = 21.sp, color = colors.bone)
    notice.options.forEach { option ->
      val label = languageLabel(option) ?: return@forEach
      JourneyTextButton(label, colors.foil, { onClarify(option) })
    }
    JourneyTextButton(stringResource(R.string.keeper_invite_dismiss), colors.dust, onDismiss)
  }
}

@Composable
private fun KeeperPendingLine(modifier: Modifier) {
  val colors = LocalElsewhereColors.current
  Text(
    stringResource(R.string.keeper_pending),
    modifier = modifier.fillMaxWidth().heightIn(min = TargetMin).padding(vertical = 8.dp),
    style = MaterialTheme.typography.bodyMedium,
    color = colors.dust,
  )
}

@Composable
private fun KeeperTicketPanel(
  ticket: KeeperTicket,
  detour: KeeperDetour,
  actions: KeeperJourneyActions,
  modifier: Modifier,
) {
  val colors = LocalElsewhereColors.current
  val alpha = rememberJourneyAlpha(ticket.target.uuid + detour::class.simpleName)
  val eyebrow = stringResource(R.string.keeper_ticket_eyebrow)
  BoxWithConstraints(
    modifier.fillMaxWidth()
      .graphicsLayer { this.alpha = alpha }
      .background(colors.passportPaper)
      .border(1.dp, colors.passportPaperEdge)
      .semantics { paneTitle = eyebrow },
  ) {
    // The outer Desk has already measured the fixed player. Measure the actions
    // before the route. At extreme sizes the entire ticket scrolls as one unit.
    val compact = maxHeight < TargetMin * 2 + 16.dp
    val scroll = rememberScrollState()
    val actionLimit = (maxHeight - TargetMin).coerceAtLeast(TargetMin)
    Column(if (compact) Modifier.verticalScroll(scroll) else Modifier) {
      Column(
        (if (compact) Modifier else Modifier.weight(1f, fill = false).verticalScroll(scroll))
          .fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(eyebrow.uppercase(Locale.ROOT), style = MaterialTheme.typography.labelLarge, color = colors.passportInk0)
        TicketRoute(ticket)
        Text(
          ticketReason(ticket.offer),
          style = MaterialTheme.typography.headlineSmall,
          fontSize = 16.sp,
          lineHeight = 21.sp,
          color = colors.passportInk0,
        )
        DetourStatus(detour)
      }
      Column(
        (if (compact) Modifier else Modifier.heightIn(max = actionLimit).verticalScroll(rememberScrollState()))
          .fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        TicketActions(ticket, detour, actions)
      }
    }
  }
}

@Composable
private fun TicketRoute(ticket: KeeperTicket) {
  val colors = LocalElsewhereColors.current
  Row(
    Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    PlaceClock(ticket.offer.fromPlace ?: ticket.origin.country, ticket.origin, Modifier.weight(1f))
    Text("\u2192", style = MaterialTheme.typography.bodyMedium, color = colors.paperMuted)
    PlaceClock(ticket.offer.toPlace, ticket.target, Modifier.weight(1f))
  }
  Text(
    ticket.target.name,
    style = MaterialTheme.typography.titleSmall,
    color = colors.passportInk0,
  )
}

@Composable
private fun PlaceClock(place: String, station: Station, modifier: Modifier) {
  val colors = LocalElsewhereColors.current
  val now = LocalNightClock.current ?: Instant.now()
  val clock = if (station.hasCoordinates) station.localHourAndClock(now) else null
  Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
    if (place.isNotBlank()) {
      Text(
        place,
        style = MaterialTheme.typography.headlineSmall,
        fontSize = 18.sp,
        lineHeight = 22.sp,
        color = colors.passportInk0,
      )
    }
    if (clock != null) {
      val spoken = "${clock.second}, ${clock.first.label}, in $place"
      Text(
        "${clock.second}  ${clock.first.label}",
        style = MaterialTheme.typography.labelLarge.copy(
          fontFamily = AzeretMonoFamily,
          fontSize = 16.sp,
          lineHeight = 20.sp,
          letterSpacing = 0.sp,
        ),
        color = colors.paperHourColor(clock.first),
        modifier = Modifier.semantics { contentDescription = spoken },
      )
    }
  }
}

@Composable
private fun DetourStatus(detour: KeeperDetour) {
  val colors = LocalElsewhereColors.current
  val line = when (detour) {
    is KeeperDetour.Connecting -> stringResource(R.string.keeper_connecting, tidyForBar(detour.target.name))
    is KeeperDetour.Failed -> stringResource(R.string.keeper_failed, tidyForBar(detour.target.name))
    is KeeperDetour.Away -> if (detour.intent == com.elsewheremusic.app.data.KeeperJourneyIntent.CITY_MUSIC) {
      stringResource(R.string.keeper_away_city)
    } else {
      stringResource(R.string.keeper_away_language)
    }
    KeeperDetour.Idle -> return
  }
  Text(line, style = MaterialTheme.typography.bodyMedium, color = colors.passportInk0)
}

@Composable
private fun TicketActions(
  ticket: KeeperTicket,
  detour: KeeperDetour,
  actions: KeeperJourneyActions,
) {
  val colors = LocalElsewhereColors.current
  val connecting = detour is KeeperDetour.Connecting
  when (detour) {
    KeeperDetour.Idle, is KeeperDetour.Connecting -> {
      if (detour is KeeperDetour.Connecting && detour.returning) {
        JourneyTextButton(
          stringResource(R.string.keeper_return, tidyForBar(detour.origin.name)),
          colors.passportInk0,
          actions.onReturn,
          enabled = false,
        )
      } else {
        JourneyFillButton(
          stringResource(R.string.keeper_switch, tidyForBar(ticket.target.name)),
          enabled = !connecting,
        ) { actions.onSwitch(ticket.target) }
        if (detour is KeeperDetour.Idle) {
          val stay = ticket.offer.fromPlace?.let { stringResource(R.string.keeper_stay, it) }
            ?: stringResource(R.string.keeper_stay_here)
          JourneyTextButton(stay, colors.passportInk0, actions.onStay)
        }
      }
    }
    is KeeperDetour.Away -> {
      JourneyTextButton(
        stringResource(R.string.keeper_return, tidyForBar(detour.origin.name)),
        colors.passportInk0,
        actions.onReturn,
      )
    }
    is KeeperDetour.Failed -> {
      JourneyFillButton(stringResource(R.string.keeper_retry, tidyForBar(detour.target.name))) {
        actions.onRetry()
      }
      if (!detour.returning) {
        JourneyTextButton(
          stringResource(R.string.keeper_return, tidyForBar(detour.origin.name)),
          colors.passportInk0,
          actions.onReturn,
        )
      }
    }
  }
}

@Composable
private fun ticketReason(offer: KeeperOffer): String = when (offer.intent) {
  com.elsewheremusic.app.data.KeeperJourneyIntent.LANGUAGE_ABROAD -> {
    val from = offer.fromPlace
    if (from.isNullOrBlank()) {
      stringResource(R.string.keeper_reason_language_no_place, offer.targetName, offer.toPlace, offer.languageLabel)
    } else {
      stringResource(R.string.keeper_reason_language, offer.targetName, offer.toPlace, offer.languageLabel, from)
    }
  }
  com.elsewheremusic.app.data.KeeperJourneyIntent.CITY_MUSIC ->
    stringResource(R.string.keeper_reason_city_music, offer.targetName, offer.city ?: offer.toPlace)
}

@Composable
private fun JourneyFillButton(label: String, enabled: Boolean = true, onClick: () -> Unit) {
  val colors = LocalElsewhereColors.current
  Box(
    Modifier
      .fillMaxWidth()
      .heightIn(min = TargetMin)
      .background(if (enabled) colors.passportInk0 else colors.passportInk0.copy(alpha = 0.4f))
      .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
      .padding(horizontal = 12.dp, vertical = 8.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.passportPaper, textAlign = TextAlign.Center)
  }
}

@Composable
private fun JourneyTextButton(
  label: String,
  color: androidx.compose.ui.graphics.Color,
  onClick: () -> Unit,
  enabled: Boolean = true,
) {
  Text(
    label,
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = TargetMin)
      .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
      .padding(horizontal = 12.dp, vertical = 8.dp),
    style = MaterialTheme.typography.bodyMedium,
    color = if (enabled) color else color.copy(alpha = 0.5f),
    textAlign = TextAlign.Center,
  )
}

@Composable
private fun rememberJourneyAlpha(key: Any?): Float {
  val reduced = LocalReducedMotion.current
  val alpha = remember(key, reduced) { Animatable(if (keeperJourneyFadeMillis(reduced) == 0) 1f else 0f) }
  LaunchedEffect(key, reduced) {
    val millis = keeperJourneyFadeMillis(reduced)
    if (millis == 0) alpha.snapTo(1f) else alpha.animateTo(1f, tween(millis, easing = SettleEasing))
  }
  return alpha.value
}

private fun tidyForBar(name: String): String = com.elsewheremusic.app.data.tidyStationName(name)
