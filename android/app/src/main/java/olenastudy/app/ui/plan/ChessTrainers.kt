package olenastudy.app.ui.plan

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import olenastudy.app.R
import olenastudy.app.domain.chess.ChessDrill
import olenastudy.app.domain.chess.ChessMistakes
import olenastudy.app.domain.chess.DailyPuzzle
import olenastudy.app.domain.chess.Piece
import olenastudy.app.sound.CuePlayer
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.screens.profileAction
import olenastudy.app.ui.components.PaperButton
import olenastudy.app.ui.components.PaperButtonStyle

/** O texto corrido das telas de xadrez. */
@Composable
internal fun ChessNote(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, color = OlenaTheme.colors.muted, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 20.sp)
}

/** A tela com o X à esquerda e o título em letras de papel à direita. */
@Composable
internal fun ChessPage(title: String, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val colors = OlenaTheme.colors
    BackHandler(onBack = onClose)
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).profileAction(onClick = onClose).semantics { contentDescription = "Fechar" }, contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.art_close), null, Modifier.size(30.dp))
            }
            Lettering(title, colors.text, colors.muted.copy(alpha = .35f), 26.dp, Modifier.weight(1f).padding(start = 10.dp), Alignment.CenterEnd)
        }
        content()
    }
}

/** Um treino na ilha: a peça, o nome em letras de papel, o que ele é e o botão. */
@Composable
internal fun TrainingCard(title: String, about: String, action: String?, piece: Int, onOpen: () -> Unit) {
    val colors = OlenaTheme.colors
    Row(
        Modifier.fillMaxWidth().paperPlate(colors.soft, edge = colors.line).padding(start = 8.dp, end = 14.dp, top = 10.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PieceArt(piece, 64.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Lettering(title, colors.text, colors.muted.copy(alpha = .35f), 22.dp, Modifier.fillMaxWidth())
            ChessNote(about)
        }
        if (action != null) PaperButton(action, onOpen, style = PaperButtonStyle.Accent)
    }
}

@Composable
private fun DoneView(first: String, second: String, onClose: () -> Unit) {
    val colors = OlenaTheme.colors
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically)) {
        Column {
            Lettering(first, colors.text, colors.muted.copy(alpha = .35f), 32.dp, Modifier.fillMaxWidth(), Alignment.Center)
            Lettering(second, Color(0xFFFACC15), Color(0xFF4B2373), 40.dp, Modifier.fillMaxWidth(), Alignment.Center)
        }
        PieceArt(Piece.QUEEN, 120.dp)
        PaperButton("Voltar à ilha", onClose, Modifier.fillMaxWidth(), style = PaperButtonStyle.Accent)
    }
}

@Composable
private fun ColumnScope.DrillRun(drill: ChessDrill, player: CuePlayer?, reward: Int, onRight: () -> Unit, onDone: () -> Unit) {
    var retry by remember { mutableIntStateOf(0) }
    var right by remember { mutableStateOf(false) }
    key(retry) {
        BoardDrill(
            PracticePage.Board(drill, retry), player,
            onAnswer = { ok -> if (ok && !right) { right = true; onRight() } },
            onNext = { if (right) onDone() else retry++ },
            reward = reward,
        )
    }
}

/** O desafio do dia: pode tentar quantas vezes quiser, e o XP vale uma vez por dia. */
@Composable
internal fun DailyTrainer(player: CuePlayer?, store: ChessIslandStore, onClose: () -> Unit) {
    val context = LocalContext.current
    val day = remember { LocalDate.now() }
    val drill = remember {
        val all = context.assets.open(DailyPuzzle.ASSET).bufferedReader().use { DailyPuzzle.parse(it.readText()) }
        all[DailyPuzzle.indexFor(day.toEpochDay(), all.size)].drill()
    }
    var done by remember { mutableStateOf(store.dailyDone(day)) }
    ChessPage("desafio do dia", onClose) {
        if (done) DoneView("desafio", "resolvido", onClose)
        else DrillRun(drill, player, DailyPuzzle.XP, onRight = {
            if (!store.dailyDone(day)) { store.solveDaily(day); store.addXp(DailyPuzzle.XP); store.logDrill(DailyPuzzle.XP) }
        }, onDone = { done = true })
    }
}

/** Os erros das partidas da pessoa, um por um. Acertar tira da lista. */
@Composable
internal fun MistakeTrainer(player: CuePlayer?, store: ChessIslandStore, onClose: () -> Unit) {
    val all = remember { store.mistakes() }
    var index by remember { mutableIntStateOf(0) }
    ChessPage(if (index < all.size) "erro ${index + 1} de ${all.size}" else "seus erros", onClose) {
        val mistake = all.getOrNull(index)
        if (mistake == null) DoneView("tudo", "corrigido", onClose)
        else key(mistake.id) {
            DrillRun(ChessMistakes.drill(mistake), player, MISTAKE_XP, onRight = {
                store.solveMistake(mistake.id); store.addXp(MISTAKE_XP); store.logDrill(MISTAKE_XP)
            }, onDone = { index++ })
        }
    }
}

private const val MISTAKE_XP = 5
