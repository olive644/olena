package olenastudy.app.domain.plan

import olenastudy.app.ui.plan.PracticePage
import olenastudy.app.ui.plan.practicePages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class CardsTest {
    private val assets = File("src/main/assets")
    private val circles = listOf(PlanStep.Practice, PlanStep.Reinforce, PlanStep.Master)
    private fun load(subject: String) = Lessons.load(subject) { File(assets, it).readText() }
    private fun explained(lessons: List<Lesson>, step: PlanStep) = practicePages(lessons, step).filterIsInstance<PracticePage.Concept>().map { it.lesson.concept }

    @Test fun cada_circulo_tem_duas_explicacoes_que_nao_se_repetem_na_estrada_em_toda_materia() {
        PlanSubjects.all.forEach { subject ->
            load(subject.id).values.distinctBy { it.concept }.forEach { lesson ->
                val all = circles.flatMap { step -> explained(listOf(lesson), step).also { assertEquals("${lesson.topic} $step", 2, it.size) } }
                assertEquals(lesson.topic, 6, all.distinct().size)
            }
        }
    }

    @Test fun os_topicos_de_ingles_portugues_e_matematica_tem_explicacoes_escritas() {
        listOf("english", "portuguese", "mathematics").forEach { subject ->
            val missing = load(subject).values.distinctBy { it.concept }.filter { it.cards.size < 4 }.map { it.topic }
            assertEquals(subject, emptyList<String>(), missing)
        }
    }

    @Test fun material_tambem_tem_duas_explicacoes_por_circulo() {
        val plan = PlanRules.build("x", "mathematics", "ENEM", null, emptyList(), listOf(PlanMaterial("u", "Adicao e Subtracao.pdf")), 3, LocalDate.of(2026, 12, 20))
        val all = circles.flatMap { explained(planLessons(plan, emptyMap(), 0, it), it) }
        assertEquals(6, all.size)
        assertTrue(all.distinct().size == 6)
    }
}
