package olenastudy.app.ui.screens

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate

/** Um disco da trilha: a posição horizontal e o ícone. A altura sai do espaço da tela. */
internal class DiscoveryStop(val x: Float, val glyph: DiscoveryGlyph)

internal enum class DiscoveryGlyph { Sparkle, Math, Words, Timer, Books, Calendar, Notes }

/** Nasce no alto à direita, ao lado da saudação, e desce torta até a Olena. */
internal val DiscoveryStops = listOf(
    DiscoveryStop(262f, DiscoveryGlyph.Sparkle),
    DiscoveryStop(250f, DiscoveryGlyph.Math),
    DiscoveryStop(168f, DiscoveryGlyph.Words),
    DiscoveryStop(98f, DiscoveryGlyph.Timer),
    DiscoveryStop(146f, DiscoveryGlyph.Books),
    DiscoveryStop(108f, DiscoveryGlyph.Calendar),
    DiscoveryStop(211f, DiscoveryGlyph.Notes),
)

/** Os tons de uma cor de papel: do mais escuro ao mais claro, para as facetas de cada ícone. */
private class Hue(
    val deep: Color, val mid: Color, val soft: Color, val main: Color, val light: Color, val shade: Color,
    val pale: Color, val paleShade: Color, val accent: Color, val accentLight: Color,
)

private val Purple = Hue(Color(0xFF371A70), Color(0xFF4B209B), Color(0xFF6D39C9), Color(0xFFC4A6FA), Color(0xFFDAC6FF), Color(0xFFA67BF1), Color(0xFFF1EAFF), Color(0xFFCFB9F6), Color(0xFF8B4CF0), Color(0xFFBCA0F0))

/** Um recorte: cor, vértices e se projeta sombra no disco (só a folha de baixo de cada peça). */
private class Piece(val color: Color, val path: Path, val lifted: Boolean)

private fun piece(color: Color, vararg points: Float, lifted: Boolean = false) = Piece(color, Path().apply {
    moveTo(points[0], points[1])
    for (i in 2 until points.size step 2) lineTo(points[i], points[i + 1])
    close()
}, lifted)

private fun Hue.star(): List<Piece> {
    val points = List(10) { i ->
        val angle = Math.toRadians(-90.0 + i * 36.0 + 8.0)
        val radius = if (i % 2 == 0) 20.0 else 9.0
        (radius * kotlin.math.cos(angle)).toFloat() to (radius * kotlin.math.sin(angle)).toFloat()
    }
    val outline = piece(main, *points.flatMap { listOf(it.first, it.second) }.toFloatArray(), lifted = true)
    return listOf(outline) + List(10) { i ->
        val a = points[i]; val b = points[(i + 1) % 10]
        piece(if (i % 2 == 0) light else if (i in 3..6) shade else main, 0f, 0f, a.first, a.second, b.first, b.second)
    }
}

private val Art: Map<DiscoveryGlyph, List<Piece>> by lazy {
    mapOf(
        DiscoveryGlyph.Sparkle to with(Purple) { star() },
        // Esquadro de ameixa com um sinal de mais lilás.
        DiscoveryGlyph.Math to with(Purple) { listOf(
            piece(main, -18f, -18f, 17f, 16f, -17f, 18f, lifted = true),
            piece(light, -18f, -18f, -8f, 6f, -17f, 18f),
            piece(shade, -17f, 18f, -8f, 6f, 17f, 16f),
            piece(pale, -11f, -1f, -1f, 10f, -10f, 10f),
            piece(main, 6f, -19f, 13f, -18f, 12f, -3f, 5f, -4f, lifted = true),
            piece(main, 1f, -15f, 18f, -13f, 17f, -7f, 0f, -9f, lifted = true),
            piece(light, 6f, -19f, 13f, -18f, 12f, -13f, 6f, -14f),
            piece(shade, 5f, -9f, 12f, -8f, 12f, -3f, 5f, -4f),
        ) },
        // Dois balões recortados à mão, um por cima do outro.
        DiscoveryGlyph.Words to with(Purple) { listOf(
            piece(pale, -19f, -16f, 9f, -18f, 11f, 3f, -5f, 5f, -15f, 13f, -13f, 5f, -18f, 4f, lifted = true),
            piece(paleShade, -13f, 5f, -5f, 5f, -15f, 13f),
            piece(main, -13f, -11f, 4f, -13f, 4f, -8f, -13f, -7f),
            piece(accent, -13f, -3f, -3f, -4f, -3f, 0f, -13f, 1f),
            piece(main, -2f, -2f, 19f, -4f, 18f, 12f, 12f, 12f, 14f, 19f, 5f, 13f, -1f, 13f, lifted = true),
            piece(light, -2f, -2f, 19f, -4f, 6f, 4f),
            piece(shade, 12f, 12f, 14f, 19f, 5f, 13f),
            piece(shade, 3f, 4f, 14f, 3f, 14f, 7f, 3f, 8f),
        ) },
        // Ampulheta: tampas de ameixa, vidro creme dobrado ao meio e areia lilás.
        DiscoveryGlyph.Timer to with(Purple) { listOf(
            piece(pale, -11f, -14f, 12f, -15f, 2f, 0f, 12f, 15f, -12f, 16f, -2f, 0f, lifted = true),
            piece(paleShade, 0f, -14f, 12f, -15f, 2f, 0f, 12f, 15f, 0f, 16f),
            piece(main, -6f, -7f, 7f, -8f, 0f, 1f),
            piece(main, -10f, 14f, 0f, 4f, 10f, 13f),
            piece(shade, 0f, 4f, 10f, 13f, 0f, 14f),
            piece(main, -15f, -20f, 15f, -19f, 13f, -13f, -14f, -14f, lifted = true),
            piece(light, -15f, -20f, 2f, -19f, -14f, -14f),
            piece(main, -14f, 14f, 14f, 13f, 15f, 20f, -15f, 19f, lifted = true),
            piece(shade, 2f, 14f, 14f, 13f, 15f, 20f),
        ) },
        // Três livros, o último encostado.
        DiscoveryGlyph.Books to with(Purple) { listOf(
            piece(main, -19f, -10f, -9f, -11f, -8f, 18f, -18f, 18f, lifted = true),
            piece(light, -19f, -10f, -14f, -10f, -13f, 18f, -18f, 18f),
            piece(pale, -18f, -3f, -9f, -4f, -9f, 1f, -18f, 2f),
            piece(main, -7f, -19f, 4f, -18f, 3f, 18f, -7f, 18f, lifted = true),
            piece(light, -7f, -19f, -2f, -19f, -2f, 18f, -7f, 18f),
            piece(accent, -7f, -12f, 4f, -11f, 4f, -6f, -7f, -7f),
            piece(pale, 5f, -9f, 13f, -12f, 20f, 15f, 12f, 18f, lifted = true),
            piece(paleShade, 9f, -10f, 13f, -12f, 20f, 15f, 16f, 17f),
            piece(shade, 7f, -2f, 15f, -5f, 16f, -1f, 8f, 2f),
        ) },
        // Agenda com a folha dobrada e uma marca lilás.
        DiscoveryGlyph.Calendar to with(Purple) { listOf(
            piece(main, -18f, -14f, 17f, -15f, 18f, 18f, -17f, 19f, lifted = true),
            piece(pale, -14f, -5f, 13f, -6f, 14f, 8f, 7f, 15f, -14f, 15f),
            piece(paleShade, 14f, 8f, 7f, 9f, 7f, 15f),
            piece(accent, -18f, -14f, 17f, -15f, 17f, -6f, -18f, -5f),
            piece(accentLight, -18f, -14f, -3f, -15f, -18f, -5f),
            piece(pale, -11f, -19f, -5f, -19f, -5f, -9f, -11f, -9f, lifted = true),
            piece(pale, 5f, -20f, 11f, -19f, 11f, -9f, 5f, -9f, lifted = true),
            piece(main, -9f, 3f, -5f, 0f, -2f, 4f, 7f, -3f, 10f, 1f, -2f, 11f),
            piece(shade, -9f, 3f, -5f, 0f, -2f, 4f, -2f, 11f),
        ) },
        // Folha com a ponta dobrada e um lápis facetado.
        DiscoveryGlyph.Notes to with(Purple) { listOf(
            piece(pale, -17f, -18f, 5f, -19f, 11f, -12f, 10f, 18f, -15f, 19f, lifted = true),
            piece(paleShade, 5f, -19f, 4f, -11f, 11f, -12f),
            piece(accent, -11f, -10f, 0f, -11f, 0f, -7f, -11f, -6f),
            piece(main, -11f, -2f, 5f, -3f, 5f, 1f, -11f, 2f),
            piece(main, -11f, 6f, 0f, 5f, 0f, 9f, -11f, 10f),
            piece(accent, 14f, -8f, 20f, -4f, 8f, 13f, 2f, 9f, lifted = true),
            piece(accentLight, 14f, -8f, 17f, -6f, 5f, 11f, 2f, 9f),
            piece(pale, 2f, 9f, 8f, 13f, 1f, 18f),
            piece(shade, 3f, 13f, 5f, 15f, 1f, 18f),
        ) },
    )
}

/** O ícone de cada disco, com o centro na origem, em um quadro de cerca de 40 por 40. */
internal fun DrawScope.discoveryGlyph(glyph: DiscoveryGlyph, shade: Color, alpha: Float) {
    val pieces = Art.getValue(glyph)
    translate(1.8f, 2.4f) { pieces.forEach { if (it.lifted) drawPath(it.path, shade.copy(alpha = alpha)) } }
    pieces.forEach { drawPath(it.path, it.color, alpha = alpha) }
}
