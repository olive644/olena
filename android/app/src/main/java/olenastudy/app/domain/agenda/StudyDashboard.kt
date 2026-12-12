package olenastudy.app.domain.agenda

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/** Uma sessão de foco concluída. [mode] é nulo nas sessões antigas, sem modalidade. */
data class StudySession(val completedAt: Long, val minutes: Int, val mode: String?, val eventId: String? = null, val agendaDate: String? = null, val subjectId: String = "")

data class StudyPractice(val id: String, val completedAt: Long, val answers: Int, val correct: Int, val islandId: String, val islandName: String)

data class StudyItem(val id: String, val title: String, val kind: String?, val createdAt: Long)

/** O que o painel "Meu estudo" lê do espaço de estudos. */
data class StudyData(
    val sessions: List<StudySession> = emptyList(),
    val practice: List<StudyPractice> = emptyList(),
    val shelf: List<StudyItem> = emptyList(),
) {
    companion object {
        private fun JsonObject.text(key: String) = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
        private fun JsonObject.int(key: String) = (this[key] as? JsonPrimitive)?.takeIf { !it.isString }?.intOrNull
        private fun JsonObject.moment(key: String) = text(key)?.let {
            try {
                Instant.parse(it).toEpochMilli()
            } catch (_: DateTimeParseException) {
                null
            }
        }

        private fun rows(root: JsonObject, key: String) = (root[key] as? JsonArray)?.filterIsInstance<JsonObject>().orEmpty()

        /** Só os campos que o painel usa; o resto do espaço de estudos (cadernos, materiais) não é copiado. */
        fun projection(root: JsonObject): JsonObject {
            fun keep(key: String, vararg fields: String) = JsonArray(rows(root, key).map { row -> JsonObject(row.filterKeys { it in fields }) })
            return JsonObject(mapOf(
                "focusSessions" to keep("focusSessions", "completedAt", "durationMinutes", "mode", "agendaEventId", "agendaDate", "subjectId"),
                "practiceActivities" to keep("practiceActivities", "id", "completedAt", "answers", "correct", "islandId", "islandName"),
                "notebooks" to keep("notebooks", "id", "title", "kind", "createdAt"),
            ))
        }

        fun parse(root: JsonObject): StudyData = StudyData(
            sessions = rows(root, "focusSessions").mapNotNull {
                val minutes = it.int("durationMinutes")?.takeIf { value -> value > 0 } ?: return@mapNotNull null
                StudySession(it.moment("completedAt") ?: return@mapNotNull null, minutes, it.text("mode"), it.text("agendaEventId"), it.text("agendaDate"), it.text("subjectId").orEmpty())
            },
            practice = rows(root, "practiceActivities").mapNotNull {
                val answers = it.int("answers")?.takeIf { value -> value > 0 } ?: return@mapNotNull null
                StudyPractice(it.text("id") ?: return@mapNotNull null, it.moment("completedAt") ?: return@mapNotNull null, answers, it.int("correct") ?: 0, it.text("islandId").orEmpty(), it.text("islandName").orEmpty())
            },
            shelf = rows(root, "notebooks").mapNotNull {
                StudyItem(it.text("id") ?: return@mapNotNull null, it.text("title").orEmpty(), it.text("kind"), it.moment("createdAt") ?: return@mapNotNull null)
            },
        )
    }
}

enum class StudyCategory { Timer, Pomodoro, Notes, Islands }

data class ChartItem(val label: String, val value: Int)

data class ShelfEntry(val id: String, val title: String, val label: String, val date: String)

data class Dashboard(
    val bars: List<ChartItem>,
    val pie: List<ChartItem>,
    val entries: List<ShelfEntry>,
    val unit: String,
    val barTitle: String,
    val pieTitle: String,
    val note: String,
    val legacy: Int,
)

data class WeekDay(val key: String, val label: String, val active: Boolean)

/** Regras do painel, portadas de agenda-dashboard.ts, agenda-history.ts e agenda-insights.ts. */
object StudyRules {
    fun day(moment: Long, zone: ZoneId): String = Instant.ofEpochMilli(moment).atZone(zone).toLocalDate().toString()

    private fun shortDate(date: String): String = LocalDate.parse(date).let { "${it.dayOfMonth}/${it.monthValue}" }

    fun dashboard(data: StudyData, range: Pair<String, String>, category: StudyCategory, zone: ZoneId): Dashboard {
        fun inside(date: String) = date >= range.first && date <= range.second
        val legacy = data.sessions.count { it.mode == null && inside(day(it.completedAt, zone)) }
        val daily = mutableMapOf<String, Int>()
        val groups = linkedMapOf<String, Int>()
        val entries = mutableListOf<ShelfEntry>()
        fun record(date: String, label: String, amount: Int) {
            if (!inside(date)) return
            daily.merge(date, amount, Int::plus)
            groups.merge(label, amount, Int::plus)
        }
        when (category) {
            StudyCategory.Islands -> data.practice.forEach { record(day(it.completedAt, zone), it.islandName, it.answers) }
            StudyCategory.Notes -> data.shelf.forEach {
                val date = day(it.createdAt, zone)
                if (!inside(date)) return@forEach
                val label = when {
                    it.kind == "note" -> "Notes"
                    it.kind != null -> "Pastas"
                    else -> "Cadernos"
                }
                record(date, label, 1)
                entries += ShelfEntry(it.id, it.title, label, date)
            }
            else -> {
                val mode = if (category == StudyCategory.Timer) "timer" else "pomodoro"
                data.sessions.filter { it.mode == mode }.forEach {
                    val date = day(it.completedAt, zone)
                    record(date, shortDate(date), it.minutes)
                }
            }
        }
        val start = LocalDate.parse(range.first)
        val count = ChronoUnit.DAYS.between(start, LocalDate.parse(range.second)).toInt() + 1
        val dates = List(count.coerceAtLeast(0)) { start.plusDays(it.toLong()).toString() }
        val size = maxOf(1, (dates.size + 6) / 7)
        val bars = dates.chunked(size).map { group ->
            val label = if (group.size == 1) shortDate(group.first()) else "${shortDate(group.first())} a ${shortDate(group.last())}"
            ChartItem(label, group.sumOf { daily[it] ?: 0 })
        }
        val ranked = groups.map { ChartItem(it.key, it.value) }.sortedByDescending { it.value }
        val pie = ranked.take(4) + if (ranked.size > 4) listOf(ChartItem("Outras", ranked.drop(4).sumOf { it.value })) else emptyList()
        val notes = category == StudyCategory.Notes
        val islands = category == StudyCategory.Islands
        return Dashboard(
            bars = bars,
            pie = pie,
            entries = entries,
            unit = if (notes) "itens" else if (islands) "respostas" else "min",
            barTitle = if (notes) "Criações na estante" else if (islands) "Respostas por período" else "Minutos por período",
            pieTitle = if (islands) "Por ilha" else if (notes) "Tipos na estante" else "Por dia",
            note = if (islands) "Atividades registradas por dia. Progresso antigo sem data não entra no filtro."
            else if (notes) "Cadernos, pastas e Notes criados no período. Não mede tempo de escrita."
            else "Sessões com modalidade registrada no intervalo.",
            legacy = if (notes || islands) 0 else legacy,
        )
    }

    /** Dias com foco no intervalo e a maior sequência seguida. */
    fun focusDays(sessions: List<StudySession>, mode: String, range: Pair<String, String>, zone: ZoneId): Pair<Int, Int> {
        val dates = sessions.filter { it.mode == mode }.map { day(it.completedAt, zone) }
            .filter { it >= range.first && it <= range.second }.distinct().sorted()
        var longest = 0
        var streak = 0
        var previous: String? = null
        for (date in dates) {
            streak = if (previous != null && Agenda.addDays(previous, 1) == date) streak + 1 else 1
            longest = maxOf(longest, streak)
            previous = date
        }
        return dates.size to longest
    }

    /** A semana (segunda a domingo) do fim do intervalo. */
    fun week(activeDays: Set<String>, range: Pair<String, String>): List<WeekDay> {
        val monday = AgendaDates.week(LocalDate.parse(range.second)).first()
        return listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom").mapIndexed { index, label ->
            val key = monday.plusDays(index.toLong()).toString()
            WeekDay(key, label, key in activeDays && key >= range.first && key <= range.second)
        }
    }
}
