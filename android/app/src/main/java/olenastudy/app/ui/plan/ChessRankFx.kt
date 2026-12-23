package olenastudy.app.ui.plan

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import olenastudy.app.domain.chess.ChessRank
import olenastudy.app.ui.LocalReduceMotion
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

private fun poly(vararg p: Float) = Path().apply { moveTo(p[0], p[1]); for (i in 2 until p.size step 2) lineTo(p[i], p[i + 1]); close() }

private fun frac(x: Float) = x - kotlin.math.floor(x)

private fun DrawScope.spark(c: Offset, r: Float, color: Color) {
    drawPath(poly(c.x, c.y - r, c.x + r * .36f, c.y, c.x, c.y + r, c.x - r * .36f, c.y), color)
    drawPath(poly(c.x - r, c.y, c.x, c.y - r * .36f, c.x + r, c.y, c.x, c.y + r * .36f), color)
}

private fun DrawScope.diamond(c: Offset, r: Float, color: Color) = drawPath(poly(c.x, c.y - r, c.x + r * .75f, c.y, c.x, c.y + r, c.x - r * .75f, c.y), color)

private val Glint = Color(0xFFFFF3A8)
private val Teal = Color(0xFF3CC4C4)

/**
 * A peça do rank no palco, com um efeito só dela (só quando o rank já foi alcançado; bloqueado fica quieto e apagado):
 * o peão pula e levanta poeira, o cavalo galopa deixando riscos de velocidade, o bispo varre feixes de luz em diagonal, a torre
 * bate o pé e solta pedras, a dama ganha faíscas girando em volta da coroa, o rei pulsa em anéis de brasa e o Grande mestre
 * gira anéis de cristal com estilhaços. Com "Reduzir movimento" fica um quadro parado.
 */
@Composable
internal fun RankStage(rank: ChessRank, locked: Boolean, size: Dp, modifier: Modifier = Modifier, effects: Boolean = true) {
    val reduce = LocalReduceMotion.current || !effects
    val t = if (locked || reduce) .3f else rememberInfiniteTransition(label = "rank-fx").animateFloat(0f, 1f, infiniteRepeatable(tween(2800, easing = LinearEasing)), label = "t").value
    val id = rank.id
    Box(modifier.size(size)) {
        if (!locked && effects) Canvas(Modifier.fillMaxSize()) { withTransform({ scale(this.size.width / 100f, this.size.height / 100f, Offset.Zero) }) { behind(id, t) } }
        RankShield(
            rank, size, Modifier.graphicsLayer {
                val px = this.size.width
                if (locked || reduce) return@graphicsLayer
                when (id) {
                    0 -> { val hop = abs(sin(t * 2f * PI.toFloat() * 2f)); translationY = -hop * px * .07f; scaleY = 1f + (1f - hop) * (1f - hop) * -.05f; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(.5f, 1f) }
                    1 -> { rotationZ = sin(t * 2f * PI.toFloat()) * 5f; translationX = sin(t * 2f * PI.toFloat()) * px * .02f }
                    2 -> { val s = 1f + sin(t * 2f * PI.toFloat()) * .02f; scaleX = s; scaleY = s }
                    3 -> { val u = frac(t * 2f); if (u < .25f) translationX = sin(u * 220f) * px * .014f * (1f - u / .25f) }
                    4 -> translationY = sin(t * 2f * PI.toFloat()) * px * .02f
                    5 -> { val s = 1f + (sin(t * 4f * PI.toFloat()) + 1f) * .018f; scaleX = s; scaleY = s }
                    else -> { translationY = sin(t * 2f * PI.toFloat()) * px * .015f; val s = 1f + sin(t * 4f * PI.toFloat()) * .015f; scaleX = s; scaleY = s }
                }
            },
            locked = locked,
        )
        if (!locked && effects) Canvas(Modifier.fillMaxSize()) { withTransform({ scale(this.size.width / 100f, this.size.height / 100f, Offset.Zero) }) { front(id, t) } }
    }
}

/** O que fica atrás da peça (feixes, anéis, raios), no quadro de 100 por 100. */
private fun DrawScope.behind(id: Int, t: Float) {
    when (id) {
        // Bispo: dois feixes de luz girando devagar, em diagonal.
        2 -> for (k in 0..1) {
            val a = -45f + k * 180f + sin(t * 2f * PI.toFloat()) * 18f
            val c = Offset(50f, 40f)
            fun at(deg: Float, r: Float) = Offset(c.x + cos(Math.toRadians(deg.toDouble())).toFloat() * r, c.y + sin(Math.toRadians(deg.toDouble())).toFloat() * r)
            drawPath(poly(c.x, c.y, at(a - 7f, 64f).x, at(a - 7f, 64f).y, at(a + 7f, 64f).x, at(a + 7f, 64f).y), Glint.copy(alpha = .28f + .12f * sin(t * 6.28f)))
        }
        // Rei: anéis de brasa que se abrem e raios lentos.
        5 -> {
            for (k in 0..2) {
                val u = frac(t + k / 3f)
                drawCircle(Color(0xFFFF8E9E).copy(alpha = (1f - u) * .55f), 20f + 30f * u, Offset(50f, 42f), style = Stroke(2.4f * (1f - u) + .6f))
            }
            for (k in 0 until 8) {
                val a = Math.toRadians((k * 45.0 + t * 90.0))
                val x = 50f + cos(a).toFloat() * 46f
                val y = 42f + sin(a).toFloat() * 46f
                drawPath(poly(50f, 42f, x - 3f, y, x + 3f, y + 3f), Color(0xFFFFC928).copy(alpha = .22f))
            }
        }
        // Grande mestre: dois anéis de cristal girando em sentidos opostos.
        6 -> {
            drawCircle(Color(0xFF6FE8FF).copy(alpha = .35f), 44f, Offset(50f, 42f), style = Stroke(1.6f))
            drawCircle(Color(0xFFD6FBFF).copy(alpha = .35f), 38f, Offset(50f, 42f), style = Stroke(1f))
            for (k in 0 until 8) {
                val dir = if (k % 2 == 0) 1f else -1f
                val a = Math.toRadians((k * 45.0 + dir * t * 360.0))
                val r = if (k % 2 == 0) 44f else 38f
                diamond(Offset(50f + cos(a).toFloat() * r, 42f + sin(a).toFloat() * r), 2.8f + 1.4f * sin(t * 12.56f + k), Color(0xFF6FE8FF).copy(alpha = .9f))
            }
        }
    }
}

/** O que passa na frente da peça (poeira, riscos, pedras, faíscas). */
private fun DrawScope.front(id: Int, t: Float) {
    when (id) {
        // Peão: poeira quando ele pousa.
        0 -> {
            val u = frac(t * 2f)
            for (k in 0 until 6) {
                val side = if (k % 2 == 0) -1f else 1f
                val reach = 8f + (k / 2) * 7f
                diamond(Offset(50f + side * (reach + 14f * u), 90f - 7f * u * (1f + k / 3f)), 2.4f * (1f - u * .5f), Color(0xFFE6D9C0).copy(alpha = (1f - u) * .9f))
            }
        }
        // Cavalo: três riscos de velocidade e faíscas atrás.
        1 -> {
            val u = frac(t * 1.5f)
            for (k in 0 until 3) {
                val y = 34f + k * 11f
                val x = 4f + ((u + k * .3f) % 1f) * 26f
                drawLine(Glint.copy(alpha = .8f * (1f - (x - 4f) / 26f)), Offset(x, y), Offset(x + 12f, y), strokeWidth = 2.4f)
            }
            spark(Offset(16f + 6f * sin(t * 12f), 70f), 3f, Glint.copy(alpha = .8f))
        }
        // Dama: faíscas girando em volta da cabeça, passando por trás e pela frente.
        4 -> for (k in 0 until 6) {
            val a = 2.0 * PI * (t + k / 6.0)
            val depth = sin(a).toFloat()
            spark(Offset(50f + cos(a).toFloat() * 34f, 28f + depth * 9f), 2.8f + 1.8f * (depth + 1f) / 2f, Glint.copy(alpha = .55f + .4f * (depth + 1f) / 2f))
        }
        // Torre: pedras que voam depois da batida e fissuras no chão.
        3 -> {
            val u = frac(t * 2f)
            if (u < .7f) {
                val v = u / .7f
                for (k in 0 until 5) {
                    val x = 50f + (k - 2) * 15f * (.5f + v)
                    val y = 88f - 44f * v + 62f * v * v
                    drawRect(Color(0xFFB9B2C4).copy(alpha = 1f - v), Offset(x - 2f, y - 2f), androidx.compose.ui.geometry.Size(4f, 4f))
                }
            }
            val crack = Color(0xFF3A2D52).copy(alpha = .8f)
            drawLine(crack, Offset(30f, 92f), Offset(34f, 95f), strokeWidth = 1.4f)
            drawLine(crack, Offset(34f, 95f), Offset(38f, 93f), strokeWidth = 1.4f)
            drawLine(crack, Offset(62f, 93f), Offset(66f, 96f), strokeWidth = 1.4f)
        }
        // Rei: brasas subindo.
        5 -> for (k in 0 until 4) {
            val u = frac(t + k * .25f)
            diamond(Offset(36f + k * 9f, 80f - 60f * u), 2.2f, Color(0xFFFFC928).copy(alpha = 1f - u))
        }
        // Grande mestre: estrelas de cristal piscando.
        6 -> for (k in 0 until 3) {
            val p = (sin(t * 6.28f * 2f + k * 2.1f) + 1f) / 2f
            spark(Offset(20f + k * 30f, 14f + (k % 2) * 8f), 4.5f * max(p, .15f), Color(0xFFD6FBFF).copy(alpha = p))
        }
    }
}
