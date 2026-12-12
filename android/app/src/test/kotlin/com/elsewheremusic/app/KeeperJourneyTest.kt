package com.elsewheremusic.app

import android.content.res.Configuration
import com.elsewheremusic.app.data.CuratedStations
import com.elsewheremusic.app.data.KEEPER_JOURNEY_FADE_MILLIS
import com.elsewheremusic.app.data.KEEPER_JOURNEY_FIXTURE_INSTANT
import com.elsewheremusic.app.data.KEEPER_JOURNEY_MIN_TARGET_DP
import com.elsewheremusic.app.data.KEEPER_JOURNEY_VERSION
import com.elsewheremusic.app.data.KeeperDetour
import com.elsewheremusic.app.data.KeeperJourneyController
import com.elsewheremusic.app.data.KeeperJourneyCopy
import com.elsewheremusic.app.data.KeeperJourneyFixture
import com.elsewheremusic.app.data.KeeperJourneyIntent
import com.elsewheremusic.app.data.KeeperJourneyRequest
import com.elsewheremusic.app.data.KeeperJourneyResponse
import com.elsewheremusic.app.data.KeeperJourneyUi
import com.elsewheremusic.app.data.KeeperResponseOutcome
import com.elsewheremusic.app.data.KeeperSignal
import com.elsewheremusic.app.data.KeeperTextRoute
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.data.isCarUiMode
import com.elsewheremusic.app.data.journeyClock
import com.elsewheremusic.app.data.keeperJourneyFadeMillis
import com.elsewheremusic.app.data.keeperJourneyHttpAccepted
import com.elsewheremusic.app.data.routeKeeperQuestion
import com.elsewheremusic.app.data.tidyStationName
import com.elsewheremusic.app.data.usesKeeperJourneyFixture
import com.elsewheremusic.app.data.verifiedCity
import com.elsewheremusic.app.data.verifiedPlace
import com.elsewheremusic.app.ui.HallUiState
import java.io.File
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * K05, K06 and K09 against the journey fixture. Names follow the scenario titles.
 * The player and the queue stay outside this class: Stay and Back return no tune.
 */
class KeeperJourneyTest {
  private val mango = curated("ew-curated-radio-mango")
  private val suno = curated("ew-curated-radio-suno-917")
  private val kochi = curated("ew-curated-akashvani-kochi")
  private val olive = curated("ew-curated-radio-olive-1063")
  private val queue = listOf(mango, suno)

  @Test
  fun aSingleInvitationAtTheRightMoment() {
    val keeper = desk()
    assertNull(keeper.onRoom(mango, KeeperSignal.LIVE, 59, reconnecting = false, quiet = false).request)
    val first = keeper.onRoom(mango, KeeperSignal.LIVE, 60, reconnecting = false, quiet = false)
    val early = first.request
    assertNotNull(early)
    assertEquals(KEEPER_JOURNEY_VERSION, early!!.v)
    assertEquals(mango.uuid, early.originId)
    assertEquals(KeeperJourneyIntent.LANGUAGE_ABROAD.wire, early.choice)
    assertEquals("ml", early.language)
    assertNull(early.question)

    assertNull(keeper.onRoom(mango, KeeperSignal.LIVE, 61, reconnecting = false, quiet = false).request)
    val proposal = KeeperJourneyFixture.respond(early)
    assertEquals(KeeperResponseOutcome.Applied, keeper.onResponse(first.generation, Result.success(proposal!!)))
    val offer = keeper.ui.offer
    assertNotNull(offer)
    assertTrue(keeper.ui.offerVisible)
    assertNull(keeper.ui.ticket)
    assertEquals("Malayalam is on air in Doha too.", offer!!.inviteLine())
    assertEquals("Show me where", KeeperJourneyCopy.INVITE_ACTION)
    assertFalse(offer.inviteLine().contains("FM"))

    assertNull(keeper.onRoom(mango, KeeperSignal.LIVE, 120, reconnecting = false, quiet = false).request)
    keeper.dismissOffer()
    assertNull(keeper.ui.offer)
    assertNull(keeper.onRoom(mango, KeeperSignal.LIVE, 180, reconnecting = false, quiet = false).request)

    keeper.closeVisit()
    assertNotNull(keeper.openVisit().request)
  }

  @Test
  fun aSingleInvitation_arrivingAfterTheStampStillOffersOnce() {
    val keeper = controller()
    keeper.onRoom(mango, KeeperSignal.LIVE, 60, reconnecting = false, quiet = false)
    assertFalse(keeper.ui.eligible)
    val opening = keeper.openVisit()
    assertNotNull(opening.request)
    assertTrue(keeper.ui.eligible)
  }

  @Test
  fun respectListenerAttention_quietKeeperIsOn() {
    val keeper = desk()
    val step = keeper.onRoom(mango, KeeperSignal.LIVE, 90, reconnecting = false, quiet = true)
    assertNull(step.request)
    assertFalse(keeper.ui.eligible)
    assertFalse(keeper.ui.offerVisible)
    assertNull(keeper.ui.ticket)
  }

  @Test
  fun respectListenerAttention_aSheetOrKeyboardIsOpen() {
    val sheet = desk()
    sheet.setSurfaceBlocked(true)
    val hidden = sheet.onRoom(mango, KeeperSignal.LIVE, 60, reconnecting = false, quiet = false)
    assertNull(hidden.request)
    assertTrue(sheet.ui.eligible)
    assertFalse(sheet.ui.offerVisible)
    val released = sheet.setSurfaceBlocked(false)
    assertNotNull(released.request)

    val keyboard = desk()
    keyboard.setInputFocused(true)
    assertNull(keyboard.onRoom(mango, KeeperSignal.LIVE, 60, reconnecting = false, quiet = false).request)
    assertTrue(keyboard.ui.eligible)
    assertNotNull(keyboard.setInputFocused(false).request)
  }

  @Test
  fun respectListenerAttention_bufferingOrReconnecting() {
    val keeper = desk()
    assertNull(keeper.onRoom(mango, KeeperSignal.BUFFERING, 60, reconnecting = false, quiet = false).request)
    assertFalse(keeper.ui.eligible)
    assertNull(keeper.onRoom(mango, KeeperSignal.LIVE, 60, reconnecting = true, quiet = false).request)
    assertFalse(keeper.ui.eligible)
    assertNotNull(keeper.onRoom(mango, KeeperSignal.LIVE, 60, reconnecting = false, quiet = false).request)
  }

  @Test
  fun respectListenerAttention_noCompatibleMatch() {
    val keeper = desk(suno)
    val step = keeper.onRoom(suno, KeeperSignal.LIVE, 60, reconnecting = false, quiet = false)
    val body = KeeperJourneyFixture.respond(step.request!!)
    assertEquals("no_match", body!!.status)
    assertEquals(KeeperResponseOutcome.Applied, keeper.onResponse(step.generation, Result.success(body)))
    assertNull(keeper.ui.offer)
    assertNull(keeper.ui.notice)
    assertNull(keeper.ui.ticket)
    assertFalse(keeper.ui.offerVisible)
  }

  @Test
  fun respectListenerAttention_theListenerIsInACarSurface() {
    val keeper = desk()
    keeper.setCarSurface(true)
    val blocked = keeper.onRoom(mango, KeeperSignal.LIVE, 60, reconnecting = false, quiet = false)
    assertNull(blocked.request)
    assertTrue(keeper.ui.eligible)
    assertFalse(keeper.ui.offerVisible)
    assertTrue(isCarUiMode(Configuration.UI_MODE_TYPE_CAR))
    assertFalse(isCarUiMode(Configuration.UI_MODE_TYPE_NORMAL))
    assertNotNull(keeper.setCarSurface(false).request)
  }

  @Test
  fun inspectATicketWhileContinuingToListen() {
    val keeper = desk()
    val fetch = keeper.onRoom(mango, KeeperSignal.LIVE, 60, reconnecting = false, quiet = false)
    keeper.onResponse(fetch.generation, Result.success(KeeperJourneyFixture.respond(fetch.request!!)!!))
    val opened = keeper.openTicket()
    assertTrue(opened.changed)
    assertNull(opened.tune)
    val ticket = keeper.ui.ticket
    assertNotNull(ticket)
    assertEquals("Kochi", ticket!!.offer.fromPlace)
    assertEquals("Doha", ticket.offer.toPlace)
    assertEquals("Radio Suno 91.7 FM", ticket.target.name)
    assertEquals("Malayalam", ticket.offer.languageLabel)
    assertEquals("20:40", journeyClock(mango, KEEPER_JOURNEY_FIXTURE_INSTANT))
    assertEquals("18:10", journeyClock(suno, KEEPER_JOURNEY_FIXTURE_INSTANT))
    assertEquals("Keeper\u2019s notebook \u00b7 Return ticket", KeeperJourneyCopy.TICKET_EYEBROW)
    assertEquals("Listen to Radio Suno", KeeperJourneyCopy.switch(ticket.offer.targetShortName))
    assertEquals("Stay in Kochi", KeeperJourneyCopy.stay(ticket.offer.fromPlace))
    assertTrue(ticket.offer.reasonLine().contains("Radio Suno 91.7 FM"))
    assertTrue(keeper.ui.detour is KeeperDetour.Idle)

    val stay = keeper.closeTicket()
    assertNull(stay.tune)
    assertNull(keeper.ui.ticket)
    assertTrue(keeper.ui.offerVisible)
    assertTrue(keeper.ui.detour is KeeperDetour.Idle)
  }

  @Test
  fun aDirectRequestNeedsNoTypingLesson() {
    val asked = "Keep Malayalam but take me outside India"
    assertTrue(routeKeeperQuestion(asked, detourActive = false) is KeeperTextRoute.Journey)
    assertTrue(routeKeeperQuestion("Where is this?", detourActive = false) is KeeperTextRoute.Ask)
    assertTrue(routeKeeperQuestion("What\u2019s playing?", detourActive = false) is KeeperTextRoute.Ask)
    assertTrue(routeKeeperQuestion("Tell me about Kochi", detourActive = false) is KeeperTextRoute.Ask)
    assertTrue(routeKeeperQuestion("take me back", detourActive = false) is KeeperTextRoute.Ask)
    assertTrue(routeKeeperQuestion("take me back", detourActive = true) is KeeperTextRoute.LocalReturn)

    val keeper = desk()
    val typed = keeper.manual(KeeperJourneyIntent.LANGUAGE_ABROAD, mango, asked)
    assertNull(typed.request!!.choice)
    assertEquals(asked, typed.request.question)
    val typedBody = KeeperJourneyFixture.respond(typed.request)
    keeper.onResponse(typed.generation, Result.success(typedBody!!))
    assertEquals(suno.uuid, keeper.ui.ticket?.target?.uuid)
    assertFalse(keeper.ui.offerVisible)

    val chip = desk()
    val tapped = chip.manual(KeeperJourneyIntent.LANGUAGE_ABROAD, mango, question = null)
    assertEquals(KeeperJourneyIntent.LANGUAGE_ABROAD.wire, tapped.request!!.choice)
    assertNull(tapped.request.question)
    chip.onResponse(tapped.generation, Result.success(KeeperJourneyFixture.respond(tapped.request)!!))
    assertEquals(keeper.ui.ticket?.offer?.targetId, chip.ui.ticket?.offer?.targetId)
    assertEquals(keeper.ui.ticket?.offer?.inviteLine(), chip.ui.ticket?.offer?.inviteLine())
  }

  @Test
  fun ignoreStaleOrFutureResponses() {
    val keeper = desk()
    val fetch = keeper.onRoom(mango, KeeperSignal.LIVE, 60, reconnecting = false, quiet = false)
    val stale = KeeperJourneyFixture.respond(fetch.request!!)!!
    keeper.onUnrelatedTune()
    assertEquals(KeeperResponseOutcome.Dropped, keeper.onResponse(fetch.generation, Result.success(stale)))
    assertNull(keeper.ui.ticket)
    assertTrue(keeper.ui.detour is KeeperDetour.Idle)

    assertDropped { it.copy(v = 9) }
    assertDropped { Result.failure<KeeperJourneyResponse>(IllegalStateException("journey version")) }
    assertDropped { it.copy(targetId = "not-a-station") }
    assertDropped { it.copy(originId = olive.uuid) }

    val closed = desk()
    val pending = closed.manual(KeeperJourneyIntent.LANGUAGE_ABROAD, mango, question = null)
    closed.closeVisit()
    assertEquals(
      KeeperResponseOutcome.Dropped,
      closed.onResponse(pending.generation, Result.success(KeeperJourneyFixture.respond(pending.request!!)!!)),
    )
    assertNull(closed.ui.ticket)
    assertNull(closed.ui.offer)
  }

  @Test
  fun backResizeAndAccessibility() {
    val keeper = offered()
    val ticket = keeper.ui.ticket
    assertSame(ticket, keeper.noteConfigurationChange())
    assertNull(keeper.openVisit().request)
    assertSame(ticket, keeper.noteConfigurationChange())
    val back = keeper.closeTicket()
    assertNull(back.tune)
    assertNull(keeper.ui.ticket)
    assertEquals(48, KEEPER_JOURNEY_MIN_TARGET_DP)

    val ticketSource = projectFile("src/main/kotlin/com/elsewheremusic/app/ui/night/desk/ReturnTicket.kt").readText()
    val deskSource = projectFile("src/main/kotlin/com/elsewheremusic/app/ui/night/desk/DeskScreen.kt").readText()
    assertTrue(ticketSource.contains("heightIn(min = TargetMin)"))
    assertTrue(ticketSource.contains("KEEPER_JOURNEY_MIN_TARGET_DP.dp"))
    assertTrue(ticketSource.contains("paneTitle"))
    assertTrue(ticketSource.contains("keeper_open_ticket"))
    assertTrue(ticketSource.contains("keeper_dismiss_invitation"))
    assertTrue(ticketSource.contains("Role.Button"))
    assertFalse(ticketSource.contains("Color(0x"))
    assertTrue(deskSource.contains("if (ticketOpen) return@LaunchedEffect"))
    assertTrue(projectFile("src/main/kotlin/com/elsewheremusic/app/ui/night/NightRoot.kt").readText().contains("BackLayer.TICKET"))
    copyMatchesStrings()
  }

  @Test
  fun useArtAndMotionToShowRealChanges() {
    assertEquals(0, keeperJourneyFadeMillis(reducedMotion = true))
    val fade = keeperJourneyFadeMillis(reducedMotion = false)
    assertTrue(fade in 180..300)
    assertEquals(KEEPER_JOURNEY_FADE_MILLIS, fade)

    val keeper = offered()
    val line = keeper.ui.ticket?.offer?.awayLine()
    val first = keeper.confirmSwitch(suno, queue)
    assertEquals(suno.uuid, first.tune?.uuid)
    assertTrue(keeper.ui.detour is KeeperDetour.Connecting)
    val second = keeper.confirmSwitch(suno, queue)
    assertNull(second.tune)
    assertFalse(second.changed)
    assertTrue(keeper.ui.detour is KeeperDetour.Connecting)

    keeper.onRoom(suno, KeeperSignal.LIVE, 1, reconnecting = false, quiet = false, playbackGeneration = first.playbackGeneration)
    val away = keeper.ui.detour as KeeperDetour.Away
    assertEquals(suno.uuid, away.target.uuid)
    assertEquals(mango.uuid, away.origin.uuid)
    assertEquals(KeeperJourneyCopy.AWAY_LANGUAGE, line)
    assertNull(keeper.ui.ticket)

    val returning = keeper.confirmReturn()
    assertEquals(mango.uuid, returning.tune?.uuid)
    val connecting = keeper.ui.detour as KeeperDetour.Connecting
    assertTrue(connecting.returning)
    keeper.onRoom(mango, KeeperSignal.LIVE, 1, reconnecting = false, quiet = false, playbackGeneration = returning.playbackGeneration)
    assertTrue(keeper.ui.detour is KeeperDetour.Idle)
  }

  @Test
  fun anUnrelatedTuneSupersedesTheDetour() {
    val keeper = offered()
    val first = keeper.confirmSwitch(suno, queue)
    keeper.onRoom(suno, KeeperSignal.LIVE, 2, reconnecting = false, quiet = false, playbackGeneration = first.playbackGeneration)
    assertTrue(keeper.ui.detour is KeeperDetour.Away)
    keeper.onUnrelatedTune()
    assertTrue(keeper.ui.detour is KeeperDetour.Idle)
    assertNull(keeper.ui.ticket)
    assertNull(keeper.confirmReturn().tune)
  }

  @Test
  fun aDestinationFailsAfterConfirmation_oneRetryThenReturn() {
    val keeper = offered()
    val first = keeper.confirmSwitch(suno, queue)
    keeper.onRoom(suno, KeeperSignal.ERROR, 0, reconnecting = false, quiet = false, playbackGeneration = first.playbackGeneration)
    val failed = keeper.ui.detour as KeeperDetour.Failed
    assertEquals(suno.uuid, failed.target.uuid)
    assertFalse(failed.returning)
    val retry = keeper.confirmRetry()
    assertEquals(suno.uuid, retry.tune?.uuid)
    assertTrue(keeper.ui.detour is KeeperDetour.Connecting)
    val ignored = keeper.confirmSwitch(suno, queue)
    assertNull(ignored.tune)
  }

  @Test
  fun missingArtAndUncertainGeography() {
    val uncertain = suno.copy(
      uuid = "qa-no-clock",
      city = null,
      state = "Doha",
      latitude = null,
      longitude = null,
      favicon = "",
    )
    assertNull(journeyClock(uncertain, KEEPER_JOURNEY_FIXTURE_INSTANT))
    assertNull(verifiedCity(uncertain))
    assertEquals("Qatar", verifiedPlace(uncertain))
    assertNull(verifiedCity(mango.copy(city = null, state = "Kerala")))
    assertEquals("India", verifiedPlace(mango.copy(city = " ", state = "Kerala")))

    val keeper = controller(uncertain)
    keeper.openVisit()
    val step = keeper.manual(KeeperJourneyIntent.LANGUAGE_ABROAD, mango, question = null)
    val body = KeeperJourneyResponse(
      v = 1,
      originId = mango.uuid,
      status = "proposal",
      intent = KeeperJourneyIntent.LANGUAGE_ABROAD.wire,
      targetId = uncertain.uuid,
      reason = "same_language_other_country",
      language = "ml",
    )
    assertEquals(KeeperResponseOutcome.Applied, keeper.onResponse(step.generation, Result.success(body)))
    val ticket = keeper.ui.ticket
    assertNotNull(ticket)
    assertEquals("Qatar", ticket!!.offer.toPlace)
    assertNull(verifiedCity(ticket.target))
    assertEquals("", ticket.target.favicon)
    val tune = keeper.confirmSwitch(uncertain, listOf(uncertain))
    assertEquals(uncertain.uuid, tune.tune?.uuid)
  }

  @Test
  fun previewFixtureAnswersWithoutAServer() {
    assertFalse(usesKeeperJourneyFixture("com.elsewheremusic.app", enabled = true))
    assertFalse(usesKeeperJourneyFixture("com.elsewheremusic.app.preview", enabled = false))
    assertTrue(usesKeeperJourneyFixture("com.elsewheremusic.app.preview", enabled = true))
    assertFalse(KeeperJourneyUi().enabled)
    assertFalse(HallUiState().keeperJourney.enabled)
    assertEquals(KeeperJourneyUi(), HallUiState().keeperJourney)

    val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; explicitNulls = false }
    val request = json.decodeFromString(
      KeeperJourneyRequest.serializer(),
      """{"v":1,"originId":"ew-curated-radio-mango","choice":"language_abroad","language":"ml"}""",
    )
    val proposal = KeeperJourneyFixture.respond(request)
    assertEquals("ew-curated-radio-suno-917", proposal?.targetId)
    assertEquals("proposal", proposal?.status)
    val encoded = json.encodeToString(KeeperJourneyResponse.serializer(), proposal!!)
    assertTrue(encoded.contains("\"v\":1"))
    assertTrue(encoded.contains("same_language_other_country"))

    val city = KeeperJourneyRequest(originId = mango.uuid, choice = "city_music", language = "ml")
    assertEquals("no_match", KeeperJourneyFixture.respond(city, musicFormatConfirmed = false)?.status)
    val overridden = KeeperJourneyFixture.respond(city, musicFormatConfirmed = true)
    assertEquals("proposal", overridden?.status)
    assertEquals(kochi.uuid, overridden?.targetId)

    val excluded = request.copy(excludedIds = listOf(suno.uuid))
    assertEquals("no_match", KeeperJourneyFixture.respond(excluded)?.status)
    assertNull(KeeperJourneyFixture.respond(request.copy(choice = "language_abroad", question = "also")))
    assertNull(KeeperJourneyFixture.respond(request.copy(excludedIds = listOf("a", "a"))))
    runBlocking {
      assertTrue(KeeperJourneyFixture.request(request.copy(question = "also")).isFailure)
    }

    assertTrue(keeperJourneyHttpAccepted(200))
    assertFalse(keeperJourneyHttpAccepted(201))
    assertFalse(keeperJourneyHttpAccepted(400))
    assertFalse(keeperJourneyHttpAccepted(404))

    val gradle = projectFile("build.gradle.kts").readText()
    assertTrue(gradle.contains("""(findProperty("keeperJourney") as? String)?.toBoolean() ?: false"""))
    assertTrue(gradle.contains("""applicationId = "com.elsewheremusic.app""""))
    assertTrue(gradle.contains("versionCode = 14"))
    val viewModel = projectFile("src/main/kotlin/com/elsewheremusic/app/ui/ElsewhereViewModel.kt").readText()
    assertTrue(viewModel.contains("if (BuildConfig.KEEPER_JOURNEY)"))
    assertTrue(viewModel.contains("playStation(next, step.playbackGeneration)"))
    val desk = projectFile("src/main/kotlin/com/elsewheremusic/app/ui/night/desk/DeskScreen.kt").readText()
    assertTrue(desk.contains("if (journey.enabled)"))
  }

  private fun assertDropped(mutate: (KeeperJourneyResponse) -> Any) {
    val keeper = desk()
    val step = keeper.manual(KeeperJourneyIntent.LANGUAGE_ABROAD, mango, question = null)
    val proposal = KeeperJourneyFixture.respond(step.request!!)!!
    val result = when (val changed = mutate(proposal)) {
      is Result<*> -> @Suppress("UNCHECKED_CAST") (changed as Result<KeeperJourneyResponse>)
      is KeeperJourneyResponse -> Result.success(changed)
      else -> error("unexpected")
    }
    assertEquals(KeeperResponseOutcome.Dropped, keeper.onResponse(step.generation, result))
    assertNull(keeper.ui.ticket)
  }

  private fun desk(playing: Station = mango): KeeperJourneyController {
    val keeper = controller()
    keeper.openVisit()
    keeper.onRoom(playing, KeeperSignal.LIVE, 0, reconnecting = false, quiet = false)
    return keeper
  }

  private fun offered(): KeeperJourneyController {
    val keeper = desk()
    val step = keeper.manual(KeeperJourneyIntent.LANGUAGE_ABROAD, mango, question = null)
    keeper.onResponse(step.generation, Result.success(KeeperJourneyFixture.respond(step.request!!)!!))
    return keeper
  }

  private fun controller(extra: Station? = null): KeeperJourneyController {
    val pool = CuratedStations.all + listOfNotNull(extra)
    return KeeperJourneyController({ queue }) { id -> pool.firstOrNull { it.uuid == id } }
  }

  private fun curated(id: String): Station = CuratedStations.all.first { it.uuid == id }

  private fun copyMatchesStrings() {
    val pairs = listOf(
      "keeper_invite_language" to KeeperJourneyCopy.INVITE_LANGUAGE,
      "keeper_invite_city_music" to KeeperJourneyCopy.INVITE_CITY_MUSIC,
      "keeper_invite_action" to KeeperJourneyCopy.INVITE_ACTION,
      "keeper_invite_dismiss" to KeeperJourneyCopy.INVITE_DISMISS,
      "keeper_chip_language" to KeeperJourneyCopy.CHIP_LANGUAGE,
      "keeper_chip_city" to KeeperJourneyCopy.CHIP_CITY,
      "keeper_ticket_eyebrow" to KeeperJourneyCopy.TICKET_EYEBROW,
      "keeper_reason_language" to KeeperJourneyCopy.REASON_LANGUAGE,
      "keeper_reason_language_no_place" to KeeperJourneyCopy.REASON_LANGUAGE_NO_PLACE,
      "keeper_reason_city_music" to KeeperJourneyCopy.REASON_CITY_MUSIC,
      "keeper_switch" to KeeperJourneyCopy.SWITCH,
      "keeper_stay" to KeeperJourneyCopy.STAY,
      "keeper_stay_here" to KeeperJourneyCopy.STAY_HERE,
      "keeper_connecting" to KeeperJourneyCopy.CONNECTING,
      "keeper_failed" to KeeperJourneyCopy.FAILED,
      "keeper_retry" to KeeperJourneyCopy.RETRY,
      "keeper_return" to KeeperJourneyCopy.RETURN,
      "keeper_away_language" to KeeperJourneyCopy.AWAY_LANGUAGE,
      "keeper_away_city" to KeeperJourneyCopy.AWAY_CITY,
      "keeper_clarify" to KeeperJourneyCopy.CLARIFY,
      "keeper_no_match_language" to KeeperJourneyCopy.NO_MATCH_LANGUAGE,
      "keeper_no_match_city" to KeeperJourneyCopy.NO_MATCH_CITY,
      "keeper_origin_down" to KeeperJourneyCopy.ORIGIN_DOWN,
      "keeper_cast_unsupported" to KeeperJourneyCopy.CAST_UNSUPPORTED,
      "keeper_pending" to KeeperJourneyCopy.LOOKING,
    )
    val xml = projectFile("src/main/res/values/strings.xml").readText()
    pairs.forEach { (name, expected) ->
      assertEquals(name, expected, xmlString(xml, name))
    }
    assertTrue(xml.contains("keeper_dismiss_invitation"))
    assertTrue(xml.contains("keeper_open_ticket"))
    assertEquals('\u2019', KeeperJourneyCopy.TICKET_EYEBROW.first { it == '\u2019' })
    assertTrue(KeeperJourneyCopy.CONNECTING.contains('\u2026'))
  }

  private fun xmlString(xml: String, name: String): String {
    val raw = Regex("""<string name="$name">(.*?)</string>""").find(xml)?.groupValues?.get(1)
    return checkNotNull(raw) { name }
      .replace("\\'", "'")
      .replace("&#8230;", "\u2026")
      .replace("&#8217;", "\u2019")
      .replace("&#183;", "\u00b7")
  }

  private fun projectFile(relative: String): File {
    val starts = generateSequence(File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
    val found = starts.firstNotNullOfOrNull { root ->
      listOf(relative, "app/$relative", "android/app/$relative")
        .map { File(root, it) }
        .firstOrNull { it.isFile }
    }
    return checkNotNull(found) { "Missing $relative from ${System.getProperty("user.dir")}" }
  }
}
