package olenastudy.app.domain.chess

/** Os exercícios feitos dos erros da própria pessoa. */
object ChessMistakes {
    /** Só vira exercício o lance que custou mais que um peão e meio. */
    private const val MIN_LOSS = 150
    private const val NEAR_BEST = 60
    private const val PER_GAME = 3
    const val TOPIC = "Seus erros"

    /** Os piores lances das amarelas na partida, já conferidos um lance mais fundo que a revisão. [stop] interrompe a conta. */
    fun of(moves: List<Move>, date: Long, stop: () -> Boolean = { false }): List<ChessMistake> {
        val before = positionsBefore(moves)
        val suspects = moves.indices.filter { it % 2 == 0 }.mapNotNull { i ->
            if (stop()) return emptyList()
            reviewMove(before[i], moves[i])?.takeIf { it.loss >= MIN_LOSS }?.let { i to it.loss }
        }.sortedByDescending { it.second }
        val found = ArrayList<ChessMistake>()
        for ((i, _) in suspects) {
            if (found.size == PER_GAME) break
            if (stop()) return emptyList()
            val ranked = Poliana.rank(before[i], 3)
            val best = ranked.first()
            val mine = ranked.first { it.first == moves[i] }.second
            if (best.second - mine < MIN_LOSS) continue
            // Vários lances quase tão bons: nenhum deles pode ser chamado de errado, e com muitos não há o que ensinar.
            val good = ranked.filter { best.second - it.second <= NEAR_BEST }.map { it.first }
            if (good.size > 4) continue
            found += ChessMistake("$date-$i", date, before[i].fen(), san(before[i], moves[i]), san(before[i], best.first), good.map { it.toString().take(4) }.distinct())
        }
        return found
    }

    fun drill(m: ChessMistake) = ChessDrill(
        TOPIC, "De uma partida sua", "Aqui você jogou ${m.played}. Ache um lance melhor.", m.fen, m.solutions,
        "${m.best} era o melhor lance. Você tinha jogado ${m.played}.",
    )
}

/** O desafio do dia: um problema por data, o mesmo para todo mundo, de uma lista conferida pelo motor do app. */
class DailyPuzzle(val kind: String, val fen: String, val move: String, val line: String) {
    fun drill(): ChessDrill {
        val start = Position.fromFen(fen)
        val played = start.legalMoves().filter { it.toString().take(4) == move }.maxBy { it.promotion }
        val text = san(start, played)
        val after = if (line.isEmpty()) "" else " Uma continuação: $text $line."
        return when (kind) {
            "m1" -> ChessDrill(TOPIC, "Mate em 1", "Dê xeque-mate num lance só.", fen, listOf(move), "$text é xeque-mate: o rei não tem para onde ir.", true)
            "m2" -> ChessDrill(TOPIC, "Mate em 2", "Ache o lance que força o xeque-mate em dois.", fen, listOf(move), "$text força o mate.$after")
            else -> ChessDrill(TOPIC, "Ganhe material", "Ache o lance que ganha material.", fen, listOf(move), "$text ganha material.$after")
        }
    }

    companion object {
        const val TOPIC = "Desafio do dia"
        const val ASSET = "chess/daily.txt"
        const val XP = 15

        fun parse(text: String): List<DailyPuzzle> = text.lineSequence().filter { it.isNotBlank() }.map { row -> row.trim().split(";").let { DailyPuzzle(it[0], it[1], it[2], it[3]) } }.toList()

        fun indexFor(epochDay: Long, size: Int): Int = Math.floorMod(epochDay, size.toLong()).toInt()
    }
}
