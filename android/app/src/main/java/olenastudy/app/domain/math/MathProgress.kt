package olenastudy.app.domain.math

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

/**
 * Porte literal de src/domain/math-game-progress.ts (v3), math-challenge-progress.ts (v4) e
 * math-mastery-progress.ts (v5). Uma só classe carrega os campos das três gerações: as funções de
 * cada geração só olham os campos que a web olha.
 */
const val MATH_GAME_KEY = "helena.mathGame.v3"
const val CHALLENGE_KEY = "helena.mathGame.v4"
const val MASTERY_KEY = "helena.mathGame.v5"
const val STAGE_TARGET = 20
const val QUESTION_MASK = (1 shl 24) - 1

val MATH_COURSE_IDS = listOf("foundations", "school", "advanced", "calculus1", "calculus2", "calculus3")
val ERROR_KINDS = listOf("regrouping", "inverse", "sign", "scale", "rule", "order", "time")

data class RetryItem(val seed: Int, val due: Int)
data class FinalRound(val level: Int, val slots: List<Int>, val answered: Int, val correct: Int)
data class Recovery(val seed: Int, val kind: String, val due: Int, val updated: Int, val resolved: Boolean)

data class MasteryProgress(
    val level: Int = 0,
    val mastery: Int = 0,
    val correct: Int = 0,
    val best: Int = 0,
    val errors: Int? = null,
    val mastered: Int = 0,
    val solved: List<Int> = List(6) { 0 },
    val seen: List<Int> = List(6) { 0 },
    val extraSolved: List<Int> = List(6) { 0 },
    val extraSeen: List<Int> = List(6) { 0 },
    val attempts: Int = 0,
    val recent: List<Int> = emptyList(),
    val retry: List<RetryItem> = emptyList(),
    val confirmed: Int = 0,
    val finalSeen: List<Int> = List(6) { 0 },
    val final: FinalRound? = null,
    val recovery: List<Recovery> = emptyList(),
    val cooldown: Int = 0,
)

fun countSolved(mask: Int): Int = Integer.bitCount(mask)

// ---------------------------------------------------------------------------------------------
// v3

data class GameCompletion(val mastered: Int, val level: Int, val percent: Int)

fun gameCompletion(solved: List<Int>): GameCompletion {
    val mastered = solved.foldIndexed(0) { level, mask, answers -> mask or (if (countSolved(answers) >= STAGE_TARGET) 1 shl level else 0) }
    val level = (0 until 6).firstOrNull { (mastered and (1 shl it)) == 0 } ?: 5
    val percent = Math.floor(solved.sumOf { minOf(STAGE_TARGET, countSolved(it)) }.toDouble() / (STAGE_TARGET * 6) * 100).toInt()
    return GameCompletion(mastered, level, percent)
}

/** emptyMathGame(history) */
fun emptyMathGame(correct: Int = 0, best: Int = 0) = MasteryProgress(correct = correct, best = best)

fun validMathGame(p: MasteryProgress): Boolean {
    val completion = gameCompletion(p.solved)
    return p.level == completion.level &&
        p.mastered == completion.mastered &&
        p.mastery == minOf(5, countSolved(p.solved[completion.level])) &&
        p.correct in 0..100000 && p.best in 0..1000000 &&
        (p.errors == null || p.errors in 0..2) &&
        p.solved.indices.all { (p.solved[it] and p.seen[it]) == p.solved[it] } &&
        p.solved.indices.all { it <= completion.level || p.solved[it] == 0 }
}

// ---------------------------------------------------------------------------------------------
// v4

data class ChallengeCompletion(val mastered: Int, val level: Int, val percent: Int, val counts: List<Int>)

fun challengeCompletion(p: MasteryProgress): ChallengeCompletion {
    val counts = p.solved.mapIndexed { level, mask ->
        val extra = p.extraSolved[level]
        val total = countSolved(mask) + countSolved(extra)
        val formats = (0 until 8).map { format -> (((if (format < 4) mask else extra) ushr ((format % 4) * 6)) and 63) != 0 }
        var hard = 0
        for (index in 0 until 48)
            if (index % 6 >= 4 && ((if (index < 24) mask else extra) and (1 shl (index % 24))) != 0) hard++
        val previous = (p.mastered and (1 shl level)) != 0 || countSolved(mask) >= 20
        minOf(if (previous || (formats.all { it } && hard >= 4)) 20 else 19, total)
    }
    val mastered = counts.foldIndexed(0) { level, bits, count -> bits or (if (count >= 20) 1 shl level else 0) }
    val firstOpen = counts.indexOfFirst { it < 20 }
    return ChallengeCompletion(
        mastered = mastered,
        level = if (firstOpen == -1) 5 else firstOpen,
        percent = Math.floor(counts.sum().toDouble() / 120 * 100).toInt(),
        counts = counts,
    )
}

/** upgradeChallengeProgress: os campos v4 começam vazios. */
fun upgradeChallengeProgress(old: MasteryProgress = emptyMathGame()) = old.copy(
    extraSolved = List(6) { 0 }, extraSeen = List(6) { 0 }, attempts = 0, recent = emptyList(), retry = emptyList(),
)

fun hasChallenge(p: MasteryProgress, seed: Int, solved: Boolean = false): Boolean {
    val level = (seed - 1) / 48
    val index = (seed - 1) % 48
    val masks = if (solved) (if (index < 24) p.solved else p.extraSolved) else (if (index < 24) p.seen else p.extraSeen)
    return (masks[level] and (1 shl (index % 24))) != 0
}

fun normalizeChallenge(p: MasteryProgress): MasteryProgress {
    val completion = challengeCompletion(p)
    return p.copy(
        level = completion.level,
        mastered = completion.mastered,
        mastery = minOf(5, completion.counts[completion.level]),
        retry = p.retry.filter { (it.seed - 1) / 48 == completion.level && !hasChallenge(p, it.seed, true) },
    )
}

private fun validSeed(seed: Int) = seed in 1..288

fun validChallengeProgress(p: MasteryProgress): Boolean {
    if (p.correct !in 0..100000 || p.best !in 0..1000000 || p.attempts !in 0..100000) return false
    if (p.recent.size > 4 || !p.recent.all(::validSeed) || p.retry.size > 48 ||
        !p.retry.all { validSeed(it.seed) && it.due in 0..100004 }
    ) return false
    if (p.errors != null && p.errors !in 0..2) return false
    val c = challengeCompletion(p)
    return p.level == c.level &&
        p.mastered == c.mastered &&
        p.mastery == minOf(5, c.counts[c.level]) &&
        p.solved.indices.all { (p.solved[it] and p.seen[it]) == p.solved[it] && (it <= c.level || p.solved[it] == 0) } &&
        p.extraSolved.indices.all { (p.extraSolved[it] and p.extraSeen[it]) == p.extraSolved[it] && (it <= c.level || p.extraSolved[it] == 0) } &&
        p.retry.map { it.seed }.toSet().size == p.retry.size &&
        p.retry.all { (it.seed - 1) / 48 == c.level && hasChallenge(p, it.seed) && !hasChallenge(p, it.seed, true) }
}

fun mergeChallengeProgress(a: MasteryProgress, b: MasteryProgress): MasteryProgress {
    val latest = when {
        a.attempts > b.attempts -> a
        b.attempts > a.attempts -> b
        jsonList(a.recent) <= jsonList(b.recent) -> a
        else -> b
    }
    val retry = (a.retry + b.retry)
        .sortedWith { x, y -> if (x.seed != y.seed) x.seed - y.seed else y.due - x.due }
        .let { list -> list.filterIndexed { index, item -> index == 0 || item.seed != list[index - 1].seed } }
    return normalizeChallenge(
        latest.copy(
            mastered = a.mastered or b.mastered,
            solved = a.solved.mapIndexed { l, v -> v or b.solved[l] },
            seen = a.seen.mapIndexed { l, v -> v or b.seen[l] },
            extraSolved = a.extraSolved.mapIndexed { l, v -> v or b.extraSolved[l] },
            extraSeen = a.extraSeen.mapIndexed { l, v -> v or b.extraSeen[l] },
            correct = maxOf(a.correct, b.correct),
            best = maxOf(a.best, b.best),
            retry = retry,
        ),
    )
}

private fun jsonList(list: List<Int>) = list.joinToString(",", "[", "]")

// ---------------------------------------------------------------------------------------------
// v5

/** challengeEvidence: só os campos v4 (o resto volta ao padrão vazio). */
fun challengeEvidence(p: MasteryProgress) = MasteryProgress(
    level = p.level, mastery = p.mastery, correct = p.correct, best = p.best, errors = p.errors, mastered = p.mastered,
    solved = p.solved, seen = p.seen, extraSolved = p.extraSolved, extraSeen = p.extraSeen,
    attempts = p.attempts, recent = p.recent, retry = p.retry,
)

fun upgradeMasteryProgress(p: MasteryProgress = upgradeChallengeProgress()) = p.copy(
    confirmed = p.mastered, finalSeen = List(6) { 0 }, final = null, recovery = emptyList(), cooldown = 0,
)

/** Progresso inicial de um lugar nunca jogado. */
fun emptyMasteryProgress(correct: Int = 0, best: Int = 0) =
    upgradeMasteryProgress(upgradeChallengeProgress(emptyMathGame(correct, best)))

data class MasteryCompletion(val counts: List<Int>, val mastered: Int, val level: Int, val percent: Int)

fun masteryCompletion(p: MasteryProgress): MasteryCompletion {
    val counts = challengeCompletion(p).counts.mapIndexed { level, count ->
        if ((p.confirmed and (1 shl level)) != 0) 20 else minOf(19, count)
    }
    return MasteryCompletion(
        counts = counts,
        mastered = p.confirmed,
        level = (0 until 6).firstOrNull { (p.confirmed and (1 shl it)) == 0 } ?: 5,
        percent = Math.floor(counts.sum().toDouble() / 120 * 100).toInt(),
    )
}

fun pendingFinal(p: MasteryProgress): FinalRound? {
    p.final?.let { return it }
    val level = masteryCompletion(p).level
    if (p.confirmed == 63 || p.cooldown > 0 || (p.mastered and (1 shl level)) == 0) return null
    val available = (0 until 24).filter { (p.finalSeen[level] and (1 shl it)) == 0 }.toMutableList()
    val slots = mutableListOf<Int>()
    for (i in 0 until 5) {
        val format = (level + countSolved(p.finalSeen[level]) / 5 + i) % 4
        val slot = available.firstOrNull { it / 6 == format }
            ?: (0 until 24).first { !slots.contains(it) && it / 6 == format }
        slots += slot
        val position = available.indexOf(slot)
        if (position != -1) available.removeAt(position)
    }
    return FinalRound(level, slots, 0, 0)
}

fun settleMastery(p: MasteryProgress): MasteryProgress {
    var result = p
    val final = p.final
    if (final?.answered == 31) {
        val passed = countSolved(final.correct) >= 4
        result = p.copy(
            final = null,
            cooldown = if (passed) 0 else 4,
            confirmed = p.confirmed or (if (passed) 1 shl final.level else 0),
        )
    }
    val level = masteryCompletion(result).level
    return result.copy(
        final = result.final?.takeIf { (result.confirmed and (1 shl it.level)) == 0 },
        recovery = result.recovery.filter { (it.seed - 1) / 48 == level && result.confirmed != 63 },
    )
}

fun validMasteryProgress(p: MasteryProgress): Boolean {
    if (!validChallengeProgress(challengeEvidence(p))) return false
    val completionLevel = masteryCompletion(p).level
    if (p.confirmed !in 0..63 || (p.confirmed and p.mastered) != p.confirmed ||
        p.confirmed !in listOf(0, 1, 3, 7, 15, 31, 63) || p.cooldown !in 0..4 || p.level > completionLevel + 1
    ) return false
    if (p.finalSeen.size != 6 || !p.finalSeen.all { it in 0..QUESTION_MASK }) return false
    if (p.recovery.size > 6 || p.recovery.map { it.seed }.toSet().size != p.recovery.size ||
        !p.recovery.all {
            it.seed in 1..288 && it.kind in ERROR_KINDS && it.due in 0..100004 && it.updated in 0..p.attempts &&
                (it.seed - 1) / 48 == completionLevel
        }
    ) return false
    val f = p.final ?: return true
    return f.level in 0..5 && f.level == completionLevel && (p.mastered and (1 shl f.level)) != 0 && p.cooldown == 0 &&
        f.slots.size == 5 && f.slots.toSet().size == 5 && f.slots.map { it / 6 }.toSet().size == 4 &&
        f.slots.all { it in 0..23 } && f.answered in listOf(0, 1, 3, 7, 15) && f.correct in 0..31 &&
        (f.correct and f.answered) == f.correct &&
        f.slots.withIndex().all { (i, s) -> (f.answered and (1 shl i)) == 0 || (p.finalSeen[f.level] and (1 shl s)) != 0 }
}

fun mergeMasteryProgress(a: MasteryProgress, b: MasteryProgress): MasteryProgress {
    val latest = when {
        a.attempts > b.attempts -> a
        b.attempts > a.attempts -> b
        MathProgressCodec.encode(a).toString() <= MathProgressCodec.encode(b).toString() -> a
        else -> b
    }
    var final = latest.final
    val af = a.final
    val bf = b.final
    if (af != null && bf != null && af.level == bf.level && af.slots == bf.slots)
        final = af.copy(answered = af.answered or bf.answered, correct = af.correct or bf.correct)
    val sorted = (a.recovery + b.recovery).sortedWith { x, y ->
        when {
            y.updated != x.updated -> y.updated - x.updated
            x.resolved != y.resolved -> (if (y.resolved) 1 else 0) - (if (x.resolved) 1 else 0)
            y.due != x.due -> y.due - x.due
            x.seed != y.seed -> x.seed - y.seed
            else -> x.kind.compareTo(y.kind)
        }
    }
    val recovery = sorted.filterIndexed { i, r -> sorted.indexOfFirst { it.seed == r.seed } == i }.take(6)
    val challenge = mergeChallengeProgress(challengeEvidence(a), challengeEvidence(b))
    return settleMastery(
        challenge.copy(
            confirmed = a.confirmed or b.confirmed,
            finalSeen = a.finalSeen.mapIndexed { l, m -> m or b.finalSeen[l] },
            final = final,
            recovery = recovery,
            cooldown = latest.cooldown,
        ),
    )
}

/** unlockedMasteryCourse: todos os lugares anteriores em 100%. */
fun unlockedMasteryCourse(course: String, progress: Map<String, MasteryProgress>): Boolean =
    MATH_COURSE_IDS.subList(0, MATH_COURSE_IDS.indexOf(course)).all { id ->
        progress[id]?.let { masteryCompletion(it).percent == 100 } == true
    }

// ---------------------------------------------------------------------------------------------
// JSON: mesmos nomes e a mesma ordem de chaves que a web grava.

object MathProgressCodec {
    private val json = Json { ignoreUnknownKeys = false }

    private val V3_KEYS = setOf("level", "mastery", "correct", "best", "errors", "mastered", "solved", "seen")
    private val V4_KEYS = V3_KEYS + setOf("extraSolved", "extraSeen", "attempts", "recent", "retry")
    private val V5_KEYS = V4_KEYS + setOf("confirmed", "finalSeen", "final", "recovery", "cooldown")

    private fun ints(list: List<Int>) = JsonArray(list.map { JsonPrimitive(it) })

    fun encode(p: MasteryProgress): JsonObject = JsonObject(
        buildMap {
            put("level", JsonPrimitive(p.level))
            put("mastery", JsonPrimitive(p.mastery))
            put("correct", JsonPrimitive(p.correct))
            put("best", JsonPrimitive(p.best))
            p.errors?.let { put("errors", JsonPrimitive(it)) }
            put("mastered", JsonPrimitive(p.mastered))
            put("solved", ints(p.solved))
            put("seen", ints(p.seen))
            put("extraSolved", ints(p.extraSolved))
            put("extraSeen", ints(p.extraSeen))
            put("attempts", JsonPrimitive(p.attempts))
            put("recent", ints(p.recent))
            put("retry", JsonArray(p.retry.map { JsonObject(mapOf("seed" to JsonPrimitive(it.seed), "due" to JsonPrimitive(it.due))) }))
            put("confirmed", JsonPrimitive(p.confirmed))
            put("finalSeen", ints(p.finalSeen))
            put(
                "final",
                p.final?.let {
                    JsonObject(
                        mapOf(
                            "level" to JsonPrimitive(it.level), "slots" to ints(it.slots),
                            "answered" to JsonPrimitive(it.answered), "correct" to JsonPrimitive(it.correct),
                        ),
                    )
                } ?: JsonNull,
            )
            put(
                "recovery",
                JsonArray(
                    p.recovery.map {
                        JsonObject(
                            mapOf(
                                "seed" to JsonPrimitive(it.seed), "kind" to JsonPrimitive(it.kind), "due" to JsonPrimitive(it.due),
                                "updated" to JsonPrimitive(it.updated), "resolved" to JsonPrimitive(it.resolved),
                            ),
                        )
                    },
                ),
            )
            put("cooldown", JsonPrimitive(p.cooldown))
        },
    )

    /** Inteiro seguro de JSON (Number.isSafeInteger), sem aceitar texto nem fração. */
    private fun int(e: JsonElement?): Int? {
        val p = e as? JsonPrimitive ?: return null
        if (p.isString) return null
        val d = p.doubleOrNull ?: return null
        if (d != Math.floor(d) || d < -9.007199254740991E15 || d > 9.007199254740991E15) return null
        if (d > Int.MAX_VALUE || d < Int.MIN_VALUE) return null
        return d.toInt()
    }

    private fun masks(e: JsonElement?): List<Int>? {
        val a = e as? JsonArray ?: return null
        if (a.size != 6) return null
        return a.map { m -> int(m)?.takeIf { it in 0..QUESTION_MASK } ?: return null }
    }

    private fun intList(e: JsonElement?): List<Int>? = (e as? JsonArray)?.map { int(it) ?: return null }

    /** Lê um registro de uma das três gerações; null se a forma não confere. */
    private fun decodeShape(o: JsonObject, keys: Set<String>, generation: Int): MasteryProgress? {
        if (o.keys.any { it !in keys }) return null
        val level = int(o["level"]) ?: return null
        val mastery = int(o["mastery"]) ?: return null
        val correct = int(o["correct"]) ?: return null
        val best = int(o["best"]) ?: return null
        if (level < 0 || mastery < 0 || correct < 0 || best < 0) return null
        val errors = if ("errors" in o) int(o["errors"]) ?: return null else null
        val mastered = int(o["mastered"]) ?: return null
        val solved = masks(o["solved"]) ?: return null
        val seen = masks(o["seen"]) ?: return null
        var p = MasteryProgress(level, mastery, correct, best, errors, mastered, solved, seen)
        if (generation >= 4) {
            val retry = (o["retry"] as? JsonArray)?.map { item ->
                val r = item as? JsonObject ?: return null
                if (r.size != 2) return null
                RetryItem(int(r["seed"]) ?: return null, int(r["due"]) ?: return null)
            } ?: return null
            p = p.copy(
                extraSolved = masks(o["extraSolved"]) ?: return null,
                extraSeen = masks(o["extraSeen"]) ?: return null,
                attempts = int(o["attempts"]) ?: return null,
                recent = intList(o["recent"]) ?: return null,
                retry = retry,
            )
        }
        if (generation >= 5) {
            val finalElement = o["final"] ?: return null
            val final = if (finalElement is JsonNull) null else {
                val f = finalElement as? JsonObject ?: return null
                if (f.size != 4) return null
                FinalRound(
                    int(f["level"]) ?: return null, intList(f["slots"]) ?: return null,
                    int(f["answered"]) ?: return null, int(f["correct"]) ?: return null,
                )
            }
            val recovery = (o["recovery"] as? JsonArray)?.map { item ->
                val r = item as? JsonObject ?: return null
                if (r.size != 5) return null
                val kind = (r["kind"] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull ?: return null
                val resolved = (r["resolved"] as? JsonPrimitive)?.takeIf { !it.isString }?.booleanOrNull ?: return null
                Recovery(int(r["seed"]) ?: return null, kind, int(r["due"]) ?: return null, int(r["updated"]) ?: return null, resolved)
            } ?: return null
            p = p.copy(
                confirmed = int(o["confirmed"]) ?: return null,
                finalSeen = intList(o["finalSeen"])?.takeIf { it.size == 6 } ?: return null,
                final = final,
                recovery = recovery,
                cooldown = int(o["cooldown"]) ?: return null,
            )
        }
        val valid = when (generation) {
            3 -> validMathGame(p)
            4 -> validChallengeProgress(p)
            else -> validMasteryProgress(p)
        }
        return p.takeIf { valid }
    }

    private fun parseRecord(raw: String?, generation: Int): Map<String, MasteryProgress> {
        val keys = when (generation) { 3 -> V3_KEYS; 4 -> V4_KEYS; else -> V5_KEYS }
        val root = try { json.parseToJsonElement(raw ?: "{}") as? JsonObject } catch (_: Exception) { null } ?: return emptyMap()
        return root.mapNotNull { (id, value) ->
            if (id !in MATH_COURSE_IDS) return@mapNotNull null
            val p = (value as? JsonObject)?.let { decodeShape(it, keys, generation) } ?: return@mapNotNull null
            id to p
        }.toMap()
    }

    fun parseMathGame(raw: String?) = parseRecord(raw, 3)
    fun parseChallengeProgress(raw: String?) = parseRecord(raw, 4)
    fun parseMasteryProgress(raw: String?) = parseRecord(raw, 5)

    /** readMathGame(): junta v3 em v4 e v4 em v5, como a web. */
    fun readMathGame(v3: String?, v4: String?, v5: String?): Map<String, MasteryProgress> {
        val previous = parseChallengeProgress(v4).toMutableMap()
        for ((course, old) in parseMathGame(v3)) {
            val upgraded = upgradeChallengeProgress(old)
            previous[course] = previous[course]?.let { mergeChallengeProgress(it, upgraded) } ?: upgraded
        }
        val modern = parseMasteryProgress(v5).toMutableMap()
        for ((course, p) in previous) {
            val old = upgradeMasteryProgress(p)
            modern[course] = modern[course]?.let { mergeMasteryProgress(it, old) } ?: old
        }
        return modern
    }

    /** Texto do registro v5 inteiro, na ordem de lugares em que o mapa foi montado. */
    fun encodeAll(all: Map<String, MasteryProgress>): String = JsonObject(all.mapValues { encode(it.value) }).toString()
}
