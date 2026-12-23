package olenastudy.app.ui.plan

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp

/** Os ícones do xadrez. Cada um tem a sua cor própria e segue o recorte de papel facetado: sombra, borda grossa, corpo e dobras. */
internal enum class ChessIconKind(val label: String) {
    Hint("Dica"), Undo("Desfazer"), Flag("Desistir"), Sprout("Calma"), Paw("Normal"), Crown("Esperta"), Olena("Olena"), Star("Você"),
}

@Composable
internal fun ChessIcon(kind: ChessIconKind, size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size).semantics { contentDescription = kind.label }) {
        when (kind) {
            ChessIconKind.Hint -> hintIcon()
            ChessIconKind.Undo -> undoIcon()
            ChessIconKind.Flag -> flagIcon()
            ChessIconKind.Sprout -> sproutIcon()
            ChessIconKind.Paw -> pawIcon()
            ChessIconKind.Crown -> crownIcon()
            ChessIconKind.Olena -> olenaIcon()
            ChessIconKind.Star -> starIcon()
        }
    }
}

private val Shadow = Color(0xFF1B0B3A).copy(alpha = .32f)

/** Uma peça de papel: sombra deslocada, borda grossa e o miolo por cima. */
private fun DrawScope.cut(path: Path, body: Color, edge: Color, lift: Float = 1.8f) {
    val u = size.width / 100f
    translate(lift * u, lift * 1.4f * u) { drawPath(path, Shadow) }
    drawPath(path, edge, style = Stroke(width = 4.4f * u, join = StrokeJoin.Round, cap = StrokeCap.Round))
    drawPath(path, body)
}

private fun DrawScope.poly(vararg p: Float): Path {
    val u = size.width / 100f
    return Path().apply {
        moveTo(p[0] * u, p[1] * u)
        for (i in 2 until p.size step 2) lineTo(p[i] * u, p[i + 1] * u)
        close()
    }
}

private fun DrawScope.disc(x: Float, y: Float, r: Float): Path {
    val u = size.width / 100f
    return Path().apply { addOval(Rect(Offset((x - r) * u, (y - r) * u), Size(2 * r * u, 2 * r * u))) }
}

private fun DrawScope.flat(path: Path, color: Color) = drawPath(path, color)

/** Estrela de quatro pontas com os lados curvados para dentro, a "faísca". */
internal fun DrawScope.starburst(center: Offset, radius: Float, color: Color) {
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        quadraticTo(center.x, center.y, center.x + radius, center.y)
        quadraticTo(center.x, center.y, center.x, center.y + radius)
        quadraticTo(center.x, center.y, center.x - radius, center.y)
        quadraticTo(center.x, center.y, center.x, center.y - radius)
        close()
    }
    drawPath(path, color)
}

// --- dica: lâmpada âmbar com rosca roxa
private fun DrawScope.hintIcon() {
    val u = size.width / 100f
    val bulb = disc(50f, 40f, 27f)
    cut(bulb, Color(0xFFFFC21F), Color(0xFF8A4B00))
    flat(poly(30f, 34f, 38f, 19f, 52f, 14f, 44f, 33f), Color(0xFFFFE680))
    flat(poly(64f, 26f, 74f, 42f, 66f, 60f, 56f, 56f), Color(0xFFF59E0B))
    drawPath(
        Path().apply {
            moveTo(41f * u, 50f * u); lineTo(46f * u, 40f * u); lineTo(50f * u, 50f * u); lineTo(54f * u, 40f * u); lineTo(59f * u, 50f * u)
        },
        Color(0xFF8A4B00), style = Stroke(2.8f * u, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
    cut(poly(37f, 62f, 63f, 62f, 61f, 71f, 39f, 71f), Color(0xFF8B5CF6), Color(0xFF3B1480))
    cut(poly(39f, 73f, 61f, 73f, 59f, 81f, 41f, 81f), Color(0xFF6D28D9), Color(0xFF3B1480))
    cut(poly(43f, 83f, 57f, 83f, 50f, 91f), Color(0xFF4C1D95), Color(0xFF2A0C5E))
    flat(poly(37f, 62f, 46f, 62f, 44f, 71f, 39f, 71f), Color(0xFFB69CFB))
    flat(poly(8f, 30f, 19f, 33f, 10f, 38f), Color(0xFFFFD84A))
    flat(poly(92f, 30f, 81f, 33f, 90f, 38f), Color(0xFFFFD84A))
    flat(poly(50f, 3f, 53f, 10f, 47f, 10f), Color(0xFFFFD84A))
}

// --- desfazer: seta verde-água em arco
private fun DrawScope.undoIcon() {
    val u = size.width / 100f
    val rect = Rect(Offset(20f * u, 28f * u), Size(60f * u, 60f * u))
    translate(1.8f * u, 2.6f * u) { drawArc(Shadow, 20f, -200f, false, rect.topLeft, rect.size, style = Stroke(17f * u, cap = StrokeCap.Round)) }
    drawArc(Color(0xFF0B5E57), 20f, -200f, false, rect.topLeft, rect.size, style = Stroke(20f * u, cap = StrokeCap.Round))
    drawArc(Color(0xFF14B8A6), 20f, -200f, false, rect.topLeft, rect.size, style = Stroke(13f * u, cap = StrokeCap.Round))
    drawArc(Color(0xFF5EEAD4), -150f, 70f, false, rect.topLeft, rect.size, style = Stroke(4.5f * u, cap = StrokeCap.Round))
    cut(poly(8f, 60f, 32f, 60f, 20f, 84f), Color(0xFF0D9488), Color(0xFF0B5E57))
    flat(poly(8f, 60f, 20f, 60f, 16f, 72f), Color(0xFF5EEAD4))
}

// --- desistir: bandeira coral
private fun DrawScope.flagIcon() {
    cut(poly(26f, 10f, 33f, 10f, 33f, 92f, 26f, 92f), Color(0xFF8A5A2B), Color(0xFF4A2E12))
    cut(poly(33f, 14f, 84f, 24f, 70f, 40f, 84f, 56f, 33f, 52f), Color(0xFFF43F5E), Color(0xFF8A1030))
    flat(poly(33f, 14f, 60f, 19f, 50f, 33f, 33f, 30f), Color(0xFFFB7185))
    flat(poly(60f, 45f, 74f, 50f, 70f, 40f), Color(0xFFBE123C))
    flat(poly(48f, 28f, 52f, 36f, 44f, 36f), Color(0xFFFFF1F2))
    flat(disc(29.5f, 9f, 5f), Color(0xFFFFC928))
}

// --- nível calma: broto verde
private fun DrawScope.sproutIcon() {
    cut(poly(46f, 56f, 54f, 56f, 54f, 84f, 46f, 84f), Color(0xFF3F7D0A), Color(0xFF1F4A00))
    cut(poly(47f, 62f, 28f, 42f, 12f, 40f, 16f, 58f, 33f, 68f, 47f, 72f), Color(0xFF84CC16), Color(0xFF2F6B00))
    flat(poly(47f, 62f, 28f, 42f, 12f, 40f, 30f, 55f), Color(0xFFBEF264))
    cut(poly(53f, 56f, 62f, 30f, 86f, 20f, 90f, 44f, 72f, 62f, 53f, 68f), Color(0xFF65A30D), Color(0xFF2F6B00))
    flat(poly(53f, 56f, 62f, 30f, 86f, 20f, 72f, 44f), Color(0xFFA3E635))
    cut(poly(14f, 90f, 32f, 74f, 68f, 74f, 86f, 90f), Color(0xFFB4693A), Color(0xFF5C2E0F))
    flat(poly(14f, 90f, 32f, 74f, 42f, 74f, 30f, 90f), Color(0xFFD08A57))
}

// --- nível normal: pata laranja
private fun DrawScope.pawIcon() {
    val edge = Color(0xFF9A3412)
    val body = Color(0xFFFB923C)
    cut(poly(50f, 42f, 66f, 48f, 78f, 62f, 76f, 78f, 62f, 86f, 38f, 86f, 24f, 78f, 22f, 62f, 34f, 48f), body, edge)
    flat(poly(50f, 42f, 34f, 48f, 22f, 62f, 40f, 62f), Color(0xFFFDBA74))
    flat(poly(66f, 48f, 78f, 62f, 76f, 78f, 62f, 62f), Color(0xFFEA580C))
    flat(poly(40f, 62f, 62f, 62f, 76f, 78f, 62f, 86f, 38f, 86f, 24f, 78f), Color(0xFFF97316))
    listOf(Offset(18f, 46f) to 9f, Offset(37f, 26f) to 10f, Offset(63f, 26f) to 10f, Offset(82f, 46f) to 9f).forEach { (c, r) ->
        cut(disc(c.x, c.y, r), body, edge, lift = 1.4f)
        flat(poly(c.x - r * .7f, c.y - r * .1f, c.x - r * .1f, c.y - r * .8f, c.x + r * .3f, c.y - r * .5f, c.x - r * .3f, c.y + r * .2f), Color(0xFFFDBA74))
    }
}

// --- nível esperta: coroa dourada com joias roxas
private fun DrawScope.crownIcon() {
    cut(poly(12f, 74f, 8f, 30f, 32f, 50f, 50f, 18f, 68f, 50f, 92f, 30f, 88f, 74f), Color(0xFFFFC928), Color(0xFF7A4B00))
    flat(poly(12f, 74f, 8f, 30f, 32f, 50f, 30f, 74f), Color(0xFFFFE680))
    flat(poly(88f, 74f, 92f, 30f, 68f, 50f, 70f, 74f), Color(0xFFE5A400))
    flat(poly(50f, 18f, 68f, 50f, 50f, 74f, 32f, 50f), Color(0xFFFFD84A))
    cut(poly(12f, 76f, 88f, 76f, 86f, 88f, 14f, 88f), Color(0xFFE5A400), Color(0xFF7A4B00), lift = 1.2f)
    flat(disc(50f, 52f, 6.5f), Color(0xFF7C3AED))
    flat(disc(28f, 62f, 4.5f), Color(0xFFE11D74))
    flat(disc(72f, 62f, 4.5f), Color(0xFF14B8A6))
    flat(disc(50f, 52f, 2.4f), Color(0xFFC4B5FD))
}

// --- Olena: a cabeça da gata em roxo, com olhos amarelos e a estrelinha na orelha
private fun DrawScope.olenaIcon() {
    val u = size.width / 100f
    cut(poly(16f, 36f, 22f, 8f, 42f, 26f, 58f, 26f, 78f, 8f, 84f, 36f, 88f, 58f, 72f, 84f, 50f, 90f, 28f, 84f, 12f, 58f), Color(0xFF7C3AED), Color(0xFF2E1065))
    flat(poly(22f, 8f, 42f, 26f, 30f, 32f, 16f, 36f), Color(0xFFA78BFA))
    flat(poly(78f, 8f, 84f, 36f, 70f, 30f, 58f, 26f), Color(0xFF5B21B6))
    flat(poly(16f, 36f, 30f, 32f, 42f, 26f, 50f, 44f, 12f, 58f), Color(0xFF8B5CF6))
    flat(poly(88f, 58f, 84f, 36f, 70f, 30f, 62f, 52f), Color(0xFF5B21B6))
    flat(poly(30f, 46f, 44f, 42f, 46f, 56f, 32f, 60f), Color(0xFFFFD84A))
    flat(poly(70f, 46f, 56f, 42f, 54f, 56f, 68f, 60f), Color(0xFFFFC21F))
    flat(poly(37f, 46f, 41f, 45f, 42f, 57f, 38f, 58f), Color(0xFF16082F))
    flat(poly(63f, 46f, 59f, 45f, 58f, 57f, 62f, 58f), Color(0xFF16082F))
    flat(poly(46f, 68f, 54f, 68f, 50f, 74f), Color(0xFFF9A8D4))
    starburst(Offset(78f * u, 20f * u), 11f * u, Color(0xFFFFD84A))
}

// --- Você: estrela amarela de óculos roxos
private fun DrawScope.starIcon() {
    val u = size.width / 100f
    cut(poly(50f, 6f, 62f, 34f, 94f, 38f, 70f, 58f, 78f, 90f, 50f, 74f, 22f, 90f, 30f, 58f, 6f, 38f, 38f, 34f), Color(0xFFFFC928), Color(0xFF7A4B00))
    flat(poly(50f, 6f, 38f, 34f, 6f, 38f, 30f, 58f, 44f, 48f), Color(0xFFFFE680))
    flat(poly(94f, 38f, 70f, 58f, 78f, 90f, 60f, 56f), Color(0xFFE5A400))
    val ring = Stroke(4.2f * u, join = StrokeJoin.Round)
    drawCircle(Color(0xFF6D28D9), 10f * u, Offset(38f * u, 52f * u), style = ring)
    drawCircle(Color(0xFF6D28D9), 10f * u, Offset(62f * u, 52f * u), style = ring)
    drawLine(Color(0xFF6D28D9), Offset(48f * u, 52f * u), Offset(52f * u, 52f * u), 3.6f * u)
    drawCircle(Color(0xFF2E1065), 3f * u, Offset(38f * u, 53f * u))
    drawCircle(Color(0xFF2E1065), 3f * u, Offset(62f * u, 53f * u))
    drawArc(Color(0xFF7A4B00), 20f, 140f, false, Offset(41f * u, 56f * u), Size(18f * u, 14f * u), style = Stroke(2.8f * u, cap = StrokeCap.Round))
}
