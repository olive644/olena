package olenastudy.app.domain.plan

/** Quanto a pessoa diz saber de um tópico, e o que o teste rápido confirma. */
object Level {
    const val LITTLE = 0
    const val KNOWN = 1
    const val MASTERED = 2
    val names = listOf("Conheço pouco", "Conheço", "Domino")

    /** O teste rápido tem no máximo este tanto de perguntas. */
    const val TEST_SIZE = 8

    data class Probe(val topic: String, val question: Question)

    /**
     * As perguntas do nível, de uma lista que vai da mais fácil à mais difícil: quem conhece pouco não recebe o
     * terço mais difícil e quem domina pula o terço mais fácil.
     */
    fun window(questions: List<Question>, level: Int): List<Question> {
        val cut = questions.size * 35 / 100
        return when (level) {
            LITTLE -> questions.dropLast(cut)
            MASTERED -> questions.drop(cut)
            else -> questions
        }
    }

    /** Uma ou duas perguntas por tópico: a primeira fácil, a segunda mais difícil. */
    fun test(topics: List<String>, lessons: Map<String, Lesson>): List<Probe> {
        val own = topics.mapNotNull { topic -> lessons[topic]?.let { topic to it } }.take(TEST_SIZE)
        val easy = own.mapNotNull { (topic, lesson) -> lesson.questions.firstOrNull()?.let { Probe(topic, it) } }
        val hard = own.mapNotNull { (topic, lesson) ->
            (lesson.applied.firstOrNull() ?: lesson.harder.firstOrNull())?.let { Probe(topic, it) }
        }
        return (easy + hard.take((TEST_SIZE - easy.size).coerceAtLeast(0))).sortedBy { probe -> topics.indexOf(probe.topic) }
    }

    /**
     * Ajusta o que a pessoa marcou pelo que respondeu. Errar tudo volta para o começo; acertar as duas confirma o
     * domínio; no meio disso fica "Conheço". [answers] traz o tópico e se acertou.
     */
    fun adjust(chosen: Map<String, Int>, answers: List<Pair<String, Boolean>>): Map<String, Int> {
        val result = chosen.toMutableMap()
        answers.groupBy({ it.first }, { it.second }).forEach { (topic, rights) ->
            val said = chosen[topic] ?: LITTLE
            result[topic] = when {
                rights.none { it } -> LITTLE
                rights.all { it } -> if (rights.size >= 2) MASTERED else maxOf(said, KNOWN)
                else -> KNOWN
            }
        }
        return result
    }

    /** Outra pergunta do mesmo assunto, para tentar logo depois de errar. */
    fun similar(lesson: Lesson, used: Set<String>): Question? =
        (lesson.bank + lesson.questions + lesson.harder).firstOrNull { it.text !in used }
            ?: (1..40).firstNotNullOfOrNull { seed -> Generated.question(lesson.topic, 1, seed)?.takeIf { it.text !in used } }

    /** A explicação do erro em passos, só com o que a aula e a pergunta trazem. */
    fun steps(question: Question, lesson: Lesson?): List<Pair<String, String>> = listOfNotNull(
        lesson?.concept?.split(Regex("(?<=[.!?])\\s+"))?.take(2)?.joinToString(" ")?.takeIf { it.isNotBlank() }?.let { "A ideia" to it },
        "Neste caso" to whyOf(question, lesson),
    )
}
