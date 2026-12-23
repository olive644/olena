package olenastudy.app.ui.screens

import androidx.compose.animation.core.snap
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import android.content.Context
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.floor
import olenastudy.app.R
import olenastudy.app.domain.practice.PracticeIsland
import olenastudy.app.domain.practice.PracticeIslands
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.PaperButton

@DrawableRes
private fun art(id: String): Int =
    when (id) {
        "english" -> R.drawable.art_island_english
        "portuguese" -> R.drawable.art_island_portuguese
        "chemistry" -> R.drawable.art_island_chemistry
        "biology" -> R.drawable.art_island_biology
        "mathematics" -> R.drawable.art_island_mathematics
        "programming" -> R.drawable.art_island_programming
        "spanish" -> R.drawable.art_island_spanish
        "japanese" -> R.drawable.art_island_japanese
        "chess" -> R.drawable.art_island_chess
        else -> R.drawable.art_island_chinese
    }

// Medidas do carrossel do site em 360 px (src/components/practice-island-carousel.tsx e practice-islands.css).
private val CarouselHeight = 273.dp
private val IslandSize = 238.dp
private val IslandTop = 35.dp
private const val PreviewScale = 0.65f
private val PreviewStep = 183.6.dp
private val PreviewRise = 59.dp
private val PortraitSize = 52.dp
private val ArrowTop = 166.dp
private val SlideEasing = CubicBezierEasing(0.22f, 0.75f, 0.25f, 1f)

private fun lastIsland(context: Context): Int {
    val id = context.getSharedPreferences("practice", Context.MODE_PRIVATE).getString("last_island", null)
    val index = PracticeIslands.all.indexOfFirst { it.id == id }
    return if (index >= 0) index else PracticeIslands.startIndex
}

private fun rememberIsland(context: Context, island: PracticeIsland) =
    context.getSharedPreferences("practice", Context.MODE_PRIVATE).edit().putString("last_island", island.id).apply()

/**
 * Entrada da aba Praticar, como `PracticeHub` do site: carrossel com a ilha atual grande, as vizinhas
 * menores e apagadas, o retrato do aluno pousado na ilha, setas de papel e o cartão com matéria,
 * título, descrição e "Explorar". Só aparecem as ilhas já prontas (Inglês e Matemática).
 * A ilha vista por último fica guardada, como `rememberPracticeIsland`.
 */
@Composable
fun PracticeScreen(avatarId: String = "helena") {
    val context = LocalContext.current
    var index by remember { mutableIntStateOf(lastIsland(context)) }
    var notice by remember { mutableStateOf<PracticeIsland?>(null) }
    val islands = PracticeIslands.all
    val current = islands[index]
    val visit: (Int) -> Unit = { next ->
        if (next in islands.indices && next != index) {
            index = next
            rememberIsland(context, islands[next])
        }
    }
    var mathOpen by remember { mutableStateOf(false) }
    var englishOpen by remember { mutableStateOf(false) }
    var chessOpen by remember { mutableStateOf(false) }
    // Curso ou parte pedidos pelo Espaço do aluno (os `olena:enter-*` do site).
    var startCourse by remember { mutableStateOf<String?>(null) }
    var startPart by remember { mutableIntStateOf(0) }
    val islandMemory = remember { olenastudy.app.data.home.IslandMemory(context) }
    val owner = remember { olenastudy.app.data.math.MathLocalStore(context) }
    // enterMath da web: guarda o centro e a largura do retrato para o avatar sair voando dele.
    var portrait by remember { mutableStateOf<olenastudy.app.ui.math.MathEntryOrigin?>(null) }
    var entryOrigin by remember { mutableStateOf<olenastudy.app.ui.math.MathEntryOrigin?>(null) }
    val enter = {
        if (current.id == "mathematics") {
            entryOrigin = portrait
            startCourse = null
            islandMemory.remember(owner.syncOwner(), english = false)
            mathOpen = true
        } else if (current.id == "english") {
            startPart = 0
            islandMemory.remember(owner.syncOwner(), english = true)
            englishOpen = true
        } else if (current.id == "chess") {
            chessOpen = true
        } else notice = current
    }
    val request = olenastudy.app.ui.home.PracticeEntry.request
    LaunchedEffect(request) {
        val wanted = request ?: return@LaunchedEffect
        olenastudy.app.ui.home.PracticeEntry.request = null
        val id = if (wanted is olenastudy.app.domain.home.IslandChoice.English) "english" else "mathematics"
        val target = islands.indexOfFirst { it.id == id }
        if (target >= 0) visit(target)
        when (wanted) {
            is olenastudy.app.domain.home.IslandChoice.English -> {
                startPart = wanted.part
                islandMemory.remember(owner.syncOwner(), english = true, part = wanted.part)
                englishOpen = true
            }
            is olenastudy.app.domain.home.IslandChoice.Mathematics -> {
                entryOrigin = null
                startCourse = wanted.course
                islandMemory.remember(owner.syncOwner(), english = false)
                mathOpen = true
            }
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 76.dp, start = 14.dp, end = 15.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IslandCarousel(islands, index, avatarId, onVisit = visit, onEnter = enter, onPortrait = { portrait = it })
        WorldCard(current, onExplore = enter)
    }
    if (mathOpen) MathIslandDialog(avatarId, entryOrigin, startCourse) { mathOpen = false }
    if (englishOpen) EnglishIslandDialog(avatarId, startPart) { englishOpen = false }
    if (chessOpen) olenastudy.app.ui.plan.ChessIslandDialog { chessOpen = false }
    notice?.let { island ->
        AlertDialog(
            onDismissRequest = { notice = null },
            title = { Text(island.title) },
            text = { Text(stringResource(R.string.practice_lessons_notice, island.subject)) },
            confirmButton = { PaperButton(stringResource(R.string.practice_ok), { notice = null }) },
        )
    }
}

@Composable
private fun IslandCarousel(
    islands: List<PracticeIsland>,
    index: Int,
    avatarId: String,
    onVisit: (Int) -> Unit,
    onEnter: () -> Unit,
    onPortrait: (olenastudy.app.ui.math.MathEntryOrigin) -> Unit,
) {
    val reduceMotion = LocalReduceMotion.current
    val density = LocalDensity.current
    val position by animateFloatAsState(index.toFloat(), tween(if (reduceMotion) 0 else 550, easing = SlideEasing), label = "island-slide")
    var drag by remember { mutableFloatStateOf(0f) }
    val shift by animateFloatAsState(drag, if (reduceMotion || drag != 0f) snap() else tween(550, easing = SlideEasing), label = "island-drag")
    // Ilha de Matemática animada: a imagem parada some quando o primeiro quadro existe, e o retrato acompanha o balanço (em dp).
    var mathReady by remember { mutableStateOf(false) }
    var mathShift by remember { mutableStateOf(Offset.Zero) }
    val float =rememberInfiniteTransition(label = "portrait-float")
    val lift by float.animateFloat(0f, -6f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "portrait-lift")

    BoxWithConstraints(
        Modifier.fillMaxWidth().height(CarouselHeight)
            .pointerInput(index) {
                var dx = 0f
                var dy = 0f
                detectDragGestures(
                    onDragStart = { dx = 0f; dy = 0f },
                    onDragEnd = {
                        drag = 0f
                        // Mesmo limite do site: mais de 48 px e mais horizontal que vertical.
                        if (abs(dx) > 48.dp.toPx() && abs(dx) > abs(dy) * 1.3f) onVisit(index + if (dx < 0) 1 else -1)
                    },
                    onDragCancel = { drag = 0f },
                ) { change, amount ->
                    change.consume()
                    dx += amount.x
                    dy += amount.y
                    if (abs(dx) > abs(dy)) drag = (dx / density.density).coerceIn(-140f, 140f)
                }
            },
    ) {
        val center = maxWidth / 2
        islands.forEachIndexed { i, island ->
            val offset = i - position
            if (abs(offset) >= 2f) return@forEachIndexed
            val distance = abs(offset).coerceAtMost(1f)
            val scale = 1f - (1f - PreviewScale) * distance
            val opacity = if (abs(offset) <= 1f) 1f - 0.62f * distance else (2f - abs(offset)) * 0.38f
            val x = center + PreviewStep * offset + shift.dp - IslandSize / 2
            val y = IslandTop - PreviewRise * distance
            val isCurrent = i == index
            val animated = island.id == "mathematics"
            Box(
                Modifier
                    .offset(x, y)
                    .size(IslandSize)
                    .graphicsLayer { scaleX = scale; scaleY = scale; alpha = opacity }
                    .let {
                        if (isCurrent) it.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onEnter)
                            .semantics { role = Role.Button } else it
                    },
            ) {
                Image(
                    painterResource(art(island.id)),
                    contentDescription = if (isCurrent) stringResource(R.string.practice_enter, island.title) else null,
                    modifier = Modifier.fillMaxSize().alpha(if (animated && mathReady) 0f else 1f),
                )
                // AnimatedIsland da web: só a ilha de Matemática se mexe, e o avatar acompanha o balanço.
                if (animated) {
                    olenastudy.app.ui.math.AnimatedPracticeIsland(
                        key = "carousel-mathematics",
                        active = isCurrent,
                        anchor = Pair(island.travelerLeft.toDouble(), island.travelerTop.toDouble()),
                        modifier = Modifier.fillMaxSize(),
                        onReady = { mathReady = it },
                        onShift = { dx, dy -> if (isCurrent) mathShift = Offset((dx * IslandSize.value / 800.0).toFloat(), (dy * IslandSize.value / 800.0).toFloat()) },
                    )
                }
            }
        }
        // Retrato do aluno: acompanha o ponto `traveler` da ilha, e passa de uma ilha à outra durante a troca.
        val low = floor(position).toInt().coerceIn(0, islands.lastIndex)
        val high = (low + 1).coerceAtMost(islands.lastIndex)
        val t = position - low
        val left = islands[low].travelerLeft + (islands[high].travelerLeft - islands[low].travelerLeft) * t
        val top = islands[low].travelerTop + (islands[high].travelerTop - islands[low].travelerTop) * t
        val portraitX = center + IslandSize * (left - 0.5f) + shift.dp - PortraitSize / 2
        val portraitY = IslandTop + IslandSize * top - 13.dp - PortraitSize / 2 + if (reduceMotion) 0.dp else lift.dp
        Box(
            Modifier.offset(portraitX, portraitY)
                .graphicsLayer {
                    // Só acompanha a ilha de Matemática enquanto ela é a atual.
                    if (islands[index].id == "mathematics") {
                        translationX = mathShift.x * density.density
                        translationY = mathShift.y * density.density
                    }
                }
                .onGloballyPositioned {
                val at = it.positionOnScreen()
                onPortrait(olenastudy.app.ui.math.MathEntryOrigin(at.x + it.size.width / 2f, at.y + it.size.height / 2f, it.size.width.toFloat()))
            },
        ) { PracticePortrait(avatarId) }

        PaperArrow(R.drawable.art_arrow_prev, index > 0, stringResource(R.string.practice_previous), Modifier.offset(0.dp, ArrowTop)) { onVisit(index - 1) }
        PaperArrow(R.drawable.art_arrow_next, index < islands.lastIndex, stringResource(R.string.practice_next), Modifier.align(Alignment.TopEnd).offset(0.dp, ArrowTop)) { onVisit(index + 1) }
    }
}

/** `PracticeUserPortrait` do site: moldura amarela, fundo creme, duas sombras e o bico amarelo embaixo. */
@Composable
private fun PracticePortrait(avatarId: String) {
    Box(Modifier.size(PortraitSize, PortraitSize + 12.dp)) {
        Canvas(Modifier.size(PortraitSize, PortraitSize + 12.dp)) {
            val r = PortraitSize.toPx() / 2
            drawCircle(Color(0x20292432), r, Offset(r, r + 8.dp.toPx()))
            drawCircle(Color(0xFFB28A31), r, Offset(r, r + 4.dp.toPx()))
            val tip = Path().apply {
                val top = PortraitSize.toPx() + 4.dp.toPx()
                moveTo(r - 6.dp.toPx(), top); lineTo(r + 6.dp.toPx(), top); lineTo(r, top + 8.dp.toPx()); close()
            }
            drawPath(tip, Color(0xFFF8D34B))
        }
        Box(Modifier.size(PortraitSize).clip(CircleShape).background(Color(0xFFFFF7DF)).border(2.dp, Color(0xFFF8D34B), CircleShape).padding(6.dp)) {
            OwnAvatarImage(avatarId, Modifier.fillMaxSize().clip(CircleShape))
        }
    }
}

@Composable
private fun PaperArrow(@DrawableRes art: Int, enabled: Boolean, description: String, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.size(44.dp)
            .semantics { contentDescription = description; role = Role.Button }
            .let { if (enabled) it.clickable(onClick = onClick) else it },
        contentAlignment = Alignment.Center,
    ) {
        Image(painterResource(art), null, Modifier.size(42.dp).alpha(if (enabled) 1f else 0.3f))
    }
}

/** `solo-world-card` do site: matéria em caixa alta, título, descrição e o botão com o ícone de jogar. */
@Composable
private fun WorldCard(island: PracticeIsland, onExplore: () -> Unit) {
    val colors = OlenaTheme.colors
    val label = if (colors.isDark) colors.violet else Color(0xFF6D28D9)
    Column(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(island.subject.uppercase(), fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 10.56.sp, lineHeight = 14.sp, letterSpacing = 0.95.sp, color = label)
        Spacer(Modifier.height(13.dp))
        Text(island.title, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 17.6.sp, lineHeight = 24.sp, color = colors.text, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(island.description, fontFamily = ManropeFamily, fontSize = 11.2.sp, lineHeight = 15.sp, color = colors.muted, textAlign = TextAlign.Center)
        Spacer(Modifier.height(11.dp))
        PaperButton(
            text = stringResource(R.string.practice_explore, island.subject),
            onClick = onExplore,
            leading = { Image(painterResource(R.drawable.ic_room_play), null, Modifier.size(24.dp)) },
            horizontalPadding = 13.6.dp,
            modifier = Modifier.height(48.dp),
        )
    }
}

/** Ilha de Matemática em tela cheia, por cima da navegação (como o portal da web). O banco carrega fora da tela. */
@Composable
private fun MathIslandDialog(avatarId: String, entryOrigin: olenastudy.app.ui.math.MathEntryOrigin?, startCourse: String?, onClose: () -> Unit) {
    val context = LocalContext.current
    val store = remember { olenastudy.app.data.math.MathLocalStore(context) }
    var bank by remember { mutableStateOf<olenastudy.app.domain.math.MathBank?>(null) }
    LaunchedEffect(Unit) {
        bank = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            olenastudy.app.domain.math.MathBank.parse(context.assets.open("math/bank.json").bufferedReader().use { it.readText() })
        }
    }
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onClose,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val view = androidx.compose.ui.platform.LocalView.current
        val window = (view.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
        window?.let { w ->
            LaunchedEffect(w) {
                w.setDimAmount(0f)
                w.setWindowAnimations(0)
            }
        }
        val icons: (Boolean) -> Unit = remember(window) {
            { dark -> window?.let { androidx.core.view.WindowCompat.getInsetsController(it, view).isAppearanceLightStatusBars = dark } }
        }
        androidx.compose.runtime.CompositionLocalProvider(olenastudy.app.ui.math.LocalMathStatusIcons provides icons) {
        Box(Modifier.fillMaxSize().background(OlenaTheme.colors.page)) {
            val loaded = bank
            if (loaded == null) {
                olenastudy.app.ui.components.HelenaLoading("Preparando conta", Modifier.align(Alignment.Center))
            } else {
                olenastudy.app.ui.math.MathIslandJourney(loaded, store, avatarId, entryOrigin, startCourse, onBack = onClose)
            }
        }
        }
    }
}

/** Mapa das oito partes do Cais dos Encontros em tela cheia. As regras carregam fora da tela. */
@Composable
private fun EnglishIslandDialog(avatarId: String, startPart: Int, onClose: () -> Unit) {
    val context = LocalContext.current
    val store = remember { olenastudy.app.data.math.MathLocalStore(context) }
    var rules by remember { mutableStateOf<olenastudy.app.domain.english.EnglishRules?>(null) }
    var playing by remember { mutableStateOf<Int?>(null) }
    var lastPart by remember { mutableStateOf(startPart) }
    LaunchedEffect(Unit) {
        rules = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            olenastudy.app.domain.english.EnglishRules(context.assets.open("english/rules.json").bufferedReader().use { it.readText() })
        }
    }
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onClose,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val view = androidx.compose.ui.platform.LocalView.current
        val window = (view.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
        window?.let { w ->
            LaunchedEffect(w) {
                w.setDimAmount(0f)
                w.setWindowAnimations(0)
            }
        }
        val icons: (Boolean) -> Unit = remember(window) {
            { dark -> window?.let { androidx.core.view.WindowCompat.getInsetsController(it, view).isAppearanceLightStatusBars = dark } }
        }
        androidx.compose.runtime.CompositionLocalProvider(olenastudy.app.ui.math.LocalMathStatusIcons provides icons) {
            Box(Modifier.fillMaxSize().background(OlenaTheme.colors.page)) {
                val loaded = rules
                if (loaded == null) {
                    olenastudy.app.ui.components.HelenaLoading("Preparando conta", Modifier.align(Alignment.Center))
                } else {
                    val active = playing
                    if (active != null) {
                        olenastudy.app.ui.english.EnglishArcade(loaded, store, active, avatarId, onBack = { lastPart = active; playing = null })
                    } else {
                        olenastudy.app.ui.english.EnglishIslandJourney(loaded, store, avatarId, onSelect = { playing = it }, onBack = onClose, initialPart = lastPart)
                    }
                }
            }
        }
    }
}
