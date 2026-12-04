package olenastudy.app.ui.math

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.GlyphColors
import olenastudy.app.ui.components.drawPaperDigit
import java.util.concurrent.ConcurrentHashMap

/** Caminhos SVG da web desenhados como estão, com as cores que o CSS daria a cada camada. */
private val parsed = ConcurrentHashMap<String, Path>()

private fun svgPath(d: String, evenOdd: Boolean = false): Path =
    parsed.getOrPut(d + evenOdd) { PathParser().parsePathString(d).toPath().apply { if (evenOdd) fillType = PathFillType.EvenOdd } }

/** Desenha camadas (caminho, cor) de um viewBox [vw] x [vh], escaladas para caber no tamanho (meet). */
internal fun DrawScope.drawSvg(vw: Float, vh: Float, layers: List<Pair<String, Color>>) {
    val scale = minOf(size.width / vw, size.height / vh)
    val dx = (size.width - vw * scale) / 2f
    val dy = (size.height - vh * scale) / 2f
    withTransform({ translate(dx, dy); scale(scale, scale, Offset.Zero) }) {
        for ((d, color) in layers) drawPath(svgPath(d), color)
    }
}

@Composable
internal fun SvgArt(vw: Float, vh: Float, layers: List<Pair<String, Color>>, modifier: Modifier) {
    Canvas(modifier) { drawSvg(vw, vh, layers) }
}

/** Cores de `.room-points-icon` (face, profundidade, dobra) no tema atual. */
internal data class IconTone(val face: Color, val depth: Color, val fold: Color)

@Composable
internal fun pointsTone(): IconTone =
    if (OlenaTheme.colors.isDark) IconTone(Color(0xFFFACC15), Color(0xFFAC7900), Color(0xFFFFE88D))
    else IconTone(Color(0xFFA86B08), Color(0xFF684016), Color(0xFFFACC15))

internal val ClockTone = IconTone(Color(0xFF269BA5), Color(0xFF176C73), Color(0xFF85D8CE))

/** Unidade "s" dentro do jogo (`.math-time > svg:last-child`). */
internal val ArcadeSecondsTone = IconTone(Color(0xFFFFF5D9), Color(0xFF8C7658), Color(0xFFFFFFFF))

/** RoomPointsIcon (estrela de pontos), viewBox 48 x 48. */
@Composable
internal fun PointsStar(modifier: Modifier, tone: IconTone = pointsTone()) = SvgArt(
    48f, 48f,
    listOf(
        "m24 4 7 13 14 3-10 11 1 15-12-7-14 7 3-15L3 20l15-3Z" to tone.depth,
        "m24 1 7 13 14 3-10 11 1 15-12-7-14 7 3-15L3 17l15-3Z" to tone.face,
        "m24 1 0 24-21-8 15-3Zm0 24 12 18-1-15 10-11Z" to tone.fold,
    ),
    modifier,
)

/** RoomClockIcon, viewBox 64 x 64; o ponteiro usa a cor da página. */
@Composable
internal fun ClockIcon(modifier: Modifier, page: Color = OlenaTheme.colors.page, tone: IconTone = ClockTone) = SvgArt(
    64f, 64f,
    listOf(
        "m20 9 24 0 15 18v23L43 62H20L5 49V26Z" to tone.depth,
        "m21 5 22 0 15 17v23L43 58H21L6 45V22Z" to tone.face,
        "M21 5h22L32 17 6 22ZM43 58 32 47l26-2Z" to tone.fold,
        "M29 15h6v18l12 7-3 5-15-9Z" to page,
        "M23 0h18v5H23Z" to tone.face,
    ),
    modifier,
)

/** RoomSecondsUnit ("s" de papel), viewBox 66 x 98. */
@Composable
internal fun SecondsUnit(modifier: Modifier, tone: IconTone) = SvgArt(
    66f, 98f,
    listOf(
        "M18 10H49L61 22V35H45V28L41 24H27L23 28V41L59 58V81L46 94H18L5 81V68H21V75L25 79H39L43 75V66L7 49V23Z" to tone.depth,
        "M15 5H46L58 17V30H42V23L38 19H24L20 23V36L56 53V76L43 89H15L2 76V63H18V70L22 74H36L40 70V61L4 44V18Z" to tone.face,
        "m15 5 5 18-16 21V18ZM56 53 40 61l-20-25Z" to tone.fold,
    ),
    modifier,
)

internal val HeartLayers = listOf(
    "m25 10 10-8 12 7v16L25 47 3 25V9l12-7Z" to Color(0xFFAD344E),
    "m25 7 10-7 12 6v16L25 43 3 22V6l12-6Z" to Color(0xFFFB7A83),
    "m3 6 12-6 10 7v12L9 13Z" to Color(0xFFFFC3A6),
    "m25 19 22 3-22 21Z" to Color(0xFFD44A65),
)

@Composable
internal fun FlameIcon(modifier: Modifier) = SvgArt(
    48f, 56f,
    listOf(
        "m25 0 6 21 10-6 6 19-8 17-16 5L5 47 0 32l13-17 2 13Z" to Color(0xFF167AD8),
        "m25 0-10 28 15 8 1-15Z" to Color(0xFF35D6EF),
        "m23 25 13 18-10 10-12-9Z" to Color(0xFFC3FAFF),
    ),
    modifier,
)

internal val QuestionLayers = listOf(
    "M9 22 19 7h29l12 12v25L40 60v10H23V51l20-17V24H27v12H9Zm14 59h17v17H23Z" to Color(0xFFAA802A),
    "M6 18 16 3h29l12 12v25L37 56v10H20V47l20-17V20H24v12H6Zm14 59h17v17H20Z" to Color(0xFFF9CE61),
    "m6 18 10-15h29l-5 17H24v12H6Zm14 59h17l-6 7H20Z" to Color(0xFFFFE8A0),
)

/** `.math-question-mark`: inclinada 8 graus. */
@Composable
internal fun QuestionMark(modifier: Modifier) = Canvas(modifier) {
    rotate(8f) { drawSvg(66f, 98f, QuestionLayers) }
}

@Composable
internal fun StartIcon(modifier: Modifier) = SvgArt(
    64f, 64f,
    listOf(
        "m12 7 39 0 5 7v43H12l-5-6V14Z" to Color(0xFF14546B),
        "M12 7h39v43H12Z" to Color(0xFF8CE0DF),
        "m12 7 39 0-7 6H18v37h-6Z" to Color(0xFFD5F6E6),
        "M20 17h22v10H20Z" to Color(0xFF153F54),
        "M20 34h7v7h-7Zm12 0h7v7h-7ZM20 45h7v7h-7Z" to Color(0xFFFFF6D4),
        "m46 26 5 10 11 2-8 8 1 12-10-6-10 6 2-12-8-8 11-2Z" to Color(0xFFFBD34D),
        "m46 26 0 21-17-9 11-2Z" to Color(0xFFFFE9A1),
    ),
    modifier,
)

@Composable
internal fun RetryIcon(modifier: Modifier) = SvgArt(
    64f, 64f,
    listOf(
        "m12 7 39 0 5 7v43H12l-5-6V14Z" to Color(0xFF14546B),
        "M12 7h39v43H12Z" to Color(0xFF8CE0DF),
        "m12 7 39 0-7 6H18v37h-6Z" to Color(0xFFD5F6E6),
        "M20 17h22v10H20Z" to Color(0xFF153F54),
        "M39 39a11 11 0 1 0-8 13v-6a5 5 0 1 1 3-7h-7l10 10 10-10Z" to Color(0xFFF7C748),
    ),
    modifier,
)

/** PaperIslandLock, viewBox 24 x 24. */
@Composable
internal fun IslandLock(modifier: Modifier) = SvgArt(
    24f, 24f,
    listOf(
        "M6 10V7a6 6 0 0 1 12 0v3h-3V7a3 3 0 0 0-6 0v3Z" to Color(0xFFFACC15),
        "m3 10 18 0v11H3Z" to Color(0xFFE8C275),
        "m3 10 18 0-3 3H6v8H3Z" to Color(0xFFFFF1C2),
        "M11 14h2v4h-2Z" to Color(0xFF333142),
    ),
    modifier,
)

/** Cruz de papel de um espaço de Poeira cósmica vazio. */
@Composable
internal fun EmptySlotPlus(modifier: Modifier) = SvgArt(
    24f, 24f,
    listOf(
        "M9 2h6v7h7v6h-7v7H9v-7H2V9h7Z" to Color(0xFF138A91),
        "M9 2h6l-2 3v6H2V9h7Z" to Color(0xFF60CED3),
        "m13 13 9-4v6h-7v7H9l4-3Z" to Color(0xFF0D626B),
    ),
    modifier,
)

private val DustOrbit = listOf(
    "m30 30 8-12 5 18-7 5Z", "m129 29 15 8-11 11-9-8Z", "m18 98 13-6 3 14-9 5Z",
    "m122 127 12-12 7 16-11 7Z", "m73 10 6-8 7 9-7 6Z", "m63 143 10-6 3 13-9 6Z",
)

/** CosmicDustArt: estrela com estilhaços girando em 18 s (`cosmic-orbit`). */
@Composable
internal fun CosmicDust(modifier: Modifier) {
    val reduce = LocalReduceMotion.current
    val turn = if (reduce) 0f else {
        val t = rememberInfiniteTransition(label = "dust")
        val v by t.animateFloat(0f, 360f, infiniteRepeatable(tween(18_000, easing = LinearEasing)), label = "orbit")
        v
    }
    Canvas(modifier) {
        val scale = minOf(size.width, size.height) / 160f
        val origin = Offset((size.width - 160f * scale) / 2f, (size.height - 160f * scale) / 2f)
        withTransform({ translate(origin.x, origin.y); scale(scale, scale, Offset.Zero) }) {
            rotate(turn, Offset(80f, 80f)) { DustOrbit.forEach { drawPath(svgPath(it), Color(0xFFDCC6FF)) } }
            drawPath(svgPath("m80 30 15 30 34 6-24 25 6 36-31-15-31 15 6-36-24-25 34-6Z"), Color(0xFF51259B))
            drawPath(svgPath("m80 23 15 30 34 6-24 25 6 36-31-15-31 15 6-36-24-25 34-6Z"), Color(0xFF7C3AED))
            drawPath(svgPath("m80 23-1 52-48-16 34-6Zm-1 52 32 45-6-36 24-25Z"), Color(0xFFDCC6FF))
            drawPath(svgPath("m79 61 6 12 13 2-9 10 2 14-12-7-12 7 2-14-9-10 13-2Z"), Color(0xFFFFF9EF))
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Números e expressões de papel (MathNumber, MathExpression)

/** Cores de `.paper-digits` (--digit-face, --digit-depth, --digit-fold, --digit-edge). */
internal val ArcadeDigits = GlyphColors(Color(0xFFFFF5D9), Color(0xFF8C7658), Color(0xFFFFFFFF), Color(0xFFC7AF80))
internal val AnswerDigits = GlyphColors(Color(0xFF292432), Color(0xFF17131D), Color(0xFF51465D), Color(0xFF211B29))
internal val LightPageDigits = AnswerDigits
internal val DarkPageDigits = GlyphColors(Color(0xFFFFF9EF), Color(0xFF847291), Color(0xFFFFFFFF), Color(0xFFD8CCB8))

@Composable
internal fun pageDigits(): GlyphColors = if (OlenaTheme.colors.isDark) DarkPageDigits else LightPageDigits

/** Texto do número como a web: inteiro puro ou duas casas com vírgula. */
internal fun mathNumberText(value: Double): String =
    if (value == Math.floor(value) && !value.isInfinite()) value.toLong().toString()
    else olenastudy.app.domain.math.roundTwo(value).let { v ->
        // String(Number(x.toFixed(2))): sem zeros à direita.
        java.math.BigDecimal(v.toString()).stripTrailingZeros().toPlainString()
    }.replace(".", ",")

/** Uma corrida de dígitos de papel com a altura de 0,98 em do tamanho [fontSize]. */
@Composable
internal fun PaperDigitRun(digits: String, fontSize: Dp, colors: GlyphColors) {
    val h = fontSize * 0.98f
    val w = fontSize * 0.66f
    val gap = fontSize * 0.025f
    Canvas(Modifier.width(w * digits.length + gap * (digits.length - 1)).height(h)) {
        val hp = h.toPx()
        var x = 0f
        for (ch in digits) {
            drawPaperDigit(ch, x, 0f, hp, colors)
            x += w.toPx() + gap.toPx()
        }
    }
}

/** MathNumber: dígitos de papel e, entre eles, os sinais (vírgula, menos) como texto. */
@Composable
internal fun MathNumber(value: Double, fontSize: Dp, colors: GlyphColors, signColor: Color, modifier: Modifier = Modifier) {
    val text = mathNumberText(value)
    val sp = with(LocalDensity.current) { fontSize.toSp() }
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(fontSize * 0.08f)) {
        for (part in Regex("[0-9]+|[^0-9]+").findAll(text).map { it.value }) {
            if (part[0].isDigit()) PaperDigitRun(part, fontSize, colors)
            else Text(part, style = TextStyle(fontSize = sp, color = signColor, fontWeight = FontWeight.Black))
        }
    }
}

internal fun TextUnit.dpOf(density: androidx.compose.ui.unit.Density): Dp = with(density) { this@dpOf.toDp() }

internal val Number.dpSize: Dp get() = this.toFloat().dp
internal val Number.spSize: TextUnit get() = this.toFloat().sp

@Composable
internal fun SquareBox(size: Dp, content: @Composable (Modifier) -> Unit) = content(Modifier.size(size))
