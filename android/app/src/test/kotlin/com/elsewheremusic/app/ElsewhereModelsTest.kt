package com.elsewheremusic.app

import com.elsewheremusic.app.audio.RadioPlayerController
import com.elsewheremusic.app.data.CatalogResponse
import com.elsewheremusic.app.data.HourBucket
import com.elsewheremusic.app.data.KeeperAskResponse
import com.elsewheremusic.app.data.KeeperFactResponse
import com.elsewheremusic.app.data.NowPlayingResponse
import com.elsewheremusic.app.data.StampedStationRecord
import com.elsewheremusic.app.data.Station
import com.elsewheremusic.app.data.extractTicketUuid
import java.time.Instant
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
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
}
