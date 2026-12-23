package olenastudy.app.domain.chess

/** Um rank do xadrez, com o Elo em que ele começa. [piece] é a peça do emblema (1 peão a 6 rei). */
class ChessRank(val id: Int, val name: String, val minElo: Int, val piece: Int)

/**
 * Os ranks do Elo do xadrez, do peão ao grande mestre. A Olena é o adversário "ranqueado": ela joga um pouco acima do Elo de quem
 * enfrenta e o Elo sobe e desce com os resultados, então o rank acompanha o quanto a pessoa evoluiu.
 */
object ChessRanks {
    val all: List<ChessRank> = listOf(
        ChessRank(0, "Peão", 0, Piece.PAWN),
        ChessRank(1, "Cavalo", 300, Piece.KNIGHT),
        ChessRank(2, "Bispo", 500, Piece.BISHOP),
        ChessRank(3, "Torre", 700, Piece.ROOK),
        ChessRank(4, "Dama", 950, Piece.QUEEN),
        ChessRank(5, "Rei", 1200, Piece.KING),
        ChessRank(6, "Grande mestre", 1500, Piece.KING),
    )

    fun of(elo: Int): ChessRank = all.last { elo >= it.minElo }

    fun next(elo: Int): ChessRank? = all.firstOrNull { it.minElo > elo }

    /** O quanto falta do rank de [elo] para o seguinte, de 0 a 1 (1 no último rank). */
    fun progress(elo: Int): Float {
        val current = of(elo)
        val next = next(elo) ?: return 1f
        return ((elo - current.minElo).toFloat() / (next.minElo - current.minElo)).coerceIn(0f, 1f)
    }

    /** Os Elos em que o rank vale, para mostrar na lista: "300 a 499" ou "1500 em diante". */
    fun range(rank: ChessRank): String {
        val next = all.getOrNull(rank.id + 1) ?: return "${rank.minElo} em diante"
        return "${rank.minElo} a ${next.minElo - 1}"
    }
}

/**
 * As etapas do ícone de vitórias: cada limiar troca o ícone (taça de bronze, prata, ouro e adiante). Com zero vitórias o ícone fica
 * apagado. Os limiares seguem 1, 3, 6, 10, 25, 50, 100, 200, 500 e assim por diante.
 */
object ChessWinTiers {
    val thresholds: List<Int> = listOf(1, 3, 6, 10, 25, 50, 100, 200, 500, 1000, 2000, 5000, 10000)

    /** A etapa (0 sem vitórias; 1 a 13 conforme os limiares). */
    fun tier(wins: Int): Int = thresholds.count { wins >= it }

    /** A próxima meta, ou nula depois da última. */
    fun nextGoal(wins: Int): Int? = thresholds.firstOrNull { it > wins }
}

/**
 * As etapas das Olenas, pelo XP de todas as práticas da conta (matemática, inglês, xadrez...): 28 etapas, da primeira aos dez milhões.
 * O xadrez tem os seus próprios ranks (Elo) e o seu ranking de XP só de xadrez.
 */
object OlenaXpTiers {
    val thresholds = listOf(
        100, 300, 700, 1500, 3000, 6000, 10000, 20000, 35000, 60000, 100000, 160000, 250000, 400000, 650000, 1000000,
        1300000, 1700000, 2200000, 2800000, 3500000, 4300000, 5200000, 6200000, 7200000, 8200000, 9100000, 10000000,
    )

    /** A etapa de [xp]: 0 sem nenhuma, de 1 a [thresholds].size conforme as metas já passadas. */
    fun tier(xp: Long): Int = thresholds.count { xp >= it }

    /** A próxima meta de XP, ou nulo na última etapa. */
    fun nextGoal(xp: Long): Int? = thresholds.firstOrNull { xp < it }

    /** Quanto do caminho até a próxima meta já foi feito (de 0 a 1). */
    fun progress(xp: Long): Float {
        val next = nextGoal(xp) ?: return 1f
        val before = thresholds.lastOrNull { xp >= it } ?: 0
        return ((xp - before).toFloat() / (next - before)).coerceIn(0f, 1f)
    }
}
