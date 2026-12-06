package olenastudy.app.domain.english

class EnglishEvidence(val id: Int, val correct: Boolean)

/** Entrada da seleção (`EnglishSelection` da web): curriculum 5 só vale na parte 0 (trilha A1). */
class EnglishSelection(val curriculum: Int?, val part: Int?, val solved: List<Int>, val recent: List<EnglishEvidence>, val exclude: List<Int>)

class NextEnglish(val id: Int, val difficulty: Int, val recovery: Boolean)

/**
 * `nextEnglishQuestion`: apoio didático determinístico (não prevê nível certificado). Começa com compreensão
 * apoiada, sobe a exigência com acertos recentes, desce e volta à habilidade do erro, evita repetir o contexto e
 * intercala uma revisão a cada seis acertos. É o mesmo algoritmo que a web usa quando a rede falha.
 */
object EnglishAdaptive {
    fun next(rules: EnglishRules, input: EnglishSelection): NextEnglish {
        val recent = input.recent.takeLast(6)
        val success = recent.count { it.correct }
        val last = recent.lastOrNull()
        val part = input.part ?: 0
        val solved = input.solved.toSet()
        val excluded = input.exclude.toSet()
        if (input.curriculum == 5 && part == 0) {
            val counts = List(6) { unit -> input.solved.count { rules.a1Unit(it) == unit } }
            val unit = counts.indexOfFirst { it < EnglishRules.A1_UNIT_TARGET }
            val selectedUnit = if (unit < 0) counts.indexOf(counts.min()) else unit
            val wrong = last?.takeIf { !it.correct }
            val targetUnit = if (wrong != null) rules.a1Unit(wrong.id) else selectedUnit
            val difficulty = minOf(3, counts[targetUnit] / 4)
            val candidates = (0 until rules.a1Bank).filter { it !in excluded }.toMutableList()
            if (wrong == null && recent.size == 6 && recent.all { it.correct } && input.exclude.size % 6 == 0) {
                val review = candidates.filter { it in solved && recent.none { e -> e.id == it } }
                val id = review.getOrNull((input.exclude.size / 6) % maxOf(1, review.size))
                if (id != null) return NextEnglish(id, rules.a1Difficulty(id), false)
            }
            fun score(id: Int): Long =
                (if (rules.a1Unit(id) != targetUnit) 100000L else 0L) +
                    (if (input.recent.any { e -> if (id < 120 && e.id < 120) id / 4 == e.id / 4 else id == e.id }) 20000L else 0L) +
                    (if (id in solved) (if (wrong != null) 100L else 10000L) else 0L) +
                    Math.abs(rules.a1Difficulty(id) - (if (wrong != null) maxOf(0, rules.a1Difficulty(wrong.id) - 1) else difficulty)) * 1000L +
                    (if (id < 120) 500L else 0L) +
                    Math.abs((id % 4) - (if (wrong != null) 0 else minOf(3, success / 2))) * 10L
            candidates.sortWith(compareBy<Int>({ score(it) }, { it }))
            return NextEnglish(candidates.firstOrNull() ?: 120, difficulty, wrong != null)
        }
        var difficulty = 0
        while (difficulty < 5 && input.solved.count { rules.difficulty(part, it) == difficulty } >= 6) difficulty++
        if (last != null) {
            val previous = rules.difficulty(part, last.id)
            if (recent.size == 6 && recent.all { it.correct && rules.difficulty(part, it.id) == previous }) difficulty = maxOf(difficulty, minOf(5, previous + 1))
            if (!last.correct) difficulty = maxOf(0, previous - if (recent.size >= 2 && recent.takeLast(2).all { !it.correct }) 1 else 0)
        }
        val format = if (last != null && !last.correct) maxOf(0, (last.id % 4) - 1) else minOf(3, success / 2)
        val failedScene = if (last != null && !last.correct) last.id / 4 else null
        var candidates = (0 until rules.bankSize(part)).filter { it !in excluded }
        val accessible = candidates.filter { rules.difficulty(part, it) <= difficulty + 1 }
        if (accessible.isNotEmpty()) candidates = accessible
        val seenContexts = (input.exclude + input.recent.map { it.id }).map { rules.context(part, it / 4) }.toSet()
        val reviewDue = recent.size == 6 && recent.all { it.correct } && input.exclude.size % 6 == 0
        if (reviewDue) {
            val recentContexts = recent.map { rules.context(part, it.id / 4) }.toSet()
            val review = candidates.filter { it in solved && rules.context(part, it / 4) !in recentContexts && rules.difficulty(part, it) <= difficulty }
            if (review.isNotEmpty()) candidates = review
        }
        val recoverySkill = if (failedScene != null) rules.skill(part, failedScene) else -1
        val failedContext = failedScene?.let { rules.context(part, it) }
        fun score(id: Int): Long {
            val scene = id / 4
            val variety = (if (rules.context(part, scene) == failedContext) 1_000_000L else 0L) +
                (if (recoverySkill >= 0 && rules.skill(part, scene) != recoverySkill) 100_000L else 0L) +
                (if (rules.context(part, scene) in seenContexts) 20_000L else 0L)
            return variety +
                (if (reviewDue && id !in solved) 12_000L else 0L) +
                (if (id in solved) (if (last != null && !last.correct) 200L else 10_000L) else 0L) +
                Math.abs(rules.difficulty(part, id) - difficulty) * 1000L +
                Math.abs((id % 4) - format) * 100L +
                (if (failedScene != null) Math.abs(id / 4 - failedScene).toLong() else (id / 4).toLong())
        }
        val sorted = candidates.sortedWith(compareBy<Int>({ score(it) }, { it }))
        return NextEnglish(sorted.firstOrNull() ?: 0, difficulty, last != null && !last.correct)
    }
}
