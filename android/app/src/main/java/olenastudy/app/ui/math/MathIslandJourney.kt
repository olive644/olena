package olenastudy.app.ui.math

import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.runtime.key
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import olenastudy.app.R
import olenastudy.app.data.math.MathLocalStore
import olenastudy.app.domain.math.MATH_COURSE_IDS
import olenastudy.app.domain.math.MathBank
import olenastudy.app.domain.math.masteryCompletion
import olenastudy.app.domain.math.unlockedMasteryCourse
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.PaperButton
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt

private enum class JourneyPhase { Arrive, Map, Enter, Game, Return, Exit }

/** entryOrigin da web: centro (px na tela) e lado do retrato da tela Praticar, de onde o avatar sai voando. */
data class MathEntryOrigin(val x: Float, val y: Float, val size: Float)

private val Travel = CubicBezierEasing(0.22f, 0.7f, 0.2f, 1f)
private val ArriveEase = CubicBezierEasing(0.22f, 0.75f, 0.25f, 1f)

/** math-avatar-arrive: aos 45% translate(-50%, -90%) scale(1,18); y em fração da largura. */
private val AvatarHop = listOf(CssFrame(0f), CssFrame(.45f, y = -.4f, scale = 1.18f), CssFrame(1f))

/**
 * MathIslandJourney (src/components/math-island-journey.tsx): o mapa dos seis lugares da Ilha de
 * Matemática, a entrada no jogo e a volta. As fases e tempos são os da web: 850 ms entre elas, zero com
 * "Reduzir movimento".
 */
@Composable
fun MathIslandJourney(bank: MathBank, store: MathLocalStore, avatarId: String, entryOrigin: MathEntryOrigin? = null, startCourse: String? = null, onBack: () -> Unit) {
    val reduce = LocalReduceMotion.current
    var progress by remember { mutableStateOf(store.readMathGame()) }
    var index by remember { mutableIntStateOf(MATH_COURSE_IDS.indexOf(startCourse).coerceAtLeast(0)) }
    var phase by remember { mutableStateOf(if (entryOrigin != null) JourneyPhase.Arrive else JourneyPhase.Map) }
    var travelKey by remember { mutableIntStateOf(0) }
    var travelRight by remember { mutableStateOf(true) }
    var pointsOrigin by remember { mutableLongStateOf(0L) }
    var displayedPoints by remember { mutableLongStateOf(0L) }
    var chestDelivery by remember { mutableStateOf<String?>(null) }
    var deliveryOrigin by remember { mutableStateOf<Offset?>(null) }
    var refresh by remember { mutableIntStateOf(0) }

    LaunchedEffect(phase) {
        if (phase == JourneyPhase.Arrive || phase == JourneyPhase.Enter || phase == JourneyPhase.Return || phase == JourneyPhase.Exit) {
            delay(if (reduce) 0 else 850)
            pointsOrigin = displayedPoints
            if (phase == JourneyPhase.Exit) onBack()
            else phase = if (phase == JourneyPhase.Enter) JourneyPhase.Game else JourneyPhase.Map
        }
    }

    val courseId = MATH_COURSE_IDS[index]
    val course = bank.course(courseId)
    if (phase == JourneyPhase.Game) {
        MathArcade(
            bank = bank,
            store = store,
            courseId = courseId,
            avatarId = avatarId,
            onBack = {
                pointsOrigin = displayedPoints
                chestDelivery = null
                deliveryOrigin = null
                progress = store.readMathGame()
                refresh++
                phase = JourneyPhase.Return
            },
            onNextCourse = { next ->
                progress = store.readMathGame()
                if (unlockedMasteryCourse(next, progress)) {
                    index = MATH_COURSE_IDS.indexOf(next)
                    chestDelivery = null
                    deliveryOrigin = null
                    phase = JourneyPhase.Return
                }
            },
            onChestReturn = { id, origin ->
                pointsOrigin = displayedPoints
                chestDelivery = id
                deliveryOrigin = origin
                progress = store.readMathGame()
                refresh++
                phase = JourneyPhase.Return
            },
        )
        return
    }

    val tone = CourseTone(hexColor(course.color), hexColor(course.shade), hexColor(course.light))
    val colors = OlenaTheme.colors
    val unlocked = unlockedMasteryCourse(courseId, progress)
    val learning = progress[courseId] ?: olenastudy.app.domain.math.emptyMasteryProgress()
    val completion = masteryCompletion(learning)

    // Porcentagem animada em 750 ms (cúbica), a partir do valor mostrado.
    val shown = remember { Animatable(completion.percent.toFloat()) }
    LaunchedEffect(completion.percent) {
        if (reduce) shown.snapTo(completion.percent.toFloat())
        else shown.animateTo(completion.percent.toFloat(), tween(750, easing = { 1 - (1 - it).pow(3) }))
    }

    // .is-return: math-map-return 0,85 s na tela inteira; .is-exit: math-map-exit 0,85 s.
    val rootFrames = when (phase) {
        JourneyPhase.Return -> MathKeyframes.mapReturn
        JourneyPhase.Exit -> MathKeyframes.mapExit
        else -> null
    }
    // .is-arrive: só a arte dos lugares faz math-map-return, enquanto o avatar chega voando.
    val arriving = phase == JourneyPhase.Arrive
    val arrive = remember { Animatable(if (entryOrigin != null && !reduce) 0f else 1f) }
    LaunchedEffect(Unit) { if (arrive.value < 1f) arrive.animateTo(1f, tween(850, easing = LinearEasing)) }

    // .is-enter: a ilha cresce 3x (transform 0,7 s da viagem, opacity 0,55 s), o avatar desce e some
    // (0,85 s) e o rótulo e as vizinhas apagam em 0,35 s. Ao sair do jogo tudo volta sem transição.
    val entering = phase == JourneyPhase.Enter
    fun enterSpec(ms: Int, easing: androidx.compose.animation.core.Easing) = if (reduce || !entering) tween<Float>(0) else tween(ms, easing = easing)
    val islandGrow by animateFloatAsState(if (entering) 1f else 0f, enterSpec(700, Travel), label = "enter-island")
    val islandFade by animateFloatAsState(if (entering) 1f else 0f, enterSpec(550, CssEase), label = "enter-fade")
    val enterProgress by animateFloatAsState(if (entering) 1f else 0f, enterSpec(850, CssEase), label = "enter")
    val labelAlpha by animateFloatAsState(if (entering) 0f else 1f, enterSpec(350, CssEase), label = "label")
    val mapControls = if (phase == JourneyPhase.Map) 1f else 0f

    fun visit(next: Int) {
        val destination = next.coerceIn(0, MATH_COURSE_IDS.lastIndex)
        if (phase == JourneyPhase.Map && destination != index) {
            pointsOrigin = displayedPoints
            travelRight = destination > index
            travelKey++
            index = destination
            chestDelivery = null
            deliveryOrigin = null
        }
    }

    var drag by remember { mutableFloatStateOf(0f) }
    val statusIcons = LocalMathStatusIcons.current
    val lightPage = !colors.isDark
    androidx.compose.runtime.SideEffect { if (phase != JourneyPhase.Game) statusIcons(lightPage) }
    var rootOnScreen by remember { mutableStateOf(Offset.Zero) }
    var rootInWindow by remember { mutableStateOf(Offset.Zero) }
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .cssAnimation(phase, rootFrames, 850)
            .background(colors.page)
            .statusBarsPadding()
            .navigationBarsPadding()
            .onGloballyPositioned { rootOnScreen = it.positionOnScreen(); rootInWindow = it.positionInWindow() },
    ) {
        val density = LocalDensity.current
        val vw = maxWidth
        val vh = maxHeight
        // --math-scene-size no celular: min(75vw, 48dvh, 100dvh - 324px).
        val sceneSize = minOf(vw * 0.75f, vh * 0.48f, vh - 324.dp)
        val sceneY = 86.dp + sceneSize / 2

        // ::before: faixa clara do lugar a 12%.
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val path = Path().apply {
                moveTo(0f, 0f); lineTo(w * 0.3f, 0f); lineTo(0f, h * 0.4f); lineTo(0f, h); lineTo(w, h)
                lineTo(w, h * 0.65f); lineTo(w * 0.65f, h); lineTo(w, 0f); close()
            }
            drawPath(path, tone.light.copy(alpha = 0.12f))
        }

        // Palco: ilhas do carrossel, com arrastar para trocar (mais de 55 px).
        Box(
            Modifier.fillMaxSize().pointerInput(phase, index) {
                var total = 0f
                detectHorizontalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = {
                        drag = 0f
                        if (abs(total) > 48.dp.toPx()) visit(index + if (total < 0) 1 else -1)
                    },
                    onDragCancel = { drag = 0f },
                    onHorizontalDrag = { _, amount ->
                        total += amount
                        if (phase == JourneyPhase.Map) drag = total.coerceIn(-140.dp.toPx(), 140.dp.toPx())
                    },
                )
            },
        ) {
            // Uma posição só para o carrossel inteiro: toda ilha desliza junto, inclusive a que entra e a que sai.
            val (scroll, shift) = rememberCarouselMotion(index, drag, reduce)
            MATH_COURSE_IDS.forEachIndexed { position, id ->
                if (abs(position - index) > 2) return@forEachIndexed
                key(id) {
                val current = position == index
                val locked = !unlockedMasteryCourse(id, progress)
                val enterScale = if (current) 1f + 2f * islandGrow else 1f
                val enterY = if (current) 0.15f * islandGrow else 0f
                val outside = if (current) 1f - islandFade else labelAlpha
                // .is-arrive .math-place-scene: math-map-return 0,85 s.
                val back = cssFrameAt(MathKeyframes.mapReturn, arrive.value)
                // <MathPlaceScene course active={position === index} animate />
                MathPlaceScene(
                    course = id,
                    active = current,
                    animate = true,
                    modifier = Modifier
                        .size(sceneSize)
                        .offset {
                            val x = position - scroll.value
                            val d = minOf(1f, abs(x))
                            IntOffset(
                                (vw / 2 - sceneSize / 2 + sceneSize * 0.85f * x).roundToPx() + shift.value.roundToInt(),
                                (sceneY - sceneSize / 2 + sceneSize * (enterY - 0.12f * d)).roundToPx(),
                            )
                        }
                        .graphicsLayer {
                            val d = abs(position - scroll.value)
                            val k = (1f - 0.35f * minOf(1f, d)) * enterScale * back.scale
                            scaleX = k; scaleY = k
                            this.alpha = carouselAlpha(d, locked) * outside * back.alpha
                        }
                        .then(if (current) Modifier.semantics { contentDescription = "Entrar em " + bank.course(id).title } else Modifier)
                        .then(if (current && !locked && phase == JourneyPhase.Map) Modifier.noRippleClick { phase = JourneyPhase.Enter } else Modifier),
                )
                }
            }

            // Retrato com o selo de conclusão; ao trocar de lugar ele viaja 100 px.
            val float = rememberInfiniteTransition(label = "portrait-float")
            val lift by float.animateFloat(0f, -6f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "portrait-lift")
            val avatarSize = 56.dp
            val avatarTop = maxOf(204.dp, sceneY - sceneSize * 0.25f)
            // A animação do avatar segue o CSS: math-avatar-arrive em .is-arrive, nenhuma em .is-enter e
            // math-avatar-travel nas outras fases. Trocar o nome (ou a key da viagem) recomeça a animação.
            val avatarAnimation = when (phase) {
                JourneyPhase.Arrive -> "arrive"
                JourneyPhase.Enter -> "none"
                else -> "travel"
            }
            val motion = remember(avatarAnimation, travelKey) { Animatable(if (reduce || avatarAnimation == "none") 1f else 0f) }
            LaunchedEffect(avatarAnimation, travelKey) {
                if (motion.value < 1f) motion.animateTo(1f, tween(if (avatarAnimation == "arrive") 850 else 700, easing = LinearEasing))
            }
            val from = if (travelRight) 100f else -100f
            Box(
                Modifier
                    .offset(x = vw / 2 - avatarSize / 2, y = avatarTop - avatarSize / 2)
                    .graphicsLayer {
                        // Sem camada própria para a opacidade: ela recortava o anel e o selo, que passam do quadrado.
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                        val p = motion.value
                        val base = avatarSize.toPx()
                        if (avatarAnimation == "arrive" && entryOrigin != null) {
                            // left, top e width vão do retrato da tela Praticar ao lugar; aos 45% ele sobe
                            // 40% da própria altura e cresce 1,18.
                            val e = ArriveEase.transform(p)
                            val width = entryOrigin.size + (base - entryOrigin.size) * e
                            val hop = cssFrameAt(AvatarHop, p, ArriveEase)
                            translationX = (entryOrigin.x - rootOnScreen.x - (vw / 2).toPx()) * (1 - e)
                            translationY = (entryOrigin.y - rootOnScreen.y - avatarTop.toPx()) * (1 - e) + hop.y * width
                            val k = width / base * hop.scale
                            scaleX = k; scaleY = k
                        } else {
                            translationX = shift.value
                            translationY = (if (reduce) 0f else lift.dp.toPx()) + (vh * 0.55f - avatarTop).toPx() * enterProgress
                            val k = 1f + 2f * enterProgress
                            scaleX = k; scaleY = k
                            alpha = 1f - enterProgress
                        }
                    },
            ) {
                CompletionBadge(
                    percent = shown.value,
                    counts = completion.counts,
                    title = course.title,
                    target = completion.percent,
                    modifier = Modifier.offset(x = avatarSize / 2 - 45.dp, y = -(14.dp + 48.8.dp)),
                )
                MathPortrait(avatarId, avatarSize, border = Color(0xFFFFF3BC), shadow = Color(0xFFB69347))
            }
        }

        // Rótulo do lugar e o botão de explorar.
        Column(
            Modifier
                .offset(y = 86.dp + sceneSize + 116.dp)
                .fillMaxWidth()
                .alpha(labelAlpha),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.width(vw * 0.84f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(course.subject, fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 1.08.sp, color = lerp(tone.color, colors.text, 0.25f), textAlign = TextAlign.Center)
                Spacer(Modifier.height(4.dp))
                Text(course.title, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 24.sp, color = colors.text, textAlign = TextAlign.Center)
                Spacer(Modifier.height(4.dp))
                Text(
                    if (unlocked) course.topics[learning.level] else "Complete ${bank.course(MATH_COURSE_IDS[index - 1]).title} para liberar.",
                    fontFamily = ManropeFamily, fontSize = 13.sp, lineHeight = 18.sp, color = colors.muted, textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                PaperButton(
                    text = if (unlocked) "Explorar lugar" else "Lugar bloqueado",
                    onClick = { if (unlockedMasteryCourse(courseId, store.readMathGame())) phase = JourneyPhase.Enter },
                    enabled = phase == JourneyPhase.Map && unlocked,
                    leading = {
                        if (unlocked) Image(painterResource(R.drawable.ic_room_play), null, Modifier.size(24.dp))
                        else IslandLock(Modifier.size(22.dp))
                    },
                    horizontalPadding = 16.dp,
                    modifier = Modifier.height(48.4.dp),
                )
            }
        }

        // Setas de trocar de lugar: top 48%, a min(330, 43vw) do centro.
        val arrowInset = vw / 2 - minOf(330.dp, vw * 0.43f)

        // Tesouro: pontos do lugar e três espaços de Poeira cósmica.
        MathPlaceTreasure(
            store = store,
            course = courseId,
            refreshKey = refresh,
            initialPoints = pointsOrigin,
            onPointsChange = { displayedPoints = it },
            deliveryId = chestDelivery,
            deliveryOrigin = deliveryOrigin?.let { it - rootInWindow },
            dockTop = sceneY + sceneSize / 2 + 8.dp,
            modifier = Modifier.fillMaxSize().alpha(if (phase == JourneyPhase.Enter || phase == JourneyPhase.Exit) 0f else 1f),
        )

        JourneyArrow(R.drawable.art_arrow_prev, index > 0 && phase == JourneyPhase.Map, "Lugar anterior", Modifier.offset(arrowInset, vh * 0.48f).alpha(mapControls)) { visit(index - 1) }
        JourneyArrow(R.drawable.art_arrow_next, index < MATH_COURSE_IDS.lastIndex && phase == JourneyPhase.Map, "Próximo lugar", Modifier.offset(vw - arrowInset - 44.dp, vh * 0.48f).alpha(mapControls)) { visit(index + 1) }
        WorldBackButton("Voltar às ilhas", enabled = true, modifier = Modifier.padding(start = 18.dp, top = 18.dp)) {
            phase = JourneyPhase.Exit
        }
    }
}

@Composable
internal fun JourneyArrow(art: Int, enabled: Boolean, description: String, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.size(44.dp, 52.dp).semantics { contentDescription = description }.noRippleClick(enabled, onClick),
        contentAlignment = Alignment.Center,
    ) {
        Image(painterResource(art), null, Modifier.size(44.dp, 52.dp).alpha(if (enabled) 1f else 0.3f), contentScale = androidx.compose.ui.layout.ContentScale.Fit)
    }
}

private val BadgeShape = RoundedCornerShape(topStart = 3.dp, topEnd = 12.dp, bottomEnd = 3.dp, bottomStart = 9.dp)

/** `.math-journey-completion`: "N%" e as seis peças de etapa. */
@Composable
internal fun CompletionBadge(percent: Float, counts: List<Int>, title: String, target: Int, modifier: Modifier) {
    Box(
        modifier
            .width(90.dp)
            .semantics {
                contentDescription = "Conclusão de $title"
                progressBarRangeInfo = ProgressBarRangeInfo(target.toFloat(), 0f..100f)
            }
            .drawBehind {
                val outline = BadgeShape.createOutline(size, layoutDirection, this)
                translate(0f, 3.dp.toPx()) { drawOutline(outline, Color(0xFFD5C8B0)) }
            }
            .clip(BadgeShape)
            .background(Color(0xFFFFF9EF))
            .border(1.dp, Color(0xFFD5C8B0), BadgeShape)
            .drawBehind {
                val tri = Path().apply { moveTo(0f, 0f); lineTo(12.dp.toPx(), 0f); lineTo(0f, 12.dp.toPx()); close() }
                drawPath(tri, Color(0xFFECE3CF))
            }
            .padding(start = 8.dp, end = 8.dp, top = 5.dp, bottom = 7.dp),
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PaperDigitRun(percent.roundToInt().toString(), 16.dp, LightPageDigits)
                Text("%", fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, lineHeight = 22.sp, color = Color(0xFF292432))
            }
            Row(Modifier.fillMaxWidth().padding(top = 5.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                counts.forEachIndexed { level, count ->
                    val fill = (percent * 6 / 100f - level).coerceIn(0f, 1f)
                    Canvas(Modifier.weight(1f).height(7.dp)) {
                        val w = size.width
                        val h = size.height
                        val piece = Path().apply { moveTo(w * 0.15f, 0f); lineTo(w, 0f); lineTo(w * 0.85f, h); lineTo(0f, h); close() }
                        clipPath(piece) {
                            drawRect(Color(0xFFD5C8B0))
                            if (fill > 0f) {
                                drawRect(if (count == 20) Color(0xFF51259B) else Color(0xFF7C3AED), size = androidx.compose.ui.geometry.Size(w * fill, h))
                                val light = Path().apply { moveTo(0f, 0f); lineTo(w * fill * 0.7f, 0f); lineTo(0f, h); close() }
                                drawPath(light, Color(0xFFA779EF))
                            }
                        }
                    }
                }
            }
        }
    }
}
