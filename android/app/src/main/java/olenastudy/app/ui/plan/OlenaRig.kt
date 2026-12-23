package olenastudy.app.ui.plan

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import olenastudy.app.R
import olenastudy.app.ui.LocalReduceMotion
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** As reações da Olena. Cada uma usa o desenho inteiro da gata, sem peças soltas e sem esticar a imagem. */
internal enum class OlenaMood { Calm, Thinking, Happy, Angry, Sad, Pleading, Sleepy }

// Cada pose é um desenho inteiro (res/drawable-nodpi/olena_chess_*). O que mexe são pedaços rígidos do próprio desenho: as duas
// orelhas e o rabo giram em torno da raiz (como ossos de um rig de Rive), as pálpebras piscam por cima dos olhos, e o corpo todo
// respira, pula e balança. Nada é esticado: só gira, desloca e escala por igual. Coordenadas no quadro de 1024 por 1024 do desenho.

private const val Frame = 1024f

/** Um pedaço rígido do desenho (orelha ou rabo). O vértice 0 é a ponta; `base` são os vértices presos ao corpo. */
private class Part(val pts: FloatArray, val base: IntArray) {
    private val count = pts.size / 2
    private fun x(i: Int) = pts[i * 2]
    private fun y(i: Int) = pts[i * 2 + 1]

    val pivot: Offset = Offset(base.map { x(it) }.average().toFloat(), base.map { y(it) }.average().toFloat())

    /** O contorno um pouco maior que o desenho, para não sobrar fiapo da orelha parada atrás da que gira. */
    val cut: Path = run {
        val cx = (0 until count).map { x(it) }.average().toFloat()
        val cy = (0 until count).map { y(it) }.average().toFloat()
        Path().apply {
            for (i in 0 until count) {
                var px = x(i); var py = y(i)
                if (i !in base) {
                    val dx = px - cx; val dy = py - cy
                    val len = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
                    px += dx / len * 14f; py += dy / len * 14f
                }
                if (i == 0) moveTo(px, py) else lineTo(px, py)
            }
            close()
        }
    }

    /** O mesmo contorno, mas com a base empurrada para dentro do corpo, para a emenda nunca abrir quando gira. */
    val patch: Path = run {
        val tipX = x(0); val tipY = y(0)
        var dx = pivot.x - tipX; var dy = pivot.y - tipY
        val len = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
        dx = dx / len * 46f; dy = dy / len * 46f
        val cx = (0 until count).map { x(it) }.average().toFloat()
        val cy = (0 until count).map { y(it) }.average().toFloat()
        Path().apply {
            for (i in 0 until count) {
                var px = x(i); var py = y(i)
                if (i in base) { px += dx; py += dy } else {
                    val ox = px - cx; val oy = py - cy
                    val l = sqrt(ox * ox + oy * oy).coerceAtLeast(1f)
                    px += ox / l * 14f; py += oy / l * 14f
                }
                if (i == 0) moveTo(px, py) else lineTo(px, py)
            }
            close()
        }
    }
}

private class Eye(val half: Int, val closed: Int, val x: Int, val y: Int, val w: Int, val h: Int)

private class Pose(val res: Int, val earL: Part, val earR: Part, val tail: Part?, val eyes: List<Eye>, val star: Offset) {
    val parts: List<Part> = listOfNotNull(earL, earR, tail)
}

private fun eye(pose: String, i: Int, x: Int, y: Int, w: Int, h: Int, half: Int, closed: Int): Eye { check(pose.isNotEmpty() && i >= 0); return Eye(half, closed, x, y, w, h) }

private val Poses: List<Pose> = listOf(
    // 0 brava
    Pose(
        R.drawable.olena_chess_angry,
        Part(floatArrayOf(272f, 32f, 436f, 150f, 466f, 207f, 185f, 320f, 177f, 268f), intArrayOf(2, 3)),
        Part(floatArrayOf(866f, 122f, 868f, 260f, 842f, 345f, 815f, 425f, 583f, 235f, 660f, 168f), intArrayOf(3, 4)),
        Part(floatArrayOf(845f, 574f, 906f, 620f, 898f, 725f, 850f, 815f, 765f, 893f, 650f, 908f, 690f, 822f, 735f, 805f, 768f, 735f, 748f, 678f, 780f, 596f), intArrayOf(5, 6)),
        listOf(
            eye("angry", 0, 245, 388, 191, 162, R.drawable.olena_chess_eye_angry_0_half, R.drawable.olena_chess_eye_angry_0_closed),
            eye("angry", 1, 474, 414, 209, 150, R.drawable.olena_chess_eye_angry_1_half, R.drawable.olena_chess_eye_angry_1_closed),
        ),
        Offset(795f, 270f),
    ),
    // 1 calma, com a planta e a piscadela
    Pose(
        R.drawable.olena_chess_plant,
        Part(floatArrayOf(296f, 32f, 442f, 135f, 484f, 210f, 205f, 262f, 200f, 240f), intArrayOf(2, 3)),
        Part(floatArrayOf(800f, 140f, 822f, 232f, 808f, 330f, 745f, 455f, 575f, 225f, 640f, 180f), intArrayOf(3, 4)),
        Part(floatArrayOf(760f, 712f, 822f, 765f, 830f, 850f, 770f, 935f, 710f, 975f, 640f, 965f, 650f, 905f, 700f, 895f, 742f, 850f, 776f, 800f, 728f, 790f, 668f, 745f), intArrayOf(6, 7)),
        listOf(eye("plant", 0, 246, 276, 197, 215, R.drawable.olena_chess_eye_plant_0_half, R.drawable.olena_chess_eye_plant_0_closed)),
        Offset(752f, 285f),
    ),
    // 2 pensando, com a ampulheta
    Pose(
        R.drawable.olena_chess_hourglass,
        Part(floatArrayOf(338f, 32f, 478f, 135f, 530f, 222f, 232f, 305f, 225f, 258f), intArrayOf(2, 3)),
        Part(floatArrayOf(853f, 115f, 878f, 260f, 850f, 360f, 800f, 445f, 590f, 238f, 650f, 175f), intArrayOf(3, 4)),
        Part(floatArrayOf(790f, 645f, 848f, 695f, 835f, 765f, 790f, 840f, 730f, 870f, 655f, 850f, 660f, 820f, 745f, 790f, 775f, 745f, 728f, 735f, 660f, 722f, 695f, 662f), intArrayOf(5, 6)),
        listOf(
            eye("hourglass", 0, 264, 326, 166, 195, R.drawable.olena_chess_eye_hourglass_0_half, R.drawable.olena_chess_eye_hourglass_0_closed),
            eye("hourglass", 1, 464, 372, 193, 208, R.drawable.olena_chess_eye_hourglass_1_half, R.drawable.olena_chess_eye_hourglass_1_closed),
        ),
        Offset(798f, 290f),
    ),
    // 3 com sono
    Pose(
        R.drawable.olena_chess_sleepy,
        Part(floatArrayOf(228f, 32f, 402f, 198f, 470f, 252f, 128f, 358f, 118f, 292f), intArrayOf(2, 3)),
        Part(floatArrayOf(913f, 178f, 915f, 350f, 870f, 470f, 822f, 535f, 608f, 300f, 672f, 235f), intArrayOf(3, 4)),
        null,
        listOf(
            eye("sleepy", 0, 168, 476, 218, 128, R.drawable.olena_chess_eye_sleepy_0_half, R.drawable.olena_chess_eye_sleepy_0_closed),
            eye("sleepy", 1, 438, 530, 218, 130, R.drawable.olena_chess_eye_sleepy_1_half, R.drawable.olena_chess_eye_sleepy_1_closed),
        ),
        Offset(818f, 375f),
    ),
    // 4 pedindo
    Pose(
        R.drawable.olena_chess_pleading,
        Part(floatArrayOf(32f, 430f, 195f, 198f, 395f, 105f, 490f, 140f, 520f, 185f, 155f, 440f), intArrayOf(4, 5)),
        Part(floatArrayOf(990f, 415f, 870f, 285f, 800f, 205f, 660f, 190f, 830f, 490f), intArrayOf(3, 4)),
        Part(floatArrayOf(815f, 605f, 888f, 658f, 886f, 745f, 845f, 815f, 780f, 893f, 690f, 892f, 640f, 890f, 690f, 832f, 742f, 790f, 738f, 652f), intArrayOf(6, 7)),
        listOf(
            eye("pleading", 0, 243, 256, 211, 227, R.drawable.olena_chess_eye_pleading_0_half, R.drawable.olena_chess_eye_pleading_0_closed),
            eye("pleading", 1, 490, 308, 211, 225, R.drawable.olena_chess_eye_pleading_1_half, R.drawable.olena_chess_eye_pleading_1_closed),
        ),
        Offset(843f, 340f),
    ),
    // 5 chorando
    Pose(
        R.drawable.olena_chess_crying,
        Part(floatArrayOf(35f, 365f, 205f, 122f, 370f, 82f, 490f, 130f, 340f, 160f, 135f, 410f), intArrayOf(3, 5)),
        Part(floatArrayOf(990f, 452f, 985f, 415f, 895f, 262f, 830f, 190f, 715f, 130f, 600f, 150f, 790f, 300f, 880f, 478f), intArrayOf(5, 6)),
        Part(floatArrayOf(785f, 652f, 850f, 680f, 885f, 740f, 850f, 850f, 830f, 895f, 760f, 925f, 655f, 915f, 685f, 880f, 740f, 840f, 710f, 760f, 712f, 700f), intArrayOf(6, 7)),
        listOf(
            eye("crying", 0, 240, 334, 199, 204, R.drawable.olena_chess_eye_crying_0_half, R.drawable.olena_chess_eye_crying_0_closed),
            eye("crying", 1, 486, 361, 197, 205, R.drawable.olena_chess_eye_crying_1_half, R.drawable.olena_chess_eye_crying_1_closed),
        ),
        Offset(855f, 310f),
    ),
    // 6 feliz, pulando
    Pose(
        R.drawable.olena_chess_jump,
        Part(floatArrayOf(358f, 32f, 510f, 150f, 540f, 215f, 250f, 285f, 280f, 200f), intArrayOf(2, 3)),
        Part(floatArrayOf(875f, 152f, 895f, 295f, 850f, 400f, 822f, 430f, 640f, 255f, 675f, 208f), intArrayOf(3, 4)),
        Part(floatArrayOf(872f, 702f, 915f, 760f, 842f, 880f, 722f, 920f, 646f, 886f, 648f, 848f, 715f, 825f, 770f, 790f, 768f, 740f, 802f, 708f), intArrayOf(4, 5)),
        listOf(eye("jump", 0, 302, 300, 188, 204, R.drawable.olena_chess_eye_jump_0_half, R.drawable.olena_chess_eye_jump_0_closed)),
        Offset(818f, 295f),
    ),
)

private fun poseOf(mood: OlenaMood): Int = when (mood) {
    OlenaMood.Angry -> 0
    OlenaMood.Calm -> 1
    OlenaMood.Thinking -> 2
    OlenaMood.Sleepy -> 3
    OlenaMood.Pleading -> 4
    OlenaMood.Sad -> 5
    OlenaMood.Happy -> 6
}

private fun tau(x: Float) = x * 2f * PI.toFloat()

/**
 * O estado de movimento da Olena, avançado quadro a quadro. As molas dão atraso e recuo às orelhas e ao rabo; as piscadas e os
 * toques de orelha acontecem sozinhos, em tempos sorteados. Com a mesma semente e os mesmos passos, o movimento é sempre o mesmo.
 */
internal class OlenaSim(seed: Int = 5) {
    private val random = Random(seed)
    var frame by mutableIntStateOf(0)
        private set
    var time = 0f
        private set

    val alpha = FloatArray(7).also { it[1] = 1f }
    var pop = 1f; private set
    private var popVel = 0f
    var dx = 0f; private set
    var dy = 0f; private set
    var rot = 0f; private set
    var breath = 1f; private set
    var earL = 0f; private set
    var earR = 0f; private set
    var tail = 0f; private set
    /** 0 aberto, 1 meio fechado, 2 fechado. */
    var lid = 0; private set
    var sparkle = 0f; private set

    private var earLVel = 0f; private var earRVel = 0f
    private var tailVel = 0f
    private var nextFlickL = 1.6f; private var nextFlickR = 2.9f
    private var nextBlink = 1.8f; private var blinkAt = -9f; private var blinkLen = .2f
    private var hopY = 0f; private var hopVel = 0f
    private var motion = 1f

    /** Um "pop" elástico com um pulinho, usado quando a reação muda. */
    fun nudge() { pop = .9f; popVel = 0f; hopVel = 520f }

    fun step(seconds: Float, mood: OlenaMood) {
        var left = seconds.coerceIn(0f, .1f)
        while (left > 0f) { val dt = minOf(left, 1f / 120f); tick(dt, mood); left -= dt }
        frame++
    }

    /** Vai direto à pose da reação, sem movimento, para quem reduz animações. */
    fun snap(mood: OlenaMood) {
        motion = 0f
        repeat(90) { tick(1f / 30f, mood) }
        frame++
    }

    private fun tick(dt: Float, mood: OlenaMood) {
        time += dt
        fun ease(current: Float, target: Float, rate: Float) = current + (target - current) * (1f - exp(-rate * dt))
        val m = motion
        val target = poseOf(mood)
        for (i in 0 until 7) alpha[i] = ease(alpha[i], if (i == target) 1f else 0f, 16f)

        // Respiração: escala por igual, nunca em um eixo só.
        val slow = mood == OlenaMood.Sleepy
        breath = 1f + (if (slow) .016f else .009f) * sin(tau(time / (if (slow) 4.4f else 3.2f))) * m

        // Movimento do corpo de cada reação.
        var wantDx = 0f; var wantDy = 0f; var wantRot = 0f
        when (mood) {
            OlenaMood.Calm -> { wantRot = 1.1f * sin(tau(time / 5.4f)); wantDy = -3f * sin(tau(time / 3.2f)) }
            OlenaMood.Thinking -> { wantRot = 2f * sin(tau(time / 3.6f)); wantDy = -2f * sin(tau(time / 2.4f)) }
            OlenaMood.Happy -> { wantRot = 4f * sin(tau(time / 1.4f)) }
            OlenaMood.Angry -> {
                val burst = ((time + .7f) % 3.1f).let { if (it < .55f) sin(PI.toFloat() * it / .55f) else 0f }
                wantDx = 5f * sin(tau(time * 15f)) * burst; wantRot = .7f * sin(tau(time * 11f)) * burst
            }
            OlenaMood.Sad -> { wantDy = 14f + 4f * sin(tau(time / 3.8f)); wantRot = 1.6f * sin(tau(time / 4.6f)) }
            OlenaMood.Pleading -> { wantDy = -9f * abs(sin(PI.toFloat() * time / 1.15f)); wantRot = 1.5f * sin(tau(time / 2.3f)) }
            OlenaMood.Sleepy -> { wantDy = 5f * sin(tau(time / 4.4f)) }
        }
        dx = ease(dx, wantDx * m, 18f); rot = ease(rot, wantRot * m, 9f)
        // Pulinho: salto de verdade (gravidade), sem esticar nada.
        if (mood == OlenaMood.Happy && m > 0f && hopY == 0f && hopVel == 0f && (time % .78f) < dt) hopVel = 360f
        hopVel -= 2600f * dt; hopY += hopVel * dt
        if (hopY < 0f) { hopY = 0f; hopVel = 0f }
        dy = ease(dy, wantDy * m, 9f) - hopY * m

        // Orelhas: cada uma se mexe sozinha de tempos em tempos, com mola, e as duas nunca juntas.
        val flickRate = when (mood) { OlenaMood.Angry, OlenaMood.Pleading, OlenaMood.Thinking -> .55f; OlenaMood.Sleepy -> 2.2f; else -> 1f }
        if (time >= nextFlickL) { earLVel += (if (random.nextBoolean()) 1f else -1f) * (120f + random.nextFloat() * 70f) * m; nextFlickL = time + (2.4f + random.nextFloat() * 3.6f) * flickRate }
        if (time >= nextFlickR) { earRVel += (if (random.nextBoolean()) 1f else -1f) * (120f + random.nextFloat() * 70f) * m; nextFlickR = time + (2.4f + random.nextFloat() * 3.6f) * flickRate }
        val earRest = if (mood == OlenaMood.Happy) 2.2f * sin(tau(time * 1.4f)) else 0f
        earLVel += (-300f * (earL - earRest * m) - 15f * earLVel) * dt; earL += earLVel * dt
        earRVel += (-300f * (earR + earRest * m) - 15f * earRVel) * dt; earR += earRVel * dt

        // Rabo: balança em ondas, mais rápido e mais largo conforme o humor, e segue com atraso por mola.
        val (amp, speed) = when (mood) {
            OlenaMood.Angry -> 7f to 5.6f
            OlenaMood.Happy -> 9f to 6.4f
            OlenaMood.Thinking -> 4f to 4.2f
            OlenaMood.Pleading -> 4f to 2.6f
            OlenaMood.Sad -> 2f to 1.4f
            OlenaMood.Sleepy -> 1.5f to 1.1f
            OlenaMood.Calm -> 5f to 2.2f
        }
        val tailWant = amp * sin(time * speed) * m
        tailVel += (-70f * (tail - tailWant) - 7.5f * tailVel) * dt; tail += tailVel * dt

        // Piscadas: sozinhas, às vezes duas seguidas. Meio fechado, fechado, meio fechado.
        if (time >= nextBlink) {
            blinkAt = time; blinkLen = if (mood == OlenaMood.Sleepy) .42f else .2f
            nextBlink = time + (if (random.nextFloat() < .22f) .42f else 2.3f + random.nextFloat() * 2.7f)
        }
        val since = time - blinkAt
        lid = if (m == 0f || since !in 0f..blinkLen) 0 else when {
            since < blinkLen * .28f || since > blinkLen * .74f -> 1
            else -> 2
        }

        // Brilho da estrelinha da orelha.
        sparkle = ((time + 1.3f) % 4.6f).let { if (it < .9f) it / .9f else -1f } * m.coerceAtLeast(0f)
        if (m == 0f) sparkle = -1f

        // Pop elástico.
        popVel += (-260f * (pop - 1f) - 12f * popVel) * dt; pop += popVel * dt
    }
}

/** A Olena animada. Com "reduzir movimento", fica parada na pose da reação. `size` é o lado do quadrado. */
@Composable
internal fun OlenaArt(mood: OlenaMood, size: Dp, modifier: Modifier = Modifier) {
    val reduce = LocalReduceMotion.current
    val sim = remember { OlenaSim() }
    val current by rememberUpdatedState(mood)
    LaunchedEffect(mood, reduce) { if (reduce) sim.snap(mood) else sim.nudge() }
    LaunchedEffect(reduce) {
        if (reduce) return@LaunchedEffect
        var last = 0L
        while (true) {
            androidx.compose.runtime.withFrameNanos { now ->
                if (last != 0L) sim.step((now - last) / 1_000_000_000f, current)
                last = now
            }
        }
    }
    OlenaFigure(sim, size, modifier)
}

/** Só o desenho, a partir do estado de movimento. */
@Composable
internal fun OlenaFigure(sim: OlenaSim, size: Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size).semantics { contentDescription = "Olena, a gata que joga xadrez com você" }) {
        Poses.forEachIndexed { index, pose -> PoseLayer(index, pose, sim) }
    }
}

@Composable
private fun PoseLayer(index: Int, pose: Pose, sim: OlenaSim) {
    val image = ImageBitmap.imageResource(pose.res)
    val halves = pose.eyes.map { ImageBitmap.imageResource(it.half) }
    val closed = pose.eyes.map { ImageBitmap.imageResource(it.closed) }
    Canvas(
        Modifier.fillMaxSize().graphicsLayer {
            sim.frame
            alpha = sim.alpha[index]
            compositingStrategy = CompositingStrategy.Offscreen
        },
    ) {
        sim.frame
        if (sim.alpha[index] > .004f) drawOlena(image, pose, halves, closed, sim, size.minDimension / Frame)
    }
}

private fun DrawScope.drawFull(image: ImageBitmap) = drawImage(
    image, IntOffset.Zero, IntSize(image.width, image.height), IntOffset.Zero, IntSize(Frame.toInt(), Frame.toInt()),
    filterQuality = FilterQuality.Medium,
)

private fun DrawScope.clipOut(paths: List<Path>, at: Int, block: DrawScope.() -> Unit) {
    if (at == paths.size) block() else clipPath(paths[at], ClipOp.Difference) { clipOut(paths, at + 1, block) }
}

private fun DrawScope.drawOlena(image: ImageBitmap, pose: Pose, halves: List<ImageBitmap>, closed: List<ImageBitmap>, sim: OlenaSim, k: Float) {
    val feet = Offset(Frame / 2f, 1000f)
    withTransform({
        scale(k, k, Offset.Zero)
        translate(sim.dx, sim.dy)
        scale(sim.pop * sim.breath, sim.pop * sim.breath, feet)
        rotate(sim.rot, feet)
    }) {
        // O corpo, sem as orelhas e o rabo, que são desenhados de novo girando.
        clipOut(pose.parts.map { it.cut }, 0) { drawFull(image) }
        pose.parts.forEach { part ->
            val angle = when (part) { pose.earL -> sim.earL; pose.earR -> sim.earR; else -> sim.tail }
            withTransform({ rotate(angle, part.pivot) }) {
                clipPath(part.patch) {
                    drawFull(image)
                    if (part === pose.earR && sim.sparkle >= 0f) {
                        val s = sin(PI.toFloat() * sim.sparkle)
                        starburst(pose.star, 46f * s, Color.White)
                        starburst(pose.star, 24f * s, Color(0xFFFFE680))
                    }
                }
            }
        }
        // Pálpebras por cima dos olhos.
        if (sim.lid > 0) pose.eyes.forEachIndexed { i, eye ->
            val sprite = if (sim.lid == 1) halves[i] else closed[i]
            drawImage(sprite, IntOffset.Zero, IntSize(sprite.width, sprite.height), IntOffset(eye.x, eye.y), IntSize(eye.w, eye.h), filterQuality = FilterQuality.Medium)
        }
    }
}
