package olenastudy.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.Paparazzi
import olenastudy.app.ui.OlenaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class FocusRoseTest {
    @get:Rule val paparazzi = Paparazzi()

    @Test fun growth_is_continuous_and_clamped() {
        assertEquals(.85f, roseGrowth(-1.0), .0001f)
        assertEquals(.8875f, roseGrowth(.25), .0001f)
        assertEquals(.925f, roseGrowth(.5), .0001f)
        assertEquals(1f, roseGrowth(2.0), .0001f)
    }

    private fun frame(dark: Boolean) {
        listOf(0.0 to false, .5 to false, 1.0 to false, 0.0 to true).forEach { (progress, wilted) ->
            paparazzi.snapshot(name = "p${progress}_wilted$wilted") {
                OlenaTheme(darkTheme = dark) {
                    Box(Modifier.size(300.dp, 330.dp).background(OlenaTheme.colors.page)) {
                        FocusRose(progress, wilted, Modifier.size(300.dp, 330.dp), animated = false)
                    }
                }
            }
        }
    }
    @Test fun light_states() = frame(false)
    @Test fun dark_states() = frame(true)
}
