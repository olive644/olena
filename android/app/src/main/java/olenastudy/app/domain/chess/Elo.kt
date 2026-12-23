package olenastudy.app.domain.chess

import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * O Elo local do xadrez: guardado só neste aparelho, sobe e desce a cada partida contra a Olena. Cada nível dela tem uma
 * força de referência. Não é um Elo oficial nem de outros jogadores.
 */
object ChessElo {
    const val START = 200
    const val FLOOR = 100

    /** A força de referência de cada nível da Olena. */
    fun opponent(level: PolianaLevel): Int = when (level) {
        PolianaLevel.Easy -> 250
        PolianaLevel.Normal -> 600
        PolianaLevel.Hard -> 1000
    }

    private fun expected(elo: Int, opponent: Int) = 1.0 / (1.0 + 10.0.pow((opponent - elo) / 400.0))

    /** O novo Elo depois de uma partida: [score] vale 1 para vitória, 0,5 para empate e 0 para derrota. */
    fun after(elo: Int, opponent: Int, score: Double, k: Int = 32): Int = maxOf(FLOOR, (elo + k * (score - expected(elo, opponent))).roundToInt())

    /** A força com que a Olena joga contra quem tem [elo]: um pouco acima, para a partida ser desafiadora sem ser injusta. */
    fun olenaRating(elo: Int): Int = elo + 40

    /** O XP da partida: [result] é 1 (vitória), 0 (empate) ou -1 (derrota). */
    fun xp(result: Int): Int = when (result) { 1 -> 30; 0 -> 15; else -> 8 }
}
