package olenastudy.app.domain.math

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Banco de questões de Matemática exportado da web (`scripts/android/export-math-bank.mjs`, que roda
 * `challengeQuestion` de src/data/math-challenge-bank.ts). O JSON guarda as alternativas antes do
 * embaralhamento; [challengeQuestion] aplica o mesmo embaralhamento da web, então a questão e a ordem
 * das respostas saem idênticas para o mesmo (lugar, etapa, índice, embaralhamento).
 */
@Serializable
data class MathBankFile(
    val revision: Int,
    val sources: List<String>,
    val reviews: List<String>,
    val courses: List<MathBankCourse>,
)

@Serializable
data class MathBankCourse(
    val id: String,
    val title: String,
    val subject: String,
    val initialQuestionSeconds: Int,
    val color: String,
    val shade: String,
    val light: String,
    val topics: List<String>,
    /** 6 etapas, cada uma com 72 entradas: 0..23 banco original, 24..47 expansão, 48..71 desafio final. */
    val levels: List<List<MathBankEntry>>,
)

@Serializable
data class MathBankEntry(
    val id: String,
    val format: Int,
    val expression: String,
    val answer: Double,
    val choices: List<Double>,
    val seed: Int,
    val budget: Int,
    val drain: Int,
    val difficulty: Int,
    val source: Int,
    val review: Int,
    val explanation: List<String>? = null,
)

enum class MathPhase(val wire: String) { Practice("practice"), Recovery("recovery"), Final("final") }

/** MasteryQuestion da web: QualityQuestion mais fase e posição no desafio final. */
data class MathQuestion(
    val course: String,
    val id: String,
    val revision: Int,
    val format: Int,
    val expression: String,
    val answer: Double,
    val choices: List<Double>,
    val seed: Int,
    val topic: String,
    val budget: Int,
    val drain: Int,
    val source: String,
    val difficulty: Int,
    val review: String,
    val explanation: List<String>?,
    val phase: MathPhase = MathPhase.Practice,
    val position: Int? = null,
)

class MathBank(val file: MathBankFile) {
    val courses: List<MathBankCourse> get() = file.courses

    fun course(id: String): MathBankCourse = file.courses.first { it.id == id }

    fun isCourse(id: String): Boolean = file.courses.any { it.id == id }

    /** challengeQuestion(course, level, index, shuffle) da web. */
    fun challengeQuestion(course: String, level: Int, index: Int, shuffle: Int = 1): MathQuestion {
        val c = course(course)
        val entry = c.levels[level][index]
        val choices = entry.choices.toMutableList()
        var state = ((shuffle.toLong() + index * 97L + level * 389L) % 2147483646L) + 1L
        for (i in 3 downTo 1) {
            state = (state * 16807L) % 2147483647L
            val j = (state % (i + 1)).toInt()
            val swap = choices[i]
            choices[i] = choices[j]
            choices[j] = swap
        }
        return MathQuestion(
            course = course,
            id = entry.id,
            revision = 3,
            format = entry.format,
            expression = entry.expression,
            answer = entry.answer,
            choices = choices,
            seed = entry.seed,
            topic = c.topics[level],
            budget = entry.budget,
            drain = entry.drain,
            source = file.sources[entry.source],
            difficulty = entry.difficulty,
            review = file.reviews[entry.review],
            explanation = entry.explanation,
        )
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }
        fun parse(text: String): MathBank = MathBank(json.decodeFromString(MathBankFile.serializer(), text))
    }
}
