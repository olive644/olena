package olenastudy.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import olenastudy.app.data.arcana.ArcanaCatalog
import olenastudy.app.ui.OlenaTheme
import org.junit.Rule
import org.junit.Test

class ArcanaInterpretationParityTest {
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(
        screenWidth = 1080, screenHeight = 2340, xdpi = 480, ydpi = 480, density = Density.XXHIGH, softButtons = false,
    ))
    private fun shot(dark: Boolean) = paparazzi.snapshot {
        OlenaTheme(darkTheme = dark, reduceMotion = true) {
            val card = ArcanaCatalog.load(LocalContext.current).first { it.id == "major-01" }
            val scroll = rememberScrollState(with(LocalDensity.current) { 480.dp.roundToPx() })
            Column(Modifier.fillMaxSize().background(OlenaTheme.colors.surface).verticalScroll(scroll).padding(17.dp)) {
                ArcanaInspection(card, owned = false, earnedAtMs = null)
            }
        }
    }
    @Test fun interpretacao_bloqueada_claro() = shot(false)
    @Test fun interpretacao_bloqueada_escuro() = shot(true)
}
