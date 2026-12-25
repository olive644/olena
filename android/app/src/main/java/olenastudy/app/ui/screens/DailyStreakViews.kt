package olenastudy.app.ui.screens

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import olenastudy.app.R
import olenastudy.app.data.math.MathLocalStore
import olenastudy.app.data.practice.practiceStorage
import olenastudy.app.domain.profile.DailyStreak
import olenastudy.app.domain.profile.ProfileStreak
import olenastudy.app.sound.StreakSounds
import olenastudy.app.sound.rememberCuePlayer
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.PaperButton
import olenastudy.app.ui.components.PaperButtonStyle
import olenastudy.app.ui.components.PaperDigits
import olenastudy.app.ui.components.paperPanel


private val TAU = (2 * PI).toFloat()

internal fun DrawScope.facet(color: Color, unit: Float, vararg points: Float) {
    val path = Path()
    path.moveTo(points[0] * unit, points[1] * unit)
    for (index in 2 until points.size step 2) path.lineTo(points[index] * unit, points[index + 1] * unit)
    path.close()
    drawPath(path, color)
}

/** Fumaça da chama apagada: três losangos que sobem torcendo e somem. [top] é a ponta da chama. */
private fun DrawScope.smoke(unit: Float, top: Offset, phase: Float, level: Float) {
    repeat(3) { index ->
        val turn = (phase + index / 3f) % 1f
        val x = top.x + sin(turn * TAU * 1.5f + index) * 4f * unit
        val y = top.y - turn * 22f * unit
        val size = (2f + turn * 3f) * unit
        val alpha = sin(turn * PI.toFloat()) * .5f * level
        val path = Path().apply {
            moveTo(x, y - size); lineTo(x + size * .8f, y); lineTo(x, y + size); lineTo(x - size * .8f, y); close()
        }
        drawPath(path, Color(0xFFB8B0C4).copy(alpha = alpha.coerceIn(0f, 1f)))
    }
}

@Composable
private fun rememberPhase(millis: Int): State<Float> {
    if (LocalReduceMotion.current) return remember { mutableStateOf(0f) }
    return rememberInfiniteTransition(label = "streak").animateFloat(
        0f, 1f, infiniteRepeatable(tween(millis, easing = LinearEasing), RepeatMode.Restart), label = "streak-phase",
    )
}

/** O fogo da sequência. [days] escolhe qual dos fogos aparece ([FireStages]); sem ele, é a chama de sempre. */
@Composable
internal fun PaperFlame(modifier: Modifier = Modifier, lit: Boolean = true, days: Int = 0, stage: FireStage = FireStages.of(days)) {
    val phase = rememberPhase(if (lit) stage.millis else 2400)
    Canvas(modifier) {
        val unit = minOf(size.width / 48f, size.height / 64f)
        translate((size.width - 48f * unit) / 2f, size.height - 57f * unit) {
            fire(stage, unit, phase.value, if (lit) 1f else 0f, if (lit) 1f else .15f)
            if (!lit) smoke(unit, Offset(25f * unit, 2f * unit), phase.value, 1f)
        }
    }
}

/** Faces do cubo num quadro de 100: topo, frente e lado, cada uma partida em facetas que viram cacos. */
private class Shard(val color: Color, val points: FloatArray, val spin: Float) {
    val cx = points.filterIndexed { index, _ -> index % 2 == 0 }.average().toFloat()
    val cy = points.filterIndexed { index, _ -> index % 2 == 1 }.average().toFloat()
}

private val IceShards = listOf(
    Shard(Color(0xFFE8F8FF), floatArrayOf(10f, 27f, 30f, 17f, 32f, 37f), -1.1f),
    Shard(Color(0xFFD4EEFF), floatArrayOf(30f, 17f, 50f, 8f, 50f, 45f, 32f, 37f), .7f),
    Shard(Color(0xFFC3E6FF), floatArrayOf(50f, 8f, 90f, 27f, 68f, 34f), 1.3f),
    Shard(Color(0xFFB0DCFF), floatArrayOf(68f, 34f, 90f, 27f, 50f, 45f, 50f, 8f), -.5f),
    Shard(Color(0xFF8FCBFF), floatArrayOf(10f, 27f, 32f, 37f, 28f, 58f, 10f, 50f), -1.4f),
    Shard(Color(0xFF7DBEF8), floatArrayOf(32f, 37f, 50f, 45f, 50f, 70f, 28f, 58f), .9f),
    Shard(Color(0xFF6FB4F5), floatArrayOf(10f, 50f, 28f, 58f, 30f, 83f, 10f, 74f), -.8f),
    Shard(Color(0xFF5DA6EE), floatArrayOf(28f, 58f, 50f, 70f, 50f, 93f, 30f, 83f), 1.2f),
    Shard(Color(0xFF3B8FE0), floatArrayOf(50f, 45f, 90f, 27f, 90f, 50f, 70f, 60f, 50f, 70f), 1.5f),
    Shard(Color(0xFF2F82D4), floatArrayOf(50f, 70f, 70f, 60f, 90f, 50f, 90f, 74f, 72f, 84f), -1.2f),
    Shard(Color(0xFF2774C9), floatArrayOf(50f, 70f, 72f, 84f, 50f, 93f), .6f),
)

/** Rachaduras em três etapas a partir do ponto do toque, no quadro de 100. */
private val Cracks = listOf(
    listOf(floatArrayOf(56f, 48f, 50f, 40f, 46f, 31f), floatArrayOf(56f, 48f, 66f, 52f, 74f, 49f)),
    listOf(floatArrayOf(56f, 48f, 54f, 60f, 47f, 68f, 45f, 80f), floatArrayOf(50f, 40f, 38f, 38f, 30f, 44f), floatArrayOf(74f, 49f, 82f, 40f)),
    listOf(floatArrayOf(47f, 68f, 36f, 72f, 26f, 66f), floatArrayOf(66f, 52f, 70f, 66f, 78f, 74f), floatArrayOf(46f, 31f, 40f, 20f), floatArrayOf(54f, 60f, 64f, 64f)),
)

/** Poeira de gelo e brasas: direções fixas para o mesmo efeito toda vez. */
private val Dust = List(26) { index -> (index * 137.5f) % 360f to (.55f + (index * 7 % 10) / 20f) }
private val Embers = List(22) { index -> (index * 97.3f + 20f) % 360f to (.6f + (index * 3 % 7) / 9f) }

internal class ThawScene(
    val phase: Float,
    val flamePhase: Float,
    /** Quantas rachaduras já abriram, de 0 a 3. */
    val crack: Float,
    val shake: Float,
    /** O gelo se partindo: até .15 os cacos só se afastam e ficam suspensos, depois voam. */
    val burst: Float,
    /** O calor preso dentro do gelo, que cresce a cada toque. */
    val glow: Float,
    /** A brasa que cai de volta no pavio, de 0 a 1. */
    val ember: Float,
    /** O fogo subindo pela chama apagada, de 0 (cinza) a 1 (todo aceso). */
    val climb: Float,
    val flare: Float,
    val sparks: Float,
    val stage: FireStage = FireStages.Base,
)

/** O caminho da brasa: desce em zigue-zague, como uma folha, até a base da chama. No quadro de 100. */
private fun emberAt(t: Float): Offset {
    val fall = t * t * (3f - 2f * t)
    return Offset(50f + sin(t * TAU * 1.6f) * 24f * (1f - t), -8f + 84f * fall)
}

/**
 * A cena de acender no quadro de 100. Com gelo: cada toque racha o cubo, a água escorre e o calor aparece por dentro; no último os cacos
 * se afastam, ficam suspensos um instante e voam. Depois uma brasa cai em zigue-zague no pavio, as brasas em volta são puxadas em espiral
 * e o fogo sobe pela chama cinza, de baixo para cima, até estourar para cima e assentar. Sem gelo, começa na brasa.
 */
internal fun DrawScope.thawScene(s: ThawScene) {
    val unit = minOf(size.width, size.height) / 100f
    val ice = 1f - ((s.burst - .15f) / .85f).coerceIn(0f, 1f)
    val bob = sin(s.phase * TAU) * 2f * unit * ice
    translate((size.width - 100f * unit) / 2f + s.shake * unit, (size.height - 100f * unit) / 2f + bob) {
        val center = Offset(50f * unit, 54f * unit)
        fun gem(at: Offset, r: Float, color: Color, alpha: Float) {
            if (alpha <= 0f || r <= 0f) return
            drawPath(Path().apply { moveTo(at.x, at.y - r * 1.6f); lineTo(at.x + r, at.y); lineTo(at.x, at.y + r * 1.6f); lineTo(at.x - r, at.y); close() }, color.copy(alpha = alpha.coerceIn(0f, 1f)))
        }
        // Ondas de papel que o fogo empurra quando pega: polígonos que se abrem, nas cores dele.
        if (s.sparks > 0f && s.sparks < 1f) listOf(0f, .16f, .32f).forEachIndexed { ring, late ->
            val t = ((s.sparks - late) / (1f - late)).coerceIn(0f, 1f)
            if (t > 0f) {
                val r = (10f + 52f * t) * unit
                val path = Path().apply {
                    for (i in 0 until 9) {
                        val a = i * TAU / 9f + ring * .35f + t * .4f
                        val x = center.x + cos(a) * r
                        val y = center.y + sin(a) * r * .92f
                        if (i == 0) moveTo(x, y) else lineTo(x, y)
                    }
                    close()
                }
                drawPath(path, listOf(s.stage.middle, s.stage.back, s.stage.core)[ring].copy(alpha = (1f - t) * .6f), style = Stroke((5f - 4f * t) * unit))
            }
        }
        // As brasas em espiral, puxadas para o pavio enquanto o fogo sobe.
        if (s.climb > 0f && s.climb < 1f) repeat(14) { i ->
            val t = (s.climb * 1.5f - i * .035f).coerceIn(0f, 1f)
            val a = i * 2.4f + t * 5f
            val r = 46f * (1f - t)
            gem(Offset((50f + cos(a) * r) * unit, (76f + sin(a) * r * .8f) * unit), (2.4f - t) * unit, if (i % 2 == 0) s.stage.middle else s.stage.core, sin(t * PI.toFloat()))
        }
        // A chama: cinza embaixo do gelo; o aceso entra de baixo para cima com a borda recortada em dentes.
        val grow = .82f + .2f * (1f - ice) + s.flare
        val flameUnit = unit * grow
        translate(50f * unit - 24f * flameUnit, 82f * unit - 56f * flameUnit) {
            if (s.climb < 1f) {
                fire(s.stage, flameUnit, s.flamePhase, s.glow * .35f, .15f)
                smoke(flameUnit, Offset(25f * flameUnit, 2f * flameUnit), s.phase, 1f - s.climb)
            }
            if (s.climb > 0f) {
                val line = 60f - 74f * s.climb
                val edge = Path().apply {
                    moveTo(-16f * flameUnit, 70f * flameUnit)
                    lineTo(-16f * flameUnit, line * flameUnit)
                    for (i in 0..10) lineTo((-16f + i * 8f) * flameUnit, (line + (if (i % 2 == 0) 5f else -5f) + sin(s.flamePhase * TAU + i) * 2f) * flameUnit)
                    lineTo(64f * flameUnit, 70f * flameUnit)
                    close()
                }
                if (s.climb < 1f) clipPath(edge) { fire(s.stage, flameUnit, s.flamePhase, 1f, 1f + s.flare * 1.4f) }
                else fire(s.stage, flameUnit, s.flamePhase, 1f, 1f + s.flare * 1.4f)
            }
        }
        // A brasa que cai, com o rastro dela, e o estalo de quando encosta.
        if (s.ember > 0f && s.climb < .25f) {
            repeat(6) { i ->
                val t = (s.ember - i * .045f).coerceAtLeast(0f)
                val at = emberAt(t)
                gem(Offset(at.x * unit, at.y * unit), (4f - i * .5f) * unit, if (i == 0) Color.White else if (i < 3) s.stage.middle else s.stage.back, (1f - i * .16f) * (1f - s.climb * 4f))
            }
            if (s.ember >= 1f) repeat(8) { i ->
                val a = i * TAU / 8f
                val r = 4f + 60f * s.climb
                gem(Offset((50f + cos(a) * r) * unit, (76f + sin(a) * r * .5f) * unit), 2f * unit, s.stage.core, 1f - s.climb * 4f)
            }
        }
        // Brasas que saltam em leque e sobem quando ele estoura.
        if (s.sparks > 0f && s.sparks < 1f) Embers.forEachIndexed { index, (angle, speed) ->
            val t = s.sparks
            val rad = angle * PI.toFloat() / 180f
            gem(Offset(center.x + cos(rad) * speed * 48f * t * unit, center.y - 10f * unit + sin(rad) * speed * 30f * t * unit - 34f * t * t * unit),
                (2.6f - 1.8f * t) * unit, listOf(s.stage.core, s.stage.middle, s.stage.back)[index % 3], 1f - t)
        }
        if (ice > 0f) {
            // O calor preso: uma faceta quente que respira dentro do cubo.
            if (s.glow > 0f) {
                val r = (12f + 16f * s.glow + sin(s.flamePhase * TAU) * 1.5f) * unit
                drawPath(Path().apply { moveTo(center.x, center.y - r); lineTo(center.x + r * .8f, center.y); lineTo(center.x, center.y + r); lineTo(center.x - r * .8f, center.y); close() },
                    s.stage.middle.copy(alpha = .45f * s.glow * ice))
            }
            // Cacos: primeiro se afastam e param no ar, depois giram para fora e caem.
            val apart = (s.burst / .15f).coerceIn(0f, 1f)
            val fly = 1f - ice
            IceShards.forEach { shard ->
                val dx = (shard.cx - 50f) * (.16f * apart + 2.3f * fly) * unit
                val dy = ((shard.cy - 50f) * (.16f * apart + 1.5f * fly) + 64f * fly * fly) * unit
                translate(dx, dy) {
                    rotate(shard.spin * (6f * apart + 170f * fly), Offset(shard.cx * unit, shard.cy * unit)) {
                        facet(shard.color.copy(alpha = (.5f + .2f * apart) * ice), unit, *shard.points)
                    }
                }
            }
        }
        if (s.burst == 0f) {
            facet(Color.White.copy(alpha = .85f), unit, 16f, 34f, 22f, 37f, 20f, 58f, 15f, 55f)
            facet(Color.White.copy(alpha = .7f), unit, 34f, 21f, 46f, 15f, 50f, 18f, 38f, 25f)
            // Rachaduras crescendo por etapa, com a luz do fogo por baixo.
            Cracks.forEachIndexed { stage, lines ->
                val open = (s.crack - stage).coerceIn(0f, 1f)
                if (open > 0f) lines.forEach { line ->
                    val segments = line.size / 2 - 1
                    val shown = open * segments
                    for (index in 0 until segments) {
                        val part = (shown - index).coerceIn(0f, 1f)
                        if (part <= 0f) break
                        val a = Offset(line[index * 2] * unit, line[index * 2 + 1] * unit)
                        val b = Offset(line[index * 2 + 2] * unit, line[index * 2 + 3] * unit)
                        drawLine(s.stage.middle.copy(alpha = s.glow), a, a + (b - a) * part, 3.4f * unit, StrokeCap.Round)
                        drawLine(Color.White, a, a + (b - a) * part, 1.4f * unit, StrokeCap.Round)
                    }
                }
            }
            // A água que escorre do cubo: mais gotas a cada toque.
            if (s.crack > 0f) listOf(14f, 86f, 30f, 72f, 50f, 40f).take((s.crack * 2f).toInt()).forEachIndexed { i, x ->
                val t = (s.phase * 2f + i * .37f) % 1f
                val y = 80f + 18f * t * t
                facet(Color(0xFF5DA6EE).copy(alpha = (1f - t)), unit, x, y - 5f, x + 2f, y, x, y + 2f, x - 2f, y)
            }
            listOf(6f to 18f, 93f to 44f, 4f to 66f, 88f to 90f, 70f to 2f).forEachIndexed { index, (x, y) ->
                val turn = (s.phase + index * .2f) % 1f
                val py = y - turn * 8f
                facet(Color.White.copy(alpha = sin(turn * PI.toFloat()).coerceIn(0f, 1f)), unit, x, py - 3f, x + 2f, py, x, py + 3f, x - 2f, py)
            }
        }
        // Poeira de gelo que espirra e cai.
        if (s.burst > .15f && s.burst < 1f) Dust.forEach { (angle, speed) ->
            val t = 1f - ice
            val rad = angle * PI.toFloat() / 180f
            gem(Offset(center.x + cos(rad) * speed * 70f * t * unit, center.y + sin(rad) * speed * 50f * t * unit + 40f * t * t * unit), 1.4f * unit, Color(0xFFE8F8FF), 1f - t)
        }
    }
}

/** Painel de papel recortado: faceta clara no canto, base deslocada e sombra de recorte. */
private fun Modifier.paperSheet(face: Color, light: Color, edge: Color): Modifier =
    clip(RoundedCornerShape(14.dp, 30.dp, 18.dp, 26.dp)).drawBehind {
        drawRect(face)
        val base = 7.dp.toPx()
        drawPath(Path().apply { moveTo(0f, 0f); lineTo(size.width * .42f, 0f); lineTo(0f, size.height * .24f); close() }, light)
        drawPath(Path().apply { moveTo(size.width, size.height); lineTo(size.width * .55f, size.height); lineTo(size.width, size.height * .7f); close() }, edge.copy(alpha = .45f))
        drawRect(edge, Offset(0f, size.height - base), Size(size.width, base))
    }

/** Semana de segunda a domingo: cada dia é um recorte hexagonal que entra em sequência. */
@Composable
internal fun DailyStreakWeek(record: DailyStreak, today: LocalDate, animate: Boolean = true) {
    val colors = OlenaTheme.colors
    val reduce = LocalReduceMotion.current
    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("S", "T", "Q", "Q", "S", "S", "D").forEachIndexed { index, name ->
                val day = monday.plusDays(index.toLong())
                val done = day in record.days
                val frozen = day in record.frozen
                val isToday = day == today
                val label = when {
                    done -> "Dia cumprido"
                    frozen -> "Dia congelado"
                    isToday -> "Hoje, ainda sem atividade"
                    else -> "Sem atividade"
                }
                val pop = remember { Animatable(if (animate && !reduce) 0f else 1f) }
                LaunchedEffect(Unit) {
                    delay(70L * index)
                    pop.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow))
                }
                Column(Modifier.clearAndSetSemantics { contentDescription = "$day: $label" },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(name, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp,
                        color = if (isToday) colors.text else colors.muted)
                    Canvas(Modifier.size(32.dp, 36.dp).graphicsLayer {
                        scaleX = pop.value
                        scaleY = pop.value
                        alpha = pop.value.coerceIn(0f, 1f)
                    }) {
                        val unit = size.width / 32f
                        val hexagon = floatArrayOf(16f, 0f, 32f, 8f, 32f, 24f, 16f, 32f, 0f, 24f, 0f, 8f)
                        val (face, light, edge) = when {
                            done -> Triple(Color(0xFFFACC15), Color(0xFFFFE066), Color(0xFFA98200))
                            frozen -> Triple(Color(0xFF8FCBFF), Color(0xFFE8F8FF), Color(0xFF2774C9))
                            else -> Triple(colors.soft, colors.soft, colors.line)
                        }
                        translate(0f, 3f * unit) { facet(edge, unit, *hexagon) }
                        facet(face, unit, *hexagon)
                        facet(light, unit, 16f, 0f, 16f, 16f, 0f, 8f)
                        when {
                            done -> facet(Color(0xFF292432), unit, 7f, 16f, 11f, 12f, 14f, 15f, 22f, 8f, 26f, 12f, 14f, 23f)
                            frozen -> {
                                facet(Color(0xFF12508F), unit, 14.5f, 6f, 17.5f, 6f, 17.5f, 26f, 14.5f, 26f)
                                facet(Color(0xFF12508F), unit, 6f, 11.5f, 7.5f, 9f, 26f, 20.5f, 24.5f, 23f)
                                facet(Color(0xFF12508F), unit, 24.5f, 9f, 26f, 11.5f, 7.5f, 23f, 6f, 20.5f)
                            }
                            isToday -> facet(Color(0xFFFACC15), unit, 16f, 10f, 22f, 16f, 16f, 22f, 10f, 16f)
                        }
                    }
                }
            }
        }
        val freezes = record.freezesLeft
        Text(if (freezes == 1) "1 congelamento guardado" else "$freezes congelamentos guardados",
            fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = colors.muted)
    }
}

/** Número em dígitos de papel: sobe até o total e dá um salto no fim. */
@Composable
internal fun StreakNumber(count: Int, modifier: Modifier = Modifier, height: Dp = 72.dp) {
    val reduce = LocalReduceMotion.current
    var shown by remember(count) { mutableIntStateOf(if (reduce) count else (count - 8).coerceAtLeast(0)) }
    val pop = remember(count) { Animatable(if (reduce) 1f else .6f) }
    LaunchedEffect(count) {
        launch { pop.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)) }
        while (shown < count) {
            delay(70)
            shown++
        }
    }
    PaperDigits(shown.toString(), modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value }, digitHeight = height)
}

private const val SEEN = "daily-streak-fire-v3"

/** Descongela a sequência: os dias perdidos ficam cobertos pelo gelo neste aparelho e a conta recebe em seguida. */
@Composable
internal fun rememberThaw(): (Set<LocalDate>) -> Unit {
    val context = LocalContext.current
    val owner = rememberPlanOwner()
    return remember(owner) {
        { days ->
            olenastudy.app.data.achievements.TrailLedger(context, owner).thawed()
            olenastudy.app.data.practice.StudyDays(MathLocalStore(context.applicationContext).practiceStorage()).freeze(days)
        }
    }
}

/**
 * O fogo pede atenção em dois momentos, uma vez por dia cada um: quando um dia se perdeu e ainda dá para descongelar, e quando o primeiro
 * estudo do dia o acende. [calm] é falso no meio de uma lição ou de outra tela cheia, e aí ele espera.
 */
@Composable
internal fun DailyStreakThaw(streaks: List<ProfileStreak>, calm: Boolean = true) {
    val streak = streaks.firstOrNull { it.record != null } ?: return
    val record = streak.record ?: return
    val today = streak.today ?: return
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences(SEEN, Context.MODE_PRIVATE) }
    var iced by remember { mutableStateOf(preferences.getString("iced", "").orEmpty()) }
    var lit by remember { mutableStateOf(preferences.getString("lit", "").orEmpty()) }
    val thaw = rememberThaw()
    // O que a cena mostra é decidido quando ela abre: descongelar muda a sequência no meio dela.
    var scene by remember { mutableStateOf<FireScene?>(null) }
    val status = record.status(today)
    val missed = record.rescue(today)
    LaunchedEffect(calm, record, today, iced, lit) {
        if (!calm || scene != null) return@LaunchedEffect
        delay(500)
        if (missed.isNotEmpty() && iced != today.toString()) scene = FireScene(record.thaw(today), today, missed)
        else if (status.activeToday && status.count > 0 && lit != today.toString()) scene = FireScene(record, today, emptySet())
    }
    scene?.let { shown ->
        fun done(key: String) = preferences.edit().putString(key, today.toString()).apply()
        StreakFireDialog(shown, onThaw = { thaw(shown.missed) }) {
            if (shown.missed.isNotEmpty()) { done("iced"); iced = today.toString() }
            if (shown.missed.isEmpty() || shown.record.status(today).activeToday) { done("lit"); lit = today.toString() }
            scene = null
        }
    }
}

/** [record] é a sequência depois da cena; [missed] são os dias que o gelo vai cobrir (vazio: só acendeu). */
internal class FireScene(val record: DailyStreak, val today: LocalDate, val missed: Set<LocalDate>)

@Composable
internal fun StreakFireDialog(scene: FireScene, onThaw: () -> Unit, onClose: () -> Unit) {
    val reduce = LocalReduceMotion.current
    val scope = rememberCoroutineScope()
    val enter = remember { Animatable(if (reduce) 1f else 0f) }
    var closing by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { enter.animateTo(1f, spring(.68f, Spring.StiffnessMediumLow)) }
    fun close() {
        if (closing) return
        closing = true
        scope.launch {
            if (!reduce) enter.animateTo(0f, tween(180, easing = FastOutLinearInEasing))
            onClose()
        }
    }
    Dialog(onDismissRequest = ::close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        // Fora do cartão também fecha; o cartão engole o próprio toque.
        Box(
            Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, indication = null, onClick = ::close),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.padding(20.dp).widthIn(max = 380.dp).fillMaxWidth().graphicsLayer {
                val value = enter.value
                alpha = value.coerceIn(0f, 1f)
                scaleX = .82f + .18f * value
                scaleY = .82f + .18f * value
                translationY = (1f - value) * 80.dp.toPx()
            }.clickable(remember { MutableInteractionSource() }, indication = null) {}) {
                StreakFireSheet(scene, onThaw, ::close)
            }
        }
    }
}

@Composable
internal fun StreakFireSheet(scene: FireScene, onThaw: () -> Unit, onClose: () -> Unit, preview: ThawScene? = null, startDone: Boolean = false) {
    val colors = OlenaTheme.colors
    val reduce = LocalReduceMotion.current
    val haptics = LocalHapticFeedback.current
    val sound = rememberCuePlayer()
    val scope = rememberCoroutineScope()
    val icy = scene.missed.isNotEmpty()
    val status = scene.record.status(scene.today)
    val count = status.count
    val stage = FireStages.of(count)
    var done by rememberSaveable { mutableStateOf(startDone) }
    var taps by remember { mutableIntStateOf(0) }
    val end = if (startDone) 1f else 0f
    val crack = remember { Animatable(0f) }
    val shake = remember { Animatable(0f) }
    val glow = remember { Animatable(0f) }
    val burst = remember { Animatable(if (icy) end else 1f) }
    val ember = remember { Animatable(end) }
    val climb = remember { Animatable(end) }
    val flare = remember { Animatable(if (startDone) .4f else 0f) }
    val sparks = remember { Animatable(end) }
    // O cartão passa do azul do gelo ao papel do tema junto com o fogo.
    val warm = remember { Animatable(if (icy) end else 1f) }
    val phase = rememberPhase(2600)
    val flamePhase = rememberPhase(stage.millis)
    suspend fun light() = kotlinx.coroutines.coroutineScope {
        // 1. A brasa cai em zigue-zague no pavio.
        sound.play("streak-ember") { StreakSounds.ember() }
        ember.animateTo(1f, tween(780, easing = LinearEasing))
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        // 2. O fogo sobe pela chama cinza, puxando as brasas em volta.
        sound.play("streak-ignite") { StreakSounds.ignite() }
        launch { warm.animateTo(1f, tween(700)) }
        climb.animateTo(1f, tween(620, easing = FastOutSlowInEasing))
        // 3. Estoura para cima e assenta com mola.
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        launch { sparks.animateTo(1f, tween(1100, easing = LinearOutSlowInEasing)) }
        flare.animateTo(.85f, tween(260, easing = FastOutSlowInEasing))
        delay(120)
        sound.play("streak-settle") { StreakSounds.settle() }
        flare.animateTo(.4f, spring(.42f, Spring.StiffnessLow))
        done = true
    }
    fun still() = scope.launch {
        listOf(burst, ember, climb, sparks, warm).forEach { it.snapTo(1f) }
        flare.snapTo(.4f)
        done = true
    }
    fun tap() {
        if (!icy || taps >= 3 || done) return
        val step = taps++
        if (reduce) {
            taps = 3
            onThaw()
            still()
            return
        }
        scope.launch {
            // Cada toque abre uma rachadura, treme mais forte e acende mais calor lá dentro.
            sound.play("streak-crack-$step") { StreakSounds.crack(step) }
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            launch { crack.animateTo(step + 1f, tween(170, easing = LinearOutSlowInEasing)) }
            launch { glow.animateTo((step + 1) / 3f, tween(420)) }
            val force = 2f + step * 2f
            listOf(force, -force, force * .6f, 0f).forEach { shake.animateTo(it, tween(36)) }
            if (step < 2) return@launch
            onThaw()
            // O gelo cede: os cacos se afastam, ficam suspensos e só então voam.
            burst.animateTo(.15f, tween(150, easing = LinearOutSlowInEasing))
            delay(260)
            sound.play("streak-shatter") { StreakSounds.shatter() }
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            launch { glow.animateTo(0f, tween(400)) }
            burst.animateTo(1f, tween(760, easing = FastOutSlowInEasing))
            light()
        }
    }
    LaunchedEffect(Unit) {
        if (icy || done || preview != null) return@LaunchedEffect
        if (reduce) still() else { delay(320); light() }
    }
    val face = lerp(Color(0xFF5AA9F5), colors.surface, warm.value)
    val light = lerp(Color(0xFF7FC0FF), colors.soft, warm.value)
    val edge = lerp(Color(0xFF2774C9), colors.line, warm.value)
    val height by animateDpAsState(if (done) 190.dp else 270.dp, spring(.8f, Spring.StiffnessLow), label = "streak-stage")
    val fresh = stage.days > 0 && stage.days == count && status.activeToday
    Column(
        Modifier.fillMaxWidth().paperSheet(face, light, edge).verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Image(painterResource(R.drawable.art_close), "Fechar",
            Modifier.align(Alignment.End).profileAction(role = Role.Button, onClick = onClose).padding(8.dp).size(30.dp))
        val waiting = icy && taps < 3 && !done
        Canvas(
            Modifier.fillMaxWidth().height(height)
                .then(if (waiting) Modifier.profileAction(role = Role.Button, onClick = ::tap) else Modifier)
                .semantics { contentDescription = if (waiting) "Fogo congelado. Toque para quebrar o gelo" else if (done) "Fogo aceso: ${stage.name}" else "Acendendo o fogo" },
        ) {
            thawScene(preview ?: ThawScene(phase.value, flamePhase.value, crack.value, shake.value, burst.value, glow.value, ember.value, climb.value, flare.value, sparks.value, stage))
        }
        if (waiting) {
            val days = scene.missed.size
            Text("Seu fogo congelou", fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 24.sp, textAlign = TextAlign.Center,
                color = Color(0xFF0B1B3A), modifier = Modifier.semantics { heading() })
            Text(
                when (taps) {
                    0 -> (if (days == 1) "Você ficou 1 dia sem estudar. " else "Você ficou $days dias sem estudar. ") +
                        "Toque no gelo para salvar sua sequência de $count ${if (count == 1) "dia" else "dias"}."
                    1 -> "Está rachando. Toque de novo!"
                    else -> "Só mais um toque!"
                },
                fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 22.sp, textAlign = TextAlign.Center, color = Color(0xFF0B1B3A),
            )
            Text((if (days == 1) "Usa 1 dos seus " else "Usa $days dos seus ") + "${scene.record.freezesLeft + days} congelamentos. Se deixar apagar, volta para o zero.",
                fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 18.sp, textAlign = TextAlign.Center,
                color = Color(0xFF0B1B3A), modifier = Modifier.padding(bottom = 12.dp))
        }
        AnimatedVisibility(
            done,
            enter = if (reduce) fadeIn(tween(0)) else fadeIn(tween(320, 120)) + expandVertically(tween(380)) +
                slideInVertically(tween(420, easing = FastOutSlowInEasing)) { it / 4 },
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                StreakNumber(count)
                Text(if (fresh) "Novo fogo: ${stage.name}!" else if (count == 1) "dia de sequência" else "dias de sequência", fontFamily = ManropeFamily,
                    fontWeight = FontWeight.ExtraBold, fontSize = 24.sp, textAlign = TextAlign.Center, color = colors.text, modifier = Modifier.semantics { heading() })
                Text(
                    if (!status.activeToday) "O gelo segurou sua sequência. Estude hoje para ela crescer."
                    else FireStages.next(count)?.let { next -> (next.days - count).let { if (it == 1) "Falta 1 dia" else "Faltam $it dias" } + " para o fogo ${next.name}." }
                        ?: "Você chegou ao último fogo. Ele é seu.",
                    fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, textAlign = TextAlign.Center, color = colors.muted,
                )
                DailyStreakWeek(scene.record, scene.today)
                PaperButton("Vamos lá", onClose, Modifier.padding(top = 4.dp).fillMaxWidth(), style = PaperButtonStyle.Accent)
            }
        }
    }
}

/**
 * Moeda do jogo, a Poeira estelar, ganha na Poeira cósmica: planeta de papel azul-noite com anel fúcsia,
 * estrelas que piscam dentro e uma estrelinha que dá a volta no anel, passando por trás e pela frente.
 */
private val CoinNight = Color(0xFF1E1B4B)
private val CoinDusk = Color(0xFF3730A3)
private val CoinDeep = Color(0xFF0B0920)
private val CoinRing = Color(0xFFE879F9)
private val CoinRingBack = Color(0xFFA21CAF)

private fun DrawScope.sparkle(center: Offset, radius: Float, color: Color) {
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + radius * .28f, center.y - radius * .28f)
        lineTo(center.x + radius, center.y)
        lineTo(center.x + radius * .28f, center.y + radius * .28f)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - radius * .28f, center.y + radius * .28f)
        lineTo(center.x - radius, center.y)
        lineTo(center.x - radius * .28f, center.y - radius * .28f)
        close()
    }
    drawPath(path, color)
}

@Composable
internal fun PaperCoin(modifier: Modifier = Modifier) {
    val phase = rememberPhase(3600)
    Canvas(modifier) {
        val p = phase.value
        val unit = minOf(size.width, size.height) / 32f
        translate((size.width - 32f * unit) / 2f, (size.height - 32f * unit) / 2f + sin(p * TAU) * .6f * unit) {
            val center = Offset(16f * unit, 16f * unit)
            val ringTopLeft = Offset(1f * unit, 11.5f * unit)
            val ringSize = Size(30f * unit, 9f * unit)
            val ringStroke = Stroke(2.2f * unit)
            val angle = p * TAU
            val orbit = Offset(16f * unit + cos(angle) * 15f * unit, 16f * unit + sin(angle) * 4.5f * unit)
            rotate(-18f, center) {
                drawArc(CoinRingBack, 180f, 180f, false, ringTopLeft, ringSize, style = ringStroke)
                if (sin(angle) < 0f) sparkle(orbit, 2.6f * unit, Color.White.copy(alpha = .75f))
            }
            drawCircle(CoinDeep, 10.5f * unit, center + Offset(0f, 1.6f * unit))
            drawCircle(CoinNight, 10.5f * unit, center)
            // Faceta clara recortada no alto do planeta.
            clipPath(Path().apply { addOval(androidx.compose.ui.geometry.Rect(center, 10.5f * unit)) }) {
                facet(CoinDusk, unit, 4f, 4f, 24f, 4f, 9f, 17f, 4f, 15f)
            }
            listOf(Triple(12f, 12f, 0f), Triple(19f, 18.5f, .33f), Triple(13.5f, 20.5f, .66f)).forEach { (x, y, offset) ->
                val twinkle = (sin((p * 2f + offset) * TAU) + 1f) / 2f
                sparkle(Offset(x * unit, y * unit), (.9f + 1.1f * twinkle) * unit, Color.White.copy(alpha = .45f + .55f * twinkle))
            }
            rotate(-18f, center) {
                drawArc(CoinRing, 0f, 180f, false, ringTopLeft, ringSize, style = ringStroke)
                if (sin(angle) >= 0f) sparkle(orbit, 3f * unit, Color.White)
            }
        }
    }
}

private val ChipShape = RoundedCornerShape(topStart = 5.dp, topEnd = 13.dp, bottomEnd = 6.dp, bottomStart = 11.dp)

/** Botão de papel do tamanho do sino, tingido na cor de quem está dentro. */
private fun Modifier.headerChip(fill: Color, base: Color, light: Color, border: Color): Modifier =
    height(48.dp).paperPanel(fill, base, light, Color.Transparent, border, ChipShape, radius = 13.dp, facet = 16.dp, shift = 3.dp)
        .padding(start = 9.dp, end = 12.dp)

/** Saldo de Poeira estelar deste aparelho (cópia da conta), relido a cada gravação das recompensas. */
@Composable
internal fun rememberStardust(): Int {
    val context = LocalContext.current
    val store = remember { MathLocalStore(context.applicationContext) }
    val revision by MathLocalStore.rewardsRevision.collectAsState()
    return remember(revision) { store.stardust() }
}

/** Ao lado do sino: a moeda com o saldo e a chama da sequência, acesa se o dia já conta, apagada se não. */
@Composable
internal fun HeaderStreakChips(streaks: List<ProfileStreak>, coins: Int = 0, modifier: Modifier = Modifier) {
    val streak = streaks.firstOrNull { it.record != null }
    val count = streak?.days ?: 0
    val lit = streak?.record?.let { record -> streak.today?.let { record.status(it).activeToday } } ?: false
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.headerChip(Color(0xFFF3EEFF), Color(0xFFA99BD9), Color(0xFFE2D8FF), Color(0xFFCFC4F3))
            .clearAndSetSemantics { contentDescription = "Poeira estelar: $coins" },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            PaperCoin(Modifier.size(30.dp))
            Text(coins.toString(), fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = Color(0xFF312E81))
        }
        val open = LocalOpenStreak.current
        val chip = if (lit) Modifier.headerChip(Color(0xFFFFF0ED), Color(0xFFE2A098), Color(0xFFFFD9D2), Color(0xFFF4BDB4))
        else Modifier.headerChip(Color(0xFFF1EEF4), Color(0xFFBDB5C6), Color(0xFFE2DCE8), Color(0xFFD6CFDD))
        Row((if (open != null) Modifier.profileAction(role = Role.Button, onClick = open) else Modifier).then(chip).clearAndSetSemantics {
            contentDescription = if (streak == null) "Carregando a sequência" else
                "Sequência de dias: $count, " + if (lit) "chama acesa hoje" else "chama apagada, faça uma atividade hoje"
        }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            PaperFlame(Modifier.size(22.dp, 28.dp), lit = lit, days = count)
            Text(if (streak == null) "…" else count.toString(), fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp,
                color = if (lit) Color(0xFFC81E3A) else Color(0xFF6E6779))
        }
    }
}
