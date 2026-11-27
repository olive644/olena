package olenastudy.app.ui.focus

import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import olenastudy.app.MainActivity
import olenastudy.app.data.focus.FocusMode
import olenastudy.app.data.focus.FocusSnapshot
import olenastudy.app.domain.focus.Pomodoro
import olenastudy.app.domain.focus.PomodoroConfig
import olenastudy.app.domain.focus.StopwatchState
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.screens.FocusActions
import olenastudy.app.ui.screens.FocusContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import android.view.WindowManager
import org.junit.Before

@RunWith(AndroidJUnit4::class)
class FocusSwipeDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val initial = FocusSnapshot(Pomodoro.initial(), PomodoroConfig(), FocusMode.Pomodoro, StopwatchState(), emptyList())
    @Before fun keepScreenOn() {
        compose.activity.runOnUiThread { compose.activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    @Test fun horizontal_gestures_switch_both_ways_but_short_vertical_and_cancelled_do_not() {
        val current = mutableStateOf(initial)
        compose.activity.runOnUiThread { compose.activity.setContent {
            OlenaTheme(reduceMotion = true) {
                FocusContent(current.value, 1_000_000, FocusActions(onMode = {
                    current.value = current.value.copy(mode = if (current.value.mode == FocusMode.Pomodoro) FocusMode.Timer else FocusMode.Pomodoro)
                }), animateEntrance = false)
            }
        } }
        compose.waitForIdle()
        val carousel = compose.onNodeWithTag("focus_mode_carousel")
        carousel.performTouchInput { swipeLeft() }
        compose.runOnIdle { assertEquals(FocusMode.Timer, current.value.mode) }
        carousel.performTouchInput { swipeRight() }
        compose.runOnIdle { assertEquals(FocusMode.Pomodoro, current.value.mode) }
        carousel.performTouchInput { down(center); moveBy(Offset(-8f, 0f)); up() }
        carousel.performTouchInput { down(center); moveBy(Offset(-180f, 0f)); cancel() }
        compose.runOnIdle { assertEquals(FocusMode.Pomodoro, current.value.mode) }
        carousel.performTouchInput { swipeUp() }
        compose.runOnIdle { assertEquals(FocusMode.Pomodoro, current.value.mode) }
    }

    @Test fun active_or_paused_session_remains_locked_when_dragged() {
        val current = mutableStateOf(initial)
        var changes = 0
        compose.activity.runOnUiThread { compose.activity.setContent {
            OlenaTheme(reduceMotion = true) {
                FocusContent(current.value, 1_000_000, FocusActions(onMode = { changes++ }), animateEntrance = false)
            }
        } }
        compose.waitForIdle()
        for (snapshot in listOf(
            initial.copy(pomodoro = initial.pomodoro.copy(running = true, deadlineMs = 1_060_000)),
            initial.copy(pomodoro = initial.pomodoro.copy(remainingMs = 60_000)),
            initial.copy(mode = FocusMode.Timer, stopwatch = StopwatchState(accumulatedMs = 10_000)),
        )) {
            compose.runOnIdle { current.value = snapshot }
            compose.onNodeWithTag("focus_mode_carousel").performTouchInput { swipeLeft() }
            compose.runOnIdle { assertEquals(0, changes) }
        }
    }
}
