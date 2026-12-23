package olenastudy.app.domain.chess

import kotlin.math.abs
import kotlin.random.Random

/** Quão forte a Poliana joga nos pontos do plano. Cada nível corresponde a um Elo de referência. */
enum class PolianaLevel(val label: String, val depth: Int, val slip: Int, val elo: Int) {
    Easy("Calma", 1, 90, 250),
    Normal("Normal", 2, 25, 650),
    Hard("Esperta", 3, 0, 1100),
}

/** O nível mais próximo de um Elo, só para escolher o tom das falas da Olena. */
fun levelOfElo(elo: Int): PolianaLevel = when {
    elo < 450 -> PolianaLevel.Easy
    elo < 900 -> PolianaLevel.Normal
    else -> PolianaLevel.Hard
}

/** Como a Olena joga com um certo Elo: a profundidade da busca, o tempo, o erro de escolha e a chance de um deslize. */
class PolianaProfile(val depth: Int, val slip: Int, val blunder: Double, val millis: Long, val range: Int = 0)

/**
 * A Poliana, a adversária de xadrez (a Olena na tela). Pensa com busca de lances (alfa-beta, aprofundamento iterativo com
 * limite de tempo e busca de capturas no fim) e uma conta de material e posição com tabelas de casas, do tipo da "função de
 * avaliação simplificada" de domínio público. Não é inteligência artificial treinada nem usa a internet: é um programa que roda
 * no aparelho. A força é ajustada por um Elo: bem baixa para quem está começando, que às vezes escolhe um lance pior de
 * propósito, e cada vez mais firme conforme o Elo sobe.
 */
object Poliana {
    private const val MATE = 100_000

    /** Do rank Torre para cima ela conhece aberturas de verdade. */
    const val BOOK_ELO = 700

    /** No Grande mestre ela usa a busca forte ([OlenaMaster]). */
    const val MASTER_ELO = 1500
    private const val MASTER_DEPTH = 24
    private val VALUE = intArrayOf(0, 100, 320, 330, 500, 900, 0)

    /** Os pontos de referência de cada rank: a força muda a cada rank e, dentro dele, vai mudando aos poucos conforme o Elo sobe. */
    private class Anchor(val elo: Int, val slip: Int, val blunder: Double, val millis: Long, val range: Int)

    private val anchors = listOf(
        Anchor(100, 200, .45, 200, 2500),  // peão: erra quase metade das vezes e deixa mate escapar
        Anchor(300, 120, .28, 250, 2000),  // cavalo
        Anchor(500, 70, .16, 500, 1400),   // bispo
        Anchor(700, 35, .09, 700, 900),    // torre
        Anchor(950, 18, .05, 900, 600),    // dama
        Anchor(1200, 6, .01, 1100, 300),   // rei
        Anchor(1500, 0, .0, 1600, 0),      // grande mestre
        Anchor(1800, 0, .0, 2600, 0),
    )

    /** A profundidade da busca por rank: 1 até o Cavalo, 2 do Bispo à Torre, 3 da Dama ao Rei e 4 no Grande mestre. */
    private fun depthOf(elo: Int) = when {
        elo < 500 -> 1
        elo < 950 -> 2
        elo < 1500 -> 3
        else -> 4
    }

    /** O perfil da Olena para [elo], interpolado entre os pontos de referência (dentro de um rank, o Elo maior já joga um pouco melhor). */
    fun profile(elo: Int): PolianaProfile {
        if (elo <= anchors.first().elo) return anchors.first().let { PolianaProfile(depthOf(elo), it.slip, it.blunder, it.millis, it.range) }
        if (elo >= anchors.last().elo) return anchors.last().let { PolianaProfile(depthOf(elo), it.slip, it.blunder, it.millis, it.range) }
        val high = anchors.indexOfFirst { it.elo > elo }
        val lo = anchors[high - 1]
        val hi = anchors[high]
        val t = (elo - lo.elo).toDouble() / (hi.elo - lo.elo)
        fun mix(x: Double, y: Double) = x + (y - x) * t
        return PolianaProfile(
            depthOf(elo), mix(lo.slip.toDouble(), hi.slip.toDouble()).toInt(), mix(lo.blunder, hi.blunder),
            mix(lo.millis.toDouble(), hi.millis.toDouble()).toLong(), mix(lo.range.toDouble(), hi.range.toDouble()).toInt(),
        )
    }

    /** O lance escolhido para a vez da posição, no nível dado, ou nulo se não houver lance. */
    fun choose(position: Position, level: PolianaLevel, random: Random = Random.Default): Move? = chooseForElo(position, level.elo, random)

    /** O lance da Olena para a força de [elo]: busca até o tempo acabar e depois escolhe entre os lances quase tão bons quanto o melhor. */
    fun chooseForElo(
        position: Position, elo: Int, random: Random = Random.Default, style: OlenaStyle = OlenaStyle.Balanced,
        history: List<Move> = emptyList(), visited: Set<String> = emptySet(),
    ): Move? {
        val moves = ordered(position, position.legalMoves())
        if (moves.isEmpty()) return null
        if (moves.size == 1) return moves.first()
        if (elo >= BOOK_ELO && history.isNotEmpty()) Openings.reply(position, history, style, random)?.let { return it }
        val profile = profile(elo)
        if (elo >= MASTER_ELO) return OlenaMaster(System.nanoTime() + profile.millis * 1_000_000L, style, visited).search(position, MASTER_DEPTH)?.move
        val deadline = System.nanoTime() + profile.millis * 1_000_000L
        var scored: List<Pair<Move, Int>> = moves.map { it to 0 }
        for (depth in 1..profile.depth) {
            val searcher = Searcher(deadline, style, position.whiteToMove)
            val now = ArrayList<Pair<Move, Int>>(moves.size)
            for (move in moves) {
                val score = -searcher.negamax(position.make(move), depth - 1, -MATE * 2, MATE * 2, 1)
                if (searcher.aborted) break
                now += move to score
            }
            if (searcher.aborted) break
            scored = now.sortedByDescending { it.second }
        }
        // Um mate vale o mesmo que uma vantagem enorme, mas não infinita: assim quem está começando também pode deixar um mate escapar.
        fun capped(score: Int) = score.coerceIn(-1500, 1500)
        val best = capped(scored.first().second)
        if (profile.blunder > 0 && random.nextDouble() < profile.blunder) {
            val loose = scored.filter { capped(it.second) >= best - profile.range }
            return loose[random.nextInt(loose.size)].first
        }
        if (profile.slip == 0) return scored.first().first
        val close = scored.filter { capped(it.second) >= best - profile.slip }
        return close[random.nextInt(close.size)].first
    }

    /** Todos os lances legais com a nota de cada um (do ponto de vista de quem joga), do melhor para o pior. Usado para avaliar lances. */
    fun rank(position: Position, depth: Int): List<Pair<Move, Int>> {
        val searcher = Searcher(Long.MAX_VALUE)
        return ordered(position, position.legalMoves()).map { it to -searcher.negamax(position.make(it), depth - 1, -MATE * 2, MATE * 2, 1) }.sortedByDescending { it.second }
    }

    private class Searcher(private val deadline: Long, private val style: OlenaStyle = OlenaStyle.Balanced, private val side: Boolean = true) {
        var aborted = false
        private var nodes = 0L

        fun negamax(position: Position, depth: Int, alphaIn: Int, beta: Int, ply: Int): Int {
            if (aborted) return 0
            if ((++nodes and 1023L) == 0L && System.nanoTime() > deadline) { aborted = true; return 0 }
            var alpha = alphaIn
            val moves = position.legalMoves()
            if (moves.isEmpty()) return if (position.inCheck()) -MATE + ply else 0
            if (position.insufficientMaterial()) return 0
            if (depth <= 0) return quiet(position, alpha, beta, 0)
            var best = -MATE * 2
            for (move in ordered(position, moves)) {
                val score = -negamax(position.make(move), depth - 1, -beta, -alpha, ply + 1)
                if (aborted) return 0
                if (score > best) best = score
                if (best > alpha) alpha = best
                if (alpha >= beta) break
            }
            return best
        }

        /** Depois do último lance, só olha as capturas, para não parar no meio de uma troca. */
        private fun quiet(position: Position, alphaIn: Int, beta: Int, depth: Int): Int {
            var alpha = alphaIn
            val lean = style.bonus(position, side)
            val stand = evaluate(position) + if (position.whiteToMove == side) lean else -lean
            if (stand >= beta) return stand
            if (stand > alpha) alpha = stand
            if (depth >= 3) return stand
            val captures = position.legalMoves().filter { position.captures(it) || it.promotion != 0 }
            var best = stand
            for (move in ordered(position, captures)) {
                val score = -quiet(position.make(move), -beta, -alpha, depth + 1)
                if (score > best) best = score
                if (best > alpha) alpha = best
                if (alpha >= beta) break
            }
            return best
        }
    }

    private fun ordered(position: Position, moves: List<Move>): List<Move> = moves.sortedByDescending { move ->
        val victim = abs(position.board[move.to])
        val mover = abs(position.board[move.from])
        (if (victim != 0) 10 * VALUE[victim] - VALUE[mover] else 0) + (if (move.promotion != 0) 800 else 0)
    }

    /** O saldo da vez: material mais a posição das peças (tabelas de casas), do ponto de vista de quem joga. */
    fun evaluate(position: Position): Int {
        var material = 0
        for (square in 0 until 64) {
            val piece = position.board[square]
            if (piece != 0 && abs(piece) != Piece.PAWN && abs(piece) != Piece.KING) material += VALUE[abs(piece)]
        }
        val endgame = material < 2600
        var score = 0
        for (square in 0 until 64) {
            val piece = position.board[square]
            if (piece == 0) continue
            val type = abs(piece)
            val white = piece > 0
            val file = Sq.file(square)
            val rank = Sq.rank(square)
            // As tabelas estão escritas da fileira 8 para a 1, do ponto de vista das brancas.
            val index = if (white) (7 - rank) * 8 + file else rank * 8 + file
            val table = when (type) {
                Piece.PAWN -> PAWN
                Piece.KNIGHT -> KNIGHT
                Piece.BISHOP -> BISHOP
                Piece.ROOK -> ROOK
                Piece.QUEEN -> QUEEN
                else -> if (endgame) KING_END else KING_MIDDLE
            }
            val value = VALUE[type] + table[index]
            score += if (white) value else -value
        }
        return if (position.whiteToMove) score else -score
    }

    private val PAWN = intArrayOf(
        0, 0, 0, 0, 0, 0, 0, 0, 50, 50, 50, 50, 50, 50, 50, 50, 10, 10, 20, 30, 30, 20, 10, 10, 5, 5, 10, 25, 25, 10, 5, 5,
        0, 0, 0, 20, 20, 0, 0, 0, 5, -5, -10, 0, 0, -10, -5, 5, 5, 10, 10, -20, -20, 10, 10, 5, 0, 0, 0, 0, 0, 0, 0, 0,
    )
    private val KNIGHT = intArrayOf(
        -50, -40, -30, -30, -30, -30, -40, -50, -40, -20, 0, 0, 0, 0, -20, -40, -30, 0, 10, 15, 15, 10, 0, -30, -30, 5, 15, 20, 20, 15, 5, -30,
        -30, 0, 15, 20, 20, 15, 0, -30, -30, 5, 10, 15, 15, 10, 5, -30, -40, -20, 0, 5, 5, 0, -20, -40, -50, -40, -30, -30, -30, -30, -40, -50,
    )
    private val BISHOP = intArrayOf(
        -20, -10, -10, -10, -10, -10, -10, -20, -10, 0, 0, 0, 0, 0, 0, -10, -10, 0, 5, 10, 10, 5, 0, -10, -10, 5, 5, 10, 10, 5, 5, -10,
        -10, 0, 10, 10, 10, 10, 0, -10, -10, 10, 10, 10, 10, 10, 10, -10, -10, 5, 0, 0, 0, 0, 5, -10, -20, -10, -10, -10, -10, -10, -10, -20,
    )
    private val ROOK = intArrayOf(
        0, 0, 0, 0, 0, 0, 0, 0, 5, 10, 10, 10, 10, 10, 10, 5, -5, 0, 0, 0, 0, 0, 0, -5, -5, 0, 0, 0, 0, 0, 0, -5,
        -5, 0, 0, 0, 0, 0, 0, -5, -5, 0, 0, 0, 0, 0, 0, -5, -5, 0, 0, 0, 0, 0, 0, -5, 0, 0, 0, 5, 5, 0, 0, 0,
    )
    private val QUEEN = intArrayOf(
        -20, -10, -10, -5, -5, -10, -10, -20, -10, 0, 0, 0, 0, 0, 0, -10, -10, 0, 5, 5, 5, 5, 0, -10, -5, 0, 5, 5, 5, 5, 0, -5,
        0, 0, 5, 5, 5, 5, 0, -5, -10, 5, 5, 5, 5, 5, 0, -10, -10, 0, 5, 0, 0, 0, 0, -10, -20, -10, -10, -5, -5, -10, -10, -20,
    )
    private val KING_MIDDLE = intArrayOf(
        -30, -40, -40, -50, -50, -40, -40, -30, -30, -40, -40, -50, -50, -40, -40, -30, -30, -40, -40, -50, -50, -40, -40, -30, -30, -40, -40, -50, -50, -40, -40, -30,
        -20, -30, -30, -40, -40, -30, -30, -20, -10, -20, -20, -20, -20, -20, -20, -10, 20, 20, 0, 0, 0, 0, 20, 20, 20, 30, 10, 0, 0, 10, 30, 20,
    )
    private val KING_END = intArrayOf(
        -50, -40, -30, -20, -20, -30, -40, -50, -30, -20, -10, 0, 0, -10, -20, -30, -30, -10, 20, 30, 30, 20, -10, -30, -30, -10, 30, 40, 40, 30, -10, -30,
        -30, -10, 30, 40, 40, 30, -10, -30, -30, -10, 20, 30, 30, 20, -10, -30, -30, -30, 0, 0, 0, 0, -30, -30, -50, -30, -30, -30, -30, -30, -30, -50,
    )
}
