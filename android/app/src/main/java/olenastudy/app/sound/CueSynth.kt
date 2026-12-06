package olenastudy.app.sound

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Efeitos do Arcano e das Conquistas, os mesmos de `createMathSound` do site (src/data/math-sound.ts): uma sequência
 * de notas em onda triangular, uma a cada 90 ms, cada uma com ataque exponencial até 0,28 em 12 ms e queda
 * exponencial até 0,001 em 240 ms. Não há arquivo de áudio: o site também sintetiza.
 */
enum class Cue(val frequencies: IntArray) {
    /** Abrir a inspeção de uma carta. */
    CardReveal(intArrayOf(659, 784, 1046, 1319)),

    /** Abrir uma conquista comum já obtida. */
    AchievementCommon(intArrayOf(587, 740, 880)),
    AchievementUncommon(intArrayOf(494, 659, 988, 1319)),
    AchievementRare(intArrayOf(392, 587, 784, 1175, 1568, 2093)),

    /** Colocar ou mudar um destaque do perfil. */
    AchievementPlace(intArrayOf(880, 1175, 1568)),

    // Ilha de Matemática (NOTES de math-sound.ts e a contagem 3, 2, 1).
    MathStart(intArrayOf(392, 523, 659)),
    MathCorrect(intArrayOf(659, 988, 1319)),
    MathWrong(intArrayOf(392, 294, 196)),
    MathTimeout(intArrayOf(440, 330, 220)),
    MathFinish(intArrayOf(523, 659, 784, 1046)),
    MathXp(intArrayOf(784, 1046, 1319)),
    MathMastery(intArrayOf(523, 659, 784, 1046, 1319, 1568)),
    ChestUnlock(intArrayOf(196, 294, 392)),
    ChestOpen(intArrayOf(262, 392, 523, 784)),
    CosmicTap(intArrayOf(440, 660, 880)),
    /** Revelar a Estrela (Poeira arcana): mais alto e mais longo que o da carta comum. */
    TarotReveal(intArrayOf(523, 784, 1046, 1319, 1568)),
    Count3(intArrayOf(440)),
    Count2(intArrayOf(554)),
    Count1(intArrayOf(659)),

    // Personalização do perfil (sons próprios do app, sintetizados como os demais).
    /** Trocar tom de pele, cabelo ou roupa. */
    AvatarPick(intArrayOf(784, 1175)),
    /** Trocar a expressão. */
    AvatarExpression(intArrayOf(659, 880, 1175)),
    /** Pôr ou tirar o acessório, ou trocar o header: brilho mais longo. */
    AvatarSparkle(intArrayOf(1046, 1319, 1568, 2093)),
}

object CueSynth {
    const val SAMPLE_RATE = 44_100
    const val NOTE_SPACING_S = 0.09
    private const val ATTACK_S = 0.012
    private const val DECAY_END_S = 0.24
    private const val STOP_S = 0.25
    private const val FLOOR = 0.001
    private const val PEAK = 0.28

    /** Ganho do site no instante [t] depois do início da nota (rampas exponenciais de `gain.gain`). */
    fun gain(t: Double): Double =
        when {
            t < 0.0 -> 0.0
            t <= ATTACK_S -> FLOOR * (PEAK / FLOOR).pow(t / ATTACK_S)
            t <= DECAY_END_S -> PEAK * (FLOOR / PEAK).pow((t - ATTACK_S) / (DECAY_END_S - ATTACK_S))
            t <= STOP_S -> FLOOR
            else -> 0.0
        }

    /** Onda triangular de frequência [hz] no instante [t] (a `OscillatorNode` do tipo `triangle`). */
    fun triangle(hz: Int, t: Double): Double = 2.0 / PI * kotlin.math.asin(sin(2.0 * PI * hz * t))

    /** Duração total do efeito em segundos. */
    fun durationSeconds(cue: Cue): Double = (cue.frequencies.size - 1) * NOTE_SPACING_S + STOP_S

    /** Amostras PCM de 16 bits, mono, a [SAMPLE_RATE] Hz. As notas se sobrepõem como no site. */
    fun render(cue: Cue): ShortArray {
        val total = (durationSeconds(cue) * SAMPLE_RATE).roundToInt()
        val out = ShortArray(total)
        for (i in 0 until total) {
            val t = i.toDouble() / SAMPLE_RATE
            var sum = 0.0
            cue.frequencies.forEachIndexed { index, hz ->
                val local = t - index * NOTE_SPACING_S
                if (local >= 0.0 && local <= STOP_S) sum += triangle(hz, local) * gain(local)
            }
            out[i] = (sum.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).roundToInt().toShort()
        }
        return out
    }

    /** Pico absoluto de uma renderização, para testes (nunca passa de 1,0 e não estoura o PCM). */
    fun peak(samples: ShortArray): Double = samples.maxOfOrNull { abs(it.toInt()) }?.toDouble()?.div(Short.MAX_VALUE) ?: 0.0
}
