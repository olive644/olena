package olenastudy.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import olenastudy.app.R
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.PaperButton
import olenastudy.app.ui.components.PaperButtonStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.plan.PaperBurst

/** Convite às descobertas. O destino será conectado quando a experiência estiver disponível. */
@Composable
internal fun HomeDiscoveryInvitation(onContinue: (() -> Unit)?, modifier: Modifier = Modifier, entranceVisible: Boolean = true, entranceKey: Int = 0,
    topInset: Dp = 0.dp, onLeap: () -> Unit = {}) {
    val motion = rememberDiscoveryEntrance(entranceVisible, entranceKey)
    val still = LocalReduceMotion.current
    val leap = remember { Animatable(0f) }
    var landed by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    // Um toque só: a Olena pega impulso, salta e só então o plano abre.
    fun go() {
        if (leap.isRunning) return
        val next = onContinue ?: return
        onLeap()
        scope.launch {
            if (!still) {
                leap.animateTo(1f, tween(820, easing = LinearEasing))
                landed++
            }
            next()
            delay(500)
            leap.snapTo(0f)
        }
    }
    Column(
        modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // [topInset] é o que a saudação ocupa à esquerda: o tamanho dos discos vem do que sobra abaixo dela,
        // e a trilha usa a altura toda para nascer no alto à direita.
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
            val artWidth = minOf(340.dp, maxWidth, (maxHeight - topInset) * (TrailWidth / TrailMinHeight))
            val unit = artWidth / TrailWidth
            val height = maxOf(TrailMinHeight, maxHeight / unit)
            PracticePaperTrail(motion, height, { leap.value }, Modifier.size(artWidth, unit * height))
            PaperBurst(landed, Modifier.matchParentSize())
        }
        Spacer(Modifier.height(12.dp))
        PaperButton(
            "Vamos lá!", ::go,
            Modifier.widthIn(max = 440.dp).fillMaxWidth(),
            style = PaperButtonStyle.Accent,
            enabled = onContinue != null,
            trailing = { Image(painterResource(R.drawable.ic_paper_arrow), null, Modifier.size(24.dp)) },
        )
    }
}

private const val TrailWidth = 310f
private const val TrailMinHeight = 492f
private val DiscFace = Color(0xFF7C3AED)
private val DiscBase = Color(0xFF4B209B)
private val DiscFacet = Color(0xFFA67BF1)

@Composable
private fun PracticePaperTrail(motion: DiscoveryEntrance, height: Float, leap: () -> Float, modifier: Modifier) {
    val colors = OlenaTheme.colors
    val stops = DiscoveryStops
    val ys = List(stops.size) { 48f + it * (height - 66f - 48f) / (stops.size - 1) }
    val last = stops.last()
    val lastY = ys.last()
    BoxWithConstraints(
        modifier
            // Some no alto: o começo da trilha se apaga até virar o fundo da página.
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(Brush.verticalGradient(0f to Color.Transparent, 1f to Color.Black, startY = 0f,
                    endY = size.width / TrailWidth * 150f), blendMode = BlendMode.DstIn)
            }
            .testTag("discovery-trail")
            .semantics { contentDescription = "Olena com as patinhas juntas sobre o último círculo da trilha de descobertas" },
    ) {
        val unit = maxWidth / TrailWidth
        Canvas(Modifier.fillMaxSize()) {
            scale(size.width / TrailWidth, size.height / height, pivot = Offset.Zero) {
                val trail = Path().apply {
                    moveTo(stops[0].x + 6f, -40f)
                    cubicTo(stops[0].x + 8f, -10f, stops[0].x + 4f, ys[0], stops[0].x, ys[0] + 18f)
                    // Curva suave que passa por todos os discos, sem tangentes retas, para a trilha ficar torta.
                    for (i in 1 until stops.size) {
                        val before = maxOf(i - 2, 0); val after = minOf(i + 1, stops.size - 1)
                        cubicTo(stops[i - 1].x + (stops[i].x - stops[before].x) / 4f, ys[i - 1] + 18f + (ys[i] - ys[before]) / 4f,
                            stops[i].x - (stops[after].x - stops[i - 1].x) / 4f, ys[i] + 18f - (ys[after] - ys[i - 1]) / 4f,
                            stops[i].x, ys[i] + 18f)
                    }
                }
                val measure = PathMeasure().apply { setPath(trail, false) }
                val revealed = Path()
                measure.getSegment(0f, measure.length * motion.trail.value, revealed, true)
                drawPath(revealed, colors.line.copy(alpha = if (colors.isDark) .65f else .55f),
                    style = Stroke(width = 83f, cap = StrokeCap.Round))
                drawPath(revealed, colors.soft, style = Stroke(width = 68f, cap = StrokeCap.Round))
                stops.forEachIndexed { index, stop ->
                    val (x, y) = stop.x to ys[index]
                    val arrival = motion.circles[index].value
                    val opacity = arrival.coerceIn(0f, 1f)
                    translate(top = (1f - arrival) * 28f) {
                    rotate((1f - arrival) * if (index % 2 == 0) -8f else 8f, Offset(x, y)) {
                    scale(.65f + .35f * arrival, .65f + .35f * arrival, Offset(x, y)) {
                    drawOval(DiscBase.copy(alpha = opacity), Offset(x - 45f, y - 23f), Size(90f, 62f))
                    drawOval(DiscFace.copy(alpha = opacity), Offset(x - 45f, y - 32f), Size(90f, 59f))
                    val fold = Path().apply {
                        moveTo(x - 39f, y - 17f); lineTo(x - 17f, y - 30f)
                        lineTo(x + 10f, y - 30f); lineTo(x - 37f, y + 10f); close()
                    }
                    drawPath(fold, DiscFacet.copy(alpha = opacity * .65f))
                    translate(x, y - 3f) { scale(.95f, .95f, Offset.Zero) { discoveryGlyph(stop.glyph, DiscBase, opacity) } }
                    }
                    }
                    }
                }
                val landing = motion.olena.value.coerceIn(0f, 1f)
                val sparkle = (1f - abs(landing * 2f - 1f)).coerceIn(0f, 1f)
                listOf(-39f to -49f, 58f to -40f, 38f to -86f).forEachIndexed { index, (dx, dy) ->
                    val (x, y) = (last.x + dx) to (lastY + dy)
                    val radius = 3f + sparkle * 4f
                    val star = Path().apply {
                        moveTo(x, y - radius); lineTo(x + radius * .35f, y - radius * .35f)
                        lineTo(x + radius, y); lineTo(x + radius * .35f, y + radius * .35f)
                        lineTo(x, y + radius); lineTo(x - radius * .35f, y + radius * .35f)
                        lineTo(x - radius, y); lineTo(x - radius * .35f, y - radius * .35f); close()
                    }
                    drawPath(star, (if (index == 1) colors.violet else colors.yellow).copy(alpha = sparkle))
                }
            }
        }
        Image(
            painterResource(R.drawable.art_olena_widget_pleading), null,
            Modifier.offset(unit * (last.x - 55f), unit * (lastY - 127f)).size(unit * 124f).graphicsLayer {
                val landing = motion.olena.value
                alpha = landing.coerceIn(0f, 1f)
                transformOrigin = TransformOrigin(.5f, 1f)
                scaleX = .55f + .45f * landing; scaleY = scaleX
                translationY = (unit * 22f).toPx() * (1f - landing)
                rotationZ = -12f * (1f - landing)
                val t = leap()
                if (t > 0f) {
                    // Agacha, dispara para o alto girando e mergulha de volta, crescendo na direção de quem toca.
                    val crouch = if (t < .24f) sin(t / .24f * PI.toFloat()) else 0f
                    val air = ((t - .2f) / .8f).coerceIn(0f, 1f)
                    val arc = sin(air * PI.toFloat())
                    scaleX = 1f + crouch * .2f + air * .34f
                    scaleY = 1f - crouch * .28f + air * .34f + arc * .12f
                    translationY = -(unit * 150f).toPx() * arc + (unit * 8f).toPx() * crouch
                    translationX = -(unit * 46f).toPx() * arc
                    rotationZ = -18f * arc
                }
            },
        )
    }
}
