package olenastudy.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import olenastudy.app.data.focus.FocusMode
import olenastudy.app.data.focus.FocusSnapshot
import olenastudy.app.domain.focus.Pomodoro
import olenastudy.app.domain.focus.PomodoroConfig
import olenastudy.app.domain.focus.StopwatchState
import olenastudy.app.ui.OlenaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Janela flutuante interna do Foco: limites do arrasto e capturas claro/escuro (rodar: recordPaparazziDebug). */
class FocusFloatingTest {
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(softButtons = false, screenHeight = 2340))

    private val pomodoro = FocusSnapshot(Pomodoro.initial(), PomodoroConfig(), FocusMode.Pomodoro, StopwatchState(), emptyList())

    @Test fun offset_stays_inside_the_screen_for_any_position_and_size() {
        assertEquals(IntOffset(40, 0), floatingOffset(2f, -.5f, IntSize(360, 500), IntSize(320, 300)))
        assertEquals(IntOffset(0, 200), floatingOffset(-3f, 9f, IntSize(360, 500), IntSize(320, 300)))
        assertEquals(IntOffset(0, 0), floatingOffset(1f, 1f, IntSize(280, 200), IntSize(320, 300)))
        assertEquals(IntOffset(100, 150), floatingOffset(.5f, .5f, IntSize(500, 600), IntSize(300, 300)))
    }

    @Test fun position_is_relative_so_rotation_keeps_it_reachable() {
        assertEquals(IntOffset(40, 200), floatingOffset(1f, .5f, IntSize(360, 700), IntSize(320, 300)))
        assertEquals(IntOffset(380, 20), floatingOffset(1f, .5f, IntSize(700, 340), IntSize(320, 300)))
    }

    @Test fun drag_moves_in_fractions_and_never_leaves_zero_to_one() {
        assertEquals(.5f, dragFraction(.25f, 25f, 100), 1e-6f)
        assertEquals(1f, dragFraction(.9f, 500f, 100), 0f)
        assertEquals(0f, dragFraction(.1f, -500f, 100), 0f)
        assertEquals(.3f, dragFraction(.3f, 80f, 0), 0f)
        assertEquals(1f, dragFraction(7f, 10f, 0), 0f)
    }

    private fun frame(dark: Boolean, content: @Composable () -> Unit) {
        paparazzi.snapshot {
            OlenaTheme(darkTheme = dark) {
                Box(Modifier.fillMaxSize().background(OlenaTheme.colors.page)) { content() }
            }
        }
    }

    @Test fun window_light() = frame(false) { FocusFloatingWindow(pomodoro, 0, FocusActions(), 1f, 0f, { _, _ -> }, {}) }

    @Test fun window_dark() = frame(true) { FocusFloatingWindow(pomodoro, 0, FocusActions(), 1f, 0f, { _, _ -> }, {}) }

    @Test fun window_moved_to_bottom_left() = frame(false) { FocusFloatingWindow(pomodoro, 0, FocusActions(), 0f, 1f, { _, _ -> }, {}) }

    @Test fun screen_with_open_window_light() = frame(false) {
        Column(Modifier.statusBarsPadding()) { FocusWithFloatingWindow(pomodoro, 0, FocusActions(), animateEntrance = false, initiallyOpen = true) }
    }

    @Test fun screen_with_launcher_closed_dark() = frame(true) {
        Column(Modifier.statusBarsPadding()) { FocusWithFloatingWindow(pomodoro, 0, FocusActions(), animateEntrance = false) }
    }

    @Test fun timer_mode_has_no_launcher_or_window() = frame(false) {
        val timer = pomodoro.copy(mode = FocusMode.Timer)
        Column(Modifier.statusBarsPadding()) { FocusWithFloatingWindow(timer, 0, FocusActions(), animateEntrance = false, initiallyOpen = true) }
    }
}
