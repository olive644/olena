package olenastudy.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import com.android.resources.ScreenOrientation
import app.cash.paparazzi.Paparazzi
import olenastudy.app.R
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.PaperDigits
import org.junit.Rule
import org.junit.Test

/**
 * PRÉVIA ISOLADA (não é o balão de produção): "tomate solto, sem fundo", com o contador numa pequena
 * etiqueta junto dele, sem controles. Mesma escala do balão (dp reais), sobre app claro (em cima) e app
 * escuro (embaixo), no início, no meio e no fim do Pomodoro. Nada aqui é usado pelo serviço, pelo
 * BalloonContent nem pelo launcher: serve só para acertar tamanho e posição com o proprietário.
 *
 * Duas posições da etiqueta para comparar: embaixo (sobrepondo a base do tomate) e à direita.
 * Para renderizar: recordPaparazziDebug --tests "*FocusBalloonPreviewTest*".
 */
class FocusBalloonPreviewTest {
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(softButtons = false, screenHeight = 680, orientation = ScreenOrientation.LANDSCAPE))

    private val tomatoStages = listOf(R.drawable.art_tomato_0, R.drawable.art_tomato_4, R.drawable.art_tomato_7)
    private val clocks = listOf("25:00", "12:30", "01:30")

    /** Etiqueta de papel: contraste próprio sobre qualquer app (face #fff9ef, dígitos #292432, borda fina). */
    @Composable
    private fun LabelChip(text: String, digitHeight: Dp = 14.dp) {
        Box(
            Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xFFFFF9EF))
                .border(BorderStroke(1.dp, Color(0xFF292432)), RoundedCornerShape(8.dp))
                .padding(horizontal = 7.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            PaperDigits(text, digitHeight = digitHeight, darkDigits = false)
        }
    }

    /** Tomate original (arte estática do estágio), sem cartão atrás. */
    @Composable
    private fun LooseTomato(res: Int, width: Dp) {
        Image(painterResource(res), null, Modifier.width(width).aspectRatio(454f / 430f))
    }

    @Composable
    private fun LabelBelow(res: Int, clock: String) {
        Box(Modifier.width(84.dp).height(90.dp), contentAlignment = Alignment.TopCenter) {
            LooseTomato(res, 80.dp)
            Box(Modifier.align(Alignment.BottomCenter).offset(y = 2.dp)) { LabelChip(clock) }
        }
    }

    @Composable
    private fun LabelRight(res: Int, clock: String) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            LooseTomato(res, 64.dp)
            LabelChip(clock, digitHeight = 12.dp)
        }
    }

    @Composable
    private fun ColumnScope.Band(background: Color, content: @Composable (Int) -> Unit) {
        Row(
            Modifier.fillMaxWidth().weight(1f).background(background).padding(8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tomatoStages.indices.forEach { index -> content(index) }
        }
    }

    private fun preview(content: @Composable (Int) -> Unit) {
        paparazzi.snapshot {
            OlenaTheme(darkTheme = false) {
                Column(Modifier.fillMaxSize()) {
                    // App claro (em cima) e app escuro (embaixo): o tomate e a etiqueta têm de aparecer nos dois.
                    Band(Color(0xFFFFFFFF), content)
                    Band(Color(0xFF101014), content)
                }
            }
        }
    }

    @Test fun preview_label_below_light_and_dark_app() = preview { LabelBelow(tomatoStages[it], clocks[it]) }

    @Test fun preview_label_right_light_and_dark_app() = preview { LabelRight(tomatoStages[it], clocks[it]) }
}
