package olenastudy.app.domain.plan

import java.text.Normalizer
import kotlin.random.Random

private fun plain(text: String) = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")

/** Adição e subtração do começo ao avançado: cada estrada é um nível, com explicação e contas próprias. */
object Stages {
    val names = listOf("primeiros passos", "dezenas e o vai um", "centenas e reagrupamento", "o número que falta", "problemas e expressões")

    private val concepts = listOf(
        "Somar é juntar quantidades. Subtrair é tirar uma parte e ver quanto sobra. Na soma a ordem não muda o resultado: 3 + 5 é igual a 5 + 3. Na subtração a ordem muda.",
        "Em contas com dezenas, some as unidades primeiro. Se passar de 9, uma dezena vai para a coluna ao lado: é o vai um. Na subtração, quando a unidade de cima é menor, pegue uma dezena emprestada.",
        "Com centenas o processo se repete coluna por coluna: unidades, dezenas, centenas. Alinhe os números pela direita e resolva uma coluna de cada vez, levando ou pegando emprestado quando precisar.",
        "Adição e subtração são operações inversas. Para achar o número que falta numa soma, subtraia a parte conhecida do total. Para achar o que foi tirado, subtraia o resto do valor inicial.",
        "Num problema, descubra se a situação junta ou tira. Em expressões só com mais e menos, resolva da esquerda para a direita, e resolva os parênteses antes.",
    )

    private val others = listOf(
        "Pense na reta numérica: somar é andar para a direita, subtrair é andar para a esquerda. Em 6 + 3, comece no 6 e ande três casas.",
        "Decomponha o número: 47 + 38 é 40 + 30 mais 7 + 8, ou seja, 70 + 15 = 85. Na subtração, tire primeiro as dezenas e depois as unidades.",
        "Arredonde para facilitar: 398 + 256 é 400 + 256 menos 2, que dá 654. Depois corrija o que foi arredondado.",
        "Confira sempre com a operação contrária: se 15 - 6 = 9, então 9 + 6 = 15.",
        "Palavras como ganhou, chegaram e juntou pedem soma. Palavras como gastou, saíram e perdeu pedem subtração.",
    )

    fun applies(plan: StudyPlan): Boolean {
        val named = plain((plan.topics + plan.materials.map { it.name } + plan.sessions.map { it.title }).joinToString(" | "))
        if (named.split("|").any { "adic" in it && "subtr" in it }) return true
        return plan.questions.isNotEmpty() && plan.questions.all { Regex("Quanto é \\d+ [+-] \\d+\\?").matches(it.text) }
    }

    /** O nível da estrada: com menos estradas que níveis, elas se espalham do primeiro ao último. */
    fun level(road: Int, count: Int): Int = when {
        count <= 1 -> 0
        count >= names.size -> road * names.size / count
        else -> road * (names.size - 1) / (count - 1)
    }

    fun titles(count: Int): List<String> {
        val seen = mutableMapOf<Int, Int>()
        return List(count) { road ->
            val level = level(road, count)
            val turn = (seen[level] ?: 0) + 1
            seen[level] = turn
            val name = names[level].replaceFirstChar { it.uppercase() }
            if (turn == 1) name else "$name $turn"
        }
    }

    private fun question(level: Int, turn: Int, random: Random): Question {
        fun options(right: Int, text: String, why: String) =
            Question(text, right.toString(), listOf((right + if (level < 2) 1 else 10).toString(), (if (right > 1) right - 1 else right + 2).toString()), "Releia a explicação.", why)

        fun sum(a: Int, b: Int) = options(a + b, "Quanto é $a + $b?", "Juntando $b a $a chegamos a ${a + b}. Conferindo: ${a + b} - $b = $a.")
        fun less(a: Int, b: Int) = options(a - b, "Quanto é $a - $b?", "Tirando $b de $a sobram ${a - b}. Conferindo: ${a - b} + $b = $a.")
        val add = turn % 2 == 0
        return when (level) {
            0 -> random.nextInt(2, 13).let { a -> random.nextInt(1, a).let { b -> if (add) sum(a, b) else less(a + b, b) } }
            1 -> random.nextInt(16, 70).let { a -> random.nextInt(6, 29).let { b -> if (add) sum(a, b) else less(a + b, b) } }
            2 -> random.nextInt(150, 800).let { a -> random.nextInt(67, 399).let { b -> if (add) sum(a, b) else less(a + b, b) } }
            3 -> {
                val a = random.nextInt(8, 90)
                val b = random.nextInt(5, 60)
                if (add) options(b, "Qual número completa: $a + ? = ${a + b}", "A parte que falta é o total menos o que já existe: ${a + b} - $a = $b.")
                else options(a + b, "Qual número completa: ? - $b = $a", "O valor inicial é o resto mais o que foi tirado: $a + $b = ${a + b}.")
            }
            else -> {
                val a = random.nextInt(30, 200)
                val b = random.nextInt(10, a)
                val c = random.nextInt(5, 90)
                when (turn % 4) {
                    0 -> options(a - b + c, "Quanto é $a - $b + $c?", "Da esquerda para a direita: $a - $b = ${a - b}, depois ${a - b} + $c = ${a - b + c}.")
                    1 -> options(a - (b - b / 2), "Quanto é $a - ($b - ${b / 2})?", "Primeiro o parêntese: $b - ${b / 2} = ${b - b / 2}. Depois $a - ${b - b / 2} = ${a - (b - b / 2)}.")
                    2 -> options(a - b + c, "Ana tinha $a figurinhas, deu $b e depois ganhou $c. Com quantas ficou?", "Deu é subtrair, ganhou é somar: $a - $b + $c = ${a - b + c}.")
                    else -> options(a + c - b, "Um ônibus saiu com $a pessoas, subiram $c e desceram $b. Quantas seguem?", "Subiram soma, desceram subtrai: $a + $c - $b = ${a + c - b}.")
                }
            }
        }
    }

    /** A aula da estrada: dezesseis contas diferentes, quatro por círculo, das mais fáceis às mais difíceis. */
    fun lesson(road: Int, count: Int): Lesson {
        val level = level(road, count)
        val random = Random(road * 977 + 13)
        val made = mutableMapOf<String, Question>()
        var turn = 0
        while (made.size < 16 && turn < 400) {
            // A segunda metade já puxa o nível seguinte.
            val question = question(if (made.size >= 12) minOf(level + 1, names.lastIndex) else level, turn++, random)
            made.putIfAbsent(question.text, question)
        }
        val questions = made.values.toList()
        val example = questions.first().let { "${it.text} Resposta: ${it.right}. ${it.why}" }
        val angles = listOf(concepts[level], others[level], "Agora sem pressa: faça a conta, depois confira com a operação contrária antes de responder.")
        return Lesson("Adição e subtração: ${names[level]}", concepts[level], example, others[level], questions, material = true, angles = angles)
    }
}

/** Parte do texto do material que cabe a uma estrada, com explicação e perguntas tiradas dela. */
object Sections {
    private fun sentences(text: String) = text.split(Regex("(?<=[.!?])\\s+|\\n+")).map { it.trim() }
        .filter { it.length in 30..320 && it.count { c -> c == ' ' } >= 4 }.distinct()

    private val word = Regex("\\p{L}{6,}")

    fun lesson(title: String, text: String, asked: List<MaterialQuestion>, road: Int, count: Int): Lesson? {
        val all = sentences(text)
        val total = count.coerceAtLeast(1)
        // Sem texto para dar um trecho a cada estrada, melhor não fingir que há conteúdo novo.
        if (all.size < total * 2) return null
        val own = all.subList(road * all.size / total, (road + 1) * all.size / total)
        val keys = word.findAll(text).map { it.value.lowercase() }.distinct().toList()
        val random = Random(road * 31 + 7)
        val picked = own.mapNotNull { sentence -> word.findAll(sentence).map { it.value }.maxByOrNull { it.length }?.let { sentence to it } }
        fun others(key: String) = keys.filter { it != key.lowercase() }.shuffled(random).take(2)
        val blanks = picked.mapNotNull { (sentence, key) ->
            val wrong = others(key)
            if (wrong.size < 2) null else Question("Complete: ${sentence.replaceFirst(key, "______")}", key.lowercase(), wrong, "Releia o trecho.", "No seu material: $sentence")
        }
        val claims = picked.mapIndexedNotNull { index, (sentence, key) ->
            val truth = index % 2 == 0
            val other = others(key).firstOrNull() ?: return@mapIndexedNotNull null
            val shown = if (truth) sentence else sentence.replaceFirst(key, other)
            Question("Segundo o material, é verdadeiro ou falso: $shown", if (truth) "Verdadeiro" else "Falso",
                listOf(if (truth) "Falso" else "Verdadeiro"), "Releia o trecho.", "O material diz: $sentence")
        }
        val from = road * asked.size / total
        val to = (road + 1) * asked.size / total
        val questions = (asked.subList(from, to).map { it.toQuestion() } + blanks + claims).distinctBy { it.text }
        if (questions.size < 4) return null
        val explanation = own.take(4).joinToString(" ")
        val second = own.drop(4).take(4).joinToString(" ").ifEmpty { own.takeLast(3).joinToString(" ") }
        return Lesson(title, explanation, own.first(), "Em uma frase por vez: " + own.take(3).joinToString(" • "), questions,
            material = true, angles = listOf(explanation, second, own.takeLast(3).joinToString(" ")))
    }
}

/** As aulas de um círculo: é daqui que a tela tira a explicação e as perguntas. */
fun planLessons(plan: StudyPlan, lessons: Map<String, Lesson>, road: Int, step: PlanStep): List<Lesson> {
    val count = plan.sessions.size
    if (Stages.applies(plan)) return listOf(Stages.lesson(road, count))
    if (plan.questions.isNotEmpty()) {
        val title = plan.sessions[road].title
        return listOf(Sections.lesson(title, plan.text, plan.questions, road, count) ?: materialLesson(title, plan.questions, road))
    }
    // A prova junta o que já passou; as práticas, só o desta estrada.
    val roads = if (step == PlanStep.Exam) 0..road else road..road
    return roads.flatMap { Lessons.forRoad(lessons, plan.topics, count, it) }.distinctBy { it.concept }
}
