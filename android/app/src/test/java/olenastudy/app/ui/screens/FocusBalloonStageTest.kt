package olenastudy.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import olenastudy.app.data.focus.FocusMode
import olenastudy.app.data.focus.FocusSnapshot
import olenastudy.app.domain.focus.Pomodoro
import olenastudy.app.domain.focus.PomodoroConfig
import olenastudy.app.domain.focus.StopwatchState
import olenastudy.app.focus.BalloonContent
import olenastudy.app.ui.OlenaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * B2: o balão usa arte estática por estágio (sem Rive, por desempenho) e tem de mostrar o MESMO estágio
 * do tomate que o app no início, no meio e no fim. Balão (esquerda) e dial do app (direita) com o mesmo
 * retrato lado a lado. Capturas: recordPaparazziDebug.
 */
class FocusBalloonStageTest {
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(softButtons = false, screenHeight = 800))

    /** Pomodoro pausado com [remainingMs] restantes (25 min no total), para fixar o estágio sem depender do relógio. */
    private fun paused(remainingMs: Long) =
        FocusSnapshot(Pomodoro.initial().copy(remainingMs = remainingMs), PomodoroConfig(), FocusMode.Pomodoro, StopwatchState(), emptyList())

    private val start = paused(25 * 60_000L)
    private val middle = paused(12 * 60_000L + 30_000L)
    private val end = paused(90_000L)

    @Test fun stages_at_start_middle_and_end_are_distinct_and_in_order() {
        fun stage(s: FocusSnapshot) = Pomodoro.tomatoStage(s.pomodoro.remainingAt(0).toDouble() / (s.pomodoro.durationMinutes * 60_000.0))
        assertEquals(0, stage(start))
        assertEquals(4, stage(middle))
        assertEquals(7, stage(end))
    }

    private fun sideBySide(snapshot: FocusSnapshot) {
        paparazzi.snapshot {
            OlenaTheme(darkTheme = false) {
                Row(
                    Modifier.fillMaxSize().background(Color(0xFFEFEAF7)).padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BalloonContent(snapshot, 0)
                    PomodoroDial(snapshot, 0, maxDialWidth = 250.dp, animated = false)
                }
            }
        }
    }

    @Test fun stage_start_balloon_vs_app() = sideBySide(start)

    @Test fun stage_middle_balloon_vs_app() = sideBySide(middle)

    @Test fun stage_end_balloon_vs_app() = sideBySide(end)
}
