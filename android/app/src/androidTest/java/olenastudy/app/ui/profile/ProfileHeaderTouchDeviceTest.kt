package olenastudy.app.ui.profile

import olenastudy.app.CollectionsTestActivity
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.unit.Density
import olenastudy.app.data.settings.ThemeMode
import olenastudy.app.domain.profile.ProfileInfo
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.screens.ProfileScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Existing debug fixture activity, no MainActivity/AccountRuntime requested by this test.
 * These tests prove fixture hit areas only when actually executed on the device.
 */
@RunWith(AndroidJUnit4::class)
class ProfileHeaderTouchDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<CollectionsTestActivity>()
    private var settings = 0
    private fun render(dark: Boolean, scale: Float, scroll: Int = 0) {
        compose.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, scale)) {
                OlenaTheme(darkTheme = dark) {
                    ProfileScreen(ThemeMode.System, info = ProfileInfo(name = "Perfil de teste", username = "exemplo"),
                        onOpenSettings = { settings++ }, scrollState = rememberScrollState(scroll))
                }
            }
        }
    }
    @Test fun expanded_settings_center_touch() {
        render(false, 1f)
        compose.onNodeWithContentDescription("Configurações").performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(1, settings) }
    }
    @Test fun collapsed_double_font_settings_center_touch() {
        render(true, 2f, 100000)
        compose.onNodeWithContentDescription("Configurações").performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(1, settings) }
    }
    @Test fun expanded_edit_center_touch_opens_dialog_without_saving() {
        render(false, 1f)
        compose.onNodeWithContentDescription("Editar perfil").performTouchInput { click(center) }
        compose.onNodeWithText("Editar perfil").assertIsDisplayed()
    }
}
