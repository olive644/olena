package olenastudy.app.domain.plan

import olenastudy.app.ui.plan.PracticePage
import olenastudy.app.ui.plan.practicePages
import olenastudy.app.ui.plan.seenKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class StagesTest {
    private val circles = PlanStep.entries.filter { it != PlanStep.Write }
    private fun asked(lessons: List<Lesson>, step: PlanStep) = practicePages(lessons, step).filterIsInstance<PracticePage.Ask>().map { seenKey(it.question) }
    private fun plan(count: Int) = PlanRules.build("x", "mathematics", "ENEM", null, emptyList(),
        listOf(PlanMaterial("u", "Adicao e Subtracao.pdf")), count, LocalDate.of(2026, 12, 20))

    @Test fun adicao_e_subtracao_sobe_de_nivel_sem_repetir_pergunta() {
        for (count in 3..8) {
            val plan = plan(count)
            assertEquals(count, plan.sessions.map { it.title }.distinct().size)
            assertTrue(plan.sessions.first().title.endsWith("Primeiros passos"))
            val all = (0 until count).flatMap { road ->
                val lessons = planLessons(plan, emptyMap(), road, PlanStep.Practice)
                val per = listOf(PlanStep.Practice, PlanStep.Reinforce, PlanStep.Master).flatMap { asked(lessons, it) }
                assertEquals("estrada $road", per.size, per.distinct().size)
                assertTrue(per.size >= 12)
                per
            }
            assertTrue("$count: ${all.size - all.distinct().size} repetidas", all.distinct().size >= all.size * 9 / 10)
        }
        val levels = (0 until 5).map { Stages.lesson(it, 5).concept }
        assertEquals(5, levels.distinct().size)
        assertTrue((0 until 5).all { Stages.lesson(it, 5).again.isNotBlank() })
    }

    @Test fun pdf_de_texto_da_um_trecho_novo_para_cada_estrada() {
        val text = (1..24).joinToString(" ") { "A organela numero $it participa do funcionamento celular por mecanismos especializados." }
            .replace("organela", "estrutura")
        val roads = (0..3).map { Sections.lesson("Celula", text, emptyList(), it, 4)!! }
        assertEquals(4, roads.map { it.concept }.distinct().size)
        val questions = roads.flatMap { it.questions.map { q -> q.text } }
        assertEquals(questions.size, questions.distinct().size)
        assertTrue(roads.all { it.again.isNotBlank() })
    }

    @Test fun circulos_da_mesma_estrada_nao_repetem_perguntas() {
        File("src/main/assets/lessons").listFiles { file -> file.extension == "txt" }!!.forEach { file ->
            val lessons = Lessons.load(file.nameWithoutExtension) { File("src/main/assets", it).readText() }
            lessons.values.distinctBy { it.concept }.forEach { lesson ->
                val per = circles.filter { it != PlanStep.Exam }.flatMap { asked(listOf(lesson), it) }
                assertEquals(lesson.topic, per.size, per.distinct().size)
            }
        }
    }
}
