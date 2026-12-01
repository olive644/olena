package olenastudy.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import olenastudy.app.data.focus.FocusMode
import olenastudy.app.data.focus.FocusSnapshot
import olenastudy.app.domain.focus.Pomodoro
import olenastudy.app.domain.focus.FocusRecord
import olenastudy.app.domain.focus.PomodoroConfig
import olenastudy.app.domain.focus.StopwatchState
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.PageHeader
import olenastudy.app.ui.PaperNavigationBar
import olenastudy.app.ui.navigation.AppDestination
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class FocusTomatoWidthTest {
    @Test fun mobile_matches_final_web_cascade() {
        // Chromium, CSS reais: 199,21875px e 250,21875px (arredondamento subpixel).
        assertEquals(199.21875f, pomodoroScreenDialWidth(360), .1f)
        assertEquals(250.21875f, pomodoroScreenDialWidth(411), .1f)
        assertEquals(280f, pomodoroScreenDialWidth(899), .01f)
        assertEquals(250f, pomodoroScreenDialWidth(900), .01f)
    }
}

/** Matriz mobile com header e navegação, sem runtime, rede ou escrita na conta. */
abstract class FocusMobileParity(private val width: Int, private val dark: Boolean) {
    @get:Rule val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5.copy(
            screenWidth = width * 2, screenHeight = 1600,
            density = Density.XHIGH, softButtons = false,
        ),
    )
    protected val now = 1_000_000L

    protected fun frame(name: String, snapshot: FocusSnapshot) {
        paparazzi.snapshot(name = name) {
            OlenaTheme(darkTheme = dark, reduceMotion = true) {
                Column(Modifier.fillMaxSize().background(OlenaTheme.colors.page)) {
                    PageHeader(Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                    Column(Modifier.weight(1f)) {
                        FocusContent(snapshot, now, FocusActions(), animateEntrance = false)
                    }
                    PaperNavigationBar(current = AppDestination.Focus, onSelect = {})
                }
            }
        }
    }

    @Test fun pomodoro_original_art() {
        val initial = Pomodoro.initial()
        val snapshot = FocusSnapshot(initial, PomodoroConfig(), FocusMode.Pomodoro, StopwatchState(), emptyList())
        frame("initial", snapshot)
        frame("middle", snapshot.copy(pomodoro = initial.copy(running = true, deadlineMs = now + 750_000, remainingMs = 750_000)))
    }

    @Test fun stopwatch_finish_remains_visible() {
        val initial = FocusSnapshot(Pomodoro.initial(), PomodoroConfig(), FocusMode.Timer, StopwatchState(), emptyList())
        frame("stopped", initial)
        frame("running", initial.copy(stopwatch = StopwatchState(running = true, startedAtMs = now, accumulatedMs = 30_000)))
        frame("paused", initial.copy(stopwatch = StopwatchState(accumulatedMs = 30_000)))
        frame("progress", initial.copy(stopwatch = StopwatchState(accumulatedMs = 60_000), records = listOf(FocusRecord(now - 60_000, 45, "timer"))))
    }

}

class FocusMobile360LightTest : FocusMobileParity(360, false)
class FocusMobile360DarkTest : FocusMobileParity(360, true)
class FocusMobile411LightTest : FocusMobileParity(411, false)
class FocusMobile411DarkTest : FocusMobileParity(411, true)
