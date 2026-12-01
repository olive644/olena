package olenastudy.app.ui.screens

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import com.android.resources.ScreenOrientation
import olenastudy.app.domain.profile.ProfileInfo
import olenastudy.app.domain.profile.ProfileLook
import olenastudy.app.ui.OlenaTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** Prévia da geometria do CSS em três momentos de rolagem, sem dados de conta. */
@RunWith(Parameterized::class)
class ProfileWideCoverTest(private val width: Int, private val dark: Boolean) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}dp_dark={1}")
        fun viewports(): List<Array<Any>> = listOf(640, 840, 1200).flatMap { width ->
            listOf(false, true).map { dark -> arrayOf<Any>(width, dark) }
        }
    }

    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(
        screenWidth = width * 2, screenHeight = 1200, density = Density.XHIGH, softButtons = false,
        orientation = ScreenOrientation.LANDSCAPE,
    ))

    private fun frame(progress: Float) {
        paparazzi.snapshot {
            OlenaTheme(darkTheme = dark, reduceMotion = false) {
                WideProfileCover(
                    look = ProfileLook(frameId = "pride", backgroundId = "trans"),
                    info = ProfileInfo(name = "Perfil de exemplo", username = "exemplo",
                        bio = "Bio de exemplo para conferir as posições da web.",
                        socialLinks = listOf("https://github.com/exemplo", "https://instagram.com/exemplo")),
                    streaks = emptyList(), collapse = progress,
                    onAvatar = {}, onCover = {}, onEdit = {}, onFriends = {}, onQr = {}, onConnections = {},
                )
            }
        }
    }

    @Test fun expanded() = frame(0f)
    @Test fun middle() = frame(0.5f)
    @Test fun compact() = frame(1f)
}
