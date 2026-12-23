package olenastudy.app.domain.plan

import olenastudy.app.ui.plan.PracticePage
import olenastudy.app.ui.plan.practicePages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AiLimitTest {
    @Test fun a_ia_volta_depois_de_24_horas() {
        assertEquals(0L, AiLimit.wait(null, 1_000L))
        assertEquals(AiLimit.DAY, AiLimit.wait(1_000L, 1_000L))
        assertEquals(1L, AiLimit.wait(1_000L, 1_000L + AiLimit.DAY - 1))
        assertEquals(0L, AiLimit.wait(1_000L, 1_000L + AiLimit.DAY))
        assertTrue("24 h" in AiLimit.message(AiLimit.DAY))
    }

    @Test fun sem_ia_a_escrita_vira_verdadeiro_ou_falso() {
        val lessons = Lessons.load("english") { File("src/main/assets", it).readText() }.values.take(2)
        val asks = practicePages(lessons, PlanStep.Write).filterIsInstance<PracticePage.Ask>()
        assertEquals(8, asks.size)
        assertTrue(asks.all { (it.question.wrong + it.question.right).toSet() == setOf("Verdadeiro", "Falso") && it.question.why.isNotEmpty() })
        assertEquals(4, asks.count { it.question.right == "Verdadeiro" })
    }
}
