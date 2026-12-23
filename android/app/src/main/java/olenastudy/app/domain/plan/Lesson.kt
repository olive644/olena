package olenastudy.app.domain.plan

/** Uma pergunta da prática: a certa, as erradas e a dica. */
data class Question(val text: String, val right: String, val wrong: List<String>, val hint: String, val why: String = "") {
    /** As alternativas em ordem embaralhada, a mesma para a mesma [seed]. */
    fun options(seed: Int): List<String> = (listOf(right) + wrong).shuffled(kotlin.random.Random(seed * 31 + text.hashCode()))
}

/** A aula curta de um tópico: o conceito aparece antes das perguntas. */
data class Lesson(val topic: String, val concept: String, val example: String, val again: String, val questions: List<Question>,
    /** Explicação que vai mais fundo, mostrada a partir da segunda etapa. */
    val deeper: String = "",
    /** Continuações do mesmo assunto: a segunda estrada usa a primeira delas, e assim por diante. */
    val parts: List<Lesson> = emptyList(),
    /** Aula montada com o material do aluno: a prática usa só ele. */
    val material: Boolean = false,
    /** Uma explicação por círculo, para cada um trazer algo novo. */
    val angles: List<String> = emptyList(),
    /** Explicações extras do tópico, cada uma com o seu exemplo. */
    val cards: List<Pair<String, String>> = emptyList(),
    /** Perguntas mais difíceis: a primeira é de Fixar, a segunda de Dominar. */
    val harder: List<Question> = emptyList(),
    /** Mais perguntas do tópico, para cada círculo ter as suas. */
    val bank: List<Question> = emptyList(),
    /** Perguntas no formato da prova escolhida (ENEM, vestibular, escola ou concurso). */
    val applied: List<Question> = emptyList(),
    /** Maior que zero quando o conteúdo novo do tópico acabou e a estrada é de revisão. */
    val review: Int = 0,
    /** Pares termo e definição para a atividade de ligar. */
    val pairs: List<Pair<String, String>> = emptyList(),
    /** Atividades de ordenar: o enunciado e os passos na ordem certa. */
    val order: List<Pair<String, List<String>>> = emptyList(),
) {
    /** Tudo o que se pode perguntar, sem duas versões da mesma pergunta. */
    fun facts(): List<Question> = (questions + harder + bank).fold(emptyList()) { kept, next -> if (kept.any { sameQuestion(it, next) }) kept else kept + next }
}

private val Quoted = Regex("[\"“]([^\"”]+)[\"”]")
private fun tokens(text: String) = Regex("[\\p{L}\\p{N}]+|[+*/<>=%-]").findAll(text.lowercase()).map { it.value }.toSet()

/** A mesma pergunta escrita de outro jeito: mesma resposta e o mesmo trecho citado, ou quase as mesmas palavras. */
fun sameQuestion(a: Question, b: Question): Boolean {
    if (!a.right.equals(b.right, ignoreCase = true)) return false
    val quote = Quoted.find(a.text)?.groupValues?.get(1)
    if (quote != null && quote.equals(Quoted.find(b.text)?.groupValues?.get(1), ignoreCase = true)) return true
    val one = tokens(a.text)
    val two = tokens(b.text)
    // Contas com outros números são outra pergunta, mesmo com o mesmo enunciado.
    if (one.filter { it.any(Char::isDigit) }.toSet() != two.filter { it.any(Char::isDigit) }.toSet()) return false
    return one.intersect(two).size * 10 >= one.union(two).size * 8
}

/**
 * Frase para completar, tirada do conceito: [parts] são os trechos entre as lacunas, [answers] a palavra de cada
 * lacuna e [chips] as palavras para escolher, já misturadas.
 */
data class Blank(val topic: String, val parts: List<String>, val answers: List<String>, val chips: List<String>)

private val Word = Regex("\\p{L}{4,}")
private val Common = setOf(
    "quando", "também", "porque", "depois", "apenas", "sempre", "muitas", "muitos", "outras", "outros", "entre", "sobre",
    "formas", "diferentes", "podem", "mesmo", "mesma", "através", "segundo", "primeiro", "partes", "como", "para",
    "pela", "pelo", "essa", "esse", "esta", "este", "cada", "mais", "menos", "onde", "qual", "toda", "todo", "pode",
    "duas", "dois", "suas", "seus", "quem", "isso",
)

private fun words(text: String) = Word.findAll(text).filter { it.value.lowercase() !in Common }.toList()

/** Até duas palavras saem do conceito; as iscas vêm dos conceitos das outras aulas. Nulo se não der para montar. */
fun blankOf(lesson: Lesson, pool: List<Lesson>, seed: Int = 0): Blank? {
    val random = kotlin.random.Random(seed * 31 + lesson.concept.hashCode())
    val found = words(lesson.concept).distinctBy { it.value.lowercase() }
    if (found.isEmpty()) return null
    val long = found.filter { it.value.length >= 6 }.ifEmpty { found }
    val holes = long.shuffled(random).take(if (long.size >= 4) 2 else 1).sortedBy { it.range.first }
    val own = lesson.concept.lowercase()
    val decoys = pool.asSequence().filter { it.concept != lesson.concept }.flatMap { words(it.concept).asSequence() }
        .map { it.value.lowercase() }.distinct().filter { it !in own }.toList().shuffled(random).take(2)
    if (decoys.isEmpty()) return null
    var from = 0
    val parts = buildList {
        holes.forEach { add(lesson.concept.substring(from, it.range.first)); from = it.range.last + 1 }
        add(lesson.concept.substring(from))
    }
    val answers = holes.map { it.value }
    return Blank(lesson.topic, parts, answers, (answers.map { it.lowercase() } + decoys).shuffled(random))
}

object Lessons {
    /** As aulas de uma matéria com os reforços. [read] recebe o caminho do arquivo dentro de assets. */
    fun load(subject: String, exam: String? = null, read: (String) -> String): Map<String, Lesson> {
        val base = runCatching { parse(read("lessons/$subject.txt")) }.getOrDefault(emptyMap())
        // Um reforço com defeito não pode tirar a aula do ar.
        val deep = listOf("deep", "more").fold(base) { all, kind -> runCatching { deepen(all, read("lessons/$subject.$kind")) }.getOrDefault(all) }
        val long = runCatching { continued(deep, read("lessons/$subject.parts")) }.getOrDefault(deep)
        val carded = runCatching { carded(long, read("lessons/$subject.cards")) }.getOrDefault(long)
        val full = runCatching { banked(carded, read("lessons/$subject.bank")) }.getOrDefault(carded)
        val extra = runCatching { extended(full, read("lessons/$subject.extra")) }.getOrDefault(full)
        val linked = runCatching { paired(extra, read("lessons/$subject.pairs")) }.getOrDefault(extra)
        val ordered = runCatching { ordered(linked, read("lessons/$subject.order")) }.getOrDefault(linked)
        return runCatching { applied(ordered, read("lessons/$subject.prova"), exam) }.getOrDefault(ordered)
    }

    /** Cada linha: `Tópico ~ termo|definição ~ termo|definição ...`, com quatro pares ou mais. */
    fun paired(lessons: Map<String, Lesson>, text: String): Map<String, Lesson> {
        val added = text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.associate { line ->
            val cells = line.split("~").map { it.trim() }
            val base = requireNotNull(lessons[cells[0]]) { "Tópico desconhecido: ${cells[0]}" }
            base.concept to cells.drop(1).map { raw ->
                val fields = raw.split("|").map { it.trim() }
                require(fields.size == 2 && fields.all { it.isNotEmpty() }) { "Par incompleto: $raw" }
                fields[0] to fields[1]
            }.also { require(it.size >= 4 && it.map { p -> p.second }.distinct().size == it.size) { "Pares insuficientes: ${cells[0]}" } }
        }
        return lessons.mapValues { (_, lesson) -> lesson.copy(pairs = added[lesson.concept].orEmpty()) }
    }

    /** Cada linha: `Tópico ~ enunciado|passo 1|passo 2|passo 3|...`, com os passos na ordem certa. */
    fun ordered(lessons: Map<String, Lesson>, text: String): Map<String, Lesson> {
        val added = text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.associate { line ->
            val cells = line.split("~").map { it.trim() }
            val base = requireNotNull(lessons[cells[0]]) { "Tópico desconhecido: ${cells[0]}" }
            base.concept to cells.drop(1).map { raw ->
                val fields = raw.split("|").map { it.trim() }
                require(fields.size in 4..6 && fields.all { it.isNotEmpty() }) { "Ordem incompleta: $raw" }
                fields[0] to fields.drop(1)
            }
        }
        return lessons.mapValues { (_, lesson) -> lesson.copy(order = added[lesson.concept].orEmpty()) }
    }

    /** Mais perguntas por tópico, depois do banco: `Tópico ~ pergunta|certa|errada|errada|porquê ~ ...`. */
    fun extended(lessons: Map<String, Lesson>, text: String): Map<String, Lesson> {
        val added = text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.associate { line ->
            val cells = line.split("~").map { it.trim() }
            val base = requireNotNull(lessons[cells[0]]) { "Tópico desconhecido: ${cells[0]}" }
            base.concept to cells.drop(1).map { raw ->
                val fields = raw.split("|").map { it.trim() }
                require(fields.size == 5 && fields.all { it.isNotEmpty() }) { "Pergunta incompleta: $raw" }
                Question(fields[0], fields[1], listOf(fields[2], fields[3]), "Releia a explicação.", fields[4])
            }
        }
        // Pergunta que repete uma já escrita fica de fora.
        return lessons.mapValues { (_, lesson) ->
            val kept = added[lesson.concept].orEmpty().fold(lesson.facts()) { all, next -> if (all.any { sameQuestion(it, next) }) all else all + next }
            lesson.copy(bank = lesson.bank + kept.drop(lesson.facts().size))
        }
    }

    /**
     * Cada linha do arquivo `.prova`: `E|Tópico|pergunta|certa|errada|...|porquê`, com E para ENEM, V para vestibular,
     * S para prova da escola (o padrão) e C para concurso.
     */
    fun applied(lessons: Map<String, Lesson>, text: String, exam: String?): Map<String, Lesson> {
        val code = when (exam) { "ENEM" -> "E"; "Vestibular" -> "V"; "Concurso" -> "C"; else -> "S" }
        val added = text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.map { line ->
            val fields = line.split("|").map { it.trim() }
            require(fields.size >= 7 && fields.all { it.isNotEmpty() }) { "Pergunta incompleta: $line" }
            fields
        }.filter { it[0] == code }.groupBy({ requireNotNull(lessons[it[1]]) { "Tópico desconhecido: ${it[1]}" }.concept }) {
            Question(it[2], it[3], it.subList(4, it.size - 1), "Releia a explicação.", it.last())
        }
        return lessons.mapValues { (_, lesson) -> lesson.copy(applied = added[lesson.concept].orEmpty()) }
    }

    /** Quantas estradas de conteúdo novo cada tópico tem: a primeira e as continuações. */
    fun fresh(lessons: Map<String, Lesson>, topics: List<String>): Map<String, Int> =
        topics.mapNotNull { topic -> lessons[topic]?.let { topic to 1 + it.parts.size } }.toMap()

    /** As aulas da estrada [road] de um plano com [count] estradas. Tópico repetido avança para a continuação. */
    fun forRoad(lessons: Map<String, Lesson>, topics: List<String>, count: Int, road: Int): List<Lesson> {
        fun own(index: Int) = PlanRules.sessionTopics(topics, count, index)
        val found = own(road).mapNotNull { topic -> lessons[topic]?.let { at(it, (0 until road).count { before -> topic in own(before) }) } }
        return found.ifEmpty {
            val all = lessons.values.distinctBy { it.concept }
            List(minOf(2, all.size)) { all[(road * 2 + it) % all.size] }
        }
    }

    /** Junta o arquivo `.deep`: `assunto ~ explicação ~ pergunta|certa|errada|errada|porquê ~ ...`. */
    fun deepen(lessons: Map<String, Lesson>, text: String): Map<String, Lesson> {
        val more = text.lineSequence().filter { it.isNotBlank() }.map { line -> line.split("~").map { it.trim() } }.associateBy { it.first() }
        return lessons.mapValues { (_, lesson) ->
            val parts = lessons.entries.filter { it.value.concept == lesson.concept }.firstNotNullOfOrNull { more[it.key] } ?: return@mapValues lesson
            val harder = parts.drop(2).map { it.split("|") }.filter { it.size == 5 }
                .map { Question(it[0], it[1], listOf(it[2], it[3]), "Releia a explicação deste assunto.", it[4]) }
            lesson.copy(deeper = parts.getOrElse(1) { "" }.ifEmpty { lesson.deeper }, harder = lesson.harder + harder)
        }
    }

    /**
     * Uma aula por linha em assets/lessons/<matéria>.txt:
     * nomes do tópico (separados por ;) ~ conceito ~ exemplo ~ explicação simples ~ pergunta|certa|errada|errada|dica|justificativa ~ ... (a justificativa é opcional)
     */
    /** Cada linha é uma continuação: `Tópico ~ explicação ~ exemplo ~ pergunta|certa|errada|errada|porquê ~ ...`. */
    fun continued(lessons: Map<String, Lesson>, text: String): Map<String, Lesson> {
        val added = mutableMapOf<String, List<Lesson>>()
        text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.forEach { line ->
            val cells = line.split("~").map { it.trim() }
            val base = requireNotNull(lessons[cells[0]]) { "Tópico desconhecido: ${cells[0]}" }
            val questions = cells.drop(3).map { raw ->
                val fields = raw.split("|").map { it.trim() }
                require(fields.size == 5 && fields.all { it.isNotEmpty() }) { "Pergunta incompleta: $raw" }
                Question(fields[0], fields[1], listOf(fields[2], fields[3]), "Releia a explicação.", fields[4])
            }
            require(questions.size >= 6) { "Parte curta: ${cells[0]}" }
            added[base.concept] = added[base.concept].orEmpty() + Lesson(base.topic, cells[1], cells[2], questions.take(2).joinToString(" ") { "${it.text} ${it.right}. ${it.why}" }, questions)
        }
        return lessons.mapValues { (_, lesson) -> lesson.copy(parts = added[lesson.concept].orEmpty()) }
    }

    /** A aula na [turn]-ésima vez em que o tópico aparece no plano, para nenhuma estrada repetir a anterior. */
    fun at(lesson: Lesson, turn: Int): Lesson {
        if (turn <= 0) return lesson
        lesson.parts.getOrNull(turn - 1)?.let { part ->
            val shift = if (lesson.pairs.isEmpty()) 0 else turn % lesson.pairs.size
            return part.copy(topic = lesson.topic, pairs = lesson.pairs.drop(shift) + lesson.pairs.take(shift), order = lesson.order)
        }
        // Sem continuação escrita: revisão por outro ângulo, começando pelo que é mais difícil.
        val pool = (lesson.harder + lesson.questions).distinctBy { it.text + it.right }
        val start = (turn - 1 - lesson.parts.size) * 3 % pool.size.coerceAtLeast(1)
        val angle = if (turn % 2 == 1 && lesson.deeper.isNotEmpty()) lesson.deeper else lesson.again.ifEmpty { lesson.concept }
        return lesson.copy(concept = "Revisão. " + angle, questions = pool.drop(start) + pool.take(start), harder = emptyList(), deeper = "", applied = emptyList(), review = turn - lesson.parts.size)
    }

    /** Cada linha: `Tópico ~ pergunta|certa|errada|errada|porquê ~ ...`. */
    fun banked(lessons: Map<String, Lesson>, text: String): Map<String, Lesson> {
        val added = text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.associate { line ->
            val cells = line.split("~").map { it.trim() }
            val base = requireNotNull(lessons[cells[0]]) { "Tópico desconhecido: ${cells[0]}" }
            base.concept to cells.drop(1).map { raw ->
                val fields = raw.split("|").map { it.trim() }
                require(fields.size == 5 && fields.all { it.isNotEmpty() }) { "Pergunta incompleta: $raw" }
                Question(fields[0], fields[1], listOf(fields[2], fields[3]), "Releia a explicação.", fields[4])
            }
        }
        return lessons.mapValues { (_, lesson) -> lesson.copy(bank = added[lesson.concept].orEmpty()) }
    }

    /** Cada linha: `Tópico ~ explicação ~ exemplo ~ explicação ~ exemplo ~ ...`. */
    fun carded(lessons: Map<String, Lesson>, text: String): Map<String, Lesson> {
        val added = text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.associate { line ->
            val cells = line.split("~").map { it.trim() }
            val base = requireNotNull(lessons[cells[0]]) { "Tópico desconhecido: ${cells[0]}" }
            require(cells.size >= 9 && cells.size % 2 == 1 && cells.all { it.isNotEmpty() }) { "Explicações incompletas: ${cells[0]}" }
            base.concept to cells.drop(1).chunked(2).map { it[0] to it[1] }
        }
        return lessons.mapValues { (_, lesson) -> lesson.copy(cards = added[lesson.concept].orEmpty()) }
    }

    /** As duas explicações de um círculo. Nenhuma se repete entre os três círculos da estrada. */
    fun explanations(lesson: Lesson, step: PlanStep): List<Lesson> {
        val turn = when (step) { PlanStep.Practice -> 0; PlanStep.Reinforce -> 1; PlanStep.Master -> 2; else -> return emptyList() }
        fun card(text: String, example: String, again: String = "") = lesson.copy(concept = text, example = example, again = again, deeper = "")
        fun worked(question: Question) = "${question.text} Resposta: ${question.right}."
        val pool = lesson.harder + lesson.questions
        val written = lesson.cards.map { card(it.first, it.second) }
        val deeper = if (lesson.deeper.isEmpty()) null else card(lesson.deeper, pool.firstOrNull()?.let(::worked) ?: lesson.example)
        // Sem explicação escrita suficiente, os porquês das perguntas viram a explicação.
        val reasons = pool.filter { it.why.length >= 25 }.distinctBy { it.why }.map { card(it.why, worked(it)) }
        val tip = lesson.again.takeIf { it.isNotBlank() }?.let { card(it, lesson.example) }
        val solved = pool.map { card("Veja resolvido: ${worked(it)} ${it.why}", lesson.example) }
        val all = (listOf(card(lesson.concept, lesson.example, lesson.again)) + listOfNotNull(written.getOrNull(0), deeper, written.getOrNull(1),
            written.getOrNull(2), written.getOrNull(3), tip) + reasons + solved).distinctBy { it.concept }
        return List(2) { all[(turn * 2 + it) % all.size] }.distinctBy { it.concept }
    }

    fun parse(text: String): Map<String, Lesson> = buildMap {
        text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.forEach { line ->
            val parts = line.split("~").map { it.trim() }
            require(parts.size >= 5) { "Aula incompleta: $line" }
            val questions = parts.drop(4).map { raw ->
                val fields = raw.split("|").map { it.trim() }
                require(fields.size >= 4 && fields.all { it.isNotEmpty() }) { "Pergunta incompleta: $raw" }
                if (fields.size >= 6) Question(fields[0], fields[1], fields.subList(2, fields.size - 2), fields[fields.size - 2], fields.last())
                else Question(fields.first(), fields[1], fields.subList(2, fields.size - 1), fields.last())
            }
            parts[0].split(";").map { it.trim() }.forEach { name ->
                require(put(name, Lesson(name, parts[1], parts[2], parts[3], questions)) == null) { "Aula repetida: $name" }
            }
        }
    }
}
