package olenastudy.app.ui.plan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import olenastudy.app.domain.chess.ChessDrill
import olenastudy.app.domain.chess.Move
import olenastudy.app.domain.chess.Position
import olenastudy.app.domain.chess.Sq
import olenastudy.app.domain.chess.san
import olenastudy.app.sound.CuePlayer
import olenastudy.app.sound.PlanSounds
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.PaperButton
import olenastudy.app.ui.components.PaperButtonStyle

private fun legalOf(position: Position, text: String): Move? {
    val from = Sq.parse(text.substring(0, 2))
    val to = Sq.parse(text.substring(2, 4))
    // Promoção vira dama.
    return position.legalMoves().filter { it.from == from && it.to == to }.maxByOrNull { it.promotion }
}

/**
 * A demonstração no tabuleiro dentro das perguntas do xadrez: a Olena joga um exemplo sozinha, explicando, e depois a pessoa joga o
 * lance certo numa posição parecida, tocando ou arrastando. O motor decide o que é legal; aqui só se compara com as soluções.
 */
@Composable
internal fun ColumnScope.BoardDrill(page: PracticePage.Board, player: CuePlayer?, onAnswer: (Boolean) -> Unit, onNext: () -> Unit, guided: Boolean = false, reward: Int = 0, onContinue: (() -> Unit)? = null) {
    val colors = OlenaTheme.colors
    val reduce = LocalReduceMotion.current
    val scope = rememberCoroutineScope()
    val drill = page.drill
    val motion = remember(page) { BoardMotion(scope) }
    // Entre o toque e o começo da animação o som é preparado: nesse instante outro toque não pode jogar de novo.
    var moving by remember(page) { mutableStateOf(false) }
    PrepareBoardSounds(player)
    val demoFirst = drill.demo.isNotEmpty() && page.retry == 0
    var position by remember(page) { mutableStateOf(Position.fromFen(if (demoFirst) requireNotNull(drill.demoFen) else drill.fen)) }
    var asking by remember(page) { mutableStateOf(!demoFirst) }
    var said by remember(page) { mutableStateOf(if (demoFirst) "Olha como se faz." else drill.prompt) }
    var picked by remember(page) { mutableIntStateOf(-1) }
    var hint by remember(page) { mutableStateOf<Move?>(null) }
    var last by remember(page) { mutableStateOf<Move?>(null) }
    var verdict by remember(page) { mutableStateOf<Boolean?>(null) }
    var skipped by remember(page) { mutableStateOf(false) }
    val legal = remember(position) { position.legalMoves() }
    val targets = remember(position, picked) { legal.filter { it.from == picked }.map { it.to }.toSet() }
    val checkSquare = remember(position) { if (position.inCheck()) position.kingSquare(position.whiteToMove) else -1 }

    LaunchedEffect(page) {
        if (!demoFirst) return@LaunchedEffect
        delay(800)
        for (step in drill.demo) {
            if (skipped) break
            said = step.say
            delay(1100)
            if (skipped) break
            val move = legalOf(position, step.move) ?: break
            val before = position.board.copyOf()
            playMoveSound(player, before, move, reduce = reduce)
            motion.animate(before, move, reduce)
            position = position.make(move)
            last = move
            delay(if (reduce) 1800 else 2400)
        }
        motion.cancel()
        position = Position.fromFen(drill.fen)
        last = null
        said = drill.prompt
        asking = true
    }

    // No modo guiado a seta já mostra, desde o começo, onde a peça deve ir.
    LaunchedEffect(asking) {
        if (asking && guided && verdict == null && page.retry == 0) {
            hint = drill.solutions.firstNotNullOfOrNull { legalOf(Position.fromFen(drill.fen), it) }
            said = drill.prompt + " Siga a seta."
        }
    }

    fun attempt(move: Move, release: Offset? = null) {
        if (!asking || verdict != null || moving || motion.busy) return
        val start = Position.fromFen(drill.fen)
        val name = Sq.name(move.from) + Sq.name(move.to)
        val ok = name in drill.solutions
        picked = -1
        moving = true
        scope.launch {
            val before = position.board.copyOf()
            playMoveSound(player, before, move, dropped = release != null, reduce = reduce)
            motion.animate(before, move, reduce, release)
            position = position.make(move)
            moving = false
            last = move
            // Mate em dois: as pretas respondem no tabuleiro e o exercício segue para o lance final.
            val answer = drill.reply?.takeIf { ok && onContinue != null }?.let { legalOf(position, it) }
            if (answer != null) {
                moving = true
                hint = null
                said = "Belo xeque! Olhe a resposta das pretas."
                delay(if (reduce) 500 else 900)
                val then = position.board.copyOf()
                playMoveSound(player, then, answer, reduce = reduce)
                motion.animate(then, answer, reduce)
                position = position.make(answer)
                last = answer
                delay(700)
                onContinue?.invoke()
                return@launch
            }
            if (ok) {
                hint = null
                said = if (drill.mate) "Xeque-mate! Era isso." else "Isso mesmo!"
            } else {
                delay(700)
                position = start
                last = null
                hint = drill.solutions.firstNotNullOfOrNull { legalOf(start, it) }
                said = "Quase. Olhe a seta: esse era o lance."
            }
            verdict = ok
            onAnswer(ok)
        }
    }

    fun canGrab(square: Int) = asking && verdict == null && position.pieceAt(square) > 0 && legal.any { it.from == square }

    fun click(square: Int) {
        if (!asking || verdict != null || moving || motion.busy) return
        if (picked >= 0) {
            val chosen = legal.filter { it.from == picked && it.to == square }
            if (chosen.isNotEmpty()) { attempt(chosen.maxBy { it.promotion }); return }
        }
        picked = if (position.pieceAt(square) > 0 && legal.any { it.from == square } && picked != square) square else -1
    }

    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).heightIn(min = maxHeight), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Spacer(Modifier.height(4.dp))
            PaperHeading("NO TABULEIRO", Color(0xFF7C3AED), Color(0xFF4B209B), 26.dp)
            Text(drill.title, color = colors.muted, fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
            val bubble = if (colors.isDark) Color(0xFF26222F) else Color.White
            val mood = when { verdict == true -> OlenaMood.Happy; verdict == false -> OlenaMood.Pleading; !asking -> OlenaMood.Calm; else -> OlenaMood.Thinking }
            // A Olena ensina: ela sai de trás do tabuleiro e fala dentro de um balão com rabinho.
            Row(Modifier.fillMaxWidth().height(150.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OlenaPeek(mood, Modifier.width(160.dp).fillMaxHeight().offset(y = 12.dp))
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
                    Box(Modifier.fillMaxWidth().speechBubble(bubble).padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 12.dp).semantics { liveRegion = LiveRegionMode.Polite; contentDescription = "Olena diz: $said" }) {
                        Text(said, color = inkOn(bubble), fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, lineHeight = 19.sp)
                    }
                }
            }
            Box(Modifier.fullBleed(20.dp)) {
                ChessBoard(
                    board = position.board, motion = motion, night = colors.isDark, selected = picked, targets = targets, last = last,
                    checkSquare = checkSquare, hint = hint, canGrab = ::canGrab, onTap = { click(it) },
                    onGrab = { if (canGrab(it)) picked = it }, onDrop = { from, to, release ->
                        val chosen = legal.filter { it.from == from && it.to == to }
                        if (chosen.isEmpty()) scope.launch { motion.returnDrag(reduce) } else attempt(chosen.maxBy { it.promotion }, release)
                    },
                    onHover = { piece, step -> playCatch(player, piece, step) }, onReturn = { playBack(player, it) },
                )
                if (verdict == true && reward > 0) XpPop(reward, Modifier.align(Alignment.Center))
            }
            if (!asking) PaperButton("Pular a demonstração", { skipped = true }, Modifier.fillMaxWidth(), style = PaperButtonStyle.Quiet)
            Spacer(Modifier.height(8.dp))
        }
    }
    verdict?.let { ok ->
        val start = Position.fromFen(drill.fen)
        val solution = drill.solutions.firstNotNullOfOrNull { legalOf(start, it) }
        Feedback(ok, "O lance certo era ${solution?.let { san(start, it) } ?: drill.solutions.first()}.", drill.why, page.hashCode(), player, onNext)
    }
}

/** O XP ganho sobe do meio do tabuleiro, cresce um pouco e some. */
@Composable
private fun XpPop(xp: Int, modifier: Modifier = Modifier) {
    val reduce = LocalReduceMotion.current
    val t = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) { t.animateTo(1f, androidx.compose.animation.core.tween(if (reduce) 300 else 1400, easing = androidx.compose.animation.core.LinearEasing)) }
    Lettering(
        "+$xp xp", Color(0xFFFACC15), Color(0xFF4B2373), 60.dp,
        modifier.fillMaxWidth().padding(horizontal = 40.dp).graphicsLayer {
            alpha = (1f - ((t.value - .6f) / .4f)).coerceIn(0f, 1f)
            translationY = if (reduce) 0f else -t.value * 100f * density
            val k = if (reduce) 1f else .75f + .35f * kotlin.math.min(1f, t.value * 4f)
            scaleX = k; scaleY = k
        },
        Alignment.Center,
    )
}
