package com.elsewheremusic.app

import com.elsewheremusic.app.audio.RadioPlayerController
import com.elsewheremusic.app.audio.buildCastStreamPlan
import com.elsewheremusic.app.data.ARTIST_CHIPS
import com.elsewheremusic.app.data.CatalogResponse
import com.elsewheremusic.app.data.GENRE_SLUGS
import com.elsewheremusic.app.data.HourBucket
import com.elsewheremusic.app.data.KeeperAskResponse
import com.elsewheremusic.app.data.KeeperFactResponse
import com.elsewheremusic.app.data.NowPlayingResponse
import com.elsewheremusic.app.data.RadioBrowserRawStation
import com.elsewheremusic.app.data.SkyPoint
import com.elsewheremusic.app.data.StampedStationRecord
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.data.extractArtistId
import com.elsewheremusic.app.data.extractGenreSlug
import com.elsewheremusic.app.data.extractTicketUuid
import com.elsewheremusic.app.data.genreSleeveKind
import com.elsewheremusic.app.data.languageChipsFromStations
import com.elsewheremusic.app.data.mergeStationsDeduped
import com.elsewheremusic.app.data.normalizeLanguages
import com.elsewheremusic.app.data.skyX
import com.elsewheremusic.app.data.skyY
import com.elsewheremusic.app.data.soundIconPath
import com.elsewheremusic.app.data.spreadLights
import com.elsewheremusic.app.data.stationSpeaksLanguage
import com.elsewheremusic.app.data.tagGenreSlug
import com.elsewheremusic.app.ui.HallUiState
import java.time.Instant
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ElsewhereModelsTest {
  private val json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
  }

  @Test
  fun stationWithoutCoordinatesGetsNoClockOrHour() {
    val station = Station(
      uuid = "s1",
      name = "No Coords FM",
      url = "https://example.com/stream",
      country = "Japan",
      latitude = null,
      longitude = null,
    )
    assertNull(station.localHourAndClock(Instant.parse("2026-12-05T12:00:00Z")))
  }

  @Test
  fun stationWithCoordinatesComputesSolarHourBucket() {
    val tokyo = Station(
      uuid = "s2",
      name = "Tokyo Night",
      url = "https://example.com/tokyo",
      country = "Japan",
      latitude = 35.68,
      longitude = 139.77,
    )
    // 12:00 UTC + ~9h = 21:19 -> NIGHT
    val result = tokyo.localHourAndClock(Instant.parse("2026-12-05T12:00:00Z"))
    assertEquals(HourBucket.NIGHT, result?.first)
  }

  @Test
  fun decodesRadioCatalogAndNowPlayingJson() {
    val catalogJson = """
      {
        "stations": [
          {
            "uuid": "abc-123",
            "name": "FIP",
            "url": "https://icecast.radiofrance.fr/fip-midfi.mp3",
            "streamUrl": "https://icecast.radiofrance.fr/fip-midfi.mp3",
            "country": "France",
            "city": "Paris",
            "latitude": 48.85,
            "longitude": 2.35,
            "bitrate": 128,
            "codec": "MP3"
          }
        ],
        "countries": [
          {"name": "France", "iso_3166_1": "FR", "stationcount": 420}
        ]
      }
    """.trimIndent()

    val catalog = json.decodeFromString(CatalogResponse.serializer(), catalogJson)
    assertEquals(1, catalog.stations.size)
    assertEquals("Paris, France", catalog.stations.first().placeLabel)
    assertEquals("FR", catalog.countries.first().isoCode)

    val nowPlayingJson = """
      {
        "status": "ok",
        "track": {
          "raw": "Miles Davis - Blue in Green",
          "artist": "Miles Davis",
          "title": "Blue in Green"
        }
      }
    """.trimIndent()
    val np = json.decodeFromString(NowPlayingResponse.serializer(), nowPlayingJson)
    assertEquals("Miles Davis — Blue in Green", np.track?.displayText)
  }

  @Test
  fun extractsTicketUuidAndBuildsShareText() {
    assertEquals(
      "9605d563-88de-403e-970f-1a904f878abc",
      extractTicketUuid("https://elsewheremusic.com/t/9605d563-88de-403e-970f-1a904f878abc?from=app"),
    )
    assertEquals(
      "abc-1234",
      extractTicketUuid("https://elsewheremusic.com/t/abc-1234/"),
    )
    assertNull(extractTicketUuid("https://elsewheremusic.com/listen"))

    val station = Station(
      uuid = "9605d563-88de-403e-970f-1a904f878abc",
      name = "FIP",
      country = "France",
      city = "Paris",
    )
    val share = station.ticketShareText()
    assertTrue(share.contains("Paris"))
    assertTrue(share.contains("https://elsewheremusic.com/t/9605d563-88de-403e-970f-1a904f878abc"))
  }

  @Test
  fun decodesKeeperFactAndAskJson() {
    val factJson = """
      {
        "fact": "New York, often called New York City (NYC), is the most populous city in the United States.",
        "topic": "New York",
        "kind": "place",
        "source": "snippet+model"
      }
    """.trimIndent()
    val fact = json.decodeFromString(KeeperFactResponse.serializer(), factJson)
    assertEquals("New York", fact.topic)
    assertTrue(fact.fact!!.contains("NYC"))

    val askJson = """
      {
        "answer": "Classic Vinyl HD comes out of New York.",
        "state": "speaking",
        "intent": "city",
        "basis": "knowledge",
        "source": "jev+facts"
      }
    """.trimIndent()
    val ask = json.decodeFromString(KeeperAskResponse.serializer(), askJson)
    assertEquals("knowledge", ask.basis)
    assertEquals("Classic Vinyl HD comes out of New York.", ask.answer)
  }

  @Test
  fun computesSleepVolumeFadeShareCorrectly() {
    assertEquals(1f, RadioPlayerController.computeSleepVolumeShare(60_000L), 0.001f)
    assertEquals(1f, RadioPlayerController.computeSleepVolumeShare(30_000L), 0.001f)
    assertEquals(0.5f, RadioPlayerController.computeSleepVolumeShare(15_000L), 0.001f)
    assertEquals(0f, RadioPlayerController.computeSleepVolumeShare(0L), 0.001f)
    assertEquals(0f, RadioPlayerController.computeSleepVolumeShare(-5_000L), 0.001f)
  }

  @Test
  fun serializesStampedStationRecordAndComputesReconnectBackoff() {
    val record = StampedStationRecord(
      station = Station(
        uuid = "st-1",
        name = "FIP",
        country = "France",
        countryCode = "FR",
        city = "Paris",
      ),
      stampedAt = "2026-12-05",
      postcardFact = "Paris spans the Seine.",
    )
    val encoded = json.encodeToString(StampedStationRecord.serializer(), record)
    val decoded = json.decodeFromString(StampedStationRecord.serializer(), encoded)
    assertEquals("st-1", decoded.station.uuid)
    assertEquals("2026-12-05", decoded.stampedAt)
    assertEquals("Paris spans the Seine.", decoded.postcardFact)

    assertEquals(2_000L, RadioPlayerController.reconnectDelayMs(1))
    assertEquals(5_000L, RadioPlayerController.reconnectDelayMs(2))
    assertEquals(8_000L, RadioPlayerController.reconnectDelayMs(3))
  }

  @Test
  fun artistCatalogContainsValidHttpsStreamsAndHelpersWork() {
    assertTrue(ARTIST_CHIPS.size >= 45)
    assertTrue(
      ARTIST_CHIPS.all { seed ->
        seed.id.isNotBlank() &&
          seed.label.isNotBlank() &&
          seed.group.isNotBlank() &&
          seed.station.playableUrl?.startsWith("https://") == true
      },
    )

    assertEquals(50.0f, skyX("12:00") ?: -1f, 0.1f)
    assertNull(skyX("25:00"))
    val y = skyY("abc-123")
    assertTrue(y in 6f..94f)

    val spread = spreadLights(listOf(SkyPoint(50f, 50f), SkyPoint(50f, 50f)))
    assertEquals(2, spread.size)
    assertTrue(spread[0] != spread[1])

    assertEquals("jazz", tagGenreSlug("British blues"))
    assertEquals("rock", tagGenreSlug("Blues rock"))
    assertEquals("film", tagGenreSlug("Bollywood"))
    assertEquals("beatles", extractArtistId("https://elsewheremusic.com/artist/beatles?from=home"))
    assertEquals("hiphop-rnb", extractGenreSlug("https://elsewheremusic.com/genre/hiphop-rnb/"))
  }

  @Test
  fun buildsCastStreamPlanWithSafetyChecksAndMimeInference() {
    val httpStation = Station(
      uuid = "c1",
      name = "Radio Cairo",
      url = "http://stream.radiocairo.example/live.aac",
      country = "Egypt",
      city = "Cairo",
      codec = "AAC",
      favicon = "",
    )
    val plan = buildCastStreamPlan(httpStation)
    assertTrue(plan.ok)
    assertEquals("https://stream.radiocairo.example/live.aac", plan.url)
    assertEquals("audio/aac", plan.contentType)
    assertEquals("https://elsewheremusic.com/icons/artwork-512.png", plan.artworkUrl)

    val bareIp = Station(
      uuid = "c2",
      name = "Bare IP",
      url = "http://192.168.1.10:8000/stream",
    )
    assertEquals(false, buildCastStreamPlan(bareIp).ok)

    val playlistFile = Station(
      uuid = "c3",
      name = "PLS File",
      url = "https://example.com/listen.pls",
    )
    assertEquals(false, buildCastStreamPlan(playlistFile).ok)

    val hlsStation = Station(
      uuid = "c4",
      name = "HLS FM",
      url = "https://example.com/live.m3u8",
      hls = true,
      favicon = "https://example.com/icon.png",
    )
    val hlsPlan = buildCastStreamPlan(hlsStation)
    assertTrue(hlsPlan.ok)
    assertEquals("application/x-mpegURL", hlsPlan.contentType)
    assertEquals("https://example.com/icon.png", hlsPlan.artworkUrl)
  }

  @Test
  fun allSixteenGenresHaveUniqueSleevesAndIcons() {
    assertEquals(16, GENRE_SLUGS.size)
    val sleeveKinds = GENRE_SLUGS.map { genreSleeveKind(it) }.toSet()
    val iconPaths = GENRE_SLUGS.mapNotNull { soundIconPath(it) }.toSet()
    assertEquals(16, sleeveKinds.size)
    assertEquals(16, iconPaths.size)
  }

  @Test
  fun radioBrowserRawConversionAndLanguageHelpersWork() {
    val malRaw = RadioBrowserRawStation(
      stationuuid = "ml-1",
      name = "AR RADIO",
      url = "https://free.rcast.net/200660",
      urlResolved = "https://free.rcast.net/200660",
      country = "India",
      countrycode = "IN",
      state = "Kerala",
      geoLat = 0.0,
      geoLong = 0.0,
      language = "hindi,malayalam,tamil",
      tags = "hits,pop",
      bitrate = 32,
      codec = "MP3",
      lastcheckok = 1,
      sslError = 0,
    )
    val malStation = malRaw.toStation()
    assertNotNull(malStation)
    assertNull(malStation!!.latitude)
    assertEquals(false, malStation.hasCoordinates)
    assertEquals(listOf("Hindi", "Malayalam", "Tamil"), normalizeLanguages(malStation.language))
    assertTrue(stationSpeaksLanguage(malStation, "Malayalam"))

    val brokenRaw = malRaw.copy(stationuuid = "bad-1", lastcheckok = 0)
    assertNull(brokenRaw.toStation())

    val malOnly = Station(
      uuid = "ml-2",
      name = "Radio Digital Malayali",
      url = "https://radio.digitalmalayali.in/listen/stream/radio.mp3",
      country = "India",
      language = "ml",
    )
    val merged = mergeStationsDeduped(listOf(malStation, malOnly), listOf(malStation))
    assertEquals(2, merged.size)

    val chips = languageChipsFromStations(merged)
    assertEquals("Malayalam" to 2, chips.first())

    val state = HallUiState(
      isLoading = false,
      catalogStations = listOf(malStation),
      selectedCountry = "India",
      countryStations = merged,
      selectedLanguage = "Malayalam",
      searchResults = listOf(malOnly),
    )
    assertEquals(1, state.visibleStations.size)
    assertEquals(2, state.countryVisibleStations.size)
  }
}
