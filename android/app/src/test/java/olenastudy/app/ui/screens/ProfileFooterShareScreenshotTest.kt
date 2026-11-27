package olenastudy.app.ui.screens

import androidx.compose.foundation.rememberScrollState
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

/** Componentes isolados com exemplos explicitamente sem conta. */
@RunWith(Parameterized::class)
class ProfileFooterShareScreenshotTest(private val width: Int, private val dark: Boolean) {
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

    private fun customizer(end: Boolean) {
        paparazzi.snapshot {
            OlenaTheme(darkTheme = dark, reduceMotion = true) {
                ProfileCustomizerContent(ProfileLook(frameId = "pride", backgroundId = "trans"), {}, {}, {},
                    scroll = rememberScrollState(if (end) Int.MAX_VALUE else 0))
            }
        }
    }
    @Test fun footer_initial() = customizer(false)
    @Test fun footer_scrolled() = customizer(true)

    private fun share(id: String) {
        paparazzi.snapshot {
            OlenaTheme(darkTheme = dark, reduceMotion = true) {
                ShareCardContent("Perfil de exemplo", "", ProfileLook(frameId = "pride", backgroundId = id),
                    olenastudy.app.domain.profile.ProfileShare.BASE_URL, null, {}, {}, {})
            }
        }
    }
    @Test fun share_trans() = share("trans")
    @Test fun share_night() = share("night")
    @Test fun share_geometry() = share("geometry")
    @Test fun share_paper() = share("paper")
}
