package olenastudy.app.ui.focus

import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import olenastudy.app.CollectionsTestActivity
import olenastudy.app.R
import olenastudy.app.domain.profile.ProfileInfo
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.screens.ProfileEditDialog
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Rascunhos de exemplo em memória; não muda o perfil da pessoa nem chama a rede. */
@RunWith(AndroidJUnit4::class)
class ProfileAccountEditorDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<CollectionsTestActivity>()
    private val sample = ProfileInfo(name = "Perfil de exemplo", username = "example")

    @Test fun signed_in_username_is_editable_and_sent_with_valid_draft() {
        var saved: ProfileInfo? = null
        compose.activity.runOnUiThread {
            compose.activity.setContent {
                OlenaTheme(darkTheme = false, reduceMotion = true) {
                    ProfileEditDialog(sample, {}, { saved = it }, authenticated = true)
                }
            }
        }
        compose.onNodeWithText("example").assertIsEnabled().performTextReplacement("next.example")
        compose.onNodeWithText(compose.activity.getString(R.string.profile_save)).performScrollTo().performClick()
        compose.runOnIdle { assertEquals("next.example", saved?.username) }
    }

    @Test fun saving_and_remote_error_keep_the_draft_visible() {
        var saves = 0
        var closes = 0
        compose.activity.runOnUiThread {
            compose.activity.setContent {
                OlenaTheme(darkTheme = true, reduceMotion = true) {
                    ProfileEditDialog(sample, { closes++ }, { saves++ }, authenticated = true, saving = true, saveError = "Conflito de exemplo")
                }
            }
        }
        compose.onNodeWithText("Conflito de exemplo").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(compose.activity.getString(R.string.profile_saving)).assertIsNotEnabled()
        compose.onNodeWithText(compose.activity.getString(R.string.agenda_cancel)).assertIsNotEnabled()
        compose.runOnIdle { assertEquals(0, saves); assertEquals(0, closes) }
    }
}
