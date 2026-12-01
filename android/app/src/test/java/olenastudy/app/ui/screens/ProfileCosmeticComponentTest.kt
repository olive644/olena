package olenastudy.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import com.android.resources.ScreenOrientation
import olenastudy.app.domain.profile.ProfileLook
import olenastudy.app.ui.OlenaTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** Somente os componentes alterados; fixtures sem conta, serviço ou tela de perfil. */
@RunWith(Parameterized::class)
class ProfileCosmeticComponentTest(private val width: Int, private val dark: Boolean) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}dp_dark={1}")
        fun cases(): List<Array<Any>> = listOf(360, 840).flatMap { width ->
            listOf(false, true).map { arrayOf<Any>(width, it) }
        }
    }

    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(
        screenWidth = width * 2, screenHeight = 1200, density = Density.XHIGH,
        orientation = if (width > 600) ScreenOrientation.LANDSCAPE else ScreenOrientation.PORTRAIT,
        softButtons = false,
    ))

    private fun capture(id: String) {
        paparazzi.snapshot {
            OlenaTheme(darkTheme = dark, reduceMotion = true) {
                Column(Modifier.background(OlenaTheme.colors.surface)) {
                    // Capa totalmente recolhida, inclusive top=0, continua esticada.
                    Box(Modifier.fillMaxWidth().height(136.dp).profileBackground(id))
                    // Fundo abaixo da arte, sem repetir indevidamente.
                    Box(Modifier.fillMaxWidth().height(180.dp).profileBackground(id, topDp = 64f))
                    ProfileCosmeticPreview(ProfileLook(frameId = "pride", backgroundId = id), width <= 600)
                    // Amostra da opção conserva a repetição definida no CSS geral.
                    BackgroundSwatch(id)
                }
            }
        }
    }

    @Test fun night() = capture("night")
    @Test fun geometry() = capture("geometry")
    @Test fun trans() = capture("trans")
    @Test fun paper() = capture("paper")

    @Test fun customizer_covers() {
        paparazzi.snapshot {
            OlenaTheme(darkTheme = dark, reduceMotion = true) {
                // O conteudo nao depende do foco automatico da janela nativa entre classes.
                ProfileCustomizerContent(ProfileLook(frameId = "pride", backgroundId = "trans"), {}, {}, {}, startOnCovers = true)
            }
        }
    }
}
