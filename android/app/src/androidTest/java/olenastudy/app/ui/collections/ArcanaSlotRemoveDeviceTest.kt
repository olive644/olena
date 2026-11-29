package olenastudy.app.ui.collections

import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.test.ext.junit.runners.AndroidJUnit4
import olenastudy.app.CollectionsTestActivity
import olenastudy.app.data.arcana.ArcanaCollection
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.screens.ArcanaContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** X de cada carta dos destaques (.arcana-feature-remove da web) e X de fechar, com toque real. Dados só em memória. */
@RunWith(AndroidJUnit4::class)
class ArcanaSlotRemoveDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<CollectionsTestActivity>()
    private val ids = listOf("major-17", "major-19", "wands-03")
    private val collection = ArcanaCollection(earned = ids.associateWith { 1_760_000_000_000L }, storedFavorites = ids)
    private var saved: List<String>? = null
    private var dismissed = 0

    private fun open() {
        compose.activity.runOnUiThread {
            compose.activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            compose.activity.setContent {
                OlenaTheme(darkTheme = false, reduceMotion = true) {
                    ArcanaContent(onDismiss = { dismissed++ }, collection = collection, onFavoritesChange = { saved = it })
                }
            }
        }
    }

    @Test fun each_highlight_card_has_a_touchable_remove_x() {
        open()
        for (index in 0..2) compose.onNodeWithTag("arcana-slot-remove-$index", useUnmergedTree = true).assertIsDisplayed()
        val bounds = compose.onNodeWithTag("arcana-slot-remove-0", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue("alvo de 44 dp: $bounds", bounds.width > 100f && bounds.height > 100f)
        compose.onNodeWithTag("arcana-slot-remove-1", useUnmergedTree = true).performTouchInput { click(center) }
        compose.waitForIdle()
        assertEquals(listOf("major-17", "wands-03"), saved)
    }

    @Test fun close_x_closes_with_a_real_touch_at_its_center() {
        open()
        compose.onNodeWithContentDescription("Fechar").assertIsDisplayed().performTouchInput { click(center) }
        compose.waitForIdle()
        assertEquals(1, dismissed)
    }
}
