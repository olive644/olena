package olenastudy.app.domain.plan

import olenastudy.app.ui.plan.PracticePage
import olenastudy.app.ui.plan.practicePages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class NoRepeatTest {
    private val assets = File("src/main/assets")
    private val circles = listOf(PlanStep.Practice, PlanStep.Reinforce, PlanStep.Master)
    private fun load(subject: String) = Lessons.load(subject) { File(assets, it).readText() }
    private fun asked(lesson: Lesson, step: PlanStep) = practicePages(listOf(lesson), step).filterIsInstance<PracticePage.Ask>().map { it.question }

    @Test fun nenhuma_pergunta_volta_em_outro_circulo_nem_reescrita() {
        PlanSubjects.all.forEach { subject ->
            load(subject.id).values.distinctBy { it.concept }.forEach { lesson ->
                val all = circles.flatMap { asked(lesson, it) }
                assertEquals(lesson.topic, all.size, all.map { it.text + it.right }.distinct().size)
                assertTrue(lesson.topic, all.none { it.text.startsWith("Verdadeiro ou falso? Para") })
                all.forEachIndexed { i, one -> all.drop(i + 1).forEach { assertTrue("${one.text} / ${it.text}", !sameQuestion(one, it)) } }
            }
        }
    }

    @Test fun programacao_tem_perguntas_de_sobra_para_os_tres_circulos() {
        load("programming").values.distinctBy { it.concept }.forEach { lesson ->
            assertTrue("${lesson.topic} ${lesson.facts().size}", lesson.facts().size >= 14)
            circles.forEach { assertTrue("${lesson.topic} $it", asked(lesson, it).size >= 4) }
            assertTrue(lesson.topic, lesson.cards.size == 4)
        }
    }

    @Test fun toda_materia_tem_pelo_menos_quatro_perguntas_por_circulo() {
        val short = PlanSubjects.all.flatMap { subject ->
            load(subject.id).values.distinctBy { it.concept }.flatMap { lesson ->
                circles.filter { asked(lesson, it).size < 4 }.map { "${subject.id}/${lesson.topic} $it ${asked(lesson, it).size}" }
            }
        }
        assertTrue(short.joinToString("\n"), short.isEmpty())
    }

    @Test fun toda_materia_tem_quatro_explicacoes_escritas_por_topico() {
        PlanSubjects.all.forEach { subject ->
            load(subject.id).values.distinctBy { it.concept }.forEach { assertTrue("${subject.id}/${it.topic} ${it.cards.size}", it.cards.size == 4) }
        }
    }

    @Test fun cada_prova_tem_questao_aplicada_em_todos_os_topicos() {
        val wrong = mapOf("ENEM" to 4, "Vestibular" to 3, "Prova da escola" to 2, "Concurso" to 3)
        // CNH e xadrez não têm prova.
        PlanSubjects.all.filter { it.exam }.forEach { subject ->
            wrong.forEach { (exam, count) ->
                val lessons = Lessons.load(subject.id, exam) { java.io.File("src/main/assets/$it").readText() }
                PlanTopics.of(subject.id, exam).flatten().forEach { topic ->
                    val applied = lessons.getValue(topic).applied
                    assertTrue("${subject.id}/$exam/$topic sem questão", applied.isNotEmpty())
                    applied.forEach { assertTrue("${subject.id}/$exam/${it.text}", it.wrong.size == count && it.right !in it.wrong && it.wrong.distinct().size == count) }
                }
            }
        }
    }

    @Test fun nenhum_enunciado_se_repete_na_materia() {
        val generic = Regex("(correta|certa)( é)?[?:]$|^Há crase em", RegexOption.IGNORE_CASE)
        PlanSubjects.all.forEach { subject ->
            val seen = mutableSetOf<String>()
            listOf("txt" to 4, "deep" to 2, "more" to 2, "bank" to 1).forEach { (kind, skip) ->
                val file = java.io.File("src/main/assets/lessons/${subject.id}.$kind")
                if (file.exists()) file.readLines().filter { " ~ " in it && !it.startsWith("#") }.forEach { line ->
                    line.split(" ~ ").drop(skip).forEach { raw ->
                        val cells = raw.removePrefix("~ ").split("|")
                        val key = cells[0].lowercase() + if (generic.containsMatchIn(cells[0])) cells[1] else ""
                        assertTrue("${subject.id}.$kind repete: ${cells[0]}", seen.add(key))
                    }
                }
            }
        }
    }

    @Test fun nenhuma_linha_de_banco_se_perde() {
        // Uma linha mal formada derruba o arquivo inteiro em silêncio.
        PlanSubjects.all.forEach { subject ->
            val rows = File(assets, "lessons/${subject.id}.bank").readLines().filter { it.isNotBlank() && !it.startsWith("#") }
            val lessons = load(subject.id)
            rows.forEach { row ->
                val cells = row.split(" ~ ")
                val lesson = lessons.getValue(cells.first())
                assertTrue("${subject.id}/${cells.first()} ${lesson.bank.size} de ${cells.size - 1}", lesson.bank.size >= cells.size - 1)
                lesson.bank.forEach { assertTrue(it.text, (listOf(it.right) + it.wrong).distinct().size == it.wrong.size + 1) }
            }
        }
    }

    @Test fun as_duas_perguntas_do_print_sao_a_mesma() {
        val a = Question("E \"A ou B\" é:", "verdadeiro", listOf("falso", "erro"), "")
        val b = Question("Se A é falso e B verdadeiro, \"A OU B\" é:", "verdadeiro", listOf("falso", "erro"), "")
        assertTrue(sameQuestion(a, b))
        assertTrue(!sameQuestion(Question("Quanto é 3 + 4?", "7", listOf("8"), ""), Question("Quanto é 9 - 2?", "7", listOf("8"), "")))
    }
}
