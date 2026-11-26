package olenastudy.app.ui.focus

import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import olenastudy.app.MainActivity
import olenastudy.app.data.focus.FocusMode
import olenastudy.app.data.focus.FocusSnapshot
import olenastudy.app.domain.focus.Pomodoro
import olenastudy.app.domain.focus.PomodoroConfig
import olenastudy.app.domain.focus.StopwatchState
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.screens.FocusActions
import olenastudy.app.ui.screens.FocusWithFloatingWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Conteúdo isolado: não toca o controlador real, as preferências nem as sessões da pessoa. */
@RunWith(AndroidJUnit4::class)
class FocusFloatingWindowTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private val clock = 1_000_000L
    private val snapshot = mutableStateOf(FocusSnapshot(Pomodoro.initial(), PomodoroConfig(), FocusMode.Pomodoro, StopwatchState(), emptyList()))
    private var primaryCalls = 0
    private var restartCalls = 0

    private fun show(open: Boolean) {
        // Uma só instância de ações serve a tela e a janela, como a ligação feita em LoadedFocusScreen.
        val actions = FocusActions(
            onPrimary = {
                primaryCalls++
                val current = snapshot.value
                val next = if (current.pomodoro.running) Pomodoro.pause(current.pomodoro, clock) else Pomodoro.start(current.pomodoro, clock)
                snapshot.value = current.copy(pomodoro = next)
            },
            onRestartPhase = { restartCalls++ },
        )
        compose.activity.runOnUiThread {
            compose.activity.setContent {
                OlenaTheme(darkTheme = false) {
                    Box(Modifier.fillMaxSize().background(OlenaTheme.colors.page)) {
                        FocusWithFloatingWindow(snapshot.value, clock, actions, animateEntrance = false, initiallyOpen = open)
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    @Test fun one_session_is_controlled_from_the_screen_and_from_the_window() {
        show(open = true)
        compose.onAllNodesWithText("Começar").assertCountEquals(2)
        compose.onAllNodesWithText("Começar")[1].performClick()
        compose.waitForIdle()
        compose.onAllNodesWithText("Pausar").assertCountEquals(2)
        compose.onAllNodesWithText("Pausar")[0].performClick()
        compose.waitForIdle()
        compose.onAllNodesWithText("Começar").assertCountEquals(2)
        assertEquals(2, primaryCalls)
        assertEquals(0, restartCalls)
    }

    @Test fun launcher_opens_and_collapses_the_window() {
        show(open = false)
        compose.onAllNodesWithText("Começar").assertCountEquals(1)
        compose.onNodeWithContentDescription("Abrir janela flutuante").performClick()
        compose.waitForIdle()
        compose.onAllNodesWithText("Começar").assertCountEquals(2)
        compose.onAllNodesWithText("Pomodoro flutuante").assertCountEquals(1)
        compose.onAllNodesWithContentDescription("Recolher janela flutuante").assertCountEquals(2)
        compose.onAllNodesWithContentDescription("Recolher janela flutuante")[1].performClick()
        compose.waitForIdle()
        compose.onAllNodesWithText("Começar").assertCountEquals(1)
    }

    @Test fun dragging_beyond_the_edges_keeps_the_window_inside_the_screen() {
        show(open = true)
        val root = compose.onRoot().getUnclippedBoundsInRoot()
        val handle = compose.onNodeWithContentDescription("Arrastar janela do Pomodoro")
        fun assertInside() {
            val bounds = handle.getUnclippedBoundsInRoot()
            assertTrue(bounds.left >= root.left - 1.dp && bounds.right <= root.right + 1.dp)
            assertTrue(bounds.top >= root.top - 1.dp && bounds.bottom <= root.bottom + 1.dp)
        }
        handle.performTouchInput { swipe(center, center.copy(x = center.x - 5000f, y = center.y + 5000f), 200) }
        compose.waitForIdle()
        assertInside()
        handle.performTouchInput { swipe(center, center.copy(x = center.x + 5000f, y = center.y - 5000f), 200) }
        compose.waitForIdle()
        assertInside()
    }

    /** Rotação/recriação: a janela aberta continua aberta na mesma posição (ajuste A1 da revisão). */
    @Test fun open_window_and_its_position_survive_state_restoration() {
        // MainActivity already sets content; the rule must own this test composition.
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().runOnMainSync {
            compose.activity.findViewById<android.view.ViewGroup>(android.R.id.content).removeAllViews()
        }
        val tester = StateRestorationTester(compose)
        tester.setContent {
            OlenaTheme(darkTheme = false) {
                Box(Modifier.fillMaxSize().background(OlenaTheme.colors.page)) {
                    FocusWithFloatingWindow(snapshot.value, clock, FocusActions(), animateEntrance = false)
                }
            }
        }
        compose.onAllNodesWithText("Começar").assertCountEquals(1)
        compose.onNodeWithContentDescription("Abrir janela flutuante").performClick()
        compose.waitForIdle()
        val handle = compose.onNodeWithContentDescription("Arrastar janela do Pomodoro")
        handle.performTouchInput { swipe(center, center.copy(x = center.x - 300f, y = center.y + 200f), 200) }
        compose.waitForIdle()
        val before = handle.getUnclippedBoundsInRoot()
        tester.emulateSavedInstanceStateRestore()
        compose.waitForIdle()
        compose.onAllNodesWithText("Começar").assertCountEquals(2)
        val after = handle.getUnclippedBoundsInRoot()
        assertEquals(before.left.value, after.left.value, 1f)
        assertEquals(before.top.value, after.top.value, 1f)
    }
}
