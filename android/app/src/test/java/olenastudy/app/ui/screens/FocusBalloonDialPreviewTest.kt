package olenastudy.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.ScreenOrientation
import olenastudy.app.data.focus.FocusMode
import olenastudy.app.data.focus.FocusSnapshot
import olenastudy.app.domain.focus.Pomodoro
import olenastudy.app.domain.focus.PomodoroConfig
import olenastudy.app.domain.focus.StopwatchState
import olenastudy.app.ui.OlenaTheme
import org.junit.Rule
import org.junit.Test

/**
 * PRÉVIA ISOLADA (não é o balão de produção). Feedback do proprietário: "sem fundo no número" e "coloque a
 * minhoca também". Aqui o conjunto ORIGINAL do dial do Foco, transparente: tomate + minhoca + dígitos
 * (PaperDigits #292432) sem cartão, placa, borda nem etiqueta; o contador fica na posição original da
 * minhoca. Largura 80 dp como ponto de partida (o dial do app usa até 250 dp). Estágios 0, 4 e 7
 * (25:00, 12:30, 01:30) sobre app claro (em cima) e app escuro (embaixo), em paisagem para o último
 * estágio não ser comprimido. Nada daqui é usado pelo serviço, pelo BalloonContent nem pelo launcher.
 * Para renderizar: recordPaparazziDebug --tests "*FocusBalloonDialPreviewTest*".
 */
class FocusBalloonDialPreviewTest {
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(softButtons = false, orientation = ScreenOrientation.LANDSCAPE))

    private fun paused(remainingMs: Long) =
        FocusSnapshot(Pomodoro.initial().copy(remainingMs = remainingMs), PomodoroConfig(), FocusMode.Pomodoro, StopwatchState(), emptyList())

    private val moments = listOf(25 * 60_000L, 12 * 60_000L + 30_000L, 90_000L).map(::paused)

    @androidx.compose.runtime.Composable
    private fun ColumnScope.Band(background: Color) {
        Row(
            Modifier.fillMaxWidth().weight(1f).background(background).padding(8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            moments.forEach { snapshot ->
                // Sem Modifier.background/border: só o conjunto original, transparente.
                PomodoroDial(snapshot, 0, modifier = Modifier.width(80.dp), maxDialWidth = 80.dp, animated = false, darkDigits = false)
            }
        }
    }

    @Test fun preview_original_dial_80dp_light_and_dark_app() {
        paparazzi.snapshot {
            OlenaTheme(darkTheme = false) {
                Column(Modifier.fillMaxSize()) {
                    Band(Color(0xFFFFFFFF))
                    Band(Color(0xFF101014))
                }
            }
        }
    }
}
