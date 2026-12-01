package olenastudy.app.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import java.text.Normalizer

/** Cores de uma letra ou dígito de papel: face, sombra (mesmo contorno deslocado 3 x 5) e as facetas dos dígitos. */
internal data class GlyphColors(val face: Color, val depth: Color, val fold: Color = face, val edge: Color = face)

private class ParsedGlyph(val outline: Path, val fold: Path?, val edge: Path?)

private fun path(data: String, evenOdd: Boolean = false): Path =
    PathParser().parsePathString(data).toPath().apply { if (evenOdd) fillType = PathFillType.EvenOdd }

private val digits: Map<Char, ParsedGlyph> by lazy {
    PaperGlyphs.digits.mapValues { (_, g) -> ParsedGlyph(path(g.outline, true), g.fold?.let { path(it) }, g.edge?.let { path(it) }) }
}
private val letters: Map<Char, ParsedGlyph> by lazy {
    PaperGlyphs.letters.mapValues { (_, g) -> ParsedGlyph(path(g.outline, true), null, null) }
}
private val acute by lazy { path("M27 -2 38 -17H53L38 -2Z") }
private val circumflex by lazy { path("M12 -2 25 -16H40L53 -2H38L32 -8 26 -2Z") }
private val tilde by lazy { path("M14 -5Q24 -17 33 -8T51 -11") }
private val cedilla by lazy { path("M29 90H38L34 95H41L37 103H22L25 97H31Z") }

/** Largura de um dígito de papel de altura [heightPx] (proporção 66 x 98 do site). */
internal fun paperDigitWidth(heightPx: Float): Float = heightPx * 66f / 98f

/** Largura de uma letra de papel cujo SVG tem altura [svgHeightPx] (viewBox 66 x 122 do `PaperCardTitle`). */
internal fun paperLetterWidth(svgHeightPx: Float): Float = svgHeightPx * 66f / 122f

private fun DrawScope.drawLayers(glyph: ParsedGlyph, colors: GlyphColors) {
    withTransform({ translate(3f, 5f) }) { drawPath(glyph.outline, colors.depth) }
    drawPath(glyph.outline, colors.face)
    if (glyph.fold != null || glyph.edge != null) {
        clipPath(glyph.outline) {
            glyph.fold?.let { drawPath(it, colors.fold) }
            glyph.edge?.let { drawPath(it, colors.edge) }
        }
    }
}

/** Um dígito de papel com o canto superior esquerdo em ([x], [y]) e altura [heightPx]; a largura segue 66 x 98. */
internal fun DrawScope.drawPaperDigit(ch: Char, x: Float, y: Float, heightPx: Float, colors: GlyphColors) {
    val glyph = digits[ch] ?: return
    val scale = heightPx / 98f
    withTransform({ translate(x, y); scale(scale, scale, Offset.Zero) }) { drawLayers(glyph, colors) }
}

/** Corrida de dígitos de papel (`PaperDigits`), centrada em [centerX], com o topo em [topY]. */
internal fun DrawScope.drawPaperDigits(text: String, centerX: Float, topY: Float, heightPx: Float, colors: GlyphColors) {
    val chars = text.filter { digits.containsKey(it) }
    if (chars.isEmpty()) return
    val width = paperDigitWidth(heightPx)
    val gap = heightPx * .025f
    var x = centerX - (chars.length * width + (chars.length - 1) * gap) / 2f
    for (ch in chars) {
        drawPaperDigit(ch, x, topY, heightPx, colors)
        x += width + gap
    }
}

/** Largura do texto de papel [text] (maiúsculas, palavras separadas por [wordGapPx]), para centralizar. */
internal fun paperTextWidth(text: String, svgHeightPx: Float, wordGapPx: Float): Float {
    val words = text.uppercase().split(" ").filter { it.isNotEmpty() }
    val letter = paperLetterWidth(svgHeightPx)
    return words.sumOf { (it.length * letter).toDouble() }.toFloat() + (words.size - 1).coerceAtLeast(0) * wordGapPx
}

/**
 * Texto de papel (`PaperCardTitle`): letras do alfabeto do site com os acentos agudo, circunflexo, til e cedilha,
 * centrado em [centerX] e com o topo do SVG em [topY]. Caracteres sem letra ocupam o espaço e não desenham.
 */
internal fun DrawScope.drawPaperText(text: String, centerX: Float, topY: Float, svgHeightPx: Float, wordGapPx: Float, colors: GlyphColors) {
    val words = text.uppercase().split(" ").filter { it.isNotEmpty() }
    val letterWidth = paperLetterWidth(svgHeightPx)
    var x = centerX - paperTextWidth(text, svgHeightPx, wordGapPx) / 2f
    val scale = svgHeightPx / 122f
    for (word in words) {
        for (character in word) {
            val decomposed = Normalizer.normalize(character.toString(), Normalizer.Form.NFD)
            val base = decomposed.firstOrNull()
            val accent = decomposed.getOrNull(1)
            val glyph = base?.let { letters[it] }
            withTransform({ translate(x, topY); scale(scale, scale, Offset.Zero); translate(0f, 18f) }) {
                glyph?.let { drawLayers(it, colors) }
                when (accent) {
                    '́' -> drawPath(acute, colors.face)
                    '̂' -> drawPath(circumflex, colors.face)
                    '̃' -> drawPath(tilde, colors.face, style = Stroke(7f, cap = StrokeCap.Butt, join = StrokeJoin.Miter))
                    '̧' -> drawPath(cedilla, colors.face)
                    else -> Unit
                }
            }
            x += letterWidth
        }
        x += wordGapPx
    }
}

/**
 * Palavra de letras de papel como a marca do card de compartilhar (`paperBrandImage` do site): cada letra num quadro
 * de 66 x 98 com o canto superior esquerdo em ([x], [y]) e avanço de 66, tudo multiplicado por [scale].
 */
internal fun DrawScope.drawPaperWord(text: String, x: Float, y: Float, scale: Float, colors: GlyphColors) {
    text.forEachIndexed { index, ch ->
        val glyph = letters[ch] ?: return@forEachIndexed
        withTransform({ translate(x + index * 66f * scale, y); scale(scale, scale, Offset.Zero) }) { drawLayers(glyph, colors) }
    }
}
