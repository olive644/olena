package olenastudy.app.ui.onboarding

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * Os desenhos das respostas do onboarding, no mesmo papel de PaperIcons.kt: quadro de 100 x 100, luz do alto à esquerda e base grossa.
 */

private val Ink = Color(0xFF292432)
private val Sheet = Color(0xFFFFFDF6)
private val Shade = Color(0xFFF0DFBD)

private fun flat(color: Color, vararg p: Float) = Cut(3, points(*p), color)

/** Os mesmos recortes com as cores de outro papel. */
private fun List<Cut>.tint(tone: PaperTone) = map { Cut(it.tone, it.points, it.color ?: when (it.tone) { 0 -> tone.light; 1 -> tone.main; 2 -> tone.dark; else -> null }) }

/** Uma placa com a luz num canto e a sombra no outro. */
private fun slab(l: Float, t: Float, r: Float, b: Float): List<Cut> {
    val w = r - l; val h = b - t
    return listOf(Cut(1, points(l, t, r, t, r, b, l, b)), Cut(0, points(l, t, l + w * .75f, t, l, t + h * .75f)), Cut(2, points(r, b, r - w * .6f, b, r, b - h * .6f)))
}

private fun line(color: Color, ax: Float, ay: Float, bx: Float, by: Float, width: Float) =
    strip(Offset(ax, ay), Offset(bx, by), width).map { Cut(3, it.points, color) }

private fun disc(color: Color, cx: Float, cy: Float, r: Float) = Cut(3, ring(cx, cy, r, 0f).map { it.points[0] }, color)

private fun diamond(color: Color, cx: Float, cy: Float, r: Float) = flat(color, cx, cy - r, cx + r, cy, cx, cy + r, cx - r, cy)

/** Estrela de cinco pontas, cada ponta com um lado claro e um escuro. */
private fun star(cx: Float, cy: Float, r: Float): List<Cut> {
    fun at(i: Int, d: Float) = ((i * 36f - 90f) * PI.toFloat() / 180f).let { Offset(cx + cos(it) * d, cy + sin(it) * d) }
    return (0 until 5).flatMap { i ->
        val tip = at(i * 2, r)
        listOf(Cut(1, listOf(Offset(cx, cy), at(i * 2 - 1, r * .48f), tip), PaperTone.Yellow.light), Cut(1, listOf(Offset(cx, cy), tip, at(i * 2 + 1, r * .48f)), PaperTone.Yellow.dark))
    }
}

/** "O que você mais quer?" */
private val Grades by lazy {
    PaperArt(listOf(Cut(1, points(10f, 4f, 62f, 4f, 80f, 22f, 80f, 94f, 10f, 94f), Sheet), flat(Shade, 62f, 4f, 80f, 22f, 62f, 22f)) +
        listOf(20f, 36f, 52f).mapIndexed { i, y -> flat(PaperTone.Blue.light, 20f, y, if (i == 0) 52f else 68f, y, if (i == 0) 52f else 68f, y + 7f, 20f, y + 7f) } + star(66f, 68f, 31f))
}
private val College by lazy {
    PaperArt(slab(2f, 88f, 98f, 97f) + slab(9f, 79f, 91f, 88f) + listOf(17f, 43f, 69f).flatMap { x -> listOf(Cut(1, points(x, 44f, x + 14f, 44f, x + 14f, 79f, x, 79f), Sheet), flat(Shade, x + 8f, 44f, x + 14f, 44f, x + 14f, 79f, x + 8f, 79f)) } +
        listOf(Cut(2, points(9f, 34f, 91f, 34f, 91f, 45f, 9f, 45f)), Cut(0, points(50f, 3f, 3f, 34f, 50f, 34f)), Cut(1, points(50f, 3f, 97f, 34f, 50f, 34f)), diamond(PaperTone.Yellow.main, 50f, 22f, 8f)))
}
private val Bolt by lazy {
    PaperArt(listOf(Cut(1, points(40f, 1f, 74f, 1f, 58f, 36f, 86f, 36f, 32f, 99f, 45f, 58f, 16f, 58f)), Cut(0, points(40f, 1f, 60f, 1f, 32f, 58f, 16f, 58f)), Cut(2, points(86f, 36f, 32f, 99f, 42f, 66f, 60f, 48f))))
}
internal val AlarmArt by lazy {
    PaperArt(strip(Offset(28f, 82f), Offset(18f, 97f), 10f) + strip(Offset(72f, 82f), Offset(82f, 97f), 10f, 1, 2) +
        listOf(Cut(1, points(4f, 28f, 24f, 6f, 38f, 16f, 16f, 40f), PaperTone.Yellow.main), Cut(1, points(96f, 28f, 76f, 6f, 62f, 16f, 84f, 40f), PaperTone.Yellow.dark)) +
        ring(50f, 55f, 40f, 29f) + disc(Sheet, 50f, 55f, 30f) + line(Ink, 50f, 56f, 50f, 36f, 6f) + line(Ink, 49f, 56f, 65f, 64f, 6f))
}

internal val WishOptions by lazy {
    listOf(
        PickOption("grades", "Tirar notas melhores", PaperTone.Blue, Grades),
        PickOption("college", "Entrar na faculdade dos sonhos", PaperTone.Purple, College),
        PickOption("speed", "Aprender em menos tempo", PaperTone.Yellow, Bolt),
        PickOption("delay", "Parar de deixar para depois", PaperTone.Coral, AlarmArt),
    )
}

/** "Como você prefere aprender?" */
private val Eye by lazy {
    PaperArt(listOf(Cut(0, points(1f, 50f, 25f, 25f, 50f, 16f, 50f, 50f)), Cut(1, points(50f, 16f, 75f, 25f, 99f, 50f, 50f, 50f)), Cut(1, points(1f, 50f, 25f, 75f, 50f, 84f, 50f, 50f)), Cut(2, points(99f, 50f, 75f, 75f, 50f, 84f, 50f, 50f)),
        flat(Sheet, 15f, 50f, 32f, 33f, 50f, 27f, 68f, 33f, 85f, 50f, 68f, 67f, 50f, 73f, 32f, 67f)) + ring(50f, 50f, 20f, 0f).map { Cut(3, it.points, if (it.tone == 0) PaperTone.Yellow.light else if (it.tone == 1) PaperTone.Yellow.main else PaperTone.Yellow.dark) } +
        flat(Ink, 50f, 34f, 57f, 48f, 50f, 66f, 43f, 48f) + diamond(Sheet, 45f, 42f, 4f))
}
private val Headphones by lazy {
    PaperArt(ring(50f, 50f, 45f, 33f, 4, 8, turn = 0f) + slab(3f, 48f, 24f, 90f) + slab(76f, 48f, 97f, 90f) +
        listOf(Cut(1, points(24f, 52f, 33f, 56f, 33f, 82f, 24f, 86f), PaperTone.Yellow.main), Cut(1, points(76f, 52f, 67f, 56f, 67f, 82f, 76f, 86f), PaperTone.Yellow.dark)))
}
private val Dumbbell by lazy {
    PaperArt((listOf(Cut(1, points(26f, 43f, 74f, 43f, 74f, 57f, 26f, 57f), Shade), flat(Sheet, 26f, 43f, 74f, 43f, 74f, 49f, 26f, 49f)) + slab(2f, 34f, 14f, 66f) + slab(86f, 34f, 98f, 66f) + slab(14f, 20f, 32f, 80f) + slab(68f, 20f, 86f, 80f)).turned(-32f))
}

internal val LearnOptions by lazy {
    listOf(PickOption("Visual", "Vendo", PaperTone.Purple, Eye), PickOption("Ouvindo e conversando", "Ouvindo e conversando", PaperTone.Teal, Headphones),
        PickOption("Lendo e escrevendo", "Lendo e escrevendo", PaperTone.Orange, Pencil), PickOption("Praticando", "Praticando", PaperTone.Pink, Dumbbell))
}

/** As disciplinas. */
internal val Talk by lazy {
    PaperArt(listOf(Cut(1, points(40f, 46f, 95f, 42f, 98f, 82f, 88f, 85f, 87f, 98f, 72f, 86f, 42f, 86f), PaperTone.Yellow.main), flat(PaperTone.Yellow.dark, 98f, 82f, 88f, 85f, 87f, 98f, 72f, 86f, 60f, 86f, 97f, 62f),
        Cut(1, points(8f, 10f, 72f, 5f, 80f, 13f, 78f, 54f, 70f, 61f, 40f, 62f, 22f, 80f, 22f, 62f, 9f, 60f, 3f, 52f)), Cut(0, points(8f, 10f, 60f, 6f, 4f, 48f)), Cut(2, points(78f, 54f, 70f, 61f, 40f, 62f, 79f, 32f)),
        flat(Sheet, 17f, 24f, 65f, 21f, 65f, 28f, 17f, 31f), flat(Sheet, 17f, 40f, 52f, 38f, 52f, 45f, 17f, 47f)))
}
internal val Sums by lazy {
    PaperArt(slab(4f, 4f, 48f, 48f) + slab(52f, 4f, 96f, 48f).tint(PaperTone.Yellow) + slab(4f, 52f, 48f, 96f).tint(PaperTone.Coral) + slab(52f, 52f, 96f, 96f).tint(PaperTone.Teal) +
        line(Sheet, 13f, 26f, 39f, 26f, 8f) + line(Sheet, 26f, 13f, 26f, 39f, 8f) + line(Sheet, 61f, 26f, 87f, 26f, 8f) + line(Sheet, 16f, 64f, 36f, 84f, 8f) + line(Sheet, 36f, 64f, 16f, 84f, 8f) + line(Sheet, 61f, 68f, 87f, 68f, 7f) + line(Sheet, 61f, 81f, 87f, 81f, 7f))
}
internal val Flask by lazy {
    PaperArt(listOf(Cut(1, points(39f, 8f, 61f, 8f, 61f, 38f, 92f, 86f, 86f, 97f, 14f, 97f, 8f, 86f, 39f, 38f), Sheet), flat(Shade, 53f, 8f, 61f, 8f, 61f, 38f, 76f, 61f, 64f, 61f, 53f, 38f),
        Cut(1, points(24f, 61f, 76f, 61f, 92f, 86f, 86f, 97f, 14f, 97f, 8f, 86f)), Cut(0, points(24f, 61f, 56f, 61f, 11f, 92f, 8f, 86f)), Cut(2, points(92f, 86f, 86f, 97f, 44f, 97f, 80f, 68f)),
        Cut(1, points(33f, 2f, 67f, 2f, 67f, 11f, 33f, 11f), PaperTone.Yellow.main), diamond(Sheet, 40f, 80f, 7f), diamond(Sheet, 58f, 73f, 5f), diamond(Sheet, 62f, 87f, 4f)))
}
internal val Leaf by lazy {
    PaperArt((listOf(Cut(0, points(50f, 0f, 20f, 24f, 13f, 52f, 26f, 76f, 50f, 88f)), Cut(2, points(50f, 0f, 80f, 24f, 87f, 52f, 74f, 76f, 50f, 88f)), Cut(1, points(50f, 0f, 80f, 24f, 50f, 46f)), Cut(1, points(26f, 76f, 50f, 88f, 50f, 58f))) +
        line(Sheet, 50f, 16f, 50f, 100f, 6f) + line(Sheet, 50f, 48f, 29f, 32f, 5f) + line(Sheet, 50f, 48f, 71f, 32f, 5f) + line(Sheet, 50f, 70f, 31f, 57f, 5f) + line(Sheet, 50f, 70f, 69f, 57f, 5f)).turned(32f))
}
internal val Planet by lazy {
    PaperArt(strip(Offset(0f, 70f), Offset(100f, 30f), 13f).tint(PaperTone.Yellow) + ring(50f, 50f, 34f, 0f) + strip(Offset(12f, 65.2f), Offset(88f, 34.8f), 9f).map { Cut(3, it.points, if (it.tone == 0) PaperTone.Yellow.light else PaperTone.Yellow.main) } +
        diamond(PaperTone.Yellow.main, 88f, 80f, 7f) + diamond(PaperTone.Yellow.main, 12f, 18f, 6f))
}
private val Column by lazy {
    PaperArt(listOf(Cut(1, points(24f, 18f, 76f, 18f, 76f, 82f, 24f, 82f), Sheet)) + listOf(32f, 47f, 62f).map { flat(Shade, it, 24f, it + 7f, 24f, it + 7f, 78f, it, 78f) } + slab(12f, 5f, 88f, 20f) + slab(6f, 82f, 94f, 96f))
}
internal val Monitor by lazy {
    PaperArt(listOf(Cut(2, points(40f, 72f, 60f, 72f, 65f, 90f, 35f, 90f))) + slab(22f, 88f, 78f, 97f) + slab(2f, 6f, 98f, 76f) + flat(PaperTone.Indigo.depth, 10f, 14f, 90f, 14f, 90f, 68f, 10f, 68f) +
        line(Sheet, 34f, 27f, 19f, 41f, 7f) + line(Sheet, 19f, 41f, 34f, 55f, 7f) + line(PaperTone.Yellow.main, 55f, 24f, 45f, 58f, 7f) + line(Sheet, 66f, 27f, 81f, 41f, 7f) + line(Sheet, 81f, 41f, 66f, 55f, 7f))
}
internal val Compass by lazy {
    PaperArt(ring(50f, 50f, 47f, 35f) + (listOf(disc(Sheet, 50f, 50f, 36f), flat(PaperTone.Coral.main, 50f, 18f, 60f, 50f, 40f, 50f), flat(PaperTone.Coral.dark, 50f, 18f, 60f, 50f, 50f, 50f), flat(PaperTone.Blue.main, 50f, 82f, 60f, 50f, 40f, 50f), flat(PaperTone.Blue.dark, 50f, 82f, 60f, 50f, 50f, 50f), diamond(PaperTone.Yellow.main, 50f, 50f, 6f)).turned(35f)))
}

private val SubjectArt by lazy {
    mapOf("Idiomas" to (PaperTone.Pink to Talk), "Português" to (PaperTone.Coral to Book), "Matemática" to (PaperTone.Blue to Sums), "Química" to (PaperTone.Teal to Flask), "Biologia" to (PaperTone.Green to Leaf),
        "Ciências" to (PaperTone.Purple to Planet), "História e geografia" to (PaperTone.Yellow to Column), "Programação" to (PaperTone.Indigo to Monitor), "Ainda estou descobrindo" to (PaperTone.Orange to Compass))
}
internal val SubjectOptions by lazy { SubjectArt.map { (id, art) -> PickOption(id, if (id == "História e geografia") "História" else id, art.first, art.second) } }

/** As bandeiras: pano com uma dobra no meio, preso no mastro. */
private fun flagOf(vararg cuts: Cut) = PaperArt(slab(5f, 3f, 14f, 98f).tint(PaperTone.Yellow) + cuts + flat(Color(0x1F000000), 55f, 14f, 97f, 8f, 97f, 64f, 55f, 70f))
private fun cloth(from: Float, to: Float, color: Color) = Cut(1, points(14f, from, 55f, from + 6f, 97f, from, 97f, to, 55f, to + 6f, 14f, to), color)

private val Red = Color(0xFFD8343C)
private val Navy = Color(0xFF27408F)
private val English by lazy {
    flagOf(*(0 until 7).map { cloth(8f + it * 8f, 16f + it * 8f, if (it % 2 == 0) Red else Sheet) }.toTypedArray(), flat(Navy, 14f, 8f, 52f, 13.6f, 52f, 45.6f, 14f, 40f), diamond(Sheet, 23f, 18f, 4f), diamond(Sheet, 34f, 27f, 4f), diamond(Sheet, 23f, 33f, 4f), diamond(Sheet, 44f, 20f, 4f), diamond(Sheet, 44f, 37f, 4f))
}
private val Brazil by lazy { flagOf(cloth(8f, 64f, Color(0xFF1E9E57)), flat(Color(0xFFFFD21F), 55f, 19f, 89f, 38f, 55f, 65f, 21f, 38f), disc(Navy, 55f, 41f, 13f), flat(Sheet, 43f, 38f, 67f, 42f, 67f, 46f, 43f, 42f)) }
private val Spain by lazy { flagOf(cloth(8f, 22f, Red), cloth(22f, 50f, Color(0xFFFFC928)), cloth(50f, 64f, Red), flat(Red, 28f, 30f, 40f, 31.5f, 40f, 44f, 34f, 49f, 28f, 43f)) }
private val Japan by lazy { flagOf(cloth(8f, 64f, Sheet), disc(Red, 55f, 41f, 16f)) }
private val China by lazy { flagOf(cloth(8f, 64f, Red), *star(35f, 30f, 14f).map { Cut(3, it.points, Color(0xFFFFD21F)) }.toTypedArray(), diamond(Color(0xFFFFD21F), 57f, 23f, 4f), diamond(Color(0xFFFFD21F), 64f, 33f, 4f), diamond(Color(0xFFFFD21F), 62f, 45f, 4f), diamond(Color(0xFFFFD21F), 52f, 53f, 4f)) }
private val Pause by lazy { PaperArt(ring(50f, 50f, 47f, 0f) + flat(Sheet, 32f, 29f, 44f, 29f, 44f, 71f, 32f, 71f) + flat(Sheet, 56f, 29f, 68f, 29f, 68f, 71f, 56f, 71f)) }

internal val LanguageOptions by lazy {
    listOf(PickOption("Inglês", "Inglês", PaperTone.Blue, English), PickOption("Português", "Português", PaperTone.Green, Brazil), PickOption("Espanhol", "Espanhol", PaperTone.Yellow, Spain),
        PickOption("Japonês", "Japonês", PaperTone.Pink, Japan), PickOption("Chinês", "Chinês", PaperTone.Coral, China), PickOption("Não é meu foco agora", "Não é meu foco agora", PaperTone.Purple, Pause))
}

/** "Por onde você quer começar?" */
private val Calendar by lazy {
    PaperArt(slab(6f, 14f, 94f, 95f) + flat(Sheet, 13f, 37f, 87f, 37f, 87f, 88f, 13f, 88f) + slab(24f, 4f, 33f, 27f).tint(PaperTone.Yellow) + slab(67f, 4f, 76f, 27f).tint(PaperTone.Yellow) +
        listOf(27f, 50f, 73f).flatMap { x -> listOf(diamond(PaperTone.Purple.light, x, 51f, 7f), diamond(PaperTone.Purple.light, x, 73f, 7f)) } + line(PaperTone.Green.main, 41f, 72f, 49f, 81f, 8f) + line(PaperTone.Green.main, 47f, 81f, 66f, 58f, 8f))
}
private val Clipboard by lazy {
    PaperArt(slab(12f, 10f, 88f, 97f) + flat(Sheet, 21f, 23f, 79f, 23f, 79f, 88f, 21f, 88f) + slab(34f, 3f, 66f, 19f).tint(PaperTone.Yellow) +
        listOf(38f, 56f, 74f).flatMap { y -> line(PaperTone.Green.main, 28f, y, 33f, y + 5f, 5f) + line(PaperTone.Green.main, 32f, y + 5f, 41f, y - 5f, 5f) + line(PaperTone.Blue.light, 48f, y, 72f, y, 6f) })
}
private val Bulb by lazy {
    PaperArt(listOf(Cut(1, points(36f, 66f, 64f, 66f, 62f, 80f, 38f, 80f))) + ring(50f, 38f, 37f, 0f) + slab(35f, 78f, 65f, 88f).tint(PaperTone.Purple) + slab(41f, 88f, 59f, 97f).tint(PaperTone.Purple) +
        line(Sheet, 38f, 36f, 46f, 48f, 5f) + line(Sheet, 46f, 48f, 50f, 38f, 5f) + line(Sheet, 50f, 38f, 54f, 48f, 5f) + line(Sheet, 54f, 48f, 62f, 36f, 5f))
}
private val Group by lazy {
    fun person(x: Float, y: Float, k: Float) = listOf(Cut(1, points(x - 26f * k, y + 56f * k, x - 24f * k, y + 30f * k, x - 12f * k, y + 20f * k, x + 12f * k, y + 20f * k, x + 24f * k, y + 30f * k, x + 26f * k, y + 56f * k)),
        Cut(0, points(x - 26f * k, y + 56f * k, x - 24f * k, y + 30f * k, x - 12f * k, y + 20f * k, x + 4f * k, y + 20f * k)), Cut(2, points(x + 26f * k, y + 56f * k, x + 24f * k, y + 30f * k, x + 2f * k, y + 56f * k))) + ring(x, y, 17f * k, 0f)
    PaperArt(person(24f, 30f, .82f).tint(PaperTone.Yellow) + person(76f, 30f, .82f).tint(PaperTone.Pink) + person(50f, 38f, 1.02f))
}
internal val StartOptions by lazy {
    listOf(PickOption("Criar uma rotina", "Criar uma rotina", PaperTone.Purple, Calendar), PickOption("Revisar para provas", "Revisar para provas", PaperTone.Blue, Clipboard),
        PickOption("Aprender algo novo", "Aprender algo novo", PaperTone.Yellow, Bulb), PickOption("Praticar com minha turma", "Praticar com minha turma", PaperTone.Green, Group))
}

/** Organização e ritmo. */
private val Stairs by lazy { PaperArt(slab(3f, 72f, 34f, 96f) + slab(34f, 52f, 65f, 96f) + slab(65f, 32f, 96f, 96f) + slab(78f, 3f, 83f, 32f).tint(PaperTone.Purple) + Cut(1, points(83f, 3f, 99f, 10f, 83f, 18f), PaperTone.Yellow.main)) }
internal val Chart by lazy {
    PaperArt(listOf(Cut(0, points(3f, 20f, 34f, 8f, 34f, 82f, 3f, 94f)), Cut(1, points(34f, 8f, 66f, 20f, 66f, 94f, 34f, 82f)), Cut(2, points(66f, 20f, 97f, 8f, 97f, 82f, 66f, 94f))) +
        line(Sheet, 13f, 74f, 25f, 63f, 6f) + line(Sheet, 32f, 58f, 45f, 62f, 6f) + line(Sheet, 53f, 62f, 63f, 52f, 6f) +
        listOf(Cut(1, points(77f, 62f, 63f, 38f, 67f, 25f, 77f, 20f, 87f, 25f, 91f, 38f), PaperTone.Yellow.main), flat(PaperTone.Yellow.dark, 77f, 62f, 77f, 20f, 87f, 25f, 91f, 38f), diamond(Sheet, 77f, 37f, 7f)))
}
private val Target by lazy {
    PaperArt(ring(46f, 54f, 44f, 31f) + disc(Sheet, 46f, 54f, 32f) + ring(46f, 54f, 21f, 0f) + strip(Offset(46f, 54f), Offset(84f, 16f), 8f).tint(PaperTone.Yellow) +
        listOf(Cut(1, points(78f, 22f, 78f, 8f, 90f, -2f, 90f, 10f), PaperTone.Yellow.light), Cut(1, points(78f, 22f, 92f, 22f, 102f, 10f, 90f, 10f), PaperTone.Yellow.dark)))
}
internal val Cup by lazy {
    PaperArt(ring(74f, 58f, 20f, 10f, -2, 2, turn = 0f) + listOf(Cut(1, points(10f, 36f, 74f, 36f, 68f, 86f, 16f, 86f)), Cut(0, points(10f, 36f, 54f, 36f, 14f, 72f)), Cut(2, points(68f, 86f, 32f, 86f, 72f, 52f))) + slab(4f, 86f, 80f, 96f).tint(PaperTone.Yellow) +
        listOf(30f, 50f).flatMap { x -> line(PaperTone.Coral.light, x, 28f, x + 6f, 18f, 6f) + line(PaperTone.Coral.light, x + 6f, 18f, x, 9f, 6f) + line(PaperTone.Coral.light, x, 9f, x + 5f, 1f, 6f) })
}
internal val OrganizeOptions by lazy { listOf(PickOption("Passo a passo", "Passo a passo", PaperTone.Teal, Stairs), PickOption("Visão geral primeiro", "Visão geral primeiro", PaperTone.Orange, Chart)) }
internal val RhythmOptions by lazy { listOf(PickOption("Foco contínuo", "Foco contínuo", PaperTone.Purple, Target), PickOption("Alternar estudo e pausas", "Alternar estudo e pausas", PaperTone.Coral, Cup)) }

/** Programação. */
private val Python by lazy {
    fun half(tone: PaperTone) = listOf(Cut(1, points(30f, 6f, 60f, 6f, 70f, 15f, 70f, 42f, 62f, 50f, 38f, 50f, 28f, 59f, 28f, 72f, 14f, 72f, 5f, 62f, 5f, 42f, 14f, 32f, 50f, 32f, 50f, 27f, 22f, 27f, 22f, 14f), tone.main),
        flat(tone.light, 30f, 6f, 60f, 6f, 44f, 27f, 22f, 27f, 22f, 14f), flat(tone.light, 14f, 32f, 40f, 32f, 5f, 60f, 5f, 42f), diamond(Sheet, 34f, 17f, 5f))
    PaperArt(half(PaperTone.Blue) + half(PaperTone.Yellow).turned(180f))
}
private val Braces by lazy {
    fun brace(flip: Boolean) = Cut(3, points(43f, 18f, 33f, 18f, 26f, 25f, 26f, 41f, 17f, 50f, 26f, 59f, 26f, 75f, 33f, 82f, 43f, 82f, 43f, 73f, 36f, 73f, 35f, 71f, 35f, 56f, 29f, 50f, 35f, 44f, 35f, 29f, 36f, 27f, 43f, 27f).map { if (flip) Offset(100f - it.x, it.y) else it }, Ink)
    PaperArt(slab(4f, 4f, 96f, 96f) + brace(false) + brace(true))
}
private val Tags by lazy {
    PaperArt(listOf(Cut(1, points(6f, 3f, 50f, 3f, 50f, 98f, 15f, 82f)), Cut(2, points(50f, 3f, 94f, 3f, 85f, 82f, 50f, 98f)), Cut(0, points(6f, 3f, 50f, 3f, 11f, 50f))) +
        line(Sheet, 38f, 28f, 23f, 45f, 9f) + line(Sheet, 23f, 45f, 38f, 62f, 9f) + line(Sheet, 62f, 28f, 77f, 45f, 9f) + line(Sheet, 77f, 45f, 62f, 62f, 9f))
}
internal val CodeOptions by lazy {
    listOf(PickOption("Python", "Python", PaperTone.Blue, Python), PickOption("JavaScript", "JavaScript", PaperTone.Yellow, Braces), PickOption("HTML e CSS", "HTML e CSS", PaperTone.Orange, Tags), PickOption("Agora não", "Agora não", PaperTone.Green, Pause))
}

/** O relógio com a fatia do tempo pintada. */
private fun clock(minutes: Int): PaperArt {
    fun at(degrees: Float, r: Float) = ((degrees - 90f) * PI.toFloat() / 180f).let { Offset(50f + cos(it) * r, 50f + sin(it) * r) }
    val end = minutes * 6f
    val slice = listOf(Offset(50f, 50f)) + (0..(end / 15f).toInt()).map { at(it * 15f, 31f) }
    return PaperArt(ring(50f, 50f, 47f, 35f) + disc(Sheet, 50f, 50f, 36f) + Cut(1, slice) + line(Ink, 50f, 52f, 50f, 22f, 5f) + at(end, 24f).let { line(Ink, 50f, 50f, it.x, it.y, 5f) } + diamond(Ink, 50f, 50f, 5f))
}
private val Dice by lazy {
    PaperArt(listOf(Cut(0, points(50f, 2f, 93f, 25f, 50f, 48f, 7f, 25f)), Cut(1, points(7f, 25f, 50f, 48f, 50f, 97f, 7f, 74f)), Cut(2, points(93f, 25f, 50f, 48f, 50f, 97f, 93f, 74f)),
        flat(Sheet, 50f, 18f, 63f, 25f, 50f, 32f, 37f, 25f)) + listOf(18f to 43f, 38f to 78f, 28f to 60f).map { (x, y) -> flat(Sheet, x - 5f, y - 7f, x + 5f, y - 2f, x + 5f, y + 7f, x - 5f, y + 2f) } +
        listOf(62f to 56f, 81f to 70f).map { (x, y) -> flat(Sheet, x + 5f, y - 7f, x - 5f, y - 2f, x - 5f, y + 7f, x + 5f, y + 2f) })
}
internal val TimeOptions by lazy {
    listOf(PickOption("5 minutos", "5 minutos", PaperTone.Green, clock(5)), PickOption("15 minutos", "15 minutos", PaperTone.Blue, clock(15)), PickOption("30 minutos", "30 minutos", PaperTone.Orange, clock(30)),
        PickOption("Prefiro decidir a cada dia", "Prefiro decidir a cada dia", PaperTone.Purple, Dice))
}

/** Da tela da escola. */
internal val Magnifier by lazy { PaperArt(strip(Offset(64f, 64f), Offset(92f, 92f), 18f).tint(PaperTone.Yellow) + ring(40f, 40f, 38f, 26f) + disc(Color(0xFFDDF3FF), 40f, 40f, 27f) + flat(Sheet, 24f, 38f, 38f, 22f, 44f, 22f, 26f, 44f)) }
internal val MapPin by lazy {
    PaperArt(listOf(Cut(0, points(50f, 98f, 14f, 50f, 17f, 20f, 50f, 2f)), Cut(2, points(50f, 98f, 50f, 2f, 83f, 20f, 86f, 50f)), Cut(1, points(50f, 2f, 83f, 20f, 50f, 38f, 17f, 20f)), disc(Sheet, 50f, 40f, 17f)))
}
/** O prédio de cada escola da lista. */
internal val SchoolHouse by lazy {
    PaperArt(slab(6f, 44f, 94f, 95f) + listOf(Cut(0, points(50f, 6f, 24f, 32f, 50f, 32f)), Cut(2, points(50f, 6f, 76f, 32f, 50f, 32f)), Cut(1, points(28f, 32f, 72f, 32f, 72f, 95f, 28f, 95f), Sheet), flat(PaperTone.Yellow.main, 42f, 68f, 58f, 68f, 58f, 95f, 42f, 95f), disc(PaperTone.Yellow.main, 50f, 48f, 9f)) +
        listOf(11f, 77f).flatMap { x -> listOf(flat(Sheet, x, 56f, x + 12f, 56f, x + 12f, 70f, x, 70f)) })
}

/** As respostas das nove perguntas que montam o espaço, na ordem de [olenastudy.app.domain.onboarding.OnboardingConfigurations]. */
internal val StepOptions: List<List<PickOption>> by lazy { listOf(emptyList(), SubjectOptions, LanguageOptions, StartOptions, LearnOptions, OrganizeOptions, RhythmOptions, CodeOptions, TimeOptions) }

/** Os recortes que saltam das escolhas. */
internal val StarArt by lazy { PaperArt(star(50f, 52f, 48f)) }
internal val ChipArt by lazy { PaperArt(listOf(Cut(0, points(50f, 8f, 92f, 50f, 50f, 50f, 8f, 50f)), Cut(1, points(8f, 50f, 50f, 50f, 50f, 92f)), Cut(2, points(92f, 50f, 50f, 92f, 50f, 50f)))) }
