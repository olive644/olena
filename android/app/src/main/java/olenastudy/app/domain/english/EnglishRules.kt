package olenastudy.app.domain.english

import java.text.Normalizer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Regras do currículo de Inglês, portadas de src/domain/english-*.ts. As tabelas (dificuldade por situação, famílias
 * de habilidade, contexto e unidades do A1) vêm de `assets/english/rules.json`, exportado pelo mesmo código da web
 * (scripts/android/export-english-rules.mjs), e o teste de paridade compara as funções com as amostras da web.
 */
class EnglishRules(json: String) {
    class Part(val bank: Int, val levels: List<Int>, val skills: List<Int>, val contexts: List<Int>)

    val partOrder: List<Int>
    val legacyPartCount: Int
    val parts: List<Part>
    val a1Bank: Int
    private val a1Units: List<Int>
    private val a1Difficulty: List<Int>

    init {
        val root = Json.parseToJsonElement(json).jsonObject
        fun ints(array: JsonArray) = array.map { it.jsonPrimitive.int }
        partOrder = ints(root.getValue("partOrder").jsonArray)
        legacyPartCount = root.getValue("legacyPartCount").jsonPrimitive.int
        parts = root.getValue("parts").jsonArray.map {
            val o = it.jsonObject
            Part(o.getValue("bank").jsonPrimitive.int, ints(o.getValue("levels").jsonArray), ints(o.getValue("skills").jsonArray), ints(o.getValue("contexts").jsonArray))
        }
        val a1 = root.getValue("a1").jsonObject
        a1Bank = a1.getValue("bank").jsonPrimitive.int
        a1Units = ints(a1.getValue("units").jsonArray)
        a1Difficulty = ints(a1.getValue("difficulty").jsonArray)
    }

    val partCount get() = partOrder.size

    /** `englishBankSize`: quatro formatos por situação. */
    fun bankSize(part: Int) = parts.getOrNull(part)?.bank ?: (LEGACY_SCENES * 4)

    /** `englishDifficulty`: faixa didática (0 a 5) da situação do ID. */
    fun difficulty(part: Int, id: Int) = parts.getOrNull(part)?.levels?.getOrNull(id / 4) ?: 0

    fun skill(part: Int, scene: Int) = parts.getOrNull(part)?.skills?.getOrNull(scene) ?: -1

    /** Prompts quase iguais do histórico mantêm o ID e dividem um contexto. */
    fun context(part: Int, scene: Int) = parts.getOrNull(part)?.contexts?.getOrNull(scene) ?: scene

    /** `englishPartUnlocked`: as partes históricas mantêm os portões; Mercado vem após o Mirante e Arquivo após o Pátio. */
    fun partUnlocked(confirmed: List<Boolean>, part: Int): Boolean {
        if (part == 0) return true
        val previous = when (part) { 6 -> 3; 7 -> 4; else -> part - 1 }
        return confirmed.getOrNull(previous) == true || confirmed.getOrNull(part) == true
    }

    /** `englishSkillCoverage`: contextos distintos resolvidos por família de habilidade. */
    fun skillCoverage(part: Int, solved: Iterable<Int>): Map<Int, Set<Int>> {
        val result = LinkedHashMap<Int, MutableSet<Int>>()
        for (id in solved) {
            val scene = id / 4
            val skill = skill(part, scene)
            if (skill < 0) continue
            result.getOrPut(skill) { linkedSetOf() }.add(context(part, scene))
        }
        return result
    }

    /** `englishConfirmation`: cinco IDs de situações e habilidades diferentes, nunca formatos seguidos de uma frase. */
    fun confirmation(part: Int, seed: Int): List<Int> {
        val count = bankSize(part) / 4
        val scenes = (0 until count).toList()
        val shift = seed % count
        val rotated = scenes.drop(shift) + scenes.take(shift)
        val usedSkills = HashSet<Int>()
        val selected = ArrayList<Int>()
        for (distinctSkill in listOf(true, false)) {
            for (scene in rotated) {
                val skill = skill(part, scene)
                if (selected.any { context(part, it / 4) == context(part, scene) }) continue
                if (distinctSkill && skill in usedSkills) continue
                val format = (seed + selected.size) % 4
                selected += scene * 4 + format
                usedSkills += skill
                if (selected.size == 5) return selected
            }
        }
        return selected
    }

    /** `englishLearningReady`: pronto para uma NOVA confirmação (as confirmadas continuam valendo). */
    fun learningReady(part: Int, solved: Iterable<Int>): Boolean {
        val ids = solved.distinct()
        val coverage = skillCoverage(part, ids)
        val families = LinkedHashMap<Int, MutableSet<Int>>()
        for (scene in 0 until bankSize(part) / 4) families.getOrPut(skill(part, scene)) { linkedSetOf() }.add(context(part, scene))
        return families.all { (skill, available) ->
            val evidence = ids.filter { skill(part, it / 4) == skill }
            (coverage[skill]?.size ?: 0) >= minOf(2, available.size) &&
                evidence.any { it % 4 == 0 || it % 4 == 2 } &&
                evidence.any { it % 4 == 1 || it % 4 == 3 }
        }
    }

    // A1 (english-a1.ts)
    fun a1Unit(id: Int) = a1Units.getOrElse(id) { 0 }
    fun a1Difficulty(id: Int) = a1Difficulty.getOrElse(id) { 0 }

    class A1Coverage(val units: List<Int>, val ready: Boolean)

    fun a1Coverage(solved: Iterable<Int>): A1Coverage {
        val unique = solved.toSet()
        val units = List(6) { unit -> unique.count { a1Unit(it) == unit } }
        return A1Coverage(units, unique.size >= 100 && units.all { it >= A1_UNIT_TARGET })
    }

    companion object {
        const val LEGACY_SCENES = 30
        const val A1_UNIT_TARGET = 12

        private val CONTRACTIONS = mapOf(
            "i'm" to "i am", "you're" to "you are", "we're" to "we are", "they're" to "they are", "isn't" to "is not",
            "aren't" to "are not", "don't" to "do not", "doesn't" to "does not", "didn't" to "did not", "can't" to "cannot",
            "couldn't" to "could not", "won't" to "will not", "wouldn't" to "would not", "shouldn't" to "should not",
            "haven't" to "have not", "hasn't" to "has not", "hadn't" to "had not", "i've" to "i have", "you've" to "you have",
            "we've" to "we have", "they've" to "they have", "i'll" to "i will", "you'll" to "you will", "we'll" to "we will",
            "they'll" to "they will",
        )
        private val CONTRACTION = Regex("\\b(" + CONTRACTIONS.keys.joinToString("|") { Regex.escape(it) } + ")\\b")
        /** `\s` do JavaScript. O flag (?U) da JVM não existe no ICU do Android, então a classe vai explícita. */
        internal val SPACES = Regex("[\\s\\u00A0\\u1680\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000\\uFEFF]+")

        /** `englishAnswerKey`: só expande contrações sem ambiguidade; nunca aproxima por palavras parecidas. */
        fun answerKey(value: String): String = Normalizer.normalize(value, Normalizer.Form.NFKC)
            .lowercase()
            .replace('’', '\'').replace('‘', '\'')
            .replace(CONTRACTION) { CONTRACTIONS.getValue(it.value) }
            .replace(Regex("[.!?,]"), "")
            .replace(SPACES, " ")
            .trim()

        /**
         * `scrambledWordOrder`: ordem estável (depende só da frase) em que o banco de palavras mostra a frase, nunca
         * igual à certa nem à invertida. Mesmo gerador da web (mulberry32 com semente FNV).
         */
        fun scrambledWordOrder(phrase: String): List<Int> {
            val words = phrase.split(" ")
            val identity = words.indices.toList()
            if (words.size < 2) return identity
            fun same(order: List<Int>, target: List<Int>) = order.indices.all { words[order[it]] == words[target[it]] }
            val reversed = identity.reversed()
            fun acceptable(order: List<Int>) = !same(order, identity) && (words.size < 3 || !same(order, reversed))
            var seed = 2166136261L.toInt()
            for (char in phrase.codePoints().toArray()) seed = (seed xor char) * 16777619
            fun next(): Double {
                seed += 0x6d2b79f5
                var t = seed
                t = (t xor (t ushr 15)) * (t or 1)
                t = t xor (t + (t xor (t ushr 7)) * (t or 61))
                return ((t xor (t ushr 14)).toLong() and 0xFFFFFFFFL) / 4294967296.0
            }
            repeat(24) {
                val order = identity.toMutableList()
                for (at in order.size - 1 downTo 1) {
                    val other = Math.floor(next() * (at + 1)).toInt()
                    val swap = order[at]; order[at] = order[other]; order[other] = swap
                }
                if (acceptable(order)) return order
            }
            val rotated = identity.drop(1) + identity.take(1)
            return if (words.size == 2) reversed else rotated
        }
    }
}
