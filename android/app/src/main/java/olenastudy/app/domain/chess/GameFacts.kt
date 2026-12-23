package olenastudy.app.domain.chess

import kotlin.math.abs

/**
 * O que aconteceu numa partida, do ponto de vista de quem joga de brancas (a pessoa, contra a Olena). Cada fato conta uma vez por
 * partida e alimenta as conquistas de xadrez: roque, promoção, garfo, cravada, defesa, abertura, finais e xeque-mate.
 */
data class GameFacts(
    /** Deu xeque-mate (a partida terminou em mate a favor das brancas). */
    val mate: Boolean = false,
    /** Fez roque (curto ou longo). */
    val castled: Boolean = false,
    /** Promoveu um peão. */
    val promoted: Boolean = false,
    /** Fez um garfo: uma peça sua passou a atacar duas ou mais peças de maior valor ao mesmo tempo. */
    val forked: Boolean = false,
    /** Cravou uma peça: um bispo, torre ou dama sua ataca uma peça que tem atrás, na mesma linha, outra de maior valor. */
    val pinned: Boolean = false,
    /** Venceu depois de ficar pelo menos 3 pontos de material atrás. */
    val comeback: Boolean = false,
    /** Jogou os 10 primeiros lances sem perder nenhuma peça. */
    val cleanOpening: Boolean = false,
    /** Venceu uma partida que acabou com 8 peças ou menos no tabuleiro. */
    val endgameWin: Boolean = false,
)

object ChessGameFacts {
    /** Diferença de material exigida para a defesa (em pontos de peão: cavalo e bispo 3, torre 5, dama 9). */
    const val COMEBACK_DEFICIT = 3

    /** Lances sem perder peça para a abertura sólida (10 lances das brancas). */
    const val OPENING_MOVES = 10

    /** Peças no tabuleiro, incluindo reis e peões, no fim da partida vencida para valer como final. */
    const val ENDGAME_PIECES = 8

    private fun value(piece: Int): Int = when (abs(piece)) {
        Piece.PAWN -> 1
        Piece.KNIGHT, Piece.BISHOP -> 3
        Piece.ROOK -> 5
        Piece.QUEEN -> 9
        Piece.KING -> 100
        else -> 0
    }

    private fun material(board: IntArray, white: Boolean): Int =
        board.sumOf { if (it != 0 && (it > 0) == white && abs(it) != Piece.KING) value(it) else 0 }

    private val KNIGHT = listOf(1 to 2, 2 to 1, 2 to -1, 1 to -2, -1 to -2, -2 to -1, -2 to 1, -1 to 2)
    private val KING = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1, 1 to 1, 1 to -1, -1 to 1, -1 to -1)
    private val STRAIGHT = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
    private val DIAGONAL = listOf(1 to 1, 1 to -1, -1 to 1, -1 to -1)

    private fun inside(file: Int, rank: Int) = file in 0..7 && rank in 0..7

    /** As casas que a peça em [square] ataca (onde já há peça, qualquer cor, incluída; os raios param nela). */
    private fun attacks(board: IntArray, square: Int): List<Int> {
        val piece = board[square]
        val file = Sq.file(square)
        val rank = Sq.rank(square)
        val out = ArrayList<Int>()
        fun step(offsets: List<Pair<Int, Int>>) {
            for ((df, dr) in offsets) if (inside(file + df, rank + dr)) out += Sq.of(file + df, rank + dr)
        }
        fun slide(directions: List<Pair<Int, Int>>) {
            for ((df, dr) in directions) {
                var f = file + df
                var r = rank + dr
                while (inside(f, r)) {
                    out += Sq.of(f, r)
                    if (board[Sq.of(f, r)] != 0) break
                    f += df
                    r += dr
                }
            }
        }
        when (abs(piece)) {
            Piece.PAWN -> { val dr = if (piece > 0) 1 else -1; step(listOf(-1 to dr, 1 to dr)) }
            Piece.KNIGHT -> step(KNIGHT)
            Piece.KING -> step(KING)
            Piece.BISHOP -> slide(DIAGONAL)
            Piece.ROOK -> slide(STRAIGHT)
            Piece.QUEEN -> slide(STRAIGHT + DIAGONAL)
        }
        return out
    }

    /** A peça em [square] (das brancas) ataca duas ou mais peças pretas de valor maior que o dela? */
    private fun forks(board: IntArray, square: Int): Boolean {
        val own = value(board[square])
        return attacks(board, square).count { board[it] < 0 && value(board[it]) > own } >= 2
    }

    /** Alguma peça de longo alcance das brancas crava uma peça preta contra outra de maior valor (ou contra o rei)? */
    private fun pins(board: IntArray): Boolean {
        for (square in 0 until 64) {
            val piece = board[square]
            if (piece <= 0) continue
            val directions = when (piece) {
                Piece.BISHOP -> DIAGONAL
                Piece.ROOK -> STRAIGHT
                Piece.QUEEN -> STRAIGHT + DIAGONAL
                else -> continue
            }
            for ((df, dr) in directions) {
                var f = Sq.file(square) + df
                var r = Sq.rank(square) + dr
                var front = 0
                while (inside(f, r)) {
                    val at = board[Sq.of(f, r)]
                    if (at != 0) {
                        if (front == 0) {
                            if (at > 0) break
                            front = at
                        } else {
                            if (at < 0 && value(at) > value(front)) return true
                            break
                        }
                    }
                    f += df
                    r += dr
                }
            }
        }
        return false
    }

    /**
     * Os fatos da partida jogada a partir de [start] (a posição inicial por padrão), com as brancas jogando os lances de índice par.
     * [result] é 1 para vitória das brancas, 0 para empate e -1 para derrota.
     */
    fun of(moves: List<Move>, result: Int, start: Position = Position.start()): GameFacts {
        var position = start
        var castled = false
        var promoted = false
        var forked = false
        var pinned = false
        var deficit = material(position.board, false) - material(position.board, true)
        var clean = true
        var openingChecked = false
        for ((index, move) in moves.withIndex()) {
            val whiteMove = position.whiteToMove
            val piece = position.board[move.from]
            if (whiteMove && abs(piece) == Piece.KING && abs(Sq.file(move.to) - Sq.file(move.from)) == 2) castled = true
            if (whiteMove && move.promotion != 0) promoted = true
            position = position.make(move)
            if (whiteMove) {
                if (!forked && position.board[move.to] > 0 && forks(position.board, move.to)) forked = true
                if (!pinned && pins(position.board)) pinned = true
            }
            deficit = maxOf(deficit, material(position.board, false) - material(position.board, true))
            // Abertura: depois do 10º lance das brancas e da resposta das pretas, as brancas ainda têm todas as peças de antes.
            if (!openingChecked && index + 1 >= OPENING_MOVES * 2 - 1) {
                openingChecked = true
                clean = position.board.count { it > 0 } == start.board.count { it > 0 }
            }
        }
        val won = result > 0
        val outcome = position.outcome()
        return GameFacts(
            mate = outcome is Outcome.Checkmate && outcome.whiteWins,
            castled = castled,
            promoted = promoted,
            forked = forked,
            pinned = pinned,
            comeback = won && deficit >= COMEBACK_DEFICIT,
            cleanOpening = openingChecked && clean,
            endgameWin = won && position.board.count { it != 0 } <= ENDGAME_PIECES,
        )
    }
}
