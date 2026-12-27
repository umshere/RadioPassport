package com.elsewheremusic.app.ui.night.desk

import com.elsewheremusic.app.data.Station
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareTicketQrTest {

  private fun sampleStation(uuid: String = "8a1b2c3d-1111-2222-3333-444455556666") = Station(
    uuid = uuid,
    name = "Mirchi Love",
    url = "https://example.com/stream.mp3",
    streamUrl = "https://example.com/stream.mp3",
    favicon = "",
    city = "Mumbai",
    state = "Maharashtra",
    country = "India",
    countryCode = "IN",
  )

  @Test
  fun stationShareUrlAndTextUseVerifiedTicketPath() {
    val station = sampleStation()
    assertEquals(
      "https://elsewheremusic.com/t/8a1b2c3d-1111-2222-3333-444455556666",
      station.ticketShareUrl(),
    )
    assertEquals(
      "Come and land in Mumbai with me. Mirchi Love, live on Elsewhere.\nhttps://elsewheremusic.com/t/8a1b2c3d-1111-2222-3333-444455556666",
      station.ticketShareText(),
    )
  }

  @Test
  fun encodeTicketQrMatrixProducesValidFinderPatternSquare() {
    val qr = encodeTicketQrMatrix("https://elsewheremusic.com/t/8a1b2c3d-1111-2222-3333-444455556666")
    assertNotNull(qr)
    qr!!
    assertTrue("Expected QR version >= 1 (21+ modules), got ${qr.size}", qr.size >= 21)
    assertEquals(qr.size * qr.size, qr.modules.size)
    assertTrue(qr.modules.any { it })
    assertTrue(qr.modules.any { !it })
    assertTrue("Top-left finder corner must be dark", qr.isDark(0, 0))
    assertFalse("Finder separator at (0,7) must be light", qr.isDark(0, 7))
  }

  @Test
  fun encodeTicketQrMatrixReturnsNullForBlankUrl() {
    assertNull(encodeTicketQrMatrix(""))
    assertNull(encodeTicketQrMatrix("   "))
  }
}
