package olenastudy.app.domain.notifications

import java.time.LocalDate

/** Degrau alcançado e o próximo de uma marca. Nulo: nada alcançado ainda, ou já no topo. */
data class Step(val reached: Int?, val next: Int?) {
    fun fraction(value: Int): Float = if (next == null) 1f else (value.toFloat() / next).coerceIn(0f, 1f)
}

object Milestones {
    val streak = listOf(3, 7, 14, 30, 50, 100, 200, 365)
    val rounds = listOf(10, 25, 50, 100, 250, 500, 1000, 2500)
    val level = listOf(2, 5, 10, 20, 30, 50, 75, 100)
    val cards = listOf(1, 5, 10, 25, 50, 78)
    val achievements = listOf(1, 5, 10, 25, 50, 100)
    val stardust = listOf(10, 50, 100, 250, 500, 1000)

    fun step(value: Int, ladder: List<Int>) = Step(ladder.lastOrNull { it <= value }, ladder.firstOrNull { it > value })

    /**
     * Degraus que passaram a valer desde [saved]. Marca sem registro anterior só é anotada, sem aviso,
     * e número que ainda não chegou é ignorado.
     */
    fun newlyReached(saved: Map<String, Int>, current: Map<String, Pair<Int?, List<Int>>>): Pair<Map<String, Int>, Map<String, Int>> {
        val reached = current.mapNotNull { (key, mark) ->
            val value = mark.first ?: return@mapNotNull null
            key to (step(value, mark.second).reached ?: 0)
        }.toMap()
        val news = reached.filter { (key, step) -> saved[key]?.let { step > it } == true }
        return news to (saved + reached.mapValues { (key, step) -> maxOf(step, saved[key] ?: 0) })
    }

    /** Maior sequência já feita: dia congelado mantém, mas não conta. */
    fun longestRun(days: Set<LocalDate>, frozen: Set<LocalDate>): Int {
        var best = 0
        var run = 0
        var previous: LocalDate? = null
        for (day in (days + frozen).sorted()) {
            if (previous?.plusDays(1) != day) run = 0
            if (day in days) run++
            best = maxOf(best, run)
            previous = day
        }
        return best
    }
}
