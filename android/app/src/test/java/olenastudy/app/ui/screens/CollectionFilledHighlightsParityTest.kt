package olenastudy.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import olenastudy.app.data.achievements.AchievementCollection
import olenastudy.app.data.arcana.ArcanaCollection
import olenastudy.app.ui.OlenaTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** Rows isolados, sem padding externo: dados sintéticos equivalentes a 1000117880.jpg.
 * Não reproduz cabeçalhos, espaçamento entre seções nem wrapper do ProfileScreen.
 */
@RunWith(Parameterized::class)
class CollectionFilledHighlightsParityTest(
    private val width: Int,
    private val dark: Boolean,
    private val fontScale: Float,
) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "width={0}_dark={1}_font={2}")
        fun scenarios(): List<Array<Any>> = listOf(360, 411, 840).flatMap { width ->
            listOf(false, true).flatMap { dark ->
                listOf(1f, 2f).map { scale -> arrayOf<Any>(width, dark, scale) }
            }
        }
    }

    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(
        screenWidth = width * 2, screenHeight = 2400,
        density = com.android.resources.Density.XHIGH,
        xdpi = 320, ydpi = 320, softButtons = false,
    ))

    @Test fun three_owned_favorites_with_names() {
        val cards = listOf("major-17", "major-19", "wands-03")
        val achievements = listOf("rounds-50", "general-agenda", "days-7")
        val earnedAt = 1_760_000_000_000L
        paparazzi.snapshot {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                OlenaTheme(darkTheme = dark, reduceMotion = true) {
                    Column(
                        Modifier.fillMaxSize().background(OlenaTheme.colors.page),
                        verticalArrangement = Arrangement.spacedBy(24.dp),
                    ) {
                        AchievementHighlightsRow(
                            collection = AchievementCollection(
                                earned = achievements.associateWith { earnedAt },
                                storedFavorites = achievements,
                            ),
                            onInspect = {}, onChooseEmpty = {},
                        )
                        ArcanaHighlightsRow(
                            collection = ArcanaCollection(
                                earned = cards.associateWith { earnedAt }, storedFavorites = cards,
                            ),
                            onInspect = {}, onChooseEmpty = {},
                        )
                    }
                }
            }
        }
    }
}
