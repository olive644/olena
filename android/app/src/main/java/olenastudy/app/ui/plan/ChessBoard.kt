package olenastudy.app.ui.plan

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import olenastudy.app.domain.chess.Move
import olenastudy.app.domain.chess.Sq
import olenastudy.app.ui.LocalReduceMotion
import kotlin.math.PI
import kotlin.math.sqrt

// O tabuleiro do xadrez, como na prévia aprovada: quadrado, de ponta a ponta, com a moldura roxa facetada do cartão original,
// casas creme e roxas, peças de tarot (sprites 180 x 210 contidos na própria casa) e movimento que desliza sem pular.

private val Paper = Color(0xFFFFFDF7)
private val RingLight = Color(0xFFFFE269)
private val RingBase = Color(0xFFFACC15)
private val RingShade = Color(0xFFD0A80D)
private val CheckBase = Color(0xFFE23D55)
private val CheckLight = Color(0xFFF58A97)
private val CheckDark = Color(0xFFA3162F)
private val SlideEasing = CubicBezierEasing(.3f, 0f, .2f, 1f)

// Medidas da moldura em dp, as mesmas da prévia: borda 1, aro 8 em cima, 5 nos lados esquerdo e embaixo e 9 à direita, coluna das
// fileiras com 16, linha das colunas com 15 e a borda das casas com 2.
private const val SquaresInset = 0f
private const val SquaresTop = 0f

private fun DrawScope.triangle(a: Offset, b: Offset, c: Offset, color: Color) {
    drawPath(Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); close() }, color)
}

/** Uma casa: a cor lisa mais as duas facetas do papel (clara no canto superior esquerdo, sombra no inferior direito). */
internal fun DrawScope.drawSquare(topLeft: Offset, c: Float, dark: Boolean, night: Boolean) {
    val base = when {
        dark && night -> Color(0xFF9C7AC9)
        dark -> Color(0xFFAC8BD8)
        night -> Color(0xFFF0E5CB)
        else -> Color(0xFFFFF4D9)
    }
    drawRect(base, topLeft, Size(c, c))
    triangle(topLeft, topLeft + Offset(c * .32f, 0f), topLeft + Offset(0f, c * .32f), Color.White.copy(alpha = if (dark) .10f else .17f))
    val br = topLeft + Offset(c, c)
    triangle(br, br - Offset(c * .24f, 0f), br - Offset(0f, c * .24f), (if (dark) Color(0xFF4B2373) else Color(0xFFB49E75)).copy(alpha = if (dark) .10f else .07f))
}

/**
 * O destino legal: quatro pontas amarelas facetadas nos cantos da casa e mais nada no meio, então a casa, a peça e as facetas
 * dela aparecem inteiras. Cada ponta é um L com a borda de fora clara e a de dentro mais escura.
 */
internal fun DrawScope.drawDestinationCorners(topLeft: Offset, c: Float) {
    val arm = c * .32f
    val thick = c * .13f
    for (sx in 0..1) for (sy in 0..1) {
        val hx = if (sx == 0) topLeft.x else topLeft.x + c - arm
        val hy = if (sy == 0) topLeft.y else topLeft.y + c - thick
        val vx = if (sx == 0) topLeft.x else topLeft.x + c - thick
        val vy = if (sy == 0) topLeft.y else topLeft.y + c - arm
        drawRect(RingBase, Offset(hx, hy), Size(arm, thick))
        drawRect(RingBase, Offset(vx, vy), Size(thick, arm))
        drawRect(if (sy == 0) RingLight else RingShade, Offset(hx, if (sy == 0) hy else hy + thick * .62f), Size(arm, thick * .38f))
        drawRect(if (sx == 0) RingLight else RingShade, Offset(if (sx == 0) vx else vx + thick * .62f, vy), Size(thick * .38f, arm))
    }
}

/** A casa em xeque: papel vermelho facetado, com dobra clara em cima e faceta funda embaixo, no lugar do tom da casa. */
internal fun DrawScope.drawCheckSquare(topLeft: Offset, c: Float) {
    drawRect(CheckBase, topLeft, Size(c, c))
    triangle(topLeft, topLeft + Offset(c * .62f, 0f), topLeft + Offset(0f, c * .62f), CheckLight)
    val br = topLeft + Offset(c, c)
    triangle(br, br - Offset(c * .55f, 0f), br - Offset(0f, c * .55f), CheckDark)
    drawRect(CheckDark, topLeft + Offset(0f, c * .94f), Size(c, c * .06f))
}

/** A casa da dica: lavanda facetada que respira devagar; a de destino ganha também as pontas amarelas. */
internal fun DrawScope.drawHintSquare(topLeft: Offset, c: Float, d: Float, destination: Boolean, pulse: Float) {
    drawRect(Color(0xFFA779EF).copy(alpha = .38f + .22f * pulse), topLeft, Size(c, c))
    triangle(topLeft, topLeft + Offset(c * .5f, 0f), topLeft + Offset(0f, c * .5f), Color.White.copy(alpha = .22f))
    drawRect(Color(0xFF6D28D9).copy(alpha = .75f), topLeft + Offset(d, d), Size(c - 2 * d, c - 2 * d), style = Stroke(2 * d))
    if (destination) drawDestinationCorners(topLeft, c)
}

/** A seta da dica, de papel amarelo facetado com contorno roxo fundo, do centro da casa de origem até a de destino. */
internal fun DrawScope.drawHintArrow(from: Offset, to: Offset, c: Float, progress: Float) {
    val dir = to - from
    val length = sqrt(dir.x * dir.x + dir.y * dir.y)
    if (length < 1f || progress <= 0f) return
    val u = dir / length
    val n = Offset(-u.y, u.x)
    val start = from + u * (c * .3f)
    val tip = start + u * ((length - c * .3f - c * .12f) * progress)
    val headLen = c * .46f
    val shaft = c * .11f
    val wing = c * .27f
    val neck = tip - u * headLen
    if ((tip - start).getDistance() < headLen * .6f) return
    val outline = Path().apply {
        moveTo((start + n * shaft).x, (start + n * shaft).y)
        lineTo((neck + n * shaft).x, (neck + n * shaft).y)
        lineTo((neck + n * wing).x, (neck + n * wing).y)
        lineTo(tip.x, tip.y)
        lineTo((neck - n * wing).x, (neck - n * wing).y)
        lineTo((neck - n * shaft).x, (neck - n * shaft).y)
        lineTo((start - n * shaft).x, (start - n * shaft).y)
        close()
    }
    val lightHalf = Path().apply {
        moveTo(start.x, start.y)
        lineTo((start + n * shaft).x, (start + n * shaft).y)
        lineTo((neck + n * shaft).x, (neck + n * shaft).y)
        lineTo((neck + n * wing).x, (neck + n * wing).y)
        lineTo(tip.x, tip.y)
        lineTo(neck.x, neck.y)
        close()
    }
    drawPath(outline, Color(0xFF4B2373), style = Stroke(c * .1f, join = androidx.compose.ui.graphics.StrokeJoin.Round))
    drawPath(outline, RingBase)
    drawPath(lightHalf, RingLight)
}

/** Os quatro cantos brancos em L da casa selecionada, a 4 dp da borda, com um fio de sombra. */
internal fun DrawScope.drawSelectionCorners(topLeft: Offset, c: Float, d: Float, alpha: Float) {
    val inset = 4f * d
    val arm = 8f * d
    val thick = 2f * d
    fun corners(color: Color, shift: Offset) {
        val x0 = topLeft.x + inset + shift.x
        val y0 = topLeft.y + inset + shift.y
        val x1 = topLeft.x + c - inset + shift.x
        val y1 = topLeft.y + c - inset + shift.y
        for ((x, sx) in listOf(x0 to 1f, x1 to -1f)) for ((y, sy) in listOf(y0 to 1f, y1 to -1f)) {
            drawRect(color, Offset(if (sx > 0) x else x - arm, if (sy > 0) y else y - thick), Size(arm, thick))
            drawRect(color, Offset(if (sx > 0) x else x - thick, if (sy > 0) y else y - arm), Size(thick, arm))
        }
    }
    corners(Color(0xFF39205B).copy(alpha = .4f * alpha), Offset(0f, d))
    corners(Paper.copy(alpha = alpha), Offset.Zero)
}

/**
 * O tabuleiro e a moldura. Mostra [board] (64 casas, brancas positivas) com a seleção, os destinos legais e o último lance que o
 * motor informa. O toque numa casa chama [onTap]; segurar uma peça sua e mover mais de 5 dp a arrasta, com o ponto de contato
 * sob o dedo: soltar num destino legal chama [onDrop] e soltar fora devolve a peça à origem.
 */
@Composable
internal fun ChessBoard(
    board: IntArray,
    motion: BoardMotion,
    night: Boolean,
    selected: Int,
    targets: Set<Int>,
    last: Move?,
    checkSquare: Int,
    hint: Move?,
    canGrab: (Int) -> Boolean,
    onTap: (Int) -> Unit,
    onGrab: (Int) -> Unit,
    onDrop: (from: Int, to: Int, release: Offset) -> Unit,
    modifier: Modifier = Modifier,
    onHover: (piece: Int, step: Int) -> Unit = { _, _ -> },
    onReturn: (piece: Int) -> Unit = {},
) {
    val reduce = LocalReduceMotion.current
    val sprites = rememberPieceSprites()
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val boardNow by rememberUpdatedState(board)
    val canGrabNow by rememberUpdatedState(canGrab)
    val targetsNow by rememberUpdatedState(targets)
    val onTapNow by rememberUpdatedState(onTap)
    val onGrabNow by rememberUpdatedState(onGrab)
    val onDropNow by rememberUpdatedState(onDrop)
    val onHoverNow by rememberUpdatedState(onHover)
    val onReturnNow by rememberUpdatedState(onReturn)
    val reduceNow by rememberUpdatedState(reduce)
    var selectMs by remember { mutableFloatStateOf(if (reduce) 5000f else 0f) }
    val badge = remember { Animatable(0f) }
    val reveal = remember { Animatable(if (reduce) 1f else 0f) }
    val hintBreath = remember { Animatable(0f) }
    val tremble = rememberInfiniteTransition(label = "xeque").animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(240, easing = LinearEasing)), label = "tremor")
    LaunchedEffect(checkSquare) {
        if (checkSquare >= 0) {
            badge.snapTo(0f)
            if (reduce) badge.snapTo(1f) else badge.animateTo(1f, spring(dampingRatio = .42f, stiffness = 520f))
        }
    }
    LaunchedEffect(hint) {
        if (reduce) reveal.snapTo(1f) else reveal.snapTo(0f)
        if (hint != null) {
            if (!reduce) reveal.animateTo(1f, tween(420, easing = SlideEasing))
            if (!reduce) while (true) { hintBreath.animateTo(1f, tween(900)); hintBreath.animateTo(0f, tween(900)) }
        }
    }
    // O relógio da peça escolhida: a apresentação dela, o leque de destinos e a mania de espera saem todos dele.
    LaunchedEffect(selected, reduce) {
        if (selected < 0 || reduce) return@LaunchedEffect
        selectMs = 0f
        val start = withFrameNanos { it }
        while (true) withFrameNanos { selectMs = (it - start) / 1_000_000f }
    }
    LaunchedEffect(motion.drag != null, reduce) { if (motion.drag != null && !reduce && !motion.busy) motion.hang() }

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val squares = maxWidth
        val cellDp = squares / 8
        val d = density.density
        SideEffect {
            motion.cell = with(density) { cellDp.toPx() }
            motion.origin = with(density) { Offset(SquaresInset.dp.toPx(), SquaresTop.dp.toPx()) }
        }
        Canvas(Modifier.fillMaxWidth().height(squares)) {
            val look = BoardLook(board, night, selected, selectMs, targets, last, checkSquare, hint, hintBreath.value, reveal.value, tremble.value, badge.value, reduce)
            drawBoardScene(look, motion, sprites, d)
        }
        // Uma camada de acessibilidade com as 64 casas: nome, peça e seleção, acionáveis por leitor de tela.
        Box(Modifier.offset(SquaresInset.dp, SquaresTop.dp).size(squares)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val offset = motion.origin
                    val from = motion.squareAt(down.position + offset)
                    if (from < 0) return@awaitEachGesture
                    val grab = canGrabNow(from) && !motion.busy
                    val slop = 5.dp.toPx()
                    val tapSlop = viewConfiguration.touchSlop
                    var dragging = false
                    var lastHover = -1
                    var visited = 0
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            val moved = (change.position - down.position).getDistance()
                            if (!change.pressed) {
                                if (dragging) {
                                    val ghost = motion.drag
                                    val to = motion.squareAt(change.position + offset)
                                    if (ghost != null && to >= 0 && to in targetsNow) {
                                        change.consume()
                                        onDropNow(from, to, ghost.position)
                                    } else {
                                        if (ghost != null) onReturnNow(ghost.piece)
                                        scope.launch { motion.returnDrag(reduceNow) }
                                    }
                                    dragging = false
                                } else if (!change.isConsumed && moved <= tapSlop) onTapNow(from)
                                break
                            }
                            if (change.isConsumed && !dragging) break
                            if (!dragging && grab && moved > slop) {
                                dragging = true
                                onGrabNow(from)
                            }
                            if (dragging) {
                                change.consume()
                                val hover = motion.squareAt(change.position + offset).let { if (it in targetsNow) it else -1 }
                                motion.drag = Drag(boardNow[from], from, motion.squareTopLeft(from) + (change.position - down.position), hover)
                                // Uma casa nova onde a peça pode ficar: um toque, como arrastar sobre o feltro.
                                if (hover >= 0 && hover != lastHover) onHoverNow(boardNow[from], visited++)
                                lastHover = hover
                            }
                        }
                    } finally {
                        // Gesto cancelado de fora (a tela saiu ou o estado mudou): a peça volta sem animar.
                        if (dragging) motion.drag = null
                    }
                }
            }) {
            Column {
                for (row in 0..7) Row {
                    for (file in 0..7) {
                        val sq = if (motion.flipped) Sq.of(7 - file, row) else Sq.of(file, 7 - row)
                        val piece = board[sq]
                        Box(Modifier.size(cellDp).semantics {
                            contentDescription = "${Sq.name(sq)}, ${pieceName(piece)}${if (sq in targets) ", destino possível" else ""}"
                            this.selected = sq == selected
                            role = Role.Button
                            onClick { onTapNow(sq); true }
                        })
                    }
                }
            }
        }
    }
}

/** Faz o filho ocupar a largura inteira da tela, passando por cima do respiro lateral de 16 dp da coluna. */
internal fun Modifier.fullBleed(extra: Dp = 16.dp): Modifier = layout { measurable, constraints ->
    val bleed = extra.roundToPx() * 2
    val placeable = measurable.measure(constraints.copy(minWidth = constraints.maxWidth + bleed, maxWidth = constraints.maxWidth + bleed))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-bleed / 2, 0) }
}
