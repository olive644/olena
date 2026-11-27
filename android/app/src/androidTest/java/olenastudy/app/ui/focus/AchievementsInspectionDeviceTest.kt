package olenastudy.app.ui.focus

import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import olenastudy.app.MainActivity
import olenastudy.app.R
import olenastudy.app.data.achievements.AchievementTotals
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.screens.AchievementsContent
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Coleção isolada vazia: não altera favoritos ou progresso da pessoa. */
@RunWith(AndroidJUnit4::class)
class AchievementsInspectionDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun locked_inspection_returns_to_gallery_without_granting_achievement() {
        val first = requireNotNull(AchievementTotals.load(compose.activity)).achievements.first().id
        compose.activity.runOnUiThread {
            compose.activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            compose.activity.setContent {
                OlenaTheme(darkTheme = false, reduceMotion = true, highlightSelections = false) {
                    AchievementsContent(onDismiss = {}, initialSelected = first)
                }
            }
        }
        compose.onNodeWithText(compose.activity.getString(R.string.achievements_status_locked), substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(compose.activity.getString(R.string.achievements_favorite_add)).assertDoesNotExist()
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.achievements_back)).performClick()
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.profile_achievements)).assertIsDisplayed()
        compose.onNodeWithText(compose.activity.getString(R.string.achievements_no_collection)).assertIsDisplayed()
    }
}
