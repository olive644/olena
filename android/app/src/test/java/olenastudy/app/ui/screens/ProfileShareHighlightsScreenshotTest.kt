package olenastudy.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import olenastudy.app.domain.profile.AvatarComposition
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import olenastudy.app.domain.profile.ProfileLook
import olenastudy.app.domain.profile.ProfileShare
import olenastudy.app.ui.OlenaTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** Explicit example fixtures, no account writes. Record baselines only in the coordinated validation round. */
@RunWith(Parameterized::class)
class ProfileShareHighlightsScreenshotTest(private val width: Int, private val dark: Boolean) {
    companion object {
        @JvmStatic @Parameterized.Parameters(name = "{0}dp_dark={1}")
        fun cases(): List<Array<Any>> = listOf(360, 411).flatMap { width -> listOf(false, true).map { arrayOf<Any>(width, it) } }
    }
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(
        screenWidth = width * 2, screenHeight = 2240, density = Density.XHIGH, softButtons = false,
    ))

    /** O PNG que sai do aparelho, igual nos dois temas. */
    @Test fun cartao_do_jogador() {
        paparazzi.snapshot {
            val context = LocalContext.current
            val card = remember {
                ShareCardPng.render(context, "Ana Beatriz", "ana.beatriz", ProfileLook(), ProfileShare.APP_URL,
                    details = ProfileShareDetails(listOf(ProfileShareLabel.BetaTester), 12), avatar = AvatarComposition(clothes = 2, hair = 5)).asImageBitmap()
            }
            Image(card, null)
        }
    }

    @Test fun previa_no_aplicativo() {
        paparazzi.snapshot {
            OlenaTheme(darkTheme = dark) {
                ShareCardContent("Ana Beatriz", "ana.beatriz", ProfileLook(), ProfileShare.APP_URL, null, {}, {}, details = ProfileShareDetails(ProfileShareLabel.forAccountUsername("oliver644"), 12))
            }
        }
    }
}
