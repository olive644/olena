package olenastudy.app.data.account

import olenastudy.app.data.auth.AccountResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OlenaLeagueTest {
    private fun ok(text: String) = (parseLeague(text) as AccountResult.Ok).value

    @Test fun le_a_sala_os_limites_e_o_resultado_da_semana() {
        val league = ok("""{"league":{"tier":2,"endsAt":1798426800000,"promoteTo":3,"demoteFrom":8,"entries":[{"rank":1,"username":"ana","name":"Ana","photoUrl":"x","xp":80}],"mine":{"rank":1,"xp":80},"last":{"week":5,"tier":1,"rank":2,"move":"up"}}}""")!!
        assertEquals(listOf(2, 3, 8, 1), listOf(league.tier, league.promoteTo, league.demoteFrom, league.mineRank))
        assertEquals(LeagueResult(5, 1, 2, LeagueMove.Up), league.last)
    }

    @Test fun sem_liga_nao_e_erro_mas_servidor_antigo_e() {
        assertEquals(null, ok("""{"league":null}"""))
        for (bad in listOf("""{"self":{"username":"ana"}}""", "nada", """{"league":{"tier":99}}""", """{"league":{"tier":2,"endsAt":1,"promoteTo":3,"demoteFrom":8,"entries":[{"rank":"1"}]}}"""))
            assertTrue(bad, parseLeague(bad) is AccountResult.Err)
    }

    @Test fun a_semana_vira_junto_com_a_do_servidor() {
        val monday = java.time.Instant.parse("2026-12-21T03:00:00Z").toEpochMilli()
        assertEquals(leagueWeek(monday - 1) + 1, leagueWeek(monday))
        assertEquals(leagueWeek(monday), leagueWeek(monday + 7L * 86_400_000L - 1))
    }
}
