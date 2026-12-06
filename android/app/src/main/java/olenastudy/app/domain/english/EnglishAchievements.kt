package olenastudy.app.domain.english

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

/** A rodada em andamento: respostas, acertos e se já foi concluída (confirmação ou fim da prática). */
data class EnglishRoundStat(val root: String, val answers: Int = 0, val correct: Int = 0, val complete: Boolean = false) {
    val perfect get() = complete && answers >= 5 && answers == correct
}

/**
 * Contadores de Inglês que o livro de progresso não tem. A web os deriva das atividades do workspace, que o app não
 * grava, então ficam aqui, só neste aparelho. Só a rodada aberta guarda detalhes; as anteriores viram somas.
 * [earnedAt] só cresce: uma conquista obtida nunca sai daqui.
 */
data class EnglishStats(
    val roundsClosed: Int = 0,
    val perfectClosed: Int = 0,
    val open: EnglishRoundStat? = null,
    val correct: Int = 0,
    val days: Set<String> = emptySet(),
    val partCorrect: List<Int> = List(PARTS) { 0 },
    val earnedAt: Map<String, Long> = emptyMap(),
) {
    val rounds get() = roundsClosed + if (open != null) 1 else 0
    val perfect get() = perfectClosed + if (open?.perfect == true) 1 else 0

    /** Uma resposta (ou uma confirmação inteira): [answers] respostas com [correctCount] acertos na [root]. */
    fun add(part: Int, root: String, answers: Int, correctCount: Int, complete: Boolean, day: String): EnglishStats {
        var closed = roundsClosed
        var perfectDone = perfectClosed
        var current = open
        if (current != null && current.root != root) {
            closed += 1
            if (current.perfect) perfectDone += 1
            current = null
        }
        val next = (current ?: EnglishRoundStat(root)).let { it.copy(answers = it.answers + answers, correct = it.correct + correctCount, complete = it.complete || complete) }
        val perPart = partCorrect.toMutableList().also { if (part in it.indices) it[part] += correctCount }
        return copy(roundsClosed = closed, perfectClosed = perfectDone, open = next, correct = correct + correctCount, days = days + day, partCorrect = perPart)
    }

    /** O fim da prática: a rodada aberta passa a contar para as perfeitas. */
    fun complete(root: String): EnglishStats = if (open?.root == root) copy(open = open.copy(complete = true)) else this

    companion object {
        const val PARTS = 8
    }
}

/** Metas de Inglês da galeria (english-achievement-catalog.ts) e o que as torna obtidas. */
object EnglishAchievements {
    private class Goal(val id: String, val metric: String, val target: Int, val part: Int? = null)

    private val goals: List<Goal> = buildList {
        val families = listOf(
            "rounds" to listOf(1, 5, 10, 25, 50, 100),
            "correct" to listOf(1, 10, 50, 100, 250, 500, 1000, 2500),
            "days" to listOf(1, 3, 7, 14, 30),
            "parts" to listOf(1, 2, 4, 6, 8),
            "perfect" to listOf(1, 5, 10, 25),
            "variety" to listOf(10, 50, 100, 250, 500, 1000),
        )
        for ((metric, targets) in families) for (target in targets) add(Goal("english-$metric-$target", metric, target))
        for (part in 0 until EnglishStats.PARTS) {
            for (target in listOf(20, 100)) add(Goal("english-part-$part-correct-$target", "correct", target, part))
            for (target in listOf(25, 50)) add(Goal("english-part-$part-variety-$target", "variety", target, part))
            add(Goal("english-part-$part", "parts", 100, part))
        }
    }

    val ids: Set<String> get() = goals.map { it.id }.toSet()

    /**
     * Ids das conquistas obtidas. Variedade e partes confirmadas vêm do livro (que sincroniza entre aparelhos); rodadas,
     * acertos, dias, perfeitas e acertos por parte vêm dos contadores do aparelho.
     */
    fun earned(stats: EnglishStats, ledger: List<EnglishPartRecord>?): Set<String> {
        val parts = ledger ?: emptyList()
        val solved = parts.sumOf { it.solved.size }
        val confirmed = parts.count { it.confirmed }
        fun amount(goal: Goal): Int {
            val part = goal.part
            if (part == null) return when (goal.metric) {
                "rounds" -> stats.rounds
                "correct" -> stats.correct
                "days" -> stats.days.size
                "parts" -> confirmed
                "perfect" -> stats.perfect
                else -> solved
            }
            return when (goal.metric) {
                "parts" -> if (parts.getOrNull(part)?.confirmed == true) 100 else 0
                "correct" -> stats.partCorrect.getOrElse(part) { 0 }
                else -> parts.getOrNull(part)?.solved?.size ?: 0
            }
        }
        return goals.filter { amount(it) >= it.target }.map { it.id }.toSet()
    }

    /** Guarda a data de cada conquista nova (agora) e mantém as antigas. */
    fun stamp(stats: EnglishStats, ledger: List<EnglishPartRecord>?, now: Long): EnglishStats {
        val fresh = earned(stats, ledger).filter { it !in stats.earnedAt }
        return if (fresh.isEmpty()) stats else stats.copy(earnedAt = stats.earnedAt + fresh.associateWith { now })
    }
}

/** Texto guardado de [EnglishStats] (`olena.english.stats.v1`): qualquer coisa fora do formato vira contadores vazios. */
object EnglishStatsCodec {
    const val KEY = "olena.english.stats.v1"
    private val json = Json

    fun parse(raw: String?): EnglishStats {
        val root = try { json.parseToJsonElement(raw ?: "{}") as? JsonObject } catch (_: SerializationException) { null } ?: return EnglishStats()
        return fromJson(root)
    }

    fun fromJson(root: JsonObject): EnglishStats {
        fun int(name: String) = (root[name] as? JsonPrimitive)?.intOrNull?.coerceIn(0, 1_000_000) ?: 0
        val open = (root["open"] as? JsonObject)?.let {
            val id = (it["root"] as? JsonPrimitive)?.contentOrNull ?: return@let null
            EnglishRoundStat(
                id, (it["answers"] as? JsonPrimitive)?.intOrNull?.coerceIn(0, 1000) ?: 0,
                (it["correct"] as? JsonPrimitive)?.intOrNull?.coerceIn(0, 1000) ?: 0,
                (it["complete"] as? JsonPrimitive)?.booleanOrNull == true,
            )
        }
        val days = (root["days"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.takeIf { d -> DAY.matches(d) } }?.toSortedSet() ?: sortedSetOf()
        val perPart = (root["partCorrect"] as? JsonArray)
        val earned = (root["earnedAt"] as? JsonObject)?.mapNotNull { (id, value) ->
            (value as? JsonPrimitive)?.longOrNull?.takeIf { id in EnglishAchievements.ids && it >= 0 }?.let { id to it }
        }?.toMap() ?: emptyMap()
        return EnglishStats(
            int("roundsClosed"), int("perfectClosed"), open, int("correct"), days,
            List(EnglishStats.PARTS) { (perPart?.getOrNull(it) as? JsonPrimitive)?.intOrNull?.coerceIn(0, 1_000_000) ?: 0 }, earned,
        )
    }

    fun serialize(stats: EnglishStats): String = toJson(stats).toString()

    fun toJson(stats: EnglishStats): JsonObject = JsonObject(
        buildMap {
            put("roundsClosed", JsonPrimitive(stats.roundsClosed))
            put("perfectClosed", JsonPrimitive(stats.perfectClosed))
            stats.open?.let {
                put("open", JsonObject(mapOf("root" to JsonPrimitive(it.root), "answers" to JsonPrimitive(it.answers), "correct" to JsonPrimitive(it.correct), "complete" to JsonPrimitive(it.complete))))
            }
            put("correct", JsonPrimitive(stats.correct))
            put("days", JsonArray(stats.days.sorted().map(::JsonPrimitive)))
            put("partCorrect", JsonArray(stats.partCorrect.map(::JsonPrimitive)))
            put("earnedAt", JsonObject(stats.earnedAt.toSortedMap().mapValues { JsonPrimitive(it.value) }))
        },
    )

    private val DAY = Regex("^\\d{4}-\\d{2}-\\d{2}$")
}
