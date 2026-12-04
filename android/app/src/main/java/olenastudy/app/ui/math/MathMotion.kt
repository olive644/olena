package olenastudy.app.ui.math

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlin.math.floor
import olenastudy.app.ui.LocalReduceMotion

/** `ease` do CSS, o padrão de toda @keyframes sem timing próprio. */
internal val CssEase = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)
internal val CssEaseInOut = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)

/** steps(n, end) do CSS: o valor só muda no fim de cada passo. */
internal fun cssSteps(n: Int) = Easing { floor(it * n) / n }

/**
 * Um quadro de @keyframes: deslocamento em dp, giro em graus, escala e opacidade. As propriedades
 * ausentes num quadro do CSS voltam ao estado do elemento, que aqui é o valor padrão.
 */
internal data class CssFrame(
    val at: Float,
    val x: Float = 0f,
    val y: Float = 0f,
    val rotate: Float = 0f,
    val scale: Float = 1f,
    val scaleY: Float = 1f,
    val alpha: Float = 1f,
)

/** Interpola os quadros como o navegador: a curva vale para cada trecho entre dois quadros. */
internal fun cssFrameAt(frames: List<CssFrame>, progress: Float, easing: Easing = CssEase): CssFrame {
    val t = progress.coerceIn(0f, 1f)
    val i = frames.indexOfLast { it.at <= t }.coerceIn(0, frames.lastIndex - 1)
    val a = frames[i]
    val b = frames[i + 1]
    val local = if (b.at <= a.at) 1f else easing.transform(((t - a.at) / (b.at - a.at)).coerceIn(0f, 1f))
    fun mix(u: Float, v: Float) = u + (v - u) * local
    return CssFrame(t, mix(a.x, b.x), mix(a.y, b.y), mix(a.rotate, b.rotate), mix(a.scale, b.scale), mix(a.scaleY, b.scaleY), mix(a.alpha, b.alpha))
}

internal fun GraphicsLayerScope.applyCssFrame(frame: CssFrame) {
    translationX = frame.x.dp.toPx()
    translationY = frame.y.dp.toPx()
    rotationZ = frame.rotate
    scaleX = frame.scale
    scaleY = frame.scale * frame.scaleY
    alpha = frame.alpha
}

/** As @keyframes do jogo (math-arcade.css, math-island-journey.css, math-place-treasure.css). */
internal object MathKeyframes {
    val arrive = listOf(CssFrame(0f, scale = 1.1f, alpha = 0f), CssFrame(1f))
    val depart = listOf(CssFrame(0f), CssFrame(1f, scale = 0.85f, alpha = 0f))
    val float = listOf(CssFrame(0f), CssFrame(.5f, y = -12f), CssFrame(1f))
    val cheer = listOf(CssFrame(0f), CssFrame(.4f, y = -8f, rotate = -4f), CssFrame(.7f, rotate = 3f), CssFrame(1f))
    val sigh = listOf(CssFrame(0f), CssFrame(.25f, x = -7f, rotate = -3f), CssFrame(.65f, x = 7f, rotate = 3f), CssFrame(1f))
    val count = listOf(CssFrame(0f, scale = .5f, alpha = 0f), CssFrame(.35f, scale = 1.12f), CssFrame(1f))
    val fire = listOf(CssFrame(0f), CssFrame(1f, scale = 1.12f, rotate = 4f))
    val reaction = listOf(CssFrame(0f, y = 15f, scale = .8f, alpha = 0f), CssFrame(1f))
    val heartLeft = listOf(CssFrame(0f), CssFrame(.2f, x = -3f, y = -5f, rotate = -10f), CssFrame(1f, x = -20f, y = 55f, rotate = -35f, alpha = 0f))
    val heartRight = listOf(CssFrame(0f), CssFrame(.2f, x = 3f, y = -5f, rotate = 10f), CssFrame(1f, x = 20f, y = 55f, rotate = 35f, alpha = 0f))
    val mapReturn = listOf(CssFrame(0f, scale = 1.25f, alpha = 0f), CssFrame(1f))
    val mapExit = listOf(CssFrame(0f), CssFrame(1f, scale = .8f, alpha = 0f))
    val chestDelivery = listOf(CssFrame(0f, y = -65f, scale = .5f, rotate = -15f, alpha = 0f), CssFrame(1f))
    val chestWait = listOf(CssFrame(0f), CssFrame(.25f, y = -5f, rotate = -3f), CssFrame(.42f, scaleY = .95f), CssFrame(.65f), CssFrame(1f))
    val chestReady = listOf(CssFrame(0f), CssFrame(.2f, rotate = -7f), CssFrame(.35f, rotate = 7f), CssFrame(.5f, y = -4f), CssFrame(1f))
    val clockTick = listOf(CssFrame(0f), CssFrame(.5f, rotate = 12f), CssFrame(1f))
    val bubbleIn = listOf(CssFrame(0f, y = 8f, alpha = 0f), CssFrame(1f))
}

/**
 * `animation: nome Xs both` uma vez: recomeça quando [key] muda. Com [frames] nulo não anima (a classe
 * saiu do elemento). "Reduzir movimento" mostra o estado final, como `animation: none` na web.
 */
@Composable
internal fun Modifier.cssAnimation(
    key: Any?,
    frames: List<CssFrame>?,
    durationMs: Int,
    easing: Easing = CssEase,
    delayMs: Int = 0,
): Modifier {
    val reduce = LocalReduceMotion.current
    val progress = remember(key, frames) { Animatable(if (reduce || frames == null) 1f else 0f) }
    LaunchedEffect(key, frames, reduce) {
        if (reduce || frames == null) progress.snapTo(1f) else progress.animateTo(1f, tween(durationMs, delayMs, LinearEasing))
    }
    if (frames == null || reduce) return this
    return this.graphicsLayer { applyCssFrame(cssFrameAt(frames, progress.value, easing)) }
}

/** `animation: nome Xs infinite` (ou `alternate infinite`). */
@Composable
internal fun Modifier.cssLoop(
    frames: List<CssFrame>,
    durationMs: Int,
    easing: Easing = CssEase,
    alternate: Boolean = false,
    enabled: Boolean = true,
): Modifier {
    val reduce = LocalReduceMotion.current
    val loop = rememberInfiniteTransition(label = "css-loop")
    val progress = loop.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(durationMs, easing = LinearEasing), if (alternate) RepeatMode.Reverse else RepeatMode.Restart),
        label = "css-loop-progress",
    )
    if (reduce || !enabled) return this
    return this.graphicsLayer { applyCssFrame(cssFrameAt(frames, progress.value, easing)) }
}
