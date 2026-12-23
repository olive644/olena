package olenastudy.app.domain.plan

import java.io.File
import java.time.LocalDate
import kotlinx.serialization.json.Json
import olenastudy.app.sound.PlanSounds
import olenastudy.app.ui.plan.PlanDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyPlanTest {
    private val today = LocalDate.of(2026, 12, 15)

    @Test fun sem_prova_as_sessoes_sao_dias_seguidos() {
        assertEquals(listOf(today, today.plusDays(1), today.plusDays(2)), PlanRules.dates(today, null, 3))
    }

    @Test fun com_prova_nenhuma_sessao_passa_da_vespera() {
        for (days in 0..30) for (count in 1..14) {
            val exam = today.plusDays(days.toLong())
            val dates = PlanRules.dates(today, exam, count)
            assertEquals(count, dates.size)
            assertEquals(today, dates.first())
            assertTrue(dates.all { !it.isAfter(maxOf(today, exam.minusDays(1))) })
            assertEquals(dates.sorted(), dates)
        }
    }

    @Test fun as_sessoes_crescem_com_o_prazo() {
        fun suggested(days: Long, topics: Int = 0) = PlanRules.suggestedCount(today, today.plusDays(days), topics)
        assertEquals(listOf(2, 3, 4, 5, 6, 8, 10), listOf(1L, 3, 7, 14, 30, 60, 90).map { suggested(it) })
        assertEquals(9, suggested(30, topics = 9))
        assertEquals(3, suggested(1, topics = 9))
        assertEquals(6, PlanRules.maxSessions(today, today.plusDays(3)))
        assertEquals(12, PlanRules.maxSessions(today, today.plusDays(30)))
        assertEquals(12, PlanRules.maxSessions(today, null))
        fun sessions(days: Long) = PlanRules.build("p", "mathematics", null, today.plusDays(days), listOf("A"), emptyList(), 99, today).sessions.size
        assertEquals(3, sessions(1))
        assertEquals(12, sessions(31))
    }

    @Test fun todos_os_topicos_entram_mesmo_com_poucas_sessoes() {
        val topics = listOf("A", "B", "C", "D", "E")
        assertEquals("A, B, C, D, E".split(", "), PlanRules.titles(topics, 2).flatMap { it.split(", ") })
        assertEquals(listOf("A", "B", "A: nível 2"), PlanRules.titles(listOf("A", "B"), 3))
    }

    @Test fun etapas_concluidas_avancam_o_plano_e_sobrevivem_a_gravacao() {
        var plan = PlanRules.build("p", "mathematics", "ENEM", null, listOf("Funções"), emptyList(), 2, today)
        assertEquals(PlanStep.Practice, plan.sessions[0].next)
        PlanStep.entries.forEach { plan = plan.complete(0, it).complete(0, it) }
        assertEquals(4, plan.sessions[0].progress)
        assertEquals(1, plan.currentIndex)
        val text = Json.encodeToString(StudyPlan.serializer(), plan)
        assertEquals(plan, Json.decodeFromString(StudyPlan.serializer(), text))
    }

    @Test fun sessao_concluida_antes_da_quinta_etapa_continua_concluida() {
        val old = PlanSession("e", "2026-12-19", "A", listOf("Review", "Practice", "Focus", "Finish"))
        assertTrue(old.finished)
        assertEquals(null, old.next)
        assertEquals(PlanStep.entries.size, old.progress)
    }

    @Test fun as_respostas_do_assistente_voltam_iguais() {
        val draft = PlanDraft("english", null, "2026-12-20", listOf("A", "B"), listOf(PlanMaterial("content://a", "a.pdf")), 4)
        assertEquals(draft, PlanDraft.restore(draft.saved()))
    }

    @Test fun cada_materia_tem_topicos_proprios_por_prova_em_tres_niveis() {
        PlanSubjects.all.filter { it.exam }.forEach { subject ->
            val lists = listOf("ENEM", "Vestibular", "Prova da escola", "Concurso").map { exam ->
                val levels = PlanTopics.of(subject.id, exam)
                val all = levels.flatten()
                assertEquals(3, levels.size)
                assertTrue("${subject.id} $exam", levels.all { it.size >= 3 })
                assertEquals("${subject.id} $exam", all.size, all.distinct().size)
                assertTrue("${subject.id} $exam", all.all { it.isNotBlank() && it.length <= PlanRules.MAX_TOPIC_LENGTH })
                all
            }
            assertEquals(subject.id, 4, lists.distinct().size)
        }
        assertEquals(PlanTopics.of("mathematics", "Prova da escola"), PlanTopics.of("mathematics", null))
    }

    @Test fun os_topicos_escolhidos_vao_do_iniciante_ao_avancado() {
        assertEquals(
            listOf("Porcentagem", "Áreas e volumes", "Trigonometria", "Meu assunto"),
            PlanTopics.ordered("mathematics", "ENEM", listOf("Meu assunto", "Trigonometria", "Áreas e volumes", "Porcentagem")),
        )
    }

    @Test fun todo_topico_de_toda_prova_tem_aula_com_perguntas() {
        val missing = PlanSubjects.all.flatMap { subject ->
            val file = java.io.File("src/main/assets/lessons/${subject.id}.txt")
            val lessons = if (file.exists()) Lessons.parse(file.readText()) else emptyMap()
            val topics = listOf("ENEM", "Vestibular", "Prova da escola", "Concurso").flatMap { PlanTopics.of(subject.id, it).flatten() }.distinct()
            lessons.values.forEach { lesson ->
                assertTrue(lesson.topic, lesson.topic in topics)
                assertTrue(lesson.topic, lesson.questions.size >= 2)
                lesson.questions.forEach { assertEquals(it.text, 3, it.options(1).distinct().size) }
            }
            topics.filterNot { it in lessons }.map { "${subject.id}: $it" }
        }
        assertEquals(emptyList<String>(), missing)
    }

    @Test fun toda_aula_vira_frase_para_completar_e_volta_inteira() {
        PlanSubjects.all.forEach { subject ->
            val lessons = Lessons.parse(java.io.File("src/main/assets/lessons/${subject.id}.txt").readText()).values.toList()
            lessons.forEach { lesson ->
                val blank = checkNotNull(blankOf(lesson, lessons)) { lesson.topic }
                assertEquals(blank.parts.size, blank.answers.size + 1)
                assertEquals(lesson.concept, blank.parts.indices.joinToString("") { blank.parts[it] + blank.answers.getOrElse(it) { "" } })
                assertTrue(lesson.topic, blank.chips.size > blank.answers.size)
                assertTrue(lesson.topic, blank.answers.all { it.lowercase() in blank.chips })
            }
        }
    }

    @Test fun o_plano_lembra_o_que_errou_ate_acertar() {
        val plan = PlanRules.build("x", "mathematics", "ENEM", null, listOf("Porcentagem"), emptyList(), 1, java.time.LocalDate.of(2026, 12, 19))
        val missed = plan.answered("a", false).answered("b", false).answered("a", false)
        assertEquals(listOf("b", "a"), missed.misses)
        assertEquals(listOf("a"), missed.answered("b", true).misses)
    }

    private fun bank(subject: String) = Lessons.load(subject) { File("src/main/assets", it).readText() }.values.toList()

    @Test fun toda_etapa_de_toda_materia_tem_perguntas_validas() {
        PlanSubjects.all.forEach { subject ->
            val lessons = bank(subject.id)
            lessons.distinctBy { it.concept }.forEach { lesson ->
                PlanStep.entries.filter { it != PlanStep.Write }.forEach { step ->
                    val pages = olenastudy.app.ui.plan.practicePages(listOf(lesson), step, pool = lessons)
                    val asks = pages.filterIsInstance<olenastudy.app.ui.plan.PracticePage.Ask>()
                    assertTrue("${lesson.topic} $step", asks.size >= if (step == PlanStep.Exam) 6 else (lesson.facts().size / 3).coerceIn(1, 2))
                    assertEquals("${lesson.topic} $step", asks.size, asks.map { it.question.text + it.question.right }.distinct().size)
                    asks.forEach { ask ->
                        val options = ask.question.options(1)
                        assertEquals("${ask.question.text} $options", options.size, options.distinct().size)
                        assertTrue(ask.question.text, whyOf(ask.question, ask.lesson).length > 10)
                    }
                }
            }
        }
    }

    @Test fun a_prova_traz_o_que_foi_errado_e_nao_explica() {
        val lessons = bank("mathematics")
        val lesson = lessons.first { it.topic == "Porcentagem" }
        val missed = lessons.first { it.topic == "Probabilidade" }.questions.first().text
        val pages = olenastudy.app.ui.plan.practicePages(listOf(lesson), PlanStep.Exam, listOf(missed), lessons)
        assertTrue(pages.none { it is olenastudy.app.ui.plan.PracticePage.Concept })
        val asks = pages.filterIsInstance<olenastudy.app.ui.plan.PracticePage.Ask>()
        assertTrue(asks.any { it.question.text == missed && it.old })
        val practiced = listOf(PlanStep.Practice, PlanStep.Reinforce).flatMap { olenastudy.app.ui.plan.practicePages(listOf(lesson), it, pool = lessons) }
            .filterIsInstance<olenastudy.app.ui.plan.PracticePage.Ask>().map { it.question.text }.toSet()
        assertTrue(asks.count { it.question.text !in practiced } >= 3)
    }

    @Test fun matematica_tem_cinco_perguntas_justificadas_por_topico() {
        bank("mathematics").forEach { lesson ->
            assertEquals(lesson.topic, 5, lesson.questions.size)
            assertTrue(lesson.topic, lesson.questions.all { it.why.isNotEmpty() })
        }
    }

    @Test fun o_xp_acompanha_os_acertos_e_o_texto_digitado_recebe_nota() {
        assertEquals(40, planXp(PlanStep.Exam, 100))
        assertEquals(8, planXp(PlanStep.Exam, 0))
        assertTrue(planXp(PlanStep.Practice, 90) > planXp(PlanStep.Practice, 40))
        val concept = "Porcentagem é uma razão com denominador 100."
        assertEquals(100, gradeWriting("Porcentagem é uma razão que tem o denominador cem, como em uma parte de cem.", concept).score)
        assertEquals(0, gradeWriting("Não faço ideia do que seja isso, vou pular agora mesmo.", concept).score)
    }

    @Test fun estrada_concluida_no_formato_antigo_continua_concluida() {
        val session = PlanSession("e", "2026-12-19", "Porcentagem", done = listOf("Practice", "Explain", "Finish"))
        assertTrue(session.finished)
        assertTrue(session.isDone(PlanStep.Write))
    }

    @Test fun o_modal_busca_sem_acento() {
        val health = PlanTopics.more("health", "Concurso").flatten()
        assertEquals(listOf("Imunização"), PlanSubjects.search(health, "  imunizacao "))
        assertEquals(health, PlanSubjects.search(health, ""))
    }

    @Test fun os_sons_tem_volume_e_nao_estalam() {
        listOf(PlanSounds.tap(), PlanSounds.select(), PlanSounds.back(), PlanSounds.next(), PlanSounds.sheet(),
            PlanSounds.level(0), PlanSounds.level(4), PlanSounds.leap(), PlanSounds.facet(0), PlanSounds.facet(8), PlanSounds.charge(), PlanSounds.launch(), PlanSounds.reveal(), PlanSounds.celebrate()).forEach { samples ->
            val peak = samples.maxOf { kotlin.math.abs(it.toInt()) }
            assertTrue("pico $peak", peak in 4_000..28_000)
            assertTrue(kotlin.math.abs(samples.first().toInt()) < 900)
            assertTrue(kotlin.math.abs(samples.last().toInt()) < 900)
        }
    }
}
