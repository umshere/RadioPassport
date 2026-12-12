package com.elsewheremusic.app.data

import android.content.res.Configuration
import java.time.Instant
import java.util.concurrent.atomic.AtomicLong
import kotlinx.serialization.Serializable

const val KEEPER_JOURNEY_VERSION = 1
const val KEEPER_JOURNEY_LISTEN_SECONDS = 60
const val KEEPER_JOURNEY_MIN_TARGET_DP = 48
const val KEEPER_JOURNEY_FADE_MILLIS = 240

/** 2026-12-12T15:10:00Z. Kochi 20:40, Doha 18:10. A fixture instant, not a live clock. */
val KEEPER_JOURNEY_FIXTURE_INSTANT: Instant = Instant.parse("2026-12-12T15:10:00Z")

fun keeperJourneyFadeMillis(reducedMotion: Boolean): Int =
  if (reducedMotion) 0 else KEEPER_JOURNEY_FADE_MILLIS

fun keeperJourneyHttpAccepted(code: Int): Boolean = code == 200

fun isCarUiMode(uiMode: Int): Boolean =
  uiMode and Configuration.UI_MODE_TYPE_MASK == Configuration.UI_MODE_TYPE_CAR

/**
 * Preview builds (`-Ppreview`, application id `com.elsewheremusic.app.preview`)
 * read [KeeperJourneyFixture] and do not call the server. Any other package uses
 * [com.elsewheremusic.app.data.ElsewhereApi.requestKeeperJourney] when the flag is on.
 */
fun usesKeeperJourneyFixture(packageName: String, enabled: Boolean): Boolean =
  enabled && packageName.endsWith(".preview")

enum class KeeperJourneyIntent(val wire: String) {
  LANGUAGE_ABROAD("language_abroad"),
  CITY_MUSIC("city_music");

  companion object {
    fun fromWire(raw: String?): KeeperJourneyIntent? =
      entries.firstOrNull { it.wire == raw }
  }
}

enum class KeeperSignal { IDLE, BUFFERING, LIVE, PAUSED, ERROR }

sealed interface KeeperTextRoute {
  data object Ask : KeeperTextRoute
  data object LocalReturn : KeeperTextRoute
  data class Journey(val intent: KeeperJourneyIntent) : KeeperTextRoute
}

/** Sealed detour the ticket renders. The player stays the transport owner. */
sealed interface KeeperDetour {
  data object Idle : KeeperDetour

  data class Connecting(
    val target: Station,
    val origin: Station,
    val intent: KeeperJourneyIntent,
    val returning: Boolean = false,
  ) : KeeperDetour

  data class Away(
    val target: Station,
    val origin: Station,
    val intent: KeeperJourneyIntent,
  ) : KeeperDetour

  data class Failed(
    val target: Station,
    val origin: Station,
    val intent: KeeperJourneyIntent,
    val returning: Boolean = false,
  ) : KeeperDetour
}

/** Only a confirmed action may issue a player command. */
interface KeeperJourneyTransport {
  val detour: KeeperDetour
  fun onSwitch(target: Station)
  fun onReturn()
  fun onRetry()
}

enum class KeeperNoticeKind { NO_MATCH_LANGUAGE, NO_MATCH_CITY, CLARIFY }

data class KeeperNotice(
  val kind: KeeperNoticeKind,
  val languageLabel: String? = null,
  val country: String? = null,
  val city: String? = null,
  val options: List<String> = emptyList(),
)

data class KeeperOffer(
  val intent: KeeperJourneyIntent,
  val originId: String,
  val targetId: String,
  val languageLabel: String,
  val toPlace: String,
  val fromPlace: String?,
  val city: String?,
  val targetName: String,
  val targetShortName: String,
  val originName: String,
  val originShortName: String,
) {
  fun inviteLine(): String = when (intent) {
    KeeperJourneyIntent.LANGUAGE_ABROAD -> KeeperJourneyCopy.inviteLanguage(languageLabel, toPlace)
    KeeperJourneyIntent.CITY_MUSIC -> KeeperJourneyCopy.inviteCityMusic(city ?: toPlace)
  }

  fun reasonLine(): String = when (intent) {
    KeeperJourneyIntent.LANGUAGE_ABROAD ->
      KeeperJourneyCopy.reasonLanguage(targetName, toPlace, languageLabel, fromPlace)
    KeeperJourneyIntent.CITY_MUSIC ->
      KeeperJourneyCopy.reasonCityMusic(targetName, city ?: toPlace)
  }

  fun awayLine(): String = when (intent) {
    KeeperJourneyIntent.LANGUAGE_ABROAD -> KeeperJourneyCopy.AWAY_LANGUAGE
    KeeperJourneyIntent.CITY_MUSIC -> KeeperJourneyCopy.AWAY_CITY
  }
}

data class KeeperTicket(
  val offer: KeeperOffer,
  val origin: Station,
  val target: Station,
)

/** Flag off keeps every field at these defaults, so the desk composes nothing new. */
data class KeeperJourneyUi(
  val enabled: Boolean = false,
  val offer: KeeperOffer? = null,
  val offerVisible: Boolean = false,
  val ticket: KeeperTicket? = null,
  val notice: KeeperNotice? = null,
  val detour: KeeperDetour = KeeperDetour.Idle,
  val pending: Boolean = false,
  /** Registered at the 60s mark even when a sheet hides the offer. Quiet is excluded. */
  val eligible: Boolean = false,
)

data class KeeperJourneyStep(
  val request: KeeperJourneyRequest? = null,
  val generation: Int = 0,
  val changed: Boolean = false,
  val tune: Station? = null,
  val playbackGeneration: Long = 0,
  /** Install the outbound list before tuning, or the original list after a live return. */
  val queue: List<Station>? = null,
  val unavailable: Station? = null,
  val passThroughQuestion: String? = null,
)

enum class KeeperResponseOutcome { Applied, Dropped, PassThrough }

@Serializable
data class KeeperJourneyRequest(
  val v: Int = KEEPER_JOURNEY_VERSION,
  val originId: String,
  val choice: String? = null,
  val question: String? = null,
  val language: String? = null,
  val excludedIds: List<String>? = null,
)

@Serializable
data class KeeperJourneyResponse(
  val v: Int = 0,
  val originId: String = "",
  val status: String = "",
  val intent: String = "",
  val targetId: String? = null,
  val reason: String? = null,
  val language: String? = null,
  val options: List<String>? = null,
)

object KeeperJourneyCopy {
  const val INVITE_LANGUAGE = "%1\$s is on air in %2\$s too."
  const val INVITE_CITY_MUSIC = "Another %1\$s station, listed as music."
  const val INVITE_ACTION = "Show me where"
  const val INVITE_DISMISS = "Not now"
  const val CHIP_LANGUAGE = "%1\$s, another country"
  const val CHIP_CITY = "%1\$s music stations"
  const val TICKET_EYEBROW = "Keeper\u2019s notebook \u00b7 Return ticket"
  const val REASON_LANGUAGE =
    "%1\$s in %2\$s also broadcasts in %3\$s. I\u2019ll hold your place in %4\$s."
  const val REASON_LANGUAGE_NO_PLACE =
    "%1\$s in %2\$s also broadcasts in %3\$s. I\u2019ll hold your place."
  const val REASON_CITY_MUSIC = "%1\$s is listed in %2\$s as a music station. I\u2019ll hold your place."
  const val SWITCH = "Listen to %1\$s"
  const val STAY = "Stay in %1\$s"
  const val STAY_HERE = "Stay here"
  const val CONNECTING = "Connecting to %1\$s\u2026"
  const val FAILED = "%1\$s didn\u2019t connect."
  const val RETRY = "Try %1\$s again"
  const val RETURN = "Back to %1\$s"
  const val AWAY_LANGUAGE = "Same language. Another shore."
  const val AWAY_CITY = "Same city. Another dial."
  const val CLARIFY = "Which language shall I keep?"
  const val NO_MATCH_LANGUAGE = "I can\u2019t vouch for a %1\$s station outside %2\$s just now."
  const val NO_MATCH_CITY = "I can\u2019t vouch for a mostly-music station in %1\$s yet."
  const val ORIGIN_DOWN = "%1\$s isn\u2019t answering. You\u2019re still on %2\$s."
  const val CAST_UNSUPPORTED = "This speaker can\u2019t play that stream."
  const val LOOKING = "The Keeper is looking\u2026"

  fun inviteLanguage(language: String, toPlace: String) = INVITE_LANGUAGE.format(language, toPlace)
  fun inviteCityMusic(city: String) = INVITE_CITY_MUSIC.format(city)
  fun chipLanguage(language: String) = CHIP_LANGUAGE.format(language)
  fun chipCity(city: String) = CHIP_CITY.format(city)
  fun reasonLanguage(station: String, toPlace: String, language: String, fromPlace: String?) =
    if (fromPlace.isNullOrBlank()) REASON_LANGUAGE_NO_PLACE.format(station, toPlace, language)
    else REASON_LANGUAGE.format(station, toPlace, language, fromPlace)
  fun reasonCityMusic(station: String, city: String) = REASON_CITY_MUSIC.format(station, city)
  fun switch(station: String) = SWITCH.format(station)
  fun stay(fromPlace: String?) = if (fromPlace.isNullOrBlank()) STAY_HERE else STAY.format(fromPlace)
  fun connecting(station: String) = CONNECTING.format(station)
  fun failed(station: String) = FAILED.format(station)
  fun retry(station: String) = RETRY.format(station)
  fun returnAction(origin: String) = RETURN.format(origin)
  fun noMatchLanguage(language: String, country: String) = NO_MATCH_LANGUAGE.format(language, country)
  fun noMatchCity(city: String) = NO_MATCH_CITY.format(city)
  fun originDown(origin: String, station: String) = ORIGIN_DOWN.format(origin, station)
  fun alternate(station: String, language: String) = "$station also broadcasts in $language."
}

/** Verified city, otherwise the country. Never a state standing in for a city. */
fun verifiedCity(station: Station): String? = station.city?.trim()?.takeIf { it.isNotBlank() }

fun verifiedPlace(station: Station): String? =
  verifiedCity(station) ?: station.country.trim().takeIf { it.isNotBlank() }

fun tidyStationName(name: String): String {
  val tidied = name.replace(Regex("""\s+\d{2,3}(?:\.\d+)?\s*FM\b""", RegexOption.IGNORE_CASE), "").trim()
  return tidied.ifBlank { name.trim() }
}

/** Clock only when the station has coordinates. Never a guessed zone. */
fun journeyClock(station: Station, now: Instant): String? {
  if (!station.hasCoordinates) return null
  return station.localHourAndClock(now)?.second
}

fun routeKeeperQuestion(question: String, detourActive: Boolean): KeeperTextRoute {
  val trimmed = question.trim()
  if (detourActive && isExplicitReturn(trimmed)) return KeeperTextRoute.LocalReturn
  val intent = classifyJourneyQuestion(trimmed) ?: return KeeperTextRoute.Ask
  return KeeperTextRoute.Journey(intent)
}

fun isExplicitReturn(question: String): Boolean {
  val q = question.trim().lowercase()
    .replace('\u2019', '\'')
    .replace(Regex("\\s+"), " ")
  if (q == "back" || q == "return") return true
  val phrases = listOf("take me back", "go back", "bring me back", "return to", "back to")
  return phrases.any { q == it || q.startsWith("$it ") }
}

fun classifyJourneyQuestion(question: String): KeeperJourneyIntent? {
  val q = question.trim().lowercase()
    .replace('\u2019', '\'')
    .replace(Regex("\\s+"), " ")
  if (q.isEmpty()) return null
  val abroad = listOf("outside", "abroad", "another country", "other country")
  val mentionsLanguage = Regex("""\b(language|malayalam|hindi|english|tamil|arabic|urdu)\b""").containsMatchIn(q) ||
    Regex("""\bkeep\s+\p{L}""").containsMatchIn(q)
  if (abroad.any { it in q } && mentionsLanguage) return KeeperJourneyIntent.LANGUAGE_ABROAD
  val cityMusic = ("same city" in q && ("less talk" in q || "music" in q)) ||
    (q.contains("music station") && q.contains("city"))
  if (cityMusic) return KeeperJourneyIntent.CITY_MUSIC
  return null
}

/**
 * The cases.json stub. Short names in that file are not wire ids.
 * [musicFormatConfirmed] is the synthetic format override, never inferred on device.
 */
object KeeperJourneyFixture : KeeperJourneyClient {
  private const val MANGO = "ew-curated-radio-mango"
  private const val SUNO = "ew-curated-radio-suno-917"
  private const val KOCHI = "ew-curated-akashvani-kochi"

  override suspend fun request(body: KeeperJourneyRequest): Result<KeeperJourneyResponse> =
    respond(body)?.let { Result.success(it) } ?: Result.failure(IllegalArgumentException("journey"))

  fun respond(request: KeeperJourneyRequest, musicFormatConfirmed: Boolean = false): KeeperJourneyResponse? {
    if (request.v != KEEPER_JOURNEY_VERSION || request.originId.isBlank()) return null
    val excluded = request.excludedIds
    if (excluded != null && (excluded.size > 8 || excluded.distinct().size != excluded.size)) return null
    val choice = request.choice?.trim()?.takeIf { it.isNotEmpty() }
    val question = request.question?.trim()?.takeIf { it.isNotEmpty() }
    if ((choice == null) == (question == null)) return null
    if (question != null && question.length !in 1..200) return null
    val intent = if (choice != null) {
      KeeperJourneyIntent.fromWire(choice) ?: return null
    } else {
      classifyJourneyQuestion(question!!)
    }
    if (intent == null) {
      return KeeperJourneyResponse(
        v = 1,
        originId = request.originId,
        status = "pass_through",
        intent = "existing_answer",
        reason = "existing_answer",
      )
    }
    val language = request.language?.trim()?.takeIf { it.isNotEmpty() } ?: "ml"
    return when (intent) {
      KeeperJourneyIntent.LANGUAGE_ABROAD -> languageAbroad(request.originId, language, excluded.orEmpty())
      KeeperJourneyIntent.CITY_MUSIC -> cityMusic(request.originId, musicFormatConfirmed)
    }
  }

  private fun languageAbroad(originId: String, language: String, excluded: List<String>): KeeperJourneyResponse {
    val abroad = originId != SUNO && SUNO !in excluded && language.equals("ml", ignoreCase = true)
    return if (abroad && originId == MANGO) {
      KeeperJourneyResponse(
        v = 1,
        originId = originId,
        status = "proposal",
        intent = KeeperJourneyIntent.LANGUAGE_ABROAD.wire,
        targetId = SUNO,
        reason = "same_language_other_country",
        language = "ml",
      )
    } else {
      KeeperJourneyResponse(
        v = 1,
        originId = originId,
        status = "no_match",
        intent = KeeperJourneyIntent.LANGUAGE_ABROAD.wire,
        reason = "insufficient_evidence",
        language = language,
      )
    }
  }

  private fun cityMusic(originId: String, musicFormatConfirmed: Boolean): KeeperJourneyResponse {
    return if (musicFormatConfirmed && originId == MANGO) {
      KeeperJourneyResponse(
        v = 1,
        originId = originId,
        status = "proposal",
        intent = KeeperJourneyIntent.CITY_MUSIC.wire,
        targetId = KOCHI,
        reason = "same_city_music_format",
      )
    } else {
      KeeperJourneyResponse(
        v = 1,
        originId = originId,
        status = "no_match",
        intent = KeeperJourneyIntent.CITY_MUSIC.wire,
        reason = "insufficient_evidence",
      )
    }
  }
}

fun interface KeeperJourneyClient {
  suspend fun request(body: KeeperJourneyRequest): Result<KeeperJourneyResponse>
}

class ApiKeeperJourneyClient(private val api: ElsewhereApi) : KeeperJourneyClient {
  override suspend fun request(body: KeeperJourneyRequest): Result<KeeperJourneyResponse> =
    api.requestKeeperJourney(body)
}

private data class Inflight(
  val generation: Int,
  val originId: String,
  val visitId: Long,
  val automatic: Boolean,
  val question: String?,
)

/**
 * In memory for the lifetime of one ViewModel. Media3 plays one item at a time.
 * The selected index for both the service and the app is that item's UUID in
 * the saved, UUID-unique list. Never run a returning list through buildPlayQueue.
 */
internal data class KeeperQueueSnapshot(
  val origin: Station,
  val ordered: List<Station>,
  val index: Int,
  val ownedQueue: List<Station>,
  val generation: Long,
) {
  fun nextAttempt() = copy(generation = generations.incrementAndGet())

  companion object {
    private val generations = AtomicLong()

    fun capture(origin: Station, saved: List<Station>, away: List<Station>): KeeperQueueSnapshot? {
      val index = saved.indexOfFirst { it.uuid == origin.uuid }
      if (index < 0) return null // The service already moved on.
      return KeeperQueueSnapshot(origin, saved.toList(), index, away.toList(), generations.incrementAndGet())
    }
  }
}

/** One evidenced alternative, without starting another stream or asking a model. */
internal fun keeperRecoveryStation(
  failed: Station,
  current: Station?,
  candidates: List<Station>,
  failedIds: Set<String>,
  compatible: (Station) -> Boolean,
): Station? {
  val language = languageLabel(failed.language) ?: return null
  val excluded = candidates.filter { it.uuid in failedIds } + listOfNotNull(failed, current)
  val streams = excluded.map { normalizeStreamKey(it.playableUrl) }.toSet()
  return candidates.firstOrNull {
    it.uuid.isNotBlank() && it.uuid != failed.uuid && it.uuid != current?.uuid && it.uuid !in failedIds &&
      it.playableUrl != null && normalizeStreamKey(it.playableUrl) !in streams &&
      stationSpeaksLanguage(it, language) && compatible(it)
  }
}

/**
 * Visit, attention, and detour rules. The ViewModel performs the one network call
 * and the one tune. This class never touches the player.
 */
class KeeperJourneyController(
  private val readQueue: () -> List<Station>,
  private val resolve: (String) -> Station?,
) {
  var ui: KeeperJourneyUi = KeeperJourneyUi(enabled = true)
    private set

  private var snapshot: KeeperQueueSnapshot? = null
  private var visitOpen = false
  private var visitId = 0L
  private var dismissed = false
  private var autoFetched = false
  private var eligible = false
  private var generation = 0
  private var inflight: Inflight? = null
  private var quiet = false
  private var surfaceBlocked = false
  private var inputBlocked = false
  private var car = false
  private var playing: Station? = null
  private var signal: KeeperSignal = KeeperSignal.IDLE
  private var seconds: Int = 0
  private var reconnecting: Boolean = false

  fun openVisit(): KeeperJourneyStep {
    if (visitOpen) return KeeperJourneyStep()
    visitOpen = true
    visitId += 1
    dismissed = false
    autoFetched = false
    eligible = false
    generation += 1
    inflight = null
    ui = ui.copy(offer = null, offerVisible = false, ticket = null, notice = null, pending = false, eligible = false)
    return afterAttention(forceChanged = true)
  }

  fun closeVisit(): KeeperJourneyStep {
    if (!visitOpen) return KeeperJourneyStep()
    visitOpen = false
    generation += 1
    inflight = null
    ui = ui.copy(offer = null, offerVisible = false, ticket = null, notice = null, pending = false)
    return KeeperJourneyStep(changed = true)
  }

  fun setQuiet(value: Boolean): KeeperJourneyStep {
    if (quiet == value) return KeeperJourneyStep()
    quiet = value
    return afterAttention()
  }

  fun setSurfaceBlocked(value: Boolean): KeeperJourneyStep {
    if (surfaceBlocked == value) return KeeperJourneyStep()
    surfaceBlocked = value
    return afterAttention()
  }

  fun setInputFocused(value: Boolean): KeeperJourneyStep {
    if (inputBlocked == value) return KeeperJourneyStep()
    inputBlocked = value
    return afterAttention()
  }

  fun setCarSurface(value: Boolean): KeeperJourneyStep {
    if (car == value) return KeeperJourneyStep()
    car = value
    return afterAttention()
  }

  fun onRoom(
    station: Station?,
    signal: KeeperSignal,
    seconds: Int,
    reconnecting: Boolean,
    quiet: Boolean,
    playbackGeneration: Long = 0,
  ): KeeperJourneyStep {
    val saved = snapshot
    if (saved != null && saved.generation != playbackGeneration) return KeeperJourneyStep()
    this.quiet = quiet
    this.signal = signal
    this.seconds = seconds
    this.reconnecting = reconnecting
    playing = station
    if (saved != null && !reconnecting && station != null) {
      val detour = ui.detour
      if (detour is KeeperDetour.Connecting && station.uuid == detour.target.uuid) {
        if (signal == KeeperSignal.LIVE) {
          if (saved.ownedQueue != readQueue()) return onUnrelatedTune()
          if (detour.returning) {
            // The live origin selects the exact saved index, also for notification and car hops.
            if (saved.ordered[saved.index].uuid != station.uuid) return onUnrelatedTune()
            snapshot = null
            ui = ui.copy(detour = KeeperDetour.Idle)
            return KeeperJourneyStep(changed = true, queue = saved.ordered)
          }
          ui = ui.copy(detour = KeeperDetour.Away(station, saved.origin, detour.intent))
          return KeeperJourneyStep(changed = true)
        }
        if (signal == KeeperSignal.ERROR) return failAttempt()
      }
      if (detour is KeeperDetour.Away && station.uuid == detour.target.uuid && signal == KeeperSignal.ERROR) {
        return failAttempt()
      }
    }
    return afterAttention()
  }

  fun dismissOffer(): KeeperJourneyStep {
    dismissed = true
    ui = ui.copy(offer = null, offerVisible = false)
    return KeeperJourneyStep(changed = true)
  }

  fun openTicket(): KeeperJourneyStep {
    val offer = ui.offer ?: return KeeperJourneyStep()
    val origin = resolve(offer.originId) ?: playing ?: return KeeperJourneyStep()
    val target = resolve(offer.targetId) ?: return KeeperJourneyStep()
    ui = ui.copy(ticket = KeeperTicket(offer, origin, target), offerVisible = false)
    return KeeperJourneyStep(changed = true)
  }

  /** Stay and system Back. Closes the ticket and does not tune. */
  fun closeTicket(): KeeperJourneyStep {
    if (ui.ticket == null) return KeeperJourneyStep()
    ui = ui.copy(ticket = null)
    publishVisibility()
    return KeeperJourneyStep(changed = true)
  }

  fun confirmSwitch(target: Station, awayQueue: List<Station>): KeeperJourneyStep {
    val ticket = ui.ticket ?: return KeeperJourneyStep()
    if (ticket.target != target || snapshot != null || ui.detour !is KeeperDetour.Idle) return KeeperJourneyStep()
    val origin = playing?.takeIf { it.uuid == ticket.origin.uuid } ?: return onUnrelatedTune()
    val saved = KeeperQueueSnapshot.capture(origin, readQueue(), awayQueue) ?: return onUnrelatedTune()
    generation += 1
    inflight = null
    ui = ui.copy(offer = null, ticket = null, pending = false, offerVisible = false, notice = null)
    return connect(saved, ticket.target, ticket.offer.intent, returning = false).copy(queue = saved.ownedQueue)
  }

  fun confirmReturn(unavailable: (Station) -> Boolean = { false }): KeeperJourneyStep {
    val saved = snapshot ?: return KeeperJourneyStep()
    val intent = when (val detour = ui.detour) {
      is KeeperDetour.Away -> detour.intent
      is KeeperDetour.Failed -> detour.intent
      else -> return KeeperJourneyStep()
    }
    if (saved.ownedQueue != readQueue()) return onUnrelatedTune()
    if (unavailable(saved.origin)) {
      // A preflight refusal must leave the current player generation and audio alone.
      ui = ui.copy(detour = KeeperDetour.Failed(saved.origin, saved.origin, intent, returning = true))
      return KeeperJourneyStep(changed = true, unavailable = saved.origin)
    }
    return connect(saved.nextAttempt(), saved.origin, intent, returning = true)
  }

  fun confirmRetry(): KeeperJourneyStep {
    val saved = snapshot ?: return KeeperJourneyStep()
    val failed = ui.detour as? KeeperDetour.Failed ?: return KeeperJourneyStep()
    if (saved.ownedQueue != readQueue()) return onUnrelatedTune()
    return connect(saved.nextAttempt(), failed.target, failed.intent, failed.returning)
  }

  private fun connect(
    saved: KeeperQueueSnapshot,
    target: Station,
    intent: KeeperJourneyIntent,
    returning: Boolean,
  ): KeeperJourneyStep {
    snapshot = saved
    ui = ui.copy(detour = KeeperDetour.Connecting(target, saved.origin, intent, returning))
    return KeeperJourneyStep(changed = true, tune = target, playbackGeneration = saved.generation)
  }

  /** Also used for a rejected load or automatic substitution. Neither is an arrival. */
  fun failAttempt(): KeeperJourneyStep {
    val failed = when (val d = ui.detour) {
      is KeeperDetour.Connecting -> KeeperDetour.Failed(d.target, d.origin, d.intent, d.returning)
      is KeeperDetour.Away -> KeeperDetour.Failed(d.target, d.origin, d.intent)
      else -> return KeeperJourneyStep()
    }
    ui = ui.copy(detour = failed)
    return KeeperJourneyStep(changed = true)
  }

  /** An outside queue change wins even if it picks the same media id. */
  fun onUnrelatedTune(): KeeperJourneyStep {
    generation += 1
    inflight = null
    snapshot = null
    ui = ui.copy(
      offer = null, offerVisible = false, ticket = null, notice = null, pending = false,
      detour = KeeperDetour.Idle,
    )
    return KeeperJourneyStep(changed = true)
  }

  fun manual(
    intent: KeeperJourneyIntent,
    origin: Station,
    question: String?,
    languageOverride: String? = null,
  ): KeeperJourneyStep {
    if (snapshot != null) return KeeperJourneyStep()
    val asked = question?.trim()?.take(200)?.takeIf { it.isNotEmpty() }
    if (question != null && asked == null) return KeeperJourneyStep()
    generation += 1
    autoFetched = true
    val language = languageOverride ?: canonicalLanguageCode(origin.language)
    val request = KeeperJourneyRequest(
      v = KEEPER_JOURNEY_VERSION,
      originId = origin.uuid,
      choice = if (asked == null) intent.wire else null,
      question = asked,
      language = language,
    )
    inflight = Inflight(generation, origin.uuid, visitId, automatic = false, question = asked)
    playing = origin
    ui = ui.copy(pending = true, notice = null)
    return KeeperJourneyStep(
      request = request,
      generation = generation,
      changed = true,
      passThroughQuestion = asked,
    )
  }

  fun onResponse(generation: Int, result: Result<KeeperJourneyResponse>): KeeperResponseOutcome {
    val flight = inflight
    if (flight == null || flight.generation != generation || generation != this.generation) return KeeperResponseOutcome.Dropped
    if (!visitOpen || flight.visitId != visitId) {
      inflight = null
      ui = ui.copy(pending = false)
      return KeeperResponseOutcome.Dropped
    }
    inflight = null
    val body = result.getOrNull()
    if (body == null || !responseApplies(flight, body)) {
      ui = ui.copy(pending = false)
      return KeeperResponseOutcome.Dropped
    }
    if (playing?.uuid != null && playing?.uuid != flight.originId && ui.detour is KeeperDetour.Idle) {
      ui = ui.copy(pending = false)
      return KeeperResponseOutcome.Dropped
    }
    when (body.status) {
      "pass_through" -> {
        ui = ui.copy(pending = false)
        return KeeperResponseOutcome.PassThrough
      }
      "proposal" -> {
        val origin = resolve(flight.originId) ?: playing
        val target = body.targetId?.let(resolve)
        if (origin == null || target == null) {
          ui = ui.copy(pending = false)
          return KeeperResponseOutcome.Dropped
        }
        val offer = buildOffer(body, origin, target)
        if (offer == null) {
          ui = ui.copy(pending = false)
          return KeeperResponseOutcome.Dropped
        }
        if (flight.automatic) {
          if (dismissed) {
            ui = ui.copy(pending = false)
            return KeeperResponseOutcome.Dropped
          }
          ui = ui.copy(offer = offer, pending = false, notice = null)
          publishVisibility()
          return KeeperResponseOutcome.Applied
        }
        ui = ui.copy(
          offer = offer,
          ticket = KeeperTicket(offer, origin, target),
          pending = false,
          notice = null,
          offerVisible = false,
        )
        return KeeperResponseOutcome.Applied
      }
      "no_match" -> {
        val origin = resolve(flight.originId) ?: playing
        if (flight.automatic || origin == null) {
          ui = ui.copy(pending = false, offer = if (flight.automatic) null else ui.offer)
          publishVisibility()
          return KeeperResponseOutcome.Applied
        }
        ui = ui.copy(pending = false, notice = noticeFor(body, origin), ticket = null)
        return KeeperResponseOutcome.Applied
      }
      "clarify" -> {
        if (flight.automatic) {
          ui = ui.copy(pending = false)
          return KeeperResponseOutcome.Applied
        }
        val options = body.options.orEmpty().map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        ui = ui.copy(
          pending = false,
          notice = KeeperNotice(kind = KeeperNoticeKind.CLARIFY, options = options),
          ticket = null,
        )
        return KeeperResponseOutcome.Applied
      }
      else -> {
        ui = ui.copy(pending = false)
        return KeeperResponseOutcome.Dropped
      }
    }
  }

  /** Resize and rotation keep the same ticket. The ViewModel holds this object. */
  fun noteConfigurationChange(): KeeperTicket? = ui.ticket

  private fun afterAttention(forceChanged: Boolean = false): KeeperJourneyStep {
    val fetch = maybeAutoFetch()
    val visibilityChanged = publishVisibility()
    return KeeperJourneyStep(
      request = fetch,
      generation = generation,
      changed = forceChanged || visibilityChanged || fetch != null,
    )
  }

  private fun maybeAutoFetch(): KeeperJourneyRequest? {
    if (!visitOpen || dismissed || autoFetched || ui.ticket != null) return null
    if (ui.detour !is KeeperDetour.Idle) return null
    val station = playing ?: return null
    if (canonicalLanguageCode(station.language) == null) return null
    val reached = signal == KeeperSignal.LIVE && !reconnecting && seconds >= KEEPER_JOURNEY_LISTEN_SECONDS
    if (!reached || quiet) return null
    eligible = true
    if (surfaceBlocked || inputBlocked || car) return null
    autoFetched = true
    generation += 1
    val request = KeeperJourneyRequest(
      v = KEEPER_JOURNEY_VERSION,
      originId = station.uuid,
      choice = KeeperJourneyIntent.LANGUAGE_ABROAD.wire,
      language = canonicalLanguageCode(station.language),
    )
    inflight = Inflight(generation, station.uuid, visitId, automatic = true, question = null)
    return request
  }

  private fun publishVisibility(): Boolean {
    val visible = computeOfferVisible()
    if (ui.offerVisible == visible && ui.eligible == eligible) return false
    ui = ui.copy(offerVisible = visible, eligible = eligible)
    return true
  }

  private fun computeOfferVisible(): Boolean {
    val offer = ui.offer ?: return false
    if (!visitOpen || dismissed || ui.ticket != null || ui.notice != null || ui.pending) return false
    if (quiet || surfaceBlocked || inputBlocked || car) return false
    if (signal != KeeperSignal.LIVE || reconnecting) return false
    if (ui.detour !is KeeperDetour.Idle) return false
    if (playing?.uuid != offer.originId) return false
    return true
  }

  private fun responseApplies(flight: Inflight, body: KeeperJourneyResponse): Boolean {
    if (body.v != KEEPER_JOURNEY_VERSION) return false
    if (body.originId != flight.originId) return false
    return body.status in setOf("proposal", "clarify", "no_match", "pass_through")
  }

  private fun buildOffer(body: KeeperJourneyResponse, origin: Station, target: Station): KeeperOffer? {
    val intent = KeeperJourneyIntent.fromWire(body.intent) ?: return null
    if (target.uuid == origin.uuid || target.playableUrl == null) return null
    val toPlace = verifiedPlace(target) ?: return null
    val fromPlace = verifiedPlace(origin)
    val language = languageLabel(body.language) ?: languageLabel(target.language) ?: languageLabel(origin.language)
    val city = verifiedCity(origin)
    when (intent) {
      KeeperJourneyIntent.LANGUAGE_ABROAD -> {
        if (language == null) return null
        if (sameCountry(origin, target)) return null
      }
      KeeperJourneyIntent.CITY_MUSIC -> {
        val there = verifiedCity(target)
        if (city == null || there == null || !there.equals(city, ignoreCase = true)) return null
      }
    }
    return KeeperOffer(
      intent = intent,
      originId = origin.uuid,
      targetId = target.uuid,
      languageLabel = language.orEmpty(),
      toPlace = toPlace,
      fromPlace = fromPlace,
      city = city,
      targetName = target.name,
      targetShortName = tidyStationName(target.name),
      originName = origin.name,
      originShortName = tidyStationName(origin.name),
    )
  }

  private fun sameCountry(origin: Station, target: Station): Boolean {
    val originCode = origin.countryCode?.trim()?.takeIf { it.isNotEmpty() }
    val targetCode = target.countryCode?.trim()?.takeIf { it.isNotEmpty() }
    if (originCode != null && targetCode != null) return originCode.equals(targetCode, ignoreCase = true)
    return origin.country.isNotBlank() && origin.country.equals(target.country, ignoreCase = true)
  }

  private fun noticeFor(body: KeeperJourneyResponse, origin: Station): KeeperNotice {
    val intent = KeeperJourneyIntent.fromWire(body.intent)
    return if (intent == KeeperJourneyIntent.CITY_MUSIC) {
      KeeperNotice(
        kind = KeeperNoticeKind.NO_MATCH_CITY,
        city = verifiedCity(origin),
        country = origin.country.ifBlank { null },
      )
    } else {
      KeeperNotice(
        kind = KeeperNoticeKind.NO_MATCH_LANGUAGE,
        languageLabel = languageLabel(body.language) ?: languageLabel(origin.language),
        country = origin.country.ifBlank { null },
      )
    }
  }
}
