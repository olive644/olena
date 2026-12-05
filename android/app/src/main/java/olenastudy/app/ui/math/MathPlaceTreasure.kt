package olenastudy.app.ui.math

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Offset
import androidx.compose.animation.core.LinearEasing
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.ceil
import kotlin.math.pow
import kotlin.math.roundToLong
import kotlinx.coroutines.delay
import olenastudy.app.data.math.MathChest
import olenastudy.app.data.math.MathLocalStore
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme

private val FlightEase = androidx.compose.animation.core.CubicBezierEasing(.2f, .7f, .2f, 1f)

private val SlotShape = RoundedCornerShape(topStart = 5.dp, topEnd = 13.dp, bottomEnd = 6.dp, bottomStart = 11.dp)

/**
 * MathPlaceTreasure (math-place-treasure.tsx): pontos do lugar (contagem de 900 ms) e os três espaços de
 * Poeira cósmica. Preparar e esperar os 10 s funcionam como na web; abrir e revelar as cartas entram na
 * etapa das cartas.
 */
@Composable
internal fun MathPlaceTreasure(
    store: MathLocalStore,
    course: String,
    refreshKey: Int,
    initialPoints: Long,
    onPointsChange: (Long) -> Unit,
    deliveryId: String?,
    deliveryOrigin: Offset?,
    dockTop: Dp,
    modifier: Modifier,
) {
    val reduce = LocalReduceMotion.current
    var value by remember(course, refreshKey) { mutableStateOf(store.rewards(course)) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var warning by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf(false) }
    val points = remember(course) { Animatable(initialPoints.toFloat()) }
    LaunchedEffect(value.points) {
        if (reduce) points.snapTo(value.points.toFloat())
        else points.animateTo(value.points.toFloat(), tween(900, easing = { 1 - (1 - it).pow(3) }))
    }
    val shownPoints = points.value.roundToLong()
    LaunchedEffect(shownPoints) { onPointsChange(shownPoints) }

    // prepareLegacy: Poeira sem preparo, ou com espera maior que 10 s, volta para a espera padrão.
    LaunchedEffect(course, value) {
        val time = System.currentTimeMillis()
        val stale = value.chests.filter { !it.opened && (it.unlockAt == null || it.unlockAt > time + 10_000) }
        if (stale.isNotEmpty()) runCatching { value = store.unlockChest(course, stale.map { it.id }, time) }
    }
    val waiting = value.chests.any { !it.isCollected() && it.unlockAt != null && it.unlockAt > now }
    LaunchedEffect(waiting) {
        while (waiting) {
            delay(250)
            now = System.currentTimeMillis()
        }
    }
    val chests = value.chests.filter { !it.isCollected() }.take(3)

    BoxWithConstraints(modifier) {
        val vw = maxWidth
        // Total de pontos: 62 do topo, estrela e dígitos de 24, com sombra sólida 3 abaixo.
        Row(
            Modifier
                .offset(y = 62.dp)
                .fillMaxWidth()
                .semantics { contentDescription = "${value.points} pontos neste lugar" },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                Row(Modifier.offset(y = 3.dp).graphicsLayer { alpha = 1f }, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    val shadow = IconTone(Color(0xFFB19A72), Color(0xFFB19A72), Color(0xFFB19A72))
                    PointsStar(Modifier.size(24.dp, 32.dp), shadow)
                    PaperDigitRun(shownPoints.toString(), 24.dp, olenastudy.app.ui.components.GlyphColors(Color(0xFFB19A72), Color(0xFFB19A72), Color(0xFFB19A72), Color(0xFFB19A72)))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    PointsStar(Modifier.size(24.dp, 32.dp))
                    PaperDigitRun(shownPoints.toString(), 24.dp, pageDigits())
                }
            }
        }

        Row(
            Modifier.offset(x = vw / 2 - (88.dp * 3 + 16.dp) / 2, y = dockTop).semantics { contentDescription = "Três espaços de Poeira cósmica" },
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (slot in 0 until 3) {
                val chest = chests.getOrNull(slot)
                if (chest == null) EmptySlot() else ChestSlot(chest, now, delivered = chest.id == deliveryId) {
                    val time = System.currentTimeMillis()
                    try {
                        if (chest.unlockAt == null) {
                            value = store.unlockChest(course, listOf(chest.id), time)
                            now = time
                        } else if (chest.unlockAt <= time) {
                            notice = true
                        }
                        warning = ""
                    } catch (_: Exception) {
                        warning = "Não foi possível salvar a Poeira cósmica. Tente novamente."
                    }
                }
            }
        }
        // .math-chest-flight: a Poeira do resultado voa até o espaço (950 ms, cubic-bezier(.2,.7,.2,1) na
        // animação inteira, quadros lineares) e some ao chegar.
        val slot = chests.indexOfFirst { it.id == deliveryId }
        if (deliveryOrigin != null && slot >= 0 && !reduce) {
            val flight = remember(deliveryId) { Animatable(0f) }
            LaunchedEffect(deliveryId) { flight.animateTo(1f, tween(950, easing = FlightEase)) }
            if (flight.value < 1f) {
                val left = vw / 2 - (88.dp * 3 + 16.dp) / 2 + 96.dp * slot
                Box(
                    Modifier
                        .offset(x = left, y = dockTop)
                        .size(80.dp, 73.dp)
                        .graphicsLayer {
                            val startX = deliveryOrigin.x - left.toPx() - 88.dp.toPx() / 2
                            val startY = deliveryOrigin.y - dockTop.toPx() - 100.dp.toPx() / 2
                            val frames = listOf(
                                CssFrame(0f, x = startX / density, y = startY / density, scale = 1.5f, rotate = -12f),
                                CssFrame(.75f, y = -35f, scale = 1.1f, rotate = 8f),
                                CssFrame(1f, alpha = 0f),
                            )
                            applyCssFrame(cssFrameAt(frames, flight.value, LinearEasing))
                        },
                ) { CosmicDust(Modifier.fillMaxSize()) }
            }
        }
        if (warning.isNotEmpty()) {
            Text(
                warning,
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color(0xFFFFF9EF)).padding(8.dp),
                color = Color(0xFFA42C29), fontSize = 12.sp, fontFamily = ManropeFamily,
            )
        }
        if (notice) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { notice = false },
                confirmButton = { olenastudy.app.ui.components.PaperButton("Entendi", onClick = { notice = false }) },
                text = { Text("A abertura da Poeira cósmica e as cartas do Oliver chegam na próxima etapa do app. Sua Poeira continua guardada.", fontFamily = ManropeFamily) },
            )
        }
    }
}

@Composable
private fun slotBackground(): Modifier = Modifier
    .drawBehind {
        val outline = SlotShape.createOutline(size, layoutDirection, this)
        translate(0f, 4.dp.toPx()) { drawOutline(outline, Color(0xFFD5C8B0)) }
    }
    .clip(SlotShape)
    .background(Color(0xFFFFF9EF))
    .drawBehind {
        // linear-gradient(135deg, #ede4d2 0 12px) e (315deg, 0 10px): cantos dobrados.
        val a = 12.dp.toPx() * 1.4142f
        val b = 10.dp.toPx() * 1.4142f
        drawPath(Path().apply { moveTo(0f, 0f); lineTo(a, 0f); lineTo(0f, a); close() }, Color(0xFFEDE4D2))
        drawPath(Path().apply { moveTo(size.width, size.height); lineTo(size.width - b, size.height); lineTo(size.width, size.height - b); close() }, Color(0xFFEDE4D2))
    }
    .border(1.dp, Color(0xFFD5C8B0), SlotShape)

@Composable
private fun EmptySlot() {
    Box(Modifier.size(88.dp, 100.dp).then(slotBackground()).semantics { contentDescription = "Espaço de Poeira cósmica vazio" }, contentAlignment = Alignment.Center) {
        EmptySlotPlus(Modifier.size(28.dp))
    }
}

@Composable
private fun ChestSlot(chest: MathChest, now: Long, delivered: Boolean, onClick: () -> Unit) {
    val reduce = LocalReduceMotion.current
    val remaining = if (chest.unlockAt == null) 0 else maxOf(0, ceil((chest.unlockAt - now) / 1000.0).toInt())
    val label = when {
        chest.opened -> "Continuar Poeira cósmica"
        chest.unlockAt == null -> "Preparar Poeira cósmica"
        remaining > 0 -> "Poeira cósmica, $remaining segundos restantes"
        else -> "Abrir Poeira cósmica"
    }
    // math-chest-delivery: cai de 65 px, girando, em 850 ms.
    Column(
        Modifier
            .size(88.dp, 100.dp)
            .cssAnimation(chest.id, MathKeyframes.chestDelivery, 850)
            .then(slotBackground())
            .semantics { contentDescription = label }
            .noRippleClick(enabled = remaining == 0, onClick = onClick)
            .padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        // .is-unlocking: math-chest-wait 1,8 s; .is-ready: math-chest-ready 1,2 s (ease-in-out, infinitas).
        val unlocking = remaining > 0
        val ready = !unlocking && chest.unlockAt != null && !chest.opened
        CosmicDust(
            Modifier
                .size(66.dp, 60.dp)
                .cssLoop(if (unlocking) MathKeyframes.chestWait else MathKeyframes.chestReady, if (unlocking) 1800 else 1200, CssEaseInOut, enabled = unlocking || ready),
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (remaining > 0 && !chest.opened) {
                ClockIcon(Modifier.size(16.dp).cssLoop(MathKeyframes.clockTick, 1000, cssSteps(2)), page = Color(0xFFFFF9EF))
                Text("${remaining}s", fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, color = Color(0xFF292432))
            } else {
                Text(
                    when {
                        chest.opened -> "Cartas"
                        chest.unlockAt == null -> "Preparar"
                        else -> "Abrir"
                    },
                    fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, color = Color(0xFF292432),
                )
            }
        }
        if (remaining > 0 && !chest.opened) {
            val ratio = ((10 - (chest.unlockAt!! - now) / 1000.0) / 10.0).coerceIn(0.0, 1.0).toFloat()
            Box(
                Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color(0xFFEDE4D2))
                    .border(1.dp, Color(0xFFD5C8B0), RoundedCornerShape(3.dp)),
            ) {
                Box(Modifier.fillMaxWidth(ratio).height(6.dp).background(Color(0xFF7433E0)))
            }
        }
    }
}
