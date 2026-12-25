package olenastudy.app.sound

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Sons próprios da sequência, sintetizados aqui e em nenhum outro lugar do app. Sementes fixas: o mesmo toque
 * soa sempre igual.
 *
 * - [crack]: estalos de gelo, cada um um clique seco seguido do zumbido de vidro que ressoa num tom alto.
 * - [shatter]: a quebra, dezenas de cacos tilintando em tons de uma escala pentatônica que desce.
 * - [ember]: a brasa que cai no pavio, um chiado que balança e termina num toque de madeira.
 * - [ignite]: a chama volta, um sopro grave que sobe de 55 para 220 Hz sob um chiado que abre, e estalos de brasa.
 * - [settle]: a chama assenta, três notas quentes em quinta que se apagam devagar.
 */
object StreakSounds {
    private const val RATE = CueSynth.SAMPLE_RATE

    private fun buffer(seconds: Double, fill: (DoubleArray) -> Unit): ShortArray {
        val raw = DoubleArray((seconds * RATE).roundToInt())
        fill(raw)
        val peak = raw.maxOf { kotlin.math.abs(it) }.coerceAtLeast(1e-9)
        val gain = if (peak > .9) .9 / peak else 1.0
        return ShortArray(raw.size) { (raw[it] * gain * Short.MAX_VALUE).roundToInt().toShort() }
    }

    /** Vidro: senoides inarmônicas com queda rápida, como uma taça batida. */
    private fun DoubleArray.ping(at: Double, hz: Double, level: Double, decay: Double) {
        val start = (at * RATE).toInt()
        val length = (decay * 6 * RATE).toInt()
        for (i in 0 until length) {
            val index = start + i
            if (index >= size) break
            val t = i.toDouble() / RATE
            val env = exp(-t / decay)
            this[index] += level * env * (sin(2 * PI * hz * t) + .42 * sin(2 * PI * hz * 2.76 * t) + .2 * sin(2 * PI * hz * 5.4 * t))
        }
    }

    private fun DoubleArray.click(at: Double, level: Double, random: Random) {
        val start = (at * RATE).toInt()
        for (i in 0 until (0.006 * RATE).toInt()) {
            val index = start + i
            if (index >= size) break
            this[index] += level * (random.nextDouble() * 2 - 1) * exp(-i / (0.0012 * RATE))
        }
    }

    fun crack(step: Int): ShortArray = buffer(0.45) { out ->
        val random = Random(31 + step)
        val base = 2200.0 + step * 380
        out.click(0.0, .9, random)
        out.ping(0.004, base, .32, .05)
        out.click(0.05 + step * .01, .5, random)
        out.ping(0.055 + step * .01, base * 1.33, .18, .04)
    }

    fun shatter(): ShortArray = buffer(1.3) { out ->
        val random = Random(77)
        val scale = doubleArrayOf(1.0, 9.0 / 8, 5.0 / 4, 3.0 / 2, 5.0 / 3)
        repeat(4) { out.click(it * .012, 1.0, random) }
        repeat(34) { index ->
            val at = .01 + index * .022 + random.nextDouble() * .02
            val octave = 2.0.let { o -> if (index < 12) o * 2 else o }
            val hz = 880 * octave * scale[random.nextInt(scale.size)] * (1 - index / 90.0)
            out.ping(at, hz, .22 * (1 - index / 40.0), .03 + random.nextDouble() * .05)
        }
    }

    /** A brasa caindo no pavio: chiado fino que balança de tom enquanto desce e termina num toque seco de madeira. */
    fun ember(): ShortArray = buffer(0.95) { out ->
        val random = Random(19)
        var phase = 0.0
        var low = 0.0
        val fall = .74
        for (i in 0 until (fall * RATE).toInt()) {
            val t = i.toDouble() / RATE / fall
            val hz = 1500 - 900 * t + 160 * sin(2 * PI * 3.2 * t)
            phase += 2 * PI * hz / RATE
            low += .5 * ((random.nextDouble() * 2 - 1) - low)
            val level = sin(PI * t).coerceAtLeast(0.0)
            out[i] = level * (.1 * sin(phase) + .16 * low)
        }
        repeat(9) { out.click(random.nextDouble() * fall, .25, random) }
        out.click(fall, .9, random)
        out.ping(fall, 230.0, .5, .035)
        out.ping(fall + .004, 520.0, .22, .02)
    }

    fun ignite(): ShortArray = buffer(1.6) { out ->
        val random = Random(5)
        var phase = 0.0
        var low = 0.0
        for (i in out.indices) {
            val t = i.toDouble() / RATE
            val swell = if (t < .18) t / .18 else exp(-(t - .18) / .45)
            val hz = 55 + 165 * (1 - exp(-t / .22))
            phase += 2 * PI * hz / RATE
            // Chiado filtrado que abre com a chama: o corte sobe junto com o sopro.
            val cut = .02 + .25 * swell
            low += cut * ((random.nextDouble() * 2 - 1) - low)
            out[i] = .75 * swell * sin(phase) + .55 * swell * low
        }
        repeat(18) { out.click(.12 + random.nextDouble() * 1.2, .45 * random.nextDouble(), random) }
    }

    /** Poeira estelar ganha: um sino de vidro por unidade, subindo, e um brilho longo no fim. */
    fun stardust(amount: Int): ShortArray {
        val count = amount.coerceIn(1, 8)
        val steps = doubleArrayOf(1.0, 9.0 / 8, 4.0 / 3, 3.0 / 2, 16.0 / 9, 2.0, 9.0 / 4, 8.0 / 3)
        return buffer(0.09 * count + 0.8) { out ->
            repeat(count) { out.ping(it * .09, 1046.5 * steps[it], .28, .06) }
            out.ping(count * .09, 1046.5 * steps[count - 1] * 2, .2, .11)
        }
    }

    fun settle(): ShortArray = buffer(1.4) { out ->
        listOf(0.0 to 196.0, .09 to 293.66, .18 to 392.0).forEach { (at, hz) ->
            val start = (at * RATE).toInt()
            for (i in 0 until out.size - start) {
                val t = i.toDouble() / RATE
                val env = (t / .03).coerceAtMost(1.0) * exp(-t / .38)
                out[start + i] += .3 * env * (sin(2 * PI * hz * t) + .3 * sin(2 * PI * hz * 2 * t) + .12 * sin(2 * PI * hz * 3 * t))
            }
        }
    }
}
