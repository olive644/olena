package olenastudy.app.domain.chess

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RanksTest {
    @Test fun o_rank_acompanha_o_elo_e_o_comeco_e_peao() {
        assertEquals("Peão", ChessRanks.of(ChessElo.START).name)
        assertEquals("Cavalo", ChessRanks.of(300).name)
        assertEquals("Peão", ChessRanks.of(299).name)
        assertEquals("Grande mestre", ChessRanks.of(2500).name)
    }

    @Test fun os_ranks_sao_crescentes_sem_buracos() {
        assertTrue(ChessRanks.all.zipWithNext().all { (a, b) -> b.minElo > a.minElo && b.id == a.id + 1 })
        assertEquals(0, ChessRanks.all.first().minElo)
    }

    @Test fun progresso_e_faixas() {
        assertEquals(0f, ChessRanks.progress(300), 0.001f)
        assertEquals(.5f, ChessRanks.progress(400), 0.001f)
        assertEquals(1f, ChessRanks.progress(1800), 0f)
        assertNull(ChessRanks.next(1600))
        assertEquals("300 a 499", ChessRanks.range(ChessRanks.all[1]))
        assertEquals("1500 em diante", ChessRanks.range(ChessRanks.all.last()))
    }

    @Test fun etapas_de_vitorias_trocam_nos_limiares() {
        assertEquals(0, ChessWinTiers.tier(0))
        assertEquals(1, ChessWinTiers.tier(1))
        assertEquals(1, ChessWinTiers.tier(2))
        assertEquals(2, ChessWinTiers.tier(3))
        assertEquals(4, ChessWinTiers.tier(10))
        assertEquals(7, ChessWinTiers.tier(100))
        assertEquals(9, ChessWinTiers.tier(500))
        assertEquals(6, ChessWinTiers.nextGoal(5))
        assertNull(ChessWinTiers.nextGoal(10000))
    }

    @Test fun etapas_das_olenas_pelo_xp_de_todas_as_praticas() {
        assertEquals(0, OlenaXpTiers.tier(0))
        assertEquals(1, OlenaXpTiers.tier(100))
        assertEquals(16, OlenaXpTiers.tier(1_000_000))
        assertEquals(28, OlenaXpTiers.tier(10_000_000))
        assertEquals(28, OlenaXpTiers.thresholds.size)
        assertEquals(300, OlenaXpTiers.nextGoal(150))
        assertNull(OlenaXpTiers.nextGoal(10_000_000))
        assertEquals(.5f, OlenaXpTiers.progress(200), .001f)
        assertEquals(OlenaXpTiers.thresholds.sorted(), OlenaXpTiers.thresholds)
    }
}
