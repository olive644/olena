package olenastudy.app.sound

import kotlin.math.max
import kotlin.math.pow
import olenastudy.app.domain.chess.ChessTempo
import olenastudy.app.sound.Resonance.Anvil
import olenastudy.app.sound.Resonance.Bell
import olenastudy.app.sound.Resonance.Box
import olenastudy.app.sound.Resonance.Chain
import olenastudy.app.sound.Resonance.Desk
import olenastudy.app.sound.Resonance.Drum
import olenastudy.app.sound.Resonance.Glass
import olenastudy.app.sound.Resonance.Hoof
import olenastudy.app.sound.Resonance.Marimba
import olenastudy.app.sound.Resonance.Rock
import olenastudy.app.sound.Resonance.Wood
import olenastudy.app.sound.Resonance.make
import olenastudy.app.sound.Resonance.midi

/**
 * Os sons do tabuleiro, feitos dos mesmos objetos que ressoam dos troféus ([Resonance]). Cada peça é um material: o peão é madeira leve,
 * o cavalo são cascos, o bispo é bronze de sino, a torre é pedra, a dama é cristal e o rei é madeira maciça com um sino grave. Andar é
 * uma sequência de encaixes, um por casa, nunca um chiado. Os tempos vêm de [ChessTempo], os mesmos do desenho.
 */
object ChessSounds {
    /** O mesmo material segurado ou em pedaço pequeno: soa igual, mas cala logo. Sem isso, muitos toques seguidos viram um zumbido. */
    private fun List<Resonance.Mode>.short(longest: Double) = map { Resonance.Mode(it.ratio, it.gain, minOf(it.decay, longest)) }

    private val Toll = Bell.short(.45)
    private val Ting = Glass.short(.38)
    private val Shard = Glass.short(.09)
    private val Scrap = Bell.short(.07)
    private val Pinched = listOf(Wood, Hoof, Scrap, Rock, Shard, Wood).map { it.short(.035) }
    private val PinchedAt = doubleArrayOf(690.0, 590.0, 1174.0, 205.0, 1568.0, 238.0)

    /** O material da peça [type], batido com [level] e a altura multiplicada por [tone]. */
    private fun Desk.touch(type: Int, at: Double, level: Double, tone: Double = 1.0, send: Double = .14) {
        when (type) {
            1 -> strike(at, 690.0 * tone, level, Wood, .22, send)
            2 -> { strike(at, 590.0 * tone, level, Hoof, .22, send); strike(at + .017, 735.0 * tone, level * .55, Hoof, .2, send) }
            3 -> { strike(at, 470.0 * tone, level * .7, Wood, .3, send); strike(at, 1174.0 * tone, level * .16, Toll, .2, send * 2) }
            4 -> { strike(at, 205.0 * tone, level * .9, Rock, .35, send); strike(at + .006, 318.0 * tone, level * .45, Rock, .25, send) }
            5 -> { strike(at, 560.0 * tone, level * .5, Wood, .25, send); strike(at, 1568.0 * tone, level * .3, Ting, .15, send * 2) }
            else -> { strike(at, 238.0 * tone, level, Wood, .6, send); strike(at, 96.0 * tone, level * .7, Drum, 1.4, send) }
        }
    }

    /** O instante em que a peça cobre a fração [k] do caminho, na mesma curva do desenho. */
    private fun timeAt(k: Double): Double {
        var low = 0.0
        var high = 1.0
        repeat(24) { val u = (low + high) / 2; if (u * u * (3 - 2 * u) < k) low = u else high = u }
        return low
    }

    /** O pouso inteiro: o corpo da peça, o tabuleiro oco respondendo por baixo e o que é só dela. */
    private fun Desk.land(type: Int, at: Double, level: Double) {
        strike(at, if (type == 4 || type == 6) 104.0 else 148.0, level * (if (type == 4 || type == 6) .75 else .4), Drum, 1.6, .16)
        touch(type, at, level, 1.0, .2)
        when (type) {
            1 -> strike(at + .006, midi(84), level * .22, Marimba, .4, .25)
            2 -> { strike(at + .052, 540.0, level * .7, Hoof, .22, .2); strike(at + .078, 690.0, level * .5, Hoof, .2, .2) }
            3 -> { strike(at, midi(79), level * .26, Toll, .35, .4); strike(at + .165, 510.0, level * .16, Wood, .25); strike(at + .33, 530.0, level * .08, Wood, .25) }
            4 -> { strike(at, 58.0, level * .9, Drum, 2.4, .25); crackle(at + .03, .22, 7, 700.0, 1900.0, level * .16, Rock, 40, .2) }
            5 -> { strike(at + .012, midi(88), level * .2, Ting, .2, .5); strike(at + .05, midi(95), level * .12, Ting, .15, .5) }
            6 -> { strike(at, midi(48), level * .34, Bell, 1.0, .5); strike(at + .012, 180.0, level * .5, Wood, .8) }
        }
    }

    /** Um lance sem captura. A peça solta pelo dedo só pousa; no roque a torre ainda salta e pousa depois do rei. */
    fun move(tempo: ChessTempo): ShortArray {
        val hit = tempo.arrive / 1000.0
        val last = (if (tempo.castle) tempo.castleLand else tempo.arrive) / 1000.0
        return make(last + if (tempo.type == 6 || tempo.type == 3) 1.0 else .7, .5, if (tempo.dropped) .56 else .62) {
            if (!tempo.dropped) when (tempo.type) {
                1 -> if (tempo.hops == 2) touch(1, hit / 2, .55, .9)
                // As duas batidas do impulso, e o silêncio do salto.
                2 -> { touch(2, hit * .1, .4, .86); touch(2, hit * .17, .3, 1.02) }
                // Um cordão de sinos bem pequeno, uma nota por casa da diagonal.
                3 -> for (k in 1 until tempo.squares) string(timeAt(timeAt(k / tempo.squares.toDouble())) * hit, midi(67 + intArrayOf(0, 2, 5, 7, 10, 12, 14)[(k - 1) % 7]), .2, .985, .3, k)
                // A pedra gruda e solta duas vezes por casa.
                4 -> for (k in 1 until tempo.squares * 2) touch(4, timeAt(k / (tempo.squares * 2.0)) * hit, .2 + .1 * (k % 2), 1.18 + .03 * k)
                5 -> for (k in 1 until tempo.squares) strike(timeAt(k / tempo.squares.toDouble()) * hit, midi(84 + intArrayOf(0, 3, 7, 10, 12, 15, 19)[(k - 1) % 7]), .13, Ting, .15, .45)
                6 -> if (!tempo.castle) touch(6, hit * .5, .42, .9)
            }
            land(tempo.type, hit, if (tempo.dropped) .8 else .9)
            if (tempo.castle) { touch(4, tempo.castleStart / 1000.0 + .06, .25, 1.3); land(4, last, .95); strike(last + .09, midi(60), .16, Bell, .6, .5) }
        }
    }

    /** O que cada vítima vira ao estourar: farpas de madeira, ossos ocos, bronze trincado, entulho, cristal ou a coroa rolando. */
    private fun Desk.shatter(victim: Int, at: Double, air: Double) {
        fun rain(low: Double, high: Double, level: Double, modes: List<Resonance.Mode>, count: Int, send: Double = .25) {
            // O estouro, a primeira queda dos cacos, o quique e o resto que escorrega.
            crackle(at, .13, count, low, high, level, modes, 50 + victim, send)
            crackle(at + air * .82, .24, count, low * 1.1, high * 1.1, level * .62, modes, 60 + victim, send)
            crackle(at + air * 1.24, .26, count * 2 / 3, low * 1.2, high * 1.2, level * .34, modes, 70 + victim, send)
        }
        when (victim) {
            1 -> { strike(at, 410.0, .7, Wood, .12); strike(at + .004, 655.0, .5, Wood, .1); rain(620.0, 2300.0, .34, Wood, 13) }
            2 -> { strike(at, 340.0, .7, Hoof, .15); strike(at + .008, 505.0, .55, Hoof, .12); rain(480.0, 1500.0, .4, Hoof, 13) }
            3 -> { strike(at, 392.0, .42, Bell.short(.4), .12, .4); strike(at, 415.0, .34, Bell.short(.3), .12, .4); rain(900.0, 2600.0, .16, Scrap, 9, .3); rain(500.0, 1700.0, .22, Wood, 9) }
            4 -> { strike(at, 122.0, .9, Rock, .3); strike(at + .01, 187.0, .7, Rock, .25); rain(230.0, 1300.0, .5, Rock, 17) }
            5 -> { strike(at, midi(86), .4, Glass.short(.3), .06, .4); strike(at + .004, midi(91) * 1.03, .34, Glass.short(.22), .06, .4); rain(1500.0, 5200.0, .26, Shard, 18, .3) }
            else -> { strike(at, 210.0, .7, Wood, .3); strike(at, 311.0, .4, Anvil, .15, .4); rain(420.0, 1700.0, .3, Wood, 10); var t = at + air; var gap = .15; while (gap > .025) { strike(t, 1244.0, gap + .03, Anvil.short(.12), .15, .4); t += gap; gap *= .78 } }
        }
    }

    /**
     * Uma captura: o impulso, um respiro no alto, a peça de cima batendo na de baixo, o material dela rangendo enquanto é prensado e o
     * estouro, com os cacos caindo quando caem na tela. São 36 combinações de quem esmaga e quem quebra.
     */
    fun capture(tempo: ChessTempo, victim: Int): ShortArray {
        val hit = tempo.arrive / 1000.0
        val burst = tempo.burst / 1000.0
        // O tempo que os cacos ficam no ar, conforme a força para cima que quem esmagou dá a eles.
        val air = doubleArrayOf(.54, .59, .47, .42, .63, .77)[tempo.type - 1]
        return make(burst + 1.7, .8, .84) {
            if (!tempo.dropped) touch(tempo.type, hit * .13, .3, .92)
            // A queda da dama é uma espiral de cristal; o cavalo relincha com duas cordas; os outros caem em silêncio.
            if (tempo.type == 5) for (k in 0..4) strike(hit * (.42 + .11 * k), midi(96 - k * 3), .07 + .02 * k, Ting, .15, .5)
            if (tempo.type == 2) { string(hit * .3, midi(62), .16, .985, seed = 5); string(hit * .42, midi(69), .16, .985, seed = 6) }
            when (tempo.type) {
                1 -> { touch(1, hit, .8, .8); strike(hit, 120.0, .5, Drum, 1.2) }
                2 -> { touch(2, hit, .9, .82); touch(2, hit + .038, .9, .74); strike(hit + .038, 92.0, .7, Drum, 1.3) }
                // A lâmina: metal fino raspando curto e o golpe.
                3 -> { strike(hit, 1510.0, .3, Anvil, .1, .4); strike(hit, 2263.0, .2, Anvil, .08, .4); strike(hit, 130.0, .5, Drum, 1.2) }
                4 -> { touch(4, hit, 1.0, .72); strike(hit, 54.0, 1.0, Drum, 2.4, .3) }
                5 -> { strike(hit, midi(76), .3, Ting, .2, .5); touch(5, hit, .8, .8); strike(hit, 100.0, .6, Drum, 1.4) }
                6 -> { touch(6, hit, 1.0, .8); strike(hit, midi(41), .4, Bell.short(.4), 1.2, .4) }
            }
            // O aperto: o material da vítima estala cada vez mais depressa e mais agudo até ceder.
            var at = hit + .016
            var gap = (burst - hit) * .24
            var n = 0
            while (at < burst - .004 && n < 14) {
                val k = (at - hit) / (burst - hit)
                strike(at, PinchedAt[victim - 1] * (1.1 + .7 * k), (.16 + .22 * k) * (if (victim == 3 || victim == 5) .5 else 1.0), Pinched[victim - 1], .2, .1)
                at += gap; gap = max(.007, gap * .74); n++
            }
            // O tabuleiro leva a batida: grave e curto, mais fundo nas peças pesadas.
            val weight = doubleArrayOf(.6, .85, .65, 1.25, .9, 1.15)[tempo.type - 1]
            strike(burst, 78.0 - 16.0 * (weight - .6), .95 * weight, Drum, 2.0, .3)
            strike(burst + .003, 141.0, .5 * weight, Wood, .9)
            shatter(victim, burst, air)
            if (tempo.type == 6) strike(burst, midi(36), .4, Bell.short(.45), 1.5, .5)
        }
    }

    /** A peça na mão passando por uma casa possível. [step] conta as casas e faz a sequência caminhar em vez de repetir. */
    fun catch(type: Int, step: Int): ShortArray = make(.3, .2, .3) {
        val tone = 2.0.pow(intArrayOf(0, 2, 5, 7)[step % CATCHES] / 12.0)
        when (type) {
            3 -> { touch(3, .0, .3, tone); string(.0, midi(67) * tone, .3, .97, .2, step + 1) }
            5 -> { touch(5, .0, .4, tone); strike(.03, 2093.0 * tone, .1, Ting, .12, .3) }
            4 -> { touch(4, .0, .5, 1.1 * tone); touch(4, .034, .3, 1.3 * tone) }
            else -> touch(type, .0, .5, 1.05 * tone)
        }
    }

    const val CATCHES = 4

    /** A peça volta para casa como num elástico: a corda puxada, solta, e o pouso com um tremidinho. */
    fun back(type: Int): ShortArray = make(.8, .3, .42) {
        string(.0, midi(50), .5, .95, .15, 3); string(.07, midi(57), .4, .95, .15, 4)
        touch(type, .25, .6); touch(type, .34, .24, 1.06); touch(type, .41, .12, 1.1)
    }

    /** Peça sem lance: ela bate nos dois lados da própria casa, presa. */
    fun blocked(): ShortArray = make(.45, .2, .4) {
        listOf(.0 to .6, .07 to .5, .16 to .3).forEachIndexed { i, (at, level) -> strike(at, if (i % 2 == 0) 268.0 else 226.0, level, Wood, 1.3, .1); strike(at, 131.0, level * .5, Drum, 1.8, .1) }
    }

    /** Xeque: a espada sai da bainha em dois tinidos e o sino do castelo responde. */
    fun check(): ShortArray = make(1.3, 1.1, .6) {
        strike(.0, 1318.0, .24, Anvil, .1, .4); strike(.075, 1760.0, .3, Anvil, .1, .4)
        strike(.15, midi(67), .3, Bell, .4, .5); strike(.15, midi(74), .22, Bell, .3, .5)
        strike(.15, 98.0, .4, Drum, 1.6, .3)
    }

    /** Vitória: o rei roxo tomba, o galope vem chegando e a trompa abre o acorde com os sinos por cima. */
    fun victory(): ShortArray = make(3.6, 1.7, .8) {
        strike(.0, 205.0, .7, Wood, .5); strike(.0, 72.0, .6, Drum, 2.0)
        for (k in 0..3) { val at = .24 + k * .2; val up = .4 + k * .14; strike(at, 560.0 + 30 * k, up, Hoof, .22); strike(at + .055, 690.0 + 30 * k, up * .75, Hoof, .2); strike(at + .11, 610.0 + 30 * k, up * .6, Hoof, .2) }
        listOf(.24 to 55, .64 to 60, .84 to 64).forEach { (at, n) -> hold(at, .22, midi(n), .13, .04, .12, .72, .5) }
        listOf(48, 60, 64, 67).forEach { hold(1.06, 1.5, midi(it), .1, .06, .7, .7, .5) }
        strike(1.06, 60.0, .9, Drum, 2.2, .4); strike(1.06, midi(72), .4, Bell, .4, .6)
        listOf(76, 79, 84, 88, 91).forEachIndexed { i, n -> strike(1.26 + i * .11, midi(n), .2, Bell, .25, .6); string(1.26 + i * .11, midi(n - 12), .22, .996, seed = 20 + i) }
        crackle(1.9, .9, 14, 1500.0, 4200.0, .07, Glass, 9, .5)
    }

    /** Derrota: o seu rei balança na casa, cada vez mais depressa, tomba, rola um pouco e a harpa desce sem drama. */
    fun defeat(): ShortArray = make(3.2, 1.4, .66) {
        listOf(.0, .26, .46, .61, .72, .8, .855).forEachIndexed { i, at -> strike(at, if (i % 2 == 0) 236.0 else 214.0, .3 + .03 * i, Wood, .8) }
        strike(.98, 168.0, .9, Wood, .7); strike(.98, 82.0, .8, Drum, 2.0, .3); strike(.98, midi(43), .26, Bell, 1.2, .6)
        listOf(1.13, 1.24, 1.32, 1.38).forEachIndexed { i, at -> strike(at, 250.0 + 14 * i, .3 - .06 * i, Wood, .6) }
        listOf(67, 63, 60, 55).forEachIndexed { i, n -> string(1.5 + i * .24, midi(n), .4 - .04 * i, .996, .45, 30 + i) }
    }

    /** Empate: os dois reis se cumprimentam, uma batida de cada lado, e um acorde aberto que não toma partido. */
    fun draw(): ShortArray = make(2.2, 1.3, .6) {
        strike(.0, 238.0, .6, Wood, .5); strike(.22, 282.0, .6, Wood, .5); strike(.42, 238.0, .4, Wood, .4); strike(.43, 282.0, .4, Wood, .4)
        listOf(57, 64, 69, 76).forEachIndexed { i, n -> string(.62 + i * .06, midi(n), .32, .996, .45, 40 + i) }
        strike(.62, midi(69), .16, Box, .5, .5); strike(1.1, 1760.0, .05, Chain, .2, .3)
    }
}
