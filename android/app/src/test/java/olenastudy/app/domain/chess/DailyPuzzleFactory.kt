package olenastudy.app.domain.chess

import java.io.File
import kotlin.math.abs
import kotlin.random.Random
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Fábrica dos desafios do dia: joga partidas da Olena contra ela mesma, em forças variadas, e guarda as posições com um único lance
 * certo. Só roda com CHESS_PUZZLES apontando para o arquivo de saída. Os textos conferidos ficam em assets/chess/daily.txt.
 */
class DailyPuzzleFactory {
    @Test fun gerar() {
        val out = System.getenv("CHESS_PUZZLES")
        assumeTrue(out != null)
        val part = System.getenv("CHESS_PART")?.toInt() ?: 0
        val until = System.nanoTime() + (System.getenv("CHESS_SECONDS") ?: "60").toLong() * 1_000_000_000L
        val workers = 4
        val found = java.util.concurrent.ConcurrentHashMap<String, String>()
        val threads = (0 until workers).map { n ->
            Thread {
                val random = Random(1000L * part + n)
                while (System.nanoTime() < until) {
                    val game = Game()
                    repeat(6) { game.play(game.legalMoves().random(random)) }
                    while (game.outcome() == Outcome.Playing && game.moves.size < 110 && System.nanoTime() < until) {
                        if (game.moves.size > 12) puzzle(game.position, game.moves.last())?.let { found.putIfAbsent(it.substringAfter(';').substringBefore(' '), it) }
                        game.play(Poliana.chooseForElo(game.position, listOf(300, 480, 600, 800)[random.nextInt(4)], random) ?: break)
                    }
                }
            }.also { it.start() }
        }
        threads.forEach { it.join() }
        File(out).writeText(found.values.sorted().joinToString("\n"))
        println("DESAFIOS " + found.values.groupingBy { it.substringBefore(';') }.eachCount())
    }

    private fun puzzle(at: Position, last: Move): String? {
        val position = if (at.whiteToMove) at else mirror(at)
        val lastTo = if (at.whiteToMove) last.to else last.to xor 56
        val moves = position.legalMoves()
        if (moves.size < 8 || position.inCheck()) return null
        fun row(kind: String, move: Move, line: String) = "$kind;${position.fen()};${move.toString().take(4)};$line"
        val mates = moves.filter { position.make(it).outcome() is Outcome.Checkmate }
        if (mates.size == 1) return row("m1", mates.single(), "")
        if (mates.isNotEmpty()) return null
        val still = Poliana.evaluate(position)
        if (still > 250 && Random.nextInt(4) != 0) return null
        val first = OlenaMaster().search(position, 4) ?: return null
        if (first.score > OlenaMaster.MATE - 10) {
            val forced = moves.filter { forcesMate(position.make(it)) }
            if (forced.size != 1) return null
            val move = forced.single()
            val after = position.make(move)
            val reply = after.legalMoves().first()
            val end = after.make(reply)
            return row("m2", move, san(after, reply) + " " + san(end, end.legalMoves().first { end.make(it).outcome() is Outcome.Checkmate }))
        }
        if (first.score - still < 250 || first.score < 150 || still > 150 || first.move.to == lastTo || first.move.promotion != 0) return null
        val sure = OlenaMaster().search(position, 6)!!
        if (sure.move != first.move || sure.score - still < 250) return null
        val second = OlenaMaster().search(position, 5, setOf(sure.move)) ?: return null
        if (sure.score - second.score < 200) return null
        val after = position.make(sure.move)
        val reply = OlenaMaster().search(after, 4) ?: return null
        val then = after.make(reply.move)
        val next = OlenaMaster().search(then, 4) ?: return null
        return row("win", sure.move, san(after, reply.move) + " " + san(then, next.move))
    }

    private fun forcesMate(after: Position): Boolean {
        val replies = after.legalMoves()
        return replies.isNotEmpty() && replies.all { r -> after.make(r).let { p -> p.legalMoves().any { p.make(it).outcome() is Outcome.Checkmate } } }
    }

    /** As pretas viram brancas: o exercício é sempre das amarelas. */
    private fun mirror(p: Position) = Position(
        IntArray(64) { -p.board[it xor 56] }, true, (p.castling shr 2) or ((p.castling and 3) shl 2), if (p.enPassant >= 0) p.enPassant xor 56 else -1, 0, 1,
    )
}
