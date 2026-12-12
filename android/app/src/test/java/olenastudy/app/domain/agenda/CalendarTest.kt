package olenastudy.app.domain.agenda

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class CalendarTest {
    private val zone = "America/Sao_Paulo"
    private val weekly = StudyEvent("e", "Aula", date = "2026-12-07", time = "09:00", recurrenceFrequency = Recurrence.weekly, timeZone = zone)

    @Test fun holidays_include_the_moving_good_friday() {
        assertEquals("Natal", Holidays.of("2026-12-25"))
        assertEquals("Paixão de Cristo", Holidays.of("2026-04-03"))
        assertNull(Holidays.of("2026-12-10"))
    }

    @Test fun month_shows_five_weeks_unless_the_sixth_belongs_to_it() {
        assertEquals(35, AgendaDates.month(LocalDate.parse("2026-12-10")).size)
        assertEquals(42, AgendaDates.month(LocalDate.parse("2026-08-10")).size)
    }

    @Test fun an_event_from_another_zone_is_shown_in_the_viewers_time() {
        val event = StudyEvent("e", "Chamada", date = "2026-12-10", time = "23:30", timeZone = "UTC")
        val shown = Calendar.displayOn(listOf(event), "2026-12-10", zone).single()
        assertEquals("20:30", shown.event.time)
        assertEquals("2026-12-10", shown.occurrence)
    }

    @Test fun ending_at_midnight_does_not_take_the_next_day() {
        val event = StudyEvent("e", "Tarde", date = "2026-12-10", time = "23:00", endDate = "2026-12-11", endTime = "00:00", timeZone = zone)
        assertNull(Agenda.occurrenceOn(event, "2026-12-11"))
    }

    @Test fun refuses_with_the_messages_of_the_site() {
        assertEquals("Confira título, data e horário.", Calendar.validate(weekly.copy(title = " ")))
        assertEquals("Use links completos com http ou https.", Calendar.validate(weekly.copy(links = listOf("javascript:alert(1)"))))
        assertEquals("Confira os e-mails dos participantes.", Calendar.validate(weekly.copy(guests = listOf("sem-arroba"))))
        assertEquals("A repetição não pode terminar antes do início.", Calendar.validate(weekly.copy(recurrenceUntil = "2026-12-01")))
        assertNull(Calendar.validate(weekly))
    }

    @Test fun editing_only_one_occurrence_keeps_the_series() {
        val change = Calendar.changeSeries(weekly, "2026-12-14", EventScope.This, weekly.copy(date = "2026-12-14", title = "Prova")) { "novo" }
        assertEquals(listOf("2026-12-14"), change.events[0].excludedDates)
        assertEquals("novo", change.events[1].id)
        assertEquals(Recurrence.none, change.events[1].recurrenceFrequency)
    }

    @Test fun deleting_following_cuts_the_series_the_day_before() {
        val change = Calendar.changeSeries(weekly, "2026-12-21", EventScope.Following, null)
        assertEquals("2026-12-20", change.events.single().recurrenceUntil)
    }

    @Test fun overlapping_blocks_share_the_width() {
        val first = weekly.copy(id = "a", recurrenceFrequency = Recurrence.none, durationMinutes = 90)
        val second = first.copy(id = "b", time = "09:30")
        val blocks = DayLayout.of(Calendar.displayOn(listOf(first, second), "2026-12-07", zone), "2026-12-07")
        assertEquals(listOf(0, 1), blocks.map { it.lane })
        assertEquals(listOf(2, 2), blocks.map { it.lanes })
    }

    @Test fun a_calendar_file_comes_back_the_same() {
        val event = weekly.copy(title = "Aula; com, vírgula", description = "linha 1\nlinha 2", recurrenceDays = listOf(1, 3), reminders = listOf(0, 15), endDate = "2026-12-07", endTime = "10:00")
        val back = Ics.import(Ics.export(listOf(event)), "s", zone).events.single()
        assertEquals(event.id, back.id)
        assertEquals(event.title, back.title)
        assertEquals(event.description, back.description)
        assertEquals(event.recurrenceDays, back.recurrenceDays)
        assertEquals(event.reminders, back.reminders)
        assertEquals(60, back.durationMinutes)
    }

    @Test fun search_ignores_accents_and_finds_an_old_series() {
        assertEquals(true, Calendar.matches(weekly.copy(title = "Revisão"), "revisao", "", ""))
        assertNotNull(Calendar.searchDate(weekly.copy(excludedDates = listOf("2026-12-07")), zone))
    }

    @Test fun the_dial_takes_the_shortest_way() {
        assertEquals(61, durationFromDial(59, false, 1, 180))
        assertEquals(1, durationFromDial(5, false, 55, 180))
    }
}
