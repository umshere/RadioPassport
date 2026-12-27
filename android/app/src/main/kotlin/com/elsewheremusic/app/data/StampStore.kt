package com.elsewheremusic.app.data

import android.content.Context
import android.util.Log
import java.io.File
import java.io.IOException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

class StampStore(context: Context) {
  private val appContext = context.applicationContext
  private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  private val json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
  }

  private val stampsFile = File(appContext.filesDir, "passport_stamps.json")
  private val catalogFile = File(appContext.filesDir, "catalog_cache.json")
  private val genresFile = File(appContext.filesDir, "genres_cache.json")

  fun loadStampedIds(): Set<String> =
    prefs.getStringSet(KEY_STAMPED, emptySet())?.toSet() ?: emptySet()

  fun saveStampedIds(ids: Set<String>) {
    prefs.edit().putStringSet(KEY_STAMPED, ids).apply()
  }

  fun loadStampedRecords(): List<StampedStationRecord> {
    if (!stampsFile.exists()) return emptyList()
    val raw = try {
      stampsFile.readText(Charsets.UTF_8)
    } catch (error: IOException) {
      Log.w(TAG, "Could not read passport stamps", error)
      return emptyList()
    }
    return try {
      json.decodeFromString(ListSerializer(StampedStationRecord.serializer()), raw)
    } catch (_: IllegalArgumentException) {
      Log.w(TAG, "Could not decode passport stamps")
      val backup = File(stampsFile.parentFile, "${stampsFile.name}.corrupt")
      try {
        writeTextAtomically(backup, raw)
      } catch (backupError: IOException) {
        Log.w(TAG, "Could not back up unreadable passport stamps", backupError)
      }
      emptyList()
    }
  }

  fun saveStampedRecords(records: List<StampedStationRecord>) {
    runCatching {
      val payload = json.encodeToString(ListSerializer(StampedStationRecord.serializer()), records)
      writeTextAtomically(stampsFile, payload)
    }.onFailure { Log.w(TAG, "Could not save passport stamps", it) }
  }

  fun loadCachedCatalog(): CatalogResponse? =
    runCatching {
      if (!catalogFile.exists()) return null
      val raw = catalogFile.readText(Charsets.UTF_8)
      if (raw.isBlank()) return null
      json.decodeFromString(CatalogResponse.serializer(), raw)
        .takeIf { it.stations.isNotEmpty() }
    }.getOrNull()

  fun saveCachedCatalog(catalog: CatalogResponse) {
    if (catalog.stations.isEmpty()) return
    runCatching {
      val payload = json.encodeToString(CatalogResponse.serializer(), catalog)
      writeTextAtomically(catalogFile, payload)
    }
  }

  fun loadDarkAtmosphere(defaultDark: Boolean = true): Boolean =
    loadThemePreference(defaultDark).resolve(defaultDark)

  fun saveDarkAtmosphere(dark: Boolean) {
    saveThemePreference(if (dark) ThemePreference.NIGHT else ThemePreference.DAY)
  }

  fun loadThemePreference(legacyDark: Boolean = true): ThemePreference =
    ThemePreference.fromStored(prefs.getString(KEY_THEME_PREFERENCE, null), prefs.getBoolean(KEY_DARK_ATMOSPHERE, legacyDark))

  fun saveThemePreference(preference: ThemePreference) {
    prefs.edit().putString(KEY_THEME_PREFERENCE, preference.storedValue).apply()
  }

  fun loadHasSeenTour(): Boolean =
    prefs.getBoolean(KEY_HAS_SEEN_TOUR, false)

  fun saveHasSeenTour(seen: Boolean) {
    prefs.edit().putBoolean(KEY_HAS_SEEN_TOUR, seen).apply()
  }

  fun loadHasSeenLaunchShader(): Boolean =
    prefs.getBoolean(KEY_HAS_SEEN_LAUNCH_SHADER, false)

  fun saveHasSeenLaunchShader(seen: Boolean) {
    prefs.edit().putBoolean(KEY_HAS_SEEN_LAUNCH_SHADER, seen).apply()
  }

  fun loadKeeperHushed(): Boolean =
    prefs.getBoolean(KEY_KEEPER_HUSHED, false)

  fun saveKeeperHushed(hushed: Boolean) {
    prefs.edit().putBoolean(KEY_KEEPER_HUSHED, hushed).apply()
  }

  fun loadCachedGenres(): List<GenreTile> =
    runCatching {
      if (!genresFile.exists()) return emptyList()
      val raw = genresFile.readText(Charsets.UTF_8)
      if (raw.isBlank()) return emptyList()
      json.decodeFromString(ListSerializer(GenreTile.serializer()), raw)
    }.getOrDefault(emptyList())

  fun saveCachedGenres(genres: List<GenreTile>) {
    if (genres.isEmpty()) return
    runCatching {
      val payload = json.encodeToString(ListSerializer(GenreTile.serializer()), genres)
      writeTextAtomically(genresFile, payload)
    }
  }

  companion object {
    private const val TAG = "StampStore"
    private const val PREFS_NAME = "elsewhere_passport"
    private const val KEY_STAMPED = "stamped_station_ids"
    private const val KEY_DARK_ATMOSPHERE = "dark_atmosphere"
    private const val KEY_THEME_PREFERENCE = "theme_preference"
    private const val KEY_HAS_SEEN_TOUR = "has_seen_tour"
    private const val KEY_HAS_SEEN_LAUNCH_SHADER = "has_seen_launch_shader"
    private const val KEY_KEEPER_HUSHED = "keeper_hushed"
  }
}
