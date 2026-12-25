package olenastudy.app.ui.plan

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import olenastudy.app.domain.chess.Outcome
import olenastudy.app.domain.chess.Piece
import olenastudy.app.domain.chess.Sq
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme

/** Por que a partida empatou: o nome da regra, o que aconteceu no tabuleiro e o que fazer da próxima vez. */
internal enum class DrawReason(val title: String, val what: String, val tip: String) {
    Stalemate("afogamento", "Quem tinha a vez ficou sem nenhum lance permitido, e o rei não estava em xeque. Rei preso sem xeque não é mate: é empate.",
        "Quando estiver ganhando, deixe uma casa livre para o rei do outro até dar o xeque."),
    Repetition("três vezes igual", "A mesma posição apareceu três vezes, com a mesma pessoa jogando. A regra diz que a partida empata.",
        "Se você está na frente, mude o lance antes da terceira vez."),
    Insufficient("faltou peça", "As peças que sobraram não conseguem dar xeque-mate em ninguém, então a partida empata na hora.",
        "Guarde um peão, uma torre ou a dama: com eles ainda dá para vencer."),
    Fifty("cinquenta lances", "Foram 50 lances de cada lado sem nenhuma captura e sem nenhum peão andar. Por isso a partida empata.",
        "Avance um peão ou capture uma peça: a contagem volta para zero."),
    Length("partida longa", "A partida chegou ao limite de lances do app e terminou empatada.",
        "Procure trocar peças quando estiver na frente, para chegar logo ao final.");

    companion object {
        fun of(outcome: Outcome): DrawReason? = when (outcome) {
            Outcome.Stalemate -> Stalemate
            Outcome.Repetition -> Repetition
            Outcome.Insufficient -> Insufficient
            Outcome.FiftyMoves -> Fifty
            else -> null
        }

        /** O motivo que o servidor manda nas partidas com amigos. */
        fun of(reason: String?): DrawReason? = when (reason) {
            "stalemate" -> Stalemate
            "repetition" -> Repetition
            "insufficient" -> Insufficient
            "fifty" -> Fifty
            "length" -> Length
            else -> null
        }
    }
}

/** O quadro do empate: o tabuleiro final em miniatura, com os reis marcados, e a regra explicada ao lado. */
@Composable
internal fun DrawReasonCard(reason: DrawReason, board: IntArray?, modifier: Modifier = Modifier) {
    val colors = OlenaTheme.colors
    val face = if (colors.isDark) Color(0xFF332C44) else Color.White
    Column(modifier.fillMaxWidth().background(face, SheetCut).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Por que empatou?", color = colors.muted, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Lettering(reason.title, colors.text, colors.muted.copy(alpha = .35f), 26.dp, Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (board != null) MiniBoard(board, marked = if (reason == DrawReason.Stalemate || reason == DrawReason.Insufficient) board.indices.filter { abs(board[it]) == Piece.KING }.toSet() else emptySet())
            Text(reason.what, color = inkOn(face), fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, lineHeight = 19.sp, modifier = Modifier.weight(1f))
        }
        Text("Da próxima vez: " + reason.tip.replaceFirstChar { it.lowercase() }, color = colors.muted, fontFamily = ManropeFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp)
    }
}

private val SheetCut = androidx.compose.foundation.shape.CutCornerShape(topStart = 4.dp, topEnd = 14.dp, bottomEnd = 4.dp, bottomStart = 14.dp)

@Composable
private fun MiniBoard(board: IntArray, marked: Set<Int>) {
    val cell = 16.dp
    Column(Modifier.width(cell * 8).clearAndSetSemantics {}) {
        for (rank in 7 downTo 0) Row {
            for (file in 0..7) {
                val square = Sq.of(file, rank)
                val piece = board[square]
                Box(Modifier.size(cell).background(if ((file + rank) % 2 == 0) Color(0xFF9A7BE0) else Color(0xFFF3E9FF)).drawWithContent {
                    if (square in marked) drawRect(Color(0xFFFACC15), Offset.Zero, Size(size.width, size.height))
                    if (square in marked) drawPath(Path().apply { moveTo(0f, size.height); lineTo(size.width, size.height); lineTo(size.width, 0f); close() }, Color(0xFFE0B010))
                    drawContent()
                }, contentAlignment = Alignment.Center) {
                    if (piece != 0) Image(painterResource(pieceSprite(piece)), null, Modifier.size(cell - 1.dp))
                }
            }
        }
    }
}
