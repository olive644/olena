package olenastudy.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.random.Random
import kotlinx.coroutines.delay
import olenastudy.app.domain.profile.AvatarLayers
import olenastudy.app.ui.LocalReduceMotion

/**
 * A piscada do avatar, de 0 (aberto) a 1 (fechado). Fecha depressa, segura um instante e abre mais devagar, como um olho de verdade.
 * O intervalo é sorteado, então dois personagens na mesma tela não piscam juntos, e às vezes são duas seguidas. Só o desenho lê o
 * valor: parado, não custa nada. Com "reduzir movimento", o olho fica aberto.
 */
@Composable
internal fun rememberBlink(enabled: Boolean): Animatable<Float, AnimationVector1D> {
    val lid = remember { Animatable(0f) }
    val reduce = LocalReduceMotion.current
    LaunchedEffect(enabled, reduce) {
        lid.snapTo(0f)
        if (!enabled || reduce) return@LaunchedEffect
        while (true) {
            delay(Random.nextLong(2_200, 5_600))
            repeat(if (Random.nextInt(5) == 0) 2 else 1) {
                lid.animateTo(1f, tween(80, easing = FastOutLinearInEasing))
                delay(50)
                lid.animateTo(0f, tween(150, easing = LinearOutSlowInEasing))
                delay(70)
            }
        }
    }
    return lid
}

/** Verdadeiro dentro da aba de expressões da personalização: o avatar grande encena a expressão escolhida. */
val LocalAvatarActs = androidx.compose.runtime.staticCompositionLocalOf { false }

/**
 * O relógio da encenação, em segundos. Recomeça quando a expressão ([mouth]) muda, espera [wait] ms (cada miniatura entra um pouco
 * depois da outra) e anda a cerca de 30 quadros por segundo. Com "reduzir movimento", fica em zero, que é o rosto parado.
 */
@Composable
internal fun rememberActing(enabled: Boolean, mouth: Int, wait: Int): androidx.compose.runtime.FloatState {
    val time = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val reduce = LocalReduceMotion.current
    LaunchedEffect(enabled, reduce, mouth) {
        time.floatValue = 0f
        if (!enabled || reduce) return@LaunchedEffect
        delay(wait.toLong())
        val start = androidx.compose.runtime.withFrameNanos { it }
        var last = start
        while (true) androidx.compose.runtime.withFrameNanos { now ->
            if (now - last >= 30_000_000L) {
                last = now
                time.floatValue = ((now - start) / 1_000_000L % (olenastudy.app.domain.profile.ExpressionMotion.PERIOD * 1000f).toLong()) / 1000f
            }
        }
    }
    return time
}

/**
 * A pálpebra de papel dos olhos "De lado" (`olhos-0`), os únicos que o avatar usa. Os pontos estão na tela de 296 por 296 da arte: a
 * borda de cima do olho, a de baixo e a linha dos cílios com ele fechado.
 */
internal object AvatarLid {
    const val BROW_DIP = 3f

    class Eye(val top: List<Offset>, val bottom: List<Offset>, val closed: List<Offset>)

    val eyes = listOf(
        Eye(
            top = line(79f, 157f, 81f, 154f, 105f, 150.5f, 124f, 155.5f, 134f, 166f, 141.5f, 184f),
            bottom = line(79f, 157f, 83f, 168f, 86f, 182f, 99f, 193.5f, 117f, 197.5f, 141.5f, 186f),
            closed = line(82f, 174f, 91f, 183f, 104f, 189f, 118f, 190.5f, 130f, 187.5f, 139f, 181f),
        ),
        Eye(
            top = line(165.5f, 184f, 168f, 171f, 180f, 157.5f, 192f, 152.5f, 210f, 153.5f, 228.5f, 158.5f),
            bottom = line(165.5f, 185f, 175f, 192f, 186f, 197f, 211f, 195f, 223f, 183f, 228.5f, 160f),
            closed = line(168f, 180f, 176f, 186f, 188f, 190f, 202f, 189.5f, 215f, 184f, 224f, 174f),
        ),
    )

    private fun line(vararg v: Float) = List(v.size / 2) { Offset(v[it * 2], v[it * 2 + 1]) }

    /** O ponto a [u] (0 a 1) do comprimento horizontal da linha. */
    fun at(line: List<Offset>, u: Float): Offset {
        val x = line.first().x + (line.last().x - line.first().x) * u
        val i = line.indexOfLast { it.x <= x }.coerceIn(0, line.size - 2)
        val a = line[i]
        val b = line[i + 1]
        val k = if (b.x == a.x) 0f else ((x - a.x) / (b.x - a.x)).coerceIn(0f, 1f)
        return Offset(x, a.y + (b.y - a.y) * k)
    }

    /** A beira da pálpebra com o olho fechado até [lid]. */
    fun edge(eye: Eye, lid: Float, u: Float): Offset {
        val from = at(eye.top, u)
        val to = at(eye.closed, u)
        return Offset(from.x + (to.x - from.x) * lid, from.y + (to.y - from.y) * lid)
    }
}

private const val STEPS = 12
private val Lash = Color(0xFF17120F)

/** Desce a pálpebra: o próprio papel do rosto cobre o olho por cima, com um tom de dobra e a linha dos cílios na beira. */
internal fun DrawScope.drawLids(face: ImageBitmap, skinMatrix: FloatArray, left: Float, right: Float, offset: IntOffset, size: IntSize) {
    val scale = size.width / AvatarLayers.HEAD_SIZE
    fun Offset.placed() = Offset(offset.x + x * scale, offset.y + y * scale)
    AvatarLid.eyes.forEachIndexed { side, eye ->
        val lid = if (side == 0) left else right
        if (lid <= 0f) return@forEachIndexed
        val shut = lid > .94f
        val edge = List(STEPS + 1) { AvatarLid.edge(eye, lid, it / STEPS.toFloat()) }
        val cover = Path().apply {
            List(STEPS + 1) { AvatarLid.at(eye.top, it / STEPS.toFloat()) }.forEachIndexed { i, p -> p.placed().let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } }
            // Fechado, o papel cobre também o contorno de baixo, e só a linha dos cílios fica.
            (if (shut) List(STEPS + 1) { AvatarLid.at(eye.bottom, it / STEPS.toFloat()) } else edge).asReversed().forEach { p -> p.placed().let { lineTo(it.x, it.y) } }
            close()
        }
        clipPath(cover) {
            drawIntoCanvas { canvas ->
                val paint = Paint().apply { colorFilter = ColorFilter.colorMatrix(ColorMatrix(skinMatrix)) }
                canvas.saveLayer(Rect(offset.x.toFloat(), offset.y.toFloat(), (offset.x + size.width).toFloat(), (offset.y + size.height).toFloat()), paint)
                drawImage(face, dstOffset = offset, dstSize = size)
                canvas.restore()
            }
            if (!shut) drawPath(cover, Color.Black.copy(alpha = .10f))
        }
        // Mais grossa no meio e fina nas pontas, como o contorno recortado do olho.
        val lash = Path().apply {
            edge.forEachIndexed { i, p -> p.placed().let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } }
            edge.indices.reversed().forEach { i ->
                val u = i / STEPS.toFloat()
                val thick = 1.6f + 4.2f * (4f * u * (1f - u)).coerceIn(0f, 1f)
                (edge[i] + Offset(0f, thick)).placed().let { lineTo(it.x, it.y) }
            }
            close()
        }
        drawPath(lash, Lash)
    }
}
