package olenastudy.app.domain.plan

import olenastudy.app.ui.plan.Columns
import olenastudy.app.ui.plan.PracticePage
import olenastudy.app.ui.plan.Rows
import olenastudy.app.ui.plan.holeAt
import olenastudy.app.ui.plan.practicePages
import olenastudy.app.ui.plan.warpMesh
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.hypot

class LessonsLoadTest {
    private val assets = File("src/main/assets")
    private val subjects = File(assets, "lessons").listFiles { file -> file.extension == "txt" }!!.map { it.nameWithoutExtension }
    private fun load(subject: String) = Lessons.load(subject) { File(assets, it).readText() }

    @Test fun o_app_abre_as_aulas_e_os_reforcos_pelo_nome_certo_do_arquivo() {
        subjects.forEach { subject ->
            val lessons = load(subject)
            assertTrue(subject, lessons.isNotEmpty() && lessons.values.all { it.harder.size >= 2 && it.deeper.isNotEmpty() })
        }
    }

    @Test fun toda_estrada_tem_o_que_praticar_mesmo_sem_topico_conhecido() {
        subjects.forEach { subject ->
            val lessons = load(subject)
            for (topics in listOf(emptyList(), listOf("Um tópico que a pessoa inventou"))) for (road in 0..5) {
                val own = Lessons.forRoad(lessons, topics, 6, road)
                PlanStep.entries.filter { it != PlanStep.Write }.forEach { step ->
                    val asked = practicePages(own, step, pool = lessons.values.toList()).filterIsInstance<PracticePage.Ask>()
                    assertTrue("$subject $step", asked.size >= 2)
                }
            }
        }
    }

    @Test fun so_o_material_ja_da_pratica() {
        val extra = List(6) { MaterialQuestion("Do material $it?", "sim $it", listOf("não $it")).toQuestion() }
        assertTrue(practicePages(emptyList(), PlanStep.Practice, extra = extra).isNotEmpty())
        assertTrue(practicePages(emptyList(), PlanStep.Exam, extra = extra).isNotEmpty())
    }

    @Test fun as_contas_geradas_tem_tres_alternativas_validas_e_mudam_com_a_semente() {
        Generated.topics.forEach { topic ->
            for (level in 1..3) {
                val made = (0..200).map { Generated.question(topic, level, it)!! }
                made.forEach { q -> assertEquals("$topic $level ${q.text} ${q.right} ${q.wrong}", 3, (q.wrong + q.right).distinct().size) }
                assertTrue("$topic $level", made.map { it.text }.distinct().size >= 8)
            }
        }
        assertNotEquals(Generated.question("Porcentagem", 1, 1), Generated.question("Porcentagem", 1, 2))
    }

    @Test fun as_contas_geradas_acertam_a_resposta() {
        val sum = Regex("Quanto é (\\d+) \\+ (\\d+) x (\\d+)\\?")
        val share = Regex("Quanto é (\\d+)% de (\\d+)\\?")
        for (seed in 0..100) {
            Generated.question("Números inteiros", 2, seed)!!.let { q ->
                val (a, b, c) = sum.matchEntire(q.text)!!.destructured
                assertEquals((a.toInt() + b.toInt() * c.toInt()).toString(), q.right)
            }
            Generated.question("Porcentagem", 1, seed)!!.let { q ->
                val (rate, base) = share.matchEntire(q.text)!!.destructured
                assertEquals(rate.toInt() * base.toInt(), q.right.toInt() * 100)
            }
        }
    }

    @Test fun o_buraco_negro_engole_a_tela_inteira() {
        val width = 1080f
        val height = 2340f
        val mesh = FloatArray((Columns + 1) * (Rows + 1) * 2)
        warpMesh(0f, width, height, mesh)
        assertEquals(width, mesh[Columns * 2], .5f)
        assertEquals(height, mesh[mesh.size - 1], .5f)
        warpMesh(.9f, width, height, mesh)
        val hole = holeAt(.9f, width, height)
        for (i in mesh.indices step 2) assertTrue(hypot(mesh[i] - hole.x, mesh[i + 1] - hole.y) < 1f)
    }
}
