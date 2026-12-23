package olenastudy.app.ui.plan

import org.junit.Assert.assertTrue
import org.junit.Test

class ChessIslandTest {
    @Test fun a_trilha_de_mates_tem_exercicios_suficientes_e_so_de_mate() {
        val drills = ChessIslandStore.mateDrills()
        assertTrue(drills.size >= 10)
        assertTrue(drills.all { it.mate || it.topic in setOf("Xeque e xeque-mate", "Mates básicos") })
        assertTrue(drills.map { it.topic + it.title }.distinct().size == drills.size)
    }

    @Test fun lances_guardados_voltam_a_ser_a_mesma_partida() {
        val game = olenastudy.app.domain.chess.Game()
        val moves = listOf("e2e4", "e7e5", "g1f3", "b8c6").map { text ->
            val move = olenastudy.app.domain.chess.Move(olenastudy.app.domain.chess.Sq.parse(text.substring(0, 2)), olenastudy.app.domain.chess.Sq.parse(text.substring(2, 4)))
            assertTrue(game.play(move)); move
        }
        val back = parseMoves(moves.joinToString(" ") { it.toString() })
        assertTrue(back == moves)
        assertTrue(parseMoves("e2e4 zzzz e7e5").size == 1)
    }
}
