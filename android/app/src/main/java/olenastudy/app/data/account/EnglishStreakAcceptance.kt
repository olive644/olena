package olenastudy.app.data.account

import java.text.Collator
import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDate
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull

/**
 * Projeção de englishProgress(activities).accepted, com ledger vazio, como profile-streaks.ts.
 * Não calcula XP, percentual, recompensas ou UI. Devolve os próprios objetos recebidos.
 * Datas futuras continuam aceitas aqui: o corte temporal pertence ao adaptador de streaks.
 */
object EnglishStreakAcceptance {
    // Somente índices do currículo. Nenhum enunciado, resposta ou asset de prática.
    internal val bankSizes = listOf(120, 176, 176, 176, 176, 120, 100, 100)
    internal val legacyA1Units = listOf(0, 0, 0, 0, 0, 0, 1, 0, 1, 1, 0, 2, 0, 0, 0, 1, 1, 1, 0, 1, 0, 2, 4, 4, 1, 1, 1, 5, 5, 5)
    private val levels = listOf("a1", "a2", "b1", "b2", "c1", "c2")
    private class Part {
        val solved = HashSet<Int>()
        var confirmed = false
        var review = 0
    }
    private data class Attempt(val curriculum: Int?, val level: Int, val part: Int, val final: Boolean, val correct: List<Int>)

    fun accepted(activities: List<JsonObject>): List<JsonObject> {
        val current = Array(8) { Part() }
        val legacy = Array(6) { Array(6) { Part() } }
        val seen = HashSet<String>()
        val result = ArrayList<JsonObject>()
        // localeCompare na web usa a localidade do ambiente, sem ordenação numérica.
        val order = Collator.getInstance()
        order.decomposition = Collator.CANONICAL_DECOMPOSITION
        val sorted = activities.sortedWith { a, b ->
            order.compare(a.string("completedAt").orEmpty(), b.string("completedAt").orEmpty()).takeIf { it != 0 }
                ?: order.compare(a.string("id").orEmpty(), b.string("id").orEmpty())
        }
        for (row in sorted) {
            if (row.string("islandId") !in setOf("english", "languages")) continue
            val id = row.string("id")?.takeIf { it.isNotEmpty() } ?: continue
            if (!validDate(row.string("completedAt"))) continue
            // ?? da web: só ausente/null permite tentar o formato seguinte; objeto inválido não.
            val rawAttempt = listOf("englishA1Attempt", "englishAttempt", "languageAttempt")
                .mapNotNull { row[it]?.takeUnless { value -> value == JsonNull } }.firstOrNull()
            val attempt = attempt(rawAttempt) ?: continue
            val questions = (rawAttempt as JsonObject)["questions"] as JsonArray
            if (id in seen || row.number("answers") != questions.size.toDouble() || row.number("correct") != attempt.correct.size.toDouble()) continue
            // Um id válido, mas bloqueado ou sem domínio para final, também é consumido na web.
            seen += id
            val parts = if (attempt.curriculum in setOf(3, 4, 5)) current else {
                if (attempt.level > 0 && !legacy[attempt.level - 1].all { it.confirmed }) continue
                legacy[attempt.level]
            }
            val part = parts[attempt.part]
            val previous = when (attempt.part) { 6 -> 3; 7 -> 4; else -> attempt.part - 1 }
            if (attempt.part != 0 && !parts[previous].confirmed && !part.confirmed) continue
            val target = if (attempt.curriculum in setOf(4, 5)) 100 else 20
            if (attempt.final && (part.solved.size < target || part.review > 0 || (attempt.curriculum == 5 && !a1Ready(part.solved)))) continue
            result += row
            if (truthy(row["englishFinalFailure"]) || truthy(row["englishA1FinalFailure"])) part.review = 4
            else if (!attempt.final) {
                part.solved.addAll(attempt.correct)
                part.review = (part.review - attempt.correct.size).coerceAtLeast(0)
            } else if (attempt.correct.size >= 4) part.confirmed = true
            else part.review = 4
        }
        return result
    }

    private fun attempt(value: JsonElement?): Attempt? {
        val row = value as? JsonObject ?: return null
        val curriculum = if (!row.containsKey("curriculum")) null else row.integer("curriculum")?.takeIf { it in 2..5 } ?: return null
        val area = row.string("area")
        if (row.containsKey("area") && area != "english") return null
        if (curriculum in setOf(3, 4, 5) && area != "english") return null
        val level = if (!row.containsKey("level")) 0 else levels.indexOf(row.string("level")).takeIf { it >= 0 } ?: return null
        val part = row.integer("part") ?: return null
        if (part !in 0 until (if (curriculum != null && curriculum >= 3) 8 else 6)) return null
        if (curriculum == 5 && part != 0) return null
        val mode = row.string("mode")?.takeIf { it == "practice" || it == "final" } ?: return null
        val limit = when (curriculum) { 5 -> 240; 4 -> bankSizes[part]; else -> 24 }
        val questions = indexes(row["questions"]) ?: return null
        if (questions.isEmpty() || questions.size > 6 || questions.any { it !in 0 until limit }) return null
        val correct = indexes(row["correctQuestions"]) ?: return null
        if (correct.any { it !in questions } || (mode == "final" && questions.size != 5)) return null
        return Attempt(curriculum, level, part, mode == "final", correct)
    }

    private fun indexes(value: JsonElement?): List<Int>? {
        val array = value as? JsonArray ?: return null
        val values = array.map { integer(it) ?: return null }
        return values.takeIf { it.distinct().size == it.size }
    }
    private fun a1Ready(solved: Set<Int>): Boolean = solved.size >= 100 && (0..5).all { unit ->
        solved.count { id -> (if (id >= 120) (id - 120) / 20 else legacyA1Units.getOrElse(id / 4) { 0 }) == unit } >= 12
    }
    private fun JsonObject.string(key: String) = (get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content
    private fun JsonObject.number(key: String) = (get(key) as? JsonPrimitive)?.takeIf { !it.isString }?.doubleOrNull?.takeIf { it.isFinite() }
    private fun JsonObject.integer(key: String) = integer(get(key))
    private fun integer(value: JsonElement?): Int? {
        val number = (value as? JsonPrimitive)?.takeIf { !it.isString }?.doubleOrNull ?: return null
        return number.takeIf { it.isFinite() && it in Int.MIN_VALUE.toDouble()..Int.MAX_VALUE.toDouble() && it % 1.0 == 0.0 }?.toInt()
    }
    private fun truthy(value: JsonElement?): Boolean = when (value) {
        null, JsonNull -> false
        is JsonPrimitive -> if (value.isString) value.content.isNotEmpty() else value.booleanOrNull ?: ((value.doubleOrNull ?: 0.0) != 0.0)
        else -> true
    }
    private fun validDate(text: String?): Boolean {
        if (text == null) return false
        return try {
            val millis = if (Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(text)) LocalDate.parse(text).toEpochDay() * 86_400_000L else Instant.parse(text).toEpochMilli()
            millis in -8_640_000_000_000_000L..8_640_000_000_000_000L
        } catch (_: DateTimeException) { false } catch (_: ArithmeticException) { false }
    }
}
