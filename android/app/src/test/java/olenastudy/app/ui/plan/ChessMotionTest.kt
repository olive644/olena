package olenastudy.app.ui.plan

import olenastudy.app.domain.chess.Game
import olenastudy.app.domain.chess.Move
import olenastudy.app.domain.chess.Sq
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChessMotionTest {
    private fun play(vararg text: String) = Game().also { g -> text.forEach { assertTrue(it, g.play(Move(Sq.parse(it.substring(0, 2)), Sq.parse(it.substring(2, 4))))) } }
    private fun sq(name: String) = Sq.parse(name)

    @Test fun lanceSimplesDesliza() {
        val game = play("e2e4")
        val plan = planMove(game.position.board, Move(sq("e7"), sq("e5")))
        assertEquals(listOf(Slide(-1, sq("e7"), sq("e5"))), plan.slides)
        assertEquals(-1, plan.victimSquare)
    }

    @Test fun capturaQuebraAPecaDoDestino() {
        val game = play("e2e4", "d7d5")
        val plan = planMove(game.position.board, Move(sq("e4"), sq("d5")))
        assertEquals(sq("d5"), plan.victimSquare)
        assertEquals(-1, plan.victim)
    }

    @Test fun enPassantQuebraOPeaoDeOutraCasa() {
        val game = play("e2e4", "a7a6", "e4e5", "d7d5")
        val plan = planMove(game.position.board, Move(sq("e5"), sq("d6")))
        assertEquals(sq("d5"), plan.victimSquare)
        assertEquals(-1, plan.victim)
    }

    @Test fun roqueDeslizaARelogioJunto() {
        val game = play("e2e4", "e7e5", "g1f3", "b8c6", "f1c4", "g8f6")
        val plan = planMove(game.position.board, Move(sq("e1"), sq("g1")))
        assertEquals(2, plan.slides.size)
        assertEquals(Slide(4, sq("h1"), sq("f1")), plan.slides[1])
        assertEquals(-1, plan.victimSquare)
    }

    @Test fun osCacosMontamAPecaInteira() {
        for (type in 1..6) {
            val shards = makeShards(100f, type, 1f, 0f)
            assertEquals(ShardCount, shards.size)
            // Área de cada caco pela fórmula do laço; só os cantos da casa, onde não há desenho, podem ficar de fora.
            val area = shards.sumOf { s -> kotlin.math.abs(s.xs.indices.sumOf { i -> val j = (i + 1) % s.xs.size; (s.xs[i] * s.ys[j] - s.xs[j] * s.ys[i]).toDouble() }) / 2 }
            assertTrue("$type: $area", area in 9000.0..10001.0)
        }
    }

    @Test fun osCacosSobemQuicamParamNoChaoESomem() {
        for (type in 1..6) for (s in makeShards(100f, type, 0f, -1f)) {
            val poses = (0..130).map { shardPose(s, it * 10f, 100f) }
            assertTrue(poses.maxOf { it.groundY - it.y } > 15f)
            assertTrue(poses.last().groundY - poses.last().y < 10f)
            assertEquals(0f, poses.last().alpha, .001f)
        }
    }
}
