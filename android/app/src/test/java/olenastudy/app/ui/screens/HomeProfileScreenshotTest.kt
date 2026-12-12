package olenastudy.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import olenastudy.app.data.settings.ThemeMode
import olenastudy.app.domain.agenda.StudyEvent
import olenastudy.app.domain.agenda.StudyTask
import olenastudy.app.domain.focus.FlowerState
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.PageHeader
import olenastudy.app.ui.PaperNavigationBar
import olenastudy.app.ui.navigation.AppDestination
import org.junit.Rule
import org.junit.Test

/** Imagens do Espaço e do Perfil para comparar com o site (gradlew recordPaparazziDebug). */
class HomeProfileScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(softButtons = false, screenHeight = 3200))

    private fun frame(dark: Boolean, current: AppDestination, header: Boolean = true, content: @androidx.compose.runtime.Composable () -> Unit) {
        paparazzi.snapshot {
            OlenaTheme(darkTheme = dark) {
                Column(Modifier.fillMaxSize().background(OlenaTheme.colors.page).statusBarsPadding()) {
                    if (header) PageHeader(Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                    Column(Modifier.weight(1f)) { content() }
                    PaperNavigationBar(current = current, onSelect = {})
                }
            }
        }
    }

    private fun home(tasks: List<StudyTask> = emptyList(), events: List<StudyEvent> = emptyList(), minutes: Int = 0) = HomeData(
        todayEvents = events,
        focusMinutesToday = minutes,
        flower = FlowerState(minutes, minutes > 0, minutes == 0, minutes / 60.0),
        tomatoStage = null,
        today = "2026-12-10",
    )

    private val actions = HomeActions({}, {})

    @Test fun espaco_claro() = frame(false, AppDestination.Today) { HomeScreen(home(), actions) }
    @Test fun espaco_escuro() = frame(true, AppDestination.Today) { HomeScreen(home(), actions) }
    @Test fun espaco_com_listas_claro() = frame(false, AppDestination.Today) { HomeScreen(listas(), actions) }
    @Test fun espaco_com_listas_escuro() = frame(true, AppDestination.Today) { HomeScreen(listas(), actions) }

    private fun listas() = home(
        tasks = listOf(StudyTask("1", "Revisar frações", "2026-12-10"), StudyTask("2", "Ler o capítulo 3", "2026-12-20")),
        events = listOf(StudyEvent("e", "Aula de inglês", "subject-english", "2026-12-10", "15:30", kind = "study")),
        minutes = 45,
    )
    @Test fun perfil_claro() = frame(false, AppDestination.Profile, header = false) { ProfileScreen(ThemeMode.System) {} }
    @Test fun perfil_escuro() = frame(true, AppDestination.Profile, header = false) { ProfileScreen(ThemeMode.Dark) {} }
}
