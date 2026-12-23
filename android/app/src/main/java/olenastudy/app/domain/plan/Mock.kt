package olenastudy.app.domain.plan

import kotlin.random.Random

/** Uma questão do simulado e quanto ela vale. */
data class MockItem(val question: Question, val points: Int)

/** O simulado do fim do plano: junta todas as estradas, com o que foi errado primeiro na escolha. */
object Mock {
    const val SIZE = 15
    const val MISSED = 4

    fun minutes(count: Int) = (count * 3 + 1) / 2

    fun items(plan: StudyPlan, lessons: Map<String, Lesson>): List<MockItem> {
        val applied = lessons.values.flatMap { lesson -> lesson.applied.map { it.text } }.toSet()
        val roads = plan.sessions.indices.map { road ->
            planLessons(plan, lessons, road, PlanStep.Practice).flatMap { lesson ->
                val hard = lesson.harder.map { it.text }.toSet()
                val calculated = (0 until 3).mapNotNull { Generated.question(lesson.topic, 3, road * 50 + it + 7) }
                lesson.applied.map { MockItem(it, 2) } + lesson.facts().map { MockItem(it, if (it.text in hard) 2 else 1) } + calculated.map { MockItem(it, 2) }
            }.filter { it.question.text !in plan.reported }.shuffled(Random(road * 41 + 7))
                // As questões no formato da prova entram primeiro.
                .sortedByDescending { item -> item.question.text in applied }
        }
        // Uma de cada estrada por vez, para nenhuma ficar de fora.
        val turns = (0 until (roads.maxOfOrNull { it.size } ?: 0)).flatMap { at -> roads.mapNotNull { it.getOrNull(at) } }
        val missed = turns.filter { it.question.text in plan.misses }.distinctBy { it.question.text }.take(MISSED)
        val chosen = (missed + turns).fold(emptyList<MockItem>()) { kept, next ->
            if (kept.size >= SIZE || kept.any { sameQuestion(it.question, next.question) }) kept else kept + next
        }
        return chosen.sortedBy { it.points }
    }
}

/** A nota: questões excluídas não contam. [answers] guarda a alternativa escolhida de cada uma, ou nulo. */
data class MockScore(val got: Int, val total: Int) {
    val percent get() = if (total == 0) 0 else (got * 100 + total / 2) / total
}

fun mockScore(items: List<MockItem>, answers: List<String?>, excluded: Set<Int>): MockScore {
    val counted = items.indices.filter { it !in excluded }
    return MockScore(counted.filter { answers.getOrNull(it) == items[it].question.right }.sumOf { items[it].points }, counted.sumOf { items[it].points })
}
