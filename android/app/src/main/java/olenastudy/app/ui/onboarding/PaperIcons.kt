package olenastudy.app.ui.onboarding

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import olenastudy.app.ui.components.GlyphColors
import olenastudy.app.ui.components.drawPaperDigit
import olenastudy.app.ui.components.paperDigitWidth

/** Uma cor de papel: a faceta clara, a cor, a faceta escura e a base grossa. */
internal enum class PaperTone(val light: Color, val main: Color, val dark: Color, val depth: Color) {
    Pink(Color(0xFFFFA3C7), Color(0xFFEC4889), Color(0xFFC42468), Color(0xFF8C1249)),
    Blue(Color(0xFF8FD3FF), Color(0xFF2F8FEA), Color(0xFF1B69BD), Color(0xFF0E427D)),
    Yellow(Color(0xFFFFE985), Color(0xFFFACC15), Color(0xFFE09B0B), Color(0xFF9A6100)),
    Green(Color(0xFF8CE3BC), Color(0xFF26AE77), Color(0xFF128055), Color(0xFF0A5236)),
    Purple(Color(0xFFC9A8FF), Color(0xFF7C3AED), Color(0xFF5924B4), Color(0xFF3B1480)),
    Teal(Color(0xFF8FE6DD), Color(0xFF1FB5A8), Color(0xFF118077), Color(0xFF0A514B)),
    Orange(Color(0xFFFFC089), Color(0xFFF7803C), Color(0xFFCF5A17), Color(0xFF8F3A08)),
    Coral(Color(0xFFFFAAA0), Color(0xFFEF5B4C), Color(0xFFC23A2D), Color(0xFF84211A)),
    Indigo(Color(0xFFAFB8FF), Color(0xFF4F5FD9), Color(0xFF3541A8), Color(0xFF222B75)),
}

private val Cream = Color(0xFFFFFDF6)
private val Sand = Color(0xFFF0DFBD)

/** Um recorte num quadro de 100 x 100: [tone] 0 claro, 1 cor, 2 escuro, 3 colado por cima sem base, 4 a cor da base. [color] troca a cor. */
internal class Cut(val tone: Int, val points: List<Offset>, val color: Color? = null)

/** Um ícone de papel: os recortes de trás para a frente e, se tiver, o algarismo no meio. */
internal class PaperArt(val cuts: List<Cut>, val digit: Char? = null)

internal fun points(vararg p: Float) = p.toList().chunked(2).map { Offset(it[0], it[1]) }

/** A luz vem do alto à esquerda, como nos outros ícones do app. */
private fun toneAt(x: Float, y: Float): Int { val d = (-x - y) / hypot(x, y).coerceAtLeast(.001f); return if (d > .75f) 0 else if (d < -.75f) 2 else 1 }

/** Anel de [sides] facetas, ou só as de [from] até [to]. */
internal fun ring(cx: Float, cy: Float, outer: Float, inner: Float, from: Int = 0, to: Int = 8, turn: Float = 22.5f, sides: Int = 8): List<Cut> = (from until to).map { i ->
    fun at(n: Int, r: Float) = ((n * 360f / sides + turn) * PI.toFloat() / 180f).let { Offset(cx + cos(it) * r, cy + sin(it) * r) }
    val middle = (at(i, 1f) + at(i + 1, 1f)) / 2f - Offset(cx, cy)
    Cut(toneAt(middle.x, middle.y), listOf(at(i, outer), at(i + 1, outer), at(i + 1, inner), at(i, inner)))
}

/** Tira de papel com a dobra no meio. */
internal fun strip(a: Offset, b: Offset, width: Float, upper: Int = 0, lower: Int = 1): List<Cut> {
    val length = hypot(b.x - a.x, b.y - a.y)
    val n = Offset(-(b.y - a.y) / length * width / 2f, (b.x - a.x) / length * width / 2f)
    return listOf(Cut(upper, listOf(a + n, b + n, b, a)), Cut(lower, listOf(a, b, b - n, a - n)))
}

internal fun List<Cut>.turned(degrees: Float): List<Cut> {
    val a = degrees * PI.toFloat() / 180f
    return map { cut -> Cut(cut.tone, cut.points.map { val x = it.x - 50f; val y = it.y - 50f; Offset(50f + x * cos(a) - y * sin(a), 50f + x * sin(a) + y * cos(a)) }, cut.color) }
}

@Composable
internal fun PaperIcon(art: PaperArt, tone: PaperTone, size: Dp) {
    Canvas(Modifier.size(size)) { paperArt(art, tone, this.size.minDimension) }
}

/** O recorte num quadro de [side], a partir do canto de cima à esquerda. */
internal fun DrawScope.paperArt(art: PaperArt, tone: PaperTone, side: Float, alpha: Float = 1f) {
    val u = side / 100f
    fun sheet(points: List<Offset>, down: Float) = Path().apply {
        points.forEachIndexed { i, p -> if (i == 0) moveTo(p.x * u, (p.y + down) * u) else lineTo(p.x * u, (p.y + down) * u) }
        close()
    }
    art.cuts.forEach { if (it.tone != 3) drawPath(sheet(it.points, 6f), tone.depth, alpha) }
    art.cuts.forEach { drawPath(sheet(it.points, 0f), it.color ?: when (it.tone) { 0 -> tone.light; 1 -> tone.main; 2 -> tone.dark; 4 -> tone.depth; else -> Cream }, alpha) }
    art.digit?.let { val h = 44f * u; drawPaperDigit(it, 50f * u - paperDigitWidth(h) / 2f, 27f * u, h, GlyphColors(Cream, Color(0x66000000))) }
}

/** Mochila com bolso amarelo. */
internal val Backpack by lazy {
    PaperArt(listOf(
        // Alça, bolsos dos lados e o corpo largo de ombros arredondados.
        Cut(2, points(37f, 2f, 63f, 2f, 67f, 7f, 67f, 18f, 59f, 18f, 59f, 10f, 41f, 10f, 41f, 18f, 33f, 18f, 33f, 7f)),
        Cut(0, points(3f, 56f, 16f, 50f, 16f, 88f, 6f, 86f)), Cut(2, points(97f, 56f, 84f, 50f, 84f, 88f, 94f, 86f)),
        Cut(1, points(13f, 38f, 20f, 21f, 34f, 13f, 66f, 13f, 80f, 21f, 87f, 38f, 87f, 88f, 80f, 94f, 20f, 94f, 13f, 88f)),
        Cut(0, points(13f, 38f, 20f, 21f, 34f, 13f, 60f, 13f, 13f, 60f)), Cut(2, points(87f, 88f, 80f, 94f, 42f, 94f, 87f, 58f)),
        // O zíper em arco e o bolso amarelo com o fecho.
        Cut(3, points(24f, 45f, 28f, 31f, 38f, 25f, 62f, 25f, 72f, 31f, 76f, 45f, 70f, 45f, 67f, 35f, 60f, 31f, 40f, 31f, 33f, 35f, 30f, 45f), PaperTone.Purple.depth),
        Cut(3, points(25f, 53f, 75f, 53f, 75f, 81f, 69f, 87f, 31f, 87f, 25f, 81f), PaperTone.Yellow.main),
        Cut(3, points(25f, 53f, 75f, 53f, 75f, 62f, 25f, 62f), PaperTone.Yellow.dark), Cut(3, points(25f, 62f, 58f, 62f, 25f, 80f), PaperTone.Yellow.light),
        Cut(3, points(44f, 56f, 56f, 56f, 56f, 68f, 50f, 72f, 44f, 68f)),
    ))
}

/** Capelo de formatura com a borla amarela. */
internal val Cap by lazy {
    PaperArt(listOf(
        Cut(1, points(23f, 46f, 50f, 58f, 50f, 86f, 23f, 74f)), Cut(2, points(50f, 58f, 77f, 46f, 77f, 74f, 50f, 86f)),
        Cut(0, points(50f, 12f, 2f, 35f, 50f, 35f)), Cut(1, points(2f, 35f, 50f, 58f, 50f, 35f)), Cut(1, points(50f, 12f, 98f, 35f, 50f, 35f)), Cut(2, points(98f, 35f, 50f, 58f, 50f, 35f)),
        Cut(3, points(50f, 32f, 89f, 45f, 89f, 50f, 49f, 38f), PaperTone.Yellow.main),
        Cut(3, points(85f, 47f, 91f, 47f, 94f, 78f, 88f, 81f, 82f, 78f), PaperTone.Yellow.main), Cut(3, points(88f, 47f, 91f, 47f, 94f, 78f, 88f, 81f), PaperTone.Yellow.dark),
    ))
}

/** Foguete: quem estuda no próprio rumo. */
private val Rocket by lazy {
    PaperArt((listOf(
        Cut(3, points(39f, 72f, 61f, 72f, 57f, 88f, 50f, 100f, 43f, 88f), PaperTone.Yellow.main), Cut(3, points(50f, 72f, 61f, 72f, 57f, 88f, 50f, 100f), PaperTone.Yellow.dark),
        Cut(0, points(32f, 44f, 14f, 66f, 17f, 82f, 38f, 67f)), Cut(2, points(68f, 44f, 86f, 66f, 83f, 82f, 62f, 67f)),
        Cut(1, points(50f, 1f, 35f, 20f, 31f, 46f, 38f, 72f, 50f, 72f), Cream), Cut(1, points(50f, 1f, 65f, 20f, 69f, 46f, 62f, 72f, 50f, 72f), Sand),
        Cut(3, points(50f, 1f, 35f, 20f, 34f, 26f, 50f, 26f), PaperTone.Orange.main), Cut(3, points(50f, 1f, 65f, 20f, 66f, 26f, 50f, 26f), PaperTone.Orange.dark),
    ) + ring(50f, 44f, 12f, 0f).map { Cut(3, it.points, PaperTone.Orange.depth) } + ring(50f, 44f, 8f, 0f).map { Cut(3, it.points, if (it.tone == 0) PaperTone.Blue.light else PaperTone.Blue.main) }).turned(38f))
}

/** Lápis. */
internal val Pencil by lazy {
    PaperArt(listOf(
        Cut(1, points(36f, 2f, 64f, 2f, 64f, 14f, 36f, 14f), PaperTone.Pink.light), Cut(1, points(36f, 14f, 64f, 14f, 64f, 21f, 36f, 21f), Sand),
        Cut(0, points(36f, 21f, 45f, 21f, 45f, 74f, 36f, 74f)), Cut(1, points(45f, 21f, 55f, 21f, 55f, 74f, 45f, 74f)), Cut(2, points(55f, 21f, 64f, 21f, 64f, 74f, 55f, 74f)),
        Cut(1, points(36f, 74f, 40.5f, 71f, 45f, 74f, 50f, 71f, 55f, 74f, 59.5f, 71f, 64f, 74f, 50f, 102f), Color(0xFFFFE3B8)), Cut(3, points(44f, 90f, 56f, 90f, 50f, 102f), Color(0xFF292432)),
    ).turned(40f))
}

/** Livro aberto com marcador. */
internal val Book by lazy {
    fun line(y: Float) = listOf(Cut(3, points(17f, y, 43f, y + 7.8f, 43f, y + 12.8f, 17f, y + 5f), PaperTone.Blue.light), Cut(3, points(57f, y + 7.8f, 83f, y, 83f, y + 5f, 57f, y + 12.8f), PaperTone.Blue.light))
    PaperArt(listOf(
        Cut(1, points(3f, 24f, 50f, 36f, 50f, 92f, 3f, 79f)), Cut(2, points(50f, 36f, 97f, 24f, 97f, 79f, 50f, 92f)),
        Cut(3, points(10f, 13f, 50f, 25f, 50f, 84f, 10f, 72f)), Cut(3, points(50f, 25f, 90f, 13f, 90f, 72f, 50f, 84f), Sand),
    ) + line(30f) + line(43f) + line(56f) + Cut(3, points(66f, 20.2f, 78f, 16.6f, 78f, 50f, 72f, 45f, 66f, 53f), PaperTone.Yellow.main))
}

/** Globo de mesa, preso no arco amarelo. */
internal val Globe by lazy {
    fun gold(cuts: List<Cut>) = cuts.map { Cut(1, it.points, when (it.tone) { 0 -> PaperTone.Yellow.light; 1 -> PaperTone.Yellow.main; else -> PaperTone.Yellow.dark }) }
    PaperArt(gold(ring(46f, 42f, 46f, 39f, -2, 4, turn = 0f)) +
        Cut(1, points(41f, 82f, 51f, 82f, 51f, 90f, 41f, 90f), PaperTone.Yellow.dark) + Cut(1, points(26f, 88f, 66f, 88f, 73f, 96f, 19f, 96f), PaperTone.Yellow.main) +
        ring(46f, 42f, 34f, 0f) + listOf(
            Cut(3, points(19f, 30f, 33f, 13f, 49f, 11f, 53f, 21f, 43f, 27f, 41f, 36f, 32f, 38f, 34f, 48f, 24f, 45f)),
            Cut(3, points(53f, 35f, 66f, 29f, 77f, 38f, 74f, 55f, 65f, 68f, 58f, 58f, 59f, 48f, 51f, 44f)),
            Cut(3, points(31f, 56f, 42f, 54f, 45f, 63f, 38f, 73f, 31f, 67f)),
        ))
}

/** Um brasão com o algarismo do ano. No fundamental ele tem tantos lados quanto o ano; no médio é um escudo. */
private fun yearBadge(number: Int): PaperArt {
    val ring = if (number >= 6) ring(50f, 48f, 47f, 35f, 0, number, turn = -90f, sides = number) else {
        val outer = points(10f, 12f, 50f, 2f, 90f, 12f, 88f, 56f, 50f, 96f, 12f, 56f); val center = Offset(50f, 46f)
        val inner = outer.map { center + (it - center) * .74f }
        outer.indices.map { i -> val j = (i + 1) % outer.size; val middle = (outer[i] + outer[j]) / 2f - center; Cut(toneAt(middle.x, middle.y), listOf(outer[i], outer[j], inner[j], inner[i])) }
    }
    return PaperArt(ring + Cut(4, ring.map { it.points[3] }), '0' + number)
}

/** Fase dos estudos, na ordem das respostas da pergunta. */
internal fun phaseOptions(options: List<String>, label: (String) -> String) =
    options.zip(listOf(PaperTone.Purple to Backpack, PaperTone.Teal to Cap, PaperTone.Orange to Rocket)) { option, (tone, art) -> PickOption(option, label(option), tone, art) }

internal val LevelOptions by lazy {
    listOf(PickOption("Ensino fundamental", "Ensino fundamental", PaperTone.Coral, Pencil), PickOption("Ensino médio", "Ensino médio", PaperTone.Blue, Book), PickOption("Bacharelado Internacional", "Bacharelado Internacional", PaperTone.Green, Globe))
}

private val YearTones = mapOf(6 to PaperTone.Pink, 7 to PaperTone.Orange, 8 to PaperTone.Yellow, 9 to PaperTone.Green, 1 to PaperTone.Blue, 2 to PaperTone.Purple, 3 to PaperTone.Coral)

/** Os anos da modalidade: 6º ao 9º no fundamental, 1º ao 3º no médio e todos no Bacharelado Internacional. */
internal fun yearOptions(level: String): List<PickOption> =
    ((if (level != "Ensino médio") (6..9).map { it to "${it}º ano" } else emptyList()) + (if (level != "Ensino fundamental") (1..3).map { it to "${it}º ano do médio" } else emptyList()))
        .map { (number, label) -> PickOption(label, label, YearTones.getValue(number), yearBadge(number)) }
