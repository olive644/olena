package olenastudy.app.domain.agenda

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

data class IcsImport(val events: List<StudyEvent>, val skipped: Int)

/** Exportação e importação de arquivos .ics, portadas de src/domain/agenda-ics.ts. */
object Ics {
    private val weekdays = listOf("SU", "MO", "TU", "WE", "TH", "FR", "SA")
    private val stamp = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC)
    const val MAX_BYTES = 2_000_000

    private fun escape(value: String) =
        value.replace("\\", "\\\\").replace(Regex("\\r?\\n"), "\\\\n").replace(";", "\\;").replace(",", "\\,")

    private fun unescape(value: String) =
        Regex("\\\\([nN,;\\\\])").replace(value) { if (it.groupValues[1].equals("n", ignoreCase = true)) "\n" else it.groupValues[1] }

    /** Linhas de no máximo 73 bytes, continuadas com um espaço. */
    private fun fold(line: String): String {
        val parts = mutableListOf<String>()
        var current = StringBuilder()
        var index = 0
        while (index < line.length) {
            val size = Character.charCount(line.codePointAt(index))
            val char = line.substring(index, index + size)
            if ((current.toString() + char).toByteArray().size > 73) {
                parts += current.toString()
                current = StringBuilder(" ").append(char)
            } else current.append(char)
            index += size
        }
        parts += current.toString()
        return parts.joinToString("\r\n")
    }

    fun export(events: List<StudyEvent>, now: Instant = Instant.now()): String {
        val lines = mutableListOf("BEGIN:VCALENDAR", "VERSION:2.0", "PRODID:-//OlenaStudy//Agenda//PT-BR", "CALSCALE:GREGORIAN")
        for (event in events) {
            if (Calendar.validate(event) != null) continue
            fun date(key: String) = key.replace("-", "")
            fun time(value: String) = value.replace(":", "") + "00"
            val end = Calendar.end(event)
            val zone = if (!event.timeZone.isNullOrEmpty()) ";TZID=${event.timeZone}" else ""
            lines += listOf("BEGIN:VEVENT", "UID:${escape(event.id)}@olenastudy", "DTSTAMP:${stamp.format(now)}", "SUMMARY:${escape(event.title)}")
            lines += "X-OLENA-KIND:${event.kind}"
            if (event.allDay) {
                lines += "DTSTART;VALUE=DATE:${date(event.date)}"
                lines += "DTEND;VALUE=DATE:${date(Agenda.addDays(event.endDate?.ifEmpty { null } ?: event.date, 1))}"
            } else {
                lines += "DTSTART$zone:${date(event.date)}T${time(event.time)}"
                lines += "DTEND$zone:${date(end.date)}T${time(end.time)}"
            }
            if (event.description.isNotEmpty()) lines += "DESCRIPTION:${escape(event.description)}"
            if (event.location.isNotEmpty()) lines += "LOCATION:${escape(event.location)}"
            event.links.firstOrNull()?.let { lines += "URL:$it" }
            val frequency = event.recurrenceFrequency
            if (frequency != Recurrence.none) {
                var rule = "RRULE:FREQ=${frequency.name.uppercase()};INTERVAL=${event.recurrenceInterval}"
                if (frequency == Recurrence.weekly && event.recurrenceDays.isNotEmpty()) {
                    rule += ";BYDAY=" + event.recurrenceDays.joinToString(",") { weekdays[it] }
                }
                if (!event.recurrenceUntil.isNullOrEmpty()) {
                    rule += if (event.allDay) ";UNTIL=${date(event.recurrenceUntil)}" else
                        Calendar.instant(event.recurrenceUntil, "23:59", event.timeZone)?.let { ";UNTIL=${stamp.format(Instant.ofEpochMilli(it))}" }.orEmpty()
                }
                lines += rule
            }
            event.excludedDates.forEach {
                lines += if (event.allDay) "EXDATE;VALUE=DATE:${date(it)}" else "EXDATE$zone:${date(it)}T${time(event.time)}"
            }
            event.guests.forEach { lines += "ATTENDEE:mailto:$it" }
            event.reminders.forEach {
                lines += listOf("BEGIN:VALARM", "ACTION:DISPLAY", "DESCRIPTION:${escape(event.title)}", "TRIGGER:-PT${it}M", "END:VALARM")
            }
            lines += "END:VEVENT"
        }
        lines += "END:VCALENDAR"
        return lines.joinToString("\r\n", transform = ::fold) + "\r\n"
    }

    /** Lança [IllegalArgumentException] com a mensagem do site quando o arquivo não serve. */
    fun import(text: String, subjectId: String, deviceZone: String = ZoneId.systemDefault().id): IcsImport {
        require(text.length <= MAX_BYTES && text.contains("BEGIN:VCALENDAR")) { "Escolha um arquivo .ics de até 2 MB." }
        val unfolded = text.replace(Regex("\\r?\\n[ \\t]"), "")
        val blocks = Regex("BEGIN:VEVENT\\r?\\n([\\s\\S]*?)END:VEVENT").findAll(unfolded).map { it.groupValues[1] }.toList()
        val uidLine = Regex("^UID:(.*?)\\r?$", RegexOption.MULTILINE)
        val unsupportedSeries = blocks
            .filter { Regex("^RECURRENCE-ID[;:]", RegexOption.MULTILINE).containsMatchIn(it) }
            .map { unescape(uidLine.find(it)?.groupValues?.get(1)?.trim().orEmpty()) }
            .toSet()
        require(blocks.size <= 1000) { "Importe no máximo 1000 eventos por arquivo." }
        val events = mutableListOf<StudyEvent>()
        var skipped = 0
        for (block in blocks) {
            val fields = mutableMapOf<String, MutableList<Pair<String, String>>>()
            var inAlarm = false
            for (line in block.split(Regex("\\r?\\n"))) {
                if (line == "BEGIN:VALARM") { inAlarm = true; continue }
                if (line == "END:VALARM") { inAlarm = false; continue }
                if (inAlarm) continue
                val colon = line.indexOf(':')
                if (colon < 0) continue
                val head = line.substring(0, colon).split(";")
                fields.getOrPut(head.first()) { mutableListOf() } += head.drop(1).joinToString(";") to line.substring(colon + 1)
            }
            fun field(key: String) = fields[key]?.firstOrNull()?.second.orEmpty()
            val start = fields["DTSTART"]?.firstOrNull()
            val uid = unescape(field("UID"))
            if (uid.isEmpty() || uid == "@olenastudy" || uid.length > (if (uid.endsWith("@olenastudy")) 512 else 200) ||
                uid.any { it.code < 32 } || uid in unsupportedSeries
            ) { skipped++; continue }
            fun part(value: String, from: Int, to: Int) = value.substring(from.coerceAtMost(value.length), to.coerceAtMost(value.length))
            fun parse(value: String) = DateAndTime(
                "${part(value, 0, 4)}-${part(value, 4, 6)}-${part(value, 6, 8)}",
                if (value.contains("T")) "${part(value, 9, 11)}:${part(value, 11, 13)}" else "00:00",
            )
            val zone = start?.let { Regex("TZID=([^;]+)").find(it.first)?.groupValues?.get(1) }
            val first = parse(start?.second.orEmpty())
            val end = parse(field("DTEND").ifEmpty { start?.second.orEmpty() })
            if (!Agenda.isValidDate(first.date) || !Agenda.isValidDate(end.date)) { skipped++; continue }
            val allDay = start?.second?.contains("T") != true
            val rule = field("RRULE").split(";").filter { it.isNotEmpty() }.associate {
                val pair = it.split("=")
                pair[0] to pair.getOrElse(1) { "" }
            }
            val freq = rule["FREQ"]?.lowercase()
            // Repetição que não entendemos não pode virar, em silêncio, um evento único.
            if (field("RECURRENCE-ID").isNotEmpty() ||
                (!freq.isNullOrEmpty() && freq !in listOf("daily", "weekly", "monthly", "yearly")) ||
                rule.keys.any { it !in listOf("FREQ", "INTERVAL", "UNTIL", "BYDAY") } ||
                (!rule["BYDAY"].isNullOrEmpty() && freq != "weekly")
            ) { skipped++; continue }
            val frequency = Recurrence.entries.firstOrNull { it.name == freq } ?: Recurrence.none
            val interval = rule["INTERVAL"]?.ifEmpty { null }?.let { it.toIntOrNull() ?: 0 } ?: 1
            val days = rule["BYDAY"]?.split(",")?.map { weekdays.indexOf(it) }.orEmpty()
            val timeZone = if (start?.second?.endsWith("Z") == true) "UTC" else zone ?: deviceZone
            var event = StudyEvent(
                id = if (uid.endsWith("@olenastudy")) uid.dropLast(11) else "ics:$uid",
                title = unescape(field("SUMMARY")).take(120).ifEmpty { "Evento importado" },
                subjectId = subjectId,
                date = first.date,
                time = first.time,
                kind = if (field("X-OLENA-KIND") == "study") "study" else "appointment",
                allDay = allDay,
                endDate = if (allDay && field("DTEND").isNotEmpty()) Agenda.addDays(end.date, -1) else end.date,
                endTime = end.time,
                timeZone = timeZone,
                description = unescape(field("DESCRIPTION")).take(4000),
                location = unescape(field("LOCATION")).take(300),
                links = if (Calendar.safeWebLink(field("URL"))) listOf(field("URL")) else emptyList(),
                recurrenceFrequency = frequency,
                recurrenceInterval = interval,
                recurrenceUntil = rule["UNTIL"]?.ifEmpty { null }?.let { parse(it).date },
                recurrenceDays = days,
                excludedDates = fields["EXDATE"].orEmpty().flatMap { entry -> entry.second.split(",").map { parse(it).date } },
                guests = fields["ATTENDEE"].orEmpty()
                    .map { it.second.replace(Regex("^mailto:", RegexOption.IGNORE_CASE), "") }
                    .filter { Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$").matches(it) },
                reminders = Regex("TRIGGER:-PT(\\d+)M").findAll(block)
                    .mapNotNull { it.groupValues[1].toIntOrNull() }.filter { it <= 10080 }.take(5).toList(),
            )
            if (field("DTEND").isEmpty() && !allDay) {
                val fallback = Calendar.end(event.copy(endDate = null, endTime = null, durationMinutes = 30))
                event = event.copy(endDate = fallback.date, endTime = fallback.time)
            }
            val until = rule["UNTIL"].orEmpty()
            if (until.endsWith("Z") && Calendar.zoneOf(timeZone) != null) {
                val value = parse(until)
                val seconds = part(until, 13, 15).ifEmpty { "00" }
                runCatching { Instant.parse("${value.date}T${value.time}:${seconds}Z") }.getOrNull()?.let {
                    event = event.copy(recurrenceUntil = Calendar.zoned(it.toEpochMilli(), timeZone).date)
                }
            }
            if (Calendar.validate(event) != null) { skipped++; continue }
            val total = if (event.allDay) {
                (ChronoUnit.DAYS.between(LocalDate.parse(event.date), LocalDate.parse(event.endDate)).toInt() + 1) * 1440
            } else {
                val finish = Calendar.instant(event.endDate!!, event.endTime!!, event.timeZone)
                val begin = Calendar.instant(event.date, event.time, event.timeZone)
                if (finish == null || begin == null) { skipped++; continue }
                Math.round((finish - begin) / 60000.0).toInt()
            }
            if (event.kind == "study" && total > 180) { skipped++; continue }
            events += event.copy(calendarDurationMinutes = total, durationMinutes = total.coerceAtMost(180))
        }
        return IcsImport(events, skipped)
    }
}
