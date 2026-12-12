package com.elsewheremusic.app

import com.elsewheremusic.app.audio.CastStatus
import com.elsewheremusic.app.audio.JourneyListenClock
import com.elsewheremusic.app.audio.SignalState
import com.elsewheremusic.app.audio.canPlayJourneyStation
import com.elsewheremusic.app.audio.matchesCastLoad
import com.elsewheremusic.app.audio.remoteSignal
import com.elsewheremusic.app.data.CuratedStations
import com.elsewheremusic.app.data.KeeperDetour
import com.elsewheremusic.app.data.KeeperJourneyController
import com.elsewheremusic.app.data.KeeperJourneyFixture
import com.elsewheremusic.app.data.KeeperJourneyIntent
import com.elsewheremusic.app.data.KeeperJourneyStep
import com.elsewheremusic.app.data.KeeperQueueSnapshot
import com.elsewheremusic.app.data.KeeperSignal
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.data.keeperRecoveryStation
import com.elsewheremusic.app.data.stepInQueue
import org.junit.Assert.*
import org.junit.Test

/** K07/K08. The stored list and the single-item transport are independent, as in Media3. */
class KeeperPlaybackTest {
  private fun station(id: String) = CuratedStations.all.first { it.uuid == "ew-curated-$id" }
  private val kochi = station("akashvani-kochi")
  private val mango = station("radio-mango")
  private val rainbow = station("fm-rainbow-kochi")
  private val suno = station("radio-suno-917")
  private val olive = station("radio-olive-1063")
  private val original = listOf(kochi, mango, rainbow)
  private val abroad = listOf(suno, olive)
  private var stored = original.toMutableList()
  private val commands = mutableListOf<Station>()
  private val keeper = controller()

  private fun controller() = KeeperJourneyController({ stored }) { id ->
    (original + abroad).firstOrNull { it.uuid == id }
  }

  private fun apply(step: KeeperJourneyStep): Long {
    step.queue?.let { stored = it.toMutableList() }
    step.tune?.let { commands.add(it) }
    return step.playbackGeneration
  }

  private fun start(): Long {
    keeper.openVisit()
    keeper.onRoom(mango, KeeperSignal.LIVE, 0, false, false)
    val request = keeper.manual(KeeperJourneyIntent.LANGUAGE_ABROAD, mango, null)
    keeper.onResponse(request.generation, Result.success(KeeperJourneyFixture.respond(request.request!!)!!))
    assertEquals(suno, keeper.ui.ticket?.target)
    return apply(keeper.confirmSwitch(suno, abroad))
  }

  private fun signal(station: Station, generation: Long, state: KeeperSignal = KeeperSignal.LIVE) {
    apply(keeper.onRoom(station, state, 0, false, false, generation))
  }

  @Test fun confirmBeforeSwitchingAndRestoreTheOriginalList() {
    val oldList = stored
    val outbound = start()
    oldList.clear()
    apply(keeper.confirmSwitch(suno, abroad))
    assertEquals(listOf(suno), commands)
    assertEquals(abroad, stored)
    signal(suno, outbound, KeeperSignal.BUFFERING)
    signal(olive, outbound)
    signal(suno, outbound + 1)
    apply(keeper.onRoom(suno, KeeperSignal.LIVE, 0, true, false, outbound))
    assertTrue(keeper.ui.detour is KeeperDetour.Connecting)
    signal(suno, outbound)
    assertTrue(keeper.ui.detour is KeeperDetour.Away)
    assertNull(keeper.ui.ticket)
    keeper.closeVisit()
    keeper.openVisit()
    keeper.noteConfigurationChange()
    assertEquals(mango, (keeper.ui.detour as KeeperDetour.Away).origin)
    val returning = apply(keeper.confirmReturn())
    apply(keeper.confirmReturn())
    assertEquals(listOf(suno, mango), commands)
    assertNotEquals(outbound, returning)
    signal(mango, outbound)
    signal(mango, returning, KeeperSignal.PAUSED)
    assertEquals(abroad, stored)
    signal(mango, returning)
    assertEquals(KeeperDetour.Idle, keeper.ui.detour)
    assertEquals(original, stored)
    val current = commands.last().uuid
    assertEquals(1, stored.indexOfFirst { it.uuid == current })
    assertEquals(rainbow, stepInQueue(stored, current, +1))
    assertEquals(kochi, stepInQueue(stored, current, -1))
    assertNull(keeper.confirmReturn().tune)
  }

  @Test fun anUnrelatedTuneSupersedesTheDetour() {
    val outbound = start()
    signal(suno, outbound)
    val returning = apply(keeper.confirmReturn())
    keeper.onUnrelatedTune()
    stored = mutableListOf(olive, rainbow)
    signal(mango, returning)
    signal(suno, outbound)
    assertEquals(listOf(olive, rainbow), stored)
    assertNull(keeper.confirmReturn().tune)
    assertEquals(KeeperDetour.Idle, keeper.ui.detour)
  }

  @Test fun respectTheTransportOwnerOutsideTheScreen_sameStationNewCarFolder() {
    val outbound = start()
    signal(suno, outbound)
    stored = mutableListOf(rainbow, suno, kochi)
    assertNull(keeper.confirmReturn().tune)
    assertEquals(KeeperDetour.Idle, keeper.ui.detour)
    val coldStart = controller()
    assertNull(coldStart.confirmReturn().tune)
    assertEquals(kochi, stepInQueue(stored, suno.uuid, 1))
  }

  @Test fun respectTheTransportOwnerOutsideTheScreen_replacementWhileReturning() {
    signal(suno, start())
    val returning = apply(keeper.confirmReturn())
    stored = mutableListOf(olive, mango, kochi)
    signal(mango, returning)
    assertEquals(listOf(olive, mango, kochi), stored)
    assertEquals(KeeperDetour.Idle, keeper.ui.detour)
    assertNull(keeper.confirmRetry().tune)
  }

  @Test fun respectTheTransportOwnerOutsideTheScreen_identicalQueueReplacementAndProcessDeath() {
    signal(suno, start())
    assertNull(controller().confirmReturn().tune)
    keeper.onUnrelatedTune()
    assertNull(keeper.confirmReturn().tune)
    assertEquals(abroad, stored)
  }

  @Test fun aDestinationFailsAfterConfirmation() {
    val attempt = start()
    signal(suno, attempt, KeeperSignal.ERROR)
    assertFalse((keeper.ui.detour as KeeperDetour.Failed).returning)
    val retry = apply(keeper.confirmRetry())
    apply(keeper.confirmRetry())
    signal(suno, attempt)
    assertTrue(keeper.ui.detour is KeeperDetour.Connecting)
    signal(suno, retry, KeeperSignal.ERROR)
    val returning = apply(keeper.confirmReturn())
    signal(mango, returning)
    assertEquals(listOf(suno, suno, mango), commands)
    assertEquals(original, stored)
  }

  @Test fun aDestinationFailsAfterConfirmation_automaticTransitionCannotEarnArrival() {
    val outbound = start()
    keeper.failAttempt()
    signal(olive, 0)
    signal(suno, outbound)
    assertTrue(keeper.ui.detour is KeeperDetour.Failed)
    signal(mango, apply(keeper.confirmReturn()))
    assertEquals(original, stored)
  }

  @Test fun theReturnStreamHasGoneAway() {
    signal(suno, start())
    val returning = apply(keeper.confirmReturn())
    signal(mango, returning, KeeperSignal.ERROR)
    assertTrue((keeper.ui.detour as KeeperDetour.Failed).returning)
    assertEquals(abroad, stored)
    val retry = apply(keeper.confirmRetry())
    signal(mango, returning)
    assertEquals(abroad, stored)
    signal(mango, retry)
    assertEquals(original, stored)
    assertEquals(listOf(suno, mango, mango), commands)
  }

  @Test fun theReturnStreamHasGoneAway_knownDownOriginLeavesSunoPlaying() {
    signal(suno, start())
    val refusal = keeper.confirmReturn { it.uuid == mango.uuid }
    apply(refusal)
    assertEquals(mango, refusal.unavailable)
    assertEquals(listOf(suno), commands)
    assertEquals(abroad, stored)
    assertTrue((keeper.ui.detour as KeeperDetour.Failed).returning)
    signal(mango, apply(keeper.confirmRetry()))
    assertEquals(original, stored)
  }

  @Test fun restoreAUsefulSignalAfterFailure() {
    val alias = mango.copy(uuid = "other-id")
    val working = kochi.copy(language = "Malayalam")
    val failed = rainbow.copy(language = "Malayalam")
    val candidates = listOf(mango, alias, olive, suno, failed, working)
    assertEquals(working, keeperRecoveryStation(mango, suno, candidates, setOf(failed.uuid)) { true })
    assertNull(keeperRecoveryStation(mango, suno, candidates, setOf(failed.uuid)) { it != working })
  }

  @Test fun aConnectedSpeakerCannotPlayTheProposal() {
    val unsupported = suno.copy(streamUrl = "https://radio.example/live.m3u")
    assertFalse(canPlayJourneyStation(unsupported, CastStatus.CONNECTED, true))
    assertFalse(canPlayJourneyStation(suno, CastStatus.CONNECTED, false))
    assertFalse(canPlayJourneyStation(suno, CastStatus.CONNECTING, false))
    assertTrue(canPlayJourneyStation(suno, CastStatus.CONNECTED, true))
    assertFalse(matchesCastLoad(2, suno.url, 1, suno.url))
    assertFalse(matchesCastLoad(2, suno.url, 2, mango.url))
    assertTrue(matchesCastLoad(2, suno.url, 2, suno.url))
    assertEquals(SignalState.BUFFERING, remoteSignal(true, false, journeyEnabled = true))
    assertEquals(SignalState.LIVE, remoteSignal(true, true, journeyEnabled = true))
    assertEquals(SignalState.LIVE, remoteSignal(true, false, journeyEnabled = false))
  }

  @Test fun confirmBeforeSwitchingAndRestoreTheOriginalList_noUnearnedStampSeconds() {
    val clock = JourneyListenClock()
    clock.signal(SignalState.LIVE, 0)
    assertEquals(60, clock.seconds(60_000))
    clock.reset()
    clock.signal(SignalState.BUFFERING, 60_010)
    clock.signal(SignalState.ERROR, 120_010)
    assertEquals(0, clock.seconds(180_000))
    clock.signal(SignalState.LIVE, 180_999)
    assertEquals(0, clock.seconds(181_000))
    assertEquals(59, clock.seconds(240_998))
    clock.signal(SignalState.PAUSED, 240_998)
    clock.signal(SignalState.LIVE, 240_999)
    assertEquals(0, clock.seconds(241_000))
  }

  @Test fun confirmBeforeSwitchingAndRestoreTheOriginalList_snapshotHasAnIndexAndCannotAliasTheQueue() {
    val snapshot = KeeperQueueSnapshot.capture(mango, stored, abroad)!!
    stored.reverse()
    assertEquals(1, snapshot.index)
    assertEquals(mango, snapshot.origin)
    assertEquals(original, snapshot.ordered)
    assertNull(KeeperQueueSnapshot.capture(mango, abroad, original))
  }
}
