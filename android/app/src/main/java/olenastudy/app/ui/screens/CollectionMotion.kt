package olenastudy.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.OlenaTheme

/** RoomPointsIcon original (room-paper-icons.tsx:2), inclusive dobras e profundidade. */
@Composable
internal fun CollectionFavoriteStar(favorite: Boolean, modifier: Modifier = Modifier) {
    val colors = OlenaTheme.colors
    val face = if (favorite) Color(0xFFFACC15) else colors.muted
    val depth = if (favorite) Color(0xFFA76B08) else if (colors.isDark) Color(0xFF35313E) else Color(0xFFE6DDC9)
    val fold = if (favorite) Color(0xFFFFF0B5) else if (colors.isDark) Color(0xFF262230) else Color(0xFFFBF2E2)
    Canvas(modifier) {
        fun polygon(vararg points: Pair<Float, Float>): Path = Path().apply {
            points.forEachIndexed { index, (x, y) -> if (index == 0) moveTo(x, y) else lineTo(x, y) }
            close()
        }
        withTransform({ scale(size.width / 48f, size.height / 48f, Offset.Zero) }) {
            drawPath(polygon(24f to 4f, 31f to 17f, 45f to 20f, 35f to 31f, 36f to 46f, 24f to 39f, 10f to 46f, 13f to 31f, 3f to 20f, 18f to 17f), depth)
            drawPath(polygon(24f to 1f, 31f to 14f, 45f to 17f, 35f to 28f, 36f to 43f, 24f to 36f, 10f to 43f, 13f to 28f, 3f to 17f, 18f to 14f), face)
            drawPath(polygon(24f to 1f, 24f to 25f, 3f to 17f, 18f to 14f), fold)
            drawPath(polygon(24f to 25f, 36f to 43f, 35f to 28f, 45f to 17f), fold)
        }
    }
}

/** Curvas do CSS do site: `ease-in-out`, `ease-out` e as curvas próprias das conquistas. */
internal object Easings {
    val EaseInOut = CubicBezierEasing(.42f, 0f, .58f, 1f)
    val EaseOut = CubicBezierEasing(0f, 0f, .58f, 1f)
    val Reveal = CubicBezierEasing(.2f, .8f, .25f, 1f)
    val Tier = CubicBezierEasing(.2f, .9f, .25f, 1.15f)
}

private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

/** Quadro de uma animação: opacidade, deslocamentos em dp, escala e giro em graus. */
internal data class MotionFrame(val alpha: Float, val translateXDp: Float = 0f, val translateYDp: Float = 0f, val scale: Float = 1f, val rotation: Float = 0f)

/** Brilhos em volta da carta (`ArcanaRadiance`, arcana-radiance.css): quantos, onde, de que cor e como se movem. */
internal object Glints {
    /** Posições (em % da carta) dos 12 brilhos; a raridade usa os primeiros 4, 6, 8 ou 12. */
    val positions = listOf(
        -3 to 12, 103 to 25, 17 to -2, 83 to 102, -4 to 73, 104 to 84, 64 to -2, 26 to 102, -5 to 43, 105 to 54, 43 to -3, 60 to 103,
    )

    fun count(rank: Int): Int = intArrayOf(4, 6, 8, 12)[rank.coerceIn(0, 3)]

    /** Tamanho em dp (a altura é 1,7 vez). */
    fun size(rank: Int): Float = floatArrayOf(9f, 11f, 14f, 17f)[rank.coerceIn(0, 3)]

    fun color(rank: Int, index: Int): Color =
        when (rank.coerceIn(0, 3)) {
            0 -> Color(0xFF85BD9C)
            1 -> Color(0xFF85B6FF)
            2 -> Color(0xFFB99AFF)
            else -> if (index % 2 == 1) Color(0xFFFFF1B7) else Color(0xFFFACC15)
        }

    const val DURATION_MS = 2800
    const val DELAY_STEP_MS = 140
    const val ITERATIONS = 2

    /** Tempo total até o último brilho terminar as duas voltas. */
    fun totalMs(rank: Int): Int = DURATION_MS * ITERATIONS + DELAY_STEP_MS * (count(rank) - 1)

    /**
     * Quadro do brilho [index] no instante [tMs] desde o começo: espera o atraso, repete duas voltas de 2,8 s e some.
     * Em cada volta sobe de 0 a 40 %, fica de 40 a 60 % e desce, com `ease-in-out` entre os pontos.
     */
    fun frame(rank: Int, index: Int, tMs: Float): MotionFrame {
        val local = tMs - index * DELAY_STEP_MS
        if (local < 0f || local >= DURATION_MS * ITERATIONS) return MotionFrame(alpha = 0f)
        val p = (local % DURATION_MS) / DURATION_MS
        val f = when {
            p < .4f -> Easings.EaseInOut.transform(p / .4f)
            p <= .6f -> 1f
            else -> Easings.EaseInOut.transform((1f - p) / .4f)
        }
        return when (rank.coerceIn(0, 3)) {
            0 -> MotionFrame(alpha = lerp(0f, .7f, f), scale = lerp(.5f, 1f, f))
            1 -> MotionFrame(alpha = lerp(0f, .8f, f), translateYDp = lerp(5f, -3f, f), scale = lerp(.4f, 1f, f))
            2 -> MotionFrame(alpha = lerp(0f, .85f, f), scale = lerp(.4f, 1f, f), rotation = lerp(-25f, 25f, f))
            else -> MotionFrame(alpha = lerp(0f, .9f, f), translateYDp = lerp(6f, -5f, f), scale = lerp(.4f, 1.2f, f), rotation = lerp(-20f, 30f, f))
        }
    }

    /** Contorno do brilho como `clip-path` do CSS, em frações de 0 a 1 do retângulo (largura x altura). */
    fun shape(rank: Int): List<Pair<Float, Float>> =
        when (rank.coerceIn(0, 3)) {
            0 -> listOf(.5f to 0f, 1f to .5f, .5f to 1f, 0f to .5f)
            1 -> listOf(.5f to 0f, .64f to .38f, 1f to .5f, .64f to .62f, .5f to 1f, .36f to .62f, 0f to .5f, .36f to .38f)
            2 -> listOf(.5f to 0f, .62f to .28f, .94f to .18f, .72f to .5f, .94f to .82f, .62f to .72f, .5f to 1f, .38f to .72f, .06f to .82f, .28f to .5f, .06f to .18f, .38f to .28f)
            else -> listOf(
                .5f to 0f, .61f to .34f, .86f to .14f, .66f to .39f, 1f to .5f, .66f to .61f, .86f to .86f, .61f to .66f,
                .5f to 1f, .39f to .66f, .14f to .86f, .34f to .61f, 0f to .5f, .34f to .39f, .14f to .14f, .39f to .34f,
            )
        }
}

/** Entrada das fichas: `arcana-enter` (300 ms) das cartas e a revelação das conquistas (380/450 ms), uma vez por ficha. */
internal object Entrance {
    const val ARCANA_MS = 300
    const val ACHIEVEMENT_MS = 450

    /** `arcana-enter`: sobe 14 px girando de -2° até ficar no lugar, com a opacidade de 0 a 1. */
    fun arcana(p: Float): MotionFrame = MotionFrame(alpha = p, translateYDp = (1f - p) * 14f, rotation = 2f * (p - 1f))

    /** Ficha de conquista: sobe 22 px e cresce de 0,94 a 1, com a opacidade de 0 a 1. */
    fun achievement(p: Float): MotionFrame = MotionFrame(alpha = p, translateYDp = (1f - p) * 22f, scale = .94f + .06f * p)
}

/** Troca de etapa na inspeção da conquista: a placa entra de lado, o brilho amarelo cresce e o texto sobe. */
internal object TierMotion {
    const val ART_MS = 560
    const val GLOW_MS = 700
    const val TEXT_MS = 380
    const val TEXT_DELAY_MS = 120
    const val FROM_DP = 36f

    /** `achievement-tier-in`: 0 % vem de [fromDp] com 0,8 de escala e -7°, 60 % passa de 1,06 e 2°, 100 % assenta. */
    fun art(p: Float, fromDp: Float): MotionFrame {
        val c = p.coerceIn(0f, 1f)
        return if (c < .6f) {
            val q = Easings.Tier.transform(c / .6f)
            MotionFrame(alpha = lerp(0f, 1f, q), translateXDp = lerp(fromDp, 0f, q), scale = lerp(.8f, 1.06f, q), rotation = lerp(-7f, 2f, q))
        } else {
            val q = Easings.Tier.transform((c - .6f) / .4f)
            MotionFrame(alpha = 1f, scale = lerp(1.06f, 1f, q), rotation = lerp(2f, 0f, q))
        }
    }

    /** `achievement-tier-glow`: o círculo amarelo cresce de 0,5 a 1,5 e acende até 40 % para sumir. */
    fun glow(p: Float): MotionFrame {
        val c = p.coerceIn(0f, 1f)
        val alpha = if (c < .4f) c / .4f else 1f - (c - .4f) / .6f
        return MotionFrame(alpha = alpha, scale = lerp(.5f, 1.5f, c))
    }

    /** `achievement-tier-text`: o texto sobe 8 px e aparece. */
    fun text(p: Float): MotionFrame = MotionFrame(alpha = p, translateYDp = (1f - p) * 8f)
}

/** Reluzente (`achievement-foil`): fase 0 a 1 da faixa de brilho e opacidade em cada instante do ciclo. */
internal object Foil {
    /** Ciclo da faixa dos selos raros: 5 s, indo e voltando; opacidade de 0,35 a 0,9. */
    const val RARE_PERIOD_MS = 5000

    /** Material das conquistas gerais: período em ms, intensidade e cor do brilho. */
    data class Material(val periodMs: Int, val strength: Float, val sheen: Color)

    fun material(tier: String?): Material? =
        when (tier) {
            "bronze" -> Material(10_000, .2f, Color(0x66E7AC76))
            "silver" -> Material(8_000, .35f, Color(0xAADCEAFF))
            "gold" -> Material(6_000, .55f, Color(0xCCFFE283))
            "emerald" -> Material(5_000, .7f, Color(0xDD8BFFD7))
            else -> null
        }

    /** Selo raro: ida e volta, posição de 0 a 1 e opacidade. Em `p` = 0 e 1 fica na ponta, em 0,5 na outra. */
    fun rare(p: Float): Pair<Float, Float> {
        val c = p.coerceIn(0f, 1f)
        val x = if (c < .5f) Easings.EaseInOut.transform(c / .5f) else Easings.EaseInOut.transform((1f - c) / .5f)
        return x to lerp(.35f, .9f, x)
    }

    /** Material: parado até 20 %, vai até 60 % (opacidade cheia) e volta até 100 %, como `achievement-material-shine`. */
    fun materialPhase(p: Float, strength: Float): Pair<Float, Float> {
        val c = p.coerceIn(0f, 1f)
        val x = when {
            c < .2f -> 0f
            c < .6f -> Easings.EaseInOut.transform((c - .2f) / .4f)
            else -> Easings.EaseInOut.transform((1f - c) / .4f)
        }
        return x to lerp(strength * .3f, strength, x)
    }
}

/** Aplica um [MotionFrame] a quem desenha, partindo do centro. */
internal fun Modifier.motion(frame: MotionFrame): Modifier =
    graphicsLayer {
        alpha = frame.alpha
        translationX = frame.translateXDp * density
        translationY = frame.translateYDp * density
        scaleX = frame.scale
        scaleY = frame.scale
        rotationZ = frame.rotation
    }

/**
 * Entrada de uma ficha [key], uma vez só na vida da tela: [seen] guarda o que já entrou, então rolar a lista de volta não
 * repete a animação. Com "Reduzir movimento" (ou [enabled] falso) a ficha já aparece no lugar.
 */
@Composable
internal fun Modifier.enterOnce(key: String, seen: MutableSet<String>, durationMs: Int, easing: androidx.compose.animation.core.Easing, frame: (Float) -> MotionFrame, enabled: Boolean = true): Modifier {
    val reduce = LocalReduceMotion.current
    val fresh = remember(key) { enabled && !reduce && seen.add(key) }
    val progress = remember(key) { Animatable(if (fresh) 0f else 1f) }
    LaunchedEffect(key) {
        if (fresh) progress.animateTo(1f, tween(durationMs, easing = easing))
    }
    return motion(frame(progress.value))
}

/**
 * Brilhos da carta: desenhados por cima da carta, mas fora da área dela (as posições vão de -5 % a 105 %).
 * Duas voltas de 2,8 s por brilho, com atraso de 140 ms entre eles, e some. Com "Reduzir movimento" não aparecem.
 */
@Composable
internal fun CardGlints(rank: Int, key: Any, modifier: Modifier = Modifier) {
    val reduce = LocalReduceMotion.current
    if (reduce) return
    var clock by remember(key) { mutableFloatStateOf(0f) }
    val animatable = remember(key) { Animatable(0f) }
    LaunchedEffect(key) {
        animatable.animateTo(Glints.totalMs(rank).toFloat(), tween(Glints.totalMs(rank), easing = LinearEasing)) { clock = value }
    }
    Canvas(modifier) {
        val unit = 1.dp.toPx()
        val size = Glints.size(rank) * unit
        val width = size
        val height = size * 1.7f
        Glints.positions.take(Glints.count(rank)).forEachIndexed { index, (px, py) ->
            val f = Glints.frame(rank, index, clock)
            if (f.alpha <= 0.001f) return@forEachIndexed
            val cx = this.size.width * px / 100f + width / 2f
            val cy = this.size.height * py / 100f + height / 2f
            val path = Path().apply {
                Glints.shape(rank).forEachIndexed { i, (sx, sy) ->
                    val x = -width / 2f + sx * width
                    val y = -height / 2f + sy * height
                    if (i == 0) moveTo(x, y) else lineTo(x, y)
                }
                close()
            }
            withTransform({
                translate(cx, cy + f.translateYDp * unit)
                rotate(f.rotation, Offset.Zero)
                scale(f.scale, f.scale, Offset.Zero)
            }) {
                drawPath(path, Glints.color(rank, index).copy(alpha = f.alpha))
            }
        }
    }
}
