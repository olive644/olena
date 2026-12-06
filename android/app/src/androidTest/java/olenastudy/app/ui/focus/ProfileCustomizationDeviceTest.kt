package olenastudy.app.ui.focus

import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import olenastudy.app.MainActivity
import olenastudy.app.R
import olenastudy.app.data.settings.ThemeMode
import olenastudy.app.domain.profile.ProfileLook
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.screens.ProfileScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Altera só o estado desta composição, nunca as escolhas salvas da pessoa. */
@RunWith(AndroidJUnit4::class)
class ProfileCustomizationDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    @Test fun selection_is_saved_only_after_confirmation() {
        val look = mutableStateOf(ProfileLook())
        var saves = 0
        compose.activity.runOnUiThread {
            compose.activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            compose.activity.setContent {
                OlenaTheme(darkTheme = false, reduceMotion = true, highlightSelections = false) {
                    ProfileScreen(ThemeMode.System, look = look.value, onLookChange = { look.value = it; saves++ })
                }
            }
        }
        compose.onNodeWithContentDescription("Seu avatar").performClick()
        // Os personagens antigos saíram; a escolha conferida agora é um header.
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.profile_tab_headers)).performClick()
        compose.onNodeWithText("Bosque").performClick()
        compose.runOnIdle { assertEquals(ProfileLook(), look.value); assertEquals(0, saves) }
        compose.onNodeWithText(compose.activity.getString(R.string.agenda_cancel)).performClick()
        compose.runOnIdle { assertEquals(ProfileLook(), look.value); assertEquals(0, saves) }
        compose.onNodeWithContentDescription("Seu avatar").performClick()
        // Os personagens antigos saíram; a escolha conferida agora é um header.
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.profile_tab_headers)).performClick()
        compose.onNodeWithText("Bosque").performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.profile_use_character)).performClick()
        compose.runOnIdle { assertEquals("forest", look.value.coverId); assertEquals(1, saves) }
        compose.onNodeWithText(compose.activity.getString(R.string.profile_customize_title)).assertDoesNotExist()
    }
}
