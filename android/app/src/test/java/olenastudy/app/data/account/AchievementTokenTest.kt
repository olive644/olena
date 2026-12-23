package olenastudy.app.data.account

import org.junit.Assert.assertEquals
import org.junit.Test

class AchievementTokenTest {
    /** Os valores vêm de `code()` em src/domain/achievement-wire.ts: o app e o servidor têm de chegar ao mesmo token. */
    @Test fun token_do_app_e_igual_ao_do_servidor() {
        assertEquals("6fsh02", achievementToken("english-correct-1"))
        assertEquals("1ag5226", achievementToken("chess-fork-30"))
        assertEquals("vjevju", achievementToken("rounds-1"))
    }

    @Test fun ranking_global_le_so_o_formato_do_servidor() {
        val ok = parseLeaderboard("""{"leaderboard":{"board":"chess","entries":[{"rank":1,"username":"ana","name":"Ana","photoUrl":"/profile-avatars/a.svg","xp":900},{"rank":2,"username":"bia","name":"Bia","photoUrl":"/profile-avatars/b.svg","cover":"ocean","xp":500}],"mine":{"rank":2,"xp":500}}}""")!!
        assertEquals(listOf("ana", "bia"), ok.entries.map { it.username })
        assertEquals("ocean", ok.entries[1].cover)
        assertEquals(2, ok.mineRank)
        assertEquals(null, parseLeaderboard("""{"leaderboard":{"board":"chess","entries":[{"rank":"x"}]}}"""))
        assertEquals(null, parseLeaderboard("nada"))
    }
}
