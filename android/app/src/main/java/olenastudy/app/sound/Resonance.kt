package olenastudy.app.sound

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/** Os objetos que ressoam: os modos de vibração de cada material, a mesa que os toca e a sala onde tudo soa. Serve aos troféus e ao tabuleiro. */
internal object Resonance {
    const val RATE = CueSynth.SAMPLE_RATE

    /** Um modo de vibração: a razão para a nota, a força e em quantos segundos ele some. */
    class Mode(val ratio: Double, val gain: Double, val decay: Double)

    val Wood = listOf(Mode(1.0, 1.0, .07), Mode(2.76, .5, .04), Mode(5.4, .26, .022), Mode(8.93, .12, .012))
    val Marimba = listOf(Mode(1.0, 1.0, .42), Mode(3.93, .26, .11), Mode(9.6, .1, .035))
    val Hoof = listOf(Mode(1.0, 1.0, .035), Mode(1.62, .8, .028), Mode(2.9, .35, .016))
    val Rock = listOf(Mode(1.0, 1.0, .11), Mode(1.83, .7, .08), Mode(2.91, .55, .05), Mode(4.07, .35, .035), Mode(6.3, .2, .02))
    val Bell = listOf(Mode(.5, .5, 2.4), Mode(1.0, .8, 1.7), Mode(1.2, .55, 1.2), Mode(1.5, .3, .9), Mode(2.0, .7, .8), Mode(2.74, .3, .5), Mode(3.76, .2, .3), Mode(5.4, .12, .18))
    val Anvil = listOf(Mode(1.0, .8, .55), Mode(1.47, .6, .42), Mode(2.09, .7, .5), Mode(2.56, .4, .3), Mode(3.39, .45, .24), Mode(4.72, .3, .15), Mode(6.2, .2, .08))
    val Glass = listOf(Mode(1.0, 1.0, 1.1), Mode(1.003, .5, 1.3), Mode(2.32, .32, .5), Mode(4.25, .16, .22), Mode(6.63, .08, .1))
    val Box = listOf(Mode(1.0, 1.0, .8), Mode(2.0, .12, .4), Mode(6.27, .2, .12), Mode(11.9, .06, .04))
    val Chain = listOf(Mode(1.0, .7, .06), Mode(1.71, .8, .05), Mode(2.63, .6, .045), Mode(4.1, .4, .03))
    val Drum = listOf(Mode(1.0, 1.0, .3), Mode(1.59, .5, .16), Mode(2.14, .3, .1), Mode(2.65, .2, .07))

    fun midi(note: Int) = 440.0 * 2.0.pow((note - 69) / 12.0)

    /** A mesa de som: o som seco e o quanto vai para a sala. */
    class Desk(seconds: Double) {
        val dry = DoubleArray((seconds * RATE).roundToInt())
        val room = DoubleArray(dry.size)
        fun put(i: Int, v: Double, send: Double) { if (i in dry.indices) { dry[i] += v; room[i] += v * send } }

        /** Um toque de [level] em um objeto com os [modes], afinado em [hz]. [soft] (em ms) é o quão macia é a baqueta. */
        fun strike(at: Double, hz: Double, level: Double, modes: List<Mode>, soft: Double = .6, send: Double = .25) {
            val start = (at * RATE).toInt()
            for (m in modes) {
                val f = hz * m.ratio
                if (f > RATE * .42) continue
                // A baqueta macia deixa passar menos agudo.
                val gain = level * m.gain / (1.0 + (f * soft / 1600.0).pow(2.0))
                val r = exp(-1.0 / (m.decay * RATE))
                val w = 2 * PI * f / RATE
                val c = 2 * r * cos(w)
                var y1 = 0.0
                var y2 = -gain * sin(w)
                val rise = (soft * .001 * RATE).coerceAtLeast(8.0)
                val size = min((m.decay * 7 * RATE).toInt(), dry.size - start)
                for (i in 0 until size) {
                    val y = c * y1 - r * r * y2
                    y2 = y1; y1 = y
                    if (start + i >= 0) put(start + i, y * min(1.0, i / rise), send)
                }
            }
        }

        /** Uma corda beliscada: harpa quando [damp] é perto de 1, seca quando é menor. */
        fun string(at: Double, hz: Double, level: Double, damp: Double = .996, send: Double = .35, seed: Int = 1) {
            val start = (at * RATE).toInt()
            val period = RATE / hz - .5
            val n = period.toInt()
            val part = period - n
            val line = DoubleArray(n + 1)
            val random = Random(seed + (hz * 10).toInt())
            var low = 0.0
            for (i in 0 until n) { low += .45 * (random.nextDouble() * 2 - 1 - low); line[i] = low }
            // Beliscar a um quinto da corda tira parte dos harmônicos, como o dedo na harpa.
            val finger = max(1, n / 5)
            val shaped = DoubleArray(n + 1) { if (it < n) line[it] - line[(it + n - finger) % n] else 0.0 }
            var p = 0
            var last = 0.0
            var stretch = 0.0
            for (i in 0 until min((2.6 * RATE).toInt(), dry.size - start)) {
                val v = shaped[p]
                val average = damp * (.5 * v + .5 * last)
                last = v
                stretch += (average - stretch) * (1 - part * .5)
                shaped[p] = stretch
                p = (p + 1) % n
                put(start + i, v * level * min(1.0, i / 30.0), send)
            }
        }

        /** Uma nota sustentada de tubo ([bright] baixo, órgão) ou de metal ([bright] alto, trompa), que abre o timbre conforme cresce. */
        fun hold(at: Double, seconds: Double, hz: Double, level: Double, attack: Double, release: Double, bright: Double, send: Double = .4) {
            val start = (at * RATE).toInt()
            val size = (seconds * RATE).toInt()
            val phases = DoubleArray(9)
            for (i in 0 until size) {
                val t = i / RATE.toDouble()
                val env = min(1.0, t / attack).let { it * it * (3 - 2 * it) } * min(1.0, (seconds - t) / release)
                val vibrato = 1 + .0035 * min(1.0, t / .5) * sin(2 * PI * 5.2 * t)
                var v = 0.0
                for (k in 1..8) {
                    val f = hz * k * vibrato * (1 + .0006 * (k % 3 - 1))
                    if (f > RATE * .42) break
                    phases[k] += 2 * PI * f / RATE
                    v += (bright * (.35 + .65 * env)).pow(k - 1) / k.toDouble().pow(.35) * sin(phases[k])
                }
                put(start + i, v * level * env, send)
            }
        }

        /** Estalos soltos no tempo, cada um batendo em [modes]: pedra quebrando, cristal caindo, brasa. */
        fun crackle(from: Double, seconds: Double, count: Int, low: Double, high: Double, level: Double, modes: List<Mode>, seed: Int, send: Double = .2) {
            val random = Random(seed)
            repeat(count) { n ->
                val k = (n + random.nextDouble()) / count
                strike(from + seconds * k * k, low * (high / low).pow(random.nextDouble()), level * (1 - .75 * k) * (.4 + .6 * random.nextDouble()), modes, .12, send)
            }
        }

        /** O "prrrp" de gato contente: um trinado que sobe, com a garganta batendo 24 vezes por segundo. */
        fun trill(at: Double, level: Double) {
            val start = (at * RATE).toInt()
            var phase = 0.0
            val size = (.34 * RATE).toInt()
            for (i in 0 until size) {
                val k = i / size.toDouble()
                val t = i / RATE.toDouble()
                val hz = 430 + 330 * k * k
                phase += 2 * PI * hz / RATE
                val throat = .35 + .65 * (.5 + .5 * sin(2 * PI * 24 * t)).pow(1.6)
                var v = 0.0
                // Duas formantes de boca fechando em "u" e abrindo em "é".
                for (h in 1..7) { val f = hz * h; v += sin(phase * h) * (exp(-((f - 620 - 260 * k) / 240).pow(2)) + .5 * exp(-((f - 1750 + 400 * k) / 380).pow(2)) + .04) }
                put(start + i, v * level * throat * sin(PI * k).pow(.6), .3)
            }
        }

        /** A sala: quatro ecos que se alimentam e dois difusores. [tail] é quantos segundos ela leva para calar. */
        fun render(tail: Double, volume: Double): ShortArray {
            val out = DoubleArray(dry.size)
            for (length in intArrayOf(1557, 1617, 1491, 1422)) {
                val line = DoubleArray(length)
                val feed = 10.0.pow(-3.0 * length / (tail * RATE))
                var p = 0
                var low = 0.0
                for (i in out.indices) { val v = line[p]; out[i] += v * .25; low += .62 * (v - low); line[p] = room[i] + low * feed; p = (p + 1) % length }
            }
            for (length in intArrayOf(225, 556)) {
                val line = DoubleArray(length)
                var p = 0
                for (i in out.indices) { val v = line[p]; val input = out[i] + v * .5; line[p] = input; out[i] = v - input * .5; p = (p + 1) % length }
            }
            var peak = 1e-9
            for (i in out.indices) { out[i] = tanh((out[i] + dry[i]) * 1.15); peak = max(peak, abs(out[i])) }
            val fade = (.12 * RATE).toInt()
            return ShortArray(out.size) { i -> (out[i] / peak * volume * min(1.0, (out.size - 1 - i) / fade.toDouble()) * Short.MAX_VALUE).roundToInt().toShort() }
        }
    }

    fun make(seconds: Double, tail: Double, volume: Double = .8, play: Desk.() -> Unit) = Desk(seconds).apply(play).render(tail, volume)
}
