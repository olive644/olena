package olenastudy.app.domain.plan

import java.text.Normalizer
import kotlin.random.Random

/** Perguntas montadas a partir das próprias aulas: a resposta certa sai do texto da aula, sem inventar nada. */
enum class Derived { Meaning, Sample, Name, Example, TrueConcept, TrueExample }

private fun stems(topic: String) =
    Regex("\\p{L}{4,}").findAll(topic).map { it.value.lowercase().let { word -> word.take(maxOf(4, word.length - 2)) } }.toList()

/** Esconde no texto as palavras que entregariam o nome do assunto. */
internal fun masked(text: String, topic: String): String {
    val hidden = stems(topic)
    return Regex("\\p{L}+").replace(text) { match -> if (hidden.any { match.value.lowercase().startsWith(it) }) "____" else match.value }
}

/** Nulo quando o banco não tem outra aula para servir de alternativa errada. */
fun derivedQuestion(lesson: Lesson, pool: List<Lesson>, kind: Derived): Question? {
    val random = Random(lesson.concept.hashCode() * 31 + kind.ordinal)
    val others = pool.filter { it.concept != lesson.concept && it.topic != lesson.topic }.distinctBy { it.concept }.shuffled(random).take(2)
    if (others.isEmpty()) return null
    val summary = "${lesson.topic}: ${lesson.concept} Exemplo: ${lesson.example}"
    fun truth(stem: String, right: String, wrong: (Lesson) -> String): Question {
        val real = random.nextBoolean()
        val other = others.first()
        val statement = if (real) right else wrong(other)
        val verdict = if (real) "A frase é mesmo sobre ${lesson.topic}." else "A frase é sobre ${other.topic}, não sobre ${lesson.topic}."
        return Question("Verdadeiro ou falso? $stem ${lesson.topic}: “$statement”", if (real) "Verdadeiro" else "Falso",
            listOf(if (real) "Falso" else "Verdadeiro"), masked(lesson.again, lesson.topic), "$verdict O certo: $summary")
    }
    return when (kind) {
        Derived.Meaning -> Question("Qual frase explica ${lesson.topic}?", masked(lesson.concept, lesson.topic),
            others.map { masked(it.concept, it.topic) }, lesson.again, summary)
        Derived.Sample -> Question("Qual exemplo combina com ${lesson.topic}?", lesson.example, others.map { it.example }, lesson.again, summary)
        Derived.Name -> Question("Qual assunto é este? “${masked(lesson.concept, lesson.topic)}”", lesson.topic, others.map { it.topic },
            masked(lesson.again, lesson.topic), summary)
        Derived.Example -> Question("De qual assunto é este exemplo? “${masked(lesson.example, lesson.topic)}”", lesson.topic, others.map { it.topic },
            masked(lesson.again, lesson.topic), summary)
        Derived.TrueConcept -> truth("Isto explica", masked(lesson.concept, lesson.topic)) { masked(it.concept, it.topic) }
        Derived.TrueExample -> truth("Este é um exemplo de", masked(lesson.example, lesson.topic)) { masked(it.example, it.topic) }
    }
}

/** A justificativa do "Por quê?": a escrita para a pergunta ou, sem ela, a dica com o conceito e o exemplo da aula. */
fun whyOf(question: Question, lesson: Lesson?): String = when {
    question.why.length > 10 -> question.why
    question.why.isNotEmpty() -> "A resposta certa é “${question.right}”. ${question.why}"
    lesson == null -> "A resposta certa é “${question.right}”. ${question.hint}"
    else -> "A resposta certa é “${question.right}”. ${question.hint}"
}

/** XP de cada etapa, proporcional aos acertos, com um mínimo por ter feito. */
fun planXp(step: PlanStep, accuracy: Int): Int {
    val base = when (step) { PlanStep.Practice -> 10; PlanStep.Reinforce -> 15; PlanStep.Master -> 20; PlanStep.Write -> 20; PlanStep.Exam -> 40 }
    return (base * accuracy.coerceIn(20, 100) + 50) / 100
}

/** Abaixo disso o resultado oferece refazer. */
const val LOW_SCORE = 70

data class WritingGrade(val found: List<String>, val missing: List<String>, val score: Int)

private fun plain(text: String) = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")

private val Filler = setOf("quando", "tambem", "porque", "depois", "apenas", "sempre", "muitas", "muitos", "outras", "outros", "entre", "sobre",
    "como", "para", "pela", "pelo", "essa", "esse", "esta", "este", "cada", "mais", "menos", "onde", "qual", "toda", "todo", "pode", "podem", "mesmo")

/** As palavras principais do conceito, que uma boa explicação costuma usar. */
fun keyWords(concept: String): List<String> =
    Regex("\\p{L}{5,}").findAll(concept).map { it.value.lowercase() }.filter { plain(it) !in Filler }.distinctBy { plain(it).take(5) }.take(8).toList()

/**
 * Corrige um texto digitado pelas palavras principais: usar 60% delas já vale a nota cheia. Não entende o sentido da
 * frase, e a tela diz isso; texto curto demais vale metade.
 */
fun gradeWriting(answer: String, concept: String): WritingGrade {
    val said = Regex("\\p{L}+").findAll(plain(answer)).map { it.value }.toList()
    val keys = keyWords(concept)
    val (found, missing) = keys.partition { key -> val stem = plain(key).let { it.take(maxOf(4, it.length - 2)) }; said.any { it.startsWith(stem) } }
    val needed = ((keys.size * 6 + 9) / 10).coerceAtLeast(1)
    var score = (found.size * 100 / needed).coerceAtMost(100)
    if (said.size < 8) score /= 2
    return WritingGrade(found, missing, score)
}

/** Afirmações de verdadeiro ou falso tiradas das perguntas das aulas, metade certa e metade errada. */
fun trueFalse(lessons: List<Lesson>, count: Int = 8, offset: Int = 0): List<Question> =
    lessons.flatMap { lesson -> (lesson.questions + lesson.harder).map { it to lesson } }
        .distinctBy { it.first.text }.shuffled(kotlin.random.Random(lessons.size * 31 + 5)).take(count)
        .mapIndexed { index, (question, lesson) ->
            val truth = (index + offset) % 2 == 0
            val shown = if (truth) question.right else question.wrong.first()
            val why = whyOf(question, lesson)
            Question(
                "Verdadeiro ou falso? Para “${question.text}”, a resposta é “$shown”.",
                if (truth) "Verdadeiro" else "Falso", listOf(if (truth) "Falso" else "Verdadeiro"),
                "Compare com a explicação.", if (truth) why else "A resposta certa é “${question.right}”. $why",
            )
        }
