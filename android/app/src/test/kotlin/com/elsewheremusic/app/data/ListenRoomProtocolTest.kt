package com.elsewheremusic.app.data

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ListenRoomProtocolTest {

  @Test
  fun `extractRoomCode parses valid path and query links`() {
    assertEquals("seattle-9vp9", extractRoomCode("https://elsewheremusic.com/r/seattle-9vp9"))
    assertEquals("russia-z7ev", extractRoomCode("https://www.elsewheremusic.com/r/RUSSIA-Z7EV/"))
    assertEquals("tokyo-4k2m", extractRoomCode("https://elsewheremusic.com/?room=tokyo-4k2m"))
    assertEquals("lisbon-9a2b", extractRoomCode("/r/lisbon-9a2b"))
    assertNull(extractRoomCode("https://example.com/r/seattle-9vp9"))
    assertNull(extractRoomCode("https://elsewheremusic.com/t/12345678-1234-1234-1234-1234567890ab"))
    assertNull(extractRoomCode("https://elsewheremusic.com/r/ab"))
    assertNull(extractRoomCode("https://elsewheremusic.com/r/bad_code!"))
  }

  @Test
  fun `room links require an Elsewhere origin and exact room path`() {
    assertNull(extractRoomCode("https://elsewheremusic.com:8443/r/seattle-9vp9"))
    assertNull(extractRoomCode("https://elsewheremusic.com/r/seattle-9vp9/other"))
    assertNull(extractRoomCode("https://elsewheremusic.com/?next=/r/seattle-9vp9"))
    assertNull(extractRoomCode("https://wrong host/r/seattle-9vp9"))
    assertNull(extractRoomCode("custom:/r/seattle-9vp9"))
  }

  @Test
  fun `station round-trips cleanly through ListenRoomStation`() {
    val station = Station(
      uuid = "11111111-2222-3333-4444-555555555555",
      name = "KEXP 90.3 FM",
      url = "https://kexp.streamguys1.com/kexp160.aac",
      streamUrl = "https://kexp.streamguys1.com/kexp160.aac",
      favicon = "https://kexp.org/favicon.ico",
      country = "United States of America",
      state = "Washington",
      city = "Seattle",
      longitude = -122.3321,
      latitude = 47.6062,
      countryCode = " us ",
      hls = false,
      language = "english",
      tagList = listOf("indie", "alternative"),
      bitrate = 160,
      codec = "AAC",
    )

    val wire = station.toListenRoomStation()
    assertNotNull(wire)
    val back = wire!!.toStation()
    assertEquals(station.uuid, back.uuid)
    assertEquals(station.name, back.name)
    assertEquals(station.url, back.url)
    assertEquals(station.city, back.city)
    assertEquals(station.country, back.country)
    assertEquals(station.longitude, back.longitude)
    assertEquals(station.latitude, back.latitude)
    assertEquals("US", back.countryCode)
    assertEquals(false, back.hls)
    assertEquals("indie, alternative", back.tags)
    assertEquals(160, back.bitrate)
    assertEquals("AAC", back.codec)
  }

  @Test
  fun `toListenRoomStation rejects missing or non-http stream urls`() {
    val invalid = Station(uuid = "abc", name = "Test", url = "ftp://example.com/stream")
    assertNull(invalid.toListenRoomStation())
    val blank = Station(uuid = "abc", name = "Test", url = "")
    assertNull(blank.toListenRoomStation())
  }

  @Test
  fun `parseListenRoomServerMessage decodes pong, state, and error`() {
    assertEquals(ListenRoomServerMessage.Pong, parseListenRoomServerMessage("""{"type":"pong"}"""))

    val stateJson = """
      {"type":"state","room":{"code":"seattle-9vp9","listeners":3,"updatedAt":1700000000000,
      "station":{"uuid":"11111111-2222-3333-4444-555555555555","name":"KEXP","url":"https://kexp.streamguys1.com/kexp160.aac","country":"USA","city":"Seattle"}}}
    """.trimIndent()
    val state = parseListenRoomServerMessage(stateJson) as? ListenRoomServerMessage.State
    assertNotNull(state)
    assertEquals("seattle-9vp9", state!!.room.code)
    assertEquals(3, state.room.listeners)
    assertEquals("KEXP", state.room.station.name)
    assertNull(state.room.station.latitude)
    assertNull(state.room.station.countryCode)
    assertNull(state.room.station.hls)

    val err = parseListenRoomServerMessage("""{"type":"error","message":"forbidden"}""") as? ListenRoomServerMessage.Error
    assertNotNull(err)
    assertEquals("forbidden", err!!.message)

    assertNull(parseListenRoomServerMessage("not-json"))
    assertNull(parseListenRoomServerMessage("""{"type":"unknown"}"""))
  }

  @Test
  fun `inbound room stations keep only valid network URLs`() {
    val station = ListenRoomStation(
      uuid = "fip",
      name = "FIP",
      url = "https://icecast.radiofrance.fr/fip-midfi.mp3",
      streamUrl = "file:///local.aac",
      favicon = "not-a-url",
    )
    val room = ListenRoomSnapshot(code = "paris-2k4m", station = station)
    val safe = room.validated()?.station?.toStation()
    assertEquals(station.url, safe?.playableUrl)
    assertNull(safe?.streamUrl)
    assertEquals("", safe?.favicon)
    assertNull(room.copy(station = station.copy(url = "")).validated())
    assertNull(room.validated(expectedCode = "tokyo-4k2m"))
  }

  @Test
  fun `inbound room station normalizes real location and HLS metadata`() {
    val payload = """
      {"type":"state","room":{"code":"test-a123","updatedAt":1700000000000,"station":{
        "uuid":"fixture","name":"Fixture","url":"https://example.com/stream",
        "latitude":51.5,"longitude":-0.1,"countryCode":" gb ","hls":true}}}
    """.trimIndent()
    val state = parseListenRoomServerMessage(payload) as ListenRoomServerMessage.State
    assertEquals(51.5, state.room.station.latitude)
    assertEquals(-0.1, state.room.station.longitude)
    assertEquals("GB", state.room.station.countryCode)
    assertEquals(true, state.room.station.hls)
    val outsideRange = payload.replace("51.5", "91").replace("-0.1", "-181").replace(" gb ", "GBR")
    val invalid = parseListenRoomServerMessage(outsideRange) as ListenRoomServerMessage.State
    assertNull(invalid.room.station.latitude)
    assertNull(invalid.room.station.longitude)
    assertNull(invalid.room.station.countryCode)
  }

  @Test
  fun `encodeListenRoomTuneMessage produces expected tune payload`() {
    val wire = ListenRoomStation(
      uuid = "11111111-2222-3333-4444-555555555555",
      name = "FIP",
      url = "https://icecast.radiofrance.fr/fip-midfi.mp3",
      country = "France",
      city = "Paris",
    )
    val encoded = encodeListenRoomTuneMessage("secret-host-token", wire)
    assertTrue(encoded.contains(""""type":"tune""""))
    assertTrue(encoded.contains(""""hostToken":"secret-host-token""""))
    assertTrue(encoded.contains(""""name":"FIP""""))
  }

  @Test
  fun `listenRoomShareText includes room url and uses zero banned words`() {
    val station = Station(
      uuid = "11111111-2222-3333-4444-555555555555",
      name = "FIP",
      url = "https://icecast.radiofrance.fr/fip-midfi.mp3",
      country = "France",
      city = "Paris",
    )
    val text = listenRoomShareText("paris-2k4m", station)
    assertTrue(text.contains("https://elsewheremusic.com/r/paris-2k4m"))
    assertTrue(text.contains("Paris"))
    assertTrue(text.contains("FIP"))
    val lower = text.lowercase()
    val banned = listOf("discover", "seamless", "ai-powered", "widget", "playlist", "unlock", "explore")
    banned.forEach { word ->
      assertFalse("Found banned word '$word' in share text: $text", lower.contains(word))
    }
  }

  @Test
  fun `room UI files contain zero hardcoded Color hex literals`() {
    val files = listOf(
      "src/main/kotlin/com/elsewheremusic/app/ui/night/desk/RoomIcons.kt",
      "src/main/kotlin/com/elsewheremusic/app/ui/night/desk/ListenRoomBar.kt",
      "src/main/kotlin/com/elsewheremusic/app/ui/night/desk/ShareTicketSheet.kt",
    )
    files.forEach { rel ->
      val file = listOf(File(rel), File("app/$rel"), File("android/app/$rel")).firstOrNull { it.exists() }
      assertNotNull("Missing file: $rel (cwd=${File(".").absolutePath})", file)
      val content = file!!.readText()
      assertFalse("Hardcoded Color(0x literal found in $rel", content.contains("Color(0x"))
    }
  }
}
