package olenastudy.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import olenastudy.app.ui.OlenaTheme
import org.junit.Rule
import org.junit.Test

abstract class RoseViewport(private val viewport: Int) {
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(screenWidth = viewport * 2, screenHeight = 1780, density = Density.XHIGH, softButtons = false))
    private fun frame(dark: Boolean) {
        listOf(0.0 to false, .5 to false, 1.0 to false, 0.0 to true).forEach { (progress, wilted) ->
            paparazzi.snapshot(name = "p${progress}_wilted$wilted") {
                OlenaTheme(darkTheme = dark) {
                    Box(Modifier.size(viewport.dp, 330.dp).background(OlenaTheme.colors.page), contentAlignment = Alignment.Center) {
                        FocusRose(progress, wilted, Modifier.width(roseWidth(viewport).dp), animated = false)
                    }
                }
            }
        }
    }
    @Test fun light() = frame(false)
    @Test fun dark() = frame(true)
}
class FocusRose360Test : RoseViewport(360)
class FocusRose411Test : RoseViewport(411)
