package olenastudy.app.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import olenastudy.app.data.account.*
import olenastudy.app.ui.OlenaTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** Dados sintéticos. Exercita os mesmos componentes usados pela visita real, sem rede. */
@RunWith(Parameterized::class)
class PublicProfileVisitParityTest(private val width: Int, private val dark: Boolean, private val scale: Float) {
    companion object {
        @JvmStatic @Parameterized.Parameters(name = "width={0}_dark={1}_font={2}")
        fun scenarios(): List<Array<Any>> = listOf(360, 840).flatMap { width ->
            listOf(false, true).flatMap { dark -> listOf(1f, 2f).map { arrayOf<Any>(width, dark, it) } }
        }
    }
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(
        screenWidth = width * 2, screenHeight = 1600, density = com.android.resources.Density.XHIGH,
        xdpi = 320, ydpi = 320, softButtons = false))
    private val person = SocialProfileData("ana.exemplo", "Ana Exemplo", "anonha", 1, 0, false, true, true,
        achievements = listOf("days-7", "general-agenda", "rounds-50"),
        achievementFavorites = listOf("days-7", "general-agenda", "rounds-50"),
        cardFavorites = listOf("major-05", "major-06", "major-12"), level = 6, coverId = "pride",
        details = SocialProfileDetails(6, "pride", "night", SocialProfileStreaks(3, 2, 1), updatedAt = 1000))
    private fun render(bottom: Boolean) = paparazzi.snapshot {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, scale)) {
            OlenaTheme(darkTheme = dark, reduceMotion = true) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    PublicVisitSurface({}, {}, rememberScrollState(if (bottom) 100_000 else 0)) {
                        PublicProfileVisitContent(person, {}, {}, {}, {}, now = 1001)
                    }
                }
            }
        }
    }
    @Test fun profile_top() = render(false)
    @Test fun profile_bottom() = render(true)
    @Test fun block_modal() = safety(ProfileSafetyMode.Block)
    @Test fun report_modal() = safety(ProfileSafetyMode.Report)
    private fun safety(mode: ProfileSafetyMode) = paparazzi.snapshot {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, scale)) {
            OlenaTheme(darkTheme = dark, reduceMotion = true) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    ProfileSafetyContent(mode, "pessoa.exemplo", {}, {}, reason = "Motivo de exemplo")
                }
            }
        }
    }
}
