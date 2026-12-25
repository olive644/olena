package olenastudy.app.domain.achievements

import olenastudy.app.domain.plan.StudyPlan

/** O que a conta já fez com o fogo e com as estradas. Só cresce: apagar uma estrada não tira o que foi estudado nela. */
data class TrailStats(
    val streak: Int = 0,
    val days: Int = 0,
    val thaws: Int = 0,
    val duo: Int = 0,
    val steps: Int = 0,
    val stops: Int = 0,
    val roads: Int = 0,
    val subjects: Int = 0,
)

/** Conquistas do fogo e das estradas: os mesmos ids de `trail-achievement-catalog.ts`. */
object TrailAchievements {
    private val families: List<Triple<String, List<Int>, (TrailStats) -> Int>> = listOf(
        Triple("fire-legend", listOf(50, 200, 365, 500), TrailStats::streak),
        Triple("fire-days", listOf(5, 25, 100, 300), TrailStats::days),
        Triple("fire-thaw", listOf(1), TrailStats::thaws),
        Triple("fire-duo", listOf(3, 10, 30, 100), TrailStats::duo),
        Triple("road-steps", listOf(5, 25, 100, 300), TrailStats::steps),
        Triple("road-stops", listOf(1, 10, 40, 120), TrailStats::stops),
        Triple("road-done", listOf(1, 3, 8, 20), TrailStats::roads),
        Triple("road-subjects", listOf(2, 4, 7, 10), TrailStats::subjects),
    )

    val ids: Set<String> = families.flatMap { (family, goals, _) -> goals.map { "$family-$it" } }.toSet()

    fun earned(stats: TrailStats): Set<String> =
        families.flatMap { (family, goals, amount) -> goals.filter { amount(stats) >= it }.map { "$family-$it" } }.toSet()
}

/** O diário das estradas: uma linha por estrada, com o máximo já alcançado nela. */
object RoadLog {
    private data class Line(val id: String, val subject: String, val steps: Int, val stops: Int, val finished: Boolean)

    private fun parse(text: String?): List<Line> = text.orEmpty().lines().mapNotNull { line ->
        val p = line.split("|")
        if (p.size != 5) null else Line(p[0], p[1], p[2].toIntOrNull() ?: return@mapNotNull null, p[3].toIntOrNull() ?: return@mapNotNull null, p[4] == "1")
    }

    fun merge(text: String?, plans: List<StudyPlan>): String {
        val lines = parse(text).associateBy { it.id }.toMutableMap()
        for (plan in plans) {
            val old = lines[plan.id]
            val now = Line(plan.id, plan.subjectId, plan.sessions.sumOf { it.progress }, plan.sessions.count { it.finished }, plan.sessions.isNotEmpty() && plan.finished)
            if (now.steps == 0 && old == null) continue
            lines[plan.id] = now.copy(steps = maxOf(now.steps, old?.steps ?: 0), stops = maxOf(now.stops, old?.stops ?: 0), finished = now.finished || old?.finished == true)
        }
        return lines.values.joinToString("\n") { "${it.id}|${it.subject}|${it.steps}|${it.stops}|${if (it.finished) 1 else 0}" }
    }

    fun stats(text: String?): TrailStats {
        val lines = parse(text)
        return TrailStats(steps = lines.sumOf { it.steps }, stops = lines.sumOf { it.stops }, roads = lines.count { it.finished }, subjects = lines.map { it.subject }.distinct().size)
    }
}
