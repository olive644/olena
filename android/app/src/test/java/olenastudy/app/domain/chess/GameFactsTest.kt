package olenastudy.app.domain.chess

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameFactsTest {
    private fun moves(text: String) = text.split(" ").map { Move(Sq.parse(it.substring(0, 2)), Sq.parse(it.substring(2, 4))) }

    @Test fun roque_conta_so_quando_o_rei_anda_duas_casas() {
        assertTrue(ChessGameFacts.of(moves("e2e4 e7e5 g1f3 b8c6 f1c4 f8c5 e1g1"), 0).castled)
        assertFalse(ChessGameFacts.of(moves("e2e4 e7e5 e1e2"), 0).castled)
    }

    @Test fun promocao_de_peao() {
        val start = Position.fromFen("8/P7/8/8/8/8/8/k6K w - - 0 1")
        assertTrue(ChessGameFacts.of(listOf(Move(Sq.parse("a7"), Sq.parse("a8"), Piece.QUEEN)), 1, start).promoted)
        assertFalse(ChessGameFacts.of(moves("e2e4"), 0).promoted)
    }

    @Test fun garfo_do_cavalo_no_rei_e_na_torre() {
        assertTrue(ChessGameFacts.of(moves("b1c3 e7e5 c3d5 b8c6 d5c7"), 0).forked)
        assertFalse(ChessGameFacts.of(moves("e2e4 e7e5 g1f3"), 0).forked)
    }

    @Test fun cravada_do_bispo_contra_a_dama() {
        assertTrue(ChessGameFacts.of(moves("d2d4 d7d5 c2c4 e7e6 b1c3 g8f6 c1g5"), 0).pinned)
        assertFalse(ChessGameFacts.of(moves("e2e4 e7e5"), 0).pinned)
    }

    @Test fun mate_so_conta_quando_a_partida_acaba_em_mate_das_brancas() {
        val scholar = moves("e2e4 e7e5 d1h5 b8c6 f1c4 g8f6 h5f7")
        assertTrue(ChessGameFacts.of(scholar, 1).mate)
        assertFalse(ChessGameFacts.of(moves("e2e4 e7e5"), 0).mate)
    }

    @Test fun defesa_exige_vencer_depois_de_ficar_atras_e_final_vence_com_poucas_pecas() {
        val start = Position.fromFen("k7/8/8/8/8/8/r7/K7 w - - 0 1")
        val facts = ChessGameFacts.of(listOf(Move(Sq.parse("a1"), Sq.parse("a2"))), 1, start)
        assertTrue(facts.comeback)
        assertTrue(facts.endgameWin)
        assertFalse(ChessGameFacts.of(listOf(Move(Sq.parse("a1"), Sq.parse("a2"))), 0, start).comeback)
    }

    @Test fun abertura_solida_precisa_de_dez_lances_sem_perder_peca() {
        val clean = moves("e2e4 e7e5 g1f3 b8c6 f1c4 g8f6 d2d3 d7d6 b1c3 f8e7 e1g1 e8g8 c1e3 c8e6 a2a3 h7h6 h2h3 a7a6 a1b1")
        assertTrue(ChessGameFacts.of(clean, 0).cleanOpening)
        assertFalse(ChessGameFacts.of(moves("e2e4 e7e5 g1f3"), 0).cleanOpening)
    }
}
