package olenastudy.app.domain.agenda

import java.net.URI
import java.net.URISyntaxException
import java.text.Normalizer
import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID

/** Data e hora de parede: "AAAA-MM-DD" e "HH:mm". */
data class DateAndTime(val date: String, val time: String)

/** Uma ocorrência já convertida para o fuso de quem olha (`DisplayEvent` do site). */
data class DisplayEvent(val event: StudyEvent, val occurrence: String)

/** Quais ocorrências uma edição ou exclusão alcança. */
enum class EventScope { All, This, Following }

data class SeriesChange(val removeIds: List<String>, val events: List<StudyEvent>)

/** Regras de calendário portadas de src/domain/agenda-calendar.ts, com as mesmas mensagens. */
object Calendar {
    private val timePattern = Regex("^([01]\\d|2[0-3]):[0-5]\\d$")
    private val emailPattern = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
    private val colorPattern = Regex("^#[0-9a-fA-F]{6}$")

    fun validTime(value: String) = timePattern.matches(value)

    fun zoneOf(value: String): ZoneId? = try {
        ZoneId.of(value)
    } catch (_: DateTimeException) {
        null
    }

    /**
     * Instante (milissegundos) da hora de parede no fuso. Sem fuso, vale o do aparelho. Nulo quando a data, a hora ou o
     * fuso são inválidos, ou quando a hora não existe (virada do horário de verão).
     */
    fun instant(date: String, time: String, zone: String? = null): Long? {
        val day = Agenda.parseDate(date) ?: return null
        if (!validTime(time)) return null
        val id = if (zone.isNullOrEmpty()) ZoneId.systemDefault() else zoneOf(zone) ?: return null
        val local = LocalDateTime.of(day, LocalTime.parse(time))
        val offsets = id.rules.getValidOffsets(local)
        if (offsets.isEmpty()) return null
        return local.toInstant(offsets.first()).toEpochMilli()
    }

    fun zoned(instant: Long, zone: String): DateAndTime {
        val value = Instant.ofEpochMilli(instant).atZone(zoneOf(zone) ?: ZoneId.systemDefault())
        return DateAndTime(value.toLocalDate().toString(), "%02d:%02d".format(Locale.ROOT, value.hour, value.minute))
    }

    fun minutesOfDay(time: String): Int =
        if (validTime(time)) time.take(2).toInt() * 60 + time.drop(3).toInt() else 0

    fun formatTime(minutes: Int): String = "%02d:%02d".format(Locale.ROOT, minutes / 60, minutes % 60)

    fun end(event: StudyEvent, occurrence: String = event.date): DateAndTime {
        if (!event.endDate.isNullOrEmpty() && !event.endTime.isNullOrEmpty()) {
            return DateAndTime(Agenda.addDays(occurrence, Agenda.span(event).toLong()), event.endTime)
        }
        val total = minutesOfDay(event.time) + (event.calendarDurationMinutes ?: event.durationMinutes)
        return DateAndTime(Agenda.addDays(occurrence, (total / 1440).toLong()), formatTime(total % 1440))
    }

    fun occurrenceDuration(event: StudyEvent, occurrence: String = event.date): Int {
        if (event.allDay) return (Agenda.span(event) + 1) * 1440
        if (event.endDate.isNullOrEmpty() || event.endTime.isNullOrEmpty()) return event.calendarDurationMinutes ?: event.durationMinutes
        val end = end(event, occurrence)
        val finish = instant(end.date, end.time, event.timeZone)
        val start = instant(occurrence, event.time, event.timeZone)
        val minutes = if (finish != null && start != null) Math.round((finish - start) / 60000.0).toInt() else 0
        return if (minutes > 0) minutes else event.durationMinutes
    }

    /** As ocorrências que aparecem no dia [date] para quem está no fuso [zone]. Dia inteiro primeiro, depois por hora. */
    fun displayOn(events: List<StudyEvent>, date: String, zone: String): List<DisplayEvent> {
        val dayStart = instant(date, "00:00", zone)
        val dayEnd = instant(Agenda.addDays(date, 1), "00:00", zone)
        val result = mutableListOf<DisplayEvent>()
        for (event in events) {
            if (event.allDay) {
                Agenda.occurrenceOn(event, date)?.let { result += DisplayEvent(event, it) }
                continue
            }
            if (!Agenda.isValidDate(event.date) || !validTime(event.time) ||
                (!event.endDate.isNullOrEmpty() && !Agenda.isValidDate(event.endDate)) ||
                (!event.endTime.isNullOrEmpty() && !validTime(event.endTime)) ||
                (!event.timeZone.isNullOrEmpty() && zoneOf(event.timeZone) == null)
            ) continue
            if (dayStart == null || dayEnd == null) continue
            val span = Agenda.span(event)
            val candidates =
                if (event.recurrenceFrequency == Recurrence.none) listOf(event.date)
                else List(span + 3) { Agenda.addDays(date, (it - span - 1).toLong()) }
            for (occurrence in candidates) {
                if (!Agenda.startsOn(event, occurrence)) continue
                val end = end(event, occurrence)
                val start = instant(occurrence, event.time, event.timeZone) ?: continue
                val finish = instant(end.date, end.time, event.timeZone) ?: continue
                if (!(start < dayEnd && finish > dayStart)) continue
                val from = zoned(start, zone)
                val to = zoned(finish, zone)
                result += DisplayEvent(
                    event.copy(
                        date = from.date, time = from.time, endDate = to.date, endTime = to.time, timeZone = zone,
                        recurrenceFrequency = Recurrence.none, excludedDates = emptyList(),
                    ),
                    occurrence,
                )
            }
        }
        return result.sortedWith(compareByDescending<DisplayEvent> { it.event.allDay }.thenBy { it.event.time })
    }

    fun safeWebLink(value: String): Boolean {
        if (value.any { it.code <= 32 || it.code == 127 }) return false
        return try {
            val uri = URI(value)
            uri.scheme?.lowercase(Locale.ROOT) in setOf("https", "http") && !uri.rawAuthority.isNullOrEmpty()
        } catch (_: URISyntaxException) {
            false
        }
    }

    /** A mensagem do site para o primeiro problema encontrado, ou nulo quando está tudo certo. */
    fun validate(event: StudyEvent): String? {
        if (event.reminders.size > 5 || event.reminders.any { it !in 0..10080 }) return "Use até cinco lembretes, de 0 a 10080 minutos antes."
        if (event.title.isBlank() || !Agenda.isValidDate(event.date) || !validTime(event.time)) return "Confira título, data e horário."
        if (!event.endDate.isNullOrEmpty()) {
            val end = Agenda.parseDate(event.endDate)
            if (end == null || event.endDate < event.date || ChronoUnit.DAYS.between(LocalDate.parse(event.date), end) > 366) {
                return "O fim deve estar entre o início e 366 dias depois."
            }
        }
        if (!event.timeZone.isNullOrEmpty() && zoneOf(event.timeZone) == null) return "Escolha um fuso horário válido."
        if (event.color != null && !colorPattern.matches(event.color)) return "Escolha uma cor válida para o evento."
        if (event.recurrenceInterval !in 1..365) return "O intervalo da repetição deve estar entre 1 e 365."
        if (event.recurrenceDays.any { it !in 0..6 }) return "Confira os dias da repetição."
        if (!event.allDay) {
            val end = end(event)
            if (!validTime(end.time)) return "Confira o horário de término."
            val start = instant(event.date, event.time, event.timeZone)
            val finish = instant(end.date, end.time, event.timeZone)
            if (start == null || finish == null || finish <= start) {
                return "O término deve ser depois do início. Confira também o fuso e o horário de verão."
            }
        }
        if (!event.recurrenceUntil.isNullOrEmpty() && (!Agenda.isValidDate(event.recurrenceUntil) || event.recurrenceUntil < event.date)) {
            return "A repetição não pode terminar antes do início."
        }
        if (event.links.any { !safeWebLink(it) }) return "Use links completos com http ou https."
        if (event.guests.any { !emailPattern.matches(it) }) return "Confira os e-mails dos participantes."
        return null
    }

    /** O que some e o que entra quando se edita ([next]) ou exclui (nulo) uma série (`changeSeries` do site). */
    fun changeSeries(
        original: StudyEvent,
        occurrence: String,
        scope: EventScope,
        next: StudyEvent?,
        newId: () -> String = { UUID.randomUUID().toString() },
    ): SeriesChange {
        if (scope == EventScope.All || original.recurrenceFrequency == Recurrence.none) {
            val replaced = next?.copy(
                id = original.id,
                excludedDates = if (next.recurrenceFrequency == Recurrence.none) emptyList() else original.excludedDates,
                completedDates = original.completedDates,
            )
            return SeriesChange(listOf(original.id), listOfNotNull(replaced))
        }
        if (scope == EventScope.This) {
            val kept = original.copy(excludedDates = (original.excludedDates + occurrence).distinct())
            val single = next?.copy(
                id = newId(),
                recurrenceFrequency = Recurrence.none,
                recurrenceUntil = null,
                excludedDates = emptyList(),
                completedDates = if (next.date == occurrence && occurrence in original.completedDates) listOf(next.date) else emptyList(),
            )
            return SeriesChange(listOf(original.id), listOfNotNull(kept, single))
        }
        if (occurrence == original.date) return changeSeries(original, occurrence, EventScope.All, next, newId)
        val before = original.copy(recurrenceUntil = Agenda.addDays(occurrence, -1))
        val after = next?.copy(
            id = newId(),
            excludedDates = original.excludedDates.filter { it >= occurrence },
            completedDates = original.completedDates.filter { it >= occurrence },
        )
        return SeriesChange(listOf(original.id), listOfNotNull(before, after))
    }

    fun searchText(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD)
            .replace(Regex("[\\u0300-\\u036f]"), "")
            .lowercase(Locale("pt", "BR"))
            .replace(Regex("\\s+"), " ")
            .trim()

    fun matches(event: StudyEvent, query: String, subject: String, type: String): Boolean =
        (subject.isEmpty() || event.subjectId == subject) &&
            (type.isEmpty() || event.kind == type) &&
            searchText("${event.title} ${event.description} ${event.location}").contains(searchText(query))

    fun matches(task: StudyTask, query: String, subject: String, type: String): Boolean =
        (subject.isEmpty() || task.subjectId == subject) &&
            (type.isEmpty() || type == "task") &&
            searchText(task.title).contains(searchText(query))

    /** Uma ocorrência válida por série, sem limitar a pesquisa ao mês (`agendaSearchDate`). */
    fun searchDate(event: StudyEvent, zone: String): String? {
        val start = Agenda.parseDate(event.date) ?: return null
        val interval = event.recurrenceInterval.toLong()
        val mode = event.recurrenceFrequency
        for (cycle in 0L..(event.excludedDates.size + 24L)) {
            val candidates: List<String> = when (mode) {
                Recurrence.weekly -> {
                    val monday = start.minusDays((start.dayOfWeek.value - 1).toLong()).plusDays(cycle * interval * 7)
                    val days = event.recurrenceDays.ifEmpty { listOf(start.dayOfWeek.value % 7) }
                    val week = days.map { monday.plusDays(((it + 6) % 7).toLong()).toString() }.sorted()
                    if (cycle == 0L) listOf(event.date) + week else week
                }
                // O Date.UTC do site transborda o dia 31 para o mês seguinte; startsOn descarta a data que não confere.
                Recurrence.monthly -> listOf(start.withDayOfMonth(1).plusMonths(cycle * interval).plusDays(start.dayOfMonth - 1L).toString())
                Recurrence.yearly -> listOf(start.withDayOfMonth(1).plusYears(cycle * interval).plusDays(start.dayOfMonth - 1L).toString())
                Recurrence.daily -> listOf(start.plusDays(cycle * interval).toString())
                Recurrence.none -> listOf(event.date)
            }
            for (date in candidates) {
                if (!Agenda.startsOn(event, date)) continue
                if (event.allDay) return date
                val at = instant(date, event.time, event.timeZone) ?: return null
                return zoned(at, zone).date
            }
            val until = event.recurrenceUntil
            if (mode == Recurrence.none || candidates.all { !until.isNullOrEmpty() && it > until }) break
        }
        return null
    }
}
