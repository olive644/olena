package olenastudy.app.domain.english

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull

/** Uma parte no livro: questões resolvidas (só crescem) e se a confirmação já passou. */
data class EnglishPartRecord(val solved: Set<Int> = emptySet(), val confirmed: Boolean = false)

/**
 * Livro do progresso de Inglês (`helena.englishProgress.v1`), portado de src/domain/english-progress-ledger.ts.
 * Só cresce: o resolvido ou confirmado em qualquer aparelho continua assim na união. Qualquer coisa fora do formato
 * vira livro vazio ao ler (nunca erro), e [serialize] devolve o mesmo texto que a web grava.
 */
object EnglishLedger {
    const val KEY = "helena.englishProgress.v1"
    const val AREA = "english"
    private const val MAX_QUESTION_ID = 1000
    private val json = Json

    private fun validPart(element: kotlinx.serialization.json.JsonElement?): EnglishPartRecord {
        val item = element as? JsonObject ?: return EnglishPartRecord()
        val solved = (item["solved"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> !p.isString }?.intOrNull }
            ?.filter { it in 0 until MAX_QUESTION_ID }?.toSortedSet() ?: sortedSetOf()
        return EnglishPartRecord(solved, (item["confirmed"] as? JsonPrimitive)?.takeIf { !it.isString }?.booleanOrNull == true)
    }

    /** As [partCount] partes da área de Inglês, ou nulo se o livro não tem a área. */
    fun parse(raw: String?, partCount: Int): List<EnglishPartRecord>? {
        val root = try { json.parseToJsonElement(raw ?: "{}") as? JsonObject } catch (_: SerializationException) { null } ?: return null
        val parts = root[AREA] as? JsonArray ?: return null
        return List(partCount) { validPart(parts.getOrNull(it)) }
    }

    fun merge(left: List<EnglishPartRecord>?, right: List<EnglishPartRecord>?, partCount: Int): List<EnglishPartRecord>? {
        if (left == null && right == null) return null
        return List(partCount) {
            val x = left?.getOrNull(it) ?: EnglishPartRecord()
            val y = right?.getOrNull(it) ?: EnglishPartRecord()
            EnglishPartRecord((x.solved + y.solved).toSortedSet(), x.confirmed || y.confirmed)
        }
    }

    fun serialize(parts: List<EnglishPartRecord>): String = JsonObject(
        mapOf(
            AREA to JsonArray(
                parts.map {
                    JsonObject(mapOf("solved" to JsonArray(it.solved.sorted().map(::JsonPrimitive)), "confirmed" to JsonPrimitive(it.confirmed)))
                },
            ),
        ),
    ).toString()
}

/** `englishProgress` a partir do livro: porcentagens, desbloqueio e o estado de cada parte. */
class EnglishProgress(val rules: EnglishRules, ledger: List<EnglishPartRecord>?) {
    val parts: List<EnglishPartRecord> = List(rules.partCount) { ledger?.getOrNull(it) ?: EnglishPartRecord() }

    private fun points(part: EnglishPartRecord) = if (part.confirmed) TARGET else minOf(TARGET - 1, part.solved.size)

    /** Porcentagem de uma parte: a confirmação vale os últimos pontos. */
    fun partPercent(part: Int): Int = parts.getOrNull(part)?.let { if (it.confirmed) 100 else minOf(99, it.solved.size) } ?: 0

    /** Média das partes, arredondada para baixo (seis confirmações em oito partes valem 75%). */
    val overall: Int get() = Math.floor(parts.sumOf { points(it) }.toDouble() / (TARGET * rules.partCount) * 100).toInt()

    fun unlocked(part: Int) = rules.partUnlocked(parts.map { it.confirmed }, part)

    companion object {
        const val TARGET = 100
    }
}
