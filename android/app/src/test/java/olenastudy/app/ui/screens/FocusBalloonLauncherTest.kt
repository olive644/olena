package olenastudy.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.Modifier
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import olenastudy.app.R
import olenastudy.app.data.focus.FocusMode
import olenastudy.app.data.focus.FocusSnapshot
import olenastudy.app.domain.focus.Pomodoro
import olenastudy.app.domain.focus.PomodoroConfig
import olenastudy.app.domain.focus.StopwatchState
import olenastudy.app.focus.BalloonStatus
import olenastudy.app.ui.OlenaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

/**
 * Balão do Pomodoro na tela do Foco: sem botão nem ícone (o balão liga ao iniciar/retomar a contagem), só a mensagem de
 * situação quando algo o impede ou o desfez. Capturas: recordPaparazziDebug.
 */
class FocusBalloonLauncherTest {
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(softButtons = false, screenHeight = 2340))

    private val pomodoro = FocusSnapshot(Pomodoro.initial(), PomodoroConfig(), FocusMode.Pomodoro, StopwatchState(), emptyList())

    @Test fun only_problem_states_have_a_message() {
        assertNull(balloonMessage(BalloonStatus.Off))
        assertNull(balloonMessage(BalloonStatus.On))
        assertNull(balloonMessage(BalloonStatus.AwaitingPermission))
        assertEquals(R.string.focus_balloon_denied, balloonMessage(BalloonStatus.Denied))
        assertEquals(R.string.focus_balloon_revoked, balloonMessage(BalloonStatus.Revoked))
        assertEquals(R.string.focus_balloon_unsupported, balloonMessage(BalloonStatus.Unsupported))
        assertEquals(R.string.focus_balloon_failed, balloonMessage(BalloonStatus.Failed))
    }

    private fun frame(dark: Boolean, snapshot: FocusSnapshot, message: Int?) {
        paparazzi.snapshot {
            OlenaTheme(darkTheme = dark) {
                Box(Modifier.fillMaxSize().background(OlenaTheme.colors.page)) {
                    Column(Modifier.statusBarsPadding()) { FocusContent(snapshot, 0, FocusActions(), animateEntrance = false, balloonMessage = message) }
                }
            }
        }
    }

    // Sem o ícone expandir/recolher: o Pomodoro termina nos controles, igual ao FocusScreenshotTest.
    @Test fun pomodoro_has_no_balloon_button_light() = frame(false, pomodoro, null)

    @Test fun pomodoro_has_no_balloon_button_dark() = frame(true, pomodoro, null)

    @Test fun launcher_denied_message_light() = frame(false, pomodoro, R.string.focus_balloon_denied)

    @Test fun timer_mode_has_no_launcher() = frame(false, pomodoro.copy(mode = FocusMode.Timer), null)
}
