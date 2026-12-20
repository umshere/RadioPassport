package com.elsewheremusic.app

import com.elsewheremusic.app.data.KeeperAskAbout
import com.elsewheremusic.app.data.keeperPrompts
import com.elsewheremusic.app.data.keeperTopicKind
import org.junit.Assert.assertEquals
import org.junit.Test

class KeeperPromptsTest {
  @Test
  fun `never suggests an unverified city or what the screen already says`() {
    assertEquals(emptyList<String>(), keeperPrompts("Kochi", null, null))
    assertEquals(listOf("Tell me about Kochi"), keeperPrompts("Kochi", null, null, cityKnown = true))
    assertEquals(emptyList<String>(), keeperPrompts("", null, null, cityKnown = true))
  }

  @Test
  fun `offers a confirmed artist and more on the last topic`() {
    assertEquals(
      listOf("Tell me more", "Tell me about K J Yesudas"),
      keeperPrompts("Kochi", "K J Yesudas", KeeperAskAbout("Kochi", "place")),
    )
  }

  @Test
  fun `reads the topic kind from the intent`() {
    assertEquals("artist", keeperTopicKind("knowledge_artist"))
    assertEquals("other", keeperTopicKind("city"))
    assertEquals("other", keeperTopicKind(null))
  }
}
