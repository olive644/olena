package olenastudy.app.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import java.time.Instant
import olenastudy.app.data.achievements.AchievementCollection
import olenastudy.app.ui.LocalHighlightSelections
import olenastudy.app.ui.OlenaTheme
import org.junit.Rule
import org.junit.Test

/** Referências image-3/4 do dono: 360dp; dados sintéticos, sem conta ou persistência. */
class AchievementGalleryReviewTest {
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(
        screenWidth = 720, screenHeight = 1600, xdpi = 320, ydpi = 320,
        density = Density.XHIGH, softButtons = false,
    ))
    private val timestamp = Instant.parse("2026-10-29T12:00:00Z").toEpochMilli()
    private val fixture = AchievementCollection(
        earned = listOf("rounds-50", "general-agenda", "days-7", "correct-1", "correct-10", "correct-50", "correct-100")
            .associateWith { timestamp },
        storedFavorites = listOf("rounds-50", "general-agenda", "days-7"),
    )

    private fun shot(selected: String?, dark: Boolean = false) = paparazzi.snapshot {
        OlenaTheme(darkTheme = dark, reduceMotion = true) {
            CompositionLocalProvider(LocalHighlightSelections provides false) {
                // Barras do sistema têm 29dp/15dp nas capturas720x1600 do dono.
                Box(Modifier.fillMaxSize().padding(top = 29.dp, bottom = 15.dp)) {
                    AchievementsContent(onDismiss = {}, collection = fixture,
                        onFavoritesChange = {}, initialSelected = selected)
                }
            }
        }
    }

    @Test fun gallery_three_favorites_selection_setting_off() = shot(null)
    @Test fun inspection_correct_100_selection_setting_off() = shot("correct-100")
    @Test fun inspection_correct_100_dark() = shot("correct-100", dark = true)
}
