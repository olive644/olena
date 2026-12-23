package olenastudy.app.domain.plan

import olenastudy.app.ui.plan.PracticePage
import olenastudy.app.ui.plan.practicePages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MaterialTest {
    @Test fun o_word_vira_paragrafos_com_os_simbolos_certos() {
        val xml = "<w:p><w:r><w:t>Célula</w:t></w:r><w:r><w:t xml:space=\"preserve\"> viva &amp; pequena</w:t></w:r></w:p><w:p><w:pPr/><w:r><w:t>DNA</w:t></w:r></w:p>"
        assertEquals("Célula viva & pequena\nDNA", Material.docxText(xml))
    }

    @Test fun leitura_ruim_avisa_e_leitura_boa_nao() {
        assertNull(Material.readWarning("A célula é a unidade básica da vida e tem membrana.", .92f))
        assertNotNull(Material.readWarning("A célula é a unidade básica da vida.", .4f))
        assertNotNull(Material.readWarning("A c3lul@ € un1d#de b4s1c@ d4 v|da", null))
        assertNotNull(Material.readWarning("  . , ", .9f))
    }

    @Test fun texto_grande_vira_pedacos_dentro_dos_tetos() {
        val pieces = Material.chunks(listOf("palavra ".repeat(3000), "outra ".repeat(3000)))
        assertTrue(pieces.all { it.length <= Material.MAX_PIECE })
        assertTrue(pieces.size <= 12)
        assertTrue(pieces.sumOf { it.length } <= Material.MAX_TOTAL)
    }

    @Test fun a_resposta_da_olena_vira_pergunta_e_nota_e_lixo_fica_fora() {
        val answer = "{\"questions\":[{\"prompt\":\"O que é célula?\",\"options\":[\"Unidade da vida\",\"Um órgão\"],\"answer\":0,\"explanation\":\"Está no texto.\"},{\"prompt\":\"quebrada\",\"options\":[\"a\"],\"answer\":3}]}"
        val made = Material.questions(answer)
        assertEquals(listOf("Unidade da vida"), made.map { it.right })
        assertEquals(listOf("Um órgão"), made.single().wrong)
        assertTrue(Material.questions("não é json").isEmpty())
        assertEquals(100, Material.grade("{\"score\":180,\"right\":[\"a\"]}")?.score)
        assertNull(Material.grade("{\"comment\":\"sem nota\"}"))
    }

    @Test fun as_perguntas_do_material_entram_nas_praticas_e_na_prova() {
        val lessons = Lessons.parse(java.io.File("src/main/assets/lessons/biology.txt").readText()).values.distinctBy { it.concept }
        val extra = List(12) { MaterialQuestion("Do material $it?", "sim $it", listOf("não $it")).toQuestion() }
        val seen = listOf(PlanStep.Practice, PlanStep.Reinforce, PlanStep.Master, PlanStep.Exam).map { step ->
            practicePages(lessons.take(1), step, pool = lessons, extra = extra).filterIsInstance<PracticePage.Ask>()
                .count { it.question.text.startsWith("Do material") }
        }
        assertEquals(listOf(3, 3, 3, 4), seen)
    }
}
