package olenastudy.app.ui.plan

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.clickable
import olenastudy.app.ui.components.PaperButton
import olenastudy.app.ui.components.PaperButtonStyle
import olenastudy.app.domain.chess.Position
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import olenastudy.app.R
import olenastudy.app.domain.chess.ChessElo
import olenastudy.app.domain.chess.Game
import olenastudy.app.domain.chess.levelOfElo
import olenastudy.app.domain.chess.Move
import olenastudy.app.domain.chess.MoveReview
import olenastudy.app.domain.chess.positionsBefore
import olenastudy.app.domain.chess.reviewMove
import olenastudy.app.domain.chess.Outcome
import olenastudy.app.domain.chess.Piece
import olenastudy.app.domain.chess.Poliana
import olenastudy.app.domain.chess.PolianaLevel
import olenastudy.app.domain.chess.Sq
import olenastudy.app.domain.chess.san
import olenastudy.app.domain.plan.PlanStep
import olenastudy.app.domain.plan.planXp
import olenastudy.app.sound.CuePlayer
import olenastudy.app.sound.ChessSounds
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.screens.PaperLine
import olenastudy.app.ui.screens.profileAction
import kotlin.math.abs
import kotlin.math.sin

// O tabuleiro é papel recortado em roxo e amarelo, como o resto do app: casas claras lavanda, casas escuras violeta, moldura funda.
private val FrameColor = Color(0xFF4C1D95)
private val Gold = Color(0xFFFFC928)
private val GoldDeep = Color(0xFF7A4B00)
private const val LETTERS = "abcdefghijklmnopqrstuvwxyzáéíóúâêôãõç0123456789 :,/+-=#"

/** Os pontos de cada resultado: ganhar rende a nota cheia, empatar ainda passa e perder pede outra partida. */
internal fun chessAccuracy(outcome: Outcome, resigned: Boolean): Int = when {
    resigned -> 40
    outcome is Outcome.Checkmate -> if (outcome.whiteWins) 100 else 50
    else -> 75
}

private val StartCount = mapOf(Piece.QUEEN to 1, Piece.ROOK to 2, Piece.BISHOP to 2, Piece.KNIGHT to 2, Piece.PAWN to 8)
private val Worth = mapOf(Piece.PAWN to 1, Piece.KNIGHT to 3, Piece.BISHOP to 3, Piece.ROOK to 5, Piece.QUEEN to 9)

/** As peças de uma cor que já saíram do tabuleiro, da mais valiosa para a menos. */
internal fun lostPieces(board: IntArray, white: Boolean): List<Int> {
    val sign = if (white) 1 else -1
    return StartCount.flatMap { (type, start) ->
        val missing = (start - board.count { it == type * sign }).coerceAtLeast(0)
        List(missing) { type * sign }
    }
}

private fun material(board: IntArray, white: Boolean): Int = board.sumOf { piece ->
    if ((piece > 0) == white && piece != 0) Worth[abs(piece)] ?: 0 else 0
}

/** Letras de papel quando todos os sinais existem no alfabeto recortado; senão, texto pesado. */
@Composable
internal fun Lettering(text: String, face: Color, depth: Color, height: Dp, modifier: Modifier = Modifier, alignment: Alignment = Alignment.CenterStart) {
    val low = text.lowercase()
    if (low.all { it in LETTERS }) PaperLine(low, face, depth, height, modifier, alignment)
    else Text(text, modifier, color = face, fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = (height.value * .8f).sp)
}

/**
 * O som do lance, no mesmo ritmo da animação que começa logo depois. A síntese da primeira vez é feita fora da tela principal, então
 * esta função só volta quando o som já está tocando. Com [reduce] a peça não viaja, então soa só o pouso.
 */
internal suspend fun playMoveSound(player: CuePlayer?, board: IntArray, move: Move, dropped: Boolean = false, reduce: Boolean = false) {
    if (player == null) return
    val plan = planMove(board, move)
    val tempo = tempoOf(plan, dropped || reduce)
    val victim = abs(plan.victim)
    val key = "chess-${tempo.type}-${tempo.squares}-$victim-${tempo.dropped}-${tempo.castle}"
    val render = { if (victim > 0) ChessSounds.capture(tempo, victim) else ChessSounds.move(tempo) }
    withContext(Dispatchers.Default) { player.prepare(key, render) }
    player.play(key, render)
}

/** Os sons que respondem ao dedo na hora, prontos antes do primeiro toque. */
@Composable
internal fun PrepareBoardSounds(player: CuePlayer?) {
    LaunchedEffect(player, player?.ready) {
        if (player?.ready == true) withContext(Dispatchers.Default) {
            for (type in 1..6) { for (step in 0 until ChessSounds.CATCHES) player.prepare("chess-catch-$type-$step") { ChessSounds.catch(type, step) }; player.prepare("chess-back-$type") { ChessSounds.back(type) } }
            player.prepare("chess-blocked", ChessSounds::blocked)
            player.prepare("chess-check", ChessSounds::check)
            player.prepare("chess-victory", ChessSounds::victory)
            player.prepare("chess-defeat", ChessSounds::defeat)
            player.prepare("chess-draw", ChessSounds::draw)
        }
    }
}

/** A peça na mão entrando numa casa possível: [step] é quantas ela já visitou. */
internal fun playCatch(player: CuePlayer?, piece: Int, step: Int) {
    val type = abs(piece).coerceIn(1, 6)
    val n = step % ChessSounds.CATCHES
    player?.play("chess-catch-$type-$n") { ChessSounds.catch(type, n) }
}

/** A peça solta fora de lugar, voltando para casa. */
internal fun playBack(player: CuePlayer?, piece: Int) {
    val type = abs(piece).coerceIn(1, 6)
    player?.play("chess-back-$type") { ChessSounds.back(type) }
}

/** Botão do pé do tabuleiro: só o ícone original, sem placa e sem texto, com área de toque de 52 dp. */
@Composable
private fun ActionButton(kind: ActionKind, label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(52.dp).alpha(if (enabled) 1f else .35f).profileAction(enabled = enabled, onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { PaperActionIcon(kind, 46.dp) }
}

/** As peças que cada lado já tirou do outro, uma sobre a outra, e a vantagem de material quando existe. Passa de oito, vira duas fileiras. */
@Composable
internal fun CapturedStrip(pieces: List<Int>, lead: Int, modifier: Modifier = Modifier, horizontal: Alignment.Horizontal = Alignment.Start) {
    val colors = OlenaTheme.colors
    Column(modifier, horizontalAlignment = horizontal, verticalArrangement = Arrangement.spacedBy((-6).dp)) {
        val rows = if (pieces.size > 8) pieces.take(16).chunked(8) else listOf(pieces)
        rows.forEachIndexed { index, row ->
            Row(Modifier.height(42.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy((-16).dp)) {
                row.forEach { PieceArt(it, 40.dp) }
                if (lead > 0 && index == rows.lastIndex) {
                    val text = "+$lead"
                    Lettering(text, colors.text, colors.muted.copy(alpha = .35f), 18.dp, Modifier.padding(start = 20.dp).width((text.length * 11 + 4).dp))
                }
            }
        }
    }
}

/** A Olena saindo de trás do tabuleiro: só a parte de cima aparece, ela sobe ao entrar, respira e reage ao jogo. */
@Composable
internal fun OlenaPeek(mood: OlenaMood, modifier: Modifier = Modifier) {
    val reduce = LocalReduceMotion.current
    val rise = remember { Animatable(if (reduce) 0f else 1f) }
    val hop = remember { Animatable(0f) }
    LaunchedEffect(Unit) { if (reduce) rise.snapTo(0f) else rise.animateTo(0f, spring(dampingRatio = .55f, stiffness = 180f)) }
    LaunchedEffect(mood) {
        if (!reduce && (mood == OlenaMood.Angry || mood == OlenaMood.Happy)) {
            hop.animateTo(-1f, tween(110))
            hop.animateTo(0f, spring(dampingRatio = .35f, stiffness = 380f))
        }
    }
    val drop = 0f
    val tilt by animateFloatAsState(when (mood) { OlenaMood.Thinking -> 6f; OlenaMood.Pleading -> -5f; OlenaMood.Angry -> 3f; else -> 0f }, tween(if (reduce) 0 else 400), label = "olena-inclina")
    val breath = rememberInfiniteTransition(label = "olena-respira").animateFloat(0f, (2 * Math.PI).toFloat(), infiniteRepeatable(tween(3200, easing = LinearEasing)), label = "respira")
    Box(modifier.clipToBounds(), contentAlignment = Alignment.BottomStart) {
        Image(
            painterResource(R.drawable.olena_board_peek), null,
            Modifier.requiredWidth(160.dp).offset(x = 0.dp, y = 30.dp).graphicsLayer {
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(.5f, 1f)
                translationY = (rise.value * 160.dp.toPx() * .9f) + drop * 40.dp.toPx() + hop.value * 18.dp.toPx() + (if (reduce) 0f else sin(breath.value) * 2.5.dp.toPx())
                rotationZ = tilt + (if (reduce) 0f else sin(breath.value * .5f) * 1.2f)
                scaleY = 1f + (if (reduce) 0f else sin(breath.value) * .008f)
            },
        )
    }
}

/** O relógio de um lado: a peça-rei, o tempo em letras de papel e o cartão aceso só enquanto é a vez dele. */
@Composable
internal fun ClockChip(ms: Long, king: Int, active: Boolean, tone: Color, idle: Color, rival: String = "da Olena", icon: Boolean = true) {
    val low = active && ms < 30_000
    val plate = when { low -> Color(0xFFE23D55); active -> tone; else -> idle }
    val ink = inkOn(plate)
    val seconds = ((ms.coerceAtLeast(0) + 999) / 1000).toInt()
    val text = "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
    Row(
        Modifier.height(44.dp).paperPlate(plate).padding(horizontal = 12.dp, vertical = 2.dp).semantics(mergeDescendants = true) { contentDescription = "Tempo ${if (king > 0) "seu" else rival}: ${seconds / 60} minutos e ${seconds % 60} segundos${if (active) ", correndo" else ""}" },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon) PaperActionIcon(if (king > 0) ActionKind.ClockYou else ActionKind.ClockOlena, 30.dp)
        Lettering(text, ink, ink.copy(alpha = .3f), 22.dp, Modifier.width(66.dp), Alignment.Center)
    }
}

/** O aviso de vez no meio do tabuleiro: surge em amarelo e some logo em seguida; os avisos de fim de jogo ficam. */
@Composable
internal fun TurnFlash(text: String, persistent: Boolean, key: Any, enabled: Boolean, modifier: Modifier = Modifier) {
    val reduce = LocalReduceMotion.current
    val shown = remember { Animatable(0f) }
    LaunchedEffect(key, enabled) {
        shown.snapTo(0f)
        if (!enabled) return@LaunchedEffect
        shown.animateTo(1f, tween(if (reduce) 80 else 220))
        if (!persistent) {
            delay(if (reduce) 700 else 750)
            shown.animateTo(0f, tween(if (reduce) 80 else 420))
        }
    }
    Box(
        modifier.fillMaxWidth().graphicsLayer { alpha = shown.value; val k = .84f + .16f * shown.value; scaleX = k; scaleY = k }.semantics { liveRegion = LiveRegionMode.Polite },
        contentAlignment = Alignment.Center,
    ) { Lettering(text, Color(0xFFFACC15), Color(0xFF4B2373), 56.dp, Modifier.fillMaxWidth().padding(horizontal = 24.dp), Alignment.Center) }
}

/** O que valia mais: os piores lances seus da partida, cada um com o lance melhor que a conta achou no lugar. */
@Composable
private fun MissedMoves(notation: List<String>, reviews: List<MoveReview?>, missed: List<Int>, card: Color) {
    missed.forEach { i ->
        val review = reviews.getOrNull(i) ?: return@forEach
        val played = notation[i]
        Row(
            Modifier.fillMaxWidth().paperPlate(card).padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 12.dp)
                .semantics(mergeDescendants = true) { contentDescription = "Lance ${i / 2 + 1}: você jogou $played, que foi ruim. O melhor era ${review.bestText}." },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Lettering((i / 2 + 1).toString(), inkOn(card).copy(alpha = .8f), inkOn(card).copy(alpha = .2f), 18.dp, Modifier.width(((i / 2 + 1).toString().length * 10 + 2).dp))
            PieceArt(pieceOfNotation(played), 28.dp)
            Lettering(played, inkOn(card), inkOn(card).copy(alpha = .25f), 20.dp, Modifier.width((played.length * 11 + 2).dp))
            QualityMark(false, 18.dp)
            Spacer(Modifier.weight(1f))
            Image(painterResource(R.drawable.art_arrow_next), null, Modifier.size(20.dp))
            PieceArt(pieceOfNotation(review.bestText), 28.dp)
            Lettering(review.bestText, inkOn(card), inkOn(card).copy(alpha = .25f), 20.dp, Modifier.width((review.bestText.length * 11 + 2).dp))
            QualityMark(true, 18.dp)
        }
    }
}

/** A janela do fim da partida, no meio da tela: resultado, os lances que valiam mais e a escolha entre rever ou ver o resultado. */
@Composable
internal fun EndModal(title: String, win: Boolean, line: String, analysing: Boolean, missed: List<Int>, notation: List<String>, reviews: List<MoveReview?>, onReplay: () -> Unit, onResult: () -> Unit, friend: Boolean = false, onAgain: () -> Unit = {}, onLeave: () -> Unit = {}, reward: String? = null, onShare: () -> Unit = {}, shareLabel: String = "Compartilhar com a Olena", tally: (@Composable () -> Unit)? = null, draw: DrawReason? = null, board: IntArray? = null) {
    val colors = OlenaTheme.colors
    val card = if (colors.isDark) Color(0xFF26222F) else Color(0xFFFFF9EF)
    val row = if (colors.isDark) Color(0xFF332C44) else Color.White
    Box(Modifier.fillMaxSize().background(Color(0xB30F0A1A)).clickable(enabled = false) {}, contentAlignment = Alignment.Center) {
        Column(
            Modifier.padding(horizontal = 18.dp).fillMaxWidth().heightIn(max = 620.dp).paperPlate(card).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 20.dp).verticalScroll(rememberScrollState())
                .semantics { liveRegion = LiveRegionMode.Polite },
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Lettering(title, if (win) Color(0xFFFACC15) else VioletSide, if (win) Color(0xFF4B2373) else Color(0xFF51259B), 44.dp, Modifier.fillMaxWidth(), Alignment.Center)
            Text(line, color = inkOn(card), fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, lineHeight = 21.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            if (draw != null) DrawReasonCard(draw, board)
            tally?.invoke()
            PaperButton(shareLabel, onShare, Modifier.fillMaxWidth(), style = PaperButtonStyle.Quiet, leading = { Image(painterResource(R.drawable.art_friends_share_dark), null, Modifier.size(24.dp)) })
            if (friend) {
                PaperButton("Jogar de novo", onAgain, Modifier.fillMaxWidth(), style = PaperButtonStyle.Accent)
                PaperButton("Voltar à ilha", onLeave, Modifier.fillMaxWidth(), style = PaperButtonStyle.Quiet)
                return@Column
            }
            when {
                analysing -> Text("Analisando os seus lances...", color = colors.muted, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                missed.isEmpty() -> Lettering("você jogou bem", colors.text, colors.muted.copy(alpha = .35f), 24.dp, Modifier.fillMaxWidth(), Alignment.Center)
                else -> {
                    Lettering("lances que valiam mais", colors.text, colors.muted.copy(alpha = .35f), 22.dp, Modifier.fillMaxWidth(), Alignment.Center)
                    MissedMoves(notation, reviews, missed, row)
                }
            }
            if (!analysing && missed.isNotEmpty()) PaperButton("Rever no tabuleiro", onReplay, Modifier.fillMaxWidth(), style = PaperButtonStyle.Accent)
            PaperButton("Ver o resultado", onResult, Modifier.fillMaxWidth(), style = if (missed.isEmpty() || analysing) PaperButtonStyle.Accent else PaperButtonStyle.Quiet)
        }
    }
}

// --- a abertura: peças grandes boiam pela tela, uma a uma, e somem; aí a partida começa.

private class Flier(val piece: Int, val x: Float, val y: Float, val size: Int, val rot: Float, val delay: Float, val spin: Float)

private val Fliers = listOf(
    Flier(Piece.KNIGHT, .20f, .16f, 190, -18f, .00f, 6f),
    Flier(-Piece.ROOK, .80f, .12f, 170, 14f, .04f, -5f),
    Flier(Piece.QUEEN, .52f, .31f, 240, 6f, .08f, 4f),
    Flier(-Piece.BISHOP, .15f, .47f, 170, -10f, .12f, -6f),
    Flier(Piece.PAWN, .86f, .43f, 130, 20f, .16f, 7f),
    Flier(-Piece.KING, .48f, .62f, 250, -6f, .20f, -3f),
    Flier(-Piece.KNIGHT, .84f, .72f, 190, 12f, .24f, 5f),
    Flier(-Piece.PAWN, .18f, .76f, 140, -22f, .28f, -7f),
    Flier(Piece.ROOK, .62f, .90f, 170, 8f, .32f, 4f),
    Flier(Piece.BISHOP, .30f, .94f, 150, -14f, .36f, -4f),
    Flier(Piece.KING, .90f, .93f, 130, 16f, .40f, 6f),
)

private fun smooth(x: Float): Float { val c = x.coerceIn(0f, 1f); return c * c * (3f - 2f * c) }
private fun backOut(x: Float): Float { val c = x.coerceIn(0f, 1f) - 1f; return 1f + 2.4f * c * c * c + 1.4f * c * c }

@Composable
private fun ChessIntro(onDone: () -> Unit) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(3300, easing = LinearEasing))
        onDone()
    }
    IntroScene({ progress.value }, Modifier.pointerInput(Unit) { detectTapGestures { onDone() } })
}

/** Os quadros da abertura, de 0 a 1: as peças entram uma a uma com um pulinho, boiam e depois somem junto com o fundo. */
@Composable
internal fun IntroScene(progress: () -> Float, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxSize().graphicsLayer { alpha = 1f - smooth((progress() - .6f) / .38f) }) {
        val w = maxWidth
        val h = maxHeight
        Canvas(Modifier.fillMaxSize()) {
            drawRect(FrameColor)
            drawPath(Path().apply { moveTo(0f, 0f); lineTo(size.width * .8f, 0f); lineTo(0f, size.height * .46f); close() }, Color(0xFF5B28B0))
            drawPath(Path().apply { moveTo(size.width, size.height * .18f); lineTo(size.width, size.height * .8f); lineTo(size.width * .24f, size.height); lineTo(size.width * .5f, size.height * .6f); close() }, Color(0xFF3B1480))
            drawPath(Path().apply { moveTo(0f, size.height); lineTo(0f, size.height * .72f); lineTo(size.width * .36f, size.height); close() }, Color(0xFF6D28D9))
            drawPath(Path().apply { moveTo(size.width, 0f); lineTo(size.width * .74f, 0f); lineTo(size.width, size.height * .12f); close() }, Gold)
        }
        Fliers.forEachIndexed { index, flier ->
            Box(
                Modifier.offset(w * flier.x - (flier.size / 2).dp, h * flier.y - (flier.size / 2).dp).size(flier.size.dp).graphicsLayer {
                    val p = progress()
                    val enter = backOut((p - flier.delay * .6f) / .22f)
                    val leave = smooth((p - (.56f + flier.delay * .28f)) / .3f)
                    val scale = (enter * (1f - leave)).coerceAtLeast(0f)
                    scaleX = scale; scaleY = scale
                    alpha = (1f - leave).coerceIn(0f, 1f)
                    translationY = (sin(p * 7f + index) * 10f - leave * 90f) * density
                    rotationZ = flier.rot + flier.spin * p * 6f + leave * flier.spin * 5f
                },
            ) { PieceArt(flier.piece, flier.size.dp) }
        }
    }
}

/**
 * A partida de xadrez do plano: o aluno joga com as peças amarelas contra a Olena, que joga com as violeta e pensa no aparelho,
 * sem internet e sem IA. Toque numa peça e depois na casa de destino; os lances legais aparecem marcados.
 */
@Composable
internal fun ChessScreen(
    topic: String, player: CuePlayer?, onClose: () -> Unit, onFinished: (xp: Int) -> Unit, onRetry: () -> Unit, earned: Boolean = false,
    initial: Game = Game(), forcedElo: Int? = null, friend: Boolean = false,
    onRecord: ((result: Int, moves: List<Move>, board: IntArray) -> ChessGameRecord?)? = null,
) {
    val colors = OlenaTheme.colors
    val reduce = LocalReduceMotion.current
    val scope = rememberCoroutineScope()
    val game = remember { initial }
    var tick by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    val engineElo = remember { forcedElo ?: ChessIslandStore(context).elo }
    val level = remember { levelOfElo(engineElo) }
    val style = remember { olenastudy.app.domain.chess.OlenaStyle.forElo(engineElo) }
    var confirming by remember { mutableStateOf(false) }
    var resignWhite by remember { mutableStateOf(false) }
    var record by remember { mutableStateOf<ChessGameRecord?>(null) }
    var sharing by remember { mutableIntStateOf(0) }
    val ownAvatar = olenastudy.app.ui.components.LocalOwnAvatar.current ?: olenastudy.app.domain.profile.AvatarComposition.Default
    val shareUsername = rememberChessUsername()
    val shareLook = olenastudy.app.ui.screens.LocalProfileLook.current
    var recorded by remember { mutableStateOf(false) }
    var picked by remember { mutableIntStateOf(-1) }
    var hint by remember { mutableStateOf<Move?>(null) }
    var thinking by remember { mutableStateOf(false) }
    var promoting by remember { mutableStateOf<List<Move>?>(null) }
    var resigned by remember { mutableStateOf(false) }
    var said by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<PlanResult?>(null) }
    var flagged by remember { mutableIntStateOf(0) }
    var hintUsed by remember { mutableStateOf(false) }
    var whiteMs by remember { mutableLongStateOf(600_000L) }
    var blackMs by remember { mutableLongStateOf(600_000L) }
    val reviews = remember { mutableStateListOf<MoveReview?>() }
    var intro by remember { mutableStateOf(initial.moves.isEmpty() && !reduce) }
    var reaction by remember { mutableStateOf<OlenaMood?>(null) }
    var sleepy by remember { mutableStateOf(false) }
    var seenBlackLost by remember { mutableIntStateOf(0) }
    var seenWhiteLost by remember { mutableIntStateOf(0) }
    val motion = remember { BoardMotion(scope) }
    PrepareBoardSounds(player)
    var moving by remember { mutableStateOf(false) }
    var reviewIdx by remember { mutableIntStateOf(-1) }
    var ghost by remember { mutableStateOf<Position?>(null) }
    var ghostLast by remember { mutableStateOf<Move?>(null) }
    var ghostHint by remember { mutableStateOf<Move?>(null) }
    val started = remember { System.currentTimeMillis() }

    val position = remember(tick) { game.position }
    val outcome = remember(tick, resigned) { game.outcome() }
    val over = outcome != Outcome.Playing || resigned || flagged != 0
    val legal = remember(tick) { game.legalMoves() }
    val targets = remember(tick, picked) { legal.filter { it.from == picked }.map { it.to }.toSet() }
    val last = remember(tick) { game.moves.lastOrNull() }
    val checkSquare = remember(tick) { if (position.inCheck()) position.kingSquare(position.whiteToMove) else -1 }
    val lostWhite = remember(tick) { lostPieces(position.board, white = true) }
    val lostBlack = remember(tick) { lostPieces(position.board, white = false) }
    val whiteLead = remember(tick) { material(position.board, true) - material(position.board, false) }

    // Quando a partida acaba, ela entra no histórico do aparelho e o Elo é atualizado (só contra a Olena).
    LaunchedEffect(over) {
        if (over && !recorded && game.moves.isNotEmpty()) {
            recorded = true
            val result = when {
                flagged == -1 || (outcome as? Outcome.Checkmate)?.whiteWins == true -> 1
                flagged == 1 || resigned || outcome is Outcome.Checkmate -> -1
                else -> 0
            }
            record = onRecord?.invoke(result, game.moves.toList(), position.board.copyOf())
            // O som do fim da partida: vitória, derrota e empate têm cada um o seu. Entre amigos, qualquer vitória é vitória.
            val won = friend && result != 0 || result > 0
            if (won) player?.play("chess-victory", ChessSounds::victory) else if (result < 0) player?.play("chess-defeat", ChessSounds::defeat) else player?.play("chess-draw", ChessSounds::draw)
        }
    }

    // Sair no meio da partida é desistir: antes, a pessoa confirma.
    fun askLeave() { if (over || result != null || game.moves.isEmpty()) onClose() else confirming = true }
    BackHandler(onBack = ::askLeave)

    // A vez da Olena: ela pensa fora da tela principal e joga.
    LaunchedEffect(tick, resigned, intro, flagged) {
        if (!friend && !intro && !position.whiteToMove && outcome == Outcome.Playing && !resigned && flagged == 0) {
            thinking = true
            try {
                delay(500)
                val played = game.moves.toList()
                val seen = game.visited()
                val move = withContext(Dispatchers.Default) { Poliana.chooseForElo(position, ChessElo.olenaRating(engineElo), style = style, history = played, visited = seen) }
                if (move != null) {
                    moving = true
                    val before = position.board.copyOf()
                    playMoveSound(player, before, move, reduce = reduce)
                    motion.animate(before, move, reduce)
                    if (game.play(move)) {
                        said = null
                        tick++
                    }
                }
            } finally {
                moving = false
                thinking = false
            }
        }
    }

    // O relógio: dez minutos para cada lado, descontando só de quem está na vez.
    LaunchedEffect(intro, over) {
        if (intro || over) return@LaunchedEffect
        var before = System.nanoTime() / 1_000_000
        while (true) {
            delay(200)
            val now = System.nanoTime() / 1_000_000
            val spent = now - before
            before = now
            if (game.position.whiteToMove) whiteMs -= spent else blackMs -= spent
            if (whiteMs <= 0) { whiteMs = 0; flagged = 1; break }
            if (blackMs <= 0) { blackMs = 0; flagged = -1; break }
        }
    }

    // Cada lance recebe uma nota (bom ou ruim) feita no aparelho, em segundo plano.
    LaunchedEffect(tick) {
        if (friend) return@LaunchedEffect
        val moves = game.moves.toList()
        while (reviews.size > moves.size) reviews.removeAt(reviews.lastIndex)
        val from = reviews.size
        if (from < moves.size) {
            val fresh = withContext(Dispatchers.Default) {
                val before = positionsBefore(moves)
                (from until moves.size).map { reviewMove(before[it], moves[it]) }
            }
            if (reviews.size == from) reviews.addAll(fresh)
        }
    }

    // As reações dela aos lances: brava quando perde uma peça, contente quando ganha uma, pedindo calma no xeque.
    LaunchedEffect(tick) {
        val black = lostBlack.size
        val white = lostWhite.size
        val event = when {
            game.moves.isEmpty() || outcome != Outcome.Playing -> null
            black > seenBlackLost -> OlenaMood.Angry
            white > seenWhiteLost -> OlenaMood.Happy
            position.inCheck() && !position.whiteToMove -> OlenaMood.Pleading
            position.inCheck() -> OlenaMood.Happy
            else -> null
        }
        seenBlackLost = black
        seenWhiteLost = white
        reaction = event
        if (position.inCheck() && outcome == Outcome.Playing && game.moves.isNotEmpty()) player?.play("chess-check", ChessSounds::check)
        if (event != null) { delay(2000); reaction = null }
    }

    // Se o aluno demora a jogar, ela cochila.
    LaunchedEffect(tick, thinking, over, intro) {
        sleepy = false
        if (!over && !thinking && !intro && position.whiteToMove) { delay(25_000); sleepy = true }
    }

    val missed = remember(tick, reviews.size, flagged, resigned) {
        game.moves.indices.filter { it % 2 == 0 && reviews.getOrNull(it)?.good == false }.sortedByDescending { reviews[it]?.loss ?: 0 }.take(4).sorted()
    }
    val analysing = reviews.size < game.moves.size

    // A revisão no tabuleiro: volta à posição, joga o lance dado, volta de novo e joga o melhor, explicando.
    LaunchedEffect(reviewIdx) {
        if (reviewIdx < 0) return@LaunchedEffect
        val i = missed.getOrNull(reviewIdx) ?: return@LaunchedEffect
        val r = reviews.getOrNull(i) ?: return@LaunchedEffect
        val played = game.moves[i]
        val before = positionsBefore(game.moves.toList())[i]
        motion.cancel()
        ghost = before; ghostLast = null; ghostHint = null
        said = "Lance ${i / 2 + 1}: aqui você jogou ${game.notation[i]}."
        delay(1100)
        playMoveSound(player, before.board.copyOf(), played, reduce = reduce)
        motion.animate(before.board.copyOf(), played, reduce)
        ghost = before.make(played); ghostLast = played
        said = if (r.loss >= 9000) "${game.notation[i]} deixou escapar a chance de ganhar a partida." else "${game.notation[i]} custou cerca de ${(r.loss / 100).coerceAtLeast(1)} ponto(s) de vantagem."
        delay(2400)
        ghost = before; ghostLast = null; ghostHint = r.best
        said = "O melhor era ${r.bestText}. Olhe a seta."
        delay(2000)
        ghostHint = null
        playMoveSound(player, before.board.copyOf(), r.best, reduce = reduce)
        motion.animate(before.board.copyOf(), r.best, reduce)
        val after = before.make(r.best)
        ghost = after; ghostLast = r.best
        said = when {
            after.outcome() is Outcome.Checkmate -> "Xeque-mate! ${r.bestText} ganhava na hora."
            r.best.promotion != 0 -> "${r.bestText}: o peão virava dama e você ficava com a vantagem."
            else -> "Com ${r.bestText} você ficava bem melhor. É assim que se aprende!"
        }
    }

    fun play(move: Move, release: Offset? = null) {
        if (moving || motion.busy) return
        moving = true
        val before = position.board.copyOf()
        picked = -1; hint = null; promoting = null; said = null
        scope.launch {
            playMoveSound(player, before, move, dropped = release != null, reduce = reduce)
            motion.animate(before, move, reduce, release)
            if (game.play(move)) {
                tick++
            }
            moving = false
        }
    }

    // De quem é a vez: contra a Olena só as amarelas; entre amigos, as peças do lado que joga.
    fun mine(square: Int): Boolean = position.pieceAt(square).let { it != 0 && (it > 0) == position.whiteToMove }

    fun canGrab(square: Int): Boolean =
        !over && !thinking && !intro && !moving && (friend || position.whiteToMove) && promoting == null && mine(square) && legal.any { it.from == square }

    fun grab(square: Int) {
        if (!canGrab(square)) return
        picked = square
    }

    fun drop(from: Int, to: Int, release: Offset) {
        val chosen = legal.filter { it.from == from && it.to == to }
        when {
            chosen.isEmpty() -> scope.launch { motion.returnDrag(reduce) }
            chosen.size > 1 -> { motion.drag = null; promoting = chosen }
            else -> play(chosen.first(), release)
        }
    }

    fun click(square: Int) {
        if (over || thinking || intro || moving || !(friend || position.whiteToMove) || promoting != null) return
        val piece = position.pieceAt(square)
        if (picked >= 0) {
            val chosen = legal.filter { it.from == picked && it.to == square }
            if (chosen.isNotEmpty()) {
                if (chosen.size > 1) { promoting = chosen } else play(chosen.first())
                return
            }
        }
        when {
            mine(square) && legal.any { it.from == square } -> { picked = if (picked == square) -1 else square }
            mine(square) -> { picked = -1; said = if (friend) "Essa peça não tem lance agora." else stuckLine(tick); if (!reduce) motion.refuse(square); player?.play("chess-blocked", ChessSounds::blocked) }
            else -> picked = -1
        }
    }

    fun finish() {
        reviewIdx = -1; ghost = null
        val won = (outcome as? Outcome.Checkmate)?.whiteWins == true || flagged == -1
        if (won && !resigned) ChessProgress.addWin(context)
        val accuracy = when (flagged) { -1 -> 100; 1 -> 40; else -> chessAccuracy(outcome, resigned) }
        val mine = game.moves.indices.count { it % 2 == 0 }
        result = PlanResult(PlanStep.Write, topic, accuracy, mine, ((System.currentTimeMillis() - started) / 1000).toInt(), planXp(PlanStep.Write, accuracy), earned, "LANCES", stepLabel = "Partida")
    }

    val mood = when {
        friend -> if (over) OlenaMood.Happy else OlenaMood.Calm
        flagged == -1 -> OlenaMood.Sad
        flagged == 1 -> OlenaMood.Happy
        over && (outcome as? Outcome.Checkmate)?.whiteWins == true -> OlenaMood.Sad
        over && outcome is Outcome.Checkmate -> OlenaMood.Happy
        resigned -> OlenaMood.Happy
        over -> OlenaMood.Sleepy
        reaction != null -> reaction!!
        thinking -> OlenaMood.Thinking
        sleepy -> OlenaMood.Sleepy
        else -> OlenaMood.Calm
    }
    val before = remember(tick) { positionsBefore(game.moves.toList()) }
    val captured = remember(tick) {
        val move = game.moves.lastOrNull()
        if (move == null || before.isEmpty()) 0 else abs(planMove(before.last().board, move).victim)
    }
    val lastSan = game.notation.lastOrNull()
    val talk = TalkInput(
        moves = game.moves.size, lastSan = lastSan, lastByPlayer = game.moves.size % 2 == 1, captured = captured,
        castled = lastSan?.startsWith("O-O") == true, promoted = lastSan?.contains("=") == true, inCheck = position.inCheck(),
        whiteToMove = position.whiteToMove, lead = whiteLead, level = level, lastGood = reviews.getOrNull(game.moves.lastIndex)?.good,
        thinking = thinking, sleepy = sleepy, whiteMs = whiteMs, blackMs = blackMs, pieces = position.board.count { it != 0 },
        playerLoss = reviews.getOrNull(game.moves.lastIndex.let { if (it % 2 == 0) it else it - 1 })?.loss,
        recapture = captured != 0 && before.size >= 2 && game.moves.toList().takeLast(2).let { (a, b) -> a.to == b.to && planMove(before[before.lastIndex - 1].board, a).victim != 0 },
    )
    val endKind = when {
        flagged == 1 -> "timeLoss"
        flagged == -1 -> "timeWin"
        resigned -> "resign"
        outcome is Outcome.Checkmate -> if (outcome.whiteWins) "win" else "loss"
        outcome is Outcome.Stalemate -> "stalemate"
        outcome is Outcome.Repetition -> "repetition"
        outcome is Outcome.Insufficient -> "insufficient"
        outcome is Outcome.FiftyMoves -> "fifty"
        else -> ""
    }
    val friendLine = when {
        flagged == 1 -> "O tempo do amarelo acabou. O roxo ganhou!"
        flagged == -1 -> "O tempo do roxo acabou. O amarelo ganhou!"
        resigned -> if (resignWhite) "O amarelo desistiu. O roxo ganhou!" else "O roxo desistiu. O amarelo ganhou!"
        outcome is Outcome.Checkmate -> if (outcome.whiteWins) "Xeque-mate! O amarelo ganhou." else "Xeque-mate! O roxo ganhou."
        outcome != Outcome.Playing -> "Ninguém ganhou desta vez."
        position.inCheck() -> if (position.whiteToMove) "Xeque no rei amarelo!" else "Xeque no rei roxo!"
        game.moves.isEmpty() -> "Passem o celular a cada lance. O amarelo começa."
        position.whiteToMove -> "Vez do amarelo. Passe o celular."
        else -> "Vez do roxo. Passe o celular."
    }
    // Ela diz o nome da abertura uma vez, no lance em que a partida entra nela.
    val opening = remember(tick) {
        val moves = game.moves.toList()
        val name = if (moves.size in 3..16) olenastudy.app.domain.chess.Openings.nameOf(moves) else null
        name?.takeIf { it != olenastudy.app.domain.chess.Openings.nameOf(moves.dropLast(1)) }?.let { openingLine(it, tick + engineElo) }
    }
    val line = if (friend) (said ?: friendLine) else said ?: if (endKind.isNotEmpty()) chessEndLine(endKind, tick + engineElo) else opening ?: styleLine(style, talk, tick + engineElo) ?: chessLine(talk, tick + engineElo)

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().background(colors.page).statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(48.dp).profileAction(onClick = ::askLeave).semantics { contentDescription = "Fechar" }, contentAlignment = Alignment.Center) {
                    Image(painterResource(R.drawable.art_close), null, Modifier.size(30.dp))
                }
                Spacer(Modifier.weight(1f))
                if (!over && result == null) Box(Modifier.size(48.dp).profileAction(onClick = ::askLeave).semantics { contentDescription = "Desistir da partida" }, contentAlignment = Alignment.Center) {
                    PaperActionIcon(ActionKind.Resign, 36.dp)
                }
            }
            val done = result
            if (done != null) {
                ResultView(done, player, onRetry) { onFinished(done.xp) }
                return@Column
            }
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val bubble = if (colors.isDark) Color(0xFF26222F) else Color.White
                val idle = if (colors.isDark) Color(0xFF332C44) else Color(0xFFEFE7FB)
                val banner = if (friend) when {
                    flagged != 0 -> "tempo esgotado"
                    outcome is Outcome.Checkmate -> "xeque mate"
                    resigned -> "fim de jogo"
                    over -> "empate"
                    position.inCheck() -> "xeque"
                    position.whiteToMove -> "vez do amarelo"
                    else -> "vez do roxo"
                } else when {
                    flagged == -1 -> "você venceu"
                    flagged == 1 -> "tempo esgotado"
                    outcome is Outcome.Checkmate && outcome.whiteWins -> "você venceu"
                    outcome is Outcome.Checkmate -> "xeque mate"
                    resigned -> "fim de jogo"
                    over -> "empate"
                    position.inCheck() -> "xeque"
                    !position.whiteToMove -> "vez da olena"
                    else -> "sua vez"
                }
                val olenaCrowded = lostWhite.size > 3
                val playerCrowded = lostBlack.size > 7
                val reviewing = reviewIdx >= 0
                Row(Modifier.fillMaxWidth().height(if (olenaCrowded) (if (lostWhite.size > 8) 232.dp else 190.dp) else 150.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OlenaPeek(mood, Modifier.width(160.dp).fillMaxHeight().offset(y = 12.dp))
                    Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                        Box(Modifier.fillMaxWidth().speechBubble(bubble).padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 12.dp).semantics { contentDescription = "Olena diz: $line" }) {
                            Text(line, color = inkOn(bubble), fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, lineHeight = 19.sp)
                        }
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            // Muitas capturas não cabem ao lado do relógio: sobem para cima dele.
                            if (olenaCrowded) CapturedStrip(lostWhite, (-whiteLead).coerceAtLeast(0), Modifier.fillMaxWidth())
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                if (olenaCrowded) Spacer(Modifier.weight(1f)) else CapturedStrip(lostWhite, (-whiteLead).coerceAtLeast(0), Modifier.weight(1f))
                                ClockChip(blackMs, -Piece.KING, !over && !intro && !position.whiteToMove, VioletSide, idle)
                            }
                        }
                    }
                }
                val shown = ghost ?: position
                val shownCheck = remember(shown) { if (shown.inCheck()) shown.kingSquare(shown.whiteToMove) else -1 }
                Box(Modifier.fullBleed()) {
                    ChessBoard(
                        board = shown.board, motion = motion, night = colors.isDark, selected = if (reviewing) -1 else picked, targets = if (reviewing) emptySet() else targets,
                        last = if (reviewing) ghostLast else last, checkSquare = shownCheck, hint = if (reviewing) ghostHint else hint,
                        canGrab = { !reviewing && canGrab(it) }, onTap = { if (!reviewing) click(it) },
                        onGrab = { if (!reviewing) grab(it) }, onDrop = { from, to, release -> if (!reviewing) drop(from, to, release) },
                        onHover = { piece, step -> playCatch(player, piece, step) }, onReturn = { playBack(player, it) },
                    )
                    TurnFlash(banner, over, banner to tick, !intro && !over && !reviewing, Modifier.align(Alignment.Center))
                }
                if (playerCrowded) CapturedStrip(lostBlack, whiteLead.coerceAtLeast(0), Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ClockChip(whiteMs, Piece.KING, !over && !intro && position.whiteToMove, Gold, idle)
                    if (!playerCrowded) CapturedStrip(lostBlack, whiteLead.coerceAtLeast(0), Modifier.weight(1f))
                }
                if (reviewing) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PaperButton("Anterior", { reviewIdx = reviewIdx - 1 }, Modifier.weight(1f), style = PaperButtonStyle.Quiet, enabled = reviewIdx > 0)
                    PaperButton("Repetir", { val at = reviewIdx; reviewIdx = -2; reviewIdx = at }, Modifier.weight(1f), style = PaperButtonStyle.Quiet)
                    if (reviewIdx < missed.lastIndex) PaperButton("Próximo", { reviewIdx = reviewIdx + 1 }, Modifier.weight(1.2f), style = PaperButtonStyle.Accent)
                    else PaperButton("Terminar", { finish() }, Modifier.weight(1.2f), style = PaperButtonStyle.Accent)
                }
                promoting?.let { options ->
                    Lettering("escolha a nova peça", colors.text, colors.muted.copy(alpha = .35f), 22.dp)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        options.forEach { move ->
                            Box(Modifier.weight(1f).faceted(Color(0xFFD9C7FB)).profileAction { play(move) }.padding(6.dp), contentAlignment = Alignment.Center) {
                                PieceArt(if (position.whiteToMove) move.promotion else -move.promotion, 52.dp)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
            MoveStrip(historyOf(game.notation, reviews.map { it?.good }))
        }
        if (over && result == null && reviewIdx < 0) {
            val win = (outcome as? Outcome.Checkmate)?.whiteWins == true || flagged == -1
            val title = if (friend) when {
                flagged != 0 -> "tempo esgotado"
                outcome is Outcome.Checkmate -> "xeque mate"
                resigned -> "fim de jogo"
                else -> "empate"
            } else when {
                flagged == -1 -> "você venceu"
                flagged == 1 -> "tempo esgotado"
                outcome is Outcome.Checkmate && outcome.whiteWins -> "você venceu"
                outcome is Outcome.Checkmate -> "xeque mate"
                resigned -> "fim de jogo"
                else -> "empate"
            }
            EndModal(title, win, line, analysing, missed, game.notation.toList(), reviews.toList(), onReplay = { said = null; reviewIdx = 0 }, onResult = { finish() }, friend = friend, onAgain = onRetry, onLeave = onClose,
                tally = record?.let { r -> @Composable { ResultTally(r.eloAfter - r.eloDelta, r.eloAfter, r.xp) } }, onShare = { sharing = 1 }, shareLabel = if (friend) "Compartilhar com meu amigo" else "Compartilhar com a Olena",
                draw = if (flagged == 0 && !resigned) DrawReason.of(outcome) else null, board = position.board)
        }
        if (confirming) ConfirmResign(if (friend) "TEM CERTEZA QUE QUER DESISTIR DA PARTIDA E DAR A VITÓRIA PARA O AMIGO?" else "TEM CERTEZA QUE QUER DESISTIR DA PARTIDA E DAR A VITÓRIA PARA OLENA?", onStay = { confirming = false }) { confirming = false; resignWhite = position.whiteToMove; resigned = true; said = null }
        if (sharing != 0) {
            val info = ChessCardInfo(
                result = when { flagged == -1 || (outcome as? Outcome.Checkmate)?.whiteWins == true -> 1; flagged == 1 || resigned || outcome is Outcome.Checkmate -> -1; else -> 0 },
                friend = friend, levelLabel = if (friend) "Entre amigos" else "Olena, Elo ${ChessElo.olenaRating(engineElo)}", moves = game.moves.size, board = position.board.copyOf(),
                elo = record?.eloAfter, delta = record?.eloDelta, date = System.currentTimeMillis(), username = shareUsername, avatar = ownAvatar, look = shareLook,
                title = when {
                    friend -> if (outcome is Outcome.Checkmate) (if ((outcome as Outcome.Checkmate).whiteWins) "Amarelo venceu" else "Roxo venceu") else "Empate"
                    flagged == -1 || (outcome as? Outcome.Checkmate)?.whiteWins == true -> "Vitória"
                    flagged == 1 || resigned || outcome is Outcome.Checkmate -> "Derrota"
                    else -> "Empate"
                },
            )
            ChessCardShare(info, onDismiss = { sharing = 0 })
        }
        if (intro) ChessIntro { intro = false }
    }
}

/** A pergunta antes de desistir, no meio da tela. */
@Composable
internal fun ConfirmResign(question: String, onStay: () -> Unit, onResign: () -> Unit) {
    val colors = OlenaTheme.colors
    val card = if (colors.isDark) Color(0xFF26222F) else Color(0xFFFFF9EF)
    Box(Modifier.fillMaxSize().background(Color(0xB30F0A1A)).clickable(enabled = false) {}, contentAlignment = Alignment.Center) {
        Column(Modifier.padding(horizontal = 22.dp).fillMaxWidth().paperPlate(card).padding(start = 18.dp, end = 18.dp, top = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            PaperActionIcon(ActionKind.Resign, 64.dp)
            Text(question, color = inkOn(card), fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 18.sp, lineHeight = 25.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            PaperButton("Continuar jogando", onStay, Modifier.fillMaxWidth(), style = PaperButtonStyle.Accent)
            PaperButton("Desistir", onResign, Modifier.fillMaxWidth(), style = PaperButtonStyle.Quiet)
        }
    }
}
