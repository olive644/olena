package olenastudy.app.ui.plan

import kotlin.math.abs
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.interaction.DragInteraction
import kotlin.math.roundToInt
import olenastudy.app.ui.landingHaptic
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlinx.coroutines.delay
import olenastudy.app.R
import olenastudy.app.domain.plan.PlanStep
import olenastudy.app.domain.plan.StudyPlan
import olenastudy.app.sound.CuePlayer
import olenastudy.app.sound.PlanSounds
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.OlenaTheme

/** Altura de cada trecho da estrada (uma sessão): o cartão dela e as cinco etapas. */
internal val RoadHeight = 616.dp
private val JointY = 46.dp
private val DiscSize = 100.dp
private const val GlyphScale = .64f
/** Círculos de cada estrada; só a última ganha mais um, o do simulado. */
private val PerRoad = PlanStep.entries.size - 1
private val StopY = listOf(160.dp, 258.dp, 356.dp, 454.dp, 552.dp)
private val StopX = listOf(.72f, .64f, .50f, .36f, .27f)

/** Os trechos pares descem para a esquerda e os ímpares para a direita: a estrada serpenteia sem nunca se soltar. */
private fun stopX(road: Int, step: Int) = if (road % 2 == 0) StopX[step] else 1f - StopX[step]

/** Um trecho em pontos, para desenhar até qualquer comprimento e saber onde cada etapa fica. */
private class Segment(val points: List<Offset>, val lengths: FloatArray, val stops: FloatArray) {
    val length get() = lengths.last()

    fun at(distance: Float): Offset {
        val d = distance.coerceIn(0f, length)
        val i = lengths.indexOfFirst { it >= d }.coerceAtLeast(1)
        val part = if (lengths[i] == lengths[i - 1]) 1f else (d - lengths[i - 1]) / (lengths[i] - lengths[i - 1])
        return points[i - 1] + (points[i] - points[i - 1]) * part.coerceIn(0f, 1f)
    }

    fun path(distance: Float): Path = Path().apply {
        moveTo(points[0].x, points[0].y)
        var i = 1
        while (i < points.size && lengths[i] <= distance) { lineTo(points[i].x, points[i].y); i++ }
        if (i < points.size) at(distance).let { lineTo(it.x, it.y) }
    }
}

/** O trecho [road]: entra reto por baixo do cartão, passa pelas etapas em curvas e sai onde o próximo começa. */
private fun segment(road: Int, last: Boolean, width: Float, height: Float, joint: Float, stopsY: List<Float>): Segment {
    val top = road * height
    val points = mutableListOf(Offset(width * stopX(road, 0), if (road == 0) joint * 2 else top + joint))
    val marks = IntArray(stopsY.size)
    fun line(to: Offset) {
        val from = points.last()
        for (s in 1..8) points += from + (to - from) * (s / 8f)
    }
    line(Offset(width * stopX(road, 0), top + stopsY[0]))
    marks[0] = points.lastIndex
    for (step in 1 until stopsY.size) {
        val a = points.last()
        val b = Offset(width * stopX(road, step), top + stopsY[step])
        val pull = (b.y - a.y) * .55f
        for (s in 1..20) {
            val t = s / 20f
            val u = 1f - t
            points += Offset(
                u * u * u * a.x + 3 * u * u * t * a.x + 3 * u * t * t * b.x + t * t * t * b.x,
                u * u * u * a.y + 3 * u * u * t * (a.y + pull) + 3 * u * t * t * (b.y - pull) + t * t * t * b.y,
            )
        }
        marks[step] = points.lastIndex
    }
    val exit = Offset(width * stopX(road, stopsY.lastIndex), if (last) top + stopsY.last() + joint else top + height + joint)
    line(exit)
    val lengths = FloatArray(points.size)
    for (i in 1 until points.size) lengths[i] = lengths[i - 1] + hypot(points[i].x - points[i - 1].x, points[i].y - points[i - 1].y)
    return Segment(points, lengths, FloatArray(marks.size) { lengths[marks[it]] })
}

/** Cresce passando do ponto e assenta. */
private fun pop(k: Float): Float {
    val t = k.coerceIn(0f, 1f) - 1f
    return 1f + 2.9f * t * t * t + 1.9f * t * t
}

/**
 * A estrada do plano: uma só, contínua, com um trecho de cada cor por sessão. Com [birth] a estrela a desenha
 * aqui mesmo, a câmera acompanha, e o que ela desenhou é o que fica para usar.
 */
@Composable
internal fun PlanRoads(
    plan: StudyPlan, player: CuePlayer?, scroll: ScrollState, viewport: Float, birth: Boolean, birthAt: Float,
    onBorn: () -> Unit, onStep: (Int, PlanStep) -> Unit, paused: Boolean = false, haptics: Boolean = true, card: @Composable (road: Int, modifier: Modifier) -> Unit,
) {
    val colors = OlenaTheme.colors
    val still = LocalReduceMotion.current || LocalInspectionMode.current
    val density = LocalDensity.current
    val count = plan.sessions.size
    val newborn = birth && !still
    var time by remember(plan.id) { mutableFloatStateOf(if (newborn) birthAt else count + 1f) }
    val born by rememberUpdatedState(onBorn)
    val index = plan.currentIndex.coerceIn(0, count - 1)
    val roadPx = with(density) { RoadHeight.toPx() }

    LaunchedEffect(plan.id, newborn) {
        if (!newborn) {
            if (birth) born()
            if (index > 0) scroll.animateScrollTo((index * roadPx).toInt())
            return@LaunchedEffect
        }
        val perRoad = (5.2f / count).coerceIn(.55f, 1.15f)
        val begin = time
        var first = 0L
        var played = begin
        while (time < count + .5f) {
            withFrameNanos { now ->
                if (first == 0L) first = now
                time = begin + (now - first) / 1e9f / perRoad
            }
            val road = time.toInt()
            if (road < count && road != played.toInt()) player?.play("plan-next", PlanSounds::next)
            if (road < count) for (step in plan.sessions[road].steps.indices) {
                val mark = road + .18f + step * .17f
                if (mark in played..time) player?.play("plan-level-$step") { PlanSounds.level(step) }
            }
            played = time
            // A câmera persegue a ponta, sem trancos.
            val tip = time.coerceAtMost(count.toFloat()) * roadPx
            val target = (tip - viewport * .55f).coerceIn(0f, scroll.maxValue.toFloat())
            scroll.scrollTo((scroll.value + (target - scroll.value) * .16f).toInt())
        }
        player?.play("plan-reveal", PlanSounds::reveal)
        delay(450)
        scroll.animateScrollTo(0, tween(900, easing = FastOutSlowInEasing))
        born()
    }

    val loop = rememberInfiniteTransition(label = "road")
    val flow = if (still) remember { mutableFloatStateOf(0f) }
    else loop.animateFloat(0f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart), label = "flow")
    val here = (plan.sessions[index].next ?: plan.sessions[index].steps.last()).ordinal
    // O destaque e a Olena descem pulando de círculo em círculo quando a tela volta a aparecer.
    val steps = PerRoad
    val total = count * steps + 1
    fun roadOf(at: Int) = minOf(at / steps, count - 1)
    fun numberOf(at: Int) = at - roadOf(at) * steps
    val goal = index * steps + here
    var landed by rememberSaveable(plan.id) { mutableIntStateOf(goal) }
    val walk = remember(plan.id) { Animatable(landed.toFloat()) }
    val context = LocalContext.current
    LaunchedEffect(goal, paused) {
        if (paused || goal == landed) return@LaunchedEffect
        if (still || goal < landed) {
            walk.snapTo(goal.toFloat()); landed = goal
            return@LaunchedEffect
        }
        delay(350)
        for (next in landed + 1..goal) {
            val road = roadOf(next)
            if (road != roadOf(landed)) scroll.animateScrollTo((road * roadPx).toInt())
            walk.animateTo(next.toFloat(), tween(460, easing = FastOutSlowInEasing))
            landed = next
            if (haptics) landingHaptic(context)
            player?.play("plan-level-${numberOf(next)}") { PlanSounds.level(numberOf(next)) }
            delay(90)
        }
    }

    var following by remember(plan.id) { mutableStateOf(false) }
    LaunchedEffect(scroll) { scroll.interactionSource.interactions.collect { if (it is DragInteraction.Start) following = true } }
    LaunchedEffect(goal) { following = false }
    val stops = remember(count, density) { with(density) { List(total) { (RoadHeight * roadOf(it) + StopY[numberOf(it)]).toPx() } } }
    val focus by remember(stops) {
        derivedStateOf {
            // A linha de leitura vai do primeiro ao último círculo conforme a rolagem.
            val max = scroll.maxValue
            val part = if (max <= 0 || max == Int.MAX_VALUE) 0f else scroll.value.toFloat() / max
            val line = scroll.value + stops.first() + (stops.last() - max.coerceAtLeast(0) - stops.first()) * part
            stops.indices.minByOrNull { abs(stops[it] - line) } ?: 0
        }
    }
    val lit = if (following && !paused && landed == goal) focus else walk.value.roundToInt()
    val pop = remember { Animatable(1f) }
    LaunchedEffect(lit) {
        if (!following || still) return@LaunchedEffect
        if (haptics) landingHaptic(context)
        pop.snapTo(1.16f)
        pop.animateTo(1f, spring(dampingRatio = .35f, stiffness = 500f))
    }

    BoxWithConstraints(Modifier.fillMaxWidth().height(RoadHeight * count)) {
        val width = maxWidth
        val widthPx = with(density) { width.toPx() }
        val segments = remember(widthPx, count, density) {
            with(density) { List(count) { segment(it, it == count - 1, widthPx, RoadHeight.toPx(), JointY.toPx(), StopY.take(plan.sessions[it].steps.size).map { y -> y.toPx() }) } }
        }
        Canvas(Modifier.fillMaxSize()) {
            val disc = DiscSize.toPx()
            segments.forEachIndexed { road, segment ->
                val part = (time - road).coerceIn(0f, 1f)
                if (part <= 0f) return@forEachIndexed
                val color = sessionColor(road)
                val path = segment.path(segment.length * part)
                fun stroke(width: Float, effect: PathEffect? = null) = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = effect)
                drawPath(path, lerp(color, colors.page, .5f), style = stroke(disc * 1.2f))
                drawPath(path, lerp(color, colors.page, .8f), style = stroke(disc * 1.02f))
                // O tracejado corre estrada abaixo.
                drawPath(path, color.copy(alpha = .85f), style = stroke(4.dp.toPx(), PathEffect.dashPathEffect(floatArrayOf(18f, 22f), 40f * (1f - flow.value))))
            }
            val road = time.toInt()
            if (road < count) {
                val segment = segments[road]
                val reach = segment.length * (time - road)
                val tip = segment.at(reach)
                drawCircle(Brush.radialGradient(listOf(Color(0xFFFFC928).copy(alpha = .7f), Color.Transparent), tip, 70.dp.toPx()), 70.dp.toPx(), tip)
                // Rastro de faíscas e lascas de papel saindo da ponta.
                for (n in 0 until 14) {
                    val at = segment.at(reach - n * 13.dp.toPx())
                    val side = sin(n * 2.3f + time * 17f) * (6 + n * 2.2f).dp.toPx()
                    sparkle(Offset(at.x + side, at.y), (11f - n * .7f).dp.toPx(), sessionColor(road + n).copy(alpha = 1f - n / 14f))
                }
                for (n in 0 until 8) {
                    val angle = n * .785f + time * 9f
                    val out = (26f + 10f * sin(time * 13f + n)).dp.toPx()
                    val spot = tip + Offset(cos(angle) * out, sin(angle) * out)
                    rotate(time * 500f + n * 45f, spot) { drawRect(sessionColor(n), spot - Offset(6f, 6f), Size(12f, 12f)) }
                }
                star(tip, 24.dp.toPx(), time * 9f)
            }
        }
        plan.sessions.forEachIndexed { road, session ->
            val color = sessionColor(road)
            val top = RoadHeight * road
            card(road, Modifier.offset(y = top + 4.dp).graphicsLayer {
                val shown = ((time - road) / .2f).coerceIn(0f, 1f)
                alpha = shown; scaleX = .7f + .3f * pop(shown); scaleY = scaleX
            })
            session.steps.forEachIndexed { number, step ->
                // Cada disco salta quando a estrela passa por ele.
                val mark = road + .18f + number * .17f
                val done = session.isDone(step)
                val current = step == session.next && road == index
                val locked = !done && !current
                val face = if (locked) lerp(color, colors.page, if (colors.isDark) .62f else .55f) else color
                Box(
                    Modifier.offset(width * stopX(road, number) - DiscSize / 2, top + StopY[number] - DiscSize / 2).size(DiscSize)
                        .graphicsLayer {
                            val age = time - mark
                            val grow = pop(age / .3f)
                            alpha = if (age > 0f) 1f else 0f
                            val bounce = if (road * PerRoad + number == lit) pop.value else 1f
                            scaleX = grow * bounce; scaleY = grow * bounce; rotationZ = (1f - grow) * 30f
                        }
                        .clickable(remember { MutableInteractionSource() }, indication = null) { onStep(road, step) }
                        .semantics {
                            contentDescription = "Estrada ${road + 1}, etapa ${number + 1}: ${stepName(step, plan.subjectId)}"
                            stateDescription = if (done) "Concluída" else if (current) "Disponível" else "Bloqueada"
                        },
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        val w = size.width
                        if (road * PerRoad + number == lit) drawOval(color.copy(alpha = (1f - flow.value) * .7f), Offset(-w * .18f * flow.value, -w * .18f * flow.value),
                            Size(w * (1f + .36f * flow.value), w * (1f + .36f * flow.value)), style = Stroke(5.dp.toPx()))
                        drawOval(lerp(face, Color.Black, .35f), Offset(0f, w * .12f), Size(w, w * .86f))
                        drawOval(face, Offset(0f, w * .02f), Size(w, w * .84f))
                        drawOval(lerp(face, Color.White, .16f), Offset(w * .08f, w * .08f), Size(w * .84f, w * .7f), style = Stroke(2.dp.toPx()))
                        drawPath(Path().apply { moveTo(w * .08f, w * .3f); lineTo(w * .32f, w * .08f); lineTo(w * .62f, w * .07f); lineTo(w * .1f, w * .6f); close() },
                            Color.White.copy(alpha = .18f))
                        scale(w / 40f, w / 40f, Offset.Zero) {
                            // O desenho fica com folga dentro do disco, nunca passa da borda.
                            translate(0f, -1.6f) { scale(GlyphScale, GlyphScale, Offset(20f, 19f)) { stepGlyph(step, done, locked, face, colors.isDark, plan.subjectId == "chess") } }
                        }
                        val burst = (time - mark) / .5f
                        if (burst > 0f && burst < 1f) for (n in 0 until 10) {
                            val angle = n * .628f
                            val spot = center + Offset(cos(angle), sin(angle)) * (w * (.45f + burst * .55f))
                            rotate(burst * 260f + n * 30f, spot) { drawRect(sessionColor(n).copy(alpha = 1f - burst), spot - Offset(7f, 7f), Size(14f, 14f)) }
                        }
                    }
                }
            }
        }
        // A Olena anda de uma etapa para a outra com um salto; numa estrada nova, ela chega no fim.
        run {
            val from = walk.value.toInt().coerceIn(0, total - 1)
            val to = (from + 1).coerceAtMost(total - 1)
            val part = (walk.value - from).coerceIn(0f, 1f)
            fun x(at: Int) = stopX(roadOf(at), numberOf(at))
            fun y(at: Int) = RoadHeight * roadOf(at) + StopY[numberOf(at)]
            val x = x(from) + (x(to) - x(from)) * part
            val y = y(from) + (y(to) - y(from)) * part
            Image(
                painterResource(R.drawable.art_olena_discovery_peeking), null,
                Modifier.align(Alignment.TopStart)
                    .offset(width * x + DiscSize * .16f, y - DiscSize * .42f - DiscSize * sin(part * 3.1416f) * .7f)
                    .size(DiscSize * .96f)
                    .graphicsLayer {
                        val arrived = ((time - count) / .4f).coerceIn(0f, 1f)
                        alpha = if (arrived > 0f) 1f else 0f
                        scaleX = pop(arrived); scaleY = scaleX; rotationZ = 8f + sin(flow.value * 6.283f) * 3f
                    },
            )
        }
    }
}

private fun DrawScope.sparkle(c: Offset, r: Float, color: Color) {
    drawPath(Path().apply {
        moveTo(c.x, c.y - r); lineTo(c.x + r * .28f, c.y - r * .28f); lineTo(c.x + r, c.y); lineTo(c.x + r * .28f, c.y + r * .28f)
        lineTo(c.x, c.y + r); lineTo(c.x - r * .28f, c.y + r * .28f); lineTo(c.x - r, c.y); lineTo(c.x - r * .28f, c.y - r * .28f); close()
    }, color)
}

/** A estrela de papel que desenha a estrada. */
private fun DrawScope.star(c: Offset, r: Float, spin: Float) {
    fun point(k: Int): Offset {
        val angle = -1.5708f + spin + k * .628318f
        val length = r * (if (k % 2 == 0) 1f else .46f)
        return c + Offset(cos(angle) * length, sin(angle) * length)
    }
    for (k in 0 until 10) drawPath(Path().apply {
        moveTo(c.x, c.y); point(k).let { lineTo(it.x, it.y) }; point(k + 1).let { lineTo(it.x, it.y) }; close()
    }, if (k % 2 == 0) Color(0xFFFFD83D) else Color(0xFFF5AC0B))
}

/**
 * Os recortes das etapas, numa grade de 40. Abertos e concluídos têm cores; bloqueados usam só tons do disco.
 * Cada um é desenhado duas vezes, a primeira como sombra de papel.
 */
private fun DrawScope.stepGlyph(step: PlanStep, done: Boolean, locked: Boolean, face: Color, dark: Boolean, chess: Boolean = false) {
    fun draw(shadow: Boolean) {
        fun tone(color: Color): Color = when {
            shadow -> Color.Black.copy(alpha = if (locked) .08f else .26f)
            locked -> lerp(face, if (dark) Color.White else Color.Black, .12f + .24f * color.luminance())
            else -> color
        }
        fun shape(color: Color, vararg p: Float) = drawPath(Path().apply {
            moveTo(p[0], p[1])
            for (i in 2 until p.size step 2) lineTo(p[i], p[i + 1])
            close()
        }, tone(color))
        fun dot(color: Color, x: Float, y: Float, r: Float) = drawCircle(tone(color), r, Offset(x, y))
        val paper = Color(0xFFFFF9EF)
        val ink = Color(0xFF3A2E5C)
        val gold = Color(0xFFFFD83D)
        val amber = Color(0xFFE88A00)
        val coral = Color(0xFFFF5D73)
        if (done) {
            shape(paper, 8f, 18f, 13f, 13f, 18f, 18f, 29f, 7f, 34f, 12f, 18f, 29f)
            shape(gold, 30f, 20f, 31.6f, 23.6f, 35f, 24f, 32.4f, 26.4f, 33f, 30f, 30f, 28f, 27f, 30f, 27.6f, 26.4f, 25f, 24f, 28.4f, 23.6f)
            return
        }
        when (step) {
            PlanStep.Practice -> {
                shape(paper, 8f, 6f, 26f, 7f, 30f, 11.5f, 29f, 32f, 7f, 31f)
                shape(Color(0xFFD9CCB0), 26f, 7f, 30f, 11.5f, 25.5f, 11.5f)
                for (k in 0..2) {
                    shape(Color(0xFF22A559), 10.5f, 13f + k * 6f, 12f, 14.6f + k * 6f, 15f, 11.6f + k * 6f, 15.6f, 13f + k * 6f, 12f, 17f + k * 6f, 10f, 14.6f + k * 6f)
                    shape(ink, 17f, 13.4f + k * 6f, 24f, 13.6f + k * 6f, 24f, 15.4f + k * 6f, 17f, 15.2f + k * 6f)
                }
                shape(gold, 20f, 27f, 32f, 13f, 36.5f, 17f, 24.5f, 31f)
                shape(amber, 22.3f, 29f, 34.3f, 15f, 36.5f, 17f, 24.5f, 31f)
                shape(coral, 32f, 13f, 34.5f, 10f, 39f, 14f, 36.5f, 17f)
                shape(Color(0xFFF3D9A4), 18f, 35f, 20f, 27f, 24.5f, 31f)
                shape(ink, 18f, 35f, 18.8f, 31.8f, 20.6f, 33.4f)
            }
            PlanStep.Master -> {
                shape(Color(0xFF38BDF8), 4f, 8f, 27f, 6f, 28f, 23f, 17f, 24f, 9f, 31f, 10f, 24f, 5f, 24f)
                shape(paper, 8f, 11f, 23f, 10f, 23f, 13f, 8f, 14f)
                shape(paper, 8f, 17f, 19f, 16.4f, 19f, 19.4f, 8f, 20f)
                shape(coral, 20f, 18f, 36f, 17f, 37f, 31f, 33f, 31f, 34f, 37f, 27f, 32f, 21f, 32f)
                dot(paper, 24.6f, 24.6f, 1.7f); dot(paper, 29f, 24.4f, 1.7f); dot(paper, 33.4f, 24.2f, 1.7f)
            }
            PlanStep.Reinforce -> {
                shape(amber, 23f, 3f, 9f, 22f, 17f, 22f, 14f, 37f, 31f, 15f, 22f, 15f, 28f, 3f)
                shape(Color(0xFFFFE680), 23f, 3f, 9f, 22f, 17f, 22f, 20f, 15f)
                dot(coral, 33f, 30f, 3f); dot(paper, 8f, 9f, 2.4f)
            }
            PlanStep.Write -> if (chess) {
                // No xadrez o quarto círculo é a partida: um peão.
                dot(ink.copy(alpha = .3f), 21.2f, 12.6f, 6.4f)
                dot(paper, 20f, 11f, 6.4f)
                shape(paper, 15f, 17f, 25f, 17f, 29.5f, 31f, 10.5f, 31f)
                shape(gold, 8f, 31f, 32f, 31f, 34f, 36f, 6f, 36f)
                shape(Color(0xFFF3D9A4), 24f, 17f, 25f, 17f, 29.5f, 31f, 26f, 31f)
            } else {
                shape(paper, 5f, 9f, 24f, 8f, 28f, 12f, 27f, 35f, 5f, 34f)
                for (k in 0..3) shape(Color(0xFF38BDF8), 9f, 15f + k * 5f, 21f - k, 15.3f + k * 5f, 21f - k, 17f + k * 5f, 9f, 16.7f + k * 5f)
                shape(gold, 17f, 24f, 31f, 6f, 37f, 10.6f, 23f, 28.6f)
                shape(amber, 20f, 26.3f, 34f, 8.3f, 37f, 10.6f, 23f, 28.6f)
                shape(coral, 31f, 6f, 33.6f, 2.8f, 39.6f, 7.4f, 37f, 10.6f)
                shape(Color(0xFFF3D9A4), 14f, 34f, 17f, 24f, 23f, 28.6f)
                shape(ink, 14f, 34f, 15.2f, 30f, 17.6f, 31.8f)
            }
            PlanStep.Exam -> {
                shape(amber, 4f, 9f, 13f, 9f, 13f, 13f, 8f, 13f, 9f, 17f, 14f, 20f, 13f, 23f, 6f, 19f)
                shape(amber, 36f, 9f, 27f, 9f, 27f, 13f, 32f, 13f, 31f, 17f, 26f, 20f, 27f, 23f, 34f, 19f)
                shape(gold, 11f, 6f, 29f, 6f, 27.5f, 19f, 23f, 24f, 17f, 24f, 12.5f, 19f)
                shape(amber, 23f, 6f, 29f, 6f, 27.5f, 19f, 23f, 24f)
                shape(amber, 18f, 23f, 22f, 23f, 23f, 29f, 17f, 29f)
                shape(Color(0xFF7A4A21), 12f, 28f, 28f, 28f, 29.5f, 34f, 10.5f, 34f)
                shape(paper, 20f, 9f, 21.8f, 13f, 26f, 13.4f, 22.8f, 16f, 23.8f, 20f, 20f, 17.8f, 16.2f, 20f, 17.2f, 16f, 14f, 13.4f, 18.2f, 13f)
            }
        }
    }
    translate(1.1f, 1.7f) { draw(true) }
    draw(false)
}
