package olenastudy.app.domain.plan

import olenastudy.app.ui.plan.PracticePage
import olenastudy.app.ui.plan.practicePages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class FormatsTest {
    private val subjects = listOf("mathematics", "english", "portuguese", "writing", "biology", "chemistry", "physics", "history", "geography", "law", "health", "programming")
    private fun load(subject: String) = Lessons.load(subject, "ENEM") { File("src/main/assets", it).readText() }
    private val loaders = listOf<(Map<String, Lesson>, String) -> Map<String, Lesson>>(Lessons::paired, Lessons::ordered)

    @Test fun todos_os_arquivos_de_ligar_e_ordenar_carregam() {
        subjects.forEach { subject ->
            loaders.zip(listOf("pairs", "order")).forEach { (load, kind) ->
                val file = File("src/main/assets/lessons/$subject.$kind")
                if (file.exists()) {
                    val base = Lessons.load(subject) { name -> if (name.endsWith(".$kind")) "" else File("src/main/assets", name).readText() }
                    load(base, file.readText())
                }
            }
        }
    }

    @Test fun todo_topico_tem_ligar_e_o_circulo_de_reforco_usa() {
        val report = StringBuilder()
        subjects.forEach { subject ->
            val lessons = load(subject)
            val missing = lessons.values.distinctBy { it.concept }.filter { it.pairs.size < 4 }.map { it.topic }
            if (missing.isNotEmpty()) report.appendLine("$subject sem pares: $missing")
            lessons.values.distinctBy { it.concept }.filter { it.pairs.size >= 4 }.forEach { lesson ->
                val reinforce = practicePages(listOf(lesson), PlanStep.Reinforce)
                assertEquals(lesson.topic, 1, reinforce.count { it is PracticePage.Match })
                assertTrue(practicePages(listOf(lesson), PlanStep.Practice, pool = lessons.values.toList()).any { it is PracticePage.Fill })
            }
        }
        assertEquals("", report.toString())
    }

    @Test fun termos_curtos_para_caber_na_tela() {
        subjects.forEach { subject ->
            load(subject).values.distinctBy { it.concept }.forEach { lesson ->
                lesson.pairs.forEach { (term, meaning) ->
                    assertTrue("$subject ${lesson.topic}: $term", term.length <= 34 && meaning.length <= 70)
                }
            }
        }
    }

    @Test fun perguntas_extras_carregam_e_sao_bem_formadas() {
        val report = StringBuilder()
        subjects.forEach { subject ->
            val file = File("src/main/assets/lessons/$subject.extra")
            if (!file.exists()) { report.appendLine("$subject sem .extra"); return@forEach }
            val without = Lessons.load(subject) { name -> if (name.endsWith(".extra")) "" else File("src/main/assets", name).readText() }
            val extended = runCatching { Lessons.extended(without, file.readText()) }.getOrElse { report.appendLine("$subject: ${it.message}"); return@forEach }
            val topics = extended.values.distinctBy { it.concept }
            val covered = topics.count { it.bank.size > (without[it.topic]?.bank?.size ?: 0) }
            if (covered * 100 < topics.size * 85) report.appendLine("$subject: só $covered de ${topics.size} tópicos com perguntas extras")
            topics.forEach { lesson ->
                val before = without[lesson.topic]?.bank?.size ?: 0
                lesson.bank.drop(before).forEach { q ->
                    val all = listOf(q.right) + q.wrong
                    if (all.map { it.lowercase() }.distinct().size != all.size) report.appendLine("$subject ${lesson.topic}: alternativas repetidas em ${q.text}")
                    if (q.why.length < 10) report.appendLine("$subject ${lesson.topic}: porquê curto em ${q.text}")
                }
            }
        }
        assertEquals("", report.toString())
    }
}
