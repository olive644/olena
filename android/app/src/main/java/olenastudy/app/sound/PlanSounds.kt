package olenastudy.app.sound

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Sons do plano de estudos, sintetizados aqui: papel (ruído filtrado), madeira (kalimba) e a voz da Olena
 * (um miado curto feito de harmônicos que sobem e descem). Sementes fixas: o mesmo toque soa sempre igual.
 */
object PlanSounds {
    private const val RATE = CueSynth.SAMPLE_RATE

    private fun buffer(seconds: Double, fill: DoubleArray.() -> Unit): ShortArray {
        val raw = DoubleArray((seconds * RATE).roundToInt()).apply(fill)
        val peak = raw.maxOf { kotlin.math.abs(it) }.coerceAtLeast(1e-9)
        val gain = if (peak > .85) .85 / peak else 1.0
        return ShortArray(raw.size) { (raw[it] * gain * Short.MAX_VALUE).roundToInt().toShort() }
    }

    private inline fun DoubleArray.voice(at: Double, seconds: Double, sample: (t: Double) -> Double) {
        val start = (at * RATE).toInt()
        val length = (seconds * RATE).toInt()
        for (i in 0 until length) {
            val index = start + i
            if (index >= size) break
            val t = i.toDouble() / RATE
            // Entrada e saída curtas para nada estalar.
            val edge = min(1.0, min(t / .004, (seconds - t) / .01)).coerceAtLeast(0.0)
            this[index] += sample(t) * edge
        }
    }

    /** Lâmina de kalimba: fundamental longa e um parcial alto que some logo. */
    private fun DoubleArray.pluck(at: Double, hz: Double, level: Double, decay: Double = .16) =
        voice(at, decay * 5) { t -> level * (exp(-t / decay) * sin(2 * PI * hz * t) + .3 * exp(-t / (decay / 5)) * sin(2 * PI * hz * 5.93 * t)) }

    /** Papel: ruído passado por um filtro cuja abertura vai de [from] a [to]. */
    private fun DoubleArray.paper(at: Double, seconds: Double, level: Double, from: Double, to: Double, seed: Int) {
        val random = Random(seed)
        var low = 0.0
        voice(at, seconds) { t ->
            val k = t / seconds
            val open = from + (to - from) * k
            val noise = random.nextDouble() * 2 - 1
            low += open * (noise - low)
            (noise * .35 + low) * level * sin(PI * k).pow(.6)
        }
    }

    private fun DoubleArray.thud(at: Double, level: Double) {
        var phase = 0.0
        voice(at, .14) { t ->
            phase += 2 * PI * (150 - 620 * t).coerceAtLeast(60.0) / RATE
            level * exp(-t / .045) * sin(phase)
        }
    }

    /** Miado da Olena: o tom sobe e cai, com dois harmônicos que abrem no meio. */
    private fun DoubleArray.meow(at: Double, level: Double) {
        var phase = 0.0
        voice(at, .34) { t ->
            val k = t / .34
            val hz = 620 + 520 * sin(PI * k.pow(.7)) - 90 * k
            phase += 2 * PI * hz / RATE
            val open = sin(PI * k)
            level * sin(PI * k).pow(.5) * (sin(phase) + .5 * open * sin(2 * phase) + .28 * open * open * sin(3 * phase)) * .7
        }
    }

    /** Buraco negro: um ronco grave que cresce enquanto ele se forma e sobe, e o baque do fim. */
    fun hole(): ShortArray = buffer(3.5) {
        val random = Random(41)
        var low = 0.0
        voice(0.0, 3.3) { t ->
            val swell = min(1.0, t / 2.4).pow(1.5) * ((3.3 - t) / .5).coerceIn(0.0, 1.0)
            low += .03 * (random.nextDouble() * 2 - 1 - low)
            swell * (.34 * sin(2 * PI * (44 * t + 11 * t * t)) + .18 * sin(2 * PI * (92 * t + 19 * t * t)) + 1.4 * low)
        }
        thud(3.15, .9)
    }

    fun tap(): ShortArray = buffer(.12) { paper(0.0, .03, .5, .8, .3, 7); pluck(.004, 880.0, .16, .03) }

    fun select(): ShortArray = buffer(.5) { paper(0.0, .03, .3, .7, .3, 9); pluck(.0, 659.3, .34); pluck(.07, 987.8, .24) }

    fun back(): ShortArray = buffer(.3) { paper(0.0, .12, .28, .4, .08, 11); pluck(.02, 440.0, .2, .06) }

    fun next(): ShortArray = buffer(.45) { paper(0.0, .2, .34, .05, .5, 13); pluck(.08, 783.99, .24, .1) }

    fun sheet(): ShortArray = buffer(.34) { paper(0.0, .3, .45, .03, .28, 17) }

    /** A Olena pega impulso, mia, sobe no vento de papel e pousa. */
    fun leap(): ShortArray = buffer(1.15) {
        thud(0.0, .5)
        meow(.05, .42)
        paper(.12, .5, .5, .02, .6, 21)
        listOf(523.25, 659.25, 783.99, 1046.5, 1318.5).forEachIndexed { i, hz -> pluck(.3 + i * .065, hz, .22, .11) }
        thud(.78, .62)
        paper(.79, .1, .4, .5, .1, 23)
    }

    /** Uma faceta encaixando na estrela: estalo de papel e um cristal, cada vez mais agudo. */
    fun facet(step: Int): ShortArray = buffer(.45) {
        val scale = doubleArrayOf(587.33, 659.25, 783.99, 880.0, 1046.5, 1174.7, 1318.5, 1568.0, 1760.0)
        val hz = scale[step.coerceIn(0, scale.lastIndex)]
        paper(0.0, .06, .4, .7, .2, 70 + step)
        pluck(.015, hz, .3, .08)
        pluck(.045, hz * 2.01, .13, .06)
    }

    /** A estrela carregando: um tom que sobe tremendo, com o papel farfalhando cada vez mais aberto. */
    fun charge(): ShortArray = buffer(.7) {
        var phase = 0.0
        voice(0.0, .68) { t ->
            val k = t / .68
            phase += 2 * PI * (180 + 900 * k * k) / RATE
            .34 * k * (sin(phase) + .4 * sin(2 * phase)) * (.7 + .3 * sin(2 * PI * (9 + 22 * k) * t))
        }
        paper(0.0, .68, .3, .02, .7, 81)
    }

    /** O disparo: baque, sopro que foge para o alto e três cristais. */
    fun launch(): ShortArray = buffer(.95) {
        thud(0.0, .6)
        paper(0.0, .48, .55, .65, .03, 83)
        var phase = 0.0
        voice(0.0, .4) { t ->
            phase += 2 * PI * (500 + 3200 * t) / RATE
            .2 * exp(-t / .16) * sin(phase)
        }
        listOf(1318.5, 1760.0, 2093.0).forEachIndexed { i, hz -> pluck(.08 + i * .07, hz, .2, .12) }
    }

    /** Cada nível que se forma toca uma nota mais alta que a anterior. */
    fun level(step: Int): ShortArray = buffer(.55) {
        val note = doubleArrayOf(523.25, 659.25, 783.99, 880.0, 1046.5)[step.coerceIn(0, 4)]
        thud(0.0, .4)
        paper(0.0, .09, .3, .5, .1, 60 + step)
        pluck(.05, note, .3, .13)
        pluck(.1, note * 1.5, .16, .1)
    }

    fun reveal(): ShortArray = buffer(1.6) {
        thud(0.0, .55)
        paper(0.0, .35, .42, .5, .05, 43)
        listOf(523.25, 659.25, 783.99, 1046.5).forEachIndexed { i, hz -> pluck(.08 + i * .09, hz, .26, .2) }
        pluck(.52, 1318.5, .2, .3); pluck(.52, 783.99, .18, .3)
        meow(.62, .26)
    }

    /** Acerto: três lâminas subindo e um estalo de papel; o combo sobe o tom e, do terceiro em diante, a Olena mia. */
    fun right(combo: Int): ShortArray = buffer(.8) {
        val up = 2.0.pow((combo.coerceIn(1, 6) - 1) / 12.0)
        paper(0.0, .05, .42, .8, .3, 91)
        listOf(783.99, 1046.5, 1567.98).forEachIndexed { i, hz -> pluck(.01 + i * .075, hz * up, .3, .12) }
        pluck(.24, 2093.0 * up, .12, .1)
        if (combo >= 3) meow(.3, .24)
    }

    /** Erro: papel amassando, um baque e duas notas graves que descem, sem susto. */
    fun wrong(): ShortArray = buffer(.7) {
        repeat(4) { paper(it * .035, .05, .42 - it * .07, .55, .12, 93 + it) }
        thud(.02, .5)
        pluck(.08, 311.13, .3, .09)
        pluck(.2, 233.08, .34, .13)
        pluck(.2, 246.94, .12, .1)
    }

    /** Fim da prática: escada de lâminas, sopro de papel e a Olena. */
    fun finish(): ShortArray = buffer(1.7) {
        thud(0.0, .5)
        paper(.02, .6, .4, .04, .65, 97)
        listOf(523.25, 659.25, 783.99, 1046.5, 783.99, 1046.5, 1318.5, 1568.0).forEachIndexed { i, hz -> pluck(.06 + i * .08, hz, .24, .16) }
        pluck(.76, 1046.5, .2, .3)
        meow(.82, .32)
    }

    fun celebrate(): ShortArray = buffer(1.5) {
        listOf(659.25, 830.6, 987.8, 1318.5, 987.8, 1318.5, 1661.2).forEachIndexed { i, hz -> pluck(i * .085, hz, .24, .14) }
        paper(.05, .5, .3, .1, .7, 47)
        thud(0.0, .4)
        meow(.66, .34)
    }

    /** Batida de madeira oca: um corpo grave que cai de tom e um estalo seco por cima, como peça de jogo pousando num tabuleiro. */
    private fun DoubleArray.wood(at: Double, level: Double, pitch: Double = 1.0) {
        var phase = 0.0
        voice(at, .16) { t ->
            phase += 2 * PI * (260 - 700 * t).coerceAtLeast(90.0) * pitch / RATE
            level * exp(-t / .035) * sin(phase)
        }
        paper(at, .03, level * .9, .85, .5, 211 + (at * 1000).toInt())
        voice(at, .09) { t -> level * .28 * exp(-t / .018) * sin(2 * PI * 1480 * pitch * t) }
    }
}
