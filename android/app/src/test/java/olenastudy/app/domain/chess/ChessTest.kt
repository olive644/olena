package olenastudy.app.domain.chess

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChessTest {
    private fun move(text: String) = Move(Sq.parse(text.substring(0, 2)), Sq.parse(text.substring(2, 4)),
        when (text.getOrNull(4)) { 'q' -> Piece.QUEEN; 'r' -> Piece.ROOK; 'b' -> Piece.BISHOP; 'n' -> Piece.KNIGHT; else -> 0 })

    @Test fun contagem_de_lances_da_posicao_inicial() {
        val start = Position.start()
        assertEquals(20L, perft(start, 1))
        assertEquals(400L, perft(start, 2))
        assertEquals(8902L, perft(start, 3))
    }

    @Test fun contagem_de_lances_com_roque_en_passant_e_promocao() {
        val kiwipete = Position.fromFen("r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1")
        assertEquals(48L, perft(kiwipete, 1))
        assertEquals(2039L, perft(kiwipete, 2))
        val endgame = Position.fromFen("8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1")
        assertEquals(14L, perft(endgame, 1))
        assertEquals(191L, perft(endgame, 2))
        assertEquals(2812L, perft(endgame, 3))
        val promo = Position.fromFen("n1n5/PPPk4/8/8/8/8/4Kppp/5N1N b - - 0 1")
        assertEquals(24L, perft(promo, 1))
        assertEquals(496L, perft(promo, 2))
    }

    @Test fun mate_do_pastor_e_afogamento() {
        val game = Game()
        listOf("e2e4", "e7e5", "d1h5", "b8c6", "f1c4", "g8f6", "h5f7").forEach { assertTrue(it, game.play(move(it))) }
        assertEquals(Outcome.Checkmate(true), game.outcome())
        assertEquals("Dxf7#", game.notation.last())
        val stale = Position.fromFen("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1")
        assertEquals(Outcome.Stalemate, stale.outcome())
    }

    @Test fun lance_ilegal_nao_e_aceito_e_roque_funciona() {
        val game = Game(Position.fromFen("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1"))
        assertFalse(game.play(move("a1b2")))
        assertTrue(game.play(move("e1g1")))
        assertEquals("O-O", game.notation.last())
        assertEquals(Piece.ROOK, game.position.pieceAt(Sq.parse("f1")))
        assertTrue(game.play(move("e8c8")))
        assertEquals(-Piece.ROOK, game.position.pieceAt(Sq.parse("d8")))
    }

    @Test fun en_passant_e_promocao() {
        val ep = Game(Position.fromFen("4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 1"))
        assertTrue(ep.play(move("e5d6")))
        assertEquals(0, ep.position.pieceAt(Sq.parse("d5")))
        val promo = Game(Position.fromFen("8/P6k/8/8/8/8/8/K7 w - - 0 1"))
        assertTrue(promo.play(move("a7a8q")))
        assertEquals(Piece.QUEEN, promo.position.pieceAt(Sq.parse("a8")))
        assertTrue(promo.notation.last().startsWith("a8=D"))
    }

    @Test fun repeticao_tripla_e_material_insuficiente() {
        val game = Game(Position.fromFen("4k3/8/8/8/8/8/8/R3K3 w - - 0 1"))
        repeat(2) { listOf("a1a2", "e8d8", "a2a1", "d8e8").forEach { text -> assertTrue(game.play(move(text))) } }
        assertEquals(Outcome.Repetition, game.outcome())
        assertEquals(Outcome.Insufficient, Position.fromFen("4k3/8/8/8/8/8/8/4KB2 w - - 0 1").outcome())
        assertEquals(Outcome.Playing, Position.fromFen("4k3/8/8/8/8/8/8/4KR2 w - - 0 1").outcome())
    }

    @Test fun desfazer_volta_a_posicao() {
        val game = Game()
        val before = game.position.fen()
        game.play(move("e2e4")); game.play(move("e7e5"))
        assertTrue(game.undo()); assertTrue(game.undo())
        assertEquals(before, game.position.fen())
        assertFalse(game.undo())
    }

    @Test fun a_poliana_acha_o_mate_em_um_e_nao_deixa_a_dama() {
        val mate = Position.fromFen("6k1/5ppp/8/8/8/8/8/R3K3 w - - 0 1")
        assertEquals("a1a8", Poliana.choose(mate, PolianaLevel.Hard)?.toString())
        val hanging = Position.fromFen("4k3/8/8/3q4/8/8/8/3RK3 w - - 0 1")
        // Neste nível ela desliza de propósito de vez em quando: com sorteios fixos, captura na grande maioria das vezes.
        val captures = (0 until 40).count { Poliana.choose(hanging, PolianaLevel.Normal, Random(it))?.toString() == "d1d5" }
        assertTrue("capturou $captures de 40", captures >= 28)
    }

    @Test fun a_poliana_termina_partidas_so_com_lances_legais() {
        PolianaLevel.entries.forEach { level ->
            val game = Game()
            val random = Random(7)
            var turns = 0
            while (game.outcome() == Outcome.Playing && turns < 80) {
                val choice = Poliana.choose(game.position, level.takeIf { it != PolianaLevel.Hard } ?: PolianaLevel.Normal, random)
                assertNotNull(choice)
                assertTrue(game.play(choice!!))
                turns++
            }
            assertTrue(turns > 4)
        }
    }
}
