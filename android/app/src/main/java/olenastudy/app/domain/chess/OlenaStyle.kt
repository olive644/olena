package olenastudy.app.domain.chess

import kotlin.math.abs
import kotlin.math.max

/**
 * O jeito de jogar da Olena, que ela mesma escolhe pelo rank de quem joga ([forElo]). A força continua a do Elo: o estilo só desempata entre lances parecidos, com
 * um bônus pequeno na conta da posição, e escolhe as aberturas.
 */
enum class OlenaStyle {
    /** Joga de tudo um pouco. */
    Balanced,

    /** Leva as peças para perto do rei da pessoa. */
    Attack,

    /** Protege o rei e espera o erro. */
    Defense,

    /** Troca peças e chega logo ao final. */
    Trades;

    /** O bônus da posição para o lado [white], em centésimos de peão. */
    fun bonus(position: Position, white: Boolean): Int {
        if (this == Balanced) return 0
        val sign = if (white) 1 else -1
        val board = position.board
        var total = 0
        when (this) {
            Attack -> {
                val king = position.kingSquare(!white)
                if (king < 0) return 0
                for (sq in 0 until 64) if (board[sq] * sign in Piece.KNIGHT..Piece.QUEEN) total += 4 * (7 - distance(sq, king))
            }
            Defense -> {
                val king = position.kingSquare(white)
                if (king < 0) return 0
                for (sq in 0 until 64) {
                    val piece = board[sq] * sign
                    if (piece <= 0 || piece == Piece.KING) continue
                    val near = distance(sq, king)
                    if (piece == Piece.PAWN && near <= 2 && (Sq.rank(sq) - Sq.rank(king)) * sign > 0) total += 14
                    else if (piece != Piece.PAWN && near <= 2) total += 7
                }
            }
            else -> for (sq in 0 until 64) if (abs(board[sq]) in Piece.KNIGHT..Piece.QUEEN) total -= 14
        }
        return total
    }

    private fun distance(a: Int, b: Int) = max(abs(Sq.file(a) - Sq.file(b)), abs(Sq.rank(a) - Sq.rank(b)))

    companion object {
        /**
         * No Peão ela se defende e deixa a pessoa atacar; no Cavalo e no Bispo troca peças; na Torre e na Dama ataca, para a pessoa
         * aprender a se defender; no Rei e no Grande mestre joga de tudo.
         */
        fun forElo(elo: Int): OlenaStyle = when (ChessRanks.of(elo).id) {
            0 -> Defense
            1, 2 -> Trades
            3, 4 -> Attack
            else -> Balanced
        }
    }
}
