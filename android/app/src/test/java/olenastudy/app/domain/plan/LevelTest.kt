package olenastudy.app.domain.plan

import olenastudy.app.ui.plan.PlanDraft
import olenastudy.app.ui.plan.PracticePage
import olenastudy.app.ui.plan.practicePages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LevelTest {
    private val lessons = Lessons.load("mathematics", "ENEM") { File("src/main/assets", it).readText() }
    private val topics = listOf("Porcentagem", "Regra de três")
    private fun pages(level: Int, step: PlanStep = PlanStep.Practice, hidden: Set<String> = emptySet()) =
        practicePages(listOf(lessons.getValue("Porcentagem")), step, level = level, hidden = hidden)
    private fun asked(pages: List<PracticePage>) = pages.filterIsInstance<PracticePage.Ask>().map { it.question.text }

    @Test fun o_teste_pergunta_cada_topico_sem_passar_do_limite() {
        val probes = Level.test(topics, lessons)
        assertEquals(topics, probes.map { it.topic }.distinct())
        assertEquals(4, probes.size)
        val many = lessons.keys.toList().take(12)
        assertTrue(Level.test(many, lessons).size <= Level.TEST_SIZE)
    }

    @Test fun as_respostas_ajustam_o_nivel() {
        val said = mapOf("a" to Level.MASTERED, "b" to Level.LITTLE, "c" to Level.LITTLE, "d" to Level.KNOWN)
        val got = Level.adjust(said, listOf("a" to false, "a" to false, "b" to true, "b" to true, "c" to true, "d" to true, "d" to false))
        assertEquals(mapOf("a" to Level.LITTLE, "b" to Level.MASTERED, "c" to Level.KNOWN, "d" to Level.KNOWN), got)
    }

    @Test fun o_nivel_muda_explicacoes_e_a_ordem_da_questao_da_prova() {
        val applied = lessons.getValue("Porcentagem").applied.single().text
        fun concepts(level: Int) = pages(level).count { it is PracticePage.Concept }
        assertTrue(concepts(Level.LITTLE) > concepts(Level.MASTERED))
        assertTrue(applied in asked(pages(Level.MASTERED)))
        assertTrue(applied !in asked(pages(Level.MASTERED, PlanStep.Master)))
        assertTrue(applied !in asked(pages(Level.KNOWN)))
    }

    @Test fun questao_reportada_nao_volta() {
        val first = asked(pages(Level.KNOWN)).first()
        assertTrue(first !in asked(pages(Level.KNOWN, hidden = setOf(first))))
    }

    @Test fun o_parecido_e_outra_pergunta() {
        val lesson = lessons.getValue("Porcentagem")
        val used = lesson.bank.map { it.text }.toSet()
        assertTrue(Level.similar(lesson, used)!!.text !in used)
    }

    @Test fun o_rascunho_guarda_os_niveis_e_o_material() {
        val draft = PlanDraft("mathematics", "ENEM", null, topics, listOf(PlanMaterial("uri", "nome")), 3, mapOf("Porcentagem" to 2, "Regra de três" to 1))
        assertEquals(draft, PlanDraft.restore(draft.saved()))
    }

    private fun plan(level: Int, roads: Int, topic: String): List<String> {
        val seen = mutableSetOf<String>()
        val texts = mutableListOf<String>()
        for (road in 0 until roads) for (step in listOf(PlanStep.Practice, PlanStep.Reinforce, PlanStep.Master)) {
            practicePages(Lessons.forRoad(lessons, listOf(topic), roads, road), step, seen = seen.toSet(), level = level)
                .filterIsInstance<PracticePage.Ask>().forEach { texts += it.question.text + it.question.right; seen += it.question.text + "|" + it.question.right }
        }
        return texts
    }

    @Test fun quem_domina_recebe_outras_perguntas() {
        val topic = lessons.keys.first { it == "Porcentagem" }
        val little = plan(Level.LITTLE, 1, topic).toSet()
        val mastered = plan(Level.MASTERED, 1, topic).toSet()
        assertTrue(little.intersect(mastered).size * 100 / little.size < 60)
    }

    @Test fun cada_nivel_tem_tres_circulos_com_perguntas_em_todo_topico() {
        lessons.keys.forEach { topic ->
            Level.names.indices.forEach { level ->
                listOf(PlanStep.Practice, PlanStep.Reinforce, PlanStep.Master).forEach { step ->
                    assertTrue("$topic $level $step", asked(practicePages(listOf(lessons.getValue(topic)), step, level = level)).size >= 2)
                }
            }
        }
    }

    @Test fun passou_do_conteudo_novo_a_estrada_e_revisao_curta() {
        val topic = "Probabilidade"
        val fresh = Lessons.fresh(lessons, listOf(topic))
        val news = fresh.getValue(topic)
        val titles = PlanRules.titles(listOf(topic), news + 2, fresh)
        assertEquals("Revisão: $topic", titles.last())
        val review = Lessons.forRoad(lessons, listOf(topic), news + 2, news)
        assertTrue(review.single().review > 0)
        assertTrue(practicePages(review, PlanStep.Practice).count { it is PracticePage.Concept } == 1)
        assertTrue(asked(practicePages(review, PlanStep.Practice)).size < asked(practicePages(listOf(lessons.getValue(topic)), PlanStep.Practice)).size)
    }
}
