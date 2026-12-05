package olenastudy.app.domain.math

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Porte literal do motor da web: assessMath (src/domain/adaptive-math.ts), nextChallenge e
 * assessChallenge (math-challenge-engine.ts), nextMasteryQuestion, assessMastery e mistakeKind
 * (math-mastery-engine.ts). Tudo roda no aparelho, como na web.
 */
data class MathMilestone(val topic: String, val courseComplete: Boolean)

data class MathAssessment(
    val correct: Boolean,
    val timedOut: Boolean,
    val fast: Boolean,
    val points: Int,
    val streak: Int,
    val message: String,
    val progress: MasteryProgress,
    val milestone: MathMilestone?,
    /** "passed", "retry" ou null. */
    val finalOutcome: String?,
    val question: MathQuestion,
)

/** Number(value.toFixed(2)) da web: arredonda o valor exato, metade para longe do zero. */
fun roundTwo(value: Double): Double =
    if (!value.isFinite()) value else BigDecimal(value).setScale(2, RoundingMode.HALF_UP).toDouble()

private data class BaseAssessment(
    val correct: Boolean,
    val timedOut: Boolean,
    val fast: Boolean,
    val points: Int,
    val streak: Int,
    val message: String,
)

/** assessMath: pontos, velocidade e mensagem. O progresso v2 que ela devolve não é usado aqui. */
private fun assessMath(level: Int, question: MathQuestion, choice: Double, elapsed: Double, streak: Int, timedOut: Boolean): BaseAssessment {
    val limit = question.budget.toDouble() / question.drain
    val expired = timedOut || elapsed >= limit
    val correct = !expired && choice == question.answer
    val fast = !expired && elapsed <= limit * 0.32
    val nextStreak = if (correct) streak + 1 else 0
    val points = if (correct) 10 + level * 4 + (if (fast) 6 else 0) + minOf(5, nextStreak) * 2 else 0
    val message = when {
        expired -> "Putz! Perdeu a vez!"
        correct -> when {
            fast -> "MUITO RÁPIDO!"
            elapsed < question.budget * 0.7 -> "WOW! BOA!"
            else -> "BOA, NO SEU RITMO!"
        }
        // A web ainda calcula "Vamos retomar...", mas os dois motores trocam por esta mensagem.
        else -> "Poxa! Quem sabe na próxima!"
    }
    return BaseAssessment(correct, expired, fast, points, nextStreak, message)
}

class MathEngine(private val bank: MathBank) {

    fun nextChallenge(course: String, p: MasteryProgress): MathQuestion {
        val level = p.level
        val seeds = (0 until 48).map { level * 48 + it + 1 }
        val recent = p.recent.toSet()
        val due = p.retry.filter { it.due <= p.attempts && it.seed !in recent }
        val review = seeds.filter { hasChallenge(p, it, true) && it !in recent }
        val seed = if (due.isNotEmpty() && p.attempts % 4 == 0) {
            due.sortedWith(compareBy<RetryItem> { it.due }.thenBy { it.seed })[0].seed
        } else if (p.attempts > 0 && p.attempts % 8 == 0 && review.isNotEmpty()) {
            review[(p.attempts / 8 - 1) % review.size]
        } else {
            val unseen = seeds.filter { !hasChallenge(p, it) && it !in recent }
            val unsolved = seeds.filter { !hasChallenge(p, it, true) && it !in recent }
            val available = when {
                unseen.isNotEmpty() -> unseen
                unsolved.isNotEmpty() -> unsolved
                else -> seeds.filter { it !in recent }
            }
            val desired = if (unseen.isNotEmpty()) (countSolved(p.seen[level]) + countSolved(p.extraSeen[level])) % 8 else p.attempts % 8
            val difficultyOrder = listOf(0, 2, 4, 1, 3, 5)
            available.sortedWith { a, b ->
                val ai = (a - 1) % 48
                val bi = (b - 1) % 48
                val distanceA = (ai / 6 - desired + 8) % 8
                val distanceB = (bi / 6 - desired + 8) % 8
                when {
                    distanceA != distanceB -> distanceA - distanceB
                    difficultyOrder.indexOf(ai % 6) != difficultyOrder.indexOf(bi % 6) ->
                        difficultyOrder.indexOf(ai % 6) - difficultyOrder.indexOf(bi % 6)
                    else -> a - b
                }
            }[0]
        }
        return bank.challengeQuestion(course, level, (seed - 1) % 48, p.attempts + 1)
    }

    /** assessChallenge: só o progresso v4 seguinte (a pergunta e o marco dela não são usados pelo v5). */
    private fun assessChallengeProgress(p: MasteryProgress, question: MathQuestion, correct: Boolean): MasteryProgress {
        val solved = p.solved.toMutableList()
        val seen = p.seen.toMutableList()
        val extraSolved = p.extraSolved.toMutableList()
        val extraSeen = p.extraSeen.toMutableList()
        val index = (question.seed - 1) % 48
        val bit = 1 shl (index % 24)
        val level = p.level
        if (index < 24) seen[level] = seen[level] or bit else extraSeen[level] = extraSeen[level] or bit
        if (correct) {
            if (index < 24) solved[level] = solved[level] or bit else extraSolved[level] = extraSolved[level] or bit
        }
        val retry = p.retry.filter { it.seed != question.seed }.toMutableList()
        if (!correct) retry += RetryItem(question.seed, minOf(100004, p.attempts + 5))
        return normalizeChallenge(
            p.copy(
                solved = solved, seen = seen, extraSolved = extraSolved, extraSeen = extraSeen,
                attempts = minOf(100000, p.attempts + 1),
                recent = (p.recent + question.seed).takeLast(4),
                retry = retry,
                correct = minOf(100000, p.correct + if (correct) 1 else 0),
            ),
        )
    }

    private data class Location(val level: Int, val index: Int)

    private fun location(q: MathQuestion) =
        if (q.seed > 288) Location((q.seed - 289) / 24, 24 + (q.seed - 289) % 24)
        else Location((q.seed - 1) / 48, (q.seed - 1) % 48)

    private val subtraction = Regex("^(\\d+) − (\\d+)(?:\\. Resultado\\?)?$")

    /** A alternativa sugere uma família de erro, não prova o raciocínio do aluno. */
    fun mistakeKind(course: String, q: MathQuestion, choice: Double, timedOut: Boolean = false): String {
        if (timedOut) return "time"
        val level = location(q).level
        if (course == "foundations" && level == 1 && q.format in listOf(0, 6)) {
            val match = subtraction.find(q.expression)
            if (match != null && match.groupValues[1].toLong() % 10 < match.groupValues[2].toLong() % 10 && choice == q.answer + 10)
                return "regrouping"
        }
        if (course == "foundations" && ((level < 2 && q.format == 1) || (level in listOf(2, 3) && q.format == 2)))
            return "inverse"
        if (q.answer != 0.0 && choice == -q.answer) return "sign"
        if (q.answer != 0.0 && listOf(q.answer * 2, q.answer / 2, q.answer * 10, q.answer / 10).any { roundTwo(it) == choice })
            return "scale"
        if (course == "advanced" && level == 4) return "order"
        return "rule"
    }

    /** context(p): evidência v4 com a etapa do domínio e sem revanches. */
    private fun context(p: MasteryProgress) = challengeEvidence(p).copy(level = masteryCompletion(p).level, retry = emptyList())

    private fun recoveryQuestion(course: String, p: MasteryProgress, r: Recovery): MathQuestion? {
        val level = (r.seed - 1) / 48
        val format = ((r.seed - 1) % 48) / 6
        return (0 until 6).map { bank.challengeQuestion(course, level, format * 6 + it, p.attempts + 1) }
            .filter { it.seed != r.seed && !p.recent.contains(it.seed) }
            .filter { q -> r.kind == "time" || q.choices.any { c -> c != q.answer && mistakeKind(course, q, c) == r.kind } }
            .sortedWith(compareBy<MathQuestion> { if (hasChallenge(p, it.seed)) 1 else 0 }.thenBy { it.seed })
            .firstOrNull()
    }

    private fun dueRecovery(course: String, p: MasteryProgress): Pair<Recovery, MathQuestion>? =
        p.recovery.filter { !it.resolved && it.due <= p.attempts }
            .sortedWith(compareBy<Recovery> { it.due }.thenBy { it.seed })
            .asSequence()
            .mapNotNull { r -> recoveryQuestion(course, p, r)?.let { r to it } }
            .firstOrNull()

    fun nextMasteryQuestion(course: String, p: MasteryProgress): MathQuestion {
        val final = pendingFinal(p)
        if (final != null) {
            val position = countSolved(final.answered)
            return bank.challengeQuestion(course, final.level, 48 + final.slots[position], p.attempts + 1)
                .copy(phase = MathPhase.Final, position = position)
        }
        val recovery = if (p.attempts % 4 == 0 || p.cooldown > 0) dueRecovery(course, p) else null
        if (recovery != null) return recovery.second.copy(phase = MathPhase.Recovery, position = null)
        return nextChallenge(course, context(p)).copy(phase = MathPhase.Practice, position = null)
    }

    fun assessMastery(
        course: String,
        p: MasteryProgress,
        q: MathQuestion,
        choice: Double,
        elapsed: Double,
        streak: Int,
        timedOut: Boolean = false,
    ): MathAssessment {
        val ctx = context(p)
        val base = assessMath(ctx.level, q, choice, elapsed, streak, timedOut)
        var next = p
        val final = if (q.phase == MathPhase.Final) pendingFinal(p)!! else null
        var finalOutcome: String? = null
        if (final != null) {
            val position = countSolved(final.answered)
            val finalSeen = p.finalSeen.toMutableList()
            finalSeen[final.level] = finalSeen[final.level] or (1 shl final.slots[position])
            next = next.copy(
                finalSeen = finalSeen,
                attempts = minOf(100000, p.attempts + 1),
                correct = minOf(100000, p.correct + if (base.correct) 1 else 0),
                final = final.copy(
                    answered = final.answered or (1 shl position),
                    correct = final.correct or (if (base.correct) 1 shl position else 0),
                ),
            )
            if (next.final!!.answered == 31) finalOutcome = if (countSolved(next.final!!.correct) >= 4) "passed" else "retry"
        } else {
            val assessed = assessChallengeProgress(ctx, q, base.correct)
            // { ...next, ...assessed.progress }: só os campos v4 vêm do resultado.
            next = next.copy(
                level = assessed.level, mastery = assessed.mastery, correct = assessed.correct, best = assessed.best,
                errors = assessed.errors, mastered = assessed.mastered, solved = assessed.solved, seen = assessed.seen,
                extraSolved = assessed.extraSolved, extraSeen = assessed.extraSeen, attempts = assessed.attempts,
                recent = assessed.recent, retry = assessed.retry,
                cooldown = maxOf(0, p.cooldown - 1),
            )
        }
        val target = if (q.phase == MathPhase.Recovery) dueRecovery(course, p)?.first else null
        var recovery = p.recovery.map { r ->
            if (target != null && r.seed == target.seed)
                r.copy(resolved = base.correct, updated = next.attempts, due = minOf(100004, next.attempts + 4))
            else r
        }
        if (!base.correct) {
            val (level, index) = location(q)
            val seed = level * 48 + index + 1
            recovery = listOf(
                Recovery(seed, mistakeKind(course, q, choice, base.timedOut), minOf(100004, next.attempts + 4), next.attempts, false),
            ) + recovery.filter { it.seed != seed }
        }
        next = settleMastery(next.copy(recovery = recovery.take(6)))
        val milestone = if (next.confirmed != p.confirmed) MathMilestone(q.topic, next.confirmed == 63) else null
        return MathAssessment(
            correct = base.correct,
            timedOut = base.timedOut,
            fast = base.fast,
            points = base.points,
            streak = base.streak,
            message = base.message,
            progress = next,
            milestone = milestone,
            finalOutcome = finalOutcome,
            question = nextMasteryQuestion(course, next),
        )
    }
}
