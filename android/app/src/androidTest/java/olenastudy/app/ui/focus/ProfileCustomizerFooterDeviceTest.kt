package olenastudy.app.ui.focus

import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import olenastudy.app.CollectionsTestActivity
import olenastudy.app.R
import olenastudy.app.domain.profile.ProfileLook
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.screens.ProfileAvatarDialog
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Fixtures em memória; não lê nem altera conta, preferências ou rede. Sem avatar montado fornecido, a tela de
 * personalização abre em Header (o seletor de personagens prontos saiu), então a opção rolada é um header do fim da lista.
 */
@RunWith(AndroidJUnit4::class)
class ProfileCustomizerFooterDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<CollectionsTestActivity>()
    private val visible = mutableStateOf(true)
    private var saved: ProfileLook? = null
    private var saves = 0
    private var dismisses = 0

    private fun content(dark: Boolean, fontScale: Float = 1f) {
        compose.activity.runOnUiThread {
            compose.activity.setContent {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                    OlenaTheme(darkTheme = dark, reduceMotion = true) {
                        if (visible.value) ProfileAvatarDialog(ProfileLook(),
                            onDismiss = { dismisses++; visible.value = false },
                            onSave = { saved = it; saves++; visible.value = false })
                    }
                }
            }
        }
    }

    private fun largeFontFooter(dark: Boolean) {
        content(dark = dark, fontScale = 2f)
        compose.onNodeWithTag("profile-cosmetic-options")
            .performScrollToNode(hasContentDescription("Intersexo"))
        compose.onNodeWithContentDescription("Intersexo").assertIsDisplayed()
        compose.onNodeWithText(compose.activity.getString(R.string.profile_use_character)).assertIsDisplayed()
        compose.onNodeWithText(compose.activity.getString(R.string.agenda_cancel)).assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, saves); assertEquals(null, saved) }
    }

    @Test fun footer_is_reachable_with_double_font_light() = largeFontFooter(dark = false)
    @Test fun footer_is_reachable_with_double_font_dark() = largeFontFooter(dark = true)

    @Test fun scroll_preserves_footer_and_save_uses_selected_cover() {
        content(dark = true)
        val footer = compose.onNodeWithTag("profile-cosmetic-footer")
        footer.assertIsDisplayed()
        val initialBounds = footer.fetchSemanticsNode().boundsInRoot
        compose.onNodeWithTag("profile-cosmetic-options")
            .performScrollToNode(hasContentDescription("Intersexo"))
        footer.assertIsDisplayed()
        assertEquals(initialBounds, footer.fetchSemanticsNode().boundsInRoot)
        compose.onNodeWithContentDescription("Intersexo").performClick()
        compose.runOnIdle { assertEquals(0, saves); assertEquals(null, saved) }
        compose.onNodeWithText(compose.activity.getString(R.string.profile_use_character)).assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(1, saves); assertEquals("intersex", saved?.coverId); assertEquals(0, dismisses) }
        footer.assertDoesNotExist()
    }

    @Test fun cancel_after_scrolling_never_calls_save() {
        content(dark = false)
        compose.onNodeWithTag("profile-cosmetic-options")
            .performScrollToNode(hasContentDescription("Intersexo"))
        compose.onNodeWithContentDescription("Intersexo").performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.agenda_cancel)).assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(0, saves); assertEquals(null, saved); assertEquals(1, dismisses) }
        compose.onNodeWithTag("profile-cosmetic-footer").assertDoesNotExist()
    }
}
