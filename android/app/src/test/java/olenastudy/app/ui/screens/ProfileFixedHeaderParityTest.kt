package olenastudy.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import olenastudy.app.domain.profile.ProfileInfo
import olenastudy.app.domain.profile.ProfileLook
import olenastudy.app.ui.OlenaTheme
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** Synthetic account identity. Production header, original avatar and settings art. */
@RunWith(Parameterized::class)
class ProfileFixedHeaderParityTest(private val dark: Boolean, private val scale: Float) {
    companion object {
        @JvmStatic @Parameterized.Parameters(name = "dark={0}_font={1}")
        fun scenarios() = listOf(false, true).flatMap { dark ->
            listOf(1f, 2f).map { arrayOf<Any>(dark, it) }
        }
    }
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(
        screenWidth = 720, screenHeight = 840,
        density = com.android.resources.Density.XHIGH, xdpi = 320, ydpi = 320, softButtons = false,
    ))
    private fun render(progress: Float) {
      var viewportWidth = 0
      paparazzi.snapshot {
        val density = LocalDensity.current.density
        CompositionLocalProvider(LocalDensity provides Density(density, scale)) {
            OlenaTheme(darkTheme = dark, reduceMotion = false, highlightSelections = false) {
                Box(Modifier.fillMaxSize().background(Color(0xFF1455CF)).onGloballyPositioned {
                    viewportWidth = it.size.width
                }) {
                    CompactProfileHeader(ProfileInfo(name = "oliver", username = "oliver644"),
                        ProfileLook(avatarId = "jairo"), {}, progress = progress, opaque = progress > 32f / 168f,
                        labels = ProfileShareLabel.forAccountUsername("oliver644"))
                }
            }
        }
      }
      assertEquals("360dp viewport at density 2", 720, viewportWidth)
    }
    @Test fun expanded_zero() = render(0f)
    @Test fun partial_twelve_percent() = render(.12f)
    @Test fun collapsed() = render(1f)

    @Test fun settings_uses_css_box() {
        var width = 0
        var height = 0
        paparazzi.snapshot {
            OlenaTheme(darkTheme = dark) {
                ProfileSettingsButton({}, Modifier.onGloballyPositioned {
                    width = it.size.width
                    height = it.size.height
                })
            }
        }
        assertEquals("Latest owner photo and final CSS width 58px at density 2", 116, width)
        assertEquals("CSS height and minimum touch target 44px", 88, height)
    }
}
