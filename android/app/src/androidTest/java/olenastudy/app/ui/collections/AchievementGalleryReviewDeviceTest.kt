package olenastudy.app.ui.collections

import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import olenastudy.app.CollectionsTestActivity
import olenastudy.app.R
import olenastudy.app.data.achievements.AchievementCollection
import olenastudy.app.ui.LocalHighlightSelections
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.screens.AchievementsScreen
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Diálogo real e fixtures locais: o integrador executa no aparelho, sem alterar contas. */
@RunWith(AndroidJUnit4::class)
class AchievementGalleryReviewDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<CollectionsTestActivity>()
    private val fixture = AchievementCollection(
        earned = listOf("rounds-50", "general-agenda", "days-7", "correct-100").associateWith { 1_760_000_000_000L },
        storedFavorites = listOf("rounds-50", "general-agenda", "days-7"),
    )

    @Before fun keepScreenOn() {
        compose.activity.runOnUiThread {
            compose.activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    @Test fun gallery_names_and_remove_slot_callback() {
        var collection by mutableStateOf(fixture)
        compose.activity.runOnUiThread {
            compose.activity.setContent {
                OlenaTheme(darkTheme = false, reduceMotion = true) {
                    CompositionLocalProvider(LocalHighlightSelections provides false) {
                        AchievementsScreen(onDismiss = {}, collection = collection,
                            onFavoritesChange = { collection = collection.copy(storedFavorites = it) })
                    }
                }
            }
        }
        compose.onNodeWithText("Compromisso em dia").assertIsDisplayed()
        val remove = compose.activity.getString(R.string.achievements_remove_feature, "Compromisso em dia")
        compose.onNodeWithContentDescription(remove).performClick()
        compose.runOnIdle { assertEquals(listOf("rounds-50", "days-7"), collection.storedFavorites) }
    }

    @Test fun direct_inspection_tools_remain_visible_after_scrolling_tiers() {
        compose.activity.runOnUiThread {
            compose.activity.setContent {
                OlenaTheme(darkTheme = false, reduceMotion = true) {
                    CompositionLocalProvider(LocalHighlightSelections provides false) {
                        AchievementsScreen(onDismiss = {}, collection = fixture,
                            initialSelected = "correct-100", onFavoritesChange = {})
                    }
                }
            }
        }
        val close = compose.activity.getString(R.string.achievements_close_inspection)
        val share = compose.activity.getString(R.string.achievements_share)
        compose.onNodeWithContentDescription(close).assertIsDisplayed()
        compose.onNodeWithContentDescription(share).assertIsDisplayed()
        compose.onNodeWithTag("achievement-tier-correct-2500", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("achievement-tier-correct-100", useUnmergedTree = true).performScrollTo().assertIsSelected()
        compose.onNodeWithContentDescription(close).assertIsDisplayed()
        compose.onNodeWithContentDescription(share).assertIsDisplayed()
    }
}
