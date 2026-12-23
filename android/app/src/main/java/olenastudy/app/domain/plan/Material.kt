package olenastudy.app.domain.plan

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/** Pergunta que a Olena criou a partir do material anexado ao plano. */
@Serializable
data class MaterialQuestion(val text: String, val right: String, val wrong: List<String>, val why: String = "") {
    fun toQuestion() = Question(text, right, wrong, "Está no seu material.", why)
}

/** A correção que a Olena devolve para uma resposta escrita. */
data class AiGrade(val score: Int, val right: List<String>, val missing: List<String>, val comment: String)

/** Um arquivo lido no aparelho: o texto e, se a leitura for duvidosa, o aviso. */
data class MaterialText(val text: String, val warning: String? = null)

object Material {
    // Os tetos do servidor: 8.000 por fonte, 12 fontes e um corpo de 64 mil bytes.
    const val MAX_TOTAL = 12_000
    const val MAX_PIECE = 8_000
    const val MAX_ANSWER = 4_000

    /** Os parágrafos de um `word/document.xml`. */
    fun docxText(xml: String): String = xml.split("</w:p>").joinToString("\n") { paragraph ->
        Regex("<w:t(?: [^<>]*)?>([^<]*)</w:t>|<w:tab/>|<w:br/>").findAll(paragraph)
            .joinToString("") { if (it.value.startsWith("<w:t>") || it.value.startsWith("<w:t ")) it.groupValues[1] else " " }
    }.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'").replace("&amp;", "&")
        .replace(Regex("\n{3,}"), "\n\n").trim()

    /** Palavra com cara de erro de leitura: letras misturadas com números ou símbolos, ou comprida sem vogal. */
    private fun odd(word: String): Boolean {
        val core = word.trim { !it.isLetterOrDigit() }
        if (core.isEmpty()) return word.length > 1
        val letters = core.count { it.isLetter() }
        if (letters == 0) return false
        if (core.any { !it.isLetterOrDigit() && it !in "-'’.,/" }) return true
        if (core.any { it.isDigit() } && letters > 2) return true
        return core.length > 3 && letters == core.length && core.none { it.lowercaseChar() in "aeiouáéíóúâêôãõàüy" }
    }

    /** O aviso para uma leitura de foto. [confidence] é a média que o leitor informa, de 0 a 1. */
    fun readWarning(text: String, confidence: Float?): String? {
        if (text.count { it.isLetterOrDigit() } < 12) return "Quase não deu para ler nada. Tire outra foto com mais luz, de frente e sem tremer."
        val words = text.split(Regex("\\s+")).filter { it.isNotBlank() }
        val bad = words.count(::odd).toFloat() / words.size.coerceAtLeast(1)
        return if ((confidence != null && confidence < .65f) || bad > .25f) {
            "A leitura ficou ruim (letra, luz ou foco). Confira o texto antes de usar, ou envie uma foto mais nítida."
        } else null
    }

    /** Junta os textos em pedaços que o servidor aceita, cortando em quebra de linha ou espaço. */
    fun chunks(texts: List<String>): List<String> {
        val result = mutableListOf<String>()
        var left = MAX_TOTAL
        texts.forEach { text ->
            var rest = text.trim().take(left)
            left -= rest.length
            while (rest.isNotEmpty() && result.size < 12) {
                var cut = rest.length.coerceAtMost(MAX_PIECE)
                if (cut < rest.length) cut = rest.lastIndexOfAny(charArrayOf('\n', ' '), cut).takeIf { it > MAX_PIECE / 2 } ?: cut
                result += rest.substring(0, cut).trim()
                rest = rest.substring(cut).trim()
            }
        }
        return result.filter { it.isNotEmpty() }
    }

    private fun parse(json: String): JsonObject? = runCatching { Json.parseToJsonElement(json) as? JsonObject }.getOrNull()
    private fun JsonObject.text(key: String) = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim().orEmpty()
    private fun JsonObject.list(key: String): List<kotlinx.serialization.json.JsonElement> = (this[key] as? JsonArray) ?: emptyList()

    fun questions(answer: String): List<MaterialQuestion> = (parse(answer)?.list("questions") ?: emptyList()).mapNotNull { item ->
        val value = item as? JsonObject ?: return@mapNotNull null
        val options = value.list("options").mapNotNull { (it as? JsonPrimitive)?.content?.trim() }.filter { it.isNotEmpty() }.distinct()
        val right = (value["answer"] as? JsonPrimitive)?.intOrNull ?: return@mapNotNull null
        val text = value.text("prompt")
        if (text.isEmpty() || options.size < 2 || right !in options.indices) return@mapNotNull null
        MaterialQuestion(text, options[right], options.filterIndexed { index, _ -> index != right }, value.text("explanation"))
    }

    private fun plain(text: String) = java.text.Normalizer.normalize(text.lowercase(), java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")

    private val markers = listOf("frac", "porcent", "multiplic", "divis", "equac", "potenc", "raiz", "decima")
    private val sum = Regex("(\\d+)\\s*([+\\-])\\s*(\\d+)")

    /** Descarta o que a IA inventou: assunto que o material não tem ou conta com a resposta errada. */
    fun grounded(question: MaterialQuestion, source: String): Boolean {
        val text = plain(source)
        val asked = plain(question.text + " " + question.right)
        if (markers.any { it in asked && it !in text }) return false
        if ("/" in asked && Regex("\\d/\\d").containsMatchIn(asked) && !Regex("\\d/\\d").containsMatchIn(text)) return false
        val account = sum.findAll(question.text).toList()
        val right = question.right.trim().toLongOrNull()
        if (account.size == 1 && right != null && Regex("(?i)quanto|resultado|calcule").containsMatchIn(question.text)) {
            val (a, sign, b) = account[0].destructured
            val expected = if (sign == "+") a.toLong() + b.toLong() else a.toLong() - b.toLong()
            if (right != expected) return false
        }
        return true
    }

    /** Material de adição e subtração: as contas saem do próprio aparelho, com resposta certa e explicação. */
    fun arithmetic(source: String, count: Int = 12): List<MaterialQuestion> {
        val text = plain(source)
        val adds = "adic" in text || "soma" in text || Regex("\\d\\s*\\+\\s*\\d").containsMatchIn(text)
        val subtracts = "subtra" in text || "subtraia" in text || Regex("\\d\\s+-\\s+\\d").containsMatchIn(text)
        val other = markers.any { it in text }
        if (other || !(("adic" in text && "subtra" in text) || (adds && subtracts))) return emptyList()
        val largest = sum.findAll(source).flatMap { sequenceOf(it.groupValues[1], it.groupValues[3]) }.mapNotNull { it.toIntOrNull() }.maxOrNull()
        val top = (largest ?: 50).coerceIn(10, 1000)
        val random = kotlin.random.Random(source.length)
        return List(count) { index ->
            val a = random.nextInt(2, top + 1)
            val b = random.nextInt(1, a)
            val add = index % 2 == 0
            val right = if (add) a + b else a - b
            val question = if (add) "Quanto é $a + $b?" else "Quanto é $a - $b?"
            val why = if (add) "Adição junta as quantidades: partindo de $a e contando mais $b, chegamos a $right."
            else "Subtração retira: de $a tiramos $b e sobram $right. Conferindo, $right + $b = $a."
            MaterialQuestion(question, right.toString(), listOf((right + 1).toString(), (if (right > 10) right - 10 else right + 2).toString()), why)
        }.distinctBy { it.text }
    }

    fun grade(answer: String): AiGrade? {
        val value = parse(answer) ?: return null
        val score = (value["score"] as? JsonPrimitive)?.intOrNull ?: return null
        fun words(key: String) = value.list(key).mapNotNull { (it as? JsonPrimitive)?.content }
        return AiGrade(score.coerceIn(0, 100), words("right"), words("missing"), value.text("comment"))
    }
}

/** A aula de uma estrada feita só com o material: cada estrada começa noutro ponto das perguntas. */
fun materialLesson(title: String, questions: List<MaterialQuestion>, road: Int): Lesson {
    val start = road * 9 % questions.size.coerceAtLeast(1)
    val own = (questions.drop(start) + questions.take(start)).map { it.toQuestion() }
    val explained = own.map { it.why }.filter { it.isNotBlank() }.distinct().take(4).joinToString(" ")
    val first = own.firstOrNull()?.let { it.text + " " + it.right }.orEmpty()
    val again = own.take(3).joinToString(" ") { "${it.text} Resposta: ${it.right}." }
    return Lesson(title, explained.ifEmpty { "Estas práticas usam só o seu material." }, first, again, own, material = true)
}
