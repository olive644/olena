package olenastudy.app.domain.agenda

import java.time.DayOfWeek
import java.time.LocalDate

/** Matéria que aparece nas listas da Agenda. */
data class SubjectOption(val value: String, val label: String)

/** Matéria já gravada no espaço de estudos da conta. */
data class WorkspaceSubject(val id: String, val name: String)

/** Matérias, como em src/domain/agenda-subjects.ts: as das ilhas, reaproveitando as que a conta já tem. */
object AgendaSubjects {
    const val NONE = "Sem matéria"
    private val islands = listOf(
        "english" to "Inglês", "portuguese" to "Português", "chemistry" to "Química",
        "biology" to "Biologia", "mathematics" to "Matemática", "programming" to "Programação",
    )

    fun options(subjects: List<WorkspaceSubject> = emptyList()): List<SubjectOption> = islands.map { (island, label) ->
        val existing = subjects.firstOrNull {
            it.name.trim().equals(label, ignoreCase = true) || (island == "english" && it.id == "subject-english")
        }
        SubjectOption(existing?.id ?: "subject-island-$island", label)
    }

    fun name(subjects: List<WorkspaceSubject>, id: String): String =
        options(subjects).firstOrNull { it.value == id }?.label ?: subjects.firstOrNull { it.id == id }?.name ?: NONE

    fun color(event: StudyEvent): String = event.color ?: if (event.kind == "study") "#a779ef" else "#facc15"

    fun color(task: StudyTask): String = task.color ?: "#38a4ad"
}

/** Feriados nacionais (src/domain/brazilian-holidays.ts). */
object Holidays {
    private val fixed = mapOf(
        "01-01" to "Confraternização Universal", "04-21" to "Tiradentes", "05-01" to "Dia do Trabalho",
        "09-07" to "Independência do Brasil", "10-12" to "Nossa Senhora Aparecida", "11-02" to "Finados",
        "11-15" to "Proclamação da República", "11-20" to "Dia Nacional de Zumbi e da Consciência Negra", "12-25" to "Natal",
    )

    fun easter(year: Int): LocalDate {
        val a = year % 19
        val b = year / 100
        val c = year % 100
        val d = b / 4
        val e = b % 4
        val f = (b + 8) / 25
        val g = (b - f + 1) / 3
        val h = (19 * a + b - d - g + 15) % 30
        val i = c / 4
        val k = c % 4
        val l = (32 + 2 * e + 2 * i - h - k) % 7
        val m = (a + 11 * h + 22 * l) / 451
        return LocalDate.of(year, (h + l - 7 * m + 114) / 31, ((h + l - 7 * m + 114) % 31) + 1)
    }

    fun of(date: String): String? {
        val day = Agenda.parseDate(date) ?: return null
        return fixed[date.drop(5)] ?: if (day == easter(day.year).minusDays(2)) "Paixão de Cristo" else null
    }
}

/** Datas da grade e pendências (src/domain/agenda.ts). */
object AgendaDates {
    fun week(date: LocalDate): List<LocalDate> {
        val first = date.with(DayOfWeek.MONDAY)
        return List(7) { first.plusDays(it.toLong()) }
    }

    /** As datas que o mês mostra: 5 semanas, ou 6 quando a última ainda tem dias do mês. */
    fun month(date: LocalDate): List<LocalDate> {
        val first = date.withDayOfMonth(1).with(DayOfWeek.MONDAY)
        val all = List(42) { first.plusDays(it.toLong()) }
        return if (all.drop(35).any { it.month == date.month }) all else all.take(35)
    }

    fun overdue(tasks: List<StudyTask>, today: String): List<StudyTask> =
        tasks.filter { !it.completed && Agenda.isValidDate(it.dueDate) && it.dueDate < today }

    fun orderedRange(first: String, last: String): Pair<String, String> = if (first <= last) first to last else last to first
}

/** Um bloco na grade de horas. Minutos desde a meia-noite; a altura é em unidades de 48 por hora. */
data class DayBlock(val shown: DisplayEvent, val start: Int, val finish: Int, val height: Float, val lane: Int, val lanes: Int)

/** Divide os compromissos que se sobrepõem em colunas (src/domain/agenda-grid-layout.ts). */
object DayLayout {
    fun of(events: List<DisplayEvent>, date: String): List<DayBlock> {
        val entries = events.map { shown ->
            val event = shown.event
            val viewStart = Agenda.occurrenceOn(event, date) ?: date
            val end = Calendar.end(event, viewStart)
            val start = if (viewStart < date) 0 else Calendar.minutesOfDay(event.time)
            val finish = if (end.date > date) 1440 else Calendar.minutesOfDay(end.time)
            val minimum = if (event.attachments.any { it.mime.startsWith("image/") }) 96f else 48f
            DayBlock(shown, start, finish, maxOf(minimum, (finish - start) / 60f * 48f), 0, 1)
        }.sortedWith(compareBy<DayBlock> { it.start }.thenByDescending { it.finish })
        val result = mutableListOf<DayBlock>()
        val group = mutableListOf<DayBlock>()
        val laneEnds = mutableListOf<Float>()
        var groupEnd = -1f
        fun flush() {
            result += group.map { it.copy(lanes = laneEnds.size) }
            group.clear()
            laneEnds.clear()
        }
        for (entry in entries) {
            if (entry.start >= groupEnd) flush()
            val drawnEnd = entry.start + entry.height / 48f * 60f
            var lane = laneEnds.indexOfFirst { it <= entry.start }
            if (lane == -1) {
                lane = laneEnds.size
                laneEnds += drawnEnd
            } else laneEnds[lane] = drawnEnd
            group += entry.copy(lane = lane)
            groupEnd = maxOf(if (group.size == 1) -1f else groupEnd, drawnEnd)
        }
        flush()
        return result
    }
}

/** Ajuste de duração pelo relógio (src/domain/agenda-duration.ts). */
fun durationFromDial(current: Int, hours: Boolean, mark: Int, max: Int): Int {
    val cycle = if (hours) 12 else 60
    val scale = if (hours) 60 else 1
    var delta = mark - (current / scale) % cycle
    if (delta > cycle / 2) delta -= cycle
    if (delta < -cycle / 2) delta += cycle
    return (current + delta * scale).coerceIn(1, max)
}
