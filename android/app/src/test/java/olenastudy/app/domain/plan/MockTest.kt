package olenastudy.app.domain.plan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class MockTest {
    private fun load(subject: String) = Lessons.load(subject) { File("src/main/assets", it).readText() }
    private fun plan(subject: String, count: Int) = PlanRules.build("x", subject, "ENEM", null, emptyList(), emptyList(), count, LocalDate.of(2026, 12, 20))

    @Test fun so_a_ultima_estrada_tem_o_simulado() {
        for (count in 3..8) {
            val plan = plan("biology", count)
            assertTrue(plan.sessions.dropLast(1).none { PlanStep.Exam in it.steps })
            assertEquals(PlanStep.Exam, plan.sessions.last().steps.last())
        }
        var plan = plan("biology", 3)
        listOf(PlanStep.Practice, PlanStep.Reinforce, PlanStep.Master, PlanStep.Write).forEach { plan = plan.complete(0, it) }
        assertTrue(plan.sessions[0].finished)
        assertEquals(1, plan.currentIndex)
    }

    @Test fun planos_salvos_antes_perdem_a_prova_das_estradas_do_meio() {
        val old = plan("biology", 3).let { it.copy(sessions = it.sessions.map { s -> s.copy(last = true) }) }
        assertEquals(listOf(false, false, true), PlanRules.named(old).sessions.map { it.last })
    }

    @Test fun o_simulado_junta_o_plano_inteiro_em_toda_materia_sem_repetir() {
        PlanSubjects.all.forEach { subject ->
            val plan = plan(subject.id, 4)
            val items = Mock.items(plan, load(subject.id))
            assertTrue("${subject.id} ${items.size}", items.size in 10..Mock.SIZE)
            items.forEachIndexed { i, one -> items.drop(i + 1).forEach { assertTrue(one.question.text, !sameQuestion(one.question, it.question)) } }
        }
    }

    @Test fun o_que_foi_errado_entra_e_a_excluida_nao_pontua() {
        val plan = plan("biology", 3)
        val lessons = load("biology")
        val missed = planLessons(plan, lessons, 2, PlanStep.Practice).first().facts().last().text
        assertTrue(Mock.items(plan.copy(misses = listOf(missed)), lessons).any { it.question.text == missed })
        val items = listOf(MockItem(Question("a", "1", listOf("2"), ""), 1), MockItem(Question("b", "1", listOf("2"), ""), 2))
        assertEquals(MockScore(2, 2), mockScore(items, listOf(null, "1"), setOf(0)))
        assertEquals(33, mockScore(items, listOf("1", "2"), emptySet()).percent)
    }
}
