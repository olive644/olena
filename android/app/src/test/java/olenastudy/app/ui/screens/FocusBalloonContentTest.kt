package olenastudy.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import olenastudy.app.data.focus.FocusMode
import olenastudy.app.data.focus.FocusSnapshot
import olenastudy.app.domain.focus.Pomodoro
import olenastudy.app.domain.focus.PomodoroConfig
import olenastudy.app.domain.focus.StopwatchState
import olenastudy.app.focus.BalloonContent
import olenastudy.app.ui.OlenaTheme
import org.junit.Rule
import org.junit.Test

/**
 * Balão = dial original do Foco, solto (tomate + minhoca + dígitos #292432, sem cartão nem fundo), 96 x 91 dp,
 * sobre um app claro e um escuro. A minhoca verde carrega os dígitos nos dois fundos. Capturas: recordPaparazziDebug.
 */
class FocusBalloonContentTest {
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(softButtons = false, screenHeight = 800))

    private val snapshot = FocusSnapshot(
        Pomodoro.initial().copy(remainingMs = 12 * 60_000L + 30_000L), PomodoroConfig(), FocusMode.Pomodoro, StopwatchState(), emptyList(),
    )

    private fun overApp(appBackground: Color) {
        paparazzi.snapshot {
            OlenaTheme(darkTheme = false) {
                Box(Modifier.fillMaxSize().background(appBackground), contentAlignment = Alignment.Center) { BalloonContent(snapshot, 0) }
            }
        }
    }

    @Test fun balloon_over_light_app() = overApp(Color(0xFFFFFFFF))

    @Test fun balloon_over_dark_app() = overApp(Color(0xFF101014))
}
