package olenastudy.app.sound

import kotlin.math.PI
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random
import olenastudy.app.domain.chess.OlenaBirth
import olenastudy.app.domain.chess.TrophyShow
import olenastudy.app.sound.Resonance.Anvil
import olenastudy.app.sound.Resonance.Bell
import olenastudy.app.sound.Resonance.Box
import olenastudy.app.sound.Resonance.Chain
import olenastudy.app.sound.Resonance.Desk
import olenastudy.app.sound.Resonance.Drum
import olenastudy.app.sound.Resonance.Glass
import olenastudy.app.sound.Resonance.Hoof
import olenastudy.app.sound.Resonance.Marimba
import olenastudy.app.sound.Resonance.RATE
import olenastudy.app.sound.Resonance.Rock
import olenastudy.app.sound.Resonance.Wood
import olenastudy.app.sound.Resonance.make
import olenastudy.app.sound.Resonance.midi

/**
 * Os sons dos troféus novos. Em vez de ruído filtrado, cada som é um objeto que ressoa: um toque curto excita os modos de vibração da
 * madeira, da pedra, do sino, da bigorna ou do vidro, as cordas são cordas (Karplus-Strong) e tudo passa pela mesma sala. O que desliza é
 * uma sequência de encaixes, nunca um chiado. Os tempos vêm de [TrophyShow], os mesmos do desenho.
 *
 * Os ranks dividem um tema: o peão toca as três primeiras notas, cada rank acrescenta uma e só o Grande mestre chega à última.
 */
object TrophySounds {
    /** O tema dos ranks. Só a última nota resolve, e só o Grande mestre chega nela. */
    private val Theme = intArrayOf(60, 67, 72, 76, 74, 79, 78, 83, 84)

    /** Um tinido de caixinha de música para cada losango que encaixa. */
    private fun Desk.extras(hit: Double, count: Int, notes: IntArray) =
        repeat(count) { strike(hit + TrophyShow.EXTRA_START + it * TrophyShow.EXTRA_STEP, midi(notes[it % notes.size] + 12 * (it / notes.size)), .2, Box, .3, .45) }

    /** O som de um rank novo, no instrumento e no passo da peça. */
    fun rank(id: Int, extras: Int): ShortArray {
        val hit = TrophyShow.rankHit(id).toDouble()
        val beats = TrophyShow.rankBeats(id).map { it.toDouble() }
        val tune = Theme.take(if (id >= 6) Theme.size else id + 3)
        val bright = intArrayOf(88, 91, 96, 95, 98, 100)
        return make(hit + 2.6, if (id == 2 || id == 3) 2.4 else 1.5) {
            when (id) {
                // Peão: soldadinho de madeira. Os três passos já são as três primeiras notas.
                0 -> {
                    beats.forEachIndexed { i, at -> strike(at, 330.0 + i * 40, .5, Wood, .3); strike(at, midi(tune[i] + 12), .34, Marimba, .5) }
                    listOf(.3, .42, .54).forEachIndexed { i, d -> strike(hit + d, midi(tune[i] + 12), .3, Marimba, .4) }
                    strike(hit + .54, midi(tune[0]), .3, Marimba, 1.0)
                }
                // Cavalo: cascos de verdade, galope em três, silêncio no salto e pouso nas quatro patas.
                1 -> {
                    beats.forEachIndexed { i, at -> strike(at, 610.0 - i * 40, .55, Hoof, .3); strike(at + .05, 760.0 - i * 30, .4, Hoof, .3) }
                    string(.56, midi(55), .22, .99, seed = 3); string(.66, midi(62), .24, .99, seed = 4)
                    listOf(0.0, .028, .07, .1).forEachIndexed { i, d -> strike(hit + d, 560.0 + i * 55, .6 - i * .07, Hoof, .25) }
                    strike(hit, 92.0, .6, Drum, 1.5)
                    // A melodia vem no ritmo do galope: curta, curta, longa.
                    listOf(.22, .32, .42, .64).forEachIndexed { i, d -> string(hit + d, midi(tune[i]), .42, .994, seed = 10 + i); strike(hit + d, 640.0, .16, Hoof) }
                }
                // Bispo: a catedral. O órgão enche enquanto ele corta a diagonal e o sino toca quando ele chega.
                2 -> {
                    listOf(48, 55, 60, 64).forEachIndexed { i, n -> val from = .06 + i * .2; hold(from, hit + 1.1 - from, midi(n), .1 + i * .012, .28, .7, .5, .6) }
                    strike(hit, midi(60), .5, Bell, .5, .6)
                    tune.forEachIndexed { i, n -> strike(hit + .24 + i * .14, midi(n + 12), .2, Bell, .25, .6) }
                }
                // Torre: a ponte levadiça. Corrente soltando cada vez mais rápido, a pedra batendo e a trompa do castelo.
                3 -> {
                    var at = .05
                    var gap = .105
                    while (at < hit - .03) { strike(at, 820.0 + 900 * at, .24 + .2 * at, Chain, .15, .4); strike(at + .012, 1330.0, .12, Chain, .1, .4); at += gap; gap = max(.028, gap * .84) }
                    strike(hit, 62.0, 1.0, Drum, 2.2, .5); strike(hit, 150.0, .9, Rock, .5, .5); strike(hit + .016, 214.0, .6, Rock, .4, .5)
                    strike(hit + .25, 74.0, .4, Drum, 2.0, .5); strike(hit + .25, 190.0, .3, Rock, .5, .5)
                    crackle(hit + .05, .8, 26, 420.0, 1500.0, .2, Rock, 31, .4)
                    listOf(.3 to 48, .48 to 55, .66 to 60, .84 to 64, .84 to 55).forEach { (d, n) -> hold(hit + d, if (d > .8) 1.1 else .24, midi(n), .15, .05, .16, .74, .5) }
                    tune.takeLast(1).forEach { hold(hit + 1.0, .95, midi(it - 12), .1, .06, .3, .7, .5) }
                }
                // Dama: harpa. Um dedilhado para cada direção de onde ela vem, fechando num acorde aberto.
                4 -> {
                    val fan = intArrayOf(60, 62, 64, 66, 67, 71, 74, 76)
                    beats.forEachIndexed { i, at -> string(at, midi(fan[i]), .3 + i * .02, .997, .4, 40 + i) }
                    intArrayOf(48, 55, 64, 71, 76, 79).forEachIndexed { i, n -> string(hit + i * .014, midi(n), .4, .998, .45, 50 + i) }
                    tune.forEachIndexed { i, n -> string(hit + .3 + i * .1, midi(n + 12), .3, .996, .45, 60 + i) }
                    fan.reversed().forEachIndexed { i, n -> string(hit + 1.05 + i * .045, midi(n + 24), .13, .99, .5, 70 + i) }
                }
                // Rei: um sino grave conta as oito casas em volta dele e a corte responde com trompas.
                5 -> {
                    val ring = intArrayOf(48, 50, 52, 54, 55, 57, 59, 60)
                    beats.forEachIndexed { i, at -> strike(at, midi(ring[i] + 12), .13 + i * .02, Bell, .8, .4); strike(at, 98.0, .16 + i * .03, Drum, 2.0) }
                    strike(hit, midi(36), .55, Bell, 1.2, .5); strike(hit, 58.0, .8, Drum, 2.4, .4)
                    listOf(48, 55, 60).forEach { hold(hit + .02, 1.7, midi(it), .1, .09, .6, .72, .45) }
                    val rhythm = listOf(.2, .32, .44, .6, .72, .84, 1.02, 1.02)
                    tune.forEachIndexed { i, n -> hold(hit + rhythm[i], if (i == tune.lastIndex) .9 else .15, midi(n), .13, .025, .1, .78, .45) }
                }
                // Grande mestre: a voz de cada peça, na ordem, e o tema inteiro em taças de cristal, até a última nota.
                else -> {
                    strike(beats[0], midi(72), .4, Marimba); strike(beats[1], 600.0, .5, Hoof, .3); strike(beats[1] + .05, 760.0, .4, Hoof, .3)
                    strike(beats[2], midi(76), .22, Bell, .3, .5); strike(beats[3], 170.0, .6, Rock, .5, .4)
                    string(beats[4], midi(79), .4, .997, .4, 80); strike(beats[5], midi(60), .3, Bell, .8, .5)
                    listOf(60, 67, 76, 83).forEachIndexed { i, n -> hold(1.0 + i * .12, hit + 1.5 - 1.0 - i * .12, midi(n), .055, .5, .9, .22, .6) }
                    strike(hit, 60.0, .6, Drum, 2.0, .4)
                    crackle(hit, .5, 30, 2400.0, 6400.0, .1, Glass, 81, .5)
                    tune.forEachIndexed { i, n -> val d = .12 + i * .115; strike(hit + d, midi(n + 12), .3, Glass, .25, .6); if (i % 2 == 0) string(hit + d, midi(n - 12), .26, .997, .4, 90 + i) }
                    val end = hit + .12 + tune.lastIndex * .115
                    listOf(48, 60, 67, 76).forEachIndexed { i, n -> string(end + i * .012, midi(n), .32, .998, .45, 100 + i) }
                }
            }
            extras(hit, extras, bright)
        }
    }

    /** O som de uma Olena nova, conforme o material dela; [tier] muda o tom e o desenho da frase, então nenhuma repete a outra. */
    fun olena(tier: Int, extras: Int): ShortArray {
        val birth = TrophyShow.birth(tier)
        val hit = TrophyShow.olenaHit(birth).toDouble()
        val beats = TrophyShow.olenaBeats(birth).map { it.toDouble() }
        val key = 57 + intArrayOf(0, 5, 3, 7, 2, 8, 4)[tier % 7]
        // Escala pentatônica, percorrida com um passo diferente em cada etapa.
        val scale = intArrayOf(0, 2, 4, 7, 9, 12, 14, 16, 19, 21, 24)
        val turn = 1 + tier % 3
        val phrase = List(4) { key + 12 + scale[(tier + it * turn) % 8] } + (key + 24)
        fun chord(vararg steps: Int) = steps.map { key + it }
        return make(hit + 2.7, if (birth == OlenaBirth.Stars) 2.8 else 1.6) {
            when (birth) {
                // Forja: o martelo quica na bigorna antes de assentar, como ferreiro faz, e a peça canta quando esfria.
                OlenaBirth.Forge -> {
                    beats.forEachIndexed { i, at ->
                        strike(at, midi(key + 24 + intArrayOf(0, 4, 7)[i]), .34 + i * .1, Anvil, .12, .35)
                        strike(at, 120.0 + i * 12, .5, Drum, 1.2); strike(at, 300.0, .3, Rock, .3)
                        if (i < 2) listOf(.11, .19, .245).forEachIndexed { n, d -> strike(at + d, midi(key + 31), .11 / (n + 1), Anvil, .1, .35) }
                        crackle(at + .02, .3, 8, 2600.0, 6000.0, .05, Chain, 110 + i)
                    }
                    // A têmpera: borbulhas que sobem, e não um chiado.
                    val random = Random(tier)
                    repeat(26) { n -> val at = hit + .14 + .62 * (n / 26.0).pow(1.3); strike(at, 500.0 + 60 * n + 300 * random.nextDouble(), .11 * (1 - n / 30.0), Hoof, .5, .3) }
                    phrase.forEachIndexed { i, n -> strike(hit + .42 + i * .13, midi(n), .2, Anvil, .5, .45); strike(hit + .42 + i * .13, midi(n - 12), .3, Marimba, 1.0) }
                }
                // Gema: a pedra estala por dentro, as duas cascas caem no chão e o cristal soa como borda de taça.
                OlenaBirth.Geode -> {
                    beats.forEachIndexed { i, at -> strike(at, 260.0 - i * 34, .55 + i * .12, Rock, .15, .3); crackle(at, .16 + i * .05, 9 + i * 5, 700.0, 2600.0, .24, Rock, 120 + i, .3) }
                    strike(hit, 66.0, .8, Drum, 2.0, .4); strike(hit, 170.0, .8, Rock, .3, .4)
                    crackle(hit, .35, 20, 500.0, 2200.0, .26, Rock, 126, .35)
                    strike(hit + .5, 210.0, .3, Rock, .5); strike(hit + .57, 245.0, .24, Rock, .5)
                    chord(12, 19, 24, 28).forEachIndexed { i, n -> hold(hit + .04 + i * .07, 1.9, midi(n), .05, .35, 1.1, .16, .6) }
                    phrase.forEachIndexed { i, n -> strike(hit + .3 + i * .12, midi(n + 12), .22, Glass, .2, .55) }
                }
                // Flor: cada pétala é uma corda, e gotas de orvalho escorrem no fim.
                OlenaBirth.Bloom -> {
                    beats.forEachIndexed { i, at -> string(at, midi(key + scale[i]), .4, .994, .35, 130 + i); string(at + .055, midi(key + scale[i] + 12), .24, .992, .4, 140 + i) }
                    chord(0, 7, 16).forEachIndexed { i, n -> string(hit + i * .02, midi(n), .42, .998, .4, 150 + i) }
                    phrase.forEachIndexed { i, n -> strike(hit + .28 + i * .15, midi(n), .32, Marimba, .5, .4) }
                    val random = Random(tier)
                    repeat(6) { n -> strike(hit + 1.05 + n * .11 + .04 * random.nextDouble(), midi(key + 36 + scale[(n * 3 + tier) % 6]), .1, Box, .2, .5) }
                }
                // Noite: caixinha de música. Uma nota por estrela, e a linha que as liga é a própria melodia.
                OlenaBirth.Stars -> {
                    beats.forEachIndexed { i, at -> strike(at, midi(key + 12 + scale[(i * (2 + turn) + tier) % 11]), .17 + .006 * i, Box, .25, .6) }
                    chord(-12, 0, 7).forEachIndexed { i, n -> hold(.2 + i * .3, hit + 1.5 - .2 - i * .3, midi(n), .06, .9, 1.2, .3, .6) }
                    strike(hit, midi(key - 12), .4, Bell, 1.4, .6)
                    phrase.forEachIndexed { i, n -> strike(hit + .3 + i * .17, midi(n + 12), .26, Box, .2, .6); strike(hit + .3 + i * .17, midi(n), .14, Glass, .3, .6) }
                }
                // Sol: os pássaros acordam, as trompas amanhecem e o sino do dia toca.
                OlenaBirth.Sunrise -> {
                    beats.forEachIndexed { i, at -> repeat(3) { n -> bird(at + n * .1, 2500.0 + i * 300 + n * 140, .06) } }
                    chord(-12, -5, 0, 4, 7).forEachIndexed { i, n -> hold(.1 + i * .24, hit + 1.7 - .1 - i * .24, midi(n), .1, hit - .1 - i * .24, .9, .7, .45) }
                    strike(hit, midi(key), .5, Bell, .6, .5); strike(hit, 64.0, .6, Drum, 2.0)
                    phrase.forEachIndexed { i, n -> hold(hit + .3 + i * .14, if (i == phrase.lastIndex) .8 else .17, midi(n - 12), .13, .03, .12, .76, .45); strike(hit + .3 + i * .14, midi(n), .14, Bell, .3, .5) }
                }
            }
            extras(hit, extras, intArrayOf(key + 36, key + 40, key + 43, key + 48))
            trill(hit + 1.45, .3)
        }
    }

    private fun Desk.bird(at: Double, hz: Double, level: Double) {
        val start = (at * RATE).toInt()
        val size = (.075 * RATE).toInt()
        var phase = 0.0
        for (i in 0 until size) { val k = i / size.toDouble(); phase += 2 * PI * (hz + 900 * sin(PI * k * 1.4)) / RATE; put(start + i, level * sin(PI * k) * sin(phase), .5) }
    }

    /** Com "Reduzir movimento": só o começo do tema, sem a preparação que a imagem não mostra. */
    fun still(): ShortArray = make(1.8, 1.4) { intArrayOf(60, 67, 72, 76).forEachIndexed { i, n -> strike(i * .1, midi(n + 12), .4, Marimba, .5, .4) } }

    /**
     * Guardar na estante: a prateleira corre no trilho de madeira, um encaixe a cada pedaço que ela anda (por isso eles desaceleram junto
     * com ela), a trava fecha, o troféu assenta e duas notas levam tudo embora.
     */
    fun shelve(): ShortArray = make(TrophyShow.EXIT + .5, .9, .42) {
        val land = TrophyShow.EXIT_LAND.toDouble()
        val teeth = 9
        // O desenho anda 1 - (1 - t)^3: aqui é a conta inversa, quando ela passa por cada dente.
        for (i in 1 until teeth) { val at = land * (1 - (1 - i / teeth.toDouble()).pow(1 / 3.0)); strike(at, 430.0 + (i % 2) * 70, .2 + i * .02, Wood, .25, .2); strike(at + .006, 1250.0, .05, Wood, .1, .2) }
        strike(land, 205.0, .8, Wood, .5, .25); strike(land, 88.0, .5, Drum, 1.4, .2); strike(land + .035, 940.0, .3, Chain, .15, .25)
        strike(land + .1, midi(79), .3, Marimba, .5, .4); strike(land + .24, midi(72), .34, Marimba, .6, .4)
    }
}
