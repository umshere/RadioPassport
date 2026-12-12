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
  /** A viable, attentive opportunity has occurred during this Desk visit. */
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

sealed interface KeeperResponseOutcome {
  data object Applied : KeeperResponseOutcome
  data object Dropped : KeeperResponseOutcome
  data object PassThrough : KeeperResponseOutcome
  data class Rematch(val step: KeeperJourneyStep) : KeeperResponseOutcome
}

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
  return q.trimEnd('.', '!', '?').removePrefix("please ").removeSuffix(" please") in setOf(
    "back", "return", "take me back", "go back", "bring me back",
    "back to the original station", "return to the original station", "take me back to my previous station",
  )
}

fun classifyJourneyQuestion(question: String): KeeperJourneyIntent? {
  val q = question.trim().lowercase()
    .replace('\u2019', '\'')
    .replace(Regex("\\s+"), " ")
  if (q.isEmpty() || q.startsWith("what's playing") || q.startsWith("what is playing") ||
    q.startsWith("tell me about ") || q.startsWith("who is playing")) return null
  val abroad = listOf("outside", "abroad", "overseas", "another country", "other country", "different country", "except", "not in")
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
    val languages = curatedJourneyStation(request.originId)?.journeyLanguages() ?: return null
    val language = request.language ?: requestedLanguage(question) ?: languages.singleOrNull()
    if (intent == KeeperJourneyIntent.LANGUAGE_ABROAD && language == null) {
      return KeeperJourneyResponse(1, request.originId, "clarify", intent.wire, options = languages)
    }
    return when (intent) {
      KeeperJourneyIntent.LANGUAGE_ABROAD -> languageAbroad(request.originId, language ?: return null, excluded.orEmpty())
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
 * Visit, attention, and detour rules. Only the ViewModel sends requests and tunes.
 */
class KeeperJourneyController internal constructor(
  private val readQueue: () -> List<Station>,
  private val available: (Station) -> Boolean,
  private val resolve: (String) -> Station?,
  private val measurement: KeeperMeasurement?,
) {
  constructor(readQueue: () -> List<Station>, available: (Station) -> Boolean, resolve: (String) -> Station?) :
    this(readQueue, available, resolve, null)

  constructor(readQueue: () -> List<Station>, resolve: (String) -> Station?) :
    this(readQueue, { it.playableUrl != null }, resolve)

  var ui: KeeperJourneyUi = KeeperJourneyUi(enabled = true)
    private set

  private var snapshot: KeeperQueueSnapshot? = null
  private var visitOpen = false
  private var visitId = 0L
  private var autoFetched = false
  private var foreground = false
  private var proposal: Inflight? = null
  private var clarification: Inflight? = null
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
    autoFetched = false
    clearProposals()
    ui = ui.copy(eligible = false)
    return afterAttention(forceChanged = true)
  }

  private fun clearProposals() {
    generation += 1
    inflight = null
    proposal = null
    clarification = null
    ui = ui.copy(offer = null, offerVisible = false, ticket = null, notice = null, pending = false)
  }

  fun closeVisit(): KeeperJourneyStep {
    if (!visitOpen) return KeeperJourneyStep()
    measurement?.closeDesk()
    visitOpen = false
    inputBlocked = false
    clearProposals()
    ui = ui.copy(eligible = false)
    return KeeperJourneyStep(changed = true)
  }

  fun setForeground(value: Boolean): KeeperJourneyStep {
    foreground = value
    return afterAttention()
  }

  fun setQuiet(value: Boolean): KeeperJourneyStep {
    if (value) measurement?.optOut()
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
    if (quiet) measurement?.optOut()
    val saved = snapshot
    if (saved != null && saved.generation != playbackGeneration) {
      measurement?.stopWatching()
      return KeeperJourneyStep()
    }
    val changedSource = saved == null && playing != null &&
      (playing?.uuid != station?.uuid || playing?.playableUrl != station?.playableUrl)
    if (changedSource) clearProposals()
    this.quiet = quiet
    this.signal = signal
    this.seconds = seconds
    this.reconnecting = reconnecting
    playing = station
    if (saved != null && measurement != null) {
      val target = when (val d = ui.detour) {
        is KeeperDetour.Connecting -> d.target
        is KeeperDetour.Away -> d.target
        else -> null
      }
      if (target == null || station == null || station.uuid != target.uuid || station.playableUrl != target.playableUrl) {
        measurement.stopWatching()
      } else if (ui.detour is KeeperDetour.Away) {
        measurement.sample(signal == KeeperSignal.LIVE && !reconnecting, seconds)
      }
    }
    if (saved != null && !reconnecting && station != null) {
      val detour = ui.detour
      if (detour is KeeperDetour.Connecting && station.uuid == detour.target.uuid) {
        if (signal == KeeperSignal.LIVE) {
          if (saved.ownedQueue != readQueue()) return onUnrelatedTune()
          if (detour.returning) {
            // The live origin selects the exact saved index, also for notification and car hops.
            if (saved.ordered[saved.index].uuid != station.uuid) return onUnrelatedTune()
            if (station.playableUrl == detour.target.playableUrl) measurement?.returned() else measurement?.retire()
            snapshot = null
            ui = ui.copy(detour = KeeperDetour.Idle)
            return KeeperJourneyStep(changed = true, queue = saved.ordered)
          }
          ui = ui.copy(detour = KeeperDetour.Away(station, saved.origin, detour.intent))
          measurement?.sample(live = true, continuousSeconds = seconds)
          return KeeperJourneyStep(changed = true)
        }
        if (signal == KeeperSignal.ERROR) return failAttempt()
      }
      if (detour is KeeperDetour.Away && station.uuid == detour.target.uuid && signal == KeeperSignal.ERROR) {
        return failAttempt()
      }
    }
    return afterAttention(forceChanged = changedSource)
  }

  fun dismissOffer(): KeeperJourneyStep {
    if (ui.offer == null && ui.notice == null) return KeeperJourneyStep()
    clearProposals()
    return KeeperJourneyStep(changed = true)
  }

  fun openTicket(): KeeperJourneyStep {
    val offer = ui.offer?.takeIf { ui.offerVisible } ?: return KeeperJourneyStep()
    val flight = proposal ?: return KeeperJourneyStep()
    val origin = flight.origin
    val target = resolve(offer.targetId) ?: return dismissOffer()
    if (!available(target)) return rematch(flight.copy(automatic = false), target, offer)
    ui = ui.copy(ticket = KeeperTicket(offer, origin, target), offerVisible = false)
    return KeeperJourneyStep(changed = true)
  }

  /** Stay and system Back restore only an invitation that was actually visible. */
  fun closeTicket(): KeeperJourneyStep {
    if (ui.ticket == null) return KeeperJourneyStep()
    if (ui.offer == null) clearProposals() else ui = ui.copy(ticket = null)
    return afterAttention(forceChanged = true)
  }

  fun confirmSwitch(target: Station): KeeperJourneyStep {
    val ticket = ui.ticket ?: return KeeperJourneyStep()
    if (ticket.target != target || snapshot != null || ui.detour !is KeeperDetour.Idle) return KeeperJourneyStep()
    val origin = playing?.takeIf { it.uuid == ticket.origin.uuid } ?: return onUnrelatedTune()
    val checked = revalidate()
    if (checked.changed) return checked
    val saved = KeeperQueueSnapshot.capture(origin, readQueue(), listOf(target)) ?: return onUnrelatedTune()
    if (proposal?.automatic == true) measurement?.tune()
    autoFetched = true
    clearProposals()
    return connect(saved, target, ticket.offer.intent, returning = false).copy(queue = saved.ownedQueue)
  }

  /** A single-item hop belongs to this trip. Do not expand the queue or retire the return. */
  fun ownedHop(delta: Int): KeeperJourneyStep? {
    val saved = snapshot ?: return null
    if (saved.ownedQueue != readQueue()) return null
    val away = ui.detour as? KeeperDetour.Away ?: return KeeperJourneyStep()
    val next = stepInQueue(saved.ownedQueue, away.target.uuid, delta) ?: return KeeperJourneyStep()
    if (next != away.target || !available(next)) return KeeperJourneyStep()
    measurement?.stopWatching()
    return connect(saved.nextAttempt(), next, away.intent, returning = false)
  }

  fun confirmReturn(unavailable: (Station) -> Boolean = { false }): KeeperJourneyStep {
    val saved = snapshot ?: return KeeperJourneyStep()
    val intent = when (val detour = ui.detour) {
      is KeeperDetour.Away -> detour.intent
      is KeeperDetour.Failed -> detour.intent
      else -> return KeeperJourneyStep()
    }
    if (saved.ownedQueue != readQueue()) return onUnrelatedTune()
    measurement?.returnRequested()
    if (unavailable(saved.origin)) {
      // A preflight refusal must leave the current player generation and audio alone.
      ui = ui.copy(detour = KeeperDetour.Failed(saved.origin, saved.origin, intent, returning = true))
      return KeeperJourneyStep(changed = true, unavailable = saved.origin)
    }
    measurement?.stopWatching()
    return connect(saved.nextAttempt(), saved.origin, intent, returning = true)
  }

  fun confirmRetry(): KeeperJourneyStep {
    val saved = snapshot ?: return KeeperJourneyStep()
    val failed = ui.detour as? KeeperDetour.Failed ?: return KeeperJourneyStep()
    if (saved.ownedQueue != readQueue()) return onUnrelatedTune()
    if (!failed.returning) measurement?.retry()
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
    if (!failed.returning) measurement?.failed()
    ui = ui.copy(detour = failed)
    return KeeperJourneyStep(changed = true)
  }

  /** An outside queue change wins even if it picks the same media id. */
  fun onUnrelatedTune(): KeeperJourneyStep {
    measurement?.retire()
    clearProposals()
    snapshot = null
    playing = null
    seconds = 0
    ui = ui.copy(detour = KeeperDetour.Idle)
    return KeeperJourneyStep(changed = true)
  }

  fun manual(
    intent: KeeperJourneyIntent,
    origin: Station,
    question: String?,
  ): KeeperJourneyStep {
    val asked = question?.trim()
    if (asked != null && asked.length !in 1..200) return KeeperJourneyStep()
    if (!visitOpen || snapshot != null || ui.ticket != null || ui.pending || playing?.uuid != origin.uuid) {
      return KeeperJourneyStep()
    }
    val trusted = trustedOrigin() ?: return KeeperJourneyStep()
    val language = if (asked == null && intent == KeeperJourneyIntent.LANGUAGE_ABROAD) {
      canonicalLanguageCode(trusted.language) ?: return KeeperJourneyStep()
    } else null
    return begin(Inflight(++generation, trusted, visitId, false, intent, asked, language))
  }

  fun clarify(option: String): KeeperJourneyStep {
    val flight = clarification ?: return KeeperJourneyStep()
    if (option !in ui.notice?.options.orEmpty() || flight.origin != trustedOrigin()) return KeeperJourneyStep()
    return begin(flight.copy(generation = ++generation, language = option))
  }

  private fun trustedOrigin(): Station? {
    val station = playing ?: return null
    val trusted = resolve(station.uuid) ?: return null
    return trusted.takeIf { it.uuid == station.uuid && it.playableUrl != null &&
      normalizeStreamKey(it.playableUrl) == normalizeStreamKey(station.playableUrl) }
  }

  private fun begin(flight: Inflight): KeeperJourneyStep {
    inflight = flight
    proposal = null
    clarification = null
    ui = ui.copy(pending = !flight.automatic, notice = null, ticket = null, offer = null, offerVisible = false)
    return KeeperJourneyStep(
      request = flight.request(),
      generation = flight.generation,
      changed = true,
      passThroughQuestion = flight.question,
    )
  }

  private fun rematch(flight: Inflight, target: Station, offer: KeeperOffer): KeeperJourneyStep {
    val request = if (ui.ticket != null) flight.copy(automatic = false) else flight
    if (request.excludedId != null) {
      noMatch(request)
      return KeeperJourneyStep(changed = true)
    }
    return begin(request.copy(
      generation = ++generation,
      excludedId = target.uuid,
      language = canonicalLanguageCode(offer.languageLabel),
    ))
  }

  private fun noMatch(flight: Inflight) {
    clearProposals()
    if (!flight.automatic) ui = ui.copy(notice = flight.noMatch())
  }

  fun onResponse(generation: Int, result: Result<KeeperJourneyResponse>): KeeperResponseOutcome {
    val flight = inflight ?: return KeeperResponseOutcome.Dropped
    if (flight.generation != generation || generation != this.generation) return KeeperResponseOutcome.Dropped
    inflight = null
    ui = ui.copy(pending = false)
    val body = result.getOrNull()
    if (!visitOpen || flight.visitId != visitId || snapshot != null || flight.origin != trustedOrigin() ||
      body == null || !flight.accepts(body)) {
      if (flight.excludedId != null && flight.origin == trustedOrigin()) noMatch(flight)
      return KeeperResponseOutcome.Dropped
    }
    when (body.status) {
      "pass_through" -> return KeeperResponseOutcome.PassThrough
      "proposal" -> {
        val target = body.targetId?.let(resolve)
        val offer = target?.let { flight.offer(body, it) }
        val excludedStream = flight.excludedId?.let(resolve)?.playableUrl
        if (target == null || offer == null ||
          (excludedStream != null && normalizeStreamKey(excludedStream) == normalizeStreamKey(target.playableUrl))) {
          noMatch(flight)
          return KeeperResponseOutcome.Dropped
        }
        if (!available(target)) {
          if (flight.automatic && !attentive()) return KeeperResponseOutcome.Dropped
          val step = rematch(flight, target, offer)
          if (step.request != null) return KeeperResponseOutcome.Rematch(step)
        } else {
          proposal = flight
          if (flight.automatic) {
            ui = ui.copy(offer = offer)
            publishVisibility()
          } else {
            ui = ui.copy(ticket = KeeperTicket(offer, flight.origin, target))
          }
        }
      }
      "no_match" -> noMatch(flight)
      "clarify" -> if (!flight.automatic) {
        clarification = flight
        ui = ui.copy(notice = KeeperNotice(KeeperNoticeKind.CLARIFY, options = body.options.orEmpty()))
      }
    }
    return KeeperResponseOutcome.Applied
  }

  private fun attentive() = foreground && !quiet && !surfaceBlocked && !inputBlocked && !car

  private fun reachedThreshold() =
    signal == KeeperSignal.LIVE && !reconnecting && seconds >= KEEPER_JOURNEY_LISTEN_SECONDS

  /** Recheck a ticket as soon as transport or failure evidence changes, and again on tap. */
  fun revalidate(): KeeperJourneyStep {
    val flight = proposal ?: return KeeperJourneyStep()
    if (flight.automatic && !attentive() && ui.ticket == null) return KeeperJourneyStep()
    val offer = ui.ticket?.offer ?: ui.offer ?: return KeeperJourneyStep()
    val target = resolve(offer.targetId)
    if (target == null || (ui.ticket != null && ui.ticket?.target != target)) {
      noMatch(flight)
      return KeeperJourneyStep(changed = true)
    }
    return if (available(target)) KeeperJourneyStep() else rematch(flight, target, offer)
  }

  private fun afterAttention(forceChanged: Boolean = false): KeeperJourneyStep {
    val previous = ui
    if ((quiet || !reachedThreshold()) && (proposal?.automatic == true || inflight?.automatic == true)) {
      clearProposals()
    }
    if (visitOpen && snapshot == null && (ui.ticket != null || ui.offer != null)) {
      val checked = revalidate()
      if (checked.changed) return checked
    }
    if (visitOpen && snapshot == null && reachedThreshold() && attentive()) {
      if (!autoFetched && inflight == null && ui.ticket == null && ui.notice == null) {
        val station = trustedOrigin()
        val language = station?.journeyLanguages()?.singleOrNull()
        if (station != null && language != null) {
          autoFetched = true
          return begin(Inflight(++generation, station, visitId, true, KeeperJourneyIntent.LANGUAGE_ABROAD, language = language))
        }
      }
    }
    publishVisibility()
    return KeeperJourneyStep(changed = forceChanged || previous != ui)
  }

  fun onOfferVisibility(visibleFraction: Float) {
    if (visitOpen && ui.offerVisible && attentive()) measurement?.impression(visibleFraction)
  }

  private fun publishVisibility() {
    val visible = visitOpen && ui.offer != null && ui.ticket == null && attentive() && reachedThreshold() &&
      ui.offer?.originId == playing?.uuid && snapshot == null
    // An attentive, viable opportunity counts before layout, including below the fold.
    if (visible && !ui.eligible) measurement?.eligible()
    ui = ui.copy(offerVisible = visible, eligible = ui.eligible || visible)
  }
}
