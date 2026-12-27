package com.elsewheremusic.app

import com.elsewheremusic.app.data.InMemoryKeeperSink
import com.elsewheremusic.app.data.KeeperDetour
import com.elsewheremusic.app.data.KeeperEvent
import com.elsewheremusic.app.data.KeeperJourneyController
import com.elsewheremusic.app.data.KeeperJourneyFixture
import com.elsewheremusic.app.data.KeeperJourneyIntent
import com.elsewheremusic.app.data.KeeperJourneyStep
import com.elsewheremusic.app.data.KeeperMeasurement
import com.elsewheremusic.app.data.KeeperPlatform
import com.elsewheremusic.app.data.KeeperProgress
import com.elsewheremusic.app.data.KeeperSignal
import com.elsewheremusic.app.data.KeeperStep
import com.elsewheremusic.app.data.KeeperVariant
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.data.curatedJourneyStation
import java.lang.reflect.Modifier
import org.junit.Assert.*
import org.junit.Test

/** K10 Android. Drive the real visit, confirmation and return paths with a local playhead. */
class KeeperMeasurementTest {
  private val mango = curatedJourneyStation("ew-curated-radio-mango")!!
  private val suno = curatedJourneyStation("ew-curated-radio-suno-917")!!
  private val other = curatedJourneyStation("ew-curated-radio-olive-1063")!!
  private var queue = listOf(mango)
  private var now = 0L
  private var position: Long? = 0L
  private var allowed = true
  private var casting = false
  private var attempt = 0L
  private val sink = InMemoryKeeperSink()
  private val measurement = KeeperMeasurement(sink, { allowed }, { casting }, { now }, { position })
  private val desk = KeeperJourneyController({ queue }, { true }, ::curatedJourneyStation, measurement)

  private fun complete(step: KeeperJourneyStep) {
    val body = KeeperJourneyFixture.respond(requireNotNull(step.request))
    desk.onResponse(step.generation, Result.success(requireNotNull(body)))
  }

  private fun offer() {
    desk.setForeground(true)
    desk.openVisit()
    assertNull(desk.onRoom(mango, KeeperSignal.LIVE, 59, false, false).request)
    val request = desk.onRoom(mango, KeeperSignal.LIVE, 60, false, false)
    assertTrue(sink.counts.isEmpty())
    complete(request)
    assertTrue(desk.ui.offerVisible)
  }

  private fun switch() {
    val step = desk.confirmSwitch(suno)
    assertEquals(suno, step.tune)
    queue = requireNotNull(step.queue)
    attempt = step.playbackGeneration
    assertNull(desk.confirmSwitch(suno).tune)
  }

  private fun tune() {
    offer()
    desk.onOfferVisibility(0.5f)
    desk.openTicket()
    switch()
  }

  private fun sample(
    ms: Long,
    continuous: Int = (ms / 1000).toInt(),
    signal: KeeperSignal = KeeperSignal.LIVE,
    station: Station = suno,
    generation: Long = attempt,
    playhead: Long? = ms,
    quiet: Boolean = false,
    reconnecting: Boolean = false,
  ) {
    now = ms
    position = playhead
    desk.onRoom(station, signal, continuous, reconnecting, quiet, generation).queue?.let { queue = it }
  }

  private fun assertSteps(vararg steps: KeeperStep) {
    val expected = steps.map { KeeperEvent(KeeperPlatform.ANDROID, KeeperVariant.TREATMENT, it) }
    assertEquals(expected.groupingBy { it }.eachCount(), sink.counts)
  }

  private fun listens() = sink.counts.filterKeys { it.step == KeeperStep.LISTENED_30S }.values.sum()

  @Test fun `Measure actual listening - rotation and rerender keep the same visit`() {
    offer()
    desk.onOfferVisibility(0.499f)
    desk.setForeground(false)
    desk.onOfferVisibility(1f)
    desk.setForeground(true)
    desk.openVisit()
    desk.setSurfaceBlocked(true)
    desk.onOfferVisibility(1f)
    desk.setSurfaceBlocked(false)
    assertSteps(KeeperStep.ELIGIBLE)
    desk.onOfferVisibility(0.5f)
    desk.onOfferVisibility(1f)
    desk.setForeground(false)
    desk.setForeground(true)
    desk.openVisit()
    desk.onOfferVisibility(1f)
    desk.openTicket()
    switch()
    sample(0, signal = KeeperSignal.BUFFERING)
    assertSteps(KeeperStep.ELIGIBLE, KeeperStep.IMPRESSION, KeeperStep.TUNE)
    sample(1_000, 0)
    sample(30_999, 29)
    assertEquals(0, listens())
    sample(31_000, 30)
    sample(50_000, 49)
    assertSteps(KeeperStep.ELIGIBLE, KeeperStep.IMPRESSION, KeeperStep.TUNE,
      KeeperStep.AUDIO_STARTED, KeeperStep.LISTENED_30S)
    assertEquals(KeeperProgress.LOCAL, measurement.progress)
  }

  @Test fun `Measure actual listening - offscreen opportunity and late entry each count once`() {
    offer()
    desk.onOfferVisibility(0f)
    desk.openVisit()
    desk.dismissOffer()
    desk.onOfferVisibility(1f)
    assertSteps(KeeperStep.ELIGIBLE)
    desk.closeVisit()
    desk.onRoom(mango, KeeperSignal.LIVE, 140, false, false)
    complete(desk.openVisit())
    desk.openVisit()
    assertSteps(KeeperStep.ELIGIBLE, KeeperStep.ELIGIBLE)
  }

  @Test fun `Measure actual listening - leaving Desk keeps the watch and return on the original visit`() {
    tune()
    sample(0)
    desk.closeVisit()
    desk.setForeground(false)
    sample(30_000)
    desk.setForeground(true)
    desk.openVisit()
    val back = desk.confirmReturn()
    assertNull(desk.confirmReturn().tune)
    sample(31_000, station = mango, generation = back.playbackGeneration, signal = KeeperSignal.BUFFERING)
    sample(32_000, station = mango, generation = back.playbackGeneration)
    assertEquals(listOf(mango), queue)
    assertSteps(KeeperStep.ELIGIBLE, KeeperStep.IMPRESSION, KeeperStep.TUNE, KeeperStep.AUDIO_STARTED,
      KeeperStep.LISTENED_30S, KeeperStep.RETURN_REQUESTED, KeeperStep.RETURN_STARTED)
  }

  @Test fun `Measure actual listening - only the three allowlisted dimensions can reach the sink`() {
    assertEquals(setOf("platform", "variant", "step"), KeeperEvent::class.java.declaredFields
      .filterNot { it.isSynthetic || Modifier.isStatic(it.modifiers) }.map { it.name }.toSet())
    assertEquals(listOf("android"), KeeperPlatform.entries.map { it.wire })
    assertEquals(listOf("control", "treatment"), KeeperVariant.entries.map { it.wire })
    assertEquals(listOf("eligible", "impression", "tune", "audio_started", "listened_30s",
      "return_requested", "return_started", "tune_failed"), KeeperStep.entries.map { it.wire })
  }

  private fun interrupted(signal: KeeperSignal) {
    tune()
    sample(0)
    sample(29_000)
    sample(29_000, 0, signal)
    sample(30_000, 0)
    sample(59_000, 29)
    assertEquals(0, listens())
    sample(60_000, 30)
    assertEquals(1, listens())
  }

  @Test fun `No credit for an interrupted listen - pause`() = interrupted(KeeperSignal.PAUSED)

  @Test fun `No credit for an interrupted listen - buffering`() = interrupted(KeeperSignal.BUFFERING)

  @Test fun `No credit for an interrupted listen - switch station or automatic fallback`() {
    tune()
    sample(0)
    sample(29_000)
    sample(30_000, station = other)
    sample(60_000)
    desk.onUnrelatedTune()
    sample(90_000)
    assertEquals(0, listens())
  }

  @Test fun `No credit for an interrupted listen - stream error and explicit retry`() {
    tune()
    sample(0)
    sample(29_000)
    sample(29_000, 0, KeeperSignal.ERROR)
    sample(30_000, station = other, generation = 0)
    sample(60_000)
    assertEquals(0, listens())
    attempt = desk.confirmRetry().playbackGeneration
    sample(61_000, 0, KeeperSignal.ERROR)
    attempt = desk.confirmRetry().playbackGeneration
    sample(62_000, 0)
    sample(92_000, 30)
    assertSteps(KeeperStep.ELIGIBLE, KeeperStep.IMPRESSION, KeeperStep.TUNE, KeeperStep.AUDIO_STARTED,
      KeeperStep.TUNE_FAILED, KeeperStep.LISTENED_30S)
  }

  @Test fun `No credit for an interrupted listen - same station new generation`() {
    tune()
    sample(0)
    sample(29_000)
    sample(30_000, generation = attempt + 1)
    sample(60_000)
    assertEquals(0, listens())
  }

  @Test fun `No credit for an interrupted listen - same id with a replaced stream`() {
    tune()
    sample(0)
    sample(29_000)
    sample(30_000, station = suno.copy(streamUrl = other.playableUrl))
    sample(60_000)
    assertEquals(0, listens())
  }

  @Test fun `No credit for an interrupted listen - seek and reconnect reset continuous progress`() {
    tune()
    sample(0)
    sample(29_000)
    sample(30_000, 0, playhead = 80_000)
    sample(59_000, 29, playhead = 109_000)
    sample(60_000, 30, playhead = 109_500)
    assertEquals(0, listens())
    sample(61_000, 0, reconnecting = true)
    sample(62_000, 1, playhead = 110_000)
    sample(91_000, 30, playhead = 139_000)
    assertEquals(0, listens())
    sample(92_000, 31, playhead = 140_000)
    assertEquals(1, listens())
  }

  @Test fun `No credit for an interrupted listen - watch expires 120 seconds from tune`() {
    tune()
    sample(90_000, 0)
    sample(120_000, 30)
    sample(150_000, 60)
    assertEquals(0, listens())
  }

  @Test fun `Opt out and missing evidence - preference disabled still permits a trip`() {
    allowed = false
    tune()
    sample(0)
    sample(30_000)
    val back = desk.confirmReturn()
    sample(31_000, station = mango, generation = back.playbackGeneration)
    assertEquals(KeeperDetour.Idle, desk.ui.detour)
    assertSteps()
    assertEquals(KeeperProgress.UNKNOWN, measurement.progress)
  }

  @Test fun `Opt out and missing evidence - preference is checked again before each step`() {
    offer()
    allowed = false
    desk.onOfferVisibility(1f)
    desk.openTicket()
    switch()
    sample(0)
    sample(30_000)
    assertTrue(desk.ui.detour is KeeperDetour.Away)
    assertSteps(KeeperStep.ELIGIBLE)
  }

  @Test fun `Opt out and missing evidence - Quiet allows a manual trip without tracking`() {
    desk.setForeground(true)
    desk.openVisit()
    assertNull(desk.onRoom(mango, KeeperSignal.LIVE, 60, false, true).request)
    complete(desk.manual(KeeperJourneyIntent.LANGUAGE_ABROAD, mango, null))
    switch()
    sample(0, quiet = true)
    sample(30_000, quiet = true)
    assertTrue(desk.ui.detour is KeeperDetour.Away)
    assertSteps()
  }

  @Test fun `Opt out and missing evidence - Quiet during audio cancels credit even after unmuting`() {
    tune()
    sample(0)
    sample(29_000)
    desk.setQuiet(true)
    desk.setQuiet(false)
    sample(30_000)
    val back = desk.confirmReturn()
    sample(31_000, station = mango, generation = back.playbackGeneration)
    assertSteps(KeeperStep.ELIGIBLE, KeeperStep.IMPRESSION, KeeperStep.TUNE, KeeperStep.AUDIO_STARTED)
  }

  @Test fun `Opt out and missing evidence - missing or stalled playhead cannot earn wall clock credit`() {
    tune()
    sample(0, playhead = null)
    sample(30_000, playhead = null)
    assertEquals(KeeperProgress.UNKNOWN, measurement.progress)
    sample(31_000, playhead = 5_000)
    sample(61_000, playhead = 5_000)
    assertEquals(0, listens())
  }

  @Test fun `Opt out and missing evidence - Cast progress is unsupported even with live ticks`() {
    tune()
    casting = true
    sample(0)
    sample(30_000)
    casting = false
    sample(60_000)
    assertEquals(KeeperProgress.UNSUPPORTED_CAST, measurement.progress)
    assertSteps(KeeperStep.ELIGIBLE, KeeperStep.IMPRESSION, KeeperStep.TUNE)
  }

  @Test fun `Opt out and missing evidence - Cast ticks cannot establish local eligibility`() {
    casting = true
    tune()
    sample(0)
    sample(30_000)
    assertTrue(desk.ui.detour is KeeperDetour.Away)
    assertEquals(KeeperProgress.UNSUPPORTED_CAST, measurement.progress)
    assertSteps()
  }
}
