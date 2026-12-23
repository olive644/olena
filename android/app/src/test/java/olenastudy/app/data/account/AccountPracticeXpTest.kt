package olenastudy.app.data.account

import olenastudy.app.data.achievements.PracticeSubject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AccountPracticeXpTest {
    private fun activity(id: String, island: String) = """{"id":"$id","islandId":"$island","answers":5,"correct":4,"completedAt":"2026-12-01T10:00:00Z"}"""

    @Test
    fun `soma as recompensas de cada materia pelo recibo da atividade, da maior para a menor`() {
        val workspace = """{"practiceActivities":[${listOf(
            activity("m1", "mathematics:fractions"), activity("m2", "math"),
            activity("e1", "english"), activity("e2", "languages"), activity("e3", "english"),
            activity("x1", "geography"),
        ).joinToString(",")}]}"""
        val rewards = mapOf("m1" to 30L, "m2" to 20L, "e1" to 40L, "e2" to 40L, "e3" to 0L, "x1" to 99L, "solto" to 500L)
        val result = AccountPracticeXp.compute(rewards, workspace)!!
        assertEquals(listOf(PracticeSubject.English, PracticeSubject.Mathematics, PracticeSubject.Chess), result.map { it.subject })
        assertEquals(PracticeXpEntry(PracticeSubject.English, 80L, 3), result[0])
        assertEquals(PracticeXpEntry(PracticeSubject.Mathematics, 50L, 2), result[1])
    }

    @Test
    fun `atividade repetida conta uma vez e sem pratica as duas materias ficam zeradas`() {
        val twice = """{"practiceActivities":[${activity("m1", "math")},${activity("m1", "math")}]}"""
        assertEquals(PracticeXpEntry(PracticeSubject.Mathematics, 10L, 1), AccountPracticeXp.compute(mapOf("m1" to 10L), twice)!!.first())
        val empty = AccountPracticeXp.compute(emptyMap(), null)!!
        assertEquals(listOf(PracticeXpEntry(PracticeSubject.Mathematics, 0, 0), PracticeXpEntry(PracticeSubject.English, 0, 0), PracticeXpEntry(PracticeSubject.Chess, 0, 0)), empty)
    }

    @Test
    fun `partidas e mates de xadrez contam na materia Xadrez`() {
        val workspace = """{"practiceActivities":[${activity("chess-game-1", "chess")},${activity("chess-mate-1", "chess")}]}"""
        val result = AccountPracticeXp.compute(mapOf("chess-game-1" to 30L, "chess-mate-1" to 10L), workspace)!!
        assertEquals(PracticeXpEntry(PracticeSubject.Chess, 40L, 2), result[0])
    }

    @Test
    fun `workspace invalido nao vira numero inventado`() {
        assertNull(AccountPracticeXp.compute(emptyMap(), "{quebrado"))
        assertNull(AccountPracticeXp.compute(emptyMap(), """{"practiceActivities":7}"""))
    }

    @Test
    fun `recibo math do arcade conta como matematica mesmo sem ser id de atividade`() {
        val workspace = """{"practiceActivities":[${activity("e1", "english")},${activity("mathematics:fracoes:7", "mathematics:fracoes")}]}"""
        val rewards = mapOf("e1" to 40L, "math:fracoes:uuid-1" to 30L, "math:fracoes:uuid-2" to 25L, "room:sala:x" to 100L)
        val result = AccountPracticeXp.compute(rewards, workspace)!!
        assertEquals(PracticeXpEntry(PracticeSubject.Mathematics, 55L, 1), result[0])
        assertEquals(PracticeXpEntry(PracticeSubject.English, 40L, 1), result[1])
    }
}
