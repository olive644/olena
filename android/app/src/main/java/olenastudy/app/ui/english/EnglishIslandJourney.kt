package olenastudy.app.ui.english

import olenastudy.app.ui.math.rememberCarouselMotion
import kotlin.math.roundToInt
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.runtime.mutableFloatStateOf
import olenastudy.app.ui.math.carouselAlpha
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
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import olenastudy.app.R
import olenastudy.app.data.math.MathLocalStore
import olenastudy.app.domain.english.EnglishLedger
import olenastudy.app.domain.english.EnglishPartCatalog
import olenastudy.app.domain.english.EnglishProgress
import olenastudy.app.domain.english.EnglishRules
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.PaperButton
import olenastudy.app.ui.math.CompletionBadge
import olenastudy.app.ui.math.CssEase
import olenastudy.app.ui.math.IslandLock
import olenastudy.app.ui.math.JourneyArrow
import olenastudy.app.ui.math.LocalMathStatusIcons
import olenastudy.app.ui.math.MathKeyframes
import olenastudy.app.ui.math.MathPortrait
import olenastudy.app.ui.math.WorldBackButton
import olenastudy.app.ui.math.cssAnimation
import olenastudy.app.ui.math.noRippleClick
import kotlin.math.abs

private enum class EnglishPhase { Map, Enter, Exit }

private val Travel = CubicBezierEasing(0.22f, 0.7f, 0.2f, 1f)

internal val EnglishPartArt = mapOf(
    "welcome" to R.drawable.art_english_part_welcome,
    "habits" to R.drawable.art_english_part_habits,
    "memories" to R.drawable.art_english_part_memories,
    "plans" to R.drawable.art_english_part_plans,
    "ideas" to R.drawable.art_english_part_ideas,
    "meaning" to R.drawable.art_english_part_meaning,
    "market" to R.drawable.art_english_part_market,
    "archive" to R.drawable.art_english_part_archive,
)

/** Lê o livro de progresso de Inglês guardado no aparelho (cache da conta). */
internal fun readEnglishProgress(store: MathLocalStore, rules: EnglishRules) =
    EnglishProgress(rules, EnglishLedger.parse(store.raw(EnglishLedger.KEY), rules.partCount))

/**
 * VoicesLanguageMap (src/components/voices-language-map.tsx): o mapa das oito partes do Cais dos Encontros.
 * Mesmas fases e tempos da web: 850 ms entre mapa, entrada e saída, zero com "Reduzir movimento".
 * A ordem é a de ENGLISH_PART_ORDER; arrastar mais de 55 px troca de parte.
 */
@Composable
fun EnglishIslandJourney(rules: EnglishRules, store: MathLocalStore, avatarId: String, onSelect: (Int) -> Unit, onBack: () -> Unit, initialPart: Int = 0) {
    val reduce = LocalReduceMotion.current
    // Relê quando a conta traz progresso de outro aparelho ou da web (a sincronização muda o livro depois de o mapa abrir).
    val revision by MathLocalStore.rewardsRevision.collectAsState()
    val progress = remember(revision) { readEnglishProgress(store, rules) }
    val order = rules.partOrder
    var index by remember { mutableIntStateOf(order.indexOf(initialPart).coerceAtLeast(0)) }
    var phase by remember { mutableStateOf(EnglishPhase.Map) }
    var travelKey by remember { mutableIntStateOf(0) }
    var travelRight by remember { mutableStateOf(true) }

    LaunchedEffect(phase) {
        if (phase != EnglishPhase.Map) {
            delay(if (reduce) 0 else 850)
            if (phase == EnglishPhase.Exit) onBack()
            else {
                onSelect(order[index])
            }
        }
    }

    val info = EnglishPartCatalog.parts
    val part = order[index]
    val unlocked = progress.unlocked(part)
    val percent = progress.partPercent(part)
    val colors = OlenaTheme.colors
    val tone = Triple(Color(0xFF16869A), Color(0xFF16475E), Color(0xFF64D0D5))

    val shown = remember { Animatable(percent.toFloat()) }
    LaunchedEffect(percent, index) {
        if (reduce) shown.snapTo(percent.toFloat())
        else shown.animateTo(percent.toFloat(), tween(750, easing = { 1 - (1 - it) * (1 - it) * (1 - it) }))
    }

    val entering = phase == EnglishPhase.Enter
    fun enterSpec(ms: Int, easing: androidx.compose.animation.core.Easing) = if (reduce || !entering) tween<Float>(0) else tween(ms, easing = easing)
    val islandGrow by animateFloatAsState(if (entering) 1f else 0f, enterSpec(700, Travel), label = "enter-island")
    val islandFade by animateFloatAsState(if (entering) 1f else 0f, enterSpec(550, CssEase), label = "enter-fade")
    val enterProgress by animateFloatAsState(if (entering) 1f else 0f, enterSpec(850, CssEase), label = "enter")
    val labelAlpha by animateFloatAsState(if (entering) 0f else 1f, enterSpec(350, CssEase), label = "label")
    val mapControls = if (phase == EnglishPhase.Map) 1f else 0f

    fun visit(next: Int) {
        val destination = next.coerceIn(0, order.lastIndex)
        if (phase == EnglishPhase.Map && destination != index) {
            travelRight = destination > index
            travelKey++
            index = destination
        }
    }

    var drag by remember { mutableFloatStateOf(0f) }
    val statusIcons = LocalMathStatusIcons.current
    val lightPage = !colors.isDark
    androidx.compose.runtime.SideEffect { statusIcons(lightPage) }
    val rootFrames = if (phase == EnglishPhase.Exit) MathKeyframes.mapExit else null
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .cssAnimation(phase, rootFrames, 850)
            .background(colors.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        val density = LocalDensity.current
        val vw = maxWidth
        val vh = maxHeight
        val sceneSize = minOf(vw * 0.75f, vh * 0.48f, vh - 324.dp)
        val sceneY = 86.dp + sceneSize / 2

        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val path = Path().apply {
                moveTo(0f, 0f); lineTo(w * 0.3f, 0f); lineTo(0f, h * 0.4f); lineTo(0f, h); lineTo(w, h)
                lineTo(w, h * 0.65f); lineTo(w * 0.65f, h); lineTo(w, 0f); close()
            }
            drawPath(path, tone.third.copy(alpha = 0.12f))
        }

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
                        if (phase == EnglishPhase.Map) drag = total.coerceIn(-140.dp.toPx(), 140.dp.toPx())
                    },
                )
            },
        ) {
            // Uma posição só para o carrossel inteiro: toda ilha desliza junto, inclusive a que entra e a que sai.
            val (scroll, shift) = rememberCarouselMotion(index, drag, reduce)
            order.forEachIndexed { position, id ->
                if (abs(position - index) > 2) return@forEachIndexed
                key(id) {
                val current = position == index
                val locked = !progress.unlocked(id)
                val enterScale = if (current) 1f + 2f * islandGrow else 1f
                val enterY = if (current) 0.15f * islandGrow else 0f
                val outside = if (current) 1f - islandFade else labelAlpha
                val item = info[id]
                Image(
                    painterResource(EnglishPartArt.getValue(item.art)),
                    contentDescription = null,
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
                            val k = (1f - 0.35f * minOf(1f, d)) * enterScale
                            scaleX = k; scaleY = k
                            this.alpha = carouselAlpha(d, locked) * outside
                        }
                        .then(if (current) Modifier.semantics { contentDescription = "Explorar " + item.title } else Modifier)
                        .then(if (current && !locked && phase == EnglishPhase.Map) Modifier.noRippleClick { phase = EnglishPhase.Enter } else Modifier),
                )
                }
            }

            val avatarSize = 56.dp
            val avatarTop = maxOf(204.dp, sceneY - sceneSize * 0.25f)
            val float = rememberInfiniteTransition(label = "portrait-float")
            val lift by float.animateFloat(0f, -6f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "portrait-lift")
            Box(
                Modifier
                    .offset(x = vw / 2 - avatarSize / 2, y = avatarTop - avatarSize / 2)
                    .graphicsLayer {
                        // Sem camada própria para a opacidade: ela recortava o anel e o selo, que passam do quadrado.
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                        translationX = shift.value
                        translationY = (if (reduce) 0f else lift.dp.toPx()) + (vh * 0.55f - avatarTop).toPx() * enterProgress
                        val k = 1f + 2f * enterProgress
                        scaleX = k; scaleY = k
                        alpha = 1f - enterProgress
                    },
            ) {
                CompletionBadge(
                    percent = shown.value,
                    counts = List(6) { 0 },
                    title = info[part].title,
                    target = percent,
                    modifier = Modifier.offset(x = avatarSize / 2 - 45.dp, y = -(14.dp + 48.8.dp)),
                )
                MathPortrait(avatarId, avatarSize, border = Color(0xFFFFF3BC), shadow = Color(0xFFB69347))
            }
        }

        Column(
            Modifier.offset(y = 86.dp + sceneSize + 116.dp).fillMaxWidth().alpha(labelAlpha),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.width(vw * 0.84f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "Inglês · Parte ${index + 1} de ${order.size}",
                    fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, lineHeight = 16.sp,
                    letterSpacing = 1.08.sp, color = lerp(tone.first, colors.text, 0.25f), textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(4.dp))
                Text(info[part].title, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 24.sp, color = colors.text, textAlign = TextAlign.Center)
                Spacer(Modifier.height(4.dp))
                Text(info[part].subject, fontFamily = ManropeFamily, fontSize = 13.sp, lineHeight = 18.sp, color = colors.muted, textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                olenastudy.app.ui.components.PaperButton(
                    text = if (unlocked) "Explorar lugar" else "Lugar bloqueado",
                    onClick = { if (unlocked) phase = EnglishPhase.Enter },
                    enabled = phase == EnglishPhase.Map && unlocked,
                    leading = {
                        if (unlocked) Image(painterResource(R.drawable.ic_room_play), null, Modifier.size(24.dp))
                        else IslandLock(Modifier.size(22.dp))
                    },
                    horizontalPadding = 16.dp,
                    modifier = Modifier.height(48.4.dp),
                )
            }
        }

        // Tesouro de Inglês: pontos e três espaços de Poeira cósmica (helena.englishRewards.v1, curso english-english).
        val rewardsKey = MathLocalStore.ENGLISH_REWARDS_KEY
        val initialPoints = remember { store.rewards(MathLocalStore.ENGLISH_COURSE, rewardsKey).points }
        olenastudy.app.ui.math.MathPlaceTreasure(
            store = store,
            course = MathLocalStore.ENGLISH_COURSE,
            refreshKey = 0,
            initialPoints = initialPoints,
            onPointsChange = {},
            deliveryId = null,
            deliveryOrigin = null,
            dockTop = 86.dp + sceneSize + 8.dp,
            rewardsKey = rewardsKey,
            modifier = Modifier.fillMaxSize().alpha(if (phase == EnglishPhase.Enter || phase == EnglishPhase.Exit) 0f else 1f),
        )

        val arrowInset = vw / 2 - minOf(330.dp, vw * 0.43f)
        JourneyArrow(R.drawable.art_arrow_prev, index > 0 && phase == EnglishPhase.Map, "Parte anterior de Inglês", Modifier.offset(arrowInset, vh * 0.48f).alpha(mapControls)) { visit(index - 1) }
        JourneyArrow(R.drawable.art_arrow_next, index < order.lastIndex && phase == EnglishPhase.Map, "Próxima parte de Inglês", Modifier.offset(vw - arrowInset - 44.dp, vh * 0.48f).alpha(mapControls)) { visit(index + 1) }
        WorldBackButton("Voltar", enabled = true, modifier = Modifier.padding(start = 18.dp, top = 18.dp)) { phase = EnglishPhase.Exit }
    }
}
