package com.elsewheremusic.app.data

import android.content.Context
import java.io.File
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

const val RECENT_LIMIT = 20

/** Heart on or off. Newest kept first. Keeping is not a stamp: stamps are only earned by listening. */
fun toggleKeptList(kept: List<Station>, station: Station): List<Station> =
  if (kept.any { it.uuid == station.uuid }) kept.filterNot { it.uuid == station.uuid }
  else listOf(station) + kept

/** Most recently boarded first, one entry per station. */
fun pushRecentList(recent: List<Station>, station: Station, limit: Int = RECENT_LIMIT): List<Station> =
  (listOf(station) + recent.filterNot { it.uuid == station.uuid }).take(limit)

/** Kept stations and listening history, on this device only. */
class LibraryStore(context: Context) {
  private val dir = context.applicationContext.filesDir
  private val keptFile = File(dir, "kept_stations.json")
  private val recentFile = File(dir, "recent_stations.json")
  private val json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
  }

  fun loadKept(): List<Station> = read(keptFile)

  fun saveKept(stations: List<Station>) = write(keptFile, stations)

  fun loadRecent(): List<Station> = read(recentFile)

  fun saveRecent(stations: List<Station>) = write(recentFile, stations)

  fun recordBoarding(station: Station, recent: List<Station> = loadRecent()): List<Station> =
    pushRecentList(recent, station).also(::saveRecent)

  /** The last station boarded is the head of the recent list. */
  fun loadLast(): Station? = loadRecent().firstOrNull()

  private fun read(file: File): List<Station> =
    runCatching {
      if (!file.exists()) return emptyList()
      json.decodeFromString(ListSerializer(Station.serializer()), file.readText(Charsets.UTF_8))
    }.getOrDefault(emptyList())

  private fun write(file: File, stations: List<Station>) {
    runCatching {
      file.writeText(json.encodeToString(ListSerializer(Station.serializer()), stations), Charsets.UTF_8)
    }
  }
}
