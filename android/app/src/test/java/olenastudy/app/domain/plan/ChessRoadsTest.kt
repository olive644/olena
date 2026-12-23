package olenastudy.app.domain.plan

import olenastudy.app.ui.plan.PracticePage
import olenastudy.app.ui.plan.practicePages
import olenastudy.app.ui.plan.seenKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

/** O xadrez com várias estradas: cada uma precisa ter conteúdo próprio nos três círculos de perguntas, até a última. */
class ChessRoadsTest {
    private val assets = File("src/main/assets")
    private val today = LocalDate.of(2026, 12, 20)
    private val circles = listOf(PlanStep.Practice, PlanStep.Reinforce, PlanStep.Master)
    private val lessons = Lessons.load("chess", null) { File(assets, it).readText() }
    private fun asked(roadLessons: List<Lesson>, step: PlanStep) = practicePages(roadLessons, step).filterIsInstance<PracticePage.Ask>().map { seenKey(it.question) }
    private fun plan(topics: List<String>, count: Int) = PlanRules.build("x", "chess", null, today.plusDays(60), topics, emptyList(), count, today)

    @Test fun cada_estrada_de_varias_tem_aula_e_perguntas_nos_tres_circulos() {
        val all = PlanTopics.of("chess", null).flatten()
        val problems = mutableListOf<String>()
        for (size in 1..5) {
            val topics = all.take(size)
            val fresh = Lessons.fresh(lessons, topics).values.sum()
            for (count in 1..(fresh + 2).coerceAtMost(12)) {
                val plan = plan(topics, count)
                for (road in 0 until plan.sessions.size) {
                    val roadLessons = planLessons(plan, lessons, road, PlanStep.Practice)
                    if (roadLessons.isEmpty()) problems += "tópicos=$size estradas=$count estrada=$road sem aula"
                    circles.forEach { step ->
                        val n = asked(roadLessons, step).size
                        // Estrada de revisão (sem conteúdo novo) é curta de propósito: três perguntas por círculo.
                        val need = if (roadLessons.all { it.review > 0 }) 3 else 4
                        if (n < need) problems += "tópicos=$size estradas=$count estrada=$road $step só $n perguntas"
                    }
                }
            }
        }
        assertTrue(problems.take(40).joinToString("\n"), problems.isEmpty())
    }

    @Test fun estrada_nova_nao_repete_pergunta_da_anterior_enquanto_ha_conteudo_novo() {
        val all = PlanTopics.of("chess", null).flatten()
        for (size in 1..4) {
            val topics = all.take(size)
            // As estradas se revezam entre os assuntos: o número sem repetição é o do assunto com menos continuações vezes a quantidade deles.
            val count = (Lessons.fresh(lessons, topics).values.min() * topics.size).coerceAtMost(10)
            val plan = plan(topics, count)
            val seen = HashSet<String>()
            var repeated = 0
            for (road in 0 until plan.sessions.size) {
                val roadLessons = planLessons(plan, lessons, road, PlanStep.Practice)
                val keys = circles.flatMap { asked(roadLessons, it) }
                repeated += keys.count { !seen.add(it) }
            }
            assertTrue("tópicos=$size estradas=$count repetidas=$repeated", repeated <= 2)
        }
    }

    @Test fun todo_topico_tem_o_mesmo_numero_de_arquivos_de_conteudo() {
        val topics = PlanTopics.of("chess", null).flatten()
        listOf("txt", "bank", "cards", "deep", "extra", "order", "pairs", "parts").forEach { ext ->
            val heads = File(assets, "lessons/chess.$ext").readLines().filter { it.isNotBlank() }.map { it.substringBefore("~").trim() }.toSet()
            assertEquals("chess.$ext", emptyList<String>(), topics.filter { topic -> heads.none { topic in it.split(";") || it == topic } })
        }
    }
}
