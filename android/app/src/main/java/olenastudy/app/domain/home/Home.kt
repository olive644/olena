package olenastudy.app.domain.home

import java.time.Instant
import java.time.ZoneId
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import olenastudy.app.domain.profile.DailyStreak
import olenastudy.app.domain.profile.ProfileStreaks

private const val DAY_MS = 86_400_000L
private const val ENGLISH_PARTS = 8

/** O que o Espaço do aluno precisa saber das práticas: quando houve resposta e onde foi a última. */
data class PracticeSummary(
    val mathTimes: List<Long> = emptyList(),
    val englishTimes: List<Long> = emptyList(),
    /** Hora e curso da prática de Matemática mais recente. */
    val latestMath: Pair<Long, String>? = null,
    /** Hora e parte da prática de Inglês mais recente. */
    val latestEnglish: Pair<Long, Int>? = null,
) {
    operator fun plus(other: PracticeSummary) = PracticeSummary(
        mathTimes + other.mathTimes,
        englishTimes + other.englishTimes,
        listOfNotNull(latestMath, other.latestMath).maxByOrNull { it.first },
        listOfNotNull(latestEnglish, other.latestEnglish).maxByOrNull { it.first },
    )

    companion object {
        /** Registros no formato do site (`PracticeActivity`). Só conta quem tem resposta e data válida. */
        fun of(activities: List<JsonObject>): PracticeSummary {
            val math = mutableListOf<Pair<Long, String>>()
            val english = mutableListOf<Pair<Long, Int>>()
            for (row in activities) {
                val island = row.text("islandId") ?: continue
                if (((row["answers"] as? JsonPrimitive)?.intOrNull ?: 0) <= 0) continue
                val at = row.text("completedAt")?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() } ?: continue
                if (island == "english") {
                    val attempt = (row["englishAttempt"] ?: row["englishA1Attempt"]) as? JsonObject
                    english += at to ((attempt?.get("part") as? JsonPrimitive)?.intOrNull?.takeIf { it in 0 until ENGLISH_PARTS } ?: 0)
                } else if (Regex("^(math|mathematics)(:|$)").containsMatchIn(island)) {
                    math += at to island.substringAfter(':', "")
                }
            }
            return PracticeSummary(math.map { it.first }, english.map { it.first }, math.maxByOrNull { it.first }, english.maxByOrNull { it.first })
        }

        private fun JsonObject.text(key: String) = (get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content
    }
}

/** Sequência de uma modalidade e quanto falta, em minutos, para ela apagar. */
data class HeroPractice(val streak: Int, val minutesLeft: Int, val expiresAt: Long)

data class HeroPriority(val math: HeroPractice, val english: HeroPractice, val preferEnglish: Boolean)

/** `practiceHeroPriority` do site. */
object PracticeHero {
    /**
     * A sequência é uma só: os dois destaques mostram o mesmo número, o aviso vem na última hora do dia sem
     * atividade e abre a matéria praticada por último.
     */
    fun unified(summary: PracticeSummary, streak: DailyStreak.Status, nowMs: Long, zone: ZoneId): HeroPriority {
        val midnight = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate().plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val left = if (streak.activeToday) Int.MAX_VALUE else Math.floorDiv(midnight - nowMs + 59_999L, 60_000L).toInt()
        val practice = HeroPractice(streak.count, left, midnight)
        fun latest(times: List<Long>) = times.filter { it <= nowMs }.maxOrNull() ?: 0L
        return HeroPriority(practice, practice, latest(summary.englishTimes) > latest(summary.mathTimes))
    }

    fun priority(summary: PracticeSummary, nowMs: Long, zone: ZoneId): HeroPriority {
        fun summarize(times: List<Long>): HeroPractice {
            val valid = times.filter { it <= nowMs }
            val latest = valid.maxOrNull() ?: 0L
            val streak = if (valid.isEmpty() || nowMs - latest >= DAY_MS) 0 else
                ProfileStreaks.daily(valid.map { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }, Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate())
            val left = Math.floorDiv(latest + DAY_MS - nowMs + 59_999L, 60_000L).coerceAtLeast(0L)
            return HeroPractice(streak, left.toInt(), latest + DAY_MS)
        }
        val math = summarize(summary.mathTimes)
        val english = summarize(summary.englishTimes)
        // Quem está para apagar (até 60 min) passa na frente. Empate: a que apaga antes, depois a maior sequência.
        val urgent = listOf(false to math, true to english)
            .filter { it.second.streak > 0 && it.second.minutesLeft <= 60 }
            .sortedWith(compareBy<Pair<Boolean, HeroPractice>> { it.second.expiresAt }.thenByDescending { it.second.streak })
        return HeroPriority(math, english, urgent.firstOrNull()?.first ?: (english.streak > math.streak))
    }
}

/** Última ilha em que a pessoa entrou neste aparelho. */
data class EnteredIsland(val english: Boolean, val part: Int?, val at: Long)

/** Para onde o atalho de ilha leva. */
sealed interface IslandChoice {
    data class English(val part: Int) : IslandChoice
    data class Mathematics(val course: String) : IslandChoice
}

/** `lastIslandOf` do site: a mais recente entre a última entrada e a última prática. Empate fica com a entrada. */
object LastIsland {
    fun of(summary: PracticeSummary, nowMs: Long, entered: EnteredIsland?, courses: List<String>): IslandChoice {
        val english = summary.latestEnglish?.takeIf { it.first <= nowMs }
        val math = summary.latestMath?.takeIf { it.first <= nowMs }
        val englishAt = english?.first ?: -1L
        val mathAt = math?.first ?: -1L
        val fresh = entered != null && entered.at <= nowMs && entered.at >= maxOf(englishAt, mathAt)
        val isEnglish = if (fresh) entered!!.english else englishAt > mathAt
        if (!isEnglish) return IslandChoice.Mathematics(math?.second?.takeIf { it in courses } ?: courses.first())
        val part = if (fresh && entered!!.english && entered.part != null) entered.part else english?.second
        return IslandChoice.English(part?.takeIf { it in 0 until ENGLISH_PARTS } ?: 0)
    }
}
