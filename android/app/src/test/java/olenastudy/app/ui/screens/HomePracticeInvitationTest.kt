package olenastudy.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.PageHeader
import olenastudy.app.ui.PaperNavigationBar
import olenastudy.app.ui.navigation.AppDestination
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class HomePracticeInvitationTest(private val width: Int, private val dark: Boolean) {
    companion object {
        @JvmStatic @Parameterized.Parameters(name = "{0}dp_dark={1}")
        fun cases(): List<Array<Any>> = listOf(360, 411, 840).flatMap { width ->
            listOf(false, true).map { dark -> arrayOf<Any>(width, dark) }
        }
    }

    @get:Rule val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5.copy(screenWidth = width * 2, screenHeight = 1500, density = Density.XHIGH, softButtons = false),
    )

    @Test fun convite_a_pratica() {
        paparazzi.snapshot {
            OlenaTheme(darkTheme = dark) {
                Box(Modifier.fillMaxSize().background(OlenaTheme.colors.page).padding(14.dp)) {
                    HomeDiscoveryInvitation(null)
                }
            }
        }
    }

    @Test fun espaco_sem_rolagem() {
        paparazzi.snapshot {
            OlenaTheme(darkTheme = dark) {
                Column(Modifier.fillMaxSize().background(OlenaTheme.colors.page)) {
                    PageHeader(Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                    Box(Modifier.weight(1f)) { HomeScreen("Oliver", 21) }
                    PaperNavigationBar(current = AppDestination.Today, onSelect = {})
                }
            }
        }
    }
}
