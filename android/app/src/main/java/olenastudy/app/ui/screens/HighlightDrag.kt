package olenastudy.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.dp
import olenastudy.app.ui.LocalReduceMotion

/** Onde o dedo soltou: em qual espaço (0 a 2) ou sobre o alvo de remoção. */
internal object HighlightDrop {
    /** Valor de [destination] para "Solte aqui para remover dos destaques". */
    const val REMOVE = -1

    /**
     * Destino sob [point] (em coordenadas da janela): o alvo de remoção (só se [allowRemove]) ou o espaço cuja área o
     * contém. Fora de todos, nulo, e soltar ali não muda nada (o `destination` de `use-card-highlight-drag.ts`).
     */
    fun destination(point: Offset, slots: Map<Int, Rect>, remove: Rect?, allowRemove: Boolean): Int? {
        if (allowRemove && remove != null && remove.contains(point)) return REMOVE
        return slots.entries.firstOrNull { it.value.contains(point) }?.key
    }
}

/**
 * Estado de um arrasto para os destaques, compartilhado entre quem arrasta (cartas, conquistas, espaços) e quem recebe
 * (os três espaços e o alvo de remoção). Posições em coordenadas da janela.
 */
@Stable
internal class HighlightDragState {
    var ghostId by mutableStateOf<String?>(null)
    var ghostAt by mutableStateOf(Offset.Zero)

    /** Espaço (0 a 2) ou [HighlightDrop.REMOVE] sob o dedo; nulo fora de qualquer destino. */
    var target by mutableStateOf<Int?>(null)
    val slots = mutableStateMapOf<Int, Rect>()
    var removeArea by mutableStateOf<Rect?>(null)

    /** Último espaço onde algo pousou, com um contador para reiniciar a animação de pouso. */
    var landed by mutableStateOf<Pair<Int, Int>?>(null)
    private var landings = 0

    val dragging: Boolean get() = ghostId != null

    fun land(slot: Int) {
        landings += 1
        landed = slot to landings
    }

    fun clear() {
        ghostId = null
        target = null
    }
}

/** Marca este espaço como destino do arrasto: guarda a área dele enquanto estiver na tela. */
@Composable
internal fun Modifier.dropSlot(state: HighlightDragState, index: Int): Modifier {
    DisposableEffect(state, index) { onDispose { state.slots.remove(index) } }
    return onGloballyPositioned { state.slots[index] = it.boundsInWindow() }
}

/** Marca a área do alvo de remoção (só existe enquanto se arrasta algo que já está nos destaques). */
@Composable
internal fun Modifier.removeTarget(state: HighlightDragState): Modifier {
    DisposableEffect(state) { onDispose { state.removeArea = null } }
    return onGloballyPositioned { state.removeArea = it.boundsInWindow() }
}

/**
 * Faz de quem recebe este modificador uma origem de arrasto para os destaques. [enabled] desliga (cartas não obtidas e
 * telas sem onde salvar nunca arrastam). Com [longPress] o arrasto só começa depois de segurar, para não competir com a
 * rolagem da lista (as conquistas; no site a placa já tem `touch-action: none`). [onDrop] recebe o destino ao soltar:
 * o espaço, [HighlightDrop.REMOVE] ou nulo.
 */
@Composable
internal fun Modifier.dragToHighlight(
    state: HighlightDragState,
    id: String,
    enabled: Boolean,
    allowRemove: Boolean,
    longPress: Boolean,
    onDrop: (Int?) -> Unit,
): Modifier {
    var origin by remember { mutableStateOf(Offset.Zero) }
    val drop by rememberUpdatedState(onDrop)
    return this
        .onGloballyPositioned { origin = it.positionInWindow() }
        .pointerInput(id, enabled, allowRemove, longPress) {
            if (!enabled) return@pointerInput
            var position = Offset.Zero
            fun update() {
                state.ghostAt = position
                state.target = HighlightDrop.destination(position, state.slots, state.removeArea, allowRemove)
            }
            val onStart: (Offset) -> Unit = { local ->
                position = origin + local
                state.ghostId = id
                update()
            }
            // A posição vem do próprio evento (relativa a este nó), e não da soma dos deslocamentos: a folga de toque
            // consumida antes do início do arrasto não vira erro acumulado.
            val onMove: (androidx.compose.ui.input.pointer.PointerInputChange, Offset) -> Unit = { change, _ ->
                change.consume()
                position = origin + change.position
                update()
            }
            val onEnd: () -> Unit = {
                val destination = HighlightDrop.destination(position, state.slots, state.removeArea, allowRemove)
                state.clear()
                drop(destination)
            }
            val onCancel: () -> Unit = { state.clear() }
            if (longPress) {
                detectDragGesturesAfterLongPress(onDragStart = onStart, onDragEnd = onEnd, onDragCancel = onCancel, onDrag = onMove)
            } else {
                detectDragGestures(onDragStart = onStart, onDragEnd = onEnd, onDragCancel = onCancel, onDrag = onMove)
            }
        }
}

/**
 * Faísca do pouso (\`achievement-drop-burst\`): cinco quadrados que crescem de 0,3 a 2 e giram até 55° enquanto somem em
 * 700 ms. Sem "Reduzir movimento" não aparece.
 */
@Composable
internal fun DropBurst(tick: Int, modifier: Modifier = Modifier) {
    val reduce = LocalReduceMotion.current
    if (reduce) return
    val progress = remember(tick) { Animatable(0f) }
    LaunchedEffect(tick) { progress.animateTo(1f, tween(700)) }
    Canvas(modifier) {
        val p = progress.value
        if (p >= 1f) return@Canvas
        val unit = 1.dp.toPx()
        val c = Offset(size.width / 2f, size.height / 2f)
        val scale = .3f + 1.7f * p
        val points = listOf(
            Offset(0f, 0f) to Color(0xFFFACC15), Offset(36f, -36f) to Color(0xFFFACC15), Offset(-36f, 36f) to Color(0xFF60CED3),
            Offset(40f, 30f) to Color(0xFFA779EF), Offset(-40f, -30f) to Color(0xFFFACC15),
        )
        rotate(55f * p, c) {
            points.forEach { (delta, color) ->
                val side = 8f * unit * scale
                drawRect(color.copy(alpha = 1f - p), topLeft = c + delta * (unit * scale) - Offset(side / 2f, side / 2f), size = Size(side, side))
            }
        }
    }
}
