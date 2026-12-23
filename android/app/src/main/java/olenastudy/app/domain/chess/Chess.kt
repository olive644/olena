package olenastudy.app.domain.chess

import kotlin.math.abs

/** Tipos de peça. No tabuleiro, as brancas são positivas e as pretas, negativas. */
object Piece {
    const val NONE = 0
    const val PAWN = 1
    const val KNIGHT = 2
    const val BISHOP = 3
    const val ROOK = 4
    const val QUEEN = 5
    const val KING = 6
}

/** Uma casa vai de 0 (a1) a 63 (h8): `fileira * 8 + coluna`. */
object Sq {
    fun file(square: Int) = square and 7
    fun rank(square: Int) = square shr 3
    fun of(file: Int, rank: Int) = rank * 8 + file
    fun name(square: Int) = "${'a' + file(square)}${rank(square) + 1}"
    fun parse(text: String): Int = of(text[0] - 'a', text[1] - '1')
}

data class Move(val from: Int, val to: Int, val promotion: Int = 0) {
    override fun toString() = Sq.name(from) + Sq.name(to) + when (promotion) {
        Piece.QUEEN -> "q"; Piece.ROOK -> "r"; Piece.BISHOP -> "b"; Piece.KNIGHT -> "n"; else -> ""
    }
}

/** Como a partida termina. */
sealed interface Outcome {
    data object Playing : Outcome
    data class Checkmate(val whiteWins: Boolean) : Outcome
    data object Stalemate : Outcome
    data object FiftyMoves : Outcome
    data object Insufficient : Outcome
    data object Repetition : Outcome
}

/** Uma posição: o tabuleiro, de quem é a vez, os roques que restam e a casa do en passant. */
class Position(
    val board: IntArray,
    val whiteToMove: Boolean,
    val castling: Int,
    val enPassant: Int,
    val halfmoves: Int,
    val fullmoves: Int,
) {
    fun pieceAt(square: Int) = board[square]

    fun isWhite(square: Int) = board[square] > 0

    fun kingSquare(white: Boolean): Int {
        val king = if (white) Piece.KING else -Piece.KING
        for (i in 0 until 64) if (board[i] == king) return i
        return -1
    }

    /** A casa [square] é atacada por alguma peça do lado indicado. */
    fun attacked(square: Int, byWhite: Boolean): Boolean {
        val f = Sq.file(square)
        val r = Sq.rank(square)
        val sign = if (byWhite) 1 else -1
        val pawnRank = r - sign
        if (pawnRank in 0..7) for (df in intArrayOf(-1, 1)) {
            val pf = f + df
            if (pf in 0..7 && board[Sq.of(pf, pawnRank)] == sign * Piece.PAWN) return true
        }
        for ((df, dr) in KNIGHT_STEPS) {
            val nf = f + df; val nr = r + dr
            if (nf in 0..7 && nr in 0..7 && board[Sq.of(nf, nr)] == sign * Piece.KNIGHT) return true
        }
        for ((df, dr) in KING_STEPS) {
            val nf = f + df; val nr = r + dr
            if (nf in 0..7 && nr in 0..7 && board[Sq.of(nf, nr)] == sign * Piece.KING) return true
        }
        for ((df, dr) in STRAIGHT) {
            var nf = f + df; var nr = r + dr
            while (nf in 0..7 && nr in 0..7) {
                val p = board[Sq.of(nf, nr)]
                if (p != 0) { if (p == sign * Piece.ROOK || p == sign * Piece.QUEEN) return true; break }
                nf += df; nr += dr
            }
        }
        for ((df, dr) in DIAGONAL) {
            var nf = f + df; var nr = r + dr
            while (nf in 0..7 && nr in 0..7) {
                val p = board[Sq.of(nf, nr)]
                if (p != 0) { if (p == sign * Piece.BISHOP || p == sign * Piece.QUEEN) return true; break }
                nf += df; nr += dr
            }
        }
        return false
    }

    fun inCheck(white: Boolean = whiteToMove): Boolean {
        val king = kingSquare(white)
        return king >= 0 && attacked(king, !white)
    }

    /** Todos os lances possíveis, sem os que deixam o próprio rei em xeque. */
    fun legalMoves(): List<Move> = pseudoMoves().filter { move -> !make(move).inCheck(whiteToMove) }

    fun legalMovesFrom(square: Int): List<Move> = legalMoves().filter { it.from == square }

    /** Os lances sem conferir se o próprio rei fica em xeque: a busca forte confere depois de jogar, o que é bem mais rápido. */
    internal fun pseudoMoves(): List<Move> {
        val moves = ArrayList<Move>(48)
        val sign = if (whiteToMove) 1 else -1
        for (from in 0 until 64) {
            val piece = board[from]
            if (piece == 0 || (piece > 0) != whiteToMove) continue
            val f = Sq.file(from)
            val r = Sq.rank(from)
            when (abs(piece)) {
                Piece.PAWN -> {
                    val forward = r + sign
                    val last = if (whiteToMove) 7 else 0
                    val start = if (whiteToMove) 1 else 6
                    fun add(to: Int) {
                        if (Sq.rank(to) == last) for (promo in PROMOTIONS) moves += Move(from, to, promo) else moves += Move(from, to)
                    }
                    if (forward in 0..7 && board[Sq.of(f, forward)] == 0) {
                        add(Sq.of(f, forward))
                        if (r == start && board[Sq.of(f, r + 2 * sign)] == 0) moves += Move(from, Sq.of(f, r + 2 * sign))
                    }
                    for (df in intArrayOf(-1, 1)) {
                        val nf = f + df
                        if (nf !in 0..7 || forward !in 0..7) continue
                        val to = Sq.of(nf, forward)
                        val target = board[to]
                        if ((target != 0 && (target > 0) != whiteToMove) || to == enPassant) add(to)
                    }
                }
                Piece.KNIGHT -> steps(from, KNIGHT_STEPS, moves)
                Piece.KING -> {
                    steps(from, KING_STEPS, moves)
                    castlingMoves(from, moves)
                }
                Piece.BISHOP -> slide(from, DIAGONAL, moves)
                Piece.ROOK -> slide(from, STRAIGHT, moves)
                Piece.QUEEN -> { slide(from, DIAGONAL, moves); slide(from, STRAIGHT, moves) }
            }
        }
        return moves
    }

    private fun steps(from: Int, offsets: List<Pair<Int, Int>>, moves: MutableList<Move>) {
        val f = Sq.file(from); val r = Sq.rank(from)
        for ((df, dr) in offsets) {
            val nf = f + df; val nr = r + dr
            if (nf !in 0..7 || nr !in 0..7) continue
            val to = Sq.of(nf, nr)
            val target = board[to]
            if (target == 0 || (target > 0) != whiteToMove) moves += Move(from, to)
        }
    }

    private fun slide(from: Int, directions: List<Pair<Int, Int>>, moves: MutableList<Move>) {
        val f = Sq.file(from); val r = Sq.rank(from)
        for ((df, dr) in directions) {
            var nf = f + df; var nr = r + dr
            while (nf in 0..7 && nr in 0..7) {
                val to = Sq.of(nf, nr)
                val target = board[to]
                if (target == 0) moves += Move(from, to)
                else { if ((target > 0) != whiteToMove) moves += Move(from, to); break }
                nf += df; nr += dr
            }
        }
    }

    private fun castlingMoves(from: Int, moves: MutableList<Move>) {
        val white = whiteToMove
        val home = if (white) 4 else 60
        if (from != home || inCheck(white)) return
        val shortFlag = if (white) WHITE_SHORT else BLACK_SHORT
        val longFlag = if (white) WHITE_LONG else BLACK_LONG
        val enemy = !white
        if (castling and shortFlag != 0 && board[home + 1] == 0 && board[home + 2] == 0 &&
            !attacked(home + 1, enemy) && !attacked(home + 2, enemy)
        ) moves += Move(home, home + 2)
        if (castling and longFlag != 0 && board[home - 1] == 0 && board[home - 2] == 0 && board[home - 3] == 0 &&
            !attacked(home - 1, enemy) && !attacked(home - 2, enemy)
        ) moves += Move(home, home - 2)
    }

    /** A posição depois do lance, sem conferir se ele é legal. */
    fun make(move: Move): Position {
        val next = board.copyOf()
        val piece = next[move.from]
        val white = piece > 0
        val captured = next[move.to]
        var ep = -1
        var rights = castling
        next[move.to] = if (move.promotion != 0) (if (white) move.promotion else -move.promotion) else piece
        next[move.from] = 0
        if (abs(piece) == Piece.PAWN) {
            if (move.to == enPassant && captured == 0 && Sq.file(move.from) != Sq.file(move.to)) {
                next[Sq.of(Sq.file(move.to), Sq.rank(move.from))] = 0
            }
            if (abs(Sq.rank(move.to) - Sq.rank(move.from)) == 2) ep = (move.from + move.to) / 2
        }
        if (abs(piece) == Piece.KING) {
            rights = rights and (if (white) (WHITE_SHORT or WHITE_LONG).inv() else (BLACK_SHORT or BLACK_LONG).inv())
            if (abs(move.to - move.from) == 2) {
                if (move.to > move.from) { next[move.to - 1] = next[move.to + 1]; next[move.to + 1] = 0 }
                else { next[move.to + 1] = next[move.to - 2]; next[move.to - 2] = 0 }
            }
        }
        for (square in intArrayOf(move.from, move.to)) {
            rights = rights and when (square) {
                0 -> WHITE_LONG.inv(); 7 -> WHITE_SHORT.inv(); 56 -> BLACK_LONG.inv(); 63 -> BLACK_SHORT.inv(); else -> -1
            }
        }
        val reset = abs(piece) == Piece.PAWN || captured != 0
        return Position(next, !whiteToMove, rights, ep, if (reset) 0 else halfmoves + 1, if (whiteToMove) fullmoves else fullmoves + 1)
    }

    /** Se o lance captura algo (inclusive en passant). */
    fun captures(move: Move): Boolean =
        board[move.to] != 0 || (abs(board[move.from]) == Piece.PAWN && move.to == enPassant && Sq.file(move.from) != Sq.file(move.to))

    /** Só reis, ou rei com uma peça menor, ou bispos da mesma cor: ninguém consegue dar mate. */
    fun insufficientMaterial(): Boolean {
        val others = board.filter { it != 0 && abs(it) != Piece.KING }
        if (others.isEmpty()) return true
        if (others.size == 1 && abs(others[0]) in intArrayOf(Piece.KNIGHT, Piece.BISHOP)) return true
        if (others.all { abs(it) == Piece.BISHOP }) {
            val shades = board.indices.filter { abs(board[it]) == Piece.BISHOP }.map { (Sq.file(it) + Sq.rank(it)) % 2 }.toSet()
            return shades.size == 1
        }
        return false
    }

    /** O estado sem olhar a repetição: mate, afogamento, cinquenta lances e material insuficiente. */
    fun outcome(): Outcome {
        if (legalMoves().isEmpty()) return if (inCheck()) Outcome.Checkmate(!whiteToMove) else Outcome.Stalemate
        if (insufficientMaterial()) return Outcome.Insufficient
        if (halfmoves >= 100) return Outcome.FiftyMoves
        return Outcome.Playing
    }

    /** Identifica a posição para contar repetições: tabuleiro, vez, roques e en passant. */
    fun key(): String = fen().substringBeforeLast(' ').substringBeforeLast(' ')

    fun fen(): String {
        val rows = (7 downTo 0).joinToString("/") { rank ->
            val row = StringBuilder()
            var empty = 0
            for (file in 0..7) {
                val p = board[Sq.of(file, rank)]
                if (p == 0) empty++
                else {
                    if (empty > 0) { row.append(empty); empty = 0 }
                    val letter = "pnbrqk"[abs(p) - 1]
                    row.append(if (p > 0) letter.uppercaseChar() else letter)
                }
            }
            if (empty > 0) row.append(empty)
            row.toString()
        }
        val rights = buildString {
            if (castling and WHITE_SHORT != 0) append('K')
            if (castling and WHITE_LONG != 0) append('Q')
            if (castling and BLACK_SHORT != 0) append('k')
            if (castling and BLACK_LONG != 0) append('q')
        }.ifEmpty { "-" }
        val ep = if (enPassant >= 0 && epCapturable()) Sq.name(enPassant) else "-"
        return "$rows ${if (whiteToMove) "w" else "b"} $rights $ep $halfmoves $fullmoves"
    }

    /** O en passant só conta para a repetição se algum peão pode mesmo capturar. */
    private fun epCapturable(): Boolean = legalMoves().any { it.to == enPassant && abs(board[it.from]) == Piece.PAWN }

    companion object {
        const val WHITE_SHORT = 1
        const val WHITE_LONG = 2
        const val BLACK_SHORT = 4
        const val BLACK_LONG = 8
        val PROMOTIONS = intArrayOf(Piece.QUEEN, Piece.ROOK, Piece.BISHOP, Piece.KNIGHT)
        private val KNIGHT_STEPS = listOf(1 to 2, 2 to 1, 2 to -1, 1 to -2, -1 to -2, -2 to -1, -2 to 1, -1 to 2)
        private val KING_STEPS = listOf(1 to 0, 1 to 1, 0 to 1, -1 to 1, -1 to 0, -1 to -1, 0 to -1, 1 to -1)
        private val STRAIGHT = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
        private val DIAGONAL = listOf(1 to 1, 1 to -1, -1 to 1, -1 to -1)

        const val START_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

        fun start(): Position = fromFen(START_FEN)

        fun fromFen(fen: String): Position {
            val parts = fen.trim().split(' ')
            val board = IntArray(64)
            parts[0].split('/').forEachIndexed { index, row ->
                val rank = 7 - index
                var file = 0
                for (ch in row) {
                    if (ch.isDigit()) file += ch - '0'
                    else {
                        val type = "pnbrqk".indexOf(ch.lowercaseChar()) + 1
                        board[Sq.of(file, rank)] = if (ch.isUpperCase()) type else -type
                        file++
                    }
                }
            }
            var rights = 0
            val flags = parts.getOrElse(2) { "-" }
            if ('K' in flags) rights = rights or WHITE_SHORT
            if ('Q' in flags) rights = rights or WHITE_LONG
            if ('k' in flags) rights = rights or BLACK_SHORT
            if ('q' in flags) rights = rights or BLACK_LONG
            val ep = parts.getOrElse(3) { "-" }.let { if (it == "-") -1 else Sq.parse(it) }
            return Position(board, parts.getOrElse(1) { "w" } == "w", rights, ep, parts.getOrNull(4)?.toIntOrNull() ?: 0, parts.getOrNull(5)?.toIntOrNull() ?: 1)
        }
    }
}

/** Quantas posições a árvore de lances alcança em [depth] lances: o teste clássico do gerador de lances. */
fun perft(position: Position, depth: Int): Long {
    if (depth == 0) return 1
    val moves = position.legalMoves()
    if (depth == 1) return moves.size.toLong()
    return moves.sumOf { perft(position.make(it), depth - 1) }
}

/**
 * Uma partida: a posição de agora, os lances feitos e as posições já vistas, para contar a repetição tripla.
 */
class Game(start: Position = Position.start()) {
    var position: Position = start
        private set
    val moves = ArrayList<Move>()
    val notation = ArrayList<String>()
    private val seen = HashMap<String, Int>().apply { put(start.key(), 1) }
    private val trail = ArrayList<Position>().apply { add(start) }

    fun legalMoves() = position.legalMoves()

    /** As posições que já apareceram, para a Olena não repetir quando está ganhando. */
    fun visited(): Set<String> = seen.filterValues { it > 0 }.keys.toSet()

    /** Joga o lance se for legal. Devolve se jogou. */
    fun play(move: Move): Boolean {
        val legal = legalMoves().firstOrNull { it.from == move.from && it.to == move.to && it.promotion == move.promotion } ?: return false
        notation += san(position, legal)
        moves += legal
        position = position.make(legal)
        trail += position
        seen.merge(position.key(), 1, Int::plus)
        return true
    }

    /** Desfaz o último lance. */
    fun undo(): Boolean {
        if (moves.isEmpty()) return false
        seen.merge(position.key(), -1, Int::plus)
        moves.removeAt(moves.lastIndex)
        notation.removeAt(notation.lastIndex)
        trail.removeAt(trail.lastIndex)
        position = trail.last()
        return true
    }

    fun outcome(): Outcome {
        val base = position.outcome()
        if (base != Outcome.Playing) return base
        return if ((seen[position.key()] ?: 0) >= 3) Outcome.Repetition else Outcome.Playing
    }
}

/** A notação do lance, com as letras do português: R rei, D dama, T torre, B bispo, C cavalo. */
fun san(position: Position, move: Move): String {
    val piece = abs(position.board[move.from])
    val next = position.make(move)
    val suffix = when {
        next.legalMoves().isEmpty() && next.inCheck() -> "#"
        next.inCheck() -> "+"
        else -> ""
    }
    if (piece == Piece.KING && abs(move.to - move.from) == 2) return (if (move.to > move.from) "O-O" else "O-O-O") + suffix
    val capture = position.captures(move)
    val target = Sq.name(move.to)
    if (piece == Piece.PAWN) {
        val head = if (capture) "${'a' + Sq.file(move.from)}x" else ""
        val promo = if (move.promotion != 0) "=" + letter(move.promotion) else ""
        return "$head$target$promo$suffix"
    }
    val rivals = position.legalMoves().filter { it.to == move.to && it.from != move.from && abs(position.board[it.from]) == piece }
    val hint = when {
        rivals.isEmpty() -> ""
        rivals.none { Sq.file(it.from) == Sq.file(move.from) } -> "${'a' + Sq.file(move.from)}"
        rivals.none { Sq.rank(it.from) == Sq.rank(move.from) } -> "${Sq.rank(move.from) + 1}"
        else -> Sq.name(move.from)
    }
    return letter(piece) + hint + (if (capture) "x" else "") + target + suffix
}

private fun letter(piece: Int) = when (piece) {
    Piece.KING -> "R"; Piece.QUEEN -> "D"; Piece.ROOK -> "T"; Piece.BISHOP -> "B"; Piece.KNIGHT -> "C"; else -> ""
}
