package olenastudy.app.domain.plan

import olenastudy.app.ui.plan.PracticePage
import olenastudy.app.ui.plan.practicePages
import olenastudy.app.ui.plan.seenKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DeepLessonsTest {
    private val folder = File("src/main/assets/lessons")
    private fun subjects() = folder.listFiles { file -> file.extension == "txt" }!!.map { it.nameWithoutExtension }
    private fun load(subject: String) =
        Lessons.deepen(Lessons.parse(File(folder, "$subject.txt").readText()), File(folder, "$subject.deep").readText())

    @Test fun todo_assunto_tem_explicacao_extra_e_duas_perguntas_mais_dificeis() {
        val wrong = subjects().flatMap { subject ->
            load(subject).filter { (_, lesson) ->
                lesson.deeper.length < 40 || lesson.harder.size != 2 ||
                    lesson.harder.any { (listOf(it.right) + it.wrong).distinct().size != 3 || it.why.length < 10 }
            }.keys.map { "$subject: $it" }
        }
        assertEquals(emptyList<String>(), wrong)
    }

    @Test fun cada_linha_do_reforco_pertence_a_um_assunto() {
        val loose = subjects().flatMap { subject ->
            val names = Lessons.parse(File(folder, "$subject.txt").readText()).keys
            File(folder, "$subject.deep").readLines().filter { it.isNotBlank() }.map { it.substringBefore("~").trim() }
                .filter { it !in names }.map { "$subject: $it" }
        }
        assertEquals(emptyList<String>(), loose)
    }

    @Test fun o_que_ja_acertou_nao_volta_nas_etapas_seguintes() {
        val all = load("biology").values.distinctBy { it.concept }
        val lesson = all.first()
        fun asked(step: PlanStep, seen: Set<String>) = practicePages(listOf(lesson), step, pool = all, seen = seen)
            .filterIsInstance<PracticePage.Ask>().map { seenKey(it.question) }
        val first = asked(PlanStep.Practice, emptySet()).toSet()
        val second = asked(PlanStep.Reinforce, first)
        val third = asked(PlanStep.Master, first + second)
        assertTrue(second.none { it in first })
        assertTrue(third.none { it in first || it in second })
        assertTrue(seenKey(lesson.harder[0]) in third)
        assertTrue(seenKey(lesson.harder[1]) in third)
    }

    @Test fun o_segundo_reforco_entra_inteiro_e_sem_alternativa_repetida() {
        folder.listFiles { file -> file.extension == "more" }!!.forEach { file ->
            val subject = file.nameWithoutExtension
            val lessons = Lessons.load(subject) { File("src/main/assets", it).readText() }
            val wrong = lessons.filter { (_, lesson) ->
                lesson.harder.size != 4 || lesson.harder.any { (listOf(it.right) + it.wrong).distinct().size != 3 || it.why.isBlank() } ||
                    lesson.harder.map { it.text + it.right }.distinct().size != 4
            }.keys
            assertEquals(subject, emptySet<String>(), wrong)
        }
    }
}
