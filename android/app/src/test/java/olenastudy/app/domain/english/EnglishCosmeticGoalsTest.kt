package olenastudy.app.domain.english

import org.junit.Assert.assertEquals
import org.junit.Test

/** Mesmas metas de `englishCosmeticGoals` da web, lidas do livro de Inglês. */
class EnglishCosmeticGoalsTest {
    private fun parts(confirmed: Boolean, vararg solved: Int) = List(8) { EnglishPartRecord(solved.toSet().takeIf { _ -> it == 0 } ?: emptySet(), confirmed) }

    @Test fun empty_or_missing_ledger_earns_nothing() {
        assertEquals(emptySet<String>(), EnglishCosmeticGoals.goals(null))
        assertEquals(emptySet<String>(), EnglishCosmeticGoals.goals(parts(false)))
    }

    @Test fun solved_count_unlocks_the_numbered_goals() {
        assertEquals(setOf("english-correct-1"), EnglishCosmeticGoals.goals(parts(false, 1)))
        assertEquals(setOf("english-correct-1", "english-correct-5", "english-correct-10"), EnglishCosmeticGoals.goals(parts(false, *IntArray(10) { it })))
        assertEquals(true, "english-correct-100" in EnglishCosmeticGoals.goals(List(8) { EnglishPartRecord((it * 20 until it * 20 + 20).toSet()) }))
    }

    @Test fun frame_needs_all_eight_parts_confirmed() {
        assertEquals(true, "english-parts-8" in EnglishCosmeticGoals.goals(parts(true)))
        assertEquals(false, "english-parts-8" in EnglishCosmeticGoals.goals(parts(true).dropLast(1) + EnglishPartRecord()))
        assertEquals(false, "english-parts-8" in EnglishCosmeticGoals.goals(parts(true).take(7)))
    }
}
