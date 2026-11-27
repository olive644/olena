package olenastudy.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import olenastudy.app.data.settings.ThemeMode
import olenastudy.app.domain.profile.ProfileInfo
import olenastudy.app.domain.profile.ProfileLook
import olenastudy.app.ui.LocalHighlightSelections
import olenastudy.app.ui.OlenaTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** Fixtures de exemplo, sem rede ou dados de conta. Requer revisão dos goldens na integração. */
@RunWith(Parameterized::class)
class ProfileVisualParityTest(private val width: Int, private val dark: Boolean) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}dp_dark={1}")
        fun viewports(): List<Array<Any>> = listOf(360, 411, 840).flatMap { width ->
            listOf(false, true).map { dark -> arrayOf<Any>(width, dark) }
        }
    }

    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(
        screenWidth = width * 2, screenHeight = 2200, density = Density.XHIGH, softButtons = false,
    ))

    private val look = ProfileLook(avatarId = "helena", frameId = "pride", backgroundId = "trans")
    private val info = ProfileInfo(
        name = "Exemplo de nome muito longo para conferir o lápis",
        username = "exemplo", pronouns = "Ela/dela",
        bio = "Bio de exemplo para conferir a ordem após conexões e a quebra nas larguras móveis. ".repeat(2),
        socialLinks = listOf("https://github.com/exemplo"),
    )

    @Test fun profile_with_frame_and_background() {
        paparazzi.snapshot {
            OlenaTheme(darkTheme = dark, reduceMotion = true) {
                CompositionLocalProvider(LocalHighlightSelections provides false) {
                    Box(Modifier.fillMaxSize().background(OlenaTheme.colors.page)) {
                        ProfileScreen(themeMode = ThemeMode.System, info = info, look = look)
                    }
                }
            }
        }
    }

    @Test fun customizer_selection_without_highlight() {
        paparazzi.snapshot {
            OlenaTheme(darkTheme = dark, reduceMotion = true) {
                CompositionLocalProvider(LocalHighlightSelections provides false) {
                    ProfileAvatarDialog(current = look, onDismiss = {}, onSave = {})
                }
            }
        }
    }

    @Test fun customizer_selection_with_highlight() {
        paparazzi.snapshot {
            OlenaTheme(darkTheme = dark, reduceMotion = true) {
                CompositionLocalProvider(LocalHighlightSelections provides true) {
                    ProfileAvatarDialog(current = look, onDismiss = {}, onSave = {})
                }
            }
        }
    }

    @Test fun compact_identity() {
        paparazzi.snapshot {
            OlenaTheme(darkTheme = dark, reduceMotion = true) {
                CompactProfileHeader(info, look, {}, showIdentity = width <= 600)
            }
        }
    }
}
