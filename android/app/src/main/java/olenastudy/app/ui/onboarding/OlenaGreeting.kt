package olenastudy.app.ui.onboarding

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin
import olenastudy.app.ui.components.GlyphColors
import olenastudy.app.ui.components.drawPaperText
import olenastudy.app.ui.components.paperCanWrite
import olenastudy.app.ui.components.paperLetterWidth
import olenastudy.app.ui.plan.PaperBurst
import olenastudy.app.sound.OnboardingSounds
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.ManropeFamily

/** Quanto a cena dura: a chegada e mais três segundos e pouco de dança. */
internal const val GREET_SCENE_MS = 4_800L

private val Ink = GlyphColors(Color(0xFF292432), Color(0xFFD9C7A3))
private val Purple = GlyphColors(Color(0xFF7C3AED), Color(0xFF4B209B))

/** O nome em linhas de papel: junta as palavras curtas e deixa cada comprida na sua linha. */
internal fun greetingLines(name: String): List<String> {
    val lines = mutableListOf<String>()
    for (word in "${name.trim()}!".split(Regex("\\s+"))) {
        val last = lines.lastOrNull()
        if (last != null && last.length + 1 + word.length <= 11) lines[lines.lastIndex] = "$last $word" else lines += word
    }
    return lines
}

/** Depois do nome: a Olena vem saltando do fundo até a frente e dança, com "Prazer em te conhecer" em letras de papel. Segue para a próxima tela sozinha. [at] congela o segundo. */
@Composable
internal fun GreetScreen(name: String, at: Float? = null, onNext: () -> Unit) {
    val still = LocalReduceMotion.current || LocalInspectionMode.current
    var clock by remember { mutableFloatStateOf(at ?: if (still) GREET_LAND + 2.15f else 0f) }
    LaunchedEffect(at, still) {
        if (at != null || still) return@LaunchedEffect
        val start = withFrameNanos { it }
        while (true) withFrameNanos { clock = (it - start) / 1_000_000_000f }
    }
    // A cena passa sozinha: dá tempo de ela chegar, o nome entrar e a dança acontecer.
    val next by rememberUpdatedState(onNext)
    LaunchedEffect(Unit) { if (at == null) { delay(GREET_SCENE_MS); next() } }
    if (!LocalReduceMotion.current) name.count { !it.isWhitespace() }.let { letters ->
        SoundOnce("onb-greet-$letters") { OnboardingSounds.greet(GREET_HOP.toDouble(), GREET_LAND.toDouble(), letters) }
    } else SoundOnce("onb-line-0", render = OnboardingSounds::hello)
    val landed by remember { derivedStateOf { clock >= GREET_LAND } }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            GreetingTitle(name) { clock }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(bottom = 56.dp), contentAlignment = Alignment.BottomCenter) {
                val side = min(maxWidth, maxHeight)
                val depth = maxHeight * .34f
                Box(
                    Modifier.size(side).graphicsLayer {
                        val near = greetNear(clock)
                        val scale = 1f / (1f + 2.3f * (1f - near))
                        scaleX = scale; scaleY = scale
                        translationY = -depth.toPx() * (1f - scale) / .7f
                        alpha = (clock / .16f).coerceIn(0f, 1f)
                        transformOrigin = TransformOrigin(.5f, 1f)
                    },
                ) {
                    // A sombra fica no chão e encolhe enquanto ela está no ar.
                    Canvas(Modifier.fillMaxSize()) {
                        val k = 1f + olenaGreeting(clock).hop / 170f
                        val w = size.width * .27f * k; val h = size.width * .034f * k
                        val c = Offset(size.width * .465f, size.height * .982f)
                        drawPath(Path().apply {
                            moveTo(c.x - w, c.y); lineTo(c.x - w * .68f, c.y - h * .8f); lineTo(c.x + w * .1f, c.y - h); lineTo(c.x + w * .74f, c.y - h * .7f)
                            lineTo(c.x + w, c.y + h * .1f); lineTo(c.x + w * .62f, c.y + h * .85f); lineTo(c.x - w * .2f, c.y + h); lineTo(c.x - w * .76f, c.y + h * .7f); close()
                        }, Color(0xFFD9C7A3).copy(alpha = .75f))
                    }
                    OlenaFigure(Modifier.offset(x = side * .035f).size(side)) { olenaGreeting(clock) }
                }
            }
        }
        PaperBurst(if (landed) 1 else 0, Modifier.fillMaxSize())
    }
}

/** Cada letra cai no lugar com um quique; as do nome esperam ela chegar e depois ondulam. */
@Composable
private fun GreetingTitle(name: String, time: () -> Float) {
    val said = Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "Prazer em te conhecer, $name!"; heading(); liveRegion = LiveRegionMode.Polite }
    BoxWithConstraints(said.padding(top = 14.dp)) {
        val lines = remember(name) { greetingLines(name) }
        val paper = paperCanWrite(name) && lines.size <= 3
        fun fit(line: String, limit: Float) = (maxWidth.value / (line.length * .5412f + .1f)).coerceAtMost(limit)
        val lead = listOf("Prazer em te", "conhecer,")
        val leadHeight = fit(lead[0], 56f)
        val nameHeight = lines.minOf { fit(it, if (lines.size == 1) 84f else 62f) }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            lead.forEachIndexed { i, line -> PaperRow(line, Ink, leadHeight, .12f + i * .4f, .04f, 0f, time) }
            if (paper) lines.forEachIndexed { i, line -> PaperRow(line, Purple, nameHeight, GREET_LAND - .1f + i * .22f, .06f, 1f, time) }
            else Text("$name!", Modifier.fillMaxWidth().padding(top = 6.dp), color = Purple.face, fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 34.sp, lineHeight = 40.sp, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun PaperRow(line: String, colors: GlyphColors, height: Float, start: Float, each: Float, swing: Float, time: () -> Float) {
    Canvas(Modifier.fillMaxWidth().height((height * .98f).dp)) {
        val h = height.dp.toPx()
        val letter = paperLetterWidth(h)
        val left = (size.width - line.length * letter) / 2f
        line.forEachIndexed { i, ch ->
            val t = time() - start - i * each
            if (ch == ' ' || t <= 0f) return@forEachIndexed
            // Mola: passa um pouco do lugar e assenta.
            val spring = 1f - 2f.pow(-9f * t) * kotlin.math.cos(t * 13f)
            val ripple = swing * (t - .8f).coerceIn(0f, 1f) * sin((time() * .9f - i * .11f) * 2f * PI.toFloat())
            val x = left + (i + .5f) * letter
            withTransform({
                translate(0f, -h * .5f * (1f - spring) + h * .035f * ripple)
                rotate(2.5f * ripple, Offset(x, h * .6f))
                scale(spring.coerceAtLeast(0f), spring.coerceAtLeast(0f), Offset(x, h * .6f))
            }) { drawPaperText(ch.toString(), x, 0f, h, 0f, colors) }
        }
    }
}
