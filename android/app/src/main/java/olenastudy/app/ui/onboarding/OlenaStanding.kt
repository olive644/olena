package olenastudy.app.ui.onboarding

import android.provider.Settings
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.input.pointer.pointerInput
import olenastudy.app.R
import olenastudy.app.ui.LocalReduceMotion
import kotlin.math.PI
import kotlin.math.sin

/*
 * A Olena em pé, um boneco de papel articulado: cada peça (rabo, corpo, braços, cabeça, pupilas) é um recorte da mesma arte e só gira no
 * próprio encaixe ou desliza. Nada muda de escala, então o papel nunca estica, e os pés ficam no chão fora do pulo.
 */

/** Lado da prancheta em que os recortes foram feitos; todas as medidas abaixo estão nela. */
internal const val OLENA_BOARD = 777f
private const val BOARD = OLENA_BOARD
/** Folga no alto da prancheta para o pulo e o balanço caberem sem corte. */
private const val FIT = .93f
private const val FLOOR = 756f

/** Um instante da Olena. Ângulos em graus (positivo é horário) e distâncias na prancheta. [lid] e [joy] vão de 0 (aberto) a 1 (fechado). */
internal data class OlenaPose(
    val hop: Float = 0f, val sway: Float = 0f, val headX: Float = 0f, val headY: Float = 0f, val headTurn: Float = 0f,
    val armLeft: Float = 0f, val armRight: Float = 0f, val tail: Float = 0f,
    val gazeX: Float = 0f, val gazeY: Float = 0f, val lid: Float = 0f, val joy: Float = 0f,
    /** O susto: pupilas pequenas e suor. A Olena não tem boca. */
    val fear: Float = 0f,
)

private fun wave(t: Float, period: Float, phase: Float = 0f) = sin((t / period + phase) * 2f * PI.toFloat())
private fun smooth(from: Float, to: Float, v: Float): Float { val x = ((v - from) / (to - from)).coerceIn(0f, 1f); return x * x * (3f - 2f * x) }
private fun mix(a: Float, b: Float, k: Float) = a + (b - a) * k

private const val BLINK_SLOT = 3.3f
private val BlinkAt = floatArrayOf(1.2f, .7f, 1.7f, 1f, 2f, .6f, 1.4f)

/** Uma piscada: fecha em 90 ms, segura 45 ms e abre mais devagar, em 170 ms. */
private fun blinkOnce(t: Float) = if (t < 0f || t > .305f) 0f else if (t < .135f) smooth(0f, .09f, t) else 1f - smooth(.135f, .305f, t)

/** Piscadas em intervalos desiguais; uma em cada quatro é dupla. */
internal fun olenaBlink(t: Float): Float {
    val slot = (t / BLINK_SLOT).toInt()
    val at = t - slot * BLINK_SLOT - BlinkAt[slot % BlinkAt.size]
    return maxOf(blinkOnce(at), if (slot % 4 == 2) blinkOnce(at - .36f) else 0f)
}

private const val GAZE_SLOT = 2.3f
private val Gaze = arrayOf(0f to 0f, 9f to 1f, 0f to 0f, -9f to 0f, -4f to 6f, 0f to 0f, 6f to -5f, 0f to 0f)

private fun gaze(t: Float): Pair<Float, Float> {
    val slot = (t / GAZE_SLOT).toInt()
    val now = Gaze[slot % Gaze.size]
    val before = Gaze[(slot + Gaze.size - 1) % Gaze.size]
    val k = smooth(0f, .13f, t - slot * GAZE_SLOT)
    return mix(before.first, now.first, k) to mix(before.second, now.second, k)
}

/** Os jeitos de ficar parada. Cada um dura uma volta de [MOVE_SLOT] e nasce e morre no repouso, então um emenda no outro sem tranco. */
internal enum class OlenaMove { Rock, Curious, Dance, Bounce, Lean, TailPlay, Scan, Think, Proud, Search, Groove, Count, Sleepy, Startle }

private const val MOVE_SLOT = 4.4f
internal val OlenaMoves = listOf(OlenaMove.Rock, OlenaMove.Curious, OlenaMove.Dance, OlenaMove.TailPlay, OlenaMove.Lean, OlenaMove.Rock, OlenaMove.Bounce)

/** O braço nunca passa disso: a mão fica sempre abaixo do ombro, colada ao corpo. */
internal const val ARM_OUT = 20f
internal const val ARM_IN = 7f

private operator fun OlenaPose.plus(o: OlenaPose) = OlenaPose(
    hop + o.hop, sway + o.sway, headX + o.headX, headY + o.headY, headTurn + o.headTurn, armLeft + o.armLeft, armRight + o.armRight,
    tail + o.tail, gazeX + o.gazeX, gazeY + o.gazeY, maxOf(lid, o.lid), maxOf(joy, o.joy),
)

/** O trecho [u] (0 a 1) de um movimento. A cabeça e o rabo respondem um pouco depois do corpo. */
internal fun olenaMove(move: OlenaMove, u: Float): OlenaPose {
    val s = u * MOVE_SLOT
    val k = smooth(0f, .16f, u) - smooth(.84f, 1f, u)
    return when (move) {
        // Balança o peso de um pé para o outro.
        OlenaMove.Rock -> {
            val a = wave(s, 1.76f); val late = wave(s - .16f, 1.76f)
            OlenaPose(sway = 3.4f * a, headTurn = -3f * late, headX = 5f * late, armLeft = 5f + 6f * late, armRight = -5f + 6f * late, tail = -9f * late).times(k)
        }
        // Inclina a cabeça para um lado, pensa, e depois para o outro.
        OlenaMove.Curious -> {
            val side = smooth(.06f, .18f, u) - 2f * smooth(.46f, .6f, u) + smooth(.86f, .97f, u)
            OlenaPose(sway = 1.4f * side, headTurn = 6f * side, headX = 6f * side, headY = 3f * kotlin.math.abs(side), gazeX = 8f * side, gazeY = -4f * kotlin.math.abs(side), armLeft = 3f * side, armRight = 3f * side, tail = -6f * side)
        }
        // Dança no lugar: o corpo vai para um lado e a cabeça marca o tempo.
        OlenaMove.Dance -> {
            val a = wave(s, 1.1f); val late = wave(s - .1f, 1.1f); val beat = wave(s, .55f, -.25f)
            OlenaPose(sway = 2.8f * a, headTurn = 3.6f * late, headX = 7f * late, headY = 4f * beat, armLeft = 6f + 9f * a, armRight = -6f + 9f * a, tail = 11f * late, joy = smooth(.3f, .36f, u) - smooth(.64f, .7f, u)).times(k)
        }
        // Dois pulinhos quase sem sair do chão.
        OlenaMove.Bounce -> {
            val n = ((u - .2f) / .15f).coerceIn(0f, 3.999f); val x = n - n.toInt()
            val up = if (u < .2f || u > .8f) 0f else 4f * x * (1f - x)
            val turn = if (n.toInt() % 2 == 0) 1f else -1f
            OlenaPose(hop = -11f * up, headY = 4f * (1f - up) * k, headTurn = 2f * turn * up, armLeft = 12f * up, armRight = -12f * up, tail = -8f * up)
        }
        // Encosta o peso num lado só e curte de olhos fechados.
        OlenaMove.Lean -> {
            val hold = smooth(.05f, .26f, u) - smooth(.74f, .95f, u)
            OlenaPose(sway = -3.6f * hold + .7f * hold * wave(s, 1.3f), headTurn = -4.5f * hold + 1.2f * hold * wave(s - .15f, 1.3f), headX = -5f * hold, headY = 3f * hold, armLeft = 4f * hold, armRight = -9f * hold, tail = 10f * hold + 5f * hold * wave(s, 1.3f), joy = smooth(.28f, .33f, u) - smooth(.68f, .73f, u))
        }
        // Olha para o próprio rabo, que abana depressa.
        OlenaMove.TailPlay -> {
            val look = smooth(.08f, .2f, u) - smooth(.76f, .9f, u)
            OlenaPose(sway = 1.6f * look, headTurn = 4.5f * look, headX = 5f * look, headY = 2f * look, gazeX = 9f * look, gazeY = 7f * look, armRight = -5f * look, tail = 12f * look * wave(s, .7f))
        }
        // Lê as respostas embaixo dela, uma por uma, e volta a olhar para a pessoa.
        OlenaMove.Scan -> {
            val look = smooth(.05f, .16f, u) - smooth(.8f, .92f, u)
            val step = smooth(.3f, .36f, u) + smooth(.46f, .52f, u) + smooth(.62f, .68f, u)
            OlenaPose(headY = (7f + 1.6f * step) * look, headTurn = (-2.4f + 1.6f * step) * look, gazeX = (-8f + 5f * step) * look, gazeY = (10f + 2f * step) * look, tail = 5f * look * wave(s, 1.4f))
        }
        // Pensa: cabeça de lado, olho no alto, e a ideia chega com um pulinho.
        OlenaMove.Think -> {
            val hold = smooth(.05f, .18f, u) - smooth(.62f, .7f, u)
            val x = ((u - .72f) / .14f).coerceIn(0f, 1f); val up = 4f * x * (1f - x)
            OlenaPose(hop = -14f * up, sway = 1.2f * hold, headTurn = 6.5f * hold - 2f * up, headX = 6f * hold, gazeX = 9f * hold, gazeY = -12f * hold, armLeft = 10f * up, armRight = -6f * hold - 8f * up, tail = 7f * hold * wave(s, 2.2f) - 9f * up)
        }
        // Peito para cima, olhos fechados de orgulho e o rabo abanando.
        OlenaMove.Proud -> {
            val hold = smooth(.06f, .2f, u) - smooth(.78f, .94f, u)
            OlenaPose(sway = 1.1f * hold * wave(s, 1.5f), headY = -8f * hold, headTurn = 3f * hold + 1.5f * hold * wave(s, 1.5f), armLeft = 11f * hold, armRight = -11f * hold, tail = 13f * hold * wave(s, .62f), joy = smooth(.2f, .26f, u) - smooth(.72f, .78f, u))
        }
        // Procura de um lado ao outro.
        OlenaMove.Search -> {
            val a = wave(s, 2.2f); val late = wave(s - .14f, 2.2f)
            OlenaPose(sway = 2.8f * a, headX = 9f * late, headY = 4f, headTurn = 4.5f * late, gazeX = 12f * a, gazeY = 7f, armLeft = 4f + 5f * a, armRight = -4f + 4f * a, tail = -8f * late).times(k)
        }
        // Curte um som: a cabeça bate no tempo e os ombros acompanham.
        OlenaMove.Groove -> {
            val beat = kotlin.math.abs(wave(s, 1.1f)); val a = wave(s, 1.1f)
            OlenaPose(sway = 1.8f * a, headX = 4f * a, headY = 8f * beat, headTurn = 5f * a, armLeft = 5f + 6f * a, armRight = -5f + 6f * a, tail = 10f * a, joy = smooth(.16f, .22f, u) - smooth(.8f, .86f, u)).times(k)
        }
        // Tique, taque: vira de um lado para o outro no passo do relógio.
        OlenaMove.Count -> {
            val n = (s / .55f).toInt(); val x = smooth(0f, .3f, s / .55f - n)
            val a = if (n % 2 == 0) -1f + 2f * x else 1f - 2f * x
            OlenaPose(sway = 2.2f * a, headTurn = 4.5f * a, headX = 5f * a, gazeX = 7f * a, armLeft = 4f + 4f * a, armRight = -4f + 4f * a, tail = -9f * a).times(k)
        }
        // Cochila em pé, a cabeça pesa, e acorda de repente.
        OlenaMove.Sleepy -> {
            val doze = smooth(.05f, .5f, u) - smooth(.6f, .64f, u)
            val x = ((u - .6f) / .13f).coerceIn(0f, 1f); val up = 4f * x * (1f - x)
            val shake = (smooth(.74f, .78f, u) - smooth(.88f, .95f, u)) * wave(s, .3f)
            OlenaPose(hop = -12f * up, sway = -2.6f * doze, headX = -5f * doze + 3f * shake, headY = 14f * doze - 4f * up, headTurn = -7f * doze + 4f * shake, armLeft = 9f * up, armRight = -9f * up, tail = -6f * doze - 8f * up, lid = .96f * (smooth(.12f, .34f, u) - smooth(.6f, .63f, u)))
        }
        // Leva um sustinho, confere o que foi e disfarça.
        OlenaMove.Startle -> {
            val x = ((u - .1f) / .12f).coerceIn(0f, 1f); val up = 4f * x * (1f - x)
            val wary = smooth(.1f, .2f, u) - smooth(.66f, .8f, u)
            OlenaPose(hop = -20f * up, sway = 2.2f * wary, headX = 7f * wary, headY = -5f * up, headTurn = 3.5f * wary, armLeft = 14f * up + 5f * wary, armRight = -14f * up - 5f * wary, tail = -12f * wary, gazeX = -13f * wary, gazeY = 12f * wary)
        }
    }
}

private fun OlenaPose.times(k: Float) = OlenaPose(hop * k, sway * k, headX * k, headY * k, headTurn * k, armLeft * k, armRight * k, tail * k, gazeX * k, gazeY * k, lid, joy)

/**
 * A pose no segundo [t]: respiração, piscada e um balanço leve o tempo todo, com um movimento de [OlenaMove] por vez. [talk] e [hello] (0 a
 * 1, já amaciados) acalmam o repertório para ela falar e cumprimentar com a cabeça; [cheer] é o andamento da comemoração: abaixa, dá um
 * pulo e assenta balançando.
 */
internal fun olenaPose(t: Float, talk: Float = 0f, hello: Float = 0f, cheer: Float = 1f, moves: List<OlenaMove> = OlenaMoves): OlenaPose {
    val breath = wave(t, 3.6f)
    val (lookX, lookY) = gaze(t)
    val slot = (t / MOVE_SLOT).toInt()
    val party = smooth(0f, .08f, cheer) * (1f - smooth(.9f, 1f, cheer))
    val move = olenaMove(moves[slot % moves.size], t / MOVE_SLOT - slot).times((1f - .55f * talk.coerceIn(0f, 1f)) * (1f - party)).let { if (party > 0f || talk > .5f) it.copy(joy = 0f) else it }
    val free = 1f - smooth(0f, 4f, kotlin.math.abs(move.gazeX) + kotlin.math.abs(move.gazeY))
    val crouch = smooth(0f, .14f, cheer) - smooth(.14f, .24f, cheer)
    val air = ((cheer - .18f) / .34f).coerceIn(0f, 1f)
    val hop = 4f * air * (1f - air)
    val settle = (smooth(.5f, .56f, cheer) - smooth(.62f, 1f, cheer)) * wave(cheer - .52f, .24f)
    val nod = hello * wave(t, .9f)
    val base = OlenaPose(
        hop = -34f * hop,
        sway = .9f * wave(t, 4.1f) + 2.6f * settle + 1.2f * nod,
        headX = .18f * lookX * free,
        headY = -2.4f * breath - 3f * talk * wave(t, .56f) + 9f * crouch,
        headTurn = -.8f * wave(t - .2f, 4.1f) + lookX * .13f * free + talk * 1.3f * wave(t, 1.12f, .2f) + 3.4f * nod - 2.4f * settle,
        armLeft = 1.5f * breath + 14f * hop + 4f * settle,
        armRight = -1.5f * breath - 14f * hop + 4f * settle,
        tail = 5f * wave(t, 2.9f) + 1.5f * wave(t, 1.7f, .3f) - 8f * hop + 4f * nod,
        gazeX = lookX * free, gazeY = lookY * free,
        // Durante a comemoração o olho já está fechado de alegria: a piscada comum espera.
        lid = olenaBlink(t) * (1f - party), joy = smooth(.06f, .16f, cheer) - smooth(.8f, .92f, cheer),
    )
    val p = base + move
    return p.copy(armLeft = p.armLeft.coerceIn(-ARM_IN, ARM_OUT), armRight = p.armRight.coerceIn(-ARM_OUT, ARM_IN))
}

/** As reações a um toque nela, uma de cada vez: sacode a cabeça, ri balançando e pula de susto. [u] de 0 a 1. */
internal fun olenaPoke(kind: Int, u: Float): OlenaPose {
    val k = smooth(0f, .12f, u) - smooth(.75f, 1f, u)
    return when (kind % 3) {
        0 -> OlenaPose(headTurn = 6f * wave(u, .25f) * k, headX = 5f * wave(u, .25f) * k, armLeft = 6f * k, armRight = -6f * k, tail = 9f * wave(u, .34f) * k)
        1 -> OlenaPose(sway = 3f * wave(u, .34f) * k, headY = 5f * kotlin.math.abs(wave(u, .34f)) * k, armLeft = 9f * k, armRight = -9f * k, tail = 13f * wave(u, .25f) * k, joy = smooth(0f, .1f, u) - smooth(.86f, .97f, u))
        else -> { val x = (u / .45f).coerceIn(0f, 1f); val up = 4f * x * (1f - x); OlenaPose(hop = -26f * up, headY = -6f * up, armLeft = 15f * up, armRight = -15f * up, tail = -14f * up, sway = 1.6f * wave(u, .3f) * k * smooth(.45f, .55f, u)) }
    }
}

/** Com medo do fogo que ela mesma segura: braço esticado, corpo fugindo para o outro lado e um tremor miúdo. A cada estalo ela se encolhe e pede socorro com o olhar. */
internal fun olenaScared(t: Float): OlenaPose {
    val u = t % 2.4f
    val start = smooth(0f, .1f, u) - smooth(.35f, 1.1f, u)
    val plea = smooth(1.2f, 1.35f, u) - smooth(2f, 2.15f, u)
    val shiver = wave(t, .13f)
    return OlenaPose(
        hop = -9f * start,
        sway = 3.4f + 1.7f * start + .28f * shiver,
        headX = 11f + 7f * start + 1.8f * wave(t, .11f), headY = 5f - 5f * start,
        headTurn = 4.5f + 3f * start - 2f * plea + .5f * shiver,
        armLeft = ARM_OUT, armRight = -7f - 9f * start + 1.4f * shiver,
        tail = -13f * start + 5f * wave(t, .5f),
        gazeX = mix(-27f, 0f, plea), gazeY = mix(20f, 0f, plea),
        fear = 1f,
        lid = maxOf(.62f * start * smooth(.12f, .2f, u), olenaBlink(t)),
    )
}

/** O cumprimento depois do nome: três saltos do fundo até a frente, e então a dança de felicidade em voltas de [GREET_LOOP]. */
private const val GREET_HOPS = 3
internal const val GREET_HOP = .46f
internal const val GREET_LAND = GREET_HOPS * GREET_HOP
private const val GREET_LOOP = 4.8f

/** O quanto ela já chegou perto, de 0 (no fundo) a 1 (na frente). Só anda enquanto está no ar. */
internal fun greetNear(t: Float): Float {
    val step = (t / GREET_HOP).coerceIn(0f, GREET_HOPS.toFloat())
    val done = step.toInt()
    return if (done >= GREET_HOPS) 1f else (done + smooth(.14f, .86f, step - done)) / GREET_HOPS
}

/** A pose do cumprimento no segundo [t]. Os braços só abrem de leve: nunca passam do ombro. */
internal fun olenaGreeting(t: Float): OlenaPose {
    if (t < GREET_LAND) {
        val n = (t.coerceAtLeast(0f) / GREET_HOP).toInt()
        val x = t.coerceAtLeast(0f) / GREET_HOP - n
        val air = ((x - .14f) / .72f).coerceIn(0f, 1f)
        val up = 4f * air * (1f - air)
        val side = if (n % 2 == 0) 1f else -1f
        return OlenaPose(
            hop = -74f * up, sway = 3.4f * side * up, headTurn = -4f * side * up, headY = 11f * (1f - smooth(0f, .16f, x) + smooth(.84f, 1f, x)),
            armLeft = 18f * up, armRight = -18f * up, tail = -12f * side * up,
        )
    }
    val s = t - GREET_LAND
    val u = s % GREET_LOOP
    val k = smooth(0f, .5f, u) - smooth(3f, 3.5f, u)
    val a = wave(u, 1.2f); val late = wave(u - .11f, 1.2f)
    val n = ((u - 3.5f) / .5f).coerceIn(0f, 1.999f); val x = n - n.toInt()
    val up = if (u < 3.5f || u > 4.5f) 0f else 4f * x * (1f - x)
    val joy = smooth(.2f, .3f, u) - smooth(4.55f, 4.65f, u)
    return OlenaPose(
        hop = -44f * up,
        sway = 4.2f * a * k,
        headX = 7f * late * k, headY = 11f * (1f - smooth(0f, .28f, s)) + 5f * wave(u, .6f, -.25f) * k,
        headTurn = 4.6f * late * k + (if (n.toInt() == 0) 3f else -3f) * up,
        armLeft = (8f + 9f * a) * k + 17f * up, armRight = (-8f + 9f * a) * k - 17f * up,
        tail = 13f * wave(u, .6f) * k - 9f * up,
        // Chega de olho bem aberto: a piscada só entra entre uma risada e outra.
        lid = if (s < .5f) 0f else olenaBlink(t) * (1f - joy), joy = joy,
    )
}

/** Um recorte e o canto dele na prancheta. */
private class Piece(@param:DrawableRes val art: Int, val x: Int, val y: Int)

private val Tail = Piece(R.drawable.olena_stand_tail, 447, 505)
private val Body = Piece(R.drawable.olena_stand_body, 190, 454)
private val ArmLeft = Piece(R.drawable.olena_stand_arm_left, 135, 499)
private val ArmRight = Piece(R.drawable.olena_stand_arm_right, 422, 506)
private val Head = Piece(R.drawable.olena_stand_head, 46, 22)
private val PupilLeft = Piece(R.drawable.olena_stand_pupil_left, 185, 274)
private val PupilRight = Piece(R.drawable.olena_stand_pupil_right, 393, 294)

/** As beiradas dos dois pés: ela balança apoiada na de fora, então o pé do chão não escorrega. */
private val FootLeft = Offset(196f, 750f)
private val FootRight = Offset(470f, 750f)
private val Neck = Offset(337f, 520f)
private val ShoulderLeft = Offset(218.1f, 537.8f)
private val ShoulderRight = Offset(456f, 544f)
private val TailRoot = Offset(461.6f, 675f)

/** A gota de suor na testa, um recorte de papel preso à cabeça. */
private fun DrawScope.fright(k: Float) {
    fun paper(color: Color, cx: Float, cy: Float, vararg p: Float) =
        drawPath(Path().apply { for (i in p.indices step 2) if (i == 0) moveTo(cx + p[0] * k, cy + p[1] * k) else lineTo(cx + p[i] * k, cy + p[i + 1] * k); close() }, color)
    paper(Color(0xFF8FD3FF), 338f, 196f, 0f, -34f, 17f, 2f, 10f, 20f, -10f, 20f, -17f, 2f)
    paper(Color(0xFF3E9BE0), 338f, 196f, 0f, -34f, 17f, 2f, 10f, 20f, 0f, 20f)
}

/** Onde está a pata esquerda com o braço girado em [arm] graus. */
internal fun pawLeft(arm: Float): Offset {
    val a = arm * PI.toFloat() / 180f
    val d = Offset(185f, 662f) - ShoulderLeft
    return ShoulderLeft + Offset(d.x * kotlin.math.cos(a) - d.y * sin(a), d.x * sin(a) + d.y * kotlin.math.cos(a))
}

/** O contorno de um olho, com a caixa dele, para a pálpebra cobrir só o amarelo. */
internal class EyeShape(vararg points: Float) {
    val outline = Path().apply { for (i in points.indices step 2) if (i == 0) moveTo(points[0] * CUT, points[1] * CUT) else lineTo(points[i] * CUT, points[i + 1] * CUT); close() }
    val box = outline.getBounds()
}
/** Da arte inteira (1254) para a prancheta. */
private const val CUT = BOARD / 1254f
private val EyeLeft by lazy { EyeShape(390f, 402f, 463f, 469f, 491f, 590f, 431f, 676f, 339f, 694f, 240f, 636f, 217f, 518f, 280f, 437f) }
private val EyeRight by lazy { EyeShape(737f, 437f, 830f, 497f, 863f, 607f, 782f, 713f, 668f, 729f, 581f, 672f, 557f, 586f, 626f, 475f) }

private val LidLight = Color(0xFFFFD51F)
private val LidFold = Color(0xFFFFCB12)
private val LidLow = Color(0xFFFFC20D)
private val LidInk = Color(0xFF15110F)

/**
 * As pálpebras de papel amarelo descem e sobem até se encontrar na dobra preta do olho fechado, a mesma das outras poses. No sorriso ([joy])
 * a dobra vira para cima.
 */
internal fun DrawScope.eyelids(eye: EyeShape, lid: Float, joy: Float) {
    val shut = maxOf(lid, joy).coerceIn(0f, 1f)
    if (shut <= .01f) return
    val b = eye.box
    fun x(k: Float) = b.left + b.width * k
    fun y(k: Float) = b.top + b.height * k
    val ends = smooth(.72f, 1f, shut)
    // A pálpebra desce quase reta e só dobra no fim: dobrada desde cima ela pareceria brava no meio da piscada.
    val bend = smooth(.6f, 1f, shut)
    val left = Offset(mix(b.left - 4f, x(mix(.12f, .15f, joy)), ends), y(mix(.55f, mix(.52f, .62f, joy), bend)))
    val mid = Offset(x(.48f), y(mix(.55f, mix(.67f, .40f, joy), bend)))
    val right = Offset(mix(b.right + 4f, x(mix(.89f, .85f, joy)), ends), y(mix(.55f, mix(.46f, .58f, joy), bend)))
    val down = -(b.height * .78f) * (1f - shut)
    val rise = b.height * .62f * (1f - shut)
    fun sheet(p: List<Offset>) = Path.combine(PathOperation.Intersect, Path().apply { p.forEachIndexed { i, o -> if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) }; close() }, eye.outline)
    val far = 260f
    drawPath(sheet(listOf(Offset(b.left - 9f, left.y + rise), Offset(left.x, left.y + rise), Offset(mid.x, mid.y + rise), Offset(right.x, right.y + rise), Offset(b.right + 9f, right.y + rise), Offset(b.right + 9f, b.bottom + far), Offset(b.left - 9f, b.bottom + far))), LidLow)
    drawPath(sheet(listOf(Offset(b.left - 9f, left.y + down), Offset(left.x, left.y + down), Offset(mid.x, mid.y + down), Offset(mid.x + 30f, b.top - far), Offset(b.left - 9f, b.top - far))), LidLight)
    drawPath(sheet(listOf(Offset(mid.x - .5f, mid.y + down), Offset(right.x, right.y + down), Offset(b.right + 9f, right.y + down), Offset(b.right + 9f, b.top - far), Offset(mid.x + 29.5f, b.top - far))), LidFold)
    val ink = Path().apply {
        val h = mix(5f, 11f, shut)
        moveTo(left.x, left.y + down - h); lineTo(mid.x, mid.y + down - h); lineTo(right.x, right.y + down - h)
        lineTo(right.x, right.y + down + h); lineTo(mid.x, mid.y + down + h); lineTo(left.x, left.y + down + h); close()
    }
    drawPath(Path.combine(PathOperation.Intersect, ink, eye.outline), LidInk)
}

/** Desenha a [pose] parada: usada pela animação, pelo movimento reduzido e pelos testes. */
@Composable
internal fun OlenaFigure(modifier: Modifier = Modifier, held: (DrawScope.(hand: Offset) -> Unit)? = null, pose: () -> OlenaPose) {
    @Composable
    fun art(piece: Piece): ImageBitmap {
        val image = ImageBitmap.imageResource(piece.art)
        // Reduzida para 120 dp a borda do papel cintilaria a cada giro; com os níveis menores prontos ela fica lisa.
        return remember(image) { image.also { it.asAndroidBitmap().setHasMipMap(true) } }
    }
    val tail = art(Tail); val body = art(Body); val armLeft = art(ArmLeft); val armRight = art(ArmRight)
    val head = art(Head); val pupilLeft = art(PupilLeft); val pupilRight = art(PupilRight)
    Canvas(modifier) {
        val p = pose()
        val unit = size.minDimension / BOARD
        fun DrawScope.put(piece: Piece, image: ImageBitmap) = drawImage(image, dstOffset = IntOffset(piece.x, piece.y), dstSize = IntSize(image.width, image.height), filterQuality = FilterQuality.High)
        withTransform({
            translate((size.width - BOARD * unit) / 2f, (size.height - BOARD * unit) / 2f)
            scale(unit, unit, Offset.Zero)
            // A folga: menor por igual, apoiada no chão e no meio da figura.
            translate((BOARD - 767f * FIT) / 2f, BOARD * (1f - FIT) + (BOARD - FLOOR) * FIT - 6f + p.hop)
            scale(FIT, FIT, Offset.Zero)
        }) {
            withTransform({ rotate(p.sway, if (p.sway < 0f) FootLeft else FootRight) }) {
                withTransform({ rotate(p.tail, TailRoot) }) { put(Tail, tail) }
                put(Body, body)
                // O que ela segura fica atrás da pata e acompanha o braço, sem girar junto.
                held?.invoke(this, pawLeft(p.armLeft))
                withTransform({ rotate(p.armLeft, ShoulderLeft) }) { put(ArmLeft, armLeft) }
                withTransform({ rotate(p.armRight, ShoulderRight) }) { put(ArmRight, armRight) }
                withTransform({ translate(p.headX, p.headY); rotate(p.headTurn, Neck) }) {
                    put(Head, head)
                    // No susto as pupilas encolhem por igual, cada uma no próprio centro.
                    fun pupil(piece: Piece, image: ImageBitmap) = withTransform({
                        translate(p.gazeX, p.gazeY)
                        if (p.fear > 0f) scale(1f - .42f * p.fear, 1f - .42f * p.fear, Offset(piece.x + image.width / 2f, piece.y + image.height / 2f))
                    }) { put(piece, image) }
                    pupil(PupilLeft, pupilLeft); pupil(PupilRight, pupilRight)
                    if (p.fear > 0f) fright(p.fear)
                    eyelids(EyeLeft, p.lid, p.joy)
                    eyelids(EyeRight, p.lid, p.joy)
                }
            }
        }
    }
}

/**
 * A Olena do onboarding, viva: respira, pisca, olha em volta e se balança de um lado para o outro. [talking] acompanha a fala com a cabeça, [greeting] cumprimenta e
 * cada mudança de [cheer] (a partir de 1) faz um pulo de comemoração. Com movimento reduzido fica parada, de olhos abertos.
 */
@Composable
internal fun OlenaArt(modifier: Modifier = Modifier, talking: Boolean = false, greeting: Boolean = false, cheer: Int = 0, description: String? = null, moves: List<OlenaMove> = OlenaMoves, look: Offset? = null, nudge: Int = 0) {
    val context = LocalContext.current
    val still = LocalReduceMotion.current || LocalInspectionMode.current ||
        remember(context) { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
    val named = if (description == null) modifier else modifier.semantics { contentDescription = description }
    if (still) { OlenaFigure(named) { OlenaPose() }; return }
    var clock by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) withFrameNanos { clock = (it - start) / 1_000_000_000f }
    }
    val talk = animateFloatAsState(if (talking) 1f else 0f, spring(dampingRatio = 1f, stiffness = 90f), label = "fala")
    val hello = animateFloatAsState(if (greeting) 1f else 0f, spring(dampingRatio = .68f, stiffness = 130f), label = "cumprimento")
    val jump = remember { Animatable(1f) }
    LaunchedEffect(cheer) {
        if (cheer <= 0) return@LaunchedEffect
        jump.snapTo(0f)
        jump.animateTo(1f, tween(1150, easing = LinearEasing))
    }
    // Tocar nela faz uma graça por vez.
    var taps by remember { mutableIntStateOf(0) }
    val poke = remember { Animatable(1f) }
    val sounds = LocalOnbSounds.current
    LaunchedEffect(taps) { if (taps > 0) { (taps % 3).let { kind -> sounds?.play("onb-poke-$kind") { olenastudy.app.sound.OnboardingSounds.poke(kind) } }; poke.snapTo(0f); poke.animateTo(1f, tween(900, easing = LinearEasing)) } }
    // A cada letra digitada a cabeça marca de leve, e o olhar segue o texto.
    val tick = remember { Animatable(0f) }
    LaunchedEffect(nudge) { if (nudge > 0) { tick.snapTo(1f); tick.animateTo(0f, spring(dampingRatio = .4f, stiffness = 500f)) } }
    val watch = animateFloatAsState(if (look != null) 1f else 0f, spring(dampingRatio = 1f, stiffness = 160f), label = "atenção")
    val lookX = animateFloatAsState(look?.x ?: 0f, spring(dampingRatio = .9f, stiffness = 260f), label = "olhar")
    val lookY = animateFloatAsState(look?.y ?: 0f, spring(dampingRatio = .9f, stiffness = 260f), label = "olhar")
    OlenaFigure(
        named.popIn(rise = 26.dp, from = .82f, tilt = -5f, duration = 700, peak = 1.2f).pointerInput(Unit) { detectTapGestures { taps++ } },
    ) {
        val p = olenaPose(clock, talk.value, hello.value, jump.value, moves) + (if (poke.value < 1f) olenaPoke(taps, poke.value) else OlenaPose())
        val w = watch.value
        p.copy(
            headY = p.headY + 5f * tick.value + 4f * w, headTurn = p.headTurn * (1f - .5f * w) + .22f * lookX.value * w,
            gazeX = mix(p.gazeX, lookX.value, w), gazeY = mix(p.gazeY, lookY.value, w),
            armLeft = p.armLeft.coerceIn(-ARM_IN, ARM_OUT), armRight = p.armRight.coerceIn(-ARM_OUT, ARM_IN),
        )
    }
}
