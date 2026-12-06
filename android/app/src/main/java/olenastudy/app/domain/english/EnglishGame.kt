package olenastudy.app.domain.english

import olenastudy.app.domain.math.ArcadeClock

/** Uma resposta errada da rodada, para a revisão com a Olena. */
data class EnglishMiss(val id: Int, val choice: String, val timedOut: Boolean)

/** O estado de uma parte: o livro (resolvidas e confirmada) e as quatro respostas de revisão depois de uma falha na confirmação. */
data class EnglishPartState(val solved: Set<Int> = emptySet(), val confirmed: Boolean = false, val review: Int = 0)

/**
 * Regras da partida de Inglês, portadas de src/components/english-island-journey.tsx e de
 * src/domain/language-progress.ts (englishProgress): corrigir, cronometrar, encerrar e aplicar a rodada ao progresso.
 */
object EnglishGame {
    const val TARGET = 100
    const val FINAL_QUESTIONS = 5
    const val FINAL_PASS = 4
    const val POINTS_PER_CORRECT = 20
    const val XP_PER_CORRECT = 4

    fun bankSize(rules: EnglishRules, part: Int): Int = if (part == 0) rules.a1Bank else rules.bankSize(part)

    /** A1 é a parte 0 com o conteúdo do currículo 5. */
    fun isA1(part: Int, course: EnglishCourse) = part == 0 && course.a1 != null

    /** meaning compara texto normalizado; gap, reply e order comparam a chave da resposta. */
    fun isCorrect(question: EnglishQuestion, value: String, timedOut: Boolean): Boolean = !timedOut &&
        if (question.kind == "meaning") EnglishQuestions.normalize(value) == EnglishQuestions.normalize(question.answer)
        else EnglishRules.answerKey(value) == EnglishRules.answerKey(question.answer)

    /** (orçamento, escoamento) da questão: a confirmação usa dificuldade 3, a prática 1 + ⌊nível/2⌋ no máximo 3. */
    fun timing(question: EnglishQuestion, final: Boolean): Pair<Int, Int> =
        ArcadeClock.questionTiming(question.phrase.length, if (final) 3 else minOf(3, 1 + question.level / 2))

    fun canConfirm(rules: EnglishRules, part: Int, a1: Boolean, solved: Set<Int>): Boolean =
        solved.size >= TARGET && if (a1) rules.a1Coverage(solved).ready else rules.learningReady(part, solved)

    /** A prática termina com a meta e a cobertura atingidas, ou quando o banco acaba (at + 1 questões respondidas). */
    fun practiceEnded(rules: EnglishRules, part: Int, a1: Boolean, solvedAfter: Set<Int>, answered: Int): Boolean =
        canConfirm(rules, part, a1, solvedAfter) || answered >= bankSize(rules, part)

    /** As cinco questões da confirmação; [accepted] é quantas tentativas aceitas a parte já tem (gira a escolha). */
    fun finalIds(rules: EnglishRules, part: Int, a1: Boolean, accepted: Int): List<Int> =
        if (a1) List(FINAL_QUESTIONS) { i -> 120 + ((i + accepted / 5) % 6) * 20 + 16 + (i % 4) }
        else rules.confirmation(part, accepted)

    /** Reserva: o acerto devolve segundos se foi rápido (até 32% do tempo), o tempo esgotado tira 4. */
    fun fast(elapsed: Double, budget: Int, drain: Int) = elapsed <= budget.toDouble() / drain * 0.32

    /** Uma resposta da prática: acerto entra no livro e abate a revisão (englishProgress, modo practice). */
    fun applyPractice(state: EnglishPartState, id: Int, correct: Boolean): EnglishPartState =
        state.copy(
            solved = if (correct) state.solved + id else state.solved,
            review = maxOf(0, state.review - if (correct) 1 else 0),
        )

    /** Fim da confirmação: com cinco respostas e 4 certas a parte fica confirmada; senão volta a revisão de 4. */
    fun applyFinal(state: EnglishPartState, answers: Int, correct: Int): EnglishPartState =
        if (answers == FINAL_QUESTIONS && correct >= FINAL_PASS) state.copy(confirmed = true) else state.copy(review = FINAL_PASS)

    fun xp(correct: Int) = correct * XP_PER_CORRECT
    fun points(correct: Int) = correct * POINTS_PER_CORRECT
}
