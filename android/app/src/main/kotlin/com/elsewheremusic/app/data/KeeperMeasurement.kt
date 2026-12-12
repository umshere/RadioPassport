package com.elsewheremusic.app.data

internal enum class KeeperPlatform(val wire: String) { ANDROID("android") }
internal enum class KeeperVariant(val wire: String) { CONTROL("control"), TREATMENT("treatment") }
internal enum class KeeperStep(val wire: String) {
  ELIGIBLE("eligible"),
  IMPRESSION("impression"),
  TUNE("tune"),
  AUDIO_STARTED("audio_started"),
  LISTENED_30S("listened_30s"),
  RETURN_REQUESTED("return_requested"),
  RETURN_STARTED("return_started"),
  TUNE_FAILED("tune_failed"),
}

internal data class KeeperEvent(
  val platform: KeeperPlatform,
  val variant: KeeperVariant,
  val step: KeeperStep,
)

internal fun interface KeeperSink {
  fun record(event: KeeperEvent)
}

/** Local test counts only. Bounded by the enums, with no event log or persistence. */
internal class InMemoryKeeperSink : KeeperSink {
  private val totals = mutableMapOf<KeeperEvent, Int>()
  val counts: Map<KeeperEvent, Int> get() = totals.toMap()

  override fun record(event: KeeperEvent) {
    totals[event] = (totals[event] ?: 0) + 1
  }
}

internal enum class KeeperProgress { UNKNOWN, LOCAL, UNSUPPORTED_CAST }

/**
 * Main-thread adapter. The controller owns visit boundaries, target and generation checks.
 * A trip retains its originating visit's deduplication set after the Desk closes.
 * Android has no matched plain recommendation, so this pilot is descriptive only.
 */
internal class KeeperMeasurement(
  private val sink: KeeperSink,
  private val allowed: () -> Boolean,
  private val casting: () -> Boolean,
  private val nowMs: () -> Long,
  private val positionMs: () -> Long?,
) {
  private class Visit(val variant: KeeperVariant) {
    val steps = mutableSetOf<KeeperStep>()
  }

  private class Watch(val started: Long) {
    var firstPosition: Long? = null
    var firstLive: Long = 0
    var lastPosition: Long = 0
    var lastSeconds: Int = 0
  }

  private var desk: Visit? = null
  private var trip: Visit? = null
  private var watch: Watch? = null

  // Capability is local diagnostic state, never a fourth event field or a zero listen.
  var progress = KeeperProgress.UNKNOWN
    private set

  private fun Visit.once(step: KeeperStep) {
    if (allowed() && steps.add(step)) sink.record(KeeperEvent(KeeperPlatform.ANDROID, variant, step))
  }

  fun eligible() {
    if (desk != null || !allowed()) return
    if (casting()) {
      progress = KeeperProgress.UNSUPPORTED_CAST
      return
    }
    progress = KeeperProgress.UNKNOWN
    desk = Visit(KeeperVariant.TREATMENT).also { it.once(KeeperStep.ELIGIBLE) }
  }

  fun impression(visibleFraction: Float) {
    if (visibleFraction in 0.5f..1f) desk?.once(KeeperStep.IMPRESSION)
  }

  fun closeDesk() { desk = null }

  fun optOut() {
    closeDesk()
    retire()
    progress = KeeperProgress.UNKNOWN
  }

  fun retire() {
    trip = null
    stopWatching()
  }

  fun tune() {
    trip = desk
    retry()
  }

  fun retry() {
    val visit = trip ?: return
    if (!allowed()) return optOut()
    visit.once(KeeperStep.TUNE)
    watch = Watch(nowMs())
    if (casting()) unsupportedCast()
  }

  fun stopWatching() { watch = null }

  private fun unsupportedCast() {
    progress = KeeperProgress.UNSUPPORTED_CAST
    stopWatching()
  }

  /** Piggyback on the player's existing ticks. No timer or observer survives an idle player. */
  fun sample(live: Boolean, continuousSeconds: Int) {
    val current = watch ?: return
    if (!allowed()) return optOut()
    if (casting()) return unsupportedCast()
    val now = nowMs()
    if (now - current.started >= 120_000L) return stopWatching()
    if (!live) {
      current.firstPosition = null
      return
    }
    val position = positionMs()
    if (position == null || position < 0) {
      progress = KeeperProgress.UNKNOWN
      current.firstPosition = null
      return
    }
    progress = KeeperProgress.LOCAL
    trip?.once(KeeperStep.AUDIO_STARTED)
    val first = current.firstPosition
    // Media3 resets the continuous clock on seeks/discontinuities, even between Room emissions.
    if (first == null || position < current.lastPosition || continuousSeconds < current.lastSeconds) {
      current.firstPosition = position
      current.firstLive = now
    } else if (continuousSeconds >= 30 && now - current.firstLive >= 30_000L && position - first >= 30_000L) {
      trip?.once(KeeperStep.LISTENED_30S)
      stopWatching()
    }
    current.lastPosition = position
    current.lastSeconds = continuousSeconds
  }

  fun failed() {
    stopWatching()
    trip?.once(KeeperStep.TUNE_FAILED)
  }

  fun returnRequested() {
    trip?.once(KeeperStep.RETURN_REQUESTED)
  }

  fun returned() {
    if (casting()) unsupportedCast() else trip?.once(KeeperStep.RETURN_STARTED)
    retire()
  }
}
