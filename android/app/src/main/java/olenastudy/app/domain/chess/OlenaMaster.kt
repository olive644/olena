package olenastudy.app.domain.chess

import kotlin.math.abs
import kotlin.random.Random

/**
 * A busca forte da Olena, usada no nível Grande mestre e para conferir exercícios. Joga com o mesmo princípio da busca comum, mas
 * lembra das posições já vistas (tabela de transposição), olha primeiro os lances que mais prometem e corta os que não mudam nada.
 * No mesmo tempo, enxerga vários lances mais longe. Roda no aparelho, sem internet.
 */
class OlenaMaster(
    private val deadline: Long = Long.MAX_VALUE,
    private val style: OlenaStyle = OlenaStyle.Balanced,
    /** Posições que já apareceram na partida: repetir uma delas conta como empate. */
    private val visited: Set<String> = emptySet(),
) {
    class Result(val move: Move, val score: Int, val depth: Int)

    private val keys = LongArray(SIZE)
    private val scores = IntArray(SIZE)
    private val info = IntArray(SIZE) // lance (15 bits), profundidade (8 bits) e tipo (2 bits)
    private val killers = Array(64) { IntArray(2) }
    private val history = IntArray(64 * 64)
    private var nodes = 0L
    private var aborted = false
    private var rootWhite = true

    /** O melhor lance, ou nulo se não houver. [skip] tira lances da conta, para achar o segundo melhor. */
    fun search(position: Position, maxDepth: Int, skip: Set<Move> = emptySet()): Result? {
        rootWhite = position.whiteToMove
        var moves = position.legalMoves().filter { it !in skip }
        if (moves.isEmpty()) return null
        var best = Result(moves.first(), 0, 0)
        for (depth in 1..maxDepth) {
            var alpha = -INF
            var top: Move? = null
            for (move in moves) {
                val next = position.make(move)
                val score = when {
                    next.key() in visited && !next.legalMoves().isEmpty() -> 0
                    top == null -> -negamax(next, depth - 1, -INF, -alpha, 1, true)
                    else -> {
                        val probe = -negamax(next, depth - 1, -alpha - 1, -alpha, 1, true)
                        if (probe > alpha && !aborted) -negamax(next, depth - 1, -INF, -alpha, 1, true) else probe
                    }
                }
                if (aborted) break
                if (score > alpha) { alpha = score; top = move }
            }
            // Mesmo interrompida, a rodada vale se já achou um lance: o melhor da anterior é sempre o primeiro a ser olhado.
            if (top != null) {
                best = Result(top, alpha, depth)
                moves = listOf(top) + (moves - top)
            }
            if (aborted || abs(alpha) > MATE - 100) break
        }
        return best
    }

    private fun evaluate(position: Position): Int {
        val base = Poliana.evaluate(position)
        if (style == OlenaStyle.Balanced) return base
        val extra = style.bonus(position, rootWhite)
        return if (position.whiteToMove == rootWhite) base + extra else base - extra
    }

    private fun negamax(position: Position, depthIn: Int, alphaIn: Int, betaIn: Int, ply: Int, canPass: Boolean): Int {
        if (aborted) return 0
        if ((++nodes and 511L) == 0L && System.nanoTime() > deadline) { aborted = true; return 0 }
        if (position.halfmoves >= 100 || position.insufficientMaterial()) return 0
        val check = position.inCheck()
        val depth = if (check && ply < 40) depthIn + 1 else depthIn
        if (depth <= 0) return quiet(position, alphaIn, betaIn, 0)
        var alpha = maxOf(alphaIn, -MATE + ply)
        val beta = minOf(betaIn, MATE - ply - 1)
        if (alpha >= beta) return alpha
        val key = hash(position)
        val slot = (key and (SIZE - 1L)).toInt()
        var first = 0
        if (keys[slot] == key) {
            val data = info[slot]
            first = data and 0x7FFF
            if ((data shr 15 and 0xFF) >= depth) {
                val saved = scores[slot].let { if (it > MATE - 200) it - ply else if (it < -MATE + 200) it + ply else it }
                when (data shr 23) {
                    EXACT -> return saved
                    LOWER -> if (saved >= beta) return saved
                    else -> if (saved <= alpha) return saved
                }
            }
        }
        // Se nem passar a vez salva o adversário, a posição já está decidida. Não vale em final só de peões.
        if (canPass && !check && depth >= 3 && beta < MATE - 200 && hasPieces(position) && evaluate(position) >= beta) {
            val passed = Position(position.board, !position.whiteToMove, position.castling, -1, position.halfmoves + 1, position.fullmoves)
            val score = -negamax(passed, depth - 3, -beta, -beta + 1, ply + 1, false)
            if (aborted) return 0
            if (score >= beta) return beta
        }
        var best = -INF
        var bestMove = 0
        var count = 0
        for (move in ordered(position, position.pseudoMoves(), first, ply)) {
            val next = position.make(move)
            if (next.inCheck(position.whiteToMove)) continue
            count++
            val calm = !position.captures(move) && move.promotion == 0
            val less = if (calm && !check && depth >= 3 && count > 4) (if (count > 12) 2 else 1) else 0
            var score = if (count == 1) -negamax(next, depth - 1, -beta, -alpha, ply + 1, true)
            else -negamax(next, depth - 1 - less, -alpha - 1, -alpha, ply + 1, true)
            if (count > 1 && less > 0 && score > alpha) score = -negamax(next, depth - 1, -alpha - 1, -alpha, ply + 1, true)
            if (count > 1 && score > alpha && score < beta) score = -negamax(next, depth - 1, -beta, -alpha, ply + 1, true)
            if (aborted) return 0
            if (score > best) { best = score; bestMove = pack(move) }
            if (best > alpha) alpha = best
            if (alpha >= beta) {
                if (calm) {
                    val pair = killers[minOf(ply, 63)]
                    if (pair[0] != bestMove) { pair[1] = pair[0]; pair[0] = bestMove }
                    history[move.from * 64 + move.to] += depth * depth
                }
                break
            }
        }
        if (count == 0) return if (check) -MATE + ply else 0
        keys[slot] = key
        scores[slot] = if (best > MATE - 200) best + ply else if (best < -MATE + 200) best - ply else best
        info[slot] = bestMove or (minOf(depth, 255) shl 15) or ((if (best >= beta) LOWER else if (best > alphaIn) EXACT else UPPER) shl 23)
        return best
    }

    private fun quiet(position: Position, alphaIn: Int, beta: Int, depth: Int): Int {
        if ((++nodes and 511L) == 0L && System.nanoTime() > deadline) { aborted = true; return 0 }
        var alpha = alphaIn
        var best = evaluate(position)
        if (best >= beta || depth >= 8) return best
        if (best > alpha) alpha = best
        val loud = position.pseudoMoves().filter { position.captures(it) || it.promotion == Piece.QUEEN }
        for (move in ordered(position, loud, 0, 63)) {
            // Nem ganhando a peça de graça chega perto: não adianta olhar.
            if (move.promotion == 0 && best + VALUE[abs(position.board[move.to])] + 250 < alpha) continue
            val next = position.make(move)
            if (next.inCheck(position.whiteToMove)) continue
            val score = -quiet(next, -beta, -alpha, depth + 1)
            if (aborted) return 0
            if (score > best) best = score
            if (best > alpha) alpha = best
            if (alpha >= beta) break
        }
        return best
    }

    private fun hasPieces(position: Position): Boolean {
        val sign = if (position.whiteToMove) 1 else -1
        return position.board.any { it * sign in Piece.KNIGHT..Piece.QUEEN }
    }

    private fun ordered(position: Position, moves: List<Move>, first: Int, ply: Int): List<Move> {
        val pair = killers[minOf(ply, 63)]
        return moves.sortedByDescending { move ->
            val packed = pack(move)
            val victim = abs(position.board[move.to])
            when {
                packed == first -> Int.MAX_VALUE
                victim != 0 -> 1_000_000_000 + 10 * VALUE[victim] - VALUE[abs(position.board[move.from])]
                move.promotion == Piece.QUEEN -> 1_000_000_000
                packed == pair[0] -> 900_000_001
                packed == pair[1] -> 900_000_000
                else -> minOf(history[move.from * 64 + move.to], 800_000_000)
            }
        }
    }

    private fun pack(move: Move) = move.from or (move.to shl 6) or (move.promotion shl 12)

    private fun hash(position: Position): Long {
        var key = if (position.whiteToMove) 0L else TURN
        val board = position.board
        for (sq in 0 until 64) if (board[sq] != 0) key = key xor ZOBRIST[(board[sq] + 6) * 64 + sq]
        key = key xor RIGHTS[position.castling and 15]
        if (position.enPassant >= 0) key = key xor PASSING[Sq.file(position.enPassant)]
        return key
    }

    companion object {
        const val MATE = 100_000
        private const val INF = 200_000
        private const val SIZE = 1 shl 17
        private const val UPPER = 0
        private const val LOWER = 1
        private const val EXACT = 2
        private val VALUE = intArrayOf(0, 100, 320, 330, 500, 900, 0)
        private val seed = Random(20261222)
        private val ZOBRIST = LongArray(13 * 64) { seed.nextLong() }
        private val RIGHTS = LongArray(16) { seed.nextLong() }
        private val PASSING = LongArray(8) { seed.nextLong() }
        private val TURN = seed.nextLong()
    }
}
