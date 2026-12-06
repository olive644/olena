package olenastudy.app.domain.english

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Regras da partida de Inglês: correção, tempo, fim da prática e efeito da rodada no progresso (englishProgress da web). */
class EnglishGameTest {
    private val rules = EnglishRules(File("src/main/assets/english/rules.json").readText())
    private val course = EnglishCourse.parse(
        File("src/main/assets/english/english-v4.json").readText(),
        File("src/main/assets/english/english-a1-v1.json").readText(),
        rules,
    )!!

    private fun question(part: Int, id: Int) = EnglishQuestions.question(course, rules, part, id)

    @Test fun meaning_compares_normalized_text_and_other_kinds_compare_the_answer_key() {
        val meaning = question(1, 0)
        assertEquals("meaning", meaning.kind)
        assertTrue(EnglishGame.isCorrect(meaning, "  " + meaning.answer.uppercase() + "  ", false))
        val gap = question(1, 1)
        assertEquals("gap", gap.kind)
        assertTrue(EnglishGame.isCorrect(gap, gap.answer, false))
        assertFalse(EnglishGame.isCorrect(gap, gap.options.first { it != gap.answer }, false))
        assertFalse("tempo esgotado nunca acerta", EnglishGame.isCorrect(gap, gap.answer, true))
    }

    @Test fun order_answers_ignore_case_and_final_punctuation() {
        val order = question(1, 3)
        assertEquals("order", order.kind)
        assertTrue(EnglishGame.isCorrect(order, order.phrase.lowercase().trimEnd('.', '!', '?'), false))
    }

    @Test fun timing_uses_difficulty_three_for_the_confirmation() {
        val q = question(1, 2)
        val (practice, drain) = EnglishGame.timing(q, final = false)
        val (final, _) = EnglishGame.timing(q, final = true)
        assertEquals(1, drain)
        assertEquals(28 + Math.ceil(q.phrase.length / 12.0).toInt() + minOf(3, 1 + q.level / 2 - 1) * 4, practice)
        assertEquals(28 + Math.ceil(q.phrase.length / 12.0).toInt() + 2 * 4, final)
    }

    @Test fun fast_answers_are_the_first_third_of_the_time() {
        assertTrue(EnglishGame.fast(9.0, 30, 1))
        assertFalse(EnglishGame.fast(10.0, 30, 1))
    }

    @Test fun practice_adds_correct_answers_and_pays_down_the_review() {
        var state = EnglishPartState(review = 4)
        state = EnglishGame.applyPractice(state, 7, correct = true)
        state = EnglishGame.applyPractice(state, 8, correct = false)
        assertEquals(setOf(7), state.solved)
        assertEquals(3, state.review)
        repeat(5) { state = EnglishGame.applyPractice(state, 20 + it, true) }
        assertEquals(0, state.review)
    }

    @Test fun confirmation_needs_five_answers_and_four_right() {
        val start = EnglishPartState(solved = (0 until 100).toSet())
        assertTrue(EnglishGame.applyFinal(start, 5, 4).confirmed)
        assertTrue(EnglishGame.applyFinal(start, 5, 5).confirmed)
        val failed = EnglishGame.applyFinal(start, 5, 3)
        assertFalse(failed.confirmed)
        assertEquals(4, failed.review)
        val short = EnglishGame.applyFinal(start, 3, 3)
        assertFalse("chances acabaram antes das cinco: não confirma", short.confirmed)
        assertEquals(4, short.review)
    }

    @Test fun practice_ends_only_when_target_and_coverage_are_ready_or_the_bank_is_over() {
        val all = (0 until rules.bankSize(1)).toSet()
        assertTrue(EnglishGame.practiceEnded(rules, 1, false, all, 1))
        assertFalse(EnglishGame.practiceEnded(rules, 1, false, setOf(1, 2, 3), 10))
        assertTrue(EnglishGame.practiceEnded(rules, 1, false, setOf(1), rules.bankSize(1)))
    }

    @Test fun confirmation_ids_follow_the_web_and_a1_uses_its_own_units() {
        assertEquals(rules.confirmation(2, 7), EnglishGame.finalIds(rules, 2, false, 7))
        val a1 = EnglishGame.finalIds(rules, 0, true, 0)
        assertEquals(listOf(136, 157, 178, 199, 216), a1)
        assertEquals(5, a1.size)
        assertTrue(a1.all { it in 120 until 240 })
    }

    @Test fun points_and_xp_per_correct_answer() {
        assertEquals(60, EnglishGame.points(3))
        assertEquals(12, EnglishGame.xp(3))
    }
}
