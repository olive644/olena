package olenastudy.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import olenastudy.app.R
import olenastudy.app.data.focus.FocusMode
import olenastudy.app.data.focus.FocusSnapshot
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.ManropeFamily

/** Passo do deslocamento por ação de acessibilidade, como fração do espaço livre da janela. */
internal const val FLOATING_NUDGE = .1f

/** Deslocamento em pixels dentro de [bounds]. Nunca deixa a janela passar da área, mesmo sem espaço livre. */
internal fun floatingOffset(x: Float, y: Float, bounds: IntSize, window: IntSize): IntOffset = IntOffset(
    ((bounds.width - window.width).coerceAtLeast(0) * x.coerceIn(0f, 1f)).roundToInt(),
    ((bounds.height - window.height).coerceAtLeast(0) * y.coerceIn(0f, 1f)).roundToInt(),
)

/** Aplica um arrasto em pixels a uma fração; sem espaço livre no eixo, a posição não muda. */
internal fun dragFraction(current: Float, deltaPx: Float, freePx: Int): Float =
    if (freePx > 0) (current + deltaPx / freePx).coerceIn(0f, 1f) else current.coerceIn(0f, 1f)

/** Botão que abre e recolhe a janela, como o PomodoroFloating do site. */
@Composable
internal fun FloatingToggle(open: Boolean, onToggle: () -> Unit) {
    val label = stringResource(if (open) R.string.focus_floating_collapse else R.string.focus_floating_open)
    Box(
        Modifier.size(48.dp).semantics { contentDescription = label; selected = open }
            .clickable(role = Role.Button, onClick = onToggle),
        contentAlignment = Alignment.Center,
    ) {
        Image(painterResource(if (open) R.drawable.art_icon_collapse else R.drawable.art_icon_expand), null, Modifier.size(24.dp))
    }
}

/**
 * Foco com a janela flutuante interna. Substitui a chamada de FocusContent: o retrato, o relógio e as
 * ações são os mesmos para a tela e para a janela, então há uma só sessão e um só conjunto de sons.
 *
 * A janela só existe no Pomodoro e fecha ao trocar de modo. O estado aberto/fechado e a posição são
 * salvos (rememberSaveable): em rotação ou recriação da atividade a janela continua aberta no mesmo
 * lugar relativo. Se a navegação descartar o estado salvo ao sair do Foco, ela volta fechada.
 */
@Composable
fun FocusWithFloatingWindow(
    snapshot: FocusSnapshot,
    nowMs: Long,
    actions: FocusActions,
    animateEntrance: Boolean = true,
    initiallyOpen: Boolean = false,
) {
    val available = snapshot.mode == FocusMode.Pomodoro
    var open by rememberSaveable { mutableStateOf(initiallyOpen) }
    var x by rememberSaveable { mutableFloatStateOf(1f) }
    var y by rememberSaveable { mutableFloatStateOf(0f) }
    LaunchedEffect(available) { if (!available) open = false }
    Box(Modifier.fillMaxSize()) {
        FocusContent(
            snapshot, nowMs, actions, animateEntrance,
            onToggleFloating = { open = !open },
            floatingOpen = open && available,
        )
        if (open && available) {
            FocusFloatingWindow(snapshot, nowMs, actions, x, y, onMove = { nx, ny -> x = nx; y = ny }, onClose = { open = false })
        }
    }
}

/** Janela da própria tela do Foco. Só projeta o retrato e as ações do controlador existente. */
@Composable
internal fun FocusFloatingWindow(
    snapshot: FocusSnapshot,
    nowMs: Long,
    actions: FocusActions,
    x: Float,
    y: Float,
    onMove: (Float, Float) -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    var window by remember { mutableStateOf(IntSize.Zero) }
    val density = LocalDensity.current
    val title = stringResource(R.string.focus_floating_title)
    val drag = stringResource(R.string.focus_floating_drag)
    val moveLabels = listOf(R.string.focus_move_left, R.string.focus_move_right, R.string.focus_move_up, R.string.focus_move_down).map { stringResource(it) }
    val pattern = painterResource(R.drawable.art_pomodoro_pattern)
    val currentX by rememberUpdatedState(x)
    val currentY by rememberUpdatedState(y)
    val move by rememberUpdatedState(onMove)
    BoxWithConstraints(Modifier.fillMaxSize().padding(8.dp)) {
        val bounds = with(density) { IntSize(maxWidth.roundToPx(), maxHeight.roundToPx()) }
        val dialWidth = minOf(190.dp, (maxHeight - 160.dp).coerceAtLeast(60.dp))
        val position = floatingOffset(x, y, bounds, window)
        Box(
            Modifier.offset { position }.width(minOf(320.dp, maxWidth)).heightIn(max = maxHeight)
                .onSizeChanged { window = it }.clip(RoundedCornerShape(12.dp))
                .background(Color(0xFFF9B4A7))
                .semantics { paneTitle = title },
        ) {
            // A opacidade .12 do SVG vale para o grupo inteiro: camada própria, como no padrão do site.
            Box(
                Modifier.matchParentSize()
                    .graphicsLayer { alpha = .12f; compositingStrategy = CompositingStrategy.Offscreen }
                    .drawBehind {
                        val tile = Size(180.dp.toPx(), 160.dp.toPx())
                        for (row in 0..(size.height / tile.height).toInt()) {
                            for (col in 0..(size.width / tile.width).toInt()) {
                                translate(col * tile.width, row * tile.height) { with(pattern) { draw(tile) } }
                            }
                        }
                    },
            )
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        title, fontFamily = ManropeFamily, fontSize = 13.sp, color = Color(0xFF292432),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            .semantics {
                                contentDescription = drag
                                customActions = listOf(
                                    CustomAccessibilityAction(moveLabels[0]) { move((currentX - FLOATING_NUDGE).coerceAtLeast(0f), currentY); true },
                                    CustomAccessibilityAction(moveLabels[1]) { move((currentX + FLOATING_NUDGE).coerceAtMost(1f), currentY); true },
                                    CustomAccessibilityAction(moveLabels[2]) { move(currentX, (currentY - FLOATING_NUDGE).coerceAtLeast(0f)); true },
                                    CustomAccessibilityAction(moveLabels[3]) { move(currentX, (currentY + FLOATING_NUDGE).coerceAtMost(1f)); true },
                                )
                            }
                            .pointerInput(bounds, window) {
                                detectDragGestures { change, delta ->
                                    change.consume()
                                    move(
                                        dragFraction(currentX, delta.x, bounds.width - window.width),
                                        dragFraction(currentY, delta.y, bounds.height - window.height),
                                    )
                                }
                            }.padding(top = 12.dp),
                    )
                    FloatingToggle(true, onClose)
                }
                // O .pomodoro-mini da web força dígitos escuros (#292432) nos dois temas sobre o fundo coral.
                PomodoroDial(snapshot, nowMs, maxDialWidth = dialWidth, animated = !LocalReduceMotion.current, darkDigits = false)
                Spacer(Modifier.height(4.dp))
                FocusControls(snapshot, nowMs, actions)
            }
        }
    }
}
