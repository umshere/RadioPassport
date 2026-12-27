package com.elsewheremusic.app

import com.elsewheremusic.app.audio.RadioPlayerController
import com.elsewheremusic.app.audio.SignalState
import com.elsewheremusic.app.audio.StreamHealthTracker
import com.elsewheremusic.app.audio.buildCastStreamPlan
import com.elsewheremusic.app.audio.castLoadSignal
import com.elsewheremusic.app.audio.formatCastTitle
import com.elsewheremusic.app.audio.pickCastFallbackStation
import com.google.android.gms.cast.MediaStatus
import com.elsewheremusic.app.data.ARTIST_CHIPS
import com.elsewheremusic.app.data.CatalogResponse
import com.elsewheremusic.app.data.CuratedStations
import com.elsewheremusic.app.data.GENRE_SLUGS
import com.elsewheremusic.app.data.HourBucket
import com.elsewheremusic.app.data.KeeperAskResponse
import com.elsewheremusic.app.data.KeeperFactResponse
import com.elsewheremusic.app.data.NowPlayingResponse
import com.elsewheremusic.app.data.RadioBrowserRawStation
import com.elsewheremusic.app.data.SkyPoint
import com.elsewheremusic.app.data.StampedStationRecord
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.data.distanceKm
import com.elsewheremusic.app.data.expandSearchTerms
import com.elsewheremusic.app.data.extractArtistId
import com.elsewheremusic.app.data.extractGenreSlug
import com.elsewheremusic.app.data.extractTicketUuid
import com.elsewheremusic.app.data.formatDistanceLabel
import com.elsewheremusic.app.data.fuzzyRankSearchResults
import com.elsewheremusic.app.data.genreSleeveKind
import com.elsewheremusic.app.data.languageChipsFromStations
import com.elsewheremusic.app.data.mergeStationsDeduped
import com.elsewheremusic.app.data.nearbyStations
import com.elsewheremusic.app.data.normalizeLanguages
import com.elsewheremusic.app.data.normalizeStreamKey
import com.elsewheremusic.app.data.rankAndMergeStations
import com.elsewheremusic.app.data.regionChipsFromStations
import com.elsewheremusic.app.data.skyX
import com.elsewheremusic.app.data.skyY
import com.elsewheremusic.app.data.soundIconPath
import com.elsewheremusic.app.data.spreadLights
import com.elsewheremusic.app.data.stationMatchesRegion
import com.elsewheremusic.app.data.stationSpeaksLanguage
import com.elsewheremusic.app.data.tagGenreSlug
import com.elsewheremusic.app.ui.HallUiState
import com.elsewheremusic.app.ui.art.GENRE_SLEEVE_DRAWABLE_IDS
import com.elsewheremusic.app.ui.art.GENRE_SLEEVE_DRAWABLE_NAMES
import com.elsewheremusic.app.ui.art.genreSleeveSeed
import java.time.Instant
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
  fun indianClockUsesCivilOffsetInsteadOfLongitudeEstimate() {
    val station = Station(countryCode = " in ", latitude = 11.26, longitude = 75.78)
    val now = Instant.parse("2026-12-05T01:42:00Z")

    assertEquals(HourBucket.DAWN to "07:12", station.localHourAndClock(now))
    assertEquals(12, station.solarSky(now)?.localMinute)
  }

  @Test
  fun germanClockFollowsWinterAndSummerTime() {
    val berlin = Station(countryCode = "DE", latitude = 52.52, longitude = 13.405)

    assertEquals("13:00", berlin.localHourAndClock(Instant.parse("2026-01-15T12:00:00Z"))?.second)
    assertEquals("14:00", berlin.localHourAndClock(Instant.parse("2026-07-15T12:00:00Z"))?.second)
  }

  @Test
  fun longitudeSelectsBetweenRealZonesInAustralia() {
    val perth = Station(countryCode = "AU", latitude = -31.95, longitude = 115.86)
    val sydney = Station(countryCode = "AU", latitude = -33.87, longitude = 151.21)
    val now = Instant.parse("2026-01-15T08:00:00Z")

    assertEquals("16:00", perth.localHourAndClock(now)?.second)
    assertEquals("19:00", sydney.localHourAndClock(now)?.second)
  }

  @Test
  fun unknownCountryFallsBackToLongitudeEstimate() {
    val station = Station(countryCode = "ZZ", latitude = 12.0, longitude = 80.0)

    assertEquals("05:20", station.localHourAndClock(Instant.EPOCH)?.second)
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
      "ew-curated-fip-paris",
      extractTicketUuid("https://www.elsewheremusic.com/t/ew-curated-fip-paris/"),
    )
    assertNull(extractTicketUuid("https://elsewheremusic.com/t/abc-1234/"))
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
  fun onlyParsesLinksFromTheSiteWithAnExactPathAndValidId() {
    assertNull(extractArtistId("https://example.com/artist/beatles"))
    assertNull(extractArtistId("https://elsewheremusic.com:444/artist/beatles"))
    assertNull(extractArtistId("https://elsewheremusic.com@elsewheremusic.com/artist/beatles"))
    assertNull(extractArtistId("https://elsewheremusic.com/x/artist/beatles"))
    assertNull(extractArtistId("https://elsewheremusic.com/artist/beatles/other"))
    assertNull(extractArtistId("https://elsewheremusic.com/artist/%2e%2e"))
    assertNull(extractGenreSlug("https://elsewheremusic.com/genre/.."))
    assertNull(extractGenreSlug("https://elsewheremusic.com/?next=/genre/jazz"))
    assertNull(extractGenreSlug("file:///genre/rock"))
  }

  @Test
  fun usesOnlyNetworkUrlsForInboundStations() {
    val station = Station(
      url = "http://radio.example:8000/live",
      streamUrl = "file:///private/radio",
      favicon = "content://not-a-station-logo",
    ).withNetworkUrls()
    assertEquals("http://radio.example:8000/live", station.playableUrl)
    assertEquals("", station.favicon)

    val rawStation = RadioBrowserRawStation(
      stationuuid = "rb-id",
      name = "On air",
      url = "http://radio.example:8000/live",
      urlResolved = "https:///missing-host",
      favicon = "//radio.example/favicon.png",
    ).toStation()
    assertEquals("http://radio.example:8000/live", rawStation?.playableUrl)
    assertEquals("https://radio.example/favicon.png", rawStation?.favicon)
    assertNull(Station(url = "http://user@radio.example/live").playableUrl)
    val stationHost = "https://station_name.radio.example/live"
    assertEquals(stationHost, Station(url = stationHost).playableUrl)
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
    assertTrue(plan.upgradedFromHttp)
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
    assertFalse(hlsPlan.upgradedFromHttp)
    assertEquals("application/x-mpegURL", hlsPlan.contentType)
    assertEquals("https://elsewheremusic.com/icons/artwork-512.png", hlsPlan.artworkUrl)

    assertEquals(
      "Retro Ma · Kochi, India",
      formatCastTitle(
        Station(uuid = "c6", name = "retro ma", url = "https://example.com/1", city = "Kochi", country = "India"),
      ),
    )
    assertEquals(
      "Radio Cairo · Cairo, Egypt",
      formatCastTitle(httpStation),
    )

    val flacStation = Station(
      uuid = "c5",
      name = "Lossless FM",
      url = "https://example.com/stream.flac",
      codec = "FLAC",
    )
    val flacPlan = buildCastStreamPlan(flacStation)
    assertTrue(flacPlan.ok)
    assertEquals("audio/flac", flacPlan.contentType)
  }

  @Test
  fun castLoadSignalReportsReceiverErrorsForOrdinaryAndJourneyTunes() {
    assertNull(
      castLoadSignal(0, "https://example.com/new.mp3", 0, "https://example.com/old.mp3",
        MediaStatus.PLAYER_STATE_PLAYING, 0),
    )
    assertNull(
      castLoadSignal(2, "https://example.com/live.mp3", 1, "https://example.com/live.mp3",
        MediaStatus.PLAYER_STATE_PLAYING, 0),
    )
    assertEquals(
      SignalState.ERROR,
      castLoadSignal(
        expected = 0L,
        expectedUrl = "https://example.com/live.mp3",
        received = 0L,
        url = "https://example.com/live.mp3",
        state = MediaStatus.PLAYER_STATE_IDLE,
        idleReason = MediaStatus.IDLE_REASON_ERROR,
      ),
    )
    assertEquals(
      SignalState.ERROR,
      castLoadSignal(
        expected = 4L,
        expectedUrl = "https://example.com/live.mp3",
        received = 4L,
        url = "https://example.com/live.mp3",
        state = MediaStatus.PLAYER_STATE_IDLE,
        idleReason = MediaStatus.IDLE_REASON_ERROR,
      ),
    )
    assertEquals(
      SignalState.PAUSED,
      castLoadSignal(
        expected = 0L,
        expectedUrl = "https://example.com/live.mp3",
        received = 0L,
        url = "https://example.com/live.mp3",
        state = MediaStatus.PLAYER_STATE_IDLE,
        idleReason = MediaStatus.IDLE_REASON_FINISHED,
        finishedIsError = false,
      ),
    )
  }

  @Test
  fun pickCastFallbackStationPrefersSameLanguageDirectHttpsAndSkipsUncastable() {
    val failed = Station(
      uuid = "ml-failed",
      name = "Failed Malayalam",
      url = "https://example.com/failed.m3u8",
      country = "India",
      language = "Malayalam",
      hls = true,
    )
    val bareIp = Station(
      uuid = "ml-ip",
      name = "Bare IP",
      url = "http://203.0.113.10:8000/stream",
      country = "India",
      language = "Malayalam",
    )
    val pls = Station(
      uuid = "ml-pls",
      name = "PLS",
      url = "https://example.com/listen.pls",
      country = "India",
      language = "Malayalam",
    )
    val httpOnly = Station(
      uuid = "ml-http",
      name = "HTTP Only",
      url = "http://example.com/radio.mp3",
      country = "India",
      language = "Malayalam",
    )
    val alreadyFailed = Station(
      uuid = "ml-down",
      name = "Already Down",
      url = "https://example.com/down.mp3",
      country = "India",
      language = "Malayalam",
    )
    val englishDirect = Station(
      uuid = "en-direct",
      name = "English Direct",
      url = "https://example.com/en.mp3",
      country = "United States",
      language = "English",
    )
    val malayalamHls = Station(
      uuid = "ml-hls",
      name = "Malayalam HLS",
      url = "https://example.com/ml.m3u8",
      country = "India",
      language = "Malayalam",
      hls = true,
    )
    val malayalamDirect = Station(
      uuid = "ml-direct",
      name = "Malayalam Direct",
      url = "https://example.com/ml.mp3",
      country = "India",
      language = "Malayalam",
      codec = "MP3",
    )

    val picked = pickCastFallbackStation(
      failed = failed,
      candidates = listOf(bareIp, pls, httpOnly, alreadyFailed, englishDirect, malayalamHls, malayalamDirect),
      failedIds = setOf(alreadyFailed.uuid),
    )
    assertEquals(malayalamDirect, picked)

    val pickedHls = pickCastFallbackStation(
      failed = failed,
      candidates = listOf(bareIp, pls, httpOnly, alreadyFailed, englishDirect, malayalamHls),
      failedIds = setOf(alreadyFailed.uuid),
    )
    assertEquals(malayalamHls, pickedHls)

    val pickedNone = pickCastFallbackStation(
      failed = failed,
      candidates = listOf(failed, bareIp, pls, httpOnly, alreadyFailed),
      failedIds = setOf(alreadyFailed.uuid),
    )
    assertNull(pickedNone)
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
  fun everyGenreHasAStableDrawableNameAndSeed() {
    assertEquals(GENRE_SLUGS.toSet(), GENRE_SLEEVE_DRAWABLE_NAMES.keys)
    assertEquals(GENRE_SLUGS.toSet(), GENRE_SLEEVE_DRAWABLE_IDS.keys)
    assertEquals(16, GENRE_SLEEVE_DRAWABLE_NAMES.values.toSet().size)
    assertEquals(16, GENRE_SLEEVE_DRAWABLE_IDS.values.toSet().size)
    GENRE_SLUGS.forEach { slug ->
      assertEquals("genre_${slug.replace('-', '_')}", GENRE_SLEEVE_DRAWABLE_NAMES[slug])
      assertEquals(slug.withIndex().sumOf { (index, char) -> (index + 1L) * char.code }, genreSleeveSeed(slug))
    }
    assertEquals(5490L, genreSleeveSeed("hiphop-rnb"))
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
    assertTrue(state.countryVisibleStations.size >= 2)
    assertTrue(state.countryVisibleStations.all { stationSpeaksLanguage(it, "Malayalam") })
    assertTrue(state.countryVisibleStations.any { it.uuid == "ml-1" })
  }

  @Test
  fun curatedStationsHaveValidHttpsAndCityOnlyCoordinates() {
    assertTrue(CuratedStations.all.size >= 30)
    assertTrue(
      CuratedStations.all.all { station ->
        station.playableUrl?.startsWith("https://") == true &&
          station.url.startsWith("https://") &&
          (!station.hasCoordinates || !station.city.isNullOrBlank()) &&
          (station.city != null || !station.hasCoordinates)
      },
    )

    val india = CuratedStations.forCountry("India")
    assertTrue(india.isNotEmpty())
    assertTrue(
      india.any { station ->
        station.state.equals("Kerala", ignoreCase = true) &&
          stationSpeaksLanguage(station, "Malayalam")
      },
    )

    val indiaMalayalam = CuratedStations.forCountryAndLanguage("India", "Malayalam")
    assertTrue(indiaMalayalam.size >= 18)

    val tvmMatches = CuratedStations.matchingQuery(listOf("trivandrum", "thiruvananthapuram"))
    assertTrue(tvmMatches.isNotEmpty())
    assertTrue(tvmMatches.any { it.city.equals("Thiruvananthapuram", ignoreCase = true) })

    assertTrue(CuratedStations.matchingQuery(listOf("kozhikode")).isNotEmpty())
    assertTrue(CuratedStations.matchingQuery(listOf("thrissur")).isNotEmpty())
    assertTrue(CuratedStations.matchingQuery(listOf("thiruvalla")).isNotEmpty())
    assertTrue(CuratedStations.matchingQuery(listOf("manjeri")).isNotEmpty())
  }

  @Test
  fun stationRankingDeduplicatesUrlsAndDemotesFailedStreams() {
    assertEquals(
      "stream.example.com/live/radio.mp3",
      normalizeStreamKey("https://Stream.Example.COM:443/live/radio.mp3/?nocache=123&icy=1&utm_source=app"),
    )
    assertEquals(
      normalizeStreamKey("https://stream.example.com:443/live/radio.mp3?cb=999"),
      normalizeStreamKey("http://stream.example.com:80/live/radio.mp3/"),
    )

    val lowBitrateHttp = Station(
      uuid = "dup-low",
      name = "Kochi Waves",
      url = "http://stream.kochi.example:80/live.mp3?nocache=1",
      country = "India",
      city = "Kochi",
      bitrate = 64,
      codec = "MP3",
    )
    val highBitrateHttps = Station(
      uuid = "dup-high",
      name = "Kochi Waves HD",
      url = "https://stream.kochi.example:443/live.mp3?icy=1",
      country = "India",
      city = "Kochi",
      state = "Kerala",
      bitrate = 192,
      codec = "AAC",
    )
    val deadHighQuality = Station(
      uuid = "dead-1",
      name = "Offline High Bitrate FM",
      url = "https://dead.example.com/stream.aac",
      country = "India",
      city = "Mumbai",
      state = "Maharashtra",
      bitrate = 320,
      codec = "AAC",
      clickCount = 50_000,
    )
    val workingStation = Station(
      uuid = "ok-1",
      name = "Working Kerala FM",
      url = "https://ok.example.com/stream.mp3",
      country = "India",
      city = "Kannur",
      state = "Kerala",
      bitrate = 128,
      codec = "MP3",
    )

    val ranked = rankAndMergeStations(
      listOf(deadHighQuality, lowBitrateHttp),
      listOf(highBitrateHttps, workingStation),
      failedIds = setOf("dead-1"),
    )
    assertEquals(3, ranked.size)
    assertTrue(ranked.any { it.uuid == "dup-high" })
    assertFalse(ranked.any { it.uuid == "dup-low" })
    assertEquals("dead-1", ranked.last().uuid)
  }

  @Test
  fun regionChipsAndNearbyStationsPrioritizeClosestWorkingStreams() {
    val tvm = Station(
      uuid = "tvm-1",
      name = "AIR Malayalam",
      url = "https://air.example.com/tvm.m3u8",
      country = "India",
      state = "Kerala",
      city = "Thiruvananthapuram",
      latitude = 8.5241,
      longitude = 76.9366,
      language = "Malayalam",
      bitrate = 96,
      codec = "AAC",
    )
    val kochiWorking = Station(
      uuid = "kochi-ok",
      name = "Akashvani Kochi",
      url = "https://air.example.com/kochi.m3u8",
      country = "India",
      state = "Kerala",
      city = "Kochi",
      latitude = 9.9312,
      longitude = 76.2673,
      language = "Malayalam",
      bitrate = 96,
      codec = "AAC",
    )
    val kochiFailed = Station(
      uuid = "kochi-dead",
      name = "Broken Kochi FM",
      url = "https://dead.example.com/kochi.mp3",
      country = "India",
      state = "Kerala",
      city = "Kochi",
      latitude = 9.9312,
      longitude = 76.2673,
      language = "Malayalam",
      bitrate = 320,
      codec = "AAC",
    )
    val kannurWorking = Station(
      uuid = "kannur-ok",
      name = "Akashvani Kannur",
      url = "https://air.example.com/kannur.m3u8",
      country = "India",
      state = "Kerala",
      city = "Kannur",
      latitude = 11.8745,
      longitude = 75.3704,
      language = "Malayalam",
      bitrate = 96,
      codec = "AAC",
    )
    val mumbai1 = Station(
      uuid = "bom-1",
      name = "Vividh Bharati",
      url = "https://air.example.com/mumbai1.m3u8",
      country = "India",
      state = "Maharashtra",
      city = "Mumbai",
      latitude = 19.0760,
      longitude = 72.8777,
      language = "Hindi",
    )
    val mumbai2 = Station(
      uuid = "bom-2",
      name = "Mumbai Gold",
      url = "https://air.example.com/mumbai2.m3u8",
      country = "India",
      state = "Maharashtra",
      city = "Mumbai",
      latitude = 19.0760,
      longitude = 72.8777,
      language = "Hindi",
    )
    val noisyRegion = Station(
      uuid = "noise-1",
      name = "Online Mix",
      url = "https://online.example.com/mix.mp3",
      country = "India",
      state = "Unknown",
      city = null,
    )

    val chips = regionChipsFromStations(listOf(tvm, kochiWorking, mumbai1, mumbai2, noisyRegion))
    assertEquals(listOf("Kerala" to 2, "Maharashtra" to 2), chips)

    assertTrue(stationMatchesRegion(tvm, "kerala"))
    assertTrue(stationMatchesRegion(kochiWorking, "Kochi"))
    assertFalse(stationMatchesRegion(mumbai1, "Kerala"))

    val tvmToKochiKm = distanceKm(8.5241, 76.9366, 9.9312, 76.2673)
    assertTrue("Expected ~173 km between Thiruvananthapuram and Kochi, got $tvmToKochiKm", tvmToKochiKm in 165.0..185.0)
    assertEquals("< 5 km", formatDistanceLabel(2.4))
    assertEquals("173 km", formatDistanceLabel(tvmToKochiKm))

    val nearby = nearbyStations(
      target = tvm,
      pool = listOf(tvm, kannurWorking, kochiFailed, kochiWorking, mumbai1),
      limit = 2,
      failedIds = setOf("kochi-dead"),
    )
    assertEquals(listOf("kochi-ok", "kannur-ok"), nearby.map { it.uuid })
  }

  @Test
  fun searchAliasesExpandIndianAndGlobalVariantsAndRankFuzzy() {
    assertTrue(expandSearchTerms("Trivandrum").any { it.equals("thiruvananthapuram", ignoreCase = true) })
    assertTrue(expandSearchTerms("Cochin").any { it.equals("kochi", ignoreCase = true) })
    assertTrue(expandSearchTerms("malaylam").any { it.equals("malayalam", ignoreCase = true) })
    assertTrue(expandSearchTerms("nyc").any { it.equals("new york", ignoreCase = true) })

    val exactName = Station(
      uuid = "exact-1",
      name = "Kochi",
      url = "https://example.com/exact.aac",
      country = "India",
      bitrate = 128,
    )
    val stateCityMatch = Station(
      uuid = "city-1",
      name = "Malabar Melodies",
      url = "https://example.com/city.aac",
      country = "India",
      state = "Kerala",
      city = "Kochi",
      bitrate = 128,
    )
    val countryTagMatch = Station(
      uuid = "tag-1",
      name = "All India Beats",
      url = "https://example.com/tag.aac",
      country = "India",
      tags = "kochi,hits",
      bitrate = 128,
    )
    val failedExact = Station(
      uuid = "failed-exact",
      name = "Kochi",
      url = "https://example.com/failed.aac",
      country = "India",
      bitrate = 320,
      clickCount = 10_000,
    )

    val ranked = fuzzyRankSearchResults(
      query = "Cochin",
      stations = listOf(failedExact, countryTagMatch, stateCityMatch, exactName),
      failedIds = setOf("failed-exact"),
    )
    assertEquals(listOf("exact-1", "city-1", "tag-1", "failed-exact"), ranked.map { it.uuid })
  }

  @Test
  fun streamHealthTrackerTracksLatencyAndClearsFailureOnLive() {
    var nowMs = 1_000L
    val tracker = StreamHealthTracker(clock = { nowMs })

    tracker.recordFailure("st-1")
    assertTrue("st-1" in tracker.failedIds.value)
    assertTrue(tracker.isFailed("st-1"))
    assertEquals(1, tracker.recordFor("st-1")?.failures)

    nowMs = 2_000L
    tracker.recordAttemptStart("st-1")
    nowMs = 2_420L
    val connectMs = tracker.recordLive("st-1")

    assertNotNull(connectMs)
    assertTrue(connectMs!! >= 0L)
    assertEquals(420L, connectMs)
    assertFalse("st-1" in tracker.failedIds.value)
    assertFalse(tracker.isFailed("st-1"))
    assertEquals(1, tracker.recordFor("st-1")?.successes)
    assertEquals(420L, tracker.recordFor("st-1")?.lastConnectMs)
  }

  @Test
  fun hallUiStateCombinesCountryLanguageAndStateFilters() {
    val keralaMal1 = Station(
      uuid = "kl-ml-1",
      name = "AIR Malayalam",
      url = "https://example.com/kl-ml-1.m3u8",
      country = "India",
      state = "Kerala",
      city = "Thiruvananthapuram",
      language = "Malayalam",
    )
    val keralaMal2 = Station(
      uuid = "kl-ml-2",
      name = "Radio Kochi",
      url = "https://example.com/kl-ml-2.m3u8",
      country = "India",
      state = "Kerala",
      city = "Kochi",
      language = "Malayalam",
    )
    val keralaEng = Station(
      uuid = "kl-en-1",
      name = "Kochi English FM",
      url = "https://example.com/kl-en-1.mp3",
      country = "India",
      state = "Kerala",
      city = "Kochi",
      language = "English",
    )
    val mahaMal = Station(
      uuid = "mh-ml-1",
      name = "Mumbai Malayali",
      url = "https://example.com/mh-ml-1.mp3",
      country = "India",
      state = "Maharashtra",
      city = "Mumbai",
      language = "Malayalam",
    )
    val mahaHindi = Station(
      uuid = "mh-hi-1",
      name = "Vividh Bharati",
      url = "https://example.com/mh-hi-1.m3u8",
      country = "India",
      state = "Maharashtra",
      city = "Mumbai",
      language = "Hindi",
    )

    val allIndia = listOf(keralaMal1, keralaMal2, keralaEng, mahaMal, mahaHindi)

    val baseState = HallUiState(
      isLoading = false,
      selectedCountry = "India",
      countryStations = allIndia,
    )
    val stateCounts = baseState.availableCountryStates.toMap()
    assertTrue((stateCounts["Kerala"] ?: 0) >= 3)
    assertTrue((stateCounts["Maharashtra"] ?: 0) >= 2)
    assertTrue(baseState.countryVisibleStations.size >= allIndia.size)

    val keralaMalState = baseState.copy(
      selectedLanguage = "Malayalam",
      selectedState = "Kerala",
    )
    val keralaMalIds = keralaMalState.countryVisibleStations.map { it.uuid }.toSet()
    assertTrue("kl-ml-1" in keralaMalIds)
    assertTrue("kl-ml-2" in keralaMalIds)
    assertFalse("kl-en-1" in keralaMalIds)
    assertFalse("mh-ml-1" in keralaMalIds)
    assertFalse("mh-hi-1" in keralaMalIds)
    assertTrue(
      keralaMalState.countryVisibleStations.all { station ->
        stationSpeaksLanguage(station, "Malayalam") && stationMatchesRegion(station, "Kerala")
      },
    )

    val mahaOnlyState = baseState.copy(
      selectedLanguage = null,
      selectedState = "Maharashtra",
    )
    val mahaIds = mahaOnlyState.countryVisibleStations.map { it.uuid }.toSet()
    assertTrue("mh-ml-1" in mahaIds)
    assertTrue("mh-hi-1" in mahaIds)
    assertFalse("kl-ml-1" in mahaIds)
    assertFalse("kl-en-1" in mahaIds)
    assertTrue(mahaOnlyState.countryVisibleStations.all { stationMatchesRegion(it, "Maharashtra") })

    val japanBase = HallUiState(
      isLoading = false,
      selectedCountry = "Japan",
      countryStations = listOf(
        Station(uuid = "jp-1", name = "Tokyo Wave", url = "https://example.com/jp1.aac", country = "Japan", state = "Tokyo", language = "Japanese"),
        Station(uuid = "jp-2", name = "Tokyo Jazz", url = "https://example.com/jp2.aac", country = "Japan", state = "Tokyo", language = "English"),
        Station(uuid = "jp-3", name = "Osaka FM", url = "https://example.com/jp3.aac", country = "Japan", state = "Osaka", language = "Japanese"),
        Station(uuid = "jp-4", name = "Osaka Groove", url = "https://example.com/jp4.aac", country = "Japan", state = "Osaka", language = "Japanese"),
      ),
    )
    assertEquals(listOf("Osaka" to 2, "Tokyo" to 2), japanBase.availableCountryStates)
    assertEquals(
      listOf("jp-1"),
      japanBase.copy(selectedLanguage = "Japanese", selectedState = "Tokyo").countryVisibleStations.map { it.uuid },
    )
  }

  @Test
  fun nearbyLeavesOutTheCurrentBroadcasterAndKeepsSisterChannels() {
    fun station(uuid: String, name: String, city: String? = null) = Station(
      uuid = uuid,
      name = name,
      url = "https://example.com/$uuid",
      streamUrl = "https://example.com/$uuid",
      country = "United States",
      countryCode = "US",
      state = "Washington",
      city = city,
      latitude = 47.62,
      longitude = -122.35,
    )
    val kexp = station("a", "KEXP 90.3 FM", "Seattle")
    val pool = listOf(
      station("b", "KEXP"),
      station("c", "KEXP 90.3 FM Seattle, WA"),
      station("d", "Classical KING FM"),
      station("e", "Classical King FM - Evergreen Channel"),
    )

    val names = com.elsewheremusic.app.data.nearbyStations(kexp, pool).map { it.name }

    org.junit.Assert.assertEquals(
      setOf("Classical KING FM", "Classical King FM - Evergreen Channel"),
      names.toSet(),
    )
  }
}
