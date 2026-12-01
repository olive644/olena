package olenastudy.app.ui.focus

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import olenastudy.app.MainActivity
import olenastudy.app.R
import olenastudy.app.data.focus.FocusMode
import olenastudy.app.data.focus.FocusSnapshot
import olenastudy.app.domain.focus.Pomodoro
import olenastudy.app.domain.focus.PomodoroConfig
import olenastudy.app.domain.focus.StopwatchState
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.screens.FocusActions
import olenastudy.app.ui.screens.FocusControls
import olenastudy.app.ui.screens.FocusPressState
import olenastudy.app.ui.screens.PomodoroDial
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Toques reais do Compose em callbacks isolados, sem gravar ou encerrar sessão. */
@RunWith(AndroidJUnit4::class)
class FocusPressDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun start_and_finish_show_then_clear_confetti_light() = check(dark = false, reduced = false)
    @Test fun start_and_finish_show_then_clear_confetti_dark() = check(dark = true, reduced = false)
    @Test fun reduced_motion_keeps_tomato_still() = check(dark = false, reduced = true)

    private fun check(dark: Boolean, reduced: Boolean) {
        val now = 1_000_000L
        val initial = FocusSnapshot(Pomodoro.initial(), PomodoroConfig(), FocusMode.Pomodoro, StopwatchState(), emptyList())
        val current = mutableStateOf(initial)
        lateinit var state: FocusPressState
        var starts = 0
        var finishes = 0
        compose.activity.runOnUiThread {
        compose.activity.setContent {
            OlenaTheme(darkTheme = dark, reduceMotion = reduced) {
                state = remember { FocusPressState() }
                val snapshot = current.value
                Column(Modifier.padding(30.dp)) {
                    PomodoroDial(snapshot, now, Modifier.testTag("dial"), maxDialWidth = 200.dp, animated = false, press = state)
                    Spacer(Modifier.height(32.dp))
                    FocusControls(snapshot, now, FocusActions(onPrimary = { starts++ }, onPomodoroFinish = { finishes++ }), state)
                }
            }
        }
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        fun frame() = compose.onNodeWithTag("dial").captureToImage().asAndroidBitmap()
        for (label in listOf(R.string.focus_start, R.string.focus_finish_pomodoro)) {
            if (label == R.string.focus_finish_pomodoro) {
                compose.runOnIdle { current.value = initial.copy(pomodoro = initial.pomodoro.copy(remainingMs = 60_000)) }
                compose.mainClock.advanceTimeBy(1_000)
                compose.waitForIdle()
            }
            val baseline = frame()
            val button = compose.onNodeWithText(compose.activity.getString(label))
            button.performTouchInput { down(center) }
            compose.mainClock.advanceTimeBy(120)
            compose.waitForIdle()
            compose.runOnIdle { assertTrue("O toque deve alcançar o estado do tomate", state.anyPressed) }
            val pressed = frame()
            if (reduced) assertTrue("Tomate imóvel com movimento reduzido, ação $label", baseline.sameAs(pressed)) else assertFalse("Pulinho/confete visível", baseline.sameAs(pressed))
            if (!reduced) {
                val pixels = IntArray(pressed.width * pressed.height)
                pressed.getPixels(pixels, 0, pressed.width, 0, 0, pressed.width, pressed.height)
                assertTrue("Papéis roxos do confete precisam aparecer", pixels.count { it == 0xFFA78BFA.toInt() } > 20)
            }
            button.performTouchInput { up() }
            compose.mainClock.advanceTimeBy(160)
            compose.waitForIdle()
            val released = frame()
            if (!reduced) assertFalse("Confete permanece durante a saída", baseline.sameAs(released))
            compose.mainClock.advanceTimeBy(900)
            compose.waitForIdle()
            assertTrue("Sem confete preso depois da animação", baseline.sameAs(frame()))
            compose.runOnIdle { assertFalse(state.anyPressed) }
        }
        assertEquals(1, starts)
        assertEquals(1, finishes)
    }
}
