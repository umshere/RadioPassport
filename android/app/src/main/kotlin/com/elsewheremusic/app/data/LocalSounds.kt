package com.elsewheremusic.app.data

import kotlinx.serialization.Serializable
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

private val SOUND_ID = Regex("[a-z0-9]+(?:-[a-z0-9]+)*")

internal fun isLocalSoundId(value: String): Boolean =
  value.length <= 80 && SOUND_ID.matches(value)

@Serializable
data class LocalSoundTile(
  val id: String,
  val label: String,
  val country: String = "",
)

internal fun List<LocalSoundTile>.validLocalSounds(): List<LocalSoundTile> =
  filter { isLocalSoundId(it.id) && it.label.isNotBlank() }.distinctBy(LocalSoundTile::id)

@Serializable
internal data class LocalSoundTradition(
  val id: String,
  val label: String,
  val aliases: List<String> = emptyList(),
)

@Serializable
internal data class LocalSoundResponse(
  val tradition: LocalSoundTradition,
  val stations: List<Station> = emptyList(),
  val others: List<LocalSoundTile> = emptyList(),
) {
  fun exactStations(): List<Station> {
    val tags = (tradition.aliases + tradition.label).map { it.trim().lowercase() }.toSet()
    return stations.asSequence()
      .filter { station ->
        station.uuid.isNotBlank() && station.name.isNotBlank() &&
          (station.tagList + station.tags.orEmpty().split(',')).any { it.trim().lowercase() in tags }
      }
      .mapNotNull { station ->
        val streamUrl = station.playableUrl?.toHttpUrlOrNull()?.takeIf {
          it.encodedUsername.isEmpty() && it.encodedPassword.isEmpty()
        } ?: return@mapNotNull null
        station.copy(streamUrl = streamUrl.toString())
      }
      .distinctBy(Station::uuid)
      .toList()
  }
}
