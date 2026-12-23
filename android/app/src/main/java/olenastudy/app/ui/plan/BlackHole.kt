package olenastudy.app.ui.plan

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

internal const val SwallowMillis = 3600

/** Ponto da animação em que tudo já sumiu: é aí que o conteúdo é apagado de verdade, por baixo do preto. */
internal const val GoneAt = .9f

internal const val Columns = 36
internal const val Rows = 72

private fun smooth(value: Float): Float {
    val t = value.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/** Onde está o buraco: nasce embaixo e, depois de formado, sobe até o meio. */
internal fun holeAt(progress: Float, width: Float, height: Float) =
    Offset(width / 2f, height * (.96f - .5f * smooth((progress - .24f) / .6f)))

/** Até onde a gravidade já alcança. No fim passa da diagonal, e nada da tela escapa. */
private fun reachAt(progress: Float, width: Float, height: Float) =
    smooth((progress - .2f) / .66f) * (hypot(width, height) * 1.1f + width * .7f)

/**
 * A tela vira uma malha: cada vértice alcançado gira em volta do buraco e cai para o centro dele.
 * Escreve x, y de [Columns] + 1 por [Rows] + 1 vértices em [out].
 */
internal fun warpMesh(progress: Float, width: Float, height: Float, out: FloatArray) {
    val hole = holeAt(progress, width, height)
    val reach = reachAt(progress, width, height)
    val band = width * .7f
    var index = 0
    for (row in 0..Rows) for (column in 0..Columns) {
        val dx = width * column / Columns - hole.x
        val dy = height * row / Rows - hole.y
        val pull = smooth((reach - hypot(dx, dy)) / band)
        val keep = (1f - pull) * (1f - pull)
        val angle = pull * pull * 4.2f
        out[index++] = hole.x + (dx * cos(angle) - dy * sin(angle)) * keep
        out[index++] = hole.y + (dx * sin(angle) + dy * cos(angle)) * keep
    }
}

/** A foto da tela sendo engolida: tremor, escuridão subindo de baixo, buraco formando e a queda. */
@Composable
internal fun SwallowScene(shot: Bitmap, progress: () -> Float, modifier: Modifier) {
    val mesh = remember { FloatArray((Columns + 1) * (Rows + 1) * 2) }
    Canvas(modifier) {
        val p = progress()
        drawRect(Color(0xFF05020C))
        // Treme cada vez mais forte enquanto o buraco se forma e sossega quando já engoliu quase tudo.
        val shake = size.width * .022f * smooth(p / .26f) * (1f - smooth((p - .62f) / .28f))
        warpMesh(p, size.width, size.height, mesh)
        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            native.save()
            native.translate(sin(p * 431f) * shake, cos(p * 367f) * shake)
            native.drawBitmapMesh(shot, Columns, Rows, mesh, 0, null, 0, null)
            native.restore()
        }
        // A escuridão sobe de baixo, de um lado ao outro.
        val edge = size.height * (1.05f - 1.5f * smooth(p / .85f))
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0xF205020C)), startY = edge, endY = edge + size.height * .42f))
        singularity(p)
    }
}

private fun DrawScope.singularity(p: Float) {
    val center = holeAt(p, size.width, size.height)
    val formed = smooth((p - .05f) / .25f)
    val core = size.width * (.24f * formed + .2f * smooth((p - .3f) / .5f)) * (1f - smooth((p - .88f) / .09f))
    if (core <= 1f) return
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFB347).copy(alpha = .9f), Color(0xFF7C3AED).copy(alpha = .75f), Color.Transparent), center, core * 2.4f), core * 2.4f, center)
    // Disco de acreção: traços que giram mais rápido quanto mais perto do centro, achatados como um anel visto de lado.
    val tones = listOf(Color(0xFF7C3AED), Color(0xFFEC4899), Color(0xFFFF8A3D), Color(0xFFFFC928), Color(0xFFFFF1C2))
    tones.forEachIndexed { ring, color ->
        val radius = core * (2.1f - ring * .22f)
        val squash = radius * .42f
        rotate(-12f, center) {
            repeat(4) { arc ->
                val start = arc * 90f + ring * 37f + p * 1500f * (1f + ring * .45f)
                drawArc(color.copy(alpha = .9f), start % 360f, 52f, false, center - Offset(radius, squash), Size(radius * 2, squash * 2), style = Stroke(core * .07f))
            }
        }
    }
    repeat(60) { n ->
        val life = 1f - ((p * 3.4f + n * .137f) % 1f)
        val angle = n * 2.4f + (1f - life) * 9f
        val out = core * (1f + 3f * life)
        val spot = center + Offset(cos(angle) * out, sin(angle) * out * .7f)
        drawLine(tones[n % tones.size].copy(alpha = 1f - life * .6f), spot, spot + Offset(-sin(angle), cos(angle) * .7f) * (core * .16f * (1f - life) + 3f), 4f)
    }
    drawCircle(Color.Black, core, center)
    drawCircle(Color(0xFFFFF1C2), core * 1.03f, center, style = Stroke(core * .04f))
    drawCircle(Color(0xFFFF8A3D).copy(alpha = .55f), core * 1.12f, center, style = Stroke(core * .09f))
}

/** Quem manda engolir. Vive na raiz do app, então a animação continua mesmo depois que a tela apagada some. */
internal class BlackHoleState(private val scope: CoroutineScope) {
    var progress by mutableFloatStateOf(0f)
        private set
    var shot by mutableStateOf<Bitmap?>(null)
        private set
    var armed by mutableStateOf(false)
        private set
    var capture: suspend () -> Bitmap? = { null }

    fun start(gone: () -> Unit) {
        if (armed || shot != null) return
        scope.launch {
            delay(320) // A folha de confirmação termina de descer antes da foto.
            armed = true
            withFrameNanos { }
            withFrameNanos { }
            val image = capture()
            armed = false
            if (image == null) {
                gone()
                return@launch
            }
            progress = 0f
            shot = image
            var done = false
            animate(0f, 1f, animationSpec = tween(SwallowMillis, easing = LinearEasing)) { value, _ ->
                progress = value
                if (!done && value >= GoneAt) { done = true; gone() }
            }
            if (!done) gone()
            shot = null
        }
    }
}

internal val LocalBlackHole = staticCompositionLocalOf<BlackHoleState?> { null }

/** Envolve o app inteiro: fotografa a tela e desenha o buraco negro por cima de tudo, até das barras. */
@Composable
internal fun BlackHoleHost(content: @Composable () -> Unit) {
    val scope = rememberCoroutineScope()
    val state = remember { BlackHoleState(scope) }
    val layer = rememberGraphicsLayer()
    state.capture = { runCatching { layer.toImageBitmap().asAndroidBitmap() }.getOrNull() }
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().drawWithContent {
            if (state.armed) {
                layer.record { this@drawWithContent.drawContent() }
                drawLayer(layer)
            } else drawContent()
        }) {
            CompositionLocalProvider(LocalBlackHole provides state) { content() }
        }
        state.shot?.let { image ->
            BackHandler { }
            SwallowScene(
                image, { state.progress },
                Modifier.fillMaxSize()
                    .graphicsLayer { alpha = 1f - smooth((state.progress - .92f) / .08f) }
                    .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } },
            )
        }
    }
}
