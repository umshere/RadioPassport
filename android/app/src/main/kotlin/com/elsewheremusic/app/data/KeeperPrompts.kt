package com.elsewheremusic.app.data

/**
 * The questions the Keeper suggests. Only ones whose answer is not already on
 * screen and that we know we can answer: never the song, the station or the hour.
 * [artist] is set only once Wikipedia has confirmed who the song's artist is;
 * [cityKnown] is true only once a fact for [city] has been fetched;
 * [about] is what was last talked about on this station.
 */
fun keeperPrompts(
  city: String,
  artist: String?,
  about: KeeperAskAbout?,
  cityKnown: Boolean = false,
): List<String> =
  listOfNotNull(
    about?.let { "Tell me more" },
    artist?.let { "Tell me about $it" },
    city.trim().takeIf { cityKnown && it.isNotEmpty() && !it.equals(about?.topic, ignoreCase = true) }?.let { "Tell me about $it" },
  ).distinct()

/** "knowledge_artist" -> "artist"; anything else is not a topic kind. */
fun keeperTopicKind(intent: String?): String =
  intent?.removePrefix("knowledge_")?.takeIf { it != intent } ?: "other"
