package olenastudy.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import olenastudy.app.ui.LocalReduceMotion

/**
 * Feedback visual dos botões do contador (Começar/Pausar/Retomar, reiniciar e Encerrar), igual ao da web
 * (src/styles.css, "Botões do contador", .timer-controls > button e .pomodoro-dial / ::after):
 *  - o botão apertado afunda (translateY 3 px, escala .94) em 60 ms e, ao soltar, volta em 460 ms com a curva
 *    elástica cubic-bezier(.3, 1.9, .5, 1), que passa do ponto (o "pulinho");
 *  - enquanto QUALQUER botão está apertado o tomate (dial) encolhe para .955 em 80 ms e, ao soltar, volta em 520 ms
 *    com cubic-bezier(.3, 1.8, .5, 1);
 *  - 12 quadradinhos de papel (confete) aparecem na hora, pequenos (escala .55), numa caixa maior que o tomate
 *    (inset -14% / -18%) e, ao soltar, se abrem para escala 1,12 girando 24 graus em 620 ms enquanto somem (a
 *    opacidade segue ease-in);
 *  - botão desabilitado não dispara nada (:active:not(:disabled));
 *  - "Reduzir movimento": sem confete e sem mexer no tomate; o botão ainda afunda, mas na hora (a regra da web só
 *    zera as transições, o :active continua valendo).
 * Só visual: não toca sessão, relógio, Rive, histórico nem sons.
 */
internal object FocusPressSpec {
    // Botões.
    const val BUTTON_SINK_DP = 3f
    const val BUTTON_PRESSED_SCALE = .94f
    const val BUTTON_PRESS_MS = 60
    const val BUTTON_RELEASE_MS = 460

    // Tomate.
    const val DIAL_PRESSED_SCALE = .955f
    const val DIAL_PRESS_MS = 80
    const val DIAL_RELEASE_MS = 520

    // Confete.
    const val CONFETTI_MS = 620
    const val CONFETTI_PRESSED_SCALE = .55f
    const val CONFETTI_END_SCALE = 1.12f
    const val CONFETTI_END_ROTATION = 24f

    // Caixa do confete em relação ao tomate: inset -14% (topo e base) e -18% (esquerda e direita).
    const val CONFETTI_INSET_Y = .14f
    const val CONFETTI_INSET_X = .18f

    val ButtonElastic = CubicBezierEasing(.3f, 1.9f, .5f, 1f)
    val DialElastic = CubicBezierEasing(.3f, 1.8f, .5f, 1f)
    val ConfettiBurst = CubicBezierEasing(.1f, .7f, .3f, 1f)
    val EaseIn = CubicBezierEasing(.42f, 0f, 1f, 1f)

    /** Um quadradinho: posição em % da caixa (como background-position do CSS), lado em dp e cor. */
    data class Piece(val xPercent: Float, val yPercent: Float, val sizeDp: Float, val color: Long)

    private const val YELLOW = 0xFFFFCF4AL
    private const val RED = 0xFFF26B5BL
    private const val GREEN = 0xFF62BD67L
    private const val PURPLE = 0xFFA78BFAL

    /** Os 12 quadradinhos do ::after, na mesma ordem, posições, tamanhos e cores do CSS. */
    val Confetti = listOf(
        Piece(.50f, 0f, 16f, YELLOW), Piece(.80f, .06f, 12f, RED), Piece(.96f, .28f, 15f, GREEN), Piece(1f, .54f, 12f, PURPLE),
        Piece(.92f, .82f, 14f, YELLOW), Piece(.66f, 1f, 16f, RED), Piece(.34f, 1f, 12f, GREEN), Piece(.08f, .82f, 15f, PURPLE),
        Piece(0f, .54f, 12f, YELLOW), Piece(.04f, .28f, 14f, RED), Piece(.20f, .06f, 16f, GREEN), Piece(.36f, 0f, 12f, PURPLE),
    )

    /** Retângulo da caixa do confete (esquerda, topo, largura, altura), em px, em volta de um tomate de [width] x [height]. */
    fun confettiBox(width: Float, height: Float): FloatArray = floatArrayOf(
        -CONFETTI_INSET_X * width, -CONFETTI_INSET_Y * height, width * (1f + 2f * CONFETTI_INSET_X), height * (1f + 2f * CONFETTI_INSET_Y),
    )

    /**
     * Canto superior esquerdo de um quadradinho dentro da caixa: o ponto [Piece.xPercent] do quadradinho cai no ponto
     * [Piece.xPercent] da caixa (semântica de background-position em %), ou seja, (caixa - lado) * porcentagem.
     */
    fun pieceTopLeft(piece: Piece, box: FloatArray, sizePx: Float): FloatArray = floatArrayOf(
        box[0] + (box[2] - sizePx) * piece.xPercent, box[1] + (box[3] - sizePx) * piece.yPercent,
    )

    /** Confete e transformação do tomate só existem com o movimento permitido. */
    fun dialEffectsEnabled(reduceMotion: Boolean): Boolean = !reduceMotion

    /** Duração da volta de um botão: na hora com "Reduzir movimento", senão 60 ms ao apertar e 460 ms ao soltar. */
    fun buttonDurationMs(pressed: Boolean, reduceMotion: Boolean): Int =
        if (reduceMotion) 0 else if (pressed) BUTTON_PRESS_MS else BUTTON_RELEASE_MS

    /** Progresso de uma curva elástica que passa do ponto: escala do botão para o progresso [p] (0 solto, 1 apertado). */
    fun buttonScale(p: Float): Float = 1f - (1f - BUTTON_PRESSED_SCALE) * p

    fun dialScale(p: Float): Float = 1f - (1f - DIAL_PRESSED_SCALE) * p
}

/** Quais botões do contador estão apertados agora (por id). O tomate e o confete reagem a "algum apertado". */
@Stable
class FocusPressState {
    private val down: SnapshotStateMap<Int, Boolean> = mutableStateMapOf()

    /** Algum botão do contador está apertado e habilitado. */
    val anyPressed: Boolean by derivedStateOf { down.values.any { it } }

    fun set(id: Int, pressed: Boolean) {
        if (down[id] != pressed) down[id] = pressed
    }
}

/**
 * Aplica ao botão o afundar elástico. Passe a MESMA [source] usada pelo botão (para saber quando está apertado) e o
 * estado [enabled] (desabilitado não afunda nem dispara o tomate).
 */
@Composable
internal fun Modifier.focusPressButton(source: InteractionSource, enabled: Boolean, state: FocusPressState?, id: Int): Modifier {
    val reduceMotion = LocalReduceMotion.current
    val pressedRaw by source.collectIsPressedAsState()
    val pressed = pressedRaw && enabled
    DisposableEffect(pressed) {
        state?.set(id, pressed)
        onDispose { state?.set(id, false) }
    }
    val progress by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = tween(FocusPressSpec.buttonDurationMs(pressed, reduceMotion), easing = FocusPressSpec.ButtonElastic),
        label = "focus-press-button",
    )
    val density = LocalDensity.current.density
    return this.graphicsLayer {
        translationY = FocusPressSpec.BUTTON_SINK_DP * density * progress
        val scale = FocusPressSpec.buttonScale(progress)
        scaleX = scale
        scaleY = scale
    }
}

/** Aplica ao tomate (dial) o encolher e o pulinho elástico enquanto algum botão do contador está apertado. */
@Composable
internal fun Modifier.focusPressDial(state: FocusPressState?): Modifier {
    if (state == null) return this
    val enabled = FocusPressSpec.dialEffectsEnabled(LocalReduceMotion.current)
    val pressed = enabled && state.anyPressed
    val progress by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = tween(if (!enabled) 0 else if (pressed) FocusPressSpec.DIAL_PRESS_MS else FocusPressSpec.DIAL_RELEASE_MS, easing = FocusPressSpec.DialElastic),
        label = "focus-press-dial",
    )
    return this.graphicsLayer {
        val scale = FocusPressSpec.dialScale(progress)
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Confete de papel em volta do tomate: aparece na hora (pequeno) quando um botão é apertado e, ao soltar, se abre
 * girando e some. Desenha FORA da área do tomate (a caixa é maior), então o pai não pode recortar. Use dentro da caixa
 * do tomate, com o mesmo tamanho dela.
 */
@Composable
internal fun FocusPressConfetti(state: FocusPressState, modifier: Modifier = Modifier) {
    if (!FocusPressSpec.dialEffectsEnabled(LocalReduceMotion.current)) return
    val pressed = state.anyPressed
    val alpha = remember { Animatable(0f) }
    val scale = remember { Animatable(FocusPressSpec.CONFETTI_END_SCALE) }
    val rotation = remember { Animatable(FocusPressSpec.CONFETTI_END_ROTATION) }
    var wasPressed by remember { mutableStateOf(false) }
    LaunchedEffect(pressed) {
        if (pressed) {
            wasPressed = true
            alpha.snapTo(1f)
            scale.snapTo(FocusPressSpec.CONFETTI_PRESSED_SCALE)
            rotation.snapTo(0f)
        } else if (wasPressed) {
            launch { alpha.animateTo(0f, tween(FocusPressSpec.CONFETTI_MS, easing = FocusPressSpec.EaseIn)) }
            launch { scale.animateTo(FocusPressSpec.CONFETTI_END_SCALE, tween(FocusPressSpec.CONFETTI_MS, easing = FocusPressSpec.ConfettiBurst)) }
            rotation.animateTo(FocusPressSpec.CONFETTI_END_ROTATION, tween(FocusPressSpec.CONFETTI_MS, easing = FocusPressSpec.ConfettiBurst))
        }
    }
    Canvas(modifier) {
        val a = alpha.value
        if (a <= 0f) return@Canvas
        val box = FocusPressSpec.confettiBox(size.width, size.height)
        val center = Offset(size.width / 2f, size.height / 2f)
        withTransform({
            scale(scale.value, scale.value, pivot = center)
            rotate(rotation.value, pivot = center)
        }) {
            FocusPressSpec.Confetti.forEach { piece ->
                val side = piece.sizeDp.dp.toPx()
                val topLeft = FocusPressSpec.pieceTopLeft(piece, box, side)
                drawRect(Color(piece.color), topLeft = Offset(topLeft[0], topLeft[1]), size = Size(side, side), alpha = a)
            }
        }
    }
}
