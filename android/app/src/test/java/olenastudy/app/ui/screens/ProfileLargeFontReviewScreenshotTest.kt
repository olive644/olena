package olenastudy.app.ui.screens

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density as ComposeDensity
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import com.android.resources.ScreenOrientation
import olenastudy.app.domain.profile.ProfileLook
import olenastudy.app.domain.profile.ProfileShare
import olenastudy.app.ui.OlenaTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** Novas provas de fonte ampliada, sem substituir os oráculos de fonte normal. */
@RunWith(Parameterized::class)
class ProfileLargeFontReviewScreenshotTest(private val width: Int, private val dark: Boolean) {
    companion object {
        @JvmStatic @Parameterized.Parameters(name = "{0}dp_dark={1}")
        fun cases(): List<Array<Any>> = listOf(360, 840).flatMap { width ->
            listOf(false, true).map { arrayOf<Any>(width, it) }
        }
    }
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(
        screenWidth = width * 2, screenHeight = 1600, density = Density.XHIGH,
        orientation = if (width > 600) ScreenOrientation.LANDSCAPE else ScreenOrientation.PORTRAIT,
        softButtons = false,
    ))

    @Test fun customizer_font_200_percent() = paparazzi.snapshot {
        val density = LocalDensity.current.density
        CompositionLocalProvider(LocalDensity provides ComposeDensity(density, 2f)) {
            OlenaTheme(darkTheme = dark, reduceMotion = true) {
                ProfileCustomizerContent(ProfileLook(frameId = "pride", backgroundId = "trans"), {}, {}, {})
            }
        }
    }

    @Test fun share_font_200_percent() = paparazzi.snapshot {
        val density = LocalDensity.current.density
        CompositionLocalProvider(LocalDensity provides ComposeDensity(density, 2f)) {
            OlenaTheme(darkTheme = dark, reduceMotion = true) {
                SocialDialogSurface("Compartilhar perfil de exemplo", "Fechar", {}) {
                    ShareCardContent("Nome de exemplo para conferir quebra de linha com fonte ampliada", "",
                        ProfileLook(frameId = "pride", backgroundId = "trans"), ProfileShare.BASE_URL,
                        null, {}, {}, {})
                }
            }
        }
    }
}
