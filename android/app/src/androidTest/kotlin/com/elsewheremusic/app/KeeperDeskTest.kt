package com.elsewheremusic.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso
import com.elsewheremusic.app.audio.RoomState
import com.elsewheremusic.app.audio.SignalState
import com.elsewheremusic.app.data.CuratedStations
import com.elsewheremusic.app.data.KeeperDetour
import com.elsewheremusic.app.data.KeeperJourneyUi
import com.elsewheremusic.app.data.KeeperSignal
import com.elsewheremusic.app.data.KeeperJourneyController
import com.elsewheremusic.app.data.KeeperJourneyFixture
import com.elsewheremusic.app.data.KeeperJourneyIntent
import com.elsewheremusic.app.data.KeeperJourneyStep
import com.elsewheremusic.app.ui.ActiveOverlay
import com.elsewheremusic.app.ui.HallUiState
import com.elsewheremusic.app.ui.journeyPresentation
import com.elsewheremusic.app.ui.night.KeeperJourneyActions
import com.elsewheremusic.app.ui.night.NightActions
import com.elsewheremusic.app.ui.night.NightRoot
import com.elsewheremusic.app.ui.theme.ElsewhereTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Real Desk, Back dispatcher and focus nodes. The fixture replaces the network and player. */
class KeeperDeskTest {
  @get:Rule val compose = createComposeRule()
  private val mango = CuratedStations.all.first { it.uuid == "ew-curated-radio-mango" }
  private val room = RoomState(station = mango, signal = SignalState.LIVE)
  private val desk = HallUiState(activeOverlay = ActiveOverlay.DESK, arrivalStation = mango, isLoading = false)

  @Test fun delayedTypedTicketSurvivesResizeAndClosesAfterTheKeeperSheetUnmounts() {
    val controller = KeeperJourneyController({ listOf(mango) }) { id -> CuratedStations.all.firstOrNull { it.uuid == id } }
    controller.setForeground(true)
    controller.openVisit()
    controller.onRoom(mango, KeeperSignal.LIVE, 5, false, false)
    var journey by mutableStateOf(controller.ui)
    var height by mutableStateOf(640.dp)
    var pending: KeeperJourneyStep? = null
    var transportCalls = 0
    var deskCloses = 0
    val actions = NightActions(
      onAskKeeper = {
        pending = controller.manual(KeeperJourneyIntent.LANGUAGE_ABROAD, mango, it)
        journey = controller.ui
      },
      onCloseOverlay = { deskCloses++ },
      onTuneStation = { transportCalls++ },
      onStopPlayback = { transportCalls++ },
      keeperJourney = KeeperJourneyActions(
        onSwitch = { transportCalls++ },
        onBack = { controller.closeTicket(); journey = controller.ui },
      ),
    )
    val restoration = StateRestorationTester(compose)
    restoration.setContent {
      val density = LocalDensity.current.density
      CompositionLocalProvider(LocalDensity provides Density(density, fontScale = 1.4f)) {
        ElsewhereTheme(darkTheme = true) {
          Box(Modifier.height(height)) {
            NightRoot(desk.copy(keeperJourney = journey), room, actions)
          }
        }
      }
    }
    val openKeeper = compose.onNodeWithText("Ask about Kochi or this broadcast…")
    openKeeper.performScrollTo().performClick()
    val field = compose.onNode(hasSetTextAction())
    field.performTextInput("Keep Malayalam outside India")
    field.performImeAction()
    compose.waitForIdle()
    compose.runOnIdle {
      val step = checkNotNull(pending)
      controller.onResponse(step.generation, Result.success(KeeperJourneyFixture.respond(step.request!!)!!))
      journey = controller.ui
      height = 300.dp
    }
    for (label in listOf("Listen to Radio Suno", "Stay in Kochi")) {
      compose.onNodeWithText(label).performScrollTo().assertIsDisplayed()
        .assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
    }
    compose.onNodeWithContentDescription("Pause playback").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
    restoration.emulateSavedInstanceStateRestore()
    compose.runOnIdle { height = 640.dp }
    compose.onNodeWithText("Stay in Kochi").assertIsDisplayed()
    Espresso.pressBack()
    compose.onNodeWithText("Stay in Kochi").assertDoesNotExist()
    field.assertDoesNotExist()
    openKeeper.performScrollTo().performClick()
    field.assertIsDisplayed()
    compose.runOnIdle {
      assertEquals(0, deskCloses)
      assertEquals(0, transportCalls)
    }
  }

  @Test fun renderedDeskKeepsKochiThroughFailureUntilConfirmedDohaAudio() {
    val suno = CuratedStations.all.first { it.uuid == "ew-curated-radio-suno-917" }
    val intent = KeeperJourneyIntent.LANGUAGE_ABROAD
    var detour by mutableStateOf<KeeperDetour>(KeeperDetour.Connecting(suno, mango, intent))
    var transport by mutableStateOf(RoomState(station = suno, signal = SignalState.BUFFERING))
    compose.setContent {
      ElsewhereTheme(darkTheme = true) {
        NightRoot(
          desk.copy(keeperJourney = KeeperJourneyUi(enabled = true, detour = detour)),
          journeyPresentation(transport, detour, mango),
          NightActions(),
        )
      }
    }
    compose.onNodeWithText("Kochi, India").assertIsDisplayed()
    compose.onNodeWithText("Doha, Qatar").assertDoesNotExist()
    compose.runOnIdle {
      detour = KeeperDetour.Failed(suno, mango, intent)
      transport = transport.copy(signal = SignalState.ERROR)
    }
    compose.onNodeWithText("Kochi, India").assertIsDisplayed()
    compose.onNodeWithText("Doha, Qatar").assertDoesNotExist()
    compose.runOnIdle {
      detour = KeeperDetour.Away(suno, mango, intent)
      transport = transport.copy(signal = SignalState.LIVE)
    }
    compose.onNodeWithText("Doha, Qatar").assertIsDisplayed()
    compose.onNodeWithText("Back to Radio Mango").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
  }

  @Test fun disabledDeskHasOnlyLegacyControlsAndHops() {
    val hops = mutableListOf<Int>()
    compose.setContent {
      ElsewhereTheme(darkTheme = true) {
        NightRoot(desk, room.copy(listenSeconds = 90), NightActions(onHopStation = { hops.add(it) }))
      }
    }
    compose.onNodeWithText("Malayalam, another country").assertDoesNotExist()
    compose.onNodeWithText("Show me where").assertDoesNotExist()
    compose.onNodeWithContentDescription("Next station").performScrollTo().performClick()
    compose.onNodeWithContentDescription("Previous station").performScrollTo().performClick()
    compose.runOnIdle { assertEquals(listOf(1, -1), hops) }
  }
}
