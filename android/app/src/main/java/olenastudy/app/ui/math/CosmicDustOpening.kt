package olenastudy.app.ui.math

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import olenastudy.app.R
import olenastudy.app.data.arcana.ArcanaCard
import olenastudy.app.sound.Cue
import olenastudy.app.sound.StreakSounds
import olenastudy.app.sound.rememberCuePlayer
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.components.GlyphColors
import olenastudy.app.ui.components.PaperButton
import olenastudy.app.ui.components.PaperButtonStyle
import olenastudy.app.ui.screens.ArcanaCardView
import olenastudy.app.ui.screens.PaperCoin
import olenastudy.app.ui.screens.loadArcanaArt
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.max
import kotlin.math.min

/** Raridade da Poeira cósmica (COSMIC_RARITIES do site): nome, cor, sombra do cenário e luz dos raios. */
internal data class CosmicTone(val name: String, val color: Color, val shade: Color, val light: Color)

/** Regras puras da abertura (oliver-card-booster.tsx), separadas para teste. */
internal object CosmicOpening {
    const val TAPS = 4

    val tones = listOf(
        CosmicTone("Comum", Color(0xFF57A87C), Color(0xFF174B3B), Color(0xFFC2EAD2)),
        CosmicTone("Rara", Color(0xFF6E9FE8), Color(0xFF213F74), Color(0xFFC9DDFF)),
        CosmicTone("Épica", Color(0xFF8B5CF6), Color(0xFF51259B), Color(0xFFDCC6FF)),
        CosmicTone("Lendária", Color(0xFFFACC15), Color(0xFF59420A), Color(0xFFFFF1B7)),
    )

    /** oliverRarity: a Estrela é Lendária, os outros arcanos maiores Épicos, os naipes Comuns. */
    fun rarityOf(cardId: String): Int = when {
        cardId == "major-17" -> 3
        cardId.startsWith("major-") -> 2
        else -> 0
    }

    /** A maior raridade das cartas da Poeira. */
    fun rank(cardIds: List<String>): Int = cardIds.maxOfOrNull(::rarityOf) ?: 0

    /**
     * Raridade mostrada no cenário: a da carta virada depois da poeira; a da Poeira inteira ao terminar os toques;
     * antes disso sobe um degrau por toque, sem passar da verdadeira.
     */
    fun shown(rank: Int, taps: Int, dustDone: Boolean, flippedRarity: Int?): Int = when {
        dustDone && flippedRarity != null -> flippedRarity
        dustDone || taps >= TAPS -> rank
        else -> min(rank, max(0, taps - 1))
    }
}

/**
 * Abertura da Poeira cósmica (OliverCardBooster do site): quatro toques na poeira revelam a raridade, depois cada
 * carta é virada com toque ou arraste e vai para a coleção de Arcano por [onReveal]. [startIndex] é quantas já foram
 * reveladas (Poeira aberta antes): nesse caso a poeira já começa revelada.
 */
@Composable
internal fun CosmicDustOpening(
    cards: List<ArcanaCard>,
    startIndex: Int,
    arcane: Boolean,
    stardust: Int?,
    onReveal: () -> Boolean,
    onClose: () -> Unit,
) {
    val reduce = LocalReduceMotion.current
    val cue = rememberCuePlayer()
    val scope = rememberCoroutineScope()
    val rank = remember(cards) { CosmicOpening.rank(cards.map { it.id }) }
    val first = remember { startIndex.coerceIn(0, max(0, cards.size - 1)) }
    var taps by remember { mutableIntStateOf(if (startIndex > 0) CosmicOpening.TAPS else 0) }
    var dustDone by remember { mutableStateOf(startIndex > 0) }
    var index by remember { mutableIntStateOf(first) }
    var flipped by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var closing by remember { mutableStateOf(false) }
    val impact = remember { Animatable(1f) }
    val unfold = remember { Animatable(1f) }
    val fold = remember { Animatable(0f) }
    val card = cards.getOrNull(index)
    val onlyDust = cards.isEmpty()
    val tone = if (onlyDust && (dustDone || taps >= CosmicOpening.TAPS)) CosmicTone("Poeira estelar", Color(0xFFE879F9), Color(0xFF3B0764), Color(0xFFF5D0FE))
    else CosmicOpening.tones[CosmicOpening.shown(rank, taps, dustDone, if (flipped && card != null) CosmicOpening.rarityOf(card.id) else null)]
    val revealSound = if (arcane) Cue.TarotReveal else Cue.CardReveal

    fun close() {
        if (closing) return
        closing = true
        cue.play(revealSound)
        scope.launch {
            if (!reduce) fold.animateTo(1f, tween(850, easing = FastOutSlowInEasing))
            onClose()
        }
    }

    fun tapDust() {
        if (taps >= CosmicOpening.TAPS || dustDone) return
        taps += 1
        scope.launch {
            if (!reduce) {
                impact.snapTo(0f)
                impact.animateTo(1f, tween(600, easing = LinearEasing))
            }
        }
        if (taps < CosmicOpening.TAPS) cue.play(Cue.CosmicTap)
        else {
            cue.play(revealSound)
            scope.launch {
                delay(if (reduce) 0 else 850)
                dustDone = true
            }
        }
    }

    // Só soa na abertura de verdade, não ao voltar para uma Poeira já revelada.
    LaunchedEffect(dustDone) {
        if (dustDone && startIndex == 0 && stardust != null) cue.play("stardust-$stardust") { StreakSounds.stardust(stardust) }
    }

    fun flip() {
        if (flipped || closing || card == null) return
        if (!onReveal()) {
            error = "Não foi possível guardar a carta. Toque novamente para tentar."
            return
        }
        error = ""
        flipped = true
        cue.play(revealSound)
        scope.launch {
            if (reduce) unfold.snapTo(1f)
            else {
                unfold.snapTo(0f)
                unfold.animateTo(1f, tween(650, easing = FastOutSlowInEasing))
            }
        }
    }

    Dialog(
        onDismissRequest = ::close,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().testTag("cosmic-dust-opening")) {
            val screenWidth = maxWidth
            CosmicScene(tone, reduce, Modifier.fillMaxSize())
            Column(
                Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(64.dp))
                val label = when {
                    !dustDone && taps < CosmicOpening.TAPS -> "Toque para revelar o que veio"
                    onlyDust -> "Poeira estelar"
                    !dustDone -> tone.name
                    flipped -> "${tone.name} · Lembrança descoberta"
                    else -> "Toque ou arraste para revelar"
                }
                Text("Poeira cósmica", color = Color.White, fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 26.sp, textAlign = TextAlign.Center)
                Text(
                    label,
                    Modifier.padding(top = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    color = tone.light, fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, textAlign = TextAlign.Center,
                )
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    if (!dustDone) {
                        val side = min(330f, screenWidth.value * .7f).dp
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier
                                    .size(side)
                                    .testTag("cosmic-dust-tap")
                                    .graphicsLayer {
                                        val p = impact.value
                                        if (p < .55f) {
                                            val t = p / .55f
                                            scaleX = lerp(.75f, 1.09f, t); scaleY = scaleX; rotationZ = lerp(-10f, 4f, t)
                                        } else {
                                            val t = (p - .55f) / .45f
                                            scaleX = lerp(1.09f, 1f, t); scaleY = scaleX; rotationZ = lerp(4f, 0f, t)
                                        }
                                    }
                                    .semantics { contentDescription = "Revelar raridade, toque ${min(taps + 1, CosmicOpening.TAPS)} de ${CosmicOpening.TAPS}" }
                                    .noRippleClick(enabled = taps < CosmicOpening.TAPS) { tapDust() },
                            ) { CosmicDust(Modifier.fillMaxSize()) }
                            Row(Modifier.padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                repeat(CosmicOpening.TAPS) { i -> DustPiece(lit = i < taps, tone = tone) }
                            }
                        }
                    } else if (onlyDust && stardust != null) {
                        StardustGain(stardust, animate = startIndex == 0)
                    } else if (card != null) {
                        CardStage(card, flipped, unfold.value, fold.value, onFlip = ::flip)
                    }
                }
                if (error.isNotEmpty()) {
                    Text(error, Modifier.padding(bottom = 8.dp), color = Color(0xFFFFD7D2), fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, textAlign = TextAlign.Center)
                }
                if (dustDone && onlyDust) {
                    PaperButton("Guardar", onClick = { close() }, modifier = Modifier.fillMaxWidth().testTag("cosmic-next"), style = PaperButtonStyle.Accent)
                    Spacer(Modifier.height(16.dp))
                } else if (dustDone && flipped) {
                    val left = cards.size - index - 1
                    Row(Modifier.padding(bottom = 12.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PaperDigitRun(left.toString(), 22.dp, GlyphColors(Color(0xFFFFF5D9), tone.shade, Color.White, tone.light))
                        Text(if (left == 1) "carta restante na Poeira cósmica" else "cartas restantes na Poeira cósmica", color = Color.White, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    val last = index >= cards.size - 1
                    PaperButton(
                        if (last) "Guardar cartas" else "Próxima carta",
                        onClick = {
                            if (last) close()
                            else {
                                index += 1
                                flipped = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("cosmic-next"),
                        style = PaperButtonStyle.Accent,
                    )
                    Spacer(Modifier.height(16.dp))
                } else {
                    Spacer(Modifier.height(88.dp))
                }
            }
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(8.dp)
                    .size(48.dp)
                    .testTag("cosmic-close")
                    .semantics { contentDescription = "Fechar cartas" }
                    .noRippleClick { close() },
                contentAlignment = Alignment.Center,
            ) { Image(painterResource(R.drawable.art_close), null, Modifier.size(30.dp)) }
        }
    }
}

/** O que a Poeira rendeu: o planeta salta, o número sobe um a um e faíscas saem em volta. */
@Composable
internal fun StardustGain(amount: Int, animate: Boolean) {
    val reduce = LocalReduceMotion.current
    val moving = animate && !reduce
    var shown by remember { mutableIntStateOf(if (moving) 0 else amount) }
    val pop = remember { Animatable(if (moving) 0f else 1f) }
    val burst = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        if (!moving) return@LaunchedEffect
        launch { pop.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)) }
        launch {
            burst.snapTo(0f)
            burst.animateTo(1f, tween(900))
        }
        while (shown < amount) {
            delay(90)
            shown++
        }
    }
    Box(contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(200.dp, 64.dp)) {
            val t = burst.value
            if (t < 1f) repeat(14) { i ->
                val angle = i * 6.2832f / 14
                val at = Offset(size.width / 2 + cos(angle) * size.width * .5f * t, size.height / 2 + sin(angle) * size.height * .55f * t)
                drawCircle(if (i % 2 == 0) Color(0xFFE879F9) else Color.White, (1f - t) * 3.5.dp.toPx(), at, alpha = 1f - t)
            }
        }
        Row(
            Modifier
                .graphicsLayer { scaleX = pop.value; scaleY = pop.value }
                .clearAndSetSemantics {
                    contentDescription = "Você ganhou $amount de Poeira estelar"
                    liveRegion = LiveRegionMode.Polite
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PaperCoin(Modifier.size(44.dp))
            Text("+$shown Poeira estelar", color = Color.White, fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 18.sp)
        }
    }
}

/** A carta da vez: o verso (toque ou arraste para virar) e, virada, a frente que se desdobra com um brilho. */
@Composable
private fun CardStage(card: ArcanaCard, flipped: Boolean, unfold: Float, fold: Float, onFlip: () -> Unit) {
    val context = LocalContext.current
    val art by produceState<ImageBitmap?>(null, card.id) { value = withContext(Dispatchers.IO) { loadArcanaArt(context, card, full = true) } }
    var drag by remember(card.id) { mutableStateOf(Offset.Zero) }
    Box(
        Modifier
            .width(250.dp)
            .graphicsLayer {
                translationY = 35.dp.toPx() * fold
                rotationZ = 5f * fold
                scaleX = 1f - .2f * fold; scaleY = scaleX
                alpha = 1f - fold
            },
    ) {
        if (!flipped) {
            ArcanaCardView(
                card, null, back = true, describe = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("cosmic-card-back")
                    .graphicsLayer { translationX = drag.x * .35f; rotationZ = drag.x / 40f }
                    .pointerInput(card.id) {
                        detectDragGestures(onDragEnd = {
                            if (abs(drag.x) > 40.dp.toPx() || abs(drag.y) > 40.dp.toPx()) onFlip()
                            drag = Offset.Zero
                        }, onDragCancel = { drag = Offset.Zero }) { change, amount ->
                            change.consume()
                            drag += amount
                        }
                    }
                    .semantics { contentDescription = "Revelar carta"; role = Role.Button }
                    .noRippleClick(onClick = onFlip),
            )
        } else {
            Box(
                Modifier.graphicsLayer {
                    cameraDistance = 12 * density
                    rotationY = -70f * (1 - unfold)
                    val s = lerp(.85f, 1f, unfold)
                    scaleX = s; scaleY = s
                    alpha = min(1f, unfold * 2f)
                },
            ) {
                ArcanaCardView(card, art, Modifier.fillMaxWidth().testTag("cosmic-card-front"))
                // Brilho: uma faixa clara atravessa a carta uma vez enquanto ela se desdobra.
                if (unfold < 1f) {
                    Canvas(Modifier.matchParentSize()) {
                        val x = size.width * (unfold * 2f - .5f)
                        drawRect(
                            Brush.linearGradient(
                                listOf(Color.Transparent, Color.White.copy(alpha = .55f), Color.Transparent),
                                start = Offset(x - size.width * .3f, 0f),
                                end = Offset(x + size.width * .3f, size.height),
                            ),
                        )
                    }
                }
            }
        }
    }
}

/** Um dos quatro pedaços de poeira: acende a cada toque. */
@Composable
private fun DustPiece(lit: Boolean, tone: CosmicTone) {
    Canvas(Modifier.size(18.dp)) {
        val path = Path().apply {
            moveTo(size.width / 2, 0f)
            lineTo(size.width, size.height / 2)
            lineTo(size.width / 2, size.height)
            lineTo(0f, size.height / 2)
            close()
        }
        drawPath(path, if (lit) tone.light else Color.White.copy(alpha = .22f))
    }
}

/** Cenário da raridade: fundo na sombra, uma roda de fatias girando devagar e 14 raios de losango que pulsam. */
@Composable
private fun CosmicScene(tone: CosmicTone, reduce: Boolean, modifier: Modifier) {
    val spin: Float
    val pulse: Float
    if (reduce) {
        spin = 0f
        pulse = .5f
    } else {
        val t = rememberInfiniteTransition(label = "cosmic-scene")
        val s by t.animateFloat(0f, 360f, infiniteRepeatable(tween(55_000, easing = LinearEasing)), label = "spin")
        val p by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2_500, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "rays")
        spin = s
        pulse = p
    }
    Canvas(modifier) {
        drawRect(tone.shade)
        val c = Offset(size.width / 2, size.height / 2)
        val r = max(size.width, size.height)
        rotate(spin, c) {
            for (i in 0 until 12 step 2) {
                drawArc(tone.color.copy(alpha = .25f), i * 30f, 15f, useCenter = true, topLeft = Offset(c.x - r, c.y - r), size = Size(r * 2, r * 2))
            }
        }
        val dist = size.height * lerp(.32f, .44f, pulse)
        val w = 12.dp.toPx()
        val h = 35.dp.toPx()
        for (i in 0 until 14) {
            rotate(i * 25.714f, c) {
                val top = c.y - dist
                val path = Path().apply {
                    moveTo(c.x, top - h / 2)
                    lineTo(c.x + w / 2, top)
                    lineTo(c.x, top + h / 2)
                    lineTo(c.x - w / 2, top)
                    close()
                }
                drawPath(path, tone.light.copy(alpha = .8f))
            }
        }
    }
}
