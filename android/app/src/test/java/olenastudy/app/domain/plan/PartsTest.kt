package olenastudy.app.domain.plan

import olenastudy.app.ui.plan.PracticePage
import olenastudy.app.ui.plan.practicePages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class PartsTest {
    private val assets = File("src/main/assets")
    private fun load(subject: String) = Lessons.load(subject) { File(assets, it).readText() }
    private val steps = PlanStep.entries.filter { it != PlanStep.Write }
    private fun pages(lessons: List<Lesson>) = steps.map { practicePages(lessons, it) }

    @Test fun cada_continuacao_escrita_entra_e_tem_alternativas_validas() {
        File(assets, "lessons").listFiles { file -> file.extension == "parts" }!!.forEach { file ->
            val lessons = Lessons.load(file.nameWithoutExtension) { File(assets, it).readText() }
            val written = file.readLines().count { it.isNotBlank() }
            val parts = lessons.values.distinctBy { it.concept }.flatMap { it.parts }
            assertEquals(file.name, written, parts.size)
            parts.flatMap { it.questions }.forEach { assertEquals(it.text, 3, (it.wrong + it.right).distinct().size) }
        }
    }

    @Test fun um_topico_so_nao_repete_explicacao_nem_pergunta_nas_cinco_estradas() {
        val lessons = load("english")
        val topic = listOf("Cognatos e falsos cognatos")
        val roads = (0..4).map { pages(Lessons.forRoad(lessons, topic, 5, it)) }
        val concepts = roads.map { road -> (road[0].first() as PracticePage.Concept).lesson.concept }
        assertEquals(5, concepts.distinct().size)
        val first = roads.map { road -> road[0].filterIsInstance<PracticePage.Ask>().take(2).map { it.question.text } }.flatten()
        assertEquals(first.size, first.distinct().size)
        assertTrue(roads.all { road -> road.all { it.isNotEmpty() } })
    }

    @Test fun sem_continuacao_a_estrada_seguinte_muda_a_explicacao() {
        val lesson = load("law").values.first()
        assertFalse(Lessons.at(lesson, 1).concept == lesson.concept)
    }

    @Test fun plano_sem_topico_ganha_o_nome_dos_assuntos() {
        val plan = PlanRules.build("x", "mathematics", "ENEM", null, emptyList(), emptyList(), 4, LocalDate.of(2026, 12, 19))
        assertEquals(4, plan.sessions.map { it.title }.distinct().size)
        assertTrue(plan.sessions.none { it.title.startsWith("Sessão") })
        val old = plan.copy(topics = emptyList(), sessions = plan.sessions.mapIndexed { i, s -> s.copy(title = "Sessão de estudo ${i + 1}") })
        assertEquals(plan.sessions, PlanRules.named(old).sessions)
        val file = PlanRules.build("y", "mathematics", "ENEM", null, emptyList(), listOf(PlanMaterial("u", "Adição e subtração.pdf")), 2, LocalDate.of(2026, 12, 19))
        assertEquals("Adição e subtração: Primeiros passos", file.sessions[0].title)
    }

    @Test fun pdf_de_adicao_e_subtracao_nao_vira_fracao() {
        val source = "Adição e subtração. 12 + 7 = 19. 30 - 4 = 26. Somar é juntar, subtrair é tirar."
        val made = Material.arithmetic(source)
        assertTrue(made.size >= 9)
        made.forEach { q ->
            val (a, sign, b) = Regex("(\\d+) ([+-]) (\\d+)").find(q.text)!!.destructured
            assertEquals(if (sign == "+") a.toInt() + b.toInt() else a.toInt() - b.toInt(), q.right.toInt())
            assertTrue(Material.grounded(q, source))
        }
        assertFalse(Material.grounded(MaterialQuestion("Quanto é 1/2 + 1/4?", "3/4", listOf("2/6")), source))
        assertFalse(Material.grounded(MaterialQuestion("Qual fração representa a metade?", "um meio", listOf("um terço")), source))
        assertFalse(Material.grounded(MaterialQuestion("Quanto é 12 + 7?", "20", listOf("19")), source))
        assertTrue(Material.arithmetic("A célula tem núcleo e membrana.").isEmpty())
        val roads = (0..1).map { pages(listOf(materialLesson("Adição", made, it))) }
        roads.flatten().flatten().filterIsInstance<PracticePage.Ask>().forEach { assertTrue(it.question.text.startsWith("Quanto é")) }
        assertTrue(roads[0][0].first() is PracticePage.Concept)
    }
}
