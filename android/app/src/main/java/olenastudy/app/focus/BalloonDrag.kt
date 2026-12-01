package olenastudy.app.focus

import kotlin.math.abs

/**
 * Arrasto do balão por coordenadas de TELA (rawX/rawY). O balão se move junto com o dedo, então
 * coordenadas locais da janela dariam deslocamento quase nulo; as da tela não têm esse problema.
 * Sem Android: recebe números e devolve a nova posição da janela, sempre dentro da tela.
 */
class BalloonDrag(private val slopPx: Int) {
    sealed interface Result {
        /** Dedo ainda dentro da folga do toque: nada muda. */
        data object None : Result
        /** [started] é o primeiro movimento depois de passar a folga do toque: só então o X de dispensar aparece. */
        data class Moved(val x: Int, val y: Int, val started: Boolean = false) : Result
        data object Tap : Result
        data object DragEnd : Result
    }

    private var downX = 0f
    private var downY = 0f
    private var startWindowX = 0
    private var startWindowY = 0
    private var dragging = false
    private var active = false

    fun down(rawX: Float, rawY: Float, windowX: Int, windowY: Int) {
        downX = rawX
        downY = rawY
        startWindowX = windowX
        startWindowY = windowY
        dragging = false
        active = true
    }

    fun move(rawX: Float, rawY: Float, viewWidth: Int, viewHeight: Int, screenWidth: Int, screenHeight: Int): Result =
        move(rawX, rawY, viewWidth, viewHeight, WindowBounds(0, 0, screenWidth, screenHeight))

    /** Como acima, limitando o balão à área permitida [bounds] (barras do sistema e origem da janela já descontadas). */
    fun move(rawX: Float, rawY: Float, viewWidth: Int, viewHeight: Int, bounds: WindowBounds): Result {
        if (!active) return Result.None
        val dx = rawX - downX
        val dy = rawY - downY
        if (!dragging && abs(dx) < slopPx && abs(dy) < slopPx) return Result.None
        val started = !dragging
        dragging = true
        val (x, y) = BalloonPolicy.clamp(startWindowX + dx.toInt(), startWindowY + dy.toInt(), viewWidth, viewHeight, bounds)
        return Result.Moved(x, y, started)
    }

    fun up(): Result {
        if (!active) return Result.None
        active = false
        return if (dragging) Result.DragEnd else Result.Tap
    }

    fun cancel(): Result {
        if (!active) return Result.None
        active = false
        return if (dragging) Result.DragEnd else Result.None
    }
}
