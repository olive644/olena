package olenastudy.app.ui.plan

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import olenastudy.app.R
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay
import olenastudy.app.domain.plan.PlanRules
import olenastudy.app.domain.plan.PlanStep
import olenastudy.app.domain.plan.PlanSubjects
import olenastudy.app.sound.PlanSounds
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.paperPanel

/** Quanto dura a montagem da estrela, antes de o caminho começar a descer. */
internal const val GatherSeconds = 3.9f
private const val ChargeAt = 2.75f
private const val LaunchAt = 3.4f
private const val Flight = .5f

/** O que a estrela recolhe: cada ficha vira facetas dela. */
private fun factsOf(draft: PlanDraft): List<Pair<String, Color>> {
    val count = draft.count.coerceIn(PlanRules.MIN_SESSIONS, PlanRules.maxSessions(LocalDate.now(), draft.date?.let(LocalDate::parse)))
    return buildList {
        add(PlanSubjects.of(draft.subject).name to Color(0xFF7C3AED))
        draft.topics.take(5).forEachIndexed { index, topic -> add(topic to TopicColors[index]) }
        draft.exam?.let { add(it to Color(0xFF0FB5AE)) }
        add((if (count == 1) "1 sessão" else "$count sessões") to Color(0xFF22A559))
    }
}

/** Momento, em segundos, em que a ficha [index] de [total] encaixa na estrela. */
private fun landing(index: Int, total: Int) = .75f + index * (1.9f / total)

private class Cue(val at: Float, val key: String, val render: () -> ShortArray)

/**
 * O começo da montagem. Primeiro cada resposta voa e encaixa como uma faceta de uma estrela de papel; a estrela
 * carrega e dispara. Quem desenha o caminho é a própria tela do plano, em [PlanRoads].
 */
@Composable
internal fun PlanBuilding(draft: PlanDraft, onDone: () -> Unit, start: Float = 0f, onSound: (String, () -> ShortArray) -> Unit = { _, _ -> }) {
    val reduce = LocalReduceMotion.current
    val done by rememberUpdatedState(onDone)
    val sound by rememberUpdatedState(onSound)
    val facts = remember(draft) { factsOf(draft) }
    val total = GatherSeconds
    var time by remember { mutableFloatStateOf(start) }
    LaunchedEffect(Unit) {
        if (reduce) { time = total; delay(1400); done(); return@LaunchedEffect }
        val cues = facts.indices.map { Cue(landing(it, facts.size), "plan-facet-$it") { PlanSounds.facet(it) } } +
            Cue(ChargeAt, "plan-charge", PlanSounds::charge) + Cue(LaunchAt, "plan-launch", PlanSounds::launch)
        var next = cues.indexOfFirst { it.at > start }.let { if (it < 0) cues.size else it }
        var first = 0L
        while (time < total) {
            withFrameNanos { now ->
                if (first == 0L) first = now - (start * 1e9).toLong()
                time = (now - first) / 1e9f
            }
            while (next < cues.size && cues[next].at <= time) cues[next].let { sound(it.key, it.render); next++ }
        }
        done()
    }
    Box(Modifier.fillMaxSize().clipToBounds()) {
        Stardust(time)
        Gathering(facts, time)
        // Clarão no disparo.
        val flash = (1f - kotlin.math.abs(time - (GatherSeconds - .04f)) / .22f).coerceIn(0f, 1f)
        if (flash > 0f) Canvas(Modifier.fillMaxSize()) { drawRect(Color(0xFFFFE27A).copy(alpha = flash * .55f)) }
        val message = when {
            time < 1.3f -> "Lendo seus tópicos…"
            time < ChargeAt -> "Encaixando as peças…"
            time < LaunchAt -> "Acendendo sua estrela…"
            else -> "Abrindo o caminho…"
        }
        Text(message, Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = 26.dp).semantics { liveRegion = LiveRegionMode.Polite },
            color = OlenaTheme.colors.text, textAlign = TextAlign.Center, fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
    }
}

/** Poeira de papel ao fundo, piscando e subindo devagar. */
@Composable
private fun Stardust(time: Float) {
    Canvas(Modifier.fillMaxSize()) {
        repeat(34) { i ->
            val x = (i * 0.61803f % 1f) * size.width
            val y = ((i * 0.75488f - time * (.012f + (i % 4) * .006f)) % 1f + 1f) % 1f * size.height
            val twinkle = .5f + .5f * sin(time * (2f + i % 3) + i)
            sparkle(Offset(x, y), (2f + i % 3 * 1.4f).dp.toPx() * (.6f + .4f * twinkle), TopicColors[i % 6].copy(alpha = .18f + .42f * twinkle))
        }
    }
}

private fun DrawScope.sparkle(c: Offset, r: Float, color: Color) {
    drawPath(Path().apply {
        moveTo(c.x, c.y - r); lineTo(c.x + r * .28f, c.y - r * .28f); lineTo(c.x + r, c.y); lineTo(c.x + r * .28f, c.y + r * .28f)
        lineTo(c.x, c.y + r); lineTo(c.x - r * .28f, c.y + r * .28f); lineTo(c.x - r, c.y); lineTo(c.x - r * .28f, c.y - r * .28f); close()
    }, color)
}

/** A estrela facetada: dez triângulos, claro e escuro alternados. [facet] diz quanto de cada um já chegou. */
private fun DrawScope.paperStar(c: Offset, r: Float, spin: Float, facet: (Int) -> Float) {
    fun point(k: Int, reach: Float, around: Offset): Offset {
        val angle = -1.5708f + spin + k * .628318f
        val length = reach * (if (k % 2 == 0) 1f else .46f)
        return around + Offset(cos(angle) * length, sin(angle) * length)
    }
    repeat(10) { k ->
        fun triangle(around: Offset, reach: Float) = Path().apply {
            moveTo(around.x, around.y)
            point(k, reach, around).let { lineTo(it.x, it.y) }
            point(k + 1, reach, around).let { lineTo(it.x, it.y) }
            close()
        }
        // O lugar vazio, à espera.
        drawPath(triangle(c, r), Color(0xFF7C3AED).copy(alpha = .14f), style = Stroke(1.5.dp.toPx()))
        val arrived = facet(k)
        if (arrived <= 0f) return@repeat
        val away = (1f - arrived) * r * 1.6f
        val angle = -1.5708f + spin + (k + .5f) * .628318f
        val from = c + Offset(cos(angle) * away, sin(angle) * away)
        val tone = if (k % 2 == 0) Color(0xFFFFD83D) else Color(0xFFF5AC0B)
        rotate((1f - arrived) * 120f, from) { drawPath(triangle(from, r), tone.copy(alpha = arrived.coerceIn(0f, 1f))) }
    }
    if (facet(0) >= 1f) drawPath(Path().apply {
        moveTo(c.x, c.y); point(0, r * .9f, c).let { lineTo(it.x, it.y) }; point(9, r * .9f, c).let { lineTo(it.x, it.y) }; close()
    }, Color.White.copy(alpha = .4f))
}

/** As fichas entram em espiral, encaixam na estrela, ela gira, carrega e dispara para o começo do caminho. */
@Composable
private fun Gathering(facts: List<Pair<String, Color>>, time: Float) {
    val colors = OlenaTheme.colors
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val width = maxWidth
        val height = maxHeight
        val centerY = height * .46f
        val landed = facts.indices.count { time >= landing(it, facts.size) }
        val charge = ((time - ChargeAt) / (LaunchAt - ChargeAt)).coerceIn(0f, 1f)
        val launch = FastOutSlowInEasing.transform(((time - LaunchAt) / Flight).coerceIn(0f, 1f))
        Canvas(Modifier.fillMaxSize()) {
            val home = Offset(size.width / 2f, centerY.toPx())
            val at = Offset(home.x, home.y * (1f - launch))
            val shake = if (launch == 0f) sin(time * 70f) * charge * 3.dp.toPx() else 0f
            // Cada encaixe dá um tranco na estrela e solta um anel.
            val last = facts.indices.lastOrNull { time >= landing(it, facts.size) }
            val since = if (last == null) 1f else time - landing(last, facts.size)
            val bump = (1f - since / .2f).coerceIn(0f, 1f) * .12f
            val intro = FastOutSlowInEasing.transform((time / .45f).coerceIn(0f, 1f))
            val radius = 78.dp.toPx() * intro * (1f + bump + sin(charge * 3.1416f) * .22f) * (1f - launch * .84f)
            val glow = (.12f + landed.toFloat() / facts.size * .26f + charge * .4f) * (1f - launch)
            if (glow > 0f) drawCircle(Brush.radialGradient(listOf(Color(0xFFFFC928).copy(alpha = glow), Color.Transparent), at, radius * 2.4f + 1f), radius * 2.4f + 1f, at)
            // Raios que giram quando ela carrega.
            if (charge > 0f && launch < 1f) repeat(12) { ray ->
                val angle = ray * .5236f + time * 3f
                val from = radius * 1.25f
                val to = from + radius * (.3f + .5f * charge) * (1f - launch)
                drawLine(Color(0xFFF5AC0B).copy(alpha = charge * (1f - launch)), at + Offset(cos(angle) * from, sin(angle) * from),
                    at + Offset(cos(angle) * to, sin(angle) * to), 5.dp.toPx(), StrokeCap.Round)
            }
            // Andamento: marcas de papel em volta, acendendo.
            val progress = (time / LaunchAt).coerceIn(0f, 1f)
            val fade = 1f - (launch * 3f).coerceAtMost(1f)
            repeat(32) { tick ->
                val on = tick < progress * 32f
                val angle = -1.5708f + tick * .19635f
                val ring = 126.dp.toPx() * intro * (1f + launch)
                val spot = home + Offset(cos(angle) * ring, sin(angle) * ring)
                rotate(tick * 11.25f, spot) {
                    drawRect((if (on) TopicColors[0] else colors.line).copy(alpha = fade), spot - Offset(3.dp.toPx(), 6.dp.toPx()), Size(6.dp.toPx(), 12.dp.toPx()))
                }
            }
            if (since < .45f && last != null) {
                drawCircle(facts[last].second.copy(alpha = (1f - since / .45f) * .7f), radius * (1f + since * 2.6f), at, style = Stroke((7f - since * 12f).coerceAtLeast(1f).dp.toPx()))
                repeat(8) { p ->
                    val angle = p * .785f + last
                    val reach = radius * (1.05f + since * 2.2f)
                    sparkle(at + Offset(cos(angle) * reach, sin(angle) * reach), 7.dp.toPx() * (1f - since / .45f), facts[last].second)
                }
            }
            // Rastro no disparo.
            if (launch > 0f && launch < 1f) repeat(14) { p ->
                val y = at.y + (home.y - at.y) * (p / 14f) + radius
                sparkle(Offset(at.x + sin(p * 2.3f + time * 20f) * 16.dp.toPx(), y), (11f - p * .6f).dp.toPx(), Color(0xFFF5AC0B).copy(alpha = 1f - p / 14f))
            }
            val turned = FastOutSlowInEasing.transform(charge) * 6.2832f + launch * 12f
            paperStar(at + Offset(shake, 0f), radius.coerceAtLeast(1f), turned) { k ->
                // A faceta k pertence à ficha que completa a sua parte do total.
                val owner = (k * facts.size) / 10
                ((time - (landing(owner, facts.size) - .12f)) / .12f).coerceIn(0f, 1f)
            }
        }
        facts.forEachIndexed { index, (fact, color) ->
            val arrive = landing(index, facts.size)
            val k = ((time - (arrive - .62f)) / .62f).coerceIn(0f, 1f)
            if (k > 0f && k < 1f) {
                val pull = k * k
                val angle = index * 2.4f - 2f + pull * 2.6f
                val reach = 1f - pull
                Box(Modifier.align(Alignment.TopCenter).offset(x = width * .52f * reach * cos(angle), y = centerY - 16.dp + height * .36f * reach * sin(angle))
                    .graphicsLayer { rotationZ = pull * if (index % 2 == 0) 200f else -200f; scaleX = 1f - pull * .75f; scaleY = scaleX; alpha = (k * 5f).coerceAtMost(1f) }
                    .paperPanel(color, lerp(color, Color.Black, .4f), lerp(color, Color.White, .35f), Color.Transparent, lerp(color, Color.Black, .2f),
                        RoundedCornerShape(5.dp, 14.dp, 5.dp, 12.dp), 8.dp, 10.dp, 3.dp).padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Text(fact, color = inkOn(color), fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, maxLines = 1)
                }
            }
        }
    }
}

private fun bezier(a: Float, b: Float, c: Float, d: Float, t: Float): Float {
    val u = 1f - t
    return u * u * u * a + 3 * u * u * t * b + 3 * u * t * t * c + t * t * t * d
}
