package olenastudy.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import olenastudy.app.data.achievements.AchievementCollection
import olenastudy.app.data.arcana.ArcanaCollection
import olenastudy.app.ui.OlenaTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** Dados sinteticos equivalentes aos tres destaques da referencia do dono.
 * Capturas de auditoria, nao prova de equivalencia com web nem de toque.
 */
@RunWith(Parameterized::class)
class CollectionsFlowAuditScreenshotTest(private val dark: Boolean, private val scale: Float) {
    companion object {
        @JvmStatic @Parameterized.Parameters(name = "360dp_dark={0}_font={1}")
        fun scenarios(): List<Array<Any>> = listOf(false, true).flatMap { dark ->
            listOf(1f, 2f).map { arrayOf<Any>(dark, it) }
        }
    }
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(
        screenWidth = 1080, screenHeight = 2340, density = com.android.resources.Density.XXHIGH,
        xdpi = 480, ydpi = 480, softButtons = false,
    ))
    private val cards = listOf("major-17", "major-19", "wands-03")
    private val badges = listOf("rounds-50", "general-agenda", "days-7")
    private val arcana = ArcanaCollection(cards.associateWith { 1_760_000_000_000L }, cards)
    private val achievements = AchievementCollection(
        earned = badges.associateWith { 1_760_000_000_000L }, storedFavorites = badges,
    )

    private fun render(content: @androidx.compose.runtime.Composable () -> Unit) = paparazzi.snapshot {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, scale)) {
            OlenaTheme(darkTheme = dark, reduceMotion = true, highlightSelections = true) {
                Box(Modifier.fillMaxSize().background(OlenaTheme.colors.page)) { content() }
            }
        }
    }
    @Test fun arcana_gallery() = render {
        ArcanaContent(onDismiss = {}, collection = arcana, onFavoritesChange = {})
    }
    @Test fun arcana_inspection() = render {
        ArcanaContent(onDismiss = {}, collection = arcana, onFavoritesChange = {}, initialSelected = cards.last())
    }
    @Test fun achievements_gallery() = render {
        AchievementsContent(onDismiss = {}, collection = achievements, onFavoritesChange = {})
    }
    @Test fun achievements_inspection() = render {
        AchievementsContent(onDismiss = {}, collection = achievements, onFavoritesChange = {}, initialSelected = badges[1])
    }
}
