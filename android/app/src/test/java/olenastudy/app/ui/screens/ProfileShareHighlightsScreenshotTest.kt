package olenastudy.app.ui.screens

import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import olenastudy.app.data.achievements.AchievementCollection
import olenastudy.app.data.achievements.AchievementTotals
import olenastudy.app.data.arcana.ArcanaCatalog
import olenastudy.app.data.arcana.ArcanaCollection
import olenastudy.app.domain.profile.ProfileLook
import olenastudy.app.domain.profile.ProfileShare
import olenastudy.app.ui.OlenaTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** Explicit example fixtures, no account writes. Record baselines only in the coordinated validation round. */
@RunWith(Parameterized::class)
class ProfileShareHighlightsScreenshotTest(private val width: Int, private val dark: Boolean) {
    companion object {
        @JvmStatic @Parameterized.Parameters(name = "{0}dp_dark={1}")
        fun cases(): List<Array<Any>> = listOf(360, 411).flatMap { width -> listOf(false, true).map { arrayOf<Any>(width, it) } }
    }
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(
        screenWidth = width * 2, screenHeight = 2240, density = Density.XHIGH, softButtons = false,
    ))

    @Test fun real_highlights_always_use_light_paper() {
        paparazzi.snapshot {
            OlenaTheme(darkTheme = dark) {
                val context = LocalContext.current
                val details = remember {
                    val cards = ArcanaCatalog.load(context).also { check(it.size == 78) }
                    val achievements = requireNotNull(AchievementTotals.load(context)).achievements
                    ProfileShareDetails.fromCollections(
                        ArcanaCollection(cards.take(3).associate { it.id to null }, cards.take(3).map { it.id }), cards,
                        AchievementCollection(achievements.take(3).associate { it.id to null }, storedFavorites = achievements.take(3).map { it.id }),
                        achievements, ProfileShareLabel.entries, level = 12,
                    )
                }
                ShareCardContent("Example fixture", "example.fixture", ProfileLook(frameId = "pride"),
                    ProfileShare.link("example.fixture"), null, {}, {}, {}, details = details)
            }
        }
    }
}
