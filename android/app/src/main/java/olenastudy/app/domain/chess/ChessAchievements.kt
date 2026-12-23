package olenastudy.app.domain.chess

/**
 * Conquistas de xadrez (aba "Xadrez" da galeria). Quatro famílias de quatro etapas, todas calculadas de progresso real
 * da ilha: vitórias e partidas contra a Olena, o maior Elo já alcançado e mates aprendidos nos treinos.
 */
data class ChessStats(
    val wins: Int = 0,
    val games: Int = 0,
    val peakElo: Int = 0,
    val mates: Int = 0,
    /** Partidas de sempre em que aconteceu cada fato (ver [GameFacts]). */
    val checkmates: Int = 0,
    val castles: Int = 0,
    val promotions: Int = 0,
    val forks: Int = 0,
    val pins: Int = 0,
    val defenses: Int = 0,
    val openings: Int = 0,
    val endgames: Int = 0,
)

object ChessAchievements {
    private class Goal(val id: String, val metric: String, val target: Int)

    private val families = listOf(
        "wins" to listOf(1, 5, 10, 25),
        "elo" to listOf(300, 700, 1200, 1500),
        "games" to listOf(5, 15, 30, 60),
        "mates" to listOf(5, 15, 30, 60),
        "checkmate" to listOf(1, 3, 10, 25),
        "castle" to listOf(1, 5, 15, 30),
        "promotion" to listOf(1, 3, 10, 25),
        "fork" to listOf(1, 5, 15, 30),
        "pin" to listOf(1, 5, 15, 30),
        "defense" to listOf(1, 3, 8, 20),
        "opening" to listOf(1, 5, 15, 30),
        "endgame" to listOf(1, 3, 10, 20),
    )

    private val goals: List<Goal> = families.flatMap { (metric, targets) -> targets.map { Goal("chess-$metric-$it", metric, it) } }

    val ids: Set<String> = goals.map { it.id }.toSet()

    /** Maior meta de mates do catálogo: o total de treinos de mate precisa cobri-la. */
    val maxMates: Int = families.first { it.first == "mates" }.second.max()

    private fun amount(goal: Goal, stats: ChessStats): Int = when (goal.metric) {
        "wins" -> stats.wins
        "elo" -> stats.peakElo
        "games" -> stats.games
        "mates" -> stats.mates
        "checkmate" -> stats.checkmates
        "castle" -> stats.castles
        "promotion" -> stats.promotions
        "fork" -> stats.forks
        "pin" -> stats.pins
        "defense" -> stats.defenses
        "opening" -> stats.openings
        else -> stats.endgames
    }

    /** Ids das conquistas já merecidas com estes números. */
    fun earned(stats: ChessStats): Set<String> = goals.filter { amount(it, stats) >= it.target }.map { it.id }.toSet()
}
