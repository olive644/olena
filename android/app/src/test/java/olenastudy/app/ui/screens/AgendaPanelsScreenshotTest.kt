package olenastudy.app.ui.screens

import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityOptionsCompat
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import java.time.LocalDate
import java.time.ZoneId
import olenastudy.app.domain.agenda.DisplayEvent
import olenastudy.app.domain.agenda.StudyData
import olenastudy.app.domain.agenda.StudyEvent
import olenastudy.app.domain.agenda.StudySession
import olenastudy.app.domain.agenda.StudyTask
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.agenda.AgendaContext
import olenastudy.app.ui.agenda.AgendaStudyPanel
import olenastudy.app.ui.agenda.DayPanel
import olenastudy.app.ui.agenda.OverduePanel
import org.junit.Rule
import org.junit.Test

/** As partes de baixo da Agenda: "Meu estudo", o painel do dia e as tarefas atrasadas. */
class AgendaPanelsScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(softButtons = false, screenHeight = 3200))

    private val zone = ZoneId.of("America/Sao_Paulo")
    private val today = LocalDate.of(2026, 11, 25)
    private val noon = today.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
    private val study = StudyData(sessions = listOf(StudySession(noon, 25, "timer"), StudySession(noon - 86_400_000, 40, "timer")))
    private val events = listOf(
        StudyEvent("a", "Revisar frações", date = "2026-11-25", time = "09:30", durationMinutes = 45, kind = "study"),
        StudyEvent("b", "Consulta", date = "2026-11-25", time = "14:00", location = "Centro"),
    )
    private val tasks = listOf(StudyTask("t", "Entregar redação", "2026-11-25"))

    private val noPicker = object : ActivityResultRegistryOwner {
        override val activityResultRegistry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) = Unit
        }
    }

    private fun frame(dark: Boolean, day: Boolean = false) {
        val agenda = AgendaContext("2026-11-25", zone.id, noon, events, emptyList(), study.sessions, {}, { _, _ -> }, {}, { _, _ -> }, { _, _ -> })
        paparazzi.snapshot {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides noPicker) {
                OlenaTheme(darkTheme = dark) {
                    Column(Modifier.fillMaxSize().background(OlenaTheme.colors.page).padding(14.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        if (day) {
                            DayPanel(today, null, events.map { DisplayEvent(it, it.date) }, tasks, agenda, true, {}, {})
                            OverduePanel(listOf(StudyTask("u", "Ler capítulo 3", "2026-11-20"))) {}
                        } else {
                            AgendaStudyPanel(study, "2026-11-23" to "2026-11-25", zone)
                        }
                    }
                }
            }
        }
    }

    @Test fun estudo_claro() = frame(false)
    @Test fun estudo_escuro() = frame(true)
    @Test fun dia_claro() = frame(false, day = true)
    @Test fun dia_escuro() = frame(true, day = true)
}
