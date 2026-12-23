package olenastudy.app.domain.plan

import java.io.File
import java.time.LocalDate
import olenastudy.app.ui.plan.Signs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NewSubjectsTest {
    private val today = LocalDate.of(2026, 12, 20)
    private val assets = File("src/main/assets")

    @Test fun cnh_e_xadrez_nao_tem_prova_nem_simulado() {
        listOf("cnh", "chess").forEach { subject ->
            assertFalse(subject, PlanSubjects.of(subject).exam)
            val plan = PlanRules.build("p", subject, null, today.plusDays(30), emptyList(), emptyList(), 4, today)
            assertTrue(subject, plan.sessions.none { PlanStep.Exam in it.steps })
            assertTrue(subject, plan.sessions.none { it.last })
            assertEquals(4, plan.sessions.first().steps.size)
        }
        assertTrue(PlanSubjects.of("mathematics").exam)
    }

    @Test fun cada_topico_novo_tem_aula_cartas_ligue_e_continuacao() {
        listOf("cnh", "chess").forEach { subject ->
            val topics = PlanTopics.of(subject, null).flatten().toSet()
            val lessons = Lessons.load(subject, null) { File(assets, it).readText() }
            assertTrue("$subject sem aula", lessons.keys.containsAll(topics))
            assertTrue("$subject sem ligue", topics.all { lessons.getValue(it).pairs.size >= 4 })
            assertTrue("$subject sem continuação", topics.all { lessons.getValue(it).parts.isNotEmpty() })
        }
    }

    @Test fun toda_placa_citada_no_conteudo_existe_no_catalogo() {
        val used = File(assets, "lessons").listFiles { f -> f.name.startsWith("cnh.") }!!
            .flatMap { Regex("\\{placa:([a-z0-9-]+)}").findAll(it.readText()).map { m -> m.groupValues[1] }.toList() }.toSet()
        assertTrue(used.isNotEmpty())
        assertEquals(emptySet<String>(), used - Signs.ids.toSet())
    }

    @Test fun cnh_e_xadrez_tem_tres_continuacoes_de_doze_perguntas_por_topico() {
        listOf("cnh", "chess").forEach { subject ->
            val lessons = Lessons.load(subject, null) { File(assets, it).readText() }
            PlanTopics.of(subject, null).flatten().forEach { topic ->
                val lesson = lessons.getValue(topic)
                assertTrue("$subject/$topic ${lesson.parts.size}", lesson.parts.size >= 3)
                lesson.parts.forEachIndexed { i, part -> assertTrue("$subject/$topic parte $i", part.questions.size >= 12) }
            }
        }
    }

    @Test fun nenhuma_pergunta_da_cnh_se_repete_entre_as_estradas_do_topico() {
        val lessons = Lessons.load("cnh", null) { File(assets, it).readText() }
        lessons.values.distinctBy { it.concept }.forEach { lesson ->
            val all = lesson.facts() + lesson.parts.flatMap { it.questions }
            all.forEachIndexed { i, one -> all.drop(i + 1).forEach { assertFalse("${lesson.topic}: ${one.text} / ${it.text}", sameQuestion(one, it)) } }
            all.forEach { assertEquals(it.text, it.wrong.size + 1, (it.wrong + it.right).distinct().size) }
            assertTrue(lesson.topic, lesson.order.isNotEmpty())
        }
    }

    @Test fun a_cnh_segue_as_regras_brasileiras_conferidas() {
        val lessons = Lessons.load("cnh", null) { File(assets, it).readText() }
        val all = lessons.values.distinctBy { it.concept }.flatMap { l -> l.facts() + l.parts.flatMap { it.questions } }
        fun right(start: String) = all.single { it.text.startsWith(start) }.right
        // CTB, art. 261: 40 pontos sem gravíssima, 30 com uma, 20 com duas.
        assertEquals("40 pontos", right("Quem não tem nenhuma infração gravíssima"))
        assertEquals("diminuir a marcha", right("O apito longo do agente"))
        assertEquals("facultativo", right("Nos carros de passeio, o extintor"))
        // No Brasil não há placa de obrigação azul.
        val text = File(assets, "lessons").listFiles { f -> f.name.startsWith("cnh.") }!!.joinToString("\n") { it.readText() }
        assertFalse(Regex("(placa|fundo|círculo)s? azu(l|is)", RegexOption.IGNORE_CASE).containsMatchIn(text))
    }
}
