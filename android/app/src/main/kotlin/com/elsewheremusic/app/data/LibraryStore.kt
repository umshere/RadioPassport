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
  private val queueFile = File(dir, "play_queue.json")
  private val json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
  }

  fun loadKept(): List<Station> = read(keptFile)

  fun saveKept(stations: List<Station>) = write(keptFile, stations)

  fun loadRecent(): List<Station> = read(recentFile)

  fun saveRecent(stations: List<Station>) = write(recentFile, stations)

  /** Read from disk each time: a car can replace the queue while the UI is alive. */
  fun loadQueue(): List<Station> = read(queueFile)

  fun saveQueue(stations: List<Station>) = write(queueFile, stations)

  /** Reads from disk each time: the service records stations the UI never saw. */
  fun recordBoarding(station: Station): List<Station> =
    pushRecentList(loadRecent(), station).also(::saveRecent)

  /** The last station boarded is the head of the recent list. */
  fun loadLast(): Station? = loadRecent().firstOrNull()

  private fun read(file: File): List<Station> =
    runCatching {
      if (!file.exists()) return emptyList()
      json.decodeFromString(ListSerializer(Station.serializer()), file.readText(Charsets.UTF_8))
    }.getOrDefault(emptyList())

  private fun write(file: File, stations: List<Station>) {
    runCatching {
      writeTextAtomically(file, json.encodeToString(ListSerializer(Station.serializer()), stations))
    }
  }
}

/** Writes beside the file, then renames over it: a failed save leaves the previous list intact. */
@Synchronized
internal fun writeTextAtomically(file: File, text: String) {
  val temp = File(file.parentFile, "${file.name}.tmp")
  try {
    temp.outputStream().use { out ->
      out.write(text.toByteArray(Charsets.UTF_8))
      out.flush()
      out.fd.sync()
    }
    if (!temp.renameTo(file)) throw java.io.IOException("Could not replace ${file.name}")
  } catch (e: Exception) {
    temp.delete()
    throw e
  }
}
