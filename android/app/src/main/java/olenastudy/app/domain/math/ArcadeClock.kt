package olenastudy.app.domain.math

import kotlin.math.ceil

/** Porte de src/domain/arcade-clock.ts. */
object ArcadeClock {
    const val LIVES = 3
    const val RESERVE = 60.0
    const val COUNTDOWN = 3

    /** budget = 28 + ⌈leitura/12⌉ + 10 nos cálculos + 4 por dificuldade acima de 1; drain = 1. */
    fun questionTiming(readingLength: Int, difficulty: Int, calculus: Boolean = false): Pair<Int, Int> =
        Pair(28 + ceil(readingLength / 12.0).toInt() + (if (calculus) 10 else 0) + (difficulty - 1) * 4, 1)

    /** Reserva depois de uma resposta: teto 90, acerto devolve 2 ou 3, tempo esgotado tira 4. */
    fun reserve(bank: Double, correct: Boolean, timedOut: Boolean, fast: Boolean, final: Boolean = false): Double = when {
        bank <= 0 || final -> maxOf(RESERVE, bank)
        timedOut -> (maxOf(0.0, bank - 4)).let { if (it == 0.0) RESERVE else it }
        correct -> minOf(90.0, bank + if (fast) 3 else 2)
        else -> bank
    }

    /** XP da rodada: ⌈pontos/5⌉. */
    fun xp(points: Int): Int = ceil(points / 5.0).toInt()
}
