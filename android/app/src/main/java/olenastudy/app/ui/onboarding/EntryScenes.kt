package olenastudy.app.ui.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import kotlinx.coroutines.delay
import olenastudy.app.R
import olenastudy.app.data.account.LeagueEntry
import olenastudy.app.domain.chess.Move
import olenastudy.app.domain.chess.Piece
import olenastudy.app.domain.chess.Position
import olenastudy.app.domain.chess.Sq
import olenastudy.app.domain.plan.PlanRules
import olenastudy.app.domain.plan.PlanStep
import olenastudy.app.domain.profile.AvatarComposition
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.plan.BoardMotion
import olenastudy.app.ui.plan.ChessBoard
import olenastudy.app.ui.plan.ClockChip
import olenastudy.app.ui.plan.Lettering
import olenastudy.app.ui.plan.OlenaBubble
import olenastudy.app.ui.plan.OlenaMood
import olenastudy.app.ui.plan.OlenaPeek
import olenastudy.app.ui.plan.Option
import olenastudy.app.ui.plan.Place
import olenastudy.app.ui.plan.PlanRoads
import olenastudy.app.ui.plan.SessionCard
import olenastudy.app.ui.plan.Verdict
import olenastudy.app.ui.plan.VioletSide
import olenastudy.app.ui.plan.ZoneTitle
import olenastudy.app.ui.plan.paperBar
import olenastudy.app.ui.plan.paperPlate
import olenastudy.app.ui.plan.sessionColor
import olenastudy.app.ui.plan.speechBubble

/**
 * O que cada página do carrossel oferece. A cena é a própria tela do app funcionando dentro de um celular de papel, com a parte
 * importante saindo para fora dele: nada aqui é desenho feito só para a propaganda.
 */
internal enum class EntrySlide(val top: String, val bottom: String, val spoken: String) {
    Road("monte sua", "estrada", "Uma estrada de estudos com etapas, da primeira prática ao simulado."),
    Question("aprenda", "respondendo", "Perguntas de matemática, inglês, CNH e outras matérias, corrigidas na hora."),
    Chess("jogue xadrez", "com a olena", "Partidas de xadrez com a Olena ou com amigos."),
    Ranking("suba no", "ranking", "Cada estudo vale XP e leva você para cima no ranking da semana."),
}

private val Ink = Color(0xFF292432)
private val Purple = Color(0xFF7433E0)
private val PurpleDeep = Color(0xFF4B209B)

private fun poly(vararg p: Float) = Path().apply {
    moveTo(p[0], p[1])
    for (i in 2 until p.size step 2) lineTo(p[i], p[i + 1])
    close()
}

/** O creme da entrada em papel facetado: os mesmos recortes da abertura amarela, em tons de creme bem próximos. */
@Composable
internal fun EntryFacets(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val x = size.width / 360f
        val y = size.height / 800f
        fun cut(color: Long, vararg p: Float) = drawPath(poly(*FloatArray(p.size) { if (it % 2 == 0) p[it] * x else p[it] * y }), Color(color))
        drawRect(Color(0xFFFDF6EB))
        cut(0xFFFFFBF3, 0f, 0f, 250f, 0f, 135f, 100f, 0f, 150f)
        cut(0xFFFBF1DF, 250f, 0f, 360f, 0f, 360f, 118f)
        cut(0xFFFEF8EC, 250f, 0f, 360f, 118f, 292f, 212f, 135f, 100f)
        cut(0xFFFAEFDB, 0f, 150f, 135f, 100f, 78f, 252f)
        cut(0xFFF7E9D0, 0f, 150f, 78f, 252f, 0f, 365f)
        cut(0xFFF9EDD8, 360f, 118f, 360f, 300f, 292f, 212f)
        cut(0xFFFCF3E3, 135f, 100f, 292f, 212f, 78f, 252f)
        cut(0xFFFFFAF1, 78f, 252f, 292f, 212f, 236f, 470f)
        cut(0xFFFBF2E1, 0f, 365f, 78f, 252f, 236f, 470f, 92f, 640f)
        cut(0xFFFAEFDC, 292f, 212f, 360f, 300f, 360f, 520f, 236f, 470f)
        cut(0xFFF6E8CE, 0f, 365f, 92f, 640f, 0f, 548f)
        cut(0xFFF9EDD7, 0f, 548f, 92f, 640f, 0f, 800f)
        cut(0xFFFDF5E7, 92f, 640f, 236f, 470f, 262f, 676f, 138f, 800f)
        cut(0xFFFBF1DE, 0f, 800f, 92f, 640f, 138f, 800f)
        cut(0xFFF8EBD3, 236f, 470f, 360f, 520f, 262f, 676f)
        cut(0xFFF6E7CB, 360f, 520f, 360f, 800f, 262f, 676f)
        cut(0xFFFAF0DC, 138f, 800f, 262f, 676f, 360f, 800f)
    }
}

/** A marca da página: um losango de papel, mais alto na página atual. */
@Composable
internal fun EntryMark(current: Boolean) {
    Canvas(Modifier.size(if (current) 16.dp else 12.dp)) {
        val w = size.width
        val dark = if (current) PurpleDeep else Color(0xFFCDBB98)
        drawPath(poly(w / 2, 0f, w, w / 2, w / 2, w, 0f, w / 2), if (current) Purple else Color(0xFFE9DABC))
        drawPath(poly(w, w / 2, w / 2, w, 0f, w / 2, w / 2, w * .62f), dark)
    }
}

/** Uma página: o título em duas linhas de papel e o celular com a tela do app, que some no fundo antes dos botões. */
@Composable
internal fun EntryPage(slide: EntrySlide, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().clearAndSetSemantics { contentDescription = "${slide.top} ${slide.bottom}. ${slide.spoken}".replaceFirstChar { it.uppercase() } },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(16.dp))
        Lettering(slide.top, Ink, Color(0xFFD9C7A3), 48.dp, Modifier.fillMaxWidth().padding(horizontal = 24.dp), Alignment.Center)
        Lettering(slide.bottom, Purple, PurpleDeep, 48.dp, Modifier.fillMaxWidth().padding(horizontal = 24.dp), Alignment.Center)
        Spacer(Modifier.height(12.dp))
        // As telas do app são mostradas sempre no papel claro, como a entrada.
        OlenaTheme(darkTheme = false, reduceMotion = LocalReduceMotion.current) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                when (slide) {
                    EntrySlide.Road -> RoadScene()
                    EntrySlide.Question -> QuestionScene()
                    EntrySlide.Chess -> ChessScene()
                    EntrySlide.Ranking -> RankingScene()
                }
                // A tela é uma vitrine: o toque não chega nela, só o arrastar do carrossel.
                Box(Modifier.fillMaxSize().pointerInput(Unit) {})
            }
        }
    }
}

private const val PHONE = 292f
private const val BEZEL = 9f

/** Largura da tela de dentro, na medida de um celular de verdade; o resto é escala. */
private const val INNER = 360f

/**
 * O celular de papel. [screen] fica dentro da moldura e some para baixo; [pop] usa as mesmas medidas de [screen], mas passa por cima da
 * moldura e não some.
 */
@Composable
internal fun PaperPhone(pop: @Composable BoxScope.() -> Unit, screen: @Composable BoxScope.() -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val fit = minOf(maxWidth.value / 360f, maxHeight.value / 300f)
        val phone = PHONE * fit
        val bezel = BEZEL * fit
        val scale = (phone - bezel * 2) / INNER
        val base = LocalDensity.current
        val inner = Density(base.density * scale, 1f)
        Box(
            Modifier.width(phone.dp).fillMaxHeight().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
                drawContent()
                drawRect(Brush.verticalGradient(.74f to Color.Black, .97f to Color.Transparent), blendMode = BlendMode.DstIn)
            },
        ) {
            // A moldura: papel grafite de cantos cortados, com a dobra clara em cima e a sombra do lado direito.
            Canvas(Modifier.fillMaxSize()) {
                val c = 26f * fit * density
                val w = size.width
                val h = size.height + c
                drawPath(poly(c, 0f, w - c, 0f, w, c, w, h, 0f, h, 0f, c), Ink)
                drawPath(poly(c, 0f, w - c, 0f, w * .62f, bezel * density, 0f, h * .5f, 0f, c), Color(0xFF51465D))
                drawPath(poly(w, c, w, h, w - bezel * density, h, w - bezel * density, c * 1.4f), Color(0xFF17131D))
            }
            Box(Modifier.padding(start = bezel.dp, end = bezel.dp, top = bezel.dp).fillMaxSize().clip(CutCornerShape(topStart = (20f * fit).dp, topEnd = (20f * fit).dp)).background(OlenaTheme.colors.page)) {
                CompositionLocalProvider(LocalDensity provides inner) { Box(Modifier.fillMaxSize(), content = screen) }
            }
        }
        Box(Modifier.offset(y = bezel.dp).width((phone - bezel * 2).dp).fillMaxHeight()) {
            CompositionLocalProvider(LocalDensity provides inner) { Box(Modifier.fillMaxSize(), content = pop) }
        }
    }
}

/** Anda pelos quadros da cena, cada um com a sua duração em ms, e recomeça. Com "Reduzir movimento" fica parado em [still]. */
@Composable
private fun rememberFrame(still: Int, vararg millis: Long): Int {
    val reduce = LocalReduceMotion.current
    var frame by remember { mutableIntStateOf(if (reduce) still else 0) }
    LaunchedEffect(reduce) {
        if (reduce) { frame = still; return@LaunchedEffect }
        while (true) { delay(millis[frame % millis.size]); frame++ }
    }
    return frame
}

/** Quanto a peça já saltou da moldura, de 0 a 1 e um tranco. */
@Composable
private fun popOut(out: Boolean): Float =
    animateFloatAsState(if (out) 1f else 0f, spring(dampingRatio = .52f, stiffness = 240f), label = "salto").value

/** A escala que leva uma peça da largura da tela para além da moldura. */
private const val OVER = 1.27f

@Composable
private fun RoadScene() {
    val frame = rememberFrame(2, 1300, 1700, 1700, 2300) % 4
    val plan = remember {
        val today = LocalDate.of(2026, 1, 5)
        PlanRules.build("entrada", "mathematics", null, null, listOf("Porcentagem", "Regra de três", "Funções"), emptyList(), 3, today)
    }
    val steps = listOf(PlanStep.Practice, PlanStep.Reinforce, PlanStep.Master)
    val shown = steps.take(frame).fold(plan) { now, step -> now.complete(0, step) }
    val scroll = rememberScrollState()
    val rise = if (LocalReduceMotion.current) 1f else { var on by remember { mutableStateOf(false) }; LaunchedEffect(Unit) { delay(250); on = true }; popOut(on) }
    PaperPhone(pop = {
        SessionCard(shown, 0, sessionColor(0), Modifier.padding(horizontal = 12.dp).offset(y = 62.dp).graphicsLayer { val k = 1f + (OVER - 1f) * rise; scaleX = k; scaleY = k }) {}
    }) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            Row(Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Estudar Matemática", Modifier.weight(1f), color = OlenaTheme.colors.text, fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 20.sp)
                Text("0/3", color = Color(0xFF22A559), fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 18.sp)
            }
            Box(Modifier.verticalScroll(scroll, enabled = false)) {
                PlanRoads(shown, null, scroll, 0f, false, 0f, {}, { _, _ -> }, haptics = false) { road, modifier ->
                    // A primeira estrada aparece por cima, fora da moldura; aqui fica só o lugar dela.
                    SessionCard(shown, road, sessionColor(road), if (road == 0) modifier.alpha(0f) else modifier) {}
                }
            }
        }
    }
}

private class Sample(val text: String, val right: String, val others: List<String>, val at: Int)

private val Samples = listOf(
    Sample("Quanto é 25% de 200?", "50", listOf("75", "25"), 0),
    Sample("Como se diz \"obrigado\" em inglês?", "Thank you", listOf("Please", "Sorry"), 1),
    Sample("Na placa PARE, o que o motorista faz?", "Para totalmente", listOf("Só reduz", "Buzina e passa"), 0),
)

private val SampleColors = listOf(Color(0xFFA21CAF), Color(0xFF0E7C86), Color(0xFF7C3AED))

@Composable
private fun QuestionScene() {
    val frame = rememberFrame(1, 2200, 2300)
    val round = frame / 2
    val sample = Samples[round % Samples.size]
    val answered = frame % 2 == 1
    val progress by animateFloatAsState((frame + 1) % 6 / 6f + .12f, spring(dampingRatio = .6f, stiffness = 120f), label = "barra")
    val options = remember(round) { sample.others.toMutableList().apply { add(sample.at, sample.right) } }
    PaperPhone(pop = {
        key(round) {
            val out = popOut(answered)
            Box(Modifier.offset(y = (OPTIONS_TOP + sample.at * OPTION_STEP).dp).padding(horizontal = 20.dp).graphicsLayer { val k = 1f + (OVER - 1f) * out; scaleX = k; scaleY = k }) {
                Option(sample.right, SampleColors[sample.at], if (answered) Verdict.Right else Verdict.Open, mine = answered, Modifier) {}
            }
        }
    }) {
        Row(Modifier.fillMaxWidth().height(62.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Image(painterResource(R.drawable.art_close), null, Modifier.size(30.dp))
            Canvas(Modifier.weight(1f).height(20.dp)) { paperBar(progress, Color(0xFFEFE4CC), Color(0xFFD7CBB7)) }
        }
        key(round) {
            Box(Modifier.offset(y = 62.dp).padding(horizontal = 20.dp)) { OlenaBubble(sample.text, R.drawable.art_olena_discoveries) }
            options.forEachIndexed { i, text ->
                if (i != sample.at) Option(text, SampleColors[i], if (answered) Verdict.Faded else Verdict.Open, mine = false, Modifier.offset(y = (OPTIONS_TOP + i * OPTION_STEP).dp).padding(horizontal = 20.dp)) {}
            }
        }
    }
}

private const val OPTIONS_TOP = 212f
private const val OPTION_STEP = 86f

/** Uma partida de verdade, um lance antes do fim: a dama amarela toma em f7 e é xeque-mate. */
private const val BEFORE_MATE = "r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4"
internal val EntryMate = Move(Sq.of(7, 4), Sq.of(5, 6))
internal fun entryPosition() = Position.fromFen(BEFORE_MATE)

@Composable
private fun ChessScene() {
    val reduce = LocalReduceMotion.current
    val scope = rememberCoroutineScope()
    val motion = remember { BoardMotion(scope) }
    val before = remember { entryPosition() }
    val after = remember { before.make(EntryMate) }
    var mated by remember { mutableStateOf(reduce) }
    var picked by remember { mutableStateOf(false) }
    LaunchedEffect(reduce) {
        if (reduce) { mated = true; return@LaunchedEffect }
        while (true) {
            mated = false
            delay(1100)
            picked = true
            delay(650)
            picked = false
            motion.animate(before.board, EntryMate, reduce = false)
            mated = true
            delay(3600)
        }
    }
    val shown = if (mated) after else before
    PaperPhone(pop = {
        val out = remember { Animatable(if (reduce) 1f else 0f) }
        LaunchedEffect(mated) {
            if (reduce) return@LaunchedEffect
            if (mated) { delay(420); out.animateTo(1f, spring(dampingRatio = .5f, stiffness = 260f)) } else out.snapTo(0f)
        }
        Box(
            Modifier.fillMaxWidth().offset(y = 292.dp).graphicsLayer { val k = out.value; alpha = (k * 3f).coerceIn(0f, 1f); scaleX = .7f + (OVER - .7f) * k; scaleY = scaleX; rotationZ = -2.5f * k }
                .paperPlate(Color(0xFF5B21B6)).height(84.dp).padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) { Lettering("xeque mate", Color(0xFFFACC15), Color(0xFF2B0F57), 54.dp, Modifier.fillMaxWidth(), Alignment.Center) }
    }) {
        Column(Modifier.fillMaxWidth().padding(top = 14.dp)) {
            Row(Modifier.fillMaxWidth().height(150.dp).padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OlenaPeek(if (mated) OlenaMood.Sad else OlenaMood.Calm, Modifier.width(160.dp).fillMaxHeight())
                Column(Modifier.weight(1f).fillMaxHeight().padding(bottom = 10.dp), verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.End) {
                    Box(Modifier.fillMaxWidth().speechBubble(Color.White).padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 12.dp)) {
                        Text(if (mated) "Eu deixei. Quero revanche!" else "Sua vez. Pense bem.", color = Ink, fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, lineHeight = 20.sp)
                    }
                    ClockChip(534_000L, -Piece.KING, false, VioletSide, Color(0xFFEFE7FB))
                }
            }
            ChessBoard(
                shown.board, motion, night = false, selected = if (picked) EntryMate.from else -1, targets = if (picked) setOf(EntryMate.to) else emptySet(),
                last = if (mated) EntryMate else null, checkSquare = if (mated) after.kingSquare(after.whiteToMove) else -1, hint = null,
                canGrab = { false }, onTap = {}, onGrab = {}, onDrop = { _, _, _ -> }, // O tabuleiro passa do fim da tela visível: começa logo abaixo da Olena, sem ser espremido nem centralizado.
                modifier = Modifier.wrapContentHeight(Alignment.Top, unbounded = true),
            )
        }
    }
}

/** Quem aparece no ranking de exemplo, do primeiro ao último, sem a própria pessoa. */
private val Rivals = listOf(
    LeagueEntry(1, "ana", "Ana", 700, AvatarComposition(clothes = 1, skin = 3, hair = 6, eyes = 4, brows = 2, nose = 1, mouth = 1, accessory = 0)),
    LeagueEntry(2, "bruno", "Bruno", 610, AvatarComposition(clothes = 4, skin = 1, hair = 8, eyes = 6, brows = 5, nose = 2, mouth = 1)),
    LeagueEntry(3, "caio", "Caio", 540, AvatarComposition(clothes = 5, skin = 2, hair = 20, eyes = 15, brows = 3, nose = 0, mouth = 0)),
    LeagueEntry(4, "duda", "Duda", 480, AvatarComposition(clothes = 6, skin = 5, hair = 36, accessory = 0)),
)
private val ClimbXp = listOf(430L, 505L, 580L, 655L)

@Composable
private fun RankingScene() {
    val frame = rememberFrame(2, 1500, 1500, 1500, 2600) % 4
    // Cada estudo passa uma pessoa: do quinto ao segundo lugar.
    val mine = 5 - frame
    @Composable
    fun row(rank: Int) = animateFloatAsState(RANK_TOP + (rank - 1) * RANK_STEP, spring(dampingRatio = .7f, stiffness = 170f), label = "lugar").value
    PaperPhone(pop = {
        val y = row(mine)
        Box(Modifier.offset(y = y.dp).padding(horizontal = 14.dp).graphicsLayer { scaleX = OVER; scaleY = OVER }) {
            Place(mine, LeagueEntry(mine, "voce", "Você", ClimbXp[frame]), null, "voce", AvatarComposition.Default) {}
        }
    }) {
        Row(Modifier.fillMaxWidth().height(62.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Lettering("ranking", Ink, Color(0x59292432), 36.dp, Modifier.weight(1f))
            Text("termina em 3d", color = OlenaTheme.colors.muted, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
        Box(Modifier.offset(y = 56.dp).padding(horizontal = 14.dp)) { ZoneTitle("zona de promoção", up = true) }
        Rivals.forEachIndexed { i, rival ->
            key(rival.username) {
                val rank = if (i + 1 >= mine) i + 2 else i + 1
                val y = row(rank)
                Box(Modifier.offset(y = y.dp).padding(horizontal = 14.dp)) { Place(rank, rival, if (rank <= 3) Color(0xFF22A559) else null, "voce", null) {} }
            }
        }
    }
}

private const val RANK_TOP = 102f
private const val RANK_STEP = 74f
