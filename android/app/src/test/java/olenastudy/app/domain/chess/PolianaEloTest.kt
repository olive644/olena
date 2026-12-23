package olenastudy.app.domain.chess

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class PolianaEloTest {
    private val mateInOne = "r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4"

    @Test fun elo_alto_acha_o_mate_em_um() {
        val move = Poliana.chooseForElo(Position.fromFen(mateInOne), 1400, Random(1))!!
        assertEquals("h5f7", move.toString())
    }

    @Test fun qualquer_elo_devolve_um_lance_legal_dentro_do_tempo() {
        val position = Position.start()
        val legal = position.legalMoves().map { it.toString() }.toSet()
        listOf(100, 250, 500, 800, 1000, 1200, 1500).forEach { elo ->
            val started = System.nanoTime()
            val move = Poliana.chooseForElo(position, elo, Random(elo))
            assertNotNull(move)
            assertTrue("$elo: ${move}", move.toString() in legal)
            assertTrue("$elo demorou demais", (System.nanoTime() - started) / 1_000_000 < 4_000)
        }
    }

    @Test fun a_forca_so_cresce_com_o_elo() {
        val elos = listOf(100, 200, 300, 450, 500, 650, 700, 850, 950, 1100, 1200, 1350, 1500, 1800)
        val profiles = elos.map { Poliana.profile(it) }
        assertTrue(profiles.zipWithNext().all { (a, b) -> b.depth >= a.depth && b.slip <= a.slip && b.blunder <= a.blunder })
        assertEquals(1, Poliana.profile(100).depth)
        assertEquals(4, Poliana.profile(1500).depth)
    }

    @Test fun cada_rank_joga_mais_firme_que_o_anterior() {
        val starts = ChessRanks.all.map { maxOf(it.minElo, 100) }
        val profiles = starts.map { Poliana.profile(it) }
        profiles.zipWithNext().forEach { (a, b) -> assertTrue(b.blunder < a.blunder || (b.blunder == 0.0 && b.slip < a.slip)) }
        // E dentro de um rank o Elo maior já joga um pouco melhor.
        assertTrue(Poliana.profile(640).blunder < Poliana.profile(520).blunder)
    }

    @Test fun iniciante_as_vezes_erra_de_proposito_e_o_forte_nunca() {
        val position = Position.fromFen(mateInOne)
        val beginner = (0 until 60).count { Poliana.chooseForElo(position, 150, Random(it))!!.toString() != "h5f7" }
        assertTrue("iniciante errou $beginner de 60", beginner > 5)
        val strong = (0 until 5).count { Poliana.chooseForElo(position, 1400, Random(it))!!.toString() != "h5f7" }
        assertEquals(0, strong)
    }

    @Test fun olena_joga_um_pouco_acima_de_quem_enfrenta() {
        assertTrue(ChessElo.olenaRating(200) > 200)
        assertEquals(PolianaLevel.Easy, levelOfElo(200))
        assertEquals(PolianaLevel.Hard, levelOfElo(1200))
    }
}
