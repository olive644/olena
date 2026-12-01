package olenastudy.app.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import olenastudy.app.data.achievements.AchievementCollection
import olenastudy.app.data.arcana.ArcanaCollection
import olenastudy.app.data.settings.ThemeMode
import olenastudy.app.domain.profile.ProfileInfo
import olenastudy.app.domain.profile.ProfileLook
import olenastudy.app.ui.OlenaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** Production ProfileScreen, synthetic data, no account runtime, network, or account writes.
 * Confirmed account labels are intentionally absent here; the compact-label fixture covers them.
 */
@RunWith(Parameterized::class)
class ProfileHeaderCompositionTest(private val dark: Boolean, private val scale: Float) {
    companion object {
        @JvmStatic @Parameterized.Parameters(name = "dark={0}_font={1}")
        fun scenarios() = listOf(false, true).flatMap { dark -> listOf(1f, 2f).map { arrayOf<Any>(dark, it) } }
    }
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(
        screenWidth = 720, screenHeight = 1600, density = com.android.resources.Density.XHIGH,
        xdpi = 320, ydpi = 320, softButtons = false,
    ))
    private fun render(initialScroll: Int) {
        var width = 0
        paparazzi.snapshot {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, scale)) {
                OlenaTheme(darkTheme = dark, reduceMotion = false, highlightSelections = false) {
                    Box(Modifier.fillMaxSize().onGloballyPositioned { width = it.size.width }) {
                        val cards = listOf("major-17", "major-19", "wands-03")
                        val earned = listOf("rounds-50", "general-agenda", "days-7")
                        ProfileScreen(ThemeMode.System,
                            look = ProfileLook(avatarId = "jairo", frameId = "nonbinary"),
                            info = ProfileInfo(name = "oliver", username = "oliver644"),
                            achievementTotal = 187,
                            achievementCollection = AchievementCollection(earned = earned.associateWith { 1760000000000L }, storedFavorites = earned),
                            arcanaCollection = ArcanaCollection(earned = cards.associateWith { 1760000000000L }, storedFavorites = cards),
                            scrollState = rememberScrollState(initialScroll),
                        )
                    }
                }
            }
        }
        assertEquals("360dp actual viewport", 720, width)
    }
    @Test fun expanded() = render(0)
    @Test fun partial_scroll() = render(40)
    @Test fun collapsed() = render(100000)
}
