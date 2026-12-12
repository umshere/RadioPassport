package com.elsewheremusic.app

import com.elsewheremusic.app.audio.CastStatus
import com.elsewheremusic.app.audio.canPlayJourneyStation
import com.elsewheremusic.app.data.KeeperDetour
import com.elsewheremusic.app.data.KeeperJourneyController
import com.elsewheremusic.app.data.KeeperJourneyFixture
import com.elsewheremusic.app.data.KeeperJourneyIntent.CITY_MUSIC
import com.elsewheremusic.app.data.KeeperJourneyIntent.LANGUAGE_ABROAD
import com.elsewheremusic.app.data.KeeperJourneyResponse
import com.elsewheremusic.app.data.KeeperJourneyStep
import com.elsewheremusic.app.data.KeeperNoticeKind
import com.elsewheremusic.app.data.KeeperResponseOutcome
import com.elsewheremusic.app.data.KeeperSignal
import com.elsewheremusic.app.data.KeeperTextRoute
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.data.curatedJourneyStation
import com.elsewheremusic.app.data.routeKeeperQuestion
import org.junit.Assert.*
import org.junit.Test

class KeeperProposalTest {
  private val mango = curatedJourneyStation("ew-curated-radio-mango")!!
  private val rainbow = curatedJourneyStation("ew-curated-fm-rainbow-kochi")!!
  private val suno = curatedJourneyStation("ew-curated-radio-suno-917")!!
  private val kochi = curatedJourneyStation("ew-curated-akashvani-kochi")!!
  private var failed = emptySet<String>()
  private var casting = false

  private fun desk(origin: Station = mango, extra: List<Station> = emptyList()): KeeperJourneyController {
    val keeper = KeeperJourneyController(
      readQueue = { listOf(origin) },
      available = {
        it.uuid !in failed && canPlayJourneyStation(it, if (casting) CastStatus.CONNECTED else CastStatus.OFF, casting)
      },
      resolve = { id -> extra.firstOrNull { it.uuid == id } ?: curatedJourneyStation(id) },
    )
    keeper.setForeground(true)
    keeper.openVisit()
    keeper.onRoom(origin, KeeperSignal.LIVE, 5, false, false)
    return keeper
  }

  private fun KeeperJourneyController.complete(
    step: KeeperJourneyStep,
    body: KeeperJourneyResponse = KeeperJourneyFixture.respond(step.request!!)!!,
  ) = onResponse(step.generation, Result.success(body))

  private fun KeeperJourneyController.threshold() = onRoom(mango, KeeperSignal.LIVE, 60, false, false)

  @Test fun manualStayDoesNotCreateAnInvitationAndInterruptedOffersStayConsumed() {
    val desk = desk()
    desk.complete(desk.manual(LANGUAGE_ABROAD, mango, null))
    assertNotNull(desk.ui.ticket)
    assertNull(desk.ui.offer)
    assertNull(desk.closeTicket().tune)
    assertFalse(desk.ui.offerVisible)
    assertFalse(desk.ui.eligible)
    desk.complete(desk.threshold())
    assertTrue(desk.ui.offerVisible)
    desk.openTicket()
    desk.onRoom(mango, KeeperSignal.PAUSED, 0, false, false)
    assertNull(desk.ui.ticket)
    assertNull(desk.threshold().request)
    assertNull(desk.ui.offer)
  }

  @Test fun verifyOriginStreamAndRejectSameSignalMissingCountryAndExplicitExclusion() {
    val spoof = mango.copy(streamUrl = suno.url)
    assertNull(desk(spoof).manual(LANGUAGE_ABROAD, spoof, null).request)
    for (invalid in listOf(
      suno.copy(streamUrl = mango.url.replace("https:", "http:") + "#copy"),
      suno.copy(countryCode = null), suno.copy(country = ""), suno.copy(countryCode = "ZZ"),
    )) {
      val keeper = desk(extra = listOf(invalid))
      assertEquals(KeeperResponseOutcome.Dropped, keeper.complete(keeper.manual(LANGUAGE_ABROAD, mango, null)))
      assertNull(keeper.ui.ticket)
    }
    val keeper = desk()
    keeper.complete(keeper.manual(LANGUAGE_ABROAD, mango, "Keep Malayalam outside Qatar"))
    assertNull(keeper.ui.ticket)
    assertEquals("Qatar", keeper.ui.notice?.country)
  }

  @Test fun requireCityCountryAndFormatReasonTogether() {
    for (target in listOf(kochi, kochi.copy(country = "Qatar", countryCode = "QA"), kochi.copy(city = null))) {
      val keeper = desk(extra = listOf(target))
      val step = keeper.manual(CITY_MUSIC, mango, "Same city, less talk")
      val proposal = KeeperJourneyFixture.respond(step.request!!, musicFormatConfirmed = true)!!
      keeper.complete(step, proposal)
      assertEquals(target == kochi, keeper.ui.ticket != null)
    }
    val keeper = desk()
    val step = keeper.manual(CITY_MUSIC, mango, null)
    val proposal = KeeperJourneyFixture.respond(step.request!!, musicFormatConfirmed = true)!!
    keeper.complete(step, proposal.copy(reason = "same_language_other_country"))
    assertNull(keeper.ui.ticket)
  }

  @Test fun incompatibleOrFailedCandidateGetsOneChoiceOnlyRematchAndNoImplicitTune() {
    val other = suno.copy(uuid = "second", streamUrl = "https://radio.example/other.mp3")
    val keeper = desk(extra = listOf(other))
    failed = setOf(suno.uuid, other.uuid)
    val typed = keeper.manual(LANGUAGE_ABROAD, mango, "Keep Malayalam but take me outside India")
    val retry = (keeper.complete(typed) as KeeperResponseOutcome.Rematch).step
    assertNull(keeper.ui.ticket)
    assertNull(retry.queue)
    assertNull(retry.tune)
    val wire = checkNotNull(retry.request)
    assertNull(wire.question)
    assertEquals("language_abroad", wire.choice)
    assertEquals("ml", wire.language)
    assertEquals(listOf(suno.uuid), wire.excludedIds)
    val alternate = KeeperJourneyFixture.respond(typed.request!!)!!.copy(targetId = other.uuid)
    assertEquals(KeeperResponseOutcome.Applied, keeper.complete(retry, alternate))
    assertEquals(KeeperNoticeKind.NO_MATCH_LANGUAGE, keeper.ui.notice?.kind)
    assertNull(keeper.ui.ticket)
    assertNull(keeper.confirmSwitch(other).tune)
  }

  @Test fun resolvedRematchKeepsOriginalExclusionAndRequiresAnotherTap() {
    failed = setOf(suno.uuid)
    val alternate = suno.copy(
      uuid = "second", streamUrl = "https://radio.example/other.mp3",
      countryCode = "US", country = "United States", city = "Boston",
    )
    for (excluded in listOf("India", "the United States")) {
      val keeper = desk(extra = listOf(alternate))
      val first = keeper.manual(LANGUAGE_ABROAD, mango, "Keep Malayalam outside $excluded")
      val retry = (keeper.complete(first) as KeeperResponseOutcome.Rematch).step
      val proposal = KeeperJourneyFixture.respond(first.request!!)!!.copy(targetId = alternate.uuid)
      keeper.complete(retry, proposal)
      assertEquals(KeeperDetour.Idle, keeper.ui.detour)
      if (excluded == "India") {
        assertEquals(alternate, keeper.ui.ticket?.target)
        assertNull(keeper.confirmSwitch(suno).tune)
        assertEquals(alternate, keeper.confirmSwitch(alternate).tune)
      } else {
        assertNull(keeper.ui.ticket)
        assertEquals("United States", keeper.ui.notice?.country)
      }
    }
  }

  @Test fun changingTransportAfterPreviewRechecksBeforeAnyQueueMutation() {
    val ip = suno.copy(streamUrl = "http://192.0.2.1/radio")
    val keeper = desk(extra = listOf(ip))
    keeper.complete(keeper.manual(LANGUAGE_ABROAD, mango, null))
    assertEquals(ip, keeper.ui.ticket?.target)
    casting = true
    val refused = keeper.confirmSwitch(ip)
    assertNull(refused.tune)
    assertNull(refused.queue)
    assertEquals(listOf(ip.uuid), refused.request?.excludedIds)
    assertNull(keeper.ui.ticket)
    keeper.complete(refused)
    assertEquals(KeeperNoticeKind.NO_MATCH_LANGUAGE, keeper.ui.notice?.kind)
    assertEquals(KeeperDetour.Idle, keeper.ui.detour)
    val alreadyCasting = desk(extra = listOf(ip))
    val first = alreadyCasting.manual(LANGUAGE_ABROAD, mango, null)
    assertTrue(alreadyCasting.complete(first) is KeeperResponseOutcome.Rematch)
    assertNull(alreadyCasting.ui.ticket)
  }

  @Test fun lateAutomaticResponseAndCompetingControlsCannotReplaceAnOwnedTune() {
    val keeper = desk()
    val old = keeper.threshold()
    val manual = keeper.manual(LANGUAGE_ABROAD, mango, null)
    keeper.complete(manual)
    assertNull(keeper.manual(CITY_MUSIC, mango, null).request)
    val attempt = keeper.confirmSwitch(suno)
    assertEquals(suno, attempt.tune)
    assertNull(keeper.manual(LANGUAGE_ABROAD, mango, null).request)
    assertEquals(KeeperResponseOutcome.Dropped, keeper.complete(old))
    assertNull(keeper.ui.offer)
    assertNull(keeper.ui.ticket)
    assertTrue(keeper.ui.detour is KeeperDetour.Connecting)
    val changed = desk()
    val pending = changed.manual(LANGUAGE_ABROAD, mango, null)
    changed.onRoom(suno, KeeperSignal.LIVE, 1, false, false)
    assertEquals(KeeperResponseOutcome.Dropped, changed.complete(pending))
  }

  @Test fun onlyCompleteReturnCommandsAreLocal() {
    for (text in listOf("Take me back to the 80s", "Back to another station", "return to", "go back in time")) {
      assertEquals(KeeperTextRoute.Ask, routeKeeperQuestion(text, true))
    }
    assertEquals(KeeperTextRoute.LocalReturn, routeKeeperQuestion(" Please take me back! ", true))
    assertEquals(KeeperTextRoute.Ask, routeKeeperQuestion("take me back", false))
  }

  @Test fun typedLanguageClarificationAndLengthStayBoundToOriginalRequest() {
    val english = "Keep English outside the United States"
    val keeper = desk(rainbow)
    assertNull(keeper.manual(LANGUAGE_ABROAD, rainbow, "x".repeat(201)).request)
    val step = keeper.manual(LANGUAGE_ABROAD, rainbow, english)
    val typed = checkNotNull(step.request)
    assertNull(typed.language)
    assertEquals(english, typed.question)
    keeper.complete(step)
    assertEquals("English", keeper.ui.notice?.languageLabel)
    assertEquals("United States", keeper.ui.notice?.country)

    val question = "Keep the same language outside the United States"
    val ask = keeper.manual(LANGUAGE_ABROAD, rainbow, question)
    assertNull(ask.request!!.language)
    keeper.complete(ask)
    assertEquals(listOf("ml", "en"), keeper.ui.notice?.options)
    assertNull(keeper.clarify("hi").request)
    val selected = keeper.clarify("en")
    val choice = checkNotNull(selected.request)
    assertEquals(question, choice.question)
    assertNull(choice.choice)
    assertEquals("en", choice.language)
    keeper.complete(selected)
    assertEquals("English", keeper.ui.notice?.languageLabel)
    assertEquals("United States", keeper.ui.notice?.country)
  }

  @Test fun clarificationRejectsUnknownDuplicateAndUnlistedCodes() {
    for (options in listOf(listOf("hi"), listOf("en", "en"), listOf("ml", "vendor text"), emptyList())) {
      val keeper = desk(rainbow)
      val step = keeper.manual(LANGUAGE_ABROAD, rainbow, "Same language abroad")
      val invalid = KeeperJourneyFixture.respond(step.request!!)!!.copy(options = options)
      assertEquals(KeeperResponseOutcome.Dropped, keeper.complete(step, invalid))
      assertNull(keeper.ui.notice)
    }
  }

  @Test fun foregroundAndCompatibleOfferMustCoincideAndQuietInvalidatesWork() {
    val keeper = desk()
    keeper.setForeground(false)
    assertNull(keeper.threshold().request)
    val request = keeper.setForeground(true)
    keeper.setSurfaceBlocked(true)
    keeper.complete(request)
    assertFalse(keeper.ui.eligible)
    keeper.setForeground(false)
    keeper.setSurfaceBlocked(false)
    assertFalse(keeper.ui.eligible)
    keeper.setForeground(true)
    assertTrue(keeper.ui.eligible)
    keeper.setQuiet(true)
    keeper.setQuiet(false)
    assertNull(keeper.ui.offer)
    keeper.closeVisit()
    val next = keeper.openVisit()
    keeper.setQuiet(true)
    keeper.setQuiet(false)
    assertEquals(KeeperResponseOutcome.Dropped, keeper.complete(next))
    assertFalse(keeper.ui.eligible)
    assertNull(keeper.ui.offer)
    assertNull(keeper.threshold().request)
  }
}
