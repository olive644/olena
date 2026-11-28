package olenastudy.app.ui.collections

import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.ext.junit.runners.AndroidJUnit4
import olenastudy.app.CollectionsTestActivity
import olenastudy.app.R
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.screens.ArcanaContent
import olenastudy.app.ui.screens.STAGE_TAG
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Separa o alvo semântico do detector real. Sem conta, concessão ou persistência. */
@RunWith(AndroidJUnit4::class)
class ArcanaStageTargetDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<CollectionsTestActivity>()
    @Before fun openInspection() {
        compose.activity.runOnUiThread {
            compose.activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            compose.activity.setContent {
                OlenaTheme(darkTheme = false, reduceMotion = true) {
                    ArcanaContent(onDismiss = {}, initialSelected = "major-01")
                }
            }
        }
    }

    @Test fun description_and_tag_are_the_same_input_surface() {
        val label = compose.activity.getString(R.string.arcana_stage_label)
        val raw = compose.onNodeWithTag(STAGE_TAG, useUnmergedTree = true).assertIsDisplayed().fetchSemanticsNode()
        val merged = compose.onNodeWithContentDescription(label).assertIsDisplayed().fetchSemanticsNode()
        assertEquals("Alvo pelo rótulo=${merged.id}:${merged.boundsInRoot}; palco=${raw.id}:${raw.boundsInRoot}", raw.id, merged.id)
    }

    @Test fun raw_stage_receives_150px_drag_and_recenter() {
        val stage = compose.onNodeWithTag(STAGE_TAG, useUnmergedTree = true).assertIsDisplayed()
        val rect = stage.fetchSemanticsNode().boundsInRoot
        assertTrue("O palco deve comportar o gesto: $rect", rect.width > 150f && rect.height > 0f)
        fun state() = stage.fetchSemanticsNode().config[SemanticsProperties.StateDescription]
        val before = state()
        stage.performTouchInput { swipe(center + Offset(75f, 0f), center - Offset(75f, 0f), 500) }
        compose.waitForIdle()
        assertNotEquals("Gesto no palco exato não alterou ângulo; bounds iniciais=$rect", before, state())
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.arcana_recenter)).performClick()
        compose.waitForIdle()
        assertEquals(before, state())
    }
}
