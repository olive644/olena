package olenastudy.app.ui.plan

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Typeface
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import olenastudy.app.R
import androidx.compose.ui.graphics.Path
import kotlin.math.absoluteValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.layout.BoxWithConstraints
import olenastudy.app.ui.screens.LocalAccountRuntime
import olenastudy.app.ui.components.LocalOwnAvatar
import olenastudy.app.domain.chess.OlenaXpTiers
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.data.achievements.PracticeSubject
import olenastudy.app.data.account.Loadable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import olenastudy.app.domain.chess.ChessRank
import olenastudy.app.domain.chess.ChessRanks
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.PaperButton
import olenastudy.app.ui.components.PaperButtonStyle
import olenastudy.app.ui.screens.CardShareDialog
import olenastudy.app.ui.screens.ShareCardPng
import olenastudy.app.ui.screens.profileAction

/** Os nomes das 28 etapas das Olenas, pelo material do busto de cada uma. */
internal val OlenaTierNames = listOf(
    "bronze", "bronze polido", "prata", "prata polida", "ouro", "ouro polido", "esmeralda", "safira",
    "ametista", "rubi", "ouro real", "ametista real", "ouro e rubi", "diamante", "diamante real", "obsidiana",
    "rosa", "lima", "âmbar", "turquesa", "pérola", "cobalto", "magenta", "ônix", "coral", "menta", "sol", "cosmos",
)

/**
 * Os rankings: duas abas, Xadrez (as peças dos ranks por Elo) e Olenas (os bustos pelo XP de todas as práticas). Cada aba é uma estante de
 * troféus: uma prateleira com o troféu do meio em destaque (e o efeito dele) e os vizinhos dos dois lados inteiros à vista, que se arrasta
 * para a esquerda e para a direita. Embaixo ficam o nome, o seu lugar, o progresso e o top 10 global. O compartilhar fica ao lado do X.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ChessRanksScreen(elo: Int, onClose: () -> Unit, initialTab: Int = 0, player: olenastudy.app.sound.CuePlayer? = null) {
    val colors = OlenaTheme.colors
    val context = LocalContext.current
    val runtime = LocalAccountRuntime.current
    val snapshot = runtime?.snapshot?.collectAsStateWithLifecycle()?.value
    val ready = (snapshot as? Loadable.Ready)?.value
    val entries = (ready?.practiceXp as? AccountResult.Ok)?.value
    val localChessXp = remember { ChessIslandStore(context).xp.toLong() }
    val practiceXp = entries?.sumOf { it.xp } ?: 0L
    val ownUsername = (ready?.profile as? AccountResult.Ok)?.value?.username
    val ownAvatar = LocalOwnAvatar.current
    var tab by rememberSaveable { mutableIntStateOf(initialTab) }
    var sharing by remember { mutableStateOf(false) }
    val rank = ChessRanks.of(elo)
    val next = ChessRanks.next(elo)
    val tier = OlenaXpTiers.tier(practiceXp)
    val goal = OlenaXpTiers.nextGoal(practiceXp)
    val purple = Color(0xFF6D28D9)
    val purpleDepth = Color(0x226D28D9)
    BackHandler(onBack = onClose)
    val trophyStore = remember { ChessIslandStore(context) }
    TrophyEarnedHost(trophyStore, elo, trophyStore.wins, if (entries == null) null else tier, player)
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).profileAction(onClick = onClose).semantics { contentDescription = "Fechar" }, contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.art_close), null, Modifier.size(30.dp))
            }
            Box(Modifier.size(48.dp).profileAction(onClick = { sharing = true }).semantics { contentDescription = "Compartilhar meu rank" }, contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.art_friends_share_dark), null, Modifier.size(28.dp))
            }
            Lettering("rankings", colors.text, colors.muted.copy(alpha = .35f), 38.dp, Modifier.weight(1f), Alignment.CenterEnd)
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            listOf("xadrez", "olenas").forEachIndexed { index, label ->
                Column(Modifier.weight(1f).profileAction(onClick = { tab = index }).semantics { contentDescription = label; selected = tab == index }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Lettering(label, if (tab == index) colors.text else colors.muted, colors.muted.copy(alpha = .25f), 26.dp, Modifier.fillMaxWidth().padding(vertical = 4.dp), Alignment.Center)
                    Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(if (tab == index) Color(0xFFFACC15) else Color.Transparent))
                }
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (tab == 0) {
                val pager = rememberPagerState(initialPage = rank.id) { ChessRanks.all.size }
                TrophyShelf(pager) { page, centered ->
                    val item = ChessRanks.all[page]
                    RankStage(item, elo < item.minElo, 104.dp, effects = centered)
                }
                val shown = ChessRanks.all[pager.currentPage]
                val locked = elo < shown.minElo
                val here = shown.id == rank.id
                Lettering(shown.name.lowercase(), if (locked) colors.muted else colors.text, colors.muted.copy(alpha = .3f), 36.dp, Modifier.fillMaxWidth(), Alignment.Center)
                Lettering(ChessRanks.range(shown).replace(" a ", " / ").replace(" em diante", " +"), colors.muted, colors.muted.copy(alpha = .25f), 20.dp, Modifier.fillMaxWidth(), Alignment.Center)
                if (here) LabelValue("seu rank", "elo $elo", purple, purpleDepth)
                else Lettering(if (locked) "bloqueado" else "alcançado", colors.muted, colors.muted.copy(alpha = .25f), 22.dp, Modifier.fillMaxWidth(), Alignment.Center)
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    ProgressBar(ChessRanks.progress(elo), if (next == null) "Rank máximo" else "Faltam ${next.minElo - elo} pontos para ${next.name}")
                    Text(if (next == null) "Você chegou ao rank mais alto." else "Faltam ${next.minElo - elo} de Elo para ${next.name}.", color = colors.muted, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            } else {
                val pager = rememberPagerState(initialPage = (tier - 1).coerceAtLeast(0)) { OlenaXpTiers.thresholds.size }
                TrophyShelf(pager) { page, centered ->
                    val number = page + 1
                    WinsTrophy(if (tier < number) 0 else number, 104.dp, still = !centered)
                }
                val page = pager.currentPage
                val number = page + 1
                val locked = tier < number
                val here = tier == number
                Lettering("olena de ${OlenaTierNames[page]}", if (locked) colors.muted else colors.text, colors.muted.copy(alpha = .3f), 30.dp, Modifier.fillMaxWidth().padding(horizontal = 12.dp), Alignment.Center)
                Lettering("${OlenaXpTiers.thresholds[page]} xp", colors.muted, colors.muted.copy(alpha = .25f), 20.dp, Modifier.fillMaxWidth(), Alignment.Center)
                if (here) LabelValue("sua olena", "$practiceXp xp", purple, purpleDepth)
                else Lettering(if (locked) "bloqueada" else "alcançada", colors.muted, colors.muted.copy(alpha = .25f), 22.dp, Modifier.fillMaxWidth(), Alignment.Center)
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    ProgressBar(OlenaXpTiers.progress(practiceXp), if (goal == null) "Etapa máxima" else "Faltam ${goal - practiceXp} de XP")
                    Text(if (goal == null) "Você chegou à última Olena." else "Faltam ${goal - practiceXp} de XP para a próxima Olena. Contam todas as práticas.", color = colors.muted, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
            if (tab == 0) Column(Modifier.padding(horizontal = 16.dp).padding(top = 8.dp)) { LeaderboardSection("chess", ownUsername, ownAvatar) }
            else Text("O ranking da sua Olena fica na aba Ranking.", color = colors.muted, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(Modifier.height(16.dp))
        }
    }
    if (sharing) CardShareDialog(
        heading = "Compartilhar rank", previewLabel = if (tab == 0) "Card do meu rank de xadrez" else "Card da minha Olena", shareTitle = "Compartilhar meu rank",
        shareText = if (tab == 0) "Meu rank de xadrez no OlenaStudy: ${rank.name}, Elo $elo!" else "Minha Olena no OlenaStudy: etapa ${OlenaXpTiers.tier(practiceXp)} de ${OlenaXpTiers.thresholds.size}, $practiceXp de XP!",
        fileName = if (tab == 0) "olena-rank-xadrez.png" else "olena-etapa.png", username = ownUsername.orEmpty(),
        renderKey = listOf(tab, elo, practiceXp), render = { if (tab == 0) ChessRankCardPng.render(context, elo) else ChessRankCardPng.renderOlena(context, practiceXp) },
        fallback = null, onDismiss = { sharing = false },
    )
}

/**
 * A estante: uma prateleira de papel com os troféus em pé sobre o tampo. O do meio cresce e fica por cima, os vizinhos de cada lado
 * aparecem inteiros e menores, e dá para arrastar para os dois lados (ele para no troféu mais perto do meio). A prateleira tem tampo
 * claro, frente mais escura com um friso e a espessura embaixo, e três apoios de papel presos por baixo, no desenho dos objetos do app.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TrophyShelf(pager: PagerState, content: @Composable (page: Int, centered: Boolean) -> Unit) {
    val colors = OlenaTheme.colors
    val item = 104.dp
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val side = (maxWidth - item) / 2f
        val top = 52.dp
        // Os pés dos troféus ficam a 96% da altura deles; o tampo começa um pouco acima para eles ficarem em pé em cima dele.
        val feet = top + item * .96f
        Canvas(Modifier.fillMaxWidth().padding(top = feet - 9.dp).height(46.dp)) {
            val dark = colors.isDark
            val topFace = if (dark) Color(0xFF4B4459) else Color(0xFFEFE4CC)
            val topEdge = if (dark) Color(0xFF5E5670) else Color(0xFFF8F0DE)
            val front = if (dark) Color(0xFF332C44) else Color(0xFFD7CBB7)
            val frontLit = if (dark) Color(0xFF3D3550) else Color(0xFFE2D6BE)
            val under = if (dark) Color(0xFF241F31) else Color(0xFFB9AA90)
            val bracket = if (dark) Color(0xFF3D3550) else Color(0xFFC8BAA4)
            val bracketLit = if (dark) Color(0xFF4B4459) else Color(0xFFD7CBB7)
            val w = size.width
            val topH = 11.dp.toPx()
            val frontH = 12.dp.toPx()
            val edge = 4.dp.toPx()
            // Os apoios: blocos de papel presos por inteiro embaixo da frente, afinando para baixo, com a metade da esquerda mais clara.
            val y = topH + frontH
            val half = 17.dp.toPx()
            val foot = 9.dp.toPx()
            val drop = 17.dp.toPx()
            for (x in listOf(w * .14f, w * .5f, w * .86f)) {
                drawPath(Path().apply { moveTo(x - half, y); lineTo(x + half, y); lineTo(x + foot, y + drop); lineTo(x - foot, y + drop); close() }, bracket)
                drawPath(Path().apply { moveTo(x - half, y); lineTo(x, y); lineTo(x, y + drop); lineTo(x - foot, y + drop); close() }, bracketLit)
                drawRect(under, Offset(x - foot, y + drop), Size(foot * 2f, 3.dp.toPx()))
            }
            // O tampo, com a borda da frente mais clara e a metade da esquerda iluminada.
            drawRect(topFace, Offset.Zero, Size(w, topH))
            drawRect(Color.White.copy(alpha = if (dark) .06f else .22f), Offset.Zero, Size(w / 2f, topH))
            drawRect(topEdge, Offset(0f, topH - 2.dp.toPx()), Size(w, 2.dp.toPx()))
            // A frente da prateleira, com um friso, e a espessura (a sombra) embaixo.
            drawRect(front, Offset(0f, topH), Size(w, frontH))
            drawRect(frontLit, Offset(0f, topH), Size(w / 2f, frontH))
            drawRect(Color.Black.copy(alpha = .08f), Offset(0f, topH + frontH * .55f), Size(w, 1.5.dp.toPx()))
            drawRect(under, Offset(0f, topH + frontH), Size(w, edge))
        }
        HorizontalPager(
            pager, Modifier.fillMaxWidth(), contentPadding = PaddingValues(start = side, end = side, top = top, bottom = 52.dp),
            pageSize = PageSize.Fixed(item), pageSpacing = 4.dp,
        ) { page ->
            val distance = ((pager.currentPage - page) + pager.currentPageOffsetFraction).absoluteValue
            val near = distance.coerceAtMost(1f)
            Box(
                Modifier.size(item).graphicsLayer {
                    val s = 1.38f - .34f * near
                    scaleX = s; scaleY = s
                    transformOrigin = TransformOrigin(.5f, .96f)
                    alpha = 1f - .22f * distance.coerceAtMost(2f) / 2f
                },
                contentAlignment = Alignment.Center,
            ) { content(page, distance < .5f) }
        }
    }
}

/** A largura de um texto em letras de papel de [height] de altura, para pôr dois ao lado do outro. */
private fun letterWidth(text: String, height: Int) = (text.length * height * .56f + 6f).dp

/** Uma linha só com o rótulo e o valor lado a lado, os dois em letras de papel. */
@Composable
private fun LabelValue(label: String, value: String, purple: Color, depth: Color) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Lettering(label, purple, depth, 28.dp, Modifier.width(letterWidth(label, 28)))
        Spacer(Modifier.width(18.dp))
        Lettering(value, OlenaTheme.colors.text, OlenaTheme.colors.muted.copy(alpha = .3f), 28.dp, Modifier.width(letterWidth(value, 28)))
    }
}

@Composable
private fun ProgressBar(progress: Float, label: String) {
    val colors = OlenaTheme.colors
    val track = if (colors.isDark) Color(0xFF2E2938) else Color(0xFFEFE4CC)
    val edge = if (colors.isDark) Color(0xFF4B4459) else Color(0xFFD7CBB7)
    // A barra de progresso de papel do app (a mesma das estradas): trilho com borda e o preenchido facetado com ponta em bico.
    Canvas(Modifier.fillMaxWidth().height(20.dp).semantics { contentDescription = label }) { paperBar(progress, track, edge) }
}

/**
 * Os cards de troféu para compartilhar. O do xadrez põe a peça do rank em pé num tabuleiro visto de frente, com as outras peças ao fundo
 * como sombras de papel. O da Olena põe o busto na prateleira da estante, com raios na cor do material dela. Nome, Elo e XP são letras de
 * papel e a barra é a mesma das estradas. Embaixo fica a coleção: os sete ranks, ou as Olenas em volta da sua.
 */
internal object ChessRankCardPng {
    private const val W = 720
    private const val H = 1040
    private val Cream = android.graphics.Color.parseColor("#FFF9EF")
    private val Ink = android.graphics.Color.parseColor("#292432")
    private val InkDepth = android.graphics.Color.parseColor("#D3C6B2")
    private val Muted = android.graphics.Color.parseColor("#51465D")
    private val Gold = android.graphics.Color.parseColor("#FACC15")
    private val GoldDepth = android.graphics.Color.parseColor("#4B2373")
    private val Panel = androidx.compose.ui.geometry.Rect(32f, 32f, 688f, 520f)

    private fun fresh() = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888).also { android.graphics.Canvas(it).drawColor(Cream) }

    /** Desenha com as ferramentas do Compose por cima do cartão. */
    private fun paint(canvas: android.graphics.Canvas, draw: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit) =
        CanvasDrawScope().draw(Density(2f), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(canvas), Size(W.toFloat(), H.toFloat()), draw)

    private fun shape(vararg p: Float) = Path().apply { moveTo(p[0], p[1]); for (i in 2 until p.size step 2) lineTo(p[i], p[i + 1]); close() }

    private fun androidx.compose.ui.graphics.drawscope.DrawScope.inPanel(draw: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit) =
        clipPath(Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(Panel, androidx.compose.ui.geometry.CornerRadius(22f))) }) { draw() }

    private fun androidx.compose.ui.graphics.drawscope.DrawScope.trophyAt(cx: Float, top: Float, side: Float, draw: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit) =
        inset(cx - side / 2f, top, W - cx - side / 2f, H - top - side) { draw() }

    /** O valor grande (Elo ou XP), a barra de papel das estradas e quanto falta. */
    private fun numbers(canvas: android.graphics.Canvas, context: Context, value: String, bolt: Boolean, progress: Float, left: String) {
        val height = 70f
        val room = if (bolt) 92f else 0f
        val ratio = olenastudy.app.ui.components.paperTextWidth(value, 1f, .3f)
        val fitted = minOf(height, (W - 100f - room) / ratio)
        val width = ratio * fitted
        ChessCardPng.paper(canvas, value, W / 2f - room / 2f, 548f, height, Ink, InkDepth, W - 100f - room)
        if (bolt) context.resources.getDrawable(R.drawable.ic_profile_xp_star, context.theme)?.let { d ->
            val x = (W / 2f - room / 2f + width / 2f + 16f).toInt()
            d.setBounds(x, 545, x + 76, 545 + 76)
            d.draw(canvas)
        }
        paint(canvas) { inset(90f, 650f, 90f, H - 650f - 40f) { paperBar(progress, Color(0xFFEFE4CC), Color(0xFFD7CBB7)) } }
        val base = try { context.resources.getFont(R.font.manrope_variable) } catch (_: Exception) { Typeface.DEFAULT }
        canvas.drawText(left, W / 2f, 738f, Paint(Paint.ANTI_ALIAS_FLAG).also { it.typeface = base; it.fontVariationSettings = "'wght' 800"; it.textSize = 28f; it.color = Muted; it.textAlign = Paint.Align.CENTER })
    }

    fun render(context: Context, elo: Int): Bitmap {
        val rank = ChessRanks.of(elo)
        val next = ChessRanks.next(elo)
        val bitmap = fresh()
        val canvas = android.graphics.Canvas(bitmap)
        paint(canvas) {
            inPanel {
                // A parede creme com a dobra clara, e as outras peças atrás, de papel, do peão ao rei.
                drawRect(Color(0xFFFFE9B8), Panel.topLeft, Panel.size)
                drawPath(shape(32f, 32f, 330f, 32f, 32f, 340f), Color(0xFFFFF4D9))
                drawPath(shape(688f, 90f, 688f, 400f, 470f, 400f), Color(0xFFF7D98F))
                listOf(1 to 96f, 3 to 212f, 4 to 508f, 2 to 624f).forEach { (id, x) ->
                    inset(x - 90f, 178f, W - x - 90f, H - 178f - 180f) { withTransform({ scale(1.8f, 1.8f, Offset.Zero) }) { ghostPiece(id, Color(0xFFEFC978)) } }
                }
                // O tabuleiro de frente: as linhas fogem para um ponto só e as fileiras encolhem para o fundo.
                val rows = floatArrayOf(300f, 322f, 352f, 394f, 452f)
                fun x(line: Int, y: Float): Float = W / 2f + (line - 4) * (y - 60f) * .29f
                for (r in 0 until 4) for (f in -2 until 10) {
                    val a = rows[r]; val b = rows[r + 1]
                    drawPath(shape(x(f, a), a, x(f + 1, a), a, x(f + 1, b) + .6f, b + .6f, x(f, b), b + .6f), if ((r + f + 20) % 2 == 0) Color(0xFFFFF4D9) else Color(0xFFAC8BD8))
                }
                drawRect(Color(0xFF4B2373).copy(alpha = .16f), Offset(32f, 300f), Size(656f, 5f))
                // A borda grossa do tabuleiro, onde fica o nome.
                drawRect(Color(0xFF8A5A33), Offset(32f, 452f), Size(656f, 68f))
                drawRect(Color(0xFFA9743F), Offset(32f, 452f), Size(328f, 68f))
                drawRect(Color(0xFFD9A565), Offset(32f, 452f), Size(656f, 7f))
                drawRect(Color(0xFF6B4223), Offset(32f, 511f), Size(656f, 9f))
                drawOval(Color(0xFF4B2373).copy(alpha = .28f), Offset(W / 2f - 130f, 392f), Size(290f, 34f))
            }
            trophyAt(W / 2f, 58f, 366f) { drawRankShield(rank, false) }
        }
        ChessCardPng.paper(canvas, rank.name.lowercase(), W / 2f, 463f, 44f, Gold, android.graphics.Color.parseColor("#4A2A12"), 600f)
        numbers(canvas, context, "elo $elo", false, ChessRanks.progress(elo), if (next == null) "Rank mais alto" else "Faltam ${next.minElo - elo} de Elo para ${next.name}")
        // Os sete ranks: os alcançados em cor e os outros apagados.
        val side = 84f
        val gap = (W - 7 * side) / 8f
        paint(canvas) { ChessRanks.all.forEachIndexed { i, item -> trophyAt(gap + side / 2f + i * (side + gap), 784f, side) { drawRankShield(item, elo < item.minElo) } } }
        ShareCardPng.drawBrand(canvas, context, (W - ShareCardPng.brandWidth(44f)) / 2f, H - 108f, 44f)
        return bitmap
    }

    /** O card da Olena pelo XP de todas as práticas. */
    fun renderOlena(context: Context, xp: Long): Bitmap {
        val tier = OlenaXpTiers.tier(xp)
        val goal = OlenaXpTiers.nextGoal(xp)
        val bitmap = fresh()
        val canvas = android.graphics.Canvas(bitmap)
        val glow = olenaGlow(tier)
        paint(canvas) {
            inPanel {
                drawRect(glow.first, Panel.topLeft, Panel.size)
                // Raios de papel saindo de trás da Olena.
                val c = Offset(W / 2f, 230f)
                for (i in 0 until 12) {
                    val a = Math.toRadians(i * 30.0 - 8.0); val b = Math.toRadians(i * 30.0 + 7.0)
                    drawPath(shape(c.x, c.y, c.x + kotlin.math.cos(a).toFloat() * 620f, c.y + kotlin.math.sin(a).toFloat() * 620f, c.x + kotlin.math.cos(b).toFloat() * 620f, c.y + kotlin.math.sin(b).toFloat() * 620f), glow.second)
                }
                listOf(Offset(104f, 112f) to 20f, Offset(612f, 96f) to 26f, Offset(148f, 300f) to 14f, Offset(590f, 292f) to 16f).forEach { (p, r) -> cardStar(p, r) }
                // A prateleira da estante.
                drawRect(Color(0xFFF8F0DE), Offset(32f, 414f), Size(656f, 30f))
                drawRect(Color.White.copy(alpha = .4f), Offset(32f, 414f), Size(328f, 30f))
                drawRect(Color(0xFFC9B797), Offset(32f, 444f), Size(656f, 76f))
                drawRect(Color(0xFFD9C9A8), Offset(32f, 444f), Size(328f, 76f))
                drawRect(Color(0xFFA8956F), Offset(32f, 510f), Size(656f, 10f))
                drawOval(Color(0xFF292432).copy(alpha = .18f), Offset(W / 2f - 110f, 412f), Size(250f, 22f))
            }
            trophyAt(W / 2f, 62f, 372f) { drawOlenaTier(tier) }
        }
        val name = if (tier == 0) "olena" else "olena de " + OlenaTierNames[tier - 1]
        ChessCardPng.paper(canvas, name, W / 2f, 455f, 46f, GoldDepth, android.graphics.Color.parseColor("#F8F0DE"), 610f)
        numbers(canvas, context, "$xp xp", true, OlenaXpTiers.progress(xp), if (goal == null) "Última Olena" else "Faltam ${goal - xp} de XP para a próxima")
        // As Olenas em volta da sua: as que já são suas em cor e as que vêm apagadas.
        val count = OlenaXpTiers.thresholds.size
        val from = (tier - 2).coerceIn(1, count - 4)
        val side = 104f
        val gap = (W - 5 * side) / 6f
        paint(canvas) { for (i in 0 until 5) trophyAt(gap + side / 2f + i * (side + gap), 774f, side) { drawOlenaTier(if (from + i <= tier) from + i else 0) } }
        ShareCardPng.drawBrand(canvas, context, (W - ShareCardPng.brandWidth(44f)) / 2f, H - 108f, 44f)
        return bitmap
    }
}
