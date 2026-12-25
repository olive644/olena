package olenastudy.app.sound

import kotlin.random.Random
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
 * Os sons do onboarding. Cada resposta soa como o objeto dela (o sino da faculdade, os dados, o lápis) e, por cima, entra a próxima nota de
 * [Tune]: respondendo, a pessoa monta uma melodia, que toca inteira em [prepare] e só resolve em [account]. Tudo é objeto que ressoa
 * ([Resonance]), sem ruído nem chiado, e os tempos das cenas são os mesmos do desenho.
 */
object OnboardingSounds {
    /** Uma nota por resposta, na ordem das perguntas. */
    val Tune = intArrayOf(60, 64, 67, 69, 67, 72, 71, 67, 69, 72, 76, 74, 72, 74, 79)
    private val Five = intArrayOf(0, 2, 4, 7, 9)
    private fun five(n: Int, base: Int = 72) = base + Five[n.mod(5)] + 12 * (n.mod(10) / 5)

    private fun Desk.run(notes: IntArray, step: Double, level: Double, modes: List<Resonance.Mode>, at: Double = 0.0, soft: Double = .5) =
        notes.forEachIndexed { i, n -> strike(at + i * step, midi(n), level, modes, soft, .3) }
    private fun Desk.pluck(notes: IntArray, step: Double, level: Double, at: Double = 0.0, damp: Double = .995) =
        notes.forEachIndexed { i, n -> string(at + i * step, midi(n), level, damp, seed = 3 + i) }
    private fun Desk.keys(count: Int, seed: Int) { val r = Random(seed); var at = 0.0; repeat(count) { strike(at, 900.0 + 500 * r.nextDouble(), .34, Hoof, .2); at += .045 + .04 * r.nextDouble() } }
    private fun Desk.dice(seed: Int) { val r = Random(seed); var at = 0.0; var gap = .035; repeat(8) { strike(at, 620.0 + 520 * r.nextDouble(), .5 - it * .04, Wood, .25); at += gap; gap *= 1.24 } }
    private fun Desk.latch() { strike(0.0, 1250.0, .3, Chain, .15); strike(.07, 340.0, .5, Wood, .4) }
    private fun Desk.clock(ticks: Int) { repeat(ticks * 2) { strike(it * .09, if (it % 2 == 0) 1050.0 else 790.0, .4, Wood, .2) }; strike(ticks * .18, midi(84), .16, Bell, .3, .4) }
    private fun Desk.fire(size: Int) { strike(0.0, 74.0 + 6 * size, .5, Drum, 2.0); crackle(0.0, .5 + .12 * size, 8 + 6 * size, 520.0, 2300.0, .32, Wood, 40 + size); listOf(48, 55, 60, 64).take(size).forEachIndexed { i, n -> hold(.04 + i * .05, .8, midi(n), .07, .12, .4, .5) } }

    private val Voices: Map<String, Desk.() -> Unit> = mapOf(
        // Quem a pessoa é: o mesmo intervalo aberto, em três alturas.
        "Female" to { run(intArrayOf(72, 79), .07, .4, Box) }, "Male" to { run(intArrayOf(74, 81), .07, .4, Box) }, "NonBinary" to { run(intArrayOf(76, 83), .07, .4, Box) }, "Private" to { latch() },
        "Ensino médio" to { strike(0.0, 210.0, .5, Wood, .8); strike(.09, 1150.0, .3, Chain, .15); strike(.15, 1420.0, .3, Chain, .15) },
        "Ensino superior" to { strike(0.0, midi(67), .34, Bell, .4, .5); pluck(intArrayOf(60, 67, 72), .05, .3, .08) },
        "Estudo por conta própria" to { repeat(6) { strike(it * .05, 88.0 + it * 14, .22 + it * .06, Drum, 1.4) }; pluck(intArrayOf(67, 74, 79, 86), .035, .34, .3) },
        "Ensino fundamental" to { listOf(0.0, .07, .12, .22).forEachIndexed { i, d -> strike(d, 980.0 + i * 130, .32, Wood, .2) } },
        "Bacharelado Internacional" to { run(intArrayOf(79, 86, 91), .1, .3, Glass) },
        "grades" to { strike(0.0, 360.0, .5, Wood, .5); run(intArrayOf(88, 91, 96), .07, .3, Box, .07) },
        "college" to { strike(0.0, midi(60), .44, Bell, .5, .5); strike(.24, midi(67), .34, Bell, .5, .5) },
        "speed" to { pluck(IntArray(9) { 98 - it * 4 }, .02, .3, damp = .985); strike(.2, 84.0, .7, Drum, 1.6); crackle(.2, .3, 12, 1800.0, 4200.0, .16, Glass, 9) },
        "delay" to { repeat(10) { strike(it * .042, if (it % 2 == 0) 1568.0 else 1865.0, .26, Bell.drop(3), .15) }; strike(.45, 300.0, .6, Wood, .5) },
        "Visual" to { strike(0.0, midi(84), .34, Glass, .3); strike(.13, midi(91), .28, Glass, .3) },
        "Ouvindo e conversando" to { pluck(intArrayOf(48, 55, 64, 67), .03, .4) },
        "Lendo e escrevendo" to { listOf(0.0, .05, .09, .16, .2, .31).forEachIndexed { i, d -> strike(d, 1050.0 + 170 * (i % 3), if (i == 5) .5 else .28, Wood, .15) } },
        "Praticando" to { strike(0.0, 290.0, .42, Anvil, .4); strike(.17, 365.0, .36, Anvil, .4) },
        "3" to { fire(1) }, "7" to { fire(2) }, "14" to { fire(3) }, "30" to { fire(4) },
        "Idiomas" to { run(intArrayOf(72, 77), .08, .4, Marimba); run(intArrayOf(79, 76), .08, .36, Box, .22) },
        "Português" to { strike(0.0, 118.0, .6, Drum, 1.0); listOf(.09, .16, .32).forEach { strike(it, 2300.0, .18, Chain, .1) }; strike(.24, 172.0, .5, Drum, .8) },
        "Matemática" to { repeat(5) { strike(it * .052, 480.0 * Math.pow(1.17, it.toDouble()), .46, Wood, .3) } },
        "Química" to { val r = Random(5); repeat(8) { val n = 74 + it * 2 + r.nextInt(3); strike(it * .05, midi(n), .26, Marimba, .9); strike(it * .05 + .018, midi(n + 3), .2, Marimba, .9) } },
        "Biologia" to { pluck(intArrayOf(91, 88, 84, 81, 79), .075, .26, damp = .992); strike(.4, 420.0, .16, Wood, .8) },
        "Ciências" to { run(intArrayOf(72, 79, 86, 79), .11, .26, Glass) },
        "História e geografia" to { strike(0.0, 150.0, .5, Rock, .6); strike(.05, 232.0, .34, Rock, .5); strike(.12, midi(48), .36, Bell, .9, .5) },
        "Programação" to { keys(6, 1); run(intArrayOf(84, 91), .06, .26, Box, .36) },
        "Ainda estou descobrindo" to { dice(4) },
        "Inglês" to { run(intArrayOf(76, 72, 74, 67), .12, .28, Bell, soft = .35) },
        "Espanhol" to { pluck(intArrayOf(52, 59, 64, 68, 71, 76), .017, .3, damp = .993); listOf(.22, .27, .32, .42).forEach { strike(it, 1180.0, .36, Hoof, .2) } },
        "Japonês" to { pluck(intArrayOf(74, 75, 79, 81), .085, .4, damp = .994) },
        "Chinês" to { strike(0.0, 104.0, .5, Anvil, 2.6, .5); pluck(intArrayOf(74, 76, 79, 86), .07, .28, .1) },
        "Não é meu foco agora" to { latch() }, "Agora não" to { latch() },
        "Criar uma rotina" to { repeat(4) { strike(it * .085, if (it == 0) 900.0 else 680.0, .42, Wood, .3) } },
        "Revisar para provas" to { listOf(0.0, .14).forEach { strike(it, 1100.0, .3, Wood, .2); strike(it + .045, midi(83), .3, Box, .3) } },
        "Aprender algo novo" to { latch(); run(intArrayOf(79, 84, 91), .06, .3, Glass, .12) },
        "Praticar com minha turma" to { run(intArrayOf(60, 64, 67, 72), .035, .36, Marimba) },
        "Passo a passo" to { listOf(60, 62, 64, 67, 69).forEachIndexed { i, n -> strike(i * .085, 260.0 + 45 * i, .3, Wood, .4); strike(i * .085, midi(n + 12), .24, Marimba) } },
        "Visão geral primeiro" to { pluck(intArrayOf(48, 55, 62, 67, 74, 79, 86), .032, .3) },
        "Foco contínuo" to { string(0.0, midi(45), .6, .97); strike(.17, 230.0, .8, Wood, .5); strike(.17, 96.0, .4, Drum, 1.0) },
        "Alternar estudo e pausas" to { strike(0.0, midi(88), .3, Glass, .2); strike(.09, midi(93), .22, Glass, .2); strike(.24, 330.0, .3, Wood, .7) },
        "Python" to { pluck(intArrayOf(64, 65, 67, 65, 69), .06, .36, damp = .99) }, "JavaScript" to { keys(4, 2); run(intArrayOf(79, 86), .05, .3, Box, .24) }, "HTML e CSS" to { repeat(3) { strike(it * .09, 420.0 - it * 60, .5, Wood, .4) }; strike(.27, midi(84), .26, Box) },
        "5 minutos" to { clock(1) }, "15 minutos" to { clock(2) }, "30 minutos" to { clock(3) }, "Prefiro decidir a cada dia" to { dice(8) },
    )
    internal val voices: Set<String> get() = Voices.keys

    /** A resposta [id], a de número [place] do caminho. Um ano escolar, que não tem objeto só dele, bate na madeira com a altura do ano. */
    fun answer(id: String, place: Int): ShortArray = make(1.5, .9, .6) {
        val voice = Voices[id]
        if (voice != null) voice() else { val year = id.firstOrNull { it.isDigit() }?.digitToInt() ?: 1; strike(0.0, 330.0, .5, Wood, .4); run(IntArray(year.coerceAtMost(5)) { five(it) }, .055, .26, Box, .05) }
        val note = Tune[place.coerceIn(Tune.indices)]
        strike(.3, midi(note + 12), .3, Marimba, .6, .4); string(.3, midi(note), .22, .996)
    }

    /** O balão que abre: dois toques de madeira afinada. [line] sobe de frase em frase. */
    fun line(line: Int): ShortArray = make(.7, .6, .34) { strike(0.0, 520.0, .4, Hoof, .4); run(intArrayOf(five(line, 67), five(line + 2, 67)), .07, .4, Marimba, .02, .8) }

    /** O oi da Olena: harpa e o "prrrp" dela. */
    fun hello(): ShortArray = make(1.7, 1.2, .55) { pluck(intArrayOf(60, 67, 72, 76), .07, .34, .05); trill(.42, .16) }

    /** Uma letra digitada: a ponta do lápis e a nota da vez. O nome vira uma musiquinha. */
    fun letter(n: Int): ShortArray = make(.5, .5, .36) { strike(0.0, 1240.0, .3, Wood, .15); strike(.004, midi(five(n)), .34, Box, .4) }

    fun button(): ShortArray = make(.8, .7, .46) { strike(0.0, 400.0, .5, Wood, .5); run(intArrayOf(67, 72), .06, .34, Marimba, .02) }
    fun back(): ShortArray = make(.7, .6, .36) { strike(0.0, 300.0, .5, Wood, .6); run(intArrayOf(72, 67), .06, .26, Marimba, .02, .9) }

    /** Um toque na Olena: cada graça tem o seu miado baixinho. */
    fun poke(kind: Int): ShortArray = make(.9, .6, .42) { trill(.02, .2); if (kind % 3 == 1) run(intArrayOf(79, 76, 79), .1, .2, Marimba, .1); if (kind % 3 == 2) { string(0.0, midi(60), .3, .98); strike(.4, 130.0, .5, Drum, 1.0) } }

    /** Uma peça do personagem. [part]: 0 pele, 1 cabelo, 2 expressão, 3 roupa, 4 acessório. [index] escolhe a nota. */
    fun avatar(part: Int, index: Int): ShortArray = make(.9, .7, .44) {
        val n = five(index, 67)
        when (part) {
            0 -> { strike(0.0, midi(n), .5, Marimba, 1.2); strike(.05, midi(n + 7), .2, Marimba, 1.2) }
            1 -> pluck(intArrayOf(n + 12, n + 7, n + 4, n), .028, .36, damp = .99)
            2 -> { strike(0.0, 700.0, .3, Hoof, .3); strike(.05, midi(n), .3, Box); strike(.13, midi(n + 4), .3, Box) }
            3 -> { strike(0.0, 950.0, .34, Chain, .15); strike(.08, 280.0, .5, Wood, .6); strike(.08, midi(n), .26, Marimba) }
            else -> run(intArrayOf(n + 12, n + 16, n + 19), .05, .26, Glass, soft = .2)
        }
    }

    /** "Prazer em te conhecer": pulos que chegam perto, letras batendo no lugar, o pouso e a dança. [hop] é o passo e [land] o pouso. */
    fun greet(hop: Double, land: Double, letters: Int): ShortArray = make(land + 3.7, 1.1, .68) {
        repeat(12) { strike(.16 + it * .04, 820.0 + 40 * (it % 4), .13, Wood, .2) }; repeat(9) { strike(.56 + it * .04, 900.0 + 40 * (it % 4), .13, Wood, .2) }
        var at = hop; var n = 0
        while (at < land - .05) { strike(at, 120.0, .16 + .14 * n, Drum, 1.2); strike(at, midi(intArrayOf(60, 64, 67, 72)[n % 4]), .2 + .1 * n, Marimba, .8); at += hop; n++ }
        strike(land, 72.0, .9, Drum, 2.0); pluck(intArrayOf(48, 55, 60, 64, 67, 72), .02, .32, land)
        repeat(letters.coerceIn(1, 14)) { strike(land + it * .06, midi(five(it)), .24, Box, .3, .4) }
        trill(land + .5, .13)
        // A dança: baixo no tempo do balanço dela e a resposta fora do tempo.
        repeat(9) { b -> val t = land + .6 + b * .3; if (b % 2 == 0) strike(t, midi(if (b % 4 == 0) 48 else 55), .34, Marimba, 1.4) else { strike(t, 980.0, .16, Hoof, .2); strike(t, midi(intArrayOf(72, 76, 79, 76)[b / 2 % 4]), .2, Marimba) } }
    }

    /** A tocha: acende, crepita, o coração dela dispara e, por baixo, a promessa em quintas. */
    fun torch(): ShortArray = make(5.2, 1.4, .66) {
        strike(.05, 82.0, .7, Drum, 2.0); crackle(.05, .5, 20, 480.0, 2100.0, .34, Wood, 51); crackle(.5, 4.4, 46, 700.0, 2600.0, .2, Wood, 52)
        var at = .7; var gap = .66
        while (at < 4.4) { strike(at, 96.0, .46, Drum, 1.8); strike(at + .13, 84.0, .3, Drum, 1.8); at += gap; gap = (gap * .93).coerceAtLeast(.4) }
        listOf(48, 55, 60, 67, 72).forEachIndexed { i, n -> hold(1.7 + i * .22, 3.2 - i * .22, midi(n), .085, .3, .8, .6) }
        run(intArrayOf(67, 72, 76, 79), .16, .24, Marimba, 2.6)
    }

    /** O aviso das 18h: o celular tremendo em cima da mesa, duas notas e a Olena se assustando. */
    fun notify(at: Double): ShortArray = make(at + 1.7, .9, .56) {
        repeat(15) { strike(at + it * .037, if (it % 2 == 0) 168.0 else 194.0, .34 * (1 - it / 20.0), Hoof, .5); strike(at + it * .037, 1500.0, .05, Chain, .1) }
        strike(at + .02, midi(79), .4, Marimba, .5, .4); strike(at + .17, midi(84), .44, Marimba, .5, .4); trill(at + .5, .13)
    }

    /** Três pessoas chegando: três batidas, três alturas, e o acorde das três juntas. */
    fun school(): ShortArray = make(1.7, 1.1, .5) { listOf(60, 67, 76).forEachIndexed { i, n -> val t = .1 + i * .12; strike(t, 480.0 + 90 * i, .3, Hoof, .4); strike(t, midi(n), .4, Marimba, .8) }; pluck(intArrayOf(60, 67, 76), .012, .26, .62) }

    /** A escola achada: a porta de madeira e o sino da entrada. */
    fun found(place: Int): ShortArray = make(1.6, 1.0, .58) { strike(0.0, 200.0, .5, Wood, .8); strike(.1, midi(79), .28, Bell, .3, .4); strike(.22, midi(79), .22, Bell, .3, .4); strike(.36, midi(Tune[place] + 12), .28, Marimba) }

    /** Montando o espaço: a melodia das respostas inteira, uma batida grave por ilha e um carimbo por escolha que fica pronta. */
    fun prepare(seconds: Double, isle: Double, isles: Int, picks: Int): ShortArray = make(seconds + 1.9, 1.5, .7) {
        val step = seconds / (Tune.size + 1)
        Tune.forEachIndexed { i, n -> val t = .1 + i * step; val k = .2 + .012 * i; strike(t, midi(n + 12), k, Box, .4, .4); string(t, midi(n), k, .996); if (i > 6) strike(t + step / 2, midi(n + 7), .1, Marimba) }
        repeat(isles) { strike(it * isle, 92.0, .4, Drum, 1.8); strike(it * isle, midi(intArrayOf(48, 53, 45, 50, 53, 55)[it % 6]), .34, Marimba, 1.6) }
        repeat(picks) { strike(seconds * (it + 1) / picks, 250.0 + 30 * it, .5, Wood, .5) }
        strike(seconds, 70.0, .7, Drum, 2.0); pluck(intArrayOf(43, 55, 62, 67, 71, 74), .025, .32, seconds); run(intArrayOf(83, 86, 91), .07, .2, Glass, seconds + .12)
    }

    /** Criar conta: ela sobe na ponta dos pés, espia, salta para o cartão, apoia as patas e a melodia enfim resolve. */
    fun account(): ShortArray = make(4.6, 1.6, .62) {
        listOf(55, 57, 59).forEachIndexed { i, n -> string(.55 + i * .14, midi(n), .3, .98); strike(.55 + i * .14, 640.0, .12, Hoof, .5) }
        pluck(intArrayOf(60, 67, 72, 79), .035, .3, 1.86); strike(2.1, 420.0, .4, Hoof, .4); strike(2.18, 470.0, .4, Hoof, .4)
        listOf(48, 55, 60, 64, 67).forEach { hold(2.2, 1.9, midi(it), .06, .25, .9, .5) }
        strike(2.2, midi(84), .34, Box, .4, .5); strike(2.2, midi(72), .3, Marimba, .8, .5); trill(2.55, .14)
    }
}
