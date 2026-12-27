package com.elsewheremusic.app.data

import java.util.Locale

internal fun Station.journeyLanguages() = normalizeLanguages(language).mapNotNull(::canonicalLanguageCode).distinct()

// Only use the catalog for evidence. A matching id in a search result is insufficient.
internal fun curatedJourneyStation(id: String): Station? = CuratedStations.all.firstOrNull { it.uuid == id }

private val countries by lazy { Locale.getISOCountries().toSet() }

private fun Station.knownCountry(): String? =
  countryCode?.trim()?.uppercase()?.takeIf { country.isNotBlank() && it in countries }

private val exclusion = Regex("""\b(?:outside|except|not in)\s+(?:the\s+)?(.+)$""", RegexOption.IGNORE_CASE)

private fun excludedCountry(question: String?): String? {
  val place = exclusion.find(question.orEmpty())?.groupValues?.get(1)
    ?.trimEnd(' ', '.', '!', '?', ',')?.removeSuffix(" please") ?: return null
  return CuratedStations.forCountry(place).firstOrNull()?.countryCode
    ?: countries.firstOrNull { it.equals(place, true) || Locale("", it).getDisplayCountry(Locale.ENGLISH).equals(place, true) }
    ?: "" // Never broaden an unresolved exclusion to the origin country.
}

internal fun requestedLanguage(question: String?): String? {
  // Match language names, not two-letter words such as "in" or "to".
  val words = Regex("""\p{L}{3,}""").findAll(question.orEmpty().substringBeforeCountry())
  return words.mapNotNull { canonicalLanguageCode(it.value) }.distinct().singleOrNull()
}

private fun String.substringBeforeCountry(): String = exclusion.find(this)?.let { take(it.range.first) } ?: this

/** Constraints survive clarification and a single choice-only rematch. */
internal data class Inflight(
  val generation: Int,
  val origin: Station,
  val visitId: Long,
  val automatic: Boolean,
  val intent: KeeperJourneyIntent,
  val question: String? = null,
  val language: String? = null,
  val excludedId: String? = null,
) {
  private val excludedCountry = excludedCountry(question)
  private val languages = origin.journeyLanguages()
  private val requested = language ?: requestedLanguage(question)
  private val expected = requested ?: languages.singleOrNull()?.takeIf { intent == KeeperJourneyIntent.LANGUAGE_ABROAD }

  fun request(): KeeperJourneyRequest {
    val typed = question.takeIf { excludedId == null }
    return KeeperJourneyRequest(
      originId = origin.uuid,
      choice = if (typed == null) intent.wire else null,
      question = typed,
      language = language,
      excludedIds = excludedId?.let { listOf(it) },
    )
  }

  fun accepts(body: KeeperJourneyResponse): Boolean {
    if (body.v != KEEPER_JOURNEY_VERSION || body.originId != origin.uuid) return false
    if (body.status != "proposal" && body.targetId != null) return false
    if (body.status != "clarify" && body.options != null) return false
    if (body.status == "pass_through") {
      return question != null && language == null && excludedId == null && body.intent == "existing_answer" &&
        body.language == null && (body.reason == null || body.reason == "existing_answer")
    }
    if (body.intent != intent.wire) return false
    if (body.language != null && (canonicalLanguageCode(body.language) != body.language ||
        (expected != null && body.language != expected))) return false
    return when (body.status) {
      "clarify" -> {
        val options = body.options.orEmpty()
        intent == KeeperJourneyIntent.LANGUAGE_ABROAD && requested == null && excludedId == null &&
          body.reason == null && body.language == null && options.isNotEmpty() &&
          options.distinct().size == options.size && options.all { it in languages }
      }
      "no_match" -> body.reason == "insufficient_evidence"
      "proposal" -> !body.targetId.isNullOrBlank() && body.targetId != origin.uuid &&
        body.targetId != excludedId && excludedCountry != "" && when (intent) {
          KeeperJourneyIntent.LANGUAGE_ABROAD -> body.reason == "same_language_other_country" &&
            expected != null && body.language == expected && expected in languages
          KeeperJourneyIntent.CITY_MUSIC -> body.reason == "same_city_music_format" && body.language == expected
        }
      else -> false
    }
  }

  fun offer(body: KeeperJourneyResponse, target: Station): KeeperOffer? {
    val home = origin.knownCountry() ?: return null
    val there = target.knownCountry() ?: return null
    if (there == excludedCountry || target.uuid != body.targetId || target.name.isBlank()) return null
    val stream = normalizeStreamKey(origin.playableUrl)
    if (stream.isBlank() || stream == normalizeStreamKey(target.playableUrl)) return null
    if (body.language != null && body.language !in target.journeyLanguages()) return null
    val city = verifiedCity(origin)
    when (intent) {
      KeeperJourneyIntent.LANGUAGE_ABROAD -> if (home == there || origin.country.equals(target.country, true)) return null
      // The reviewed reason is the server's format attestation. Never infer format from tags.
      KeeperJourneyIntent.CITY_MUSIC -> if (home != there || city == null ||
        !city.equals(verifiedCity(target), true) || !origin.country.equals(target.country, true)) return null
    }
    return KeeperOffer(
      intent = intent,
      originId = origin.uuid,
      targetId = target.uuid,
      languageLabel = languageLabel(body.language).orEmpty(),
      toPlace = verifiedPlace(target) ?: return null,
      fromPlace = verifiedPlace(origin),
      city = city,
      targetName = target.name,
      targetShortName = tidyStationName(target.name),
      originName = origin.name,
      originShortName = tidyStationName(origin.name),
    )
  }

  fun noMatch(): KeeperNotice = when (intent) {
    KeeperJourneyIntent.CITY_MUSIC -> KeeperNotice(KeeperNoticeKind.NO_MATCH_CITY, city = verifiedCity(origin))
    KeeperJourneyIntent.LANGUAGE_ABROAD -> KeeperNotice(
      KeeperNoticeKind.NO_MATCH_LANGUAGE,
      languageLabel = languageLabel(expected),
      country = excludedCountry?.takeIf { it.isNotEmpty() }?.let { Locale("", it).getDisplayCountry(Locale.ENGLISH) }
        ?: origin.country,
    )
  }
}
