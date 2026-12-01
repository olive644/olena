package olenastudy.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density as ComposeDensity
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import olenastudy.app.domain.profile.ProfileStreak
import olenastudy.app.domain.profile.StreakKind
import olenastudy.app.ui.OlenaTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** Componentes isolados. A janela Popup real é verificada no teste instrumentado. */
@RunWith(Parameterized::class)
class StreakVisualReviewScreenshotTest(private val width: Int, private val dark: Boolean, private val scale: Float) {
    companion object {
        @JvmStatic @Parameterized.Parameters(name = "{0}dp_dark={1}_font={2}")
        fun cases(): List<Array<Any>> = listOf(360, 411).flatMap { width ->
            listOf(false, true).flatMap { dark -> listOf(1f, 2f).map { arrayOf<Any>(width, dark, it) } }
        }
    }
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(
        screenWidth = width * 2, screenHeight = 1600, density = Density.XHIGH, softButtons = false))

    private fun render(group: Boolean, highlight: Boolean = false) = paparazzi.snapshot {
        val density = LocalDensity.current.density
        CompositionLocalProvider(LocalDensity provides ComposeDensity(density, scale)) {
            OlenaTheme(darkTheme = dark, reduceMotion = true, highlightSelections = highlight) {
                val items = if (group) StreakKind.entries.map { ProfileStreak(it, 60) }
                    else listOf(ProfileStreak(StreakKind.Timer, 60))
                Column(Modifier.fillMaxSize().background(OlenaTheme.colors.surface).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    ProfileStreakBadges(items)
                    ProfileStreakDetail(items, Modifier.width(if (group) 280.dp else 240.dp))
                    ProfileStreakBadges(listOf(ProfileStreak(StreakKind.Pomodoro, 1)))
                }
            }
        }
    }
    @Test fun group_detail_and_original_art() = render(group = true)
    @Test fun single_detail_and_original_art() = render(group = false)
    @Test fun group_detail_highlight_opt_in() = render(group = true, highlight = true)
}
