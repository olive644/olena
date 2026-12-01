package olenastudy.app.ui.collections

import androidx.activity.compose.setContent
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import olenastudy.app.CollectionsTestActivity
import olenastudy.app.R
import olenastudy.app.data.achievements.AchievementCollection
import olenastudy.app.data.achievements.AchievementTotals
import olenastudy.app.data.arcana.ArcanaCollection
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.screens.AchievementsScreen
import olenastudy.app.ui.screens.ArcanaScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Toques no centro real dos controles, em Dialogs de produÃ§Ã£o e fixtures sem conta. */
@RunWith(AndroidJUnit4::class)
class CollectionControlsTouchDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<CollectionsTestActivity>()
    private fun label(id: Int) = compose.activity.getString(id)
    private fun touch(label: String) {
        compose.onNodeWithContentDescription(label).assertIsDisplayed().performTouchInput { click() }
        compose.waitForIdle()
    }
    private fun achievements(initial: String? = null, dark: Boolean = false): () -> List<String> {
        var favorites by mutableStateOf(listOf("rounds-50", "general-agenda", "days-7"))
        compose.activity.runOnUiThread {
            compose.activity.setContent {
                var open by androidx.compose.runtime.remember { mutableStateOf(true) }
                OlenaTheme(darkTheme = dark, reduceMotion = true) {
                    Text("fixture-host")
                    if (open) AchievementsScreen(
                        onDismiss = { open = false }, initialSelected = initial,
                        collection = AchievementCollection(
                            earned = listOf("rounds-50", "general-agenda", "days-7").associateWith { 1_760_000_000_000L },
                            storedFavorites = favorites,
                        ), onFavoritesChange = { favorites = it },
                    )
                }
            }
        }
        return { favorites }
    }
    private fun arcana(initial: String? = null, dark: Boolean = false): () -> List<String> {
        var favorites by mutableStateOf(listOf("major-01", "major-17", "major-19"))
        compose.activity.runOnUiThread {
            compose.activity.setContent {
                var open by androidx.compose.runtime.remember { mutableStateOf(true) }
                OlenaTheme(darkTheme = dark, reduceMotion = true) {
                    Text("fixture-host")
                    if (open) ArcanaScreen(
                        onDismiss = { open = false }, initialSelected = initial,
                        collection = ArcanaCollection(
                            earned = listOf("major-01", "major-17", "major-19").associateWith { 1_760_000_000_000L },
                            storedFavorites = favorites,
                        ), onFavoritesChange = { favorites = it },
                    )
                }
            }
        }
        return { favorites }
    }
    @Test fun achievement_gallery_header_x_dismisses_dialog() {
        achievements()
        touch(label(R.string.achievements_close_inspection))
        compose.onNodeWithContentDescription(label(R.string.achievements_close_inspection)).assertDoesNotExist()
    }
    @Test fun achievement_each_slot_x_removes_only_its_favorite() {
        val saved = achievements(dark = true)
        val catalog = AchievementTotals.load(compose.activity)!!.achievements
        for (id in listOf("rounds-50", "general-agenda", "days-7")) {
            val entry = catalog.first { it.id == id }
            val title = olenastudy.app.ui.screens.achievementTitle(entry)
            val description = compose.activity.getString(R.string.achievements_remove_feature, title)
            val before = saved()
            // Exatamente a tinta do X, nÃ£o o centro do slot nem a aÃ§Ã£o semÃ¢ntica.
            val buttons = compose.onAllNodesWithContentDescription(description)
            buttons[buttons.fetchSemanticsNodes().lastIndex].performTouchInput {
                click(Offset(width - 12.dp.toPx(), 12.dp.toPx()))
            }
            compose.waitForIdle()
            assertEquals(before - id, saved())
        }
    }
    @Test fun achievement_tabs_switch_and_inspection_controls_respond() {
        val saved = achievements()
        for (tab in listOf(R.string.achievements_tab_english, R.string.achievements_tab_general, R.string.achievements_tab_math)) {
            touch(label(tab))
            compose.onNodeWithContentDescription(label(tab)).assertIsSelected()
        }
        val entry = AchievementTotals.load(compose.activity)!!.achievements.first { it.id == "rounds-50" }
        compose.onNode(hasContentDescription(entry.name + " " + entry.target + ". " + label(R.string.achievements_status_earned), substring = true))
            .performTouchInput { click() }
        touch(label(R.string.achievements_favorite_remove))
        assertEquals(listOf("general-agenda", "days-7"), saved())
        touch(label(R.string.achievements_favorite_add))
        assertEquals(listOf("general-agenda", "days-7", "rounds-50"), saved())
        touch(label(R.string.achievements_share))
        touch(label(R.string.achievements_share_back))
        touch(label(R.string.achievements_close_inspection))
        compose.onNodeWithContentDescription(label(R.string.achievements_tab_math)).assertIsDisplayed()
    }
    @Test fun achievement_direct_inspection_x_dismisses_dialog() {
        achievements(initial = "rounds-50", dark = true)
        touch(label(R.string.achievements_close_inspection))
        compose.onNodeWithContentDescription(label(R.string.achievements_close_inspection)).assertDoesNotExist()
    }
    @Test fun achievement_highlight_name_wraps_only_between_words() {
        achievements()
        val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        compose.onNodeWithText("Compromisso em dia", useUnmergedTree = true)
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val layout = layouts.single()
        val text = layout.layoutInput.text.text
        for (line in 0 until layout.lineCount - 1) {
            val end = layout.getLineEnd(line, visibleEnd = true)
            org.junit.Assert.assertTrue("quebra dentro da palavra: ${text.take(end)}", end == text.length || text[end].isWhitespace())
        }
    }
    @Test fun arcana_gallery_header_x_dismisses_dialog() {
        arcana()
        touch("Fechar")
        compose.onNodeWithContentDescription("Fechar").assertDoesNotExist()
    }
    @Test fun arcana_inspection_favorite_share_back_and_x_respond() {
        val saved = arcana(initial = "major-01", dark = true)
        touch(label(R.string.arcana_favorite_remove))
        assertEquals(listOf("major-17", "major-19"), saved())
        touch(label(R.string.arcana_favorite_add))
        assertEquals(listOf("major-17", "major-19", "major-01"), saved())
        touch(label(R.string.arcana_share))
        touch(label(R.string.arcana_share_back))
        touch(label(R.string.arcana_back_collection))
        for (tab in listOf(R.string.arcana_tab_major, R.string.arcana_tab_minor,
            R.string.arcana_tab_wands, R.string.arcana_tab_cups, R.string.arcana_tab_swords,
            R.string.arcana_tab_pentacles, R.string.arcana_tab_all)) {
            touch(label(tab))
            compose.onNodeWithContentDescription(label(tab)).assertIsSelected()
        }
        touch("Fechar")
        compose.onNodeWithContentDescription("Fechar").assertDoesNotExist()
    }
    @Test fun arcana_inspection_header_x_dismisses_dialog() {
        arcana(initial = "major-01")
        touch("Fechar")
        compose.onNodeWithContentDescription("Fechar").assertDoesNotExist()
    }
    @Test fun arcana_highlight_card_opens_inspection_by_touch() {
        arcana()
        val card = olenastudy.app.data.arcana.ArcanaCatalog.load(compose.activity).first { it.id == "major-01" }
        compose.onAllNodesWithContentDescription(compose.activity.getString(R.string.arcana_inspect_card, card.name))[0]
            .performTouchInput { click() }
        compose.onNodeWithContentDescription(label(R.string.arcana_back_collection)).assertIsDisplayed()
        touch("Fechar")
        compose.onNodeWithContentDescription("Fechar").assertDoesNotExist()
    }
    @Test fun arcana_gallery_star_and_card_respond_to_touch() {
        val saved = arcana()
        compose.onAllNodesWithContentDescription(label(R.string.arcana_favorite_remove))[0]
            .performScrollTo().performTouchInput { click() }
        compose.runOnIdle { assertEquals(listOf("major-17", "major-19"), saved()) }
        compose.onNodeWithContentDescription(label(R.string.arcana_favorite_add))
            .performTouchInput { click() }
        compose.runOnIdle { assertEquals(listOf("major-17", "major-19", "major-01"), saved()) }
        val card = olenastudy.app.data.arcana.ArcanaCatalog.load(compose.activity).first { it.id == "major-01" }
        val cards = compose.onAllNodesWithContentDescription(compose.activity.getString(R.string.arcana_inspect_card, card.name))
        cards[cards.fetchSemanticsNodes().lastIndex].performScrollTo().performTouchInput { click() }
        compose.onNodeWithContentDescription(label(R.string.arcana_back_collection)).assertIsDisplayed()
    }
    @Test fun arcana_recenter_button_restores_dragged_stage_by_touch() {
        arcana(initial = "major-01")
        val stage = compose.onNodeWithTag(olenastudy.app.ui.screens.STAGE_TAG, useUnmergedTree = true)
        fun angle() = stage.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.StateDescription]
        val before = angle()
        stage.performTouchInput { swipe(center + Offset(75f, 0f), center - Offset(75f, 0f), 500) }
        compose.waitForIdle()
        org.junit.Assert.assertNotEquals(before, angle())
        compose.onNodeWithContentDescription(label(R.string.arcana_recenter)).performScrollTo().performTouchInput { click() }
        compose.waitForIdle()
        assertEquals(before, angle())
    }
    @Test fun achievement_tier_buttons_select_the_touched_stage() {
        achievements(initial = "rounds-50")
        for (id in listOf("rounds-1", "rounds-50")) {
            compose.onNodeWithTag("achievement-tier-$id").performScrollTo().performTouchInput { click() }
            compose.waitForIdle()
            compose.onNodeWithTag("achievement-tier-$id").assertIsSelected()
        }
    }
}
