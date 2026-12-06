package olenastudy.app.ui.focus

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import olenastudy.app.CollectionsTestActivity
import olenastudy.app.R
import olenastudy.app.domain.profile.ProfileLook
import olenastudy.app.domain.profile.ProfileShare
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.screens.ProfileCustomizerContent
import olenastudy.app.ui.screens.ShareCardContent
import olenastudy.app.ui.screens.SocialDialogSurface
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Fonte de 200%, com dados explicitamente de exemplo e sem envio ou salvamento. */
@RunWith(AndroidJUnit4::class)
class ProfileLargeFontReviewDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<CollectionsTestActivity>()

    private fun content(dark: Boolean, body: @Composable () -> Unit) {
        compose.activity.runOnUiThread {
            compose.activity.setContent {
                val density = LocalDensity.current.density
                CompositionLocalProvider(LocalDensity provides Density(density, 2f)) {
                    OlenaTheme(darkTheme = dark, reduceMotion = true) {
                        Box(Modifier.widthIn(max = 360.dp).fillMaxSize()) { body() }
                    }
                }
            }
        }
    }

    private fun assertTextFits(text: String) {
        val results = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(text, useUnmergedTree = true).assertIsDisplayed()
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { action ->
                assertTrue(action(results))
            }
        assertTrue("Texto sem resultado de layout", results.isNotEmpty())
        results.forEach { assertFalse("Texto cortado: $text", it.hasVisualOverflow) }
    }

    private fun customizer(dark: Boolean) {
        content(dark) { ProfileCustomizerContent(ProfileLook(), {}, {}, {}) }
        assertTextFits(compose.activity.getString(R.string.profile_customize_title))
    }

    private fun share(dark: Boolean) {
        content(dark) {
            SocialDialogSurface("Compartilhar perfil de exemplo", "Fechar", {}) {
                ShareCardContent("Nome de exemplo para conferir quebra de linha com fonte ampliada", "",
                    ProfileLook(frameId = "pride", backgroundId = "trans"), ProfileShare.BASE_URL,
                    null, {}, {})
            }
        }
        // A marca é desenhada em letras de papel; o texto fica no nome acessível e precisa caber inteiro no cartão.
        compose.onNodeWithTag("share-brand").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(compose.activity.getString(R.string.share_save_short))
            .performScrollTo().assertIsDisplayed()
    }

    @Test fun customizer_large_font_light() = customizer(false)
    @Test fun customizer_large_font_dark() = customizer(true)
    @Test fun share_large_font_light() = share(false)
    @Test fun share_large_font_dark() = share(true)
}
