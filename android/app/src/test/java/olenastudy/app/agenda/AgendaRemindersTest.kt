package olenastudy.app.agenda

import java.time.ZoneId
import olenastudy.app.data.agenda.AgendaCodec
import olenastudy.app.domain.agenda.Recurrence
import olenastudy.app.domain.agenda.StudyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Mesmas regras de src/components/agenda-reminders.tsx e REMINDER_STEPS de agenda-event-details.tsx. */
class AgendaRemindersTest {
    private val zone = ZoneId.of("America/Sao_Paulo")
    private fun at(date: String, time: String) = AgendaReminders.eventInstant(date, time, zone)!!
    private val event = StudyEvent(id = "e1", title = "Prova", date = "2026-12-03", time = "10:00", reminders = listOf(0, 15))

    @Test fun stepsAndLabelsMatchTheSite() {
        assertEquals(listOf(0, 5, 15, 30, 60, 1440), AgendaReminders.STEPS)
        assertEquals(listOf("Na hora", "5 min", "15 min", "30 min", "60 min", "1 dia"), AgendaReminders.STEPS.map(AgendaReminders::formatStep))
    }

    @Test fun firesInsideTheOneMinuteWindowOnly() {
        val start = at("2026-12-03", "10:00")
        val active = AgendaReminders.active(listOf(event), start - 15 * 60_000L + 10_000, zone)
        val due = AgendaReminders.due(active, start - 15 * 60_000L + 10_000, emptySet())
        assertEquals(listOf("e1:$start:15"), due.map { it.key })
        assertEquals("Prova · Em 15 min", due.single().title)
        val late = start - 15 * 60_000L + 61_000
        assertTrue(AgendaReminders.due(AgendaReminders.active(listOf(event), late, zone), late, emptySet()).isEmpty())
    }

    @Test fun rememberedKeysDoNotFireAgain() {
        val start = at("2026-12-03", "10:00")
        val active = AgendaReminders.active(listOf(event), start, zone)
        assertEquals("Prova · Está na hora", AgendaReminders.due(active, start, emptySet()).single().title)
        assertTrue(AgendaReminders.due(active, start, setOf("e1:$start:0")).isEmpty())
    }

    @Test fun recurringEventsGetOneKeyPerDay() {
        val daily = event.copy(recurrenceFrequency = Recurrence.daily, reminders = listOf(0))
        val tomorrow = at("2026-12-04", "10:00")
        val due = AgendaReminders.due(AgendaReminders.active(listOf(daily), tomorrow, zone), tomorrow, emptySet())
        assertEquals(listOf("e1:$tomorrow:0"), due.map { it.key })
    }

    @Test fun startedTitleAndInvalidReminders() {
        val start = at("2026-12-03", "10:00")
        assertEquals("Prova · Começou há 3 min", AgendaReminders.alertTitle("Prova", start, start + 3 * 60_000L))
        assertFalse(AgendaReminders.validReminders(listOf(0, 1, 2, 3, 4, 5)))
        assertFalse(AgendaReminders.validReminders(listOf(10081)))
        val bad = event.copy(reminders = listOf(-5))
        assertTrue(AgendaReminders.active(listOf(bad), start, zone).isEmpty())
    }

    @Test fun oldSavedEventsDefaultToOnTime() {
        val decoded = AgendaCodec.decode("""[{"id":"a","title":"Aula","date":"2026-12-03"}]""")
        assertEquals(listOf(0), decoded.single().reminders)
    }
}
