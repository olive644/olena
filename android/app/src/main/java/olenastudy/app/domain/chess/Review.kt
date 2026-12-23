package olenastudy.app.domain.chess

/**
 * O que o programa acha de um lance já jogado: se foi bom, quanto custou em relação ao melhor e qual era o melhor.
 * É a mesma conta de material e posição da adversária, só com 2 lances de busca: serve de guia para o aluno, não é um mestre.
 */
class MoveReview(val good: Boolean, val loss: Int, val best: Move, val bestText: String)

/** Um lance é bom quando perde menos que uns oito décimos de peão para o melhor da posição. */
const val GOOD_LOSS = 80

fun reviewMove(position: Position, played: Move, depth: Int = 2): MoveReview? {
    val ranked = Poliana.rank(position, depth)
    if (ranked.isEmpty()) return null
    val best = ranked.first()
    val mine = ranked.firstOrNull { it.first.from == played.from && it.first.to == played.to && it.first.promotion == played.promotion }?.second ?: best.second
    val loss = (best.second - mine).coerceAtLeast(0)
    return MoveReview(loss <= GOOD_LOSS, loss, best.first, san(position, best.first))
}

/** A posição antes de cada lance, refeita a partir do início. */
fun positionsBefore(moves: List<Move>): List<Position> {
    var position = Position.start()
    return moves.map { move -> position.also { position = position.make(move) } }
}
