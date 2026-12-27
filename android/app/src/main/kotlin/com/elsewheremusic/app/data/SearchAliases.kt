package com.elsewheremusic.app.data

import java.text.Normalizer
import kotlin.math.ln1p

object SearchAliases {
  private val COMBINING_MARKS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")
  private val WHITESPACE_REGEX = Regex("\\s+")
  private val WORD_SPLIT_REGEX = Regex("[^\\p{L}\\p{N}]+")

  /**
   * Bidirectional spelling variants and historical/local place names.
   * Each group's members expand to one another when searching.
   */
  private val BIDIRECTIONAL_GROUPS: List<List<String>> = listOf(
    // Kerala & India
    listOf("thiruvananthapuram", "trivandrum"),
    listOf("kochi", "cochin"),
    listOf("kozhikode", "calicut"),
    listOf("thrissur", "trichur"),
    listOf("alappuzha", "alleppey"),
    listOf("kollam", "quilon"),
    listOf("palakkad", "palghat"),
    listOf("kannur", "cannanore"),
    listOf("mumbai", "bombay"),
    listOf("chennai", "madras"),
    listOf("bengaluru", "bangalore"),
    listOf("kolkata", "calcutta"),
    listOf("pune", "poona"),
    listOf("vadodara", "baroda"),
    listOf("varanasi", "benares", "banaras"),
    listOf("mysuru", "mysore"),
    listOf("mangaluru", "mangalore"),
    listOf("puducherry", "pondicherry"),
    listOf("odisha", "orissa"),

    // Global cities, countries & local spellings
    listOf("new york", "nyc", "new york city"),
    listOf("los angeles", "la"),
    listOf("san francisco", "sf"),
    listOf("united kingdom", "uk", "britain"),
    listOf("united states", "usa", "us"),
    listOf("united arab emirates", "uae"),
    listOf("brazil", "brasil"),
    listOf("germany", "deutschland"),
    listOf("japan", "nippon", "nihon"),
    listOf("spain", "espana", "españa"),
    listOf("italy", "italia"),
    listOf("são paulo", "sao paulo"),
    listOf("cologne", "koln", "köln"),
    listOf("munich", "munchen", "münchen"),
    listOf("vienna", "wien"),
    listOf("prague", "praha"),
    listOf("beijing", "peking"),
    listOf("ho chi minh", "saigon"),
  )

  /**
   * One-way typo corrections, abbreviations, and broadcaster aliases.
   */
  private val ONE_WAY_ALIASES: Map<String, List<String>> = mapOf(
    "malaylam" to listOf("malayalam"),
    "malyalam" to listOf("malayalam"),
    "malayalm" to listOf("malayalam"),
    "air" to listOf("all india radio", "akashvani"),
    "all india radio" to listOf("akashvani"),
    "akashvani" to listOf("all india radio"),
    "tvm" to listOf("thiruvananthapuram", "trivandrum"),
    "ernakulam" to listOf("kochi", "cochin"),
    "blore" to listOf("bengaluru", "bangalore"),
    "blr" to listOf("bengaluru", "bangalore"),
    "keralam" to listOf("kerala"),
    "tamizh" to listOf("tamil"),
    "telgu" to listOf("telugu"),
    "kanada" to listOf("kannada"),
    "bolywood" to listOf("bollywood"),
  )

  /**
   * Short (2-letter) aliases that are safe to expand inside multi-word queries.
   * Excludes "la" inside multi-word phrases to avoid colliding with Spanish/French "la".
   */
  private val SAFE_SHORT_TOKEN_ALIASES: Set<String> = setOf("uk", "us", "sf")

  private val EXACT_LOOKUP: Map<String, List<String>> by lazy {
    val map = LinkedHashMap<String, MutableList<String>>()

    fun addMapping(key: String, target: String) {
      val normKey = normalizeExact(key)
      val normTarget = normalizeExact(target)
      if (normKey == normTarget) return
      val bucket = map.getOrPut(normKey) { mutableListOf() }
      if (bucket.none { it.equals(target, ignoreCase = true) }) {
        bucket.add(target)
      }
    }

    BIDIRECTIONAL_GROUPS.forEach { group ->
      for (source in group) {
        for (target in group) {
          if (!source.equals(target, ignoreCase = true)) {
            addMapping(source, target)
          }
        }
      }
    }

    ONE_WAY_ALIASES.forEach { (source, targets) ->
      targets.forEach { target -> addMapping(source, target) }
    }

    map
  }

  private val FOLDED_LOOKUP: Map<String, List<String>> by lazy {
    val map = LinkedHashMap<String, MutableList<String>>()
    EXACT_LOOKUP.forEach { (key, targets) ->
      val folded = foldDiacritics(key)
      val bucket = map.getOrPut(folded) { mutableListOf() }
      targets.forEach { target ->
        if (bucket.none { it.equals(target, ignoreCase = true) }) {
          bucket.add(target)
        }
      }
    }
    map
  }

  fun expandSearchTerms(rawQuery: String, maxTerms: Int = 3): List<String> {
    if (maxTerms <= 0) return emptyList()
    val trimmed = rawQuery.trim().replace(WHITESPACE_REGEX, " ")
    if (trimmed.isEmpty()) return emptyList()

    val results = mutableListOf<String>()
    val seen = LinkedHashSet<String>()

    fun addTerm(candidate: String) {
      if (results.size >= maxTerms) return
      val cleaned = candidate.trim().replace(WHITESPACE_REGEX, " ")
      if (cleaned.isEmpty()) return
      val key = normalizeExact(cleaned)
      if (seen.add(key)) {
        results.add(cleaned)
      }
    }

    // Always keep the user's trimmed query first.
    addTerm(trimmed)
    if (results.size >= maxTerms) return results

    val normalized = normalizeExact(trimmed)
    val folded = foldDiacritics(normalized)

    // 1. Full-phrase match (exact first, then diacritic-folded).
    val phraseMatches = EXACT_LOOKUP[normalized] ?: FOLDED_LOOKUP[folded]
    phraseMatches?.forEach { addTerm(it) }
    if (results.size >= maxTerms) return results

    // 2. Token-level match inside multi-word queries (e.g. "trivandrum fm", "malaylam radio").
    val tokens = normalized.split(" ").filter { it.isNotBlank() }
    if (tokens.size > 1) {
      for (index in tokens.indices) {
        if (results.size >= maxTerms) break
        val token = tokens[index]
        val foldedToken = foldDiacritics(token)
        if (token.length < 3 && foldedToken !in SAFE_SHORT_TOKEN_ALIASES) continue

        val tokenMatches = EXACT_LOOKUP[token] ?: FOLDED_LOOKUP[foldedToken] ?: continue
        for (alias in tokenMatches) {
          if (results.size >= maxTerms) break
          val replaced = tokens.toMutableList().also { it[index] = alias }.joinToString(" ")
          addTerm(replaced)
          if (results.size < maxTerms) {
            addTerm(alias)
          }
        }
      }
    }

    return results
  }

  fun fuzzyRankSearchResults(
    query: String,
    stations: List<Station>,
    failedIds: Set<String> = emptySet(),
  ): List<Station> {
    if (stations.isEmpty()) return emptyList()

    val terms = expandSearchTerms(query, maxTerms = 4)
    val preparedTerms = terms.mapIndexed { idx, term ->
      val norm = normalizeExact(term)
      PreparedTerm(
        norm = norm,
        folded = foldDiacritics(norm),
        isOriginal = idx == 0,
      )
    }

    val queryTokens = if (preparedTerms.isNotEmpty()) {
      preparedTerms.first().folded
        .split(WORD_SPLIT_REGEX)
        .filter { it.length >= 2 }
        .distinct()
    } else {
      emptyList()
    }

    val scored = stations.map { station ->
      val failed = station.uuid in failedIds
      val matchScore = if (preparedTerms.isEmpty()) {
        0
      } else {
        scoreStation(station, preparedTerms, queryTokens)
      }
      val qualityBonus = qualityTieBreaker(station)
      ScoredStation(
        station = station,
        failed = failed,
        score = matchScore + qualityBonus,
        clicks = station.clickCount ?: 0,
      )
    }

    return scored
      .sortedWith(
        compareBy<ScoredStation> { it.failed }
          .thenByDescending { it.score }
          .thenByDescending { it.clicks }
          .thenBy { it.station.name.lowercase() },
      )
      .map { it.station }
  }

  private data class PreparedTerm(
    val norm: String,
    val folded: String,
    val isOriginal: Boolean,
  )

  private data class ScoredStation(
    val station: Station,
    val failed: Boolean,
    val score: Int,
    val clicks: Int,
  )

  private fun scoreStation(
    station: Station,
    terms: List<PreparedTerm>,
    queryTokens: List<String>,
  ): Int {
    val nameNorm = normalizeExact(station.name)
    val nameFolded = foldDiacritics(nameNorm)
    val nameWords = nameFolded.split(WORD_SPLIT_REGEX).filter { it.isNotEmpty() }

    val cityNorm = normalizeExact(station.city.orEmpty())
    val cityFolded = foldDiacritics(cityNorm)
    val stateNorm = normalizeExact(station.state.orEmpty())
    val stateFolded = foldDiacritics(stateNorm)

    val rawLangNorm = normalizeExact(station.language.orEmpty())
    val rawLangFolded = foldDiacritics(rawLangNorm)
    val normalizedLangs = normalizeLanguages(station.language).map { foldDiacritics(normalizeExact(it)) }
    val rawLangTokens = rawLangFolded.split(Regex("[,;|/·•]+")).map { it.trim() }.filter { it.isNotEmpty() }

    val countryNorm = normalizeExact(station.country)
    val countryFolded = foldDiacritics(countryNorm)
    val countryCodeFolded = foldDiacritics(normalizeExact(station.countryCode.orEmpty()))

    val tagFoldedList = station.resolvedTags.map { foldDiacritics(normalizeExact(it)) }
    val rawTagsFolded = foldDiacritics(normalizeExact(station.tags.orEmpty()))

    var best = 0

    for (term in terms) {
      val tNorm = term.norm
      val tFolded = term.folded
      if (tFolded.isEmpty()) continue

      val originalBonus = if (term.isOriginal) 50 else 0

      // Tier 1: Exact name match
      val termScore = when {
        nameNorm == tNorm || nameFolded == tFolded -> 10_000
        // Tier 2: Name startsWith
        nameNorm.startsWith(tNorm) || nameFolded.startsWith(tFolded) -> 8_000
        // Tier 3: Name contains (word match slightly ahead of substring match)
        tFolded in nameWords -> 6_300
        nameNorm.contains(tNorm) || nameFolded.contains(tFolded) -> 6_000
        // Tier 4: City / State match
        cityNorm == tNorm || cityFolded == tFolded ||
          stateNorm == tNorm || stateFolded == tFolded -> 4_400
        (cityFolded.isNotEmpty() && (cityNorm.startsWith(tNorm) || cityFolded.startsWith(tFolded))) ||
          (stateFolded.isNotEmpty() && (stateNorm.startsWith(tNorm) || stateFolded.startsWith(tFolded))) -> 4_200
        (cityFolded.isNotEmpty() && (cityNorm.contains(tNorm) || cityFolded.contains(tFolded))) ||
          (stateFolded.isNotEmpty() && (stateNorm.contains(tNorm) || stateFolded.contains(tFolded))) -> 4_000
        // Tier 5: Language match
        tFolded in normalizedLangs || tFolded in rawLangTokens -> 3_300
        rawLangFolded.isNotEmpty() && (rawLangNorm.contains(tNorm) || rawLangFolded.contains(tFolded)) -> 3_000
        // Tier 6: Country match
        countryNorm == tNorm || countryFolded == tFolded ||
          (countryCodeFolded.isNotEmpty() && countryCodeFolded == tFolded) -> 2_300
        countryFolded.isNotEmpty() && (countryNorm.contains(tNorm) || countryFolded.contains(tFolded)) -> 2_000
        // Tier 7: Tag match
        tFolded in tagFoldedList -> 1_300
        rawTagsFolded.isNotEmpty() && rawTagsFolded.contains(tFolded) -> 1_000
        else -> 0
      }

      if (termScore > 0) {
        val candidate = termScore + originalBonus
        if (candidate > best) best = candidate
      }
    }

    // Fallback for multi-word queries whose tokens span multiple fields (e.g. "kerala malayalam")
    if (best == 0 && queryTokens.size > 1) {
      val combined = buildString {
        append(nameFolded).append(' ')
        append(cityFolded).append(' ')
        append(stateFolded).append(' ')
        append(rawLangFolded).append(' ')
        normalizedLangs.forEach { append(it).append(' ') }
        append(countryFolded).append(' ')
        append(rawTagsFolded)
      }
      val matchedCount = queryTokens.count { token -> combined.contains(token) }
      if (matchedCount > 0) {
        best = if (matchedCount == queryTokens.size) 900 else (400 + matchedCount * 100).coerceAtMost(800)
      }
    }

    return best
  }

  /**
   * Small quality tie-breaker (0..180) that never overrides match tiers.
   */
  private fun qualityTieBreaker(station: Station): Int {
    var bonus = 0
    if (station.playableUrl?.startsWith("https://", ignoreCase = true) == true) {
      bonus += 40
    }
    bonus += (station.bitrate.coerceIn(0, 320) / 8) // 0..40
    val clicks = (station.clickCount ?: 0).coerceAtLeast(0)
    bonus += (ln1p(clicks.toDouble()) * 10.0).toInt().coerceIn(0, 100) // 0..100
    return bonus
  }

  private fun normalizeExact(raw: String): String =
    raw.trim().replace(WHITESPACE_REGEX, " ").lowercase()

  private fun foldDiacritics(raw: String): String {
    if (raw.isEmpty()) return raw
    val decomposed = Normalizer.normalize(raw, Normalizer.Form.NFD)
    return COMBINING_MARKS_REGEX.replace(decomposed, "")
  }
}

fun expandSearchTerms(rawQuery: String, maxTerms: Int = 3): List<String> =
  SearchAliases.expandSearchTerms(rawQuery, maxTerms)

fun fuzzyRankSearchResults(
  query: String,
  stations: List<Station>,
  failedIds: Set<String> = emptySet(),
): List<Station> =
  SearchAliases.fuzzyRankSearchResults(query, stations, failedIds)
