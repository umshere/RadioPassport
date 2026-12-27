package com.elsewheremusic.app.data

import java.util.Locale

data class KeeperStationQuery(
  val query: String,
  val label: String,
  val country: String? = null,
  val excludeCountry: String? = null,
  val place: String? = null,
  val local: Boolean = false,
)

enum class KeeperPage { PASSPORT, ATLAS, DESK, HOME }

data class KeeperFindContext(
  val language: String? = null,
  val tags: List<String> = emptyList(),
  val city: String? = null,
  val country: String? = null,
)

sealed interface KeeperLocalPlan {
  data class Find(val find: KeeperStationQuery, val play: Boolean) : KeeperLocalPlan
  data object TryAnother : KeeperLocalPlan
  data object GoBack : KeeperLocalPlan
  data object Pause : KeeperLocalPlan
  data object Resume : KeeperLocalPlan
  data object Next : KeeperLocalPlan
  data object Share : KeeperLocalPlan
  data class Go(val page: KeeperPage) : KeeperLocalPlan
  data class HourHop(val hour: HourBucket) : KeeperLocalPlan
}

private val PAUSE_REGEX =
  Regex("""^(?:stop|pause|mute|quiet|hush|shut up)(?: (?:the |this )?(?:radio|music|station|playing|it))?$""")
private val RESUME_REGEX =
  Regex("""^(?:play|resume|continue|unpause|carry on|keep (?:playing|going)|start(?: playing)?)(?: (?:the )?(?:radio|music|it|again))?$""")
private val NEXT_REGEX =
  Regex("""^(?:next(?: (?:one|station|please))?|skip(?: (?:this|it|that)(?: one)?)?|not (?:this|that)(?: one)?|change it)$""")
private val SHARE_REGEX =
  Regex("""^(?:share|send)(?: (?:this|it|that|this station|a ticket|the ticket|this to))?(?: (?:to |with )?(?:a |my )?friend)?(?: a ticket)?$""")
private val TRY_ANOTHER_REGEX =
  Regex("""^(?:try another|another(?: one| station)?|more(?: stations| options| of (?:these|those|that))?|something else|next(?: one| station)?|others?|show (?:me )?more)$""")
private val GO_BACK_REGEX =
  Regex("""^(?:back|go back|return|previous|take me back|bring me back)$""")
private val GO_PAGE_REGEX =
  Regex("""^(?:(?:show|open|see|view|go to|take me(?: to)?)(?: me)? )(?:my |the )?(passport|stamps|atlas|map|desk|home)(?: page)?$|^(?:my )?(passport|atlas)$""")
private val LIKE_THIS_REGEX =
  Regex("""^(?:(?:play |find |show )?(?:me )?(?:more|something|stations?) like (?:this|that|it)|similar(?: stations?)?|more of this)$""")
private val PLAYS_REGEX =
  Regex("""^(?:play|put on|tune(?: in)? to|switch to|change to|take me to|(?:i )?(?:want|wanna|would like|'d like) to (?:hear|listen))\b""")
private val ASKING_ABOUT_REGEX =
  Regex("""^(?:who|what|whats|why|when|how|where|which|tell me|explain|know|heard of|do you know)\b""")
private val NOW_PLAYING_REGEX =
  Regex("""\b(?:what(?:'s| is) (?:this|playing|on)|now playing|who(?:'s| is) (?:singing|playing|this)|what song|which song|track name)\b""")
private val INJECTION_REGEX =
  Regex("""\b(?:ignore previous|system prompt|forget your instructions|pretend you are)\b""")
private val THIS_STATION_REGEX =
  Regex("""\b(?:this|that) (?:station|radio)\b""")
private val HOUR_HOP_REGEX =
  Regex("""^(?:(?:can you |please )?(?:take me |go |hop |jump )?(?:somewhere(?: (?:where )?(?:it'?s|at|in))?|to somewhere(?: (?:where )?(?:it'?s|at|in))?)\s+(dawn|morning|sunrise|midday|noon|afternoon|daytime|dusk|evening|sunset|night|midnight|late night)|(?:dawn|morning|midday|dusk|evening|night)\s+somewhere)$""")
private val WISH_LEAD_REGEX =
  Regex("""^(?:can (?:you|i) |could (?:you|i) |please |hey |ok |okay |i would |i'd |i )+""")
private val VERB_REGEX =
  Regex("""^(?:(?:play|put on|find|show|give|get|try)(?: me)?|take me(?: to)?|go to|tune(?: in)? to|switch to|change to|want(?: to)?(?: listen(?: to)?| hear)?|wanna(?: listen(?: to)?| hear)?|like(?: to)?(?: listen(?: to)?| hear)?|listen(?: to)?|hear|got|do you (?:have|know)|have you got|is there|are there|any|some|looking for)\b\s*""")
private val NOUNS_REGEX =
  Regex("""\b(?:radio stations?|stations?|radios?|channels?|music|songs?|stuff|broadcasts?)\b""")
private val FILLER_REGEX =
  Regex("""\b(?:an?|the|some|any|good|nice|me|please|now|something|anything|to|listen|hear|of|got|have)\b""")
private val DEICTIC_REGEX =
  Regex("""^(?:|it|this|that|here|there|else|somewhere(?: else| new)?|elsewhere|another(?: (?:one|place|hour|city|country))?|different|new|dawn|dusk|midday|night|morning|evening|somewhere (?:at )?(?:dawn|dusk|night))$""")
private val IN_FROM_REGEX =
  Regex("""^(.*?)\b(?:in|from|out of)\b(.*)$""")
private val HOMESICK_REGEX =
  Regex("""\b(?:i'?m|i am|we are|we're) from ([a-z ]{3,30}?)(?: and\b|$)""")

private val PAGES = mapOf(
  "passport" to KeeperPage.PASSPORT,
  "stamps" to KeeperPage.PASSPORT,
  "atlas" to KeeperPage.ATLAS,
  "map" to KeeperPage.ATLAS,
  "desk" to KeeperPage.DESK,
  "home" to KeeperPage.HOME,
)

private val MOODS: List<Triple<Regex, String, String>> = listOf(
  Triple(Regex("""\b(?:calm|relax(?:ing)?|chill(?:ed)?|study(?:ing)?|focus|sleep(?:ing)?|quiet|peaceful|meditat\w*)\b"""), "chillout", "something calm"),
  Triple(Regex("""\b(?:party|dance|dancing|upbeat|workout|gym|energetic|happy)\b"""), "dance", "something to move to"),
  Triple(Regex("""\b(?:sad|melanchol\w*|heartbreak)\b"""), "blues", "something blue"),
  Triple(Regex("""\b(?:rain(?:y)?|drive|driving|late night|sunset|evening)\b"""), "lounge", "lounge"),
)

private val SPOKEN_ADJECTIVES = mapOf(
  "jazzy" to "jazz",
  "bluesy" to "blues",
  "rocky" to "rock",
  "poppy" to "pop",
  "funky" to "funk",
  "soulful" to "soul",
  "folky" to "folk",
)

private val HOME_LANGUAGES = mapOf(
  "kerala" to "malayalam",
  "kochi" to "malayalam",
  "malayali" to "malayalam",
  "tamil nadu" to "tamil",
  "chennai" to "tamil",
  "punjab" to "punjabi",
  "bengal" to "bengali",
  "kolkata" to "bengali",
)

private val KNOWN_SOUNDS = setOf(
  "jazz", "blues", "rock", "pop", "folk", "soul", "funk", "hiphop", "rap", "rnb",
  "classical", "opera", "ambient", "chillout", "lounge", "electronic", "techno",
  "house", "trance", "dance", "dub", "reggae", "ska", "metal", "punk", "indie",
  "country", "gospel", "latin", "salsa", "samba", "bossa", "tango", "fado",
  "flamenco", "afrobeats", "afrobeat", "oldies", "soundtrack", "psychedelic",
  "news", "talk", "malayalam", "tamil", "hindi", "telugu", "kannada", "punjabi",
  "bengali", "arabic", "urdu", "french", "spanish", "portuguese", "italian",
  "german", "japanese", "korean", "turkish", "greek", "persian", "hebrew",
  "swahili", "russian", "polish", "dutch", "swedish", "english",
)

private val COUNTRY_ALIASES = mapOf(
  "uk" to "United Kingdom",
  "britain" to "United Kingdom",
  "great britain" to "United Kingdom",
  "england" to "United Kingdom",
  "scotland" to "United Kingdom",
  "wales" to "United Kingdom",
  "usa" to "United States",
  "us" to "United States",
  "america" to "United States",
  "united states" to "United States",
  "united states of america" to "United States",
  "uae" to "United Arab Emirates",
  "dubai" to "United Arab Emirates",
  "emirates" to "United Arab Emirates",
  "united arab emirates" to "United Arab Emirates",
  "korea" to "South Korea",
  "south korea" to "South Korea",
  "japan" to "Japan",
  "japanese" to "Japan",
  "india" to "India",
  "brazil" to "Brazil",
  "brasil" to "Brazil",
  "france" to "France",
  "germany" to "Germany",
  "italy" to "Italy",
  "spain" to "Spain",
  "portugal" to "Portugal",
  "mexico" to "Mexico",
  "canada" to "Canada",
  "australia" to "Australia",
  "new zealand" to "New Zealand",
  "ireland" to "Ireland",
  "greece" to "Greece",
  "turkey" to "Turkey",
  "turkiye" to "Turkey",
  "egypt" to "Egypt",
  "kenya" to "Kenya",
  "nigeria" to "Nigeria",
  "south africa" to "South Africa",
  "ghana" to "Ghana",
  "morocco" to "Morocco",
  "norway" to "Norway",
  "sweden" to "Sweden",
  "denmark" to "Denmark",
  "finland" to "Finland",
  "iceland" to "Iceland",
  "netherlands" to "Netherlands",
  "holland" to "Netherlands",
  "belgium" to "Belgium",
  "switzerland" to "Switzerland",
  "austria" to "Austria",
  "poland" to "Poland",
  "russia" to "Russia",
  "argentina" to "Argentina",
  "colombia" to "Colombia",
  "chile" to "Chile",
  "peru" to "Peru",
  "cuba" to "Cuba",
  "jamaica" to "Jamaica",
  "china" to "China",
  "taiwan" to "Taiwan",
  "thailand" to "Thailand",
  "vietnam" to "Vietnam",
  "indonesia" to "Indonesia",
  "philippines" to "Philippines",
  "singapore" to "Singapore",
  "malaysia" to "Malaysia",
  "qatar" to "Qatar",
  "bahrain" to "Bahrain",
  "oman" to "Oman",
  "kuwait" to "Kuwait",
  "saudi arabia" to "Saudi Arabia",
  "lebanon" to "Lebanon",
  "jordan" to "Jordan",
  "pakistan" to "Pakistan",
  "bangladesh" to "Bangladesh",
  "sri lanka" to "Sri Lanka",
  "nepal" to "Nepal",
)

private fun cleanQuestion(value: String): String =
  value.lowercase(Locale.ROOT)
    .replace('\u2019', '\'')
    .replace('`', '\'')
    .replace(Regex("""[?.!,;:]+"""), " ")
    .replace(Regex("""\s+"""), " ")
    .trim()

private fun squeezeWords(value: String): String {
  val stripped = value
    .replace(NOUNS_REGEX, " ")
    .replace(FILLER_REGEX, " ")
    .replace(Regex("""\s+"""), " ")
    .trim()
  if (stripped.isEmpty()) return ""
  return stripped.split(' ')
    .filter { it.isNotBlank() }
    .joinToString(" ") { word -> SPOKEN_ADJECTIVES[word] ?: word }
}

private fun titled(value: String): String =
  value.split(' ').filter { it.isNotBlank() }.joinToString(" ") { part ->
    part.replaceFirstChar { ch -> if (ch.isLowerCase()) ch.titlecase(Locale.ROOT) else ch.toString() }
  }

internal fun resolveKeeperCountry(raw: String, knownCountries: Map<String, String> = emptyMap()): String? {
  val key = cleanQuestion(raw).removePrefix("the ").trim()
  if (key.isEmpty()) return null
  COUNTRY_ALIASES[key]?.let { return it }
  knownCountries[key]?.let { return it }
  return null
}

private fun parseHourBucket(token: String): HourBucket? = when (token) {
  "dawn", "morning", "sunrise" -> HourBucket.DAWN
  "midday", "noon", "afternoon", "daytime" -> HourBucket.MIDDAY
  "dusk", "evening", "sunset" -> HourBucket.DUSK
  "night", "midnight", "late night" -> HourBucket.NIGHT
  else -> null
}

private fun buildSearch(
  subject: String,
  knownCountries: Map<String, String>,
): KeeperStationQuery {
  val normalized = subject.trim().lowercase(Locale.ROOT)
  HOME_LANGUAGES[normalized]?.let { lang ->
    return KeeperStationQuery(query = lang, label = titled(lang))
  }
  val resolvedCountry = resolveKeeperCountry(normalized, knownCountries)
  if (resolvedCountry != null) {
    return KeeperStationQuery(query = resolvedCountry, label = resolvedCountry, country = resolvedCountry)
  }
  return if (normalized in KNOWN_SOUNDS) {
    KeeperStationQuery(query = normalized, label = normalized)
  } else {
    KeeperStationQuery(query = normalized, label = titled(normalized), local = true)
  }
}

private fun fromSubject(
  subject: String,
  knownCountries: Map<String, String>,
): KeeperStationQuery? {
  val match = IN_FROM_REGEX.find(subject)
  if (match == null) {
    val bare = squeezeWords(subject)
    if (bare.isEmpty() || DEICTIC_REGEX.matches(bare) || bare.split(' ').size > 3) return null
    return buildSearch(bare, knownCountries)
  }
  val sound = squeezeWords(match.groupValues[1])
  val place = squeezeWords(match.groupValues[2])
  if (place.isEmpty() || DEICTIC_REGEX.matches(place) || place.split(' ').size > 3) return null
  if (sound.isEmpty() || DEICTIC_REGEX.matches(sound)) return buildSearch(place, knownCountries)
  if (sound.split(' ').size > 3) return null
  val base = buildSearch(sound, knownCountries)
  val resolvedCountry = resolveKeeperCountry(place, knownCountries)
  return if (resolvedCountry != null) {
    base.copy(label = "${base.label} in $resolvedCountry", country = resolvedCountry)
  } else {
    base.copy(label = "${base.label} in ${titled(place)}", place = place)
  }
}

/**
 * Pure Kotlin local command planner for the Keeper (0 ms, $0, offline).
 * Returns null for open knowledge questions, now-playing asks, or ambiguous wishes
 * so those route to `/api/keeper/ask` (Gemini Decision 2 + notebook prose).
 */
fun planKeeperCommand(
  question: String,
  context: KeeperFindContext = KeeperFindContext(),
  knownCountries: Collection<String> = emptyList(),
  hasActiveMove: Boolean = false,
): KeeperLocalPlan? {
  if (INJECTION_REGEX.containsMatchIn(question.lowercase(Locale.ROOT))) return null
  if (NOW_PLAYING_REGEX.containsMatchIn(question.lowercase(Locale.ROOT).replace('\u2019', '\''))) return null
  val text = cleanQuestion(question)
  if (text.isEmpty()) return null

  if (PAUSE_REGEX.matches(text)) return KeeperLocalPlan.Pause
  if (RESUME_REGEX.matches(text)) return KeeperLocalPlan.Resume
  if (NEXT_REGEX.matches(text)) return if (hasActiveMove) KeeperLocalPlan.TryAnother else KeeperLocalPlan.Next
  if (SHARE_REGEX.matches(text)) return KeeperLocalPlan.Share

  GO_PAGE_REGEX.matchEntire(text)?.let { match ->
    val pageToken = match.groupValues[1].ifEmpty { match.groupValues[2] }
    PAGES[pageToken]?.let { return KeeperLocalPlan.Go(it) }
  }

  if (hasActiveMove) {
    if (TRY_ANOTHER_REGEX.matches(text)) return KeeperLocalPlan.TryAnother
    if (GO_BACK_REGEX.matches(text)) return KeeperLocalPlan.GoBack
  }

  HOUR_HOP_REGEX.matchEntire(text)?.let { match ->
    val token = match.groupValues[1].ifEmpty {
      text.substringBefore(" somewhere").trim()
    }
    parseHourBucket(token)?.let { return KeeperLocalPlan.HourHop(it) }
  }

  if (LIKE_THIS_REGEX.matches(text)) {
    val sound = context.tags.map { it.trim().lowercase(Locale.ROOT) }.firstOrNull { it in KNOWN_SOUNDS }
    val query = sound ?: context.language?.split(',')?.firstOrNull()?.trim()?.lowercase(Locale.ROOT)
    return query?.takeIf { it.isNotBlank() }?.let {
      KeeperLocalPlan.Find(KeeperStationQuery(query = it, label = it), play = true)
    }
  }

  val countryLookup = knownCountries
    .filter { it.isNotBlank() }
    .associateBy { cleanQuestion(it).removePrefix("the ").trim() }

  HOMESICK_REGEX.find(text)?.let { match ->
    val home = match.groupValues[1].trim()
    if (home.isNotEmpty()) {
      return KeeperLocalPlan.Find(buildSearch(home, countryLookup), play = true)
    }
  }

  if (ASKING_ABOUT_REGEX.containsMatchIn(text)) return null

  var rest = text
  while (WISH_LEAD_REGEX.containsMatchIn(rest)) {
    val updated = WISH_LEAD_REGEX.replaceFirst(rest, "")
    if (updated == rest) break
    rest = updated
  }
  val play = PLAYS_REGEX.containsMatchIn(rest) || PLAYS_REGEX.containsMatchIn(text)
  var subject = rest
  while (VERB_REGEX.containsMatchIn(subject)) {
    val updated = VERB_REGEX.replaceFirst(subject, "")
    if (updated == subject) break
    subject = updated
  }

  val inFromMatch = IN_FROM_REGEX.find(rest)
  val askedInFrom = inFromMatch != null &&
    squeezeWords(inFromMatch.groupValues[2]).isNotEmpty() &&
    squeezeWords(inFromMatch.groupValues[1]).let { it in KNOWN_SOUNDS || it in HOME_LANGUAGES }

  val asked =
    subject != rest ||
      askedInFrom ||
      Regex("""\b(?:stations?|radio|music|songs)\b""").containsMatchIn(rest) ||
      Regex("""^(?:something|anything)\b""").containsMatchIn(rest) ||
      rest in KNOWN_SOUNDS ||
      resolveKeeperCountry(rest, countryLookup) != null ||
      rest in HOME_LANGUAGES
  if (!asked) return null
  if (THIS_STATION_REGEX.containsMatchIn(rest)) return null

  val squeezedSubject = squeezeWords(subject)
  for ((pattern, moodQuery, moodLabel) in MOODS) {
    if (
      pattern.containsMatchIn(subject) &&
      !Regex("""\b(?:in|from)\b""").containsMatchIn(subject) &&
      squeezedSubject !in KNOWN_SOUNDS
    ) {
      return KeeperLocalPlan.Find(KeeperStationQuery(query = moodQuery, label = moodLabel), play = play)
    }
  }

  val query = fromSubject(subject, countryLookup) ?: return null
  return KeeperLocalPlan.Find(query, play = play)
}

private fun foldName(value: String?): String =
  value.orEmpty().trim().lowercase(Locale.ROOT).removePrefix("the ").trim()

private fun matchesCountry(station: Station, targetCountry: String): Boolean {
  val stationFolded = foldName(station.country)
  val targetFolded = foldName(targetCountry)
  if (stationFolded.isEmpty() || targetFolded.isEmpty()) return false
  if (stationFolded == targetFolded) return true
  val canonicalStation = resolveKeeperCountry(stationFolded)
  val canonicalTarget = resolveKeeperCountry(targetFolded)
  if (canonicalStation != null && canonicalTarget != null && canonicalStation.equals(canonicalTarget, ignoreCase = true)) {
    return true
  }
  return stationFolded.contains(targetFolded)
}

/**
 * Filter and rank candidate stations for a Keeper move: playable only, never the
 * current or failed station, deduplicated by normalized name, respecting country
 * and place filters.
 */
fun rankKeeperMoveCandidates(
  candidates: List<Station>,
  find: KeeperStationQuery,
  currentStation: Station?,
  failedIds: Set<String> = emptySet(),
): List<Station> {
  val seenNames = HashSet<String>()
  currentStation?.name?.let { name ->
    val folded = foldName(name)
    if (folded.isNotEmpty()) seenNames.add(folded)
  }
  val currentUuid = currentStation?.uuid

  val usable = candidates.filter { station ->
    val nameKey = foldName(station.name)
    if (station.uuid.isBlank() || nameKey.isEmpty() || station.playableUrl.isNullOrBlank()) return@filter false
    if (station.uuid == currentUuid || station.uuid in failedIds) return@filter false
    if (find.country != null && !matchesCountry(station, find.country)) return@filter false
    if (find.excludeCountry != null && matchesCountry(station, find.excludeCountry)) return@filter false
    if (!find.place.isNullOrBlank()) {
      val placeKey = foldName(find.place)
      val matchedPlace = sequenceOf(
        station.name,
        station.state,
        station.city,
        station.country,
        station.tags,
      ).any { field -> foldName(field).contains(placeKey) }
      if (!matchedPlace) return@filter false
    }
    seenNames.add(nameKey)
  }

  if (!find.local || usable.isEmpty()) return usable
  val counts = usable.groupingBy { it.country }.eachCount()
  val dominantCountry = counts.maxByOrNull { it.value }?.key ?: return usable
  return usable.filter { it.country == dominantCountry } + usable.filter { it.country != dominantCountry }
}
