package olenastudy.app.ui.plan

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.Image
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.ui.res.painterResource
import olenastudy.app.R
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import olenastudy.app.domain.chess.Piece
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.screens.PaperLine
import olenastudy.app.ui.screens.profileAction

/** Um lance do histórico: o número da jogada, de quem é, que peça se moveu (sempre positiva) e a notação. */
internal class HistoryEntry(val number: Int, val gold: Boolean, val piece: Int, val text: String, val good: Boolean? = null)

/** A peça que fez o lance, lida da letra inicial da notação em português; roque é do rei e o resto, do peão. */
internal fun pieceOfNotation(text: String): Int = when (text.firstOrNull()) {
    'R', 'O' -> Piece.KING
    'D' -> Piece.QUEEN
    'T' -> Piece.ROOK
    'B' -> Piece.BISHOP
    'C' -> Piece.KNIGHT
    else -> Piece.PAWN
}

/** Os lances do motor em ordem: o primeiro é das amarelas (seu) e os de índice ímpar são da Olena. */
internal fun historyOf(notation: List<String>, goods: List<Boolean?> = emptyList()): List<HistoryEntry> =
    notation.mapIndexed { i, text -> HistoryEntry(i / 2 + 1, i % 2 == 0, pieceOfNotation(text), text, goods.getOrNull(i)) }

/** O selo de bom (confere verde) ou ruim (X vermelho) de um lance: círculo de papel com a marca em creme. */
@Composable
internal fun QualityMark(good: Boolean, size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    // O mesmo sinal de acerto e de erro das estradas (verdictMark): o visto e o X de polígonos, com a sombra deslocada.
    Canvas(modifier.size(size).semantics { contentDescription = if (good) "lance bom" else "lance ruim" }) {
        val tone = if (good) Color(0xFF1FA862) else Color(0xFFE5484D)
        verdictMark(Offset(this.size.width / 2f, this.size.height / 2f - 1.2.dp.toPx()), this.size.minDimension / 2f * .9f, good, tone, androidx.compose.ui.graphics.lerp(tone, Color.Black, .35f))
    }
}

private val PanelInk = Color(0xFF17151C)
private val PanelLine = Color(0xFF6D28D9)
private val PanelShadow = Color(0xFF4B2090)
private val CountInk = Color(0xFFBDA7D5)
private val GoldInk = Color(0xFFFACC15)
private val ArrowFill = Color(0xFFFFCF26)
private val ArrowLine = Color(0xFF9F7407)
private val ArrowShine = Color(0xFFFFE795)
private val Arrival = CubicBezierEasing(.25f, .1f, .25f, 1f)

/** A faixa com os cantos superior esquerdo e inferior direito cortados em 4 dp, como a do cartão original. */
private object PillShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val c = 4f * density.density
        return Outline.Generic(Path().apply {
            moveTo(c, 0f); lineTo(size.width, 0f); lineTo(size.width, size.height - c); lineTo(size.width - c, size.height)
            lineTo(0f, size.height); lineTo(0f, c); close()
        })
    }
}

/**
 * A placa de papel do app, a mesma das faixas de lance: cantos de cima à esquerda e de baixo à direita cortados em 4 dp, dobra clara
 * em cima à esquerda, faceta escura à direita e base de 4 dp. As duas tonalidades saem da própria cor.
 */
internal fun Modifier.paperPlate(base: Color, facet: Color? = null, edge: Color? = null): Modifier = clip(OriginalShape).drawBehind {
    // O mesmo corte do botão de papel original: cantos pouco arredondados, dobra clara em cima à esquerda e base escura de 4 dp.
    val light = facet ?: androidx.compose.ui.graphics.lerp(base, Color.White, .28f)
    val dark = edge ?: androidx.compose.ui.graphics.lerp(base, Color.Black, .22f)
    val lip = 4.dp.toPx()
    drawRect(base)
    drawRect(dark, Offset(0f, size.height - lip), Size(size.width, lip))
    drawPath(Path().apply { moveTo(0f, 0f); lineTo(size.width * .22f, 0f); lineTo(0f, size.height * .62f); close() }, light)
    drawPath(Path().apply { moveTo(size.width, size.height - lip); lineTo(size.width * .82f, size.height - lip); lineTo(size.width, size.height * .38f); close() }, dark)
}

private val OriginalShape = androidx.compose.foundation.shape.RoundedCornerShape(topStart = 5.dp, topEnd = 13.dp, bottomEnd = 6.dp, bottomStart = 11.dp)

/**
 * O balão de fala da Olena, no corte de papel do app: corpo de cantos cortados, dobra clara, base escura e um rabinho de papel
 * apontando para ela, que fica à esquerda. O rabinho sai para fora da área do balão.
 */
internal fun Modifier.speechBubble(base: Color): Modifier = drawBehind {
    val d = density
    val cut = 6 * d
    val fold = androidx.compose.ui.graphics.lerp(base, Color.White, .3f)
    val edge = androidx.compose.ui.graphics.lerp(base, Color(0xFF17151C), .3f)
    val body = Path().apply {
        moveTo(cut, 0f); lineTo(size.width, 0f); lineTo(size.width, size.height - cut); lineTo(size.width - cut, size.height)
        lineTo(0f, size.height); lineTo(0f, cut); close()
    }
    val tail = Path().apply {
        moveTo(0f, size.height * .5f); lineTo(-17 * d, size.height * .8f); lineTo(0f, size.height * .86f); close()
    }
    drawPath(tail, base)
    drawPath(Path().apply { moveTo(-17 * d, size.height * .8f); lineTo(0f, size.height * .86f); lineTo(0f, size.height * .86f + 4 * d); lineTo(-17 * d, size.height * .8f + 4 * d); close() }, edge)
    drawPath(body, base)
    clipPath(body) {
        drawPath(Path().apply { moveTo(0f, 0f); lineTo(size.width * .24f, 0f); lineTo(0f, size.height * .64f); close() }, fold)
        drawPath(Path().apply {
            moveTo(size.width, size.height * .34f); lineTo(size.width, size.height); lineTo(0f, size.height)
            lineTo(0f, size.height - 4 * d); lineTo(size.width * .8f, size.height - 4 * d); close()
        }, edge)
    }
}

/** Um lance na faixa: o último vira faixa de papel (amarela sua, roxa da Olena); os anteriores ficam em letras claras sobre o fundo escuro. */
@Composable
private fun MoveChip(entry: HistoryEntry, current: Boolean) {
    val base = if (entry.gold) Color(0xFFFACC15) else Color(0xFF6D28D9)
    val fold = if (entry.gold) Color(0xFFFFDF62) else Color(0xFF8D57E1)
    val edge = if (entry.gold) Color(0xFFB28C0B) else Color(0xFF4E1D9C)
    val ink = when {
        current && entry.gold -> PanelInk
        current -> Color(0xFFFFF8E9)
        else -> OlenaTheme.colors.text.copy(alpha = .85f)
    }
    Row(
        Modifier.height(38.dp).clip(PillShape).drawBehind {
            if (current) {
                drawRect(base)
                drawPath(Path().apply { moveTo(0f, 0f); lineTo(size.width * .24f, 0f); lineTo(0f, size.height * .64f); close() }, fold)
                drawPath(Path().apply {
                    moveTo(size.width, size.height * .34f); lineTo(size.width, size.height); lineTo(0f, size.height)
                    lineTo(0f, size.height - 4 * density); lineTo(size.width * .8f, size.height - 4 * density); close()
                }, edge)
            }
        }.padding(horizontal = 10.dp)
            .clearAndSetSemantics { contentDescription = "Lance ${entry.number}, ${if (entry.gold) "seu" else "da Olena"}: ${entry.text}" },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (entry.gold) PaperLine(entry.number.toString(), ink.copy(alpha = .85f), ink.copy(alpha = .22f), 18.dp, Modifier.width((entry.number.toString().length * 11 + 2).dp).height(18.dp), Alignment.CenterStart)
        PieceArt(if (entry.gold) entry.piece else -entry.piece, 28.dp)
        PaperLine(entry.text, ink, ink.copy(alpha = .22f), 20.dp, Modifier.width((entry.text.length * 12 + 2).dp).height(20.dp), Alignment.CenterStart)
        entry.good?.let { QualityMark(it, 17.dp) }
    }
}

/**
 * A faixa de lances no pé da tela: fundo escuro com borda roxa, seta para trás e para frente (as setas do app) e os lances em
 * letras de papel, com o último em faixa de papel. O último lance sempre entra à vista; as setas rolam a faixa.
 */
@Composable
internal fun MoveStrip(entries: List<HistoryEntry>, modifier: Modifier = Modifier) {
    val reduce = LocalReduceMotion.current
    val state = rememberLazyListState()
    val scope = rememberCoroutineScope()
    LaunchedEffect(entries.size) {
        if (entries.isNotEmpty()) if (reduce) state.scrollToItem(entries.lastIndex) else state.animateScrollToItem(entries.lastIndex)
    }
    Row(
        modifier.fillMaxWidth().height(58.dp).semantics { contentDescription = "Lances, ${entries.size}" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(48.dp).profileAction { scope.launch { state.animateScrollBy(-260f * 2) } }.semantics { contentDescription = "Lances anteriores" }, contentAlignment = Alignment.Center) {
            Image(painterResource(R.drawable.art_arrow_prev), null, Modifier.size(26.dp))
        }
        Box(Modifier.weight(1f).height(44.dp), contentAlignment = Alignment.CenterStart) {
            if (entries.isEmpty()) PaperLine("os lances aparecem aqui", OlenaTheme.colors.muted, OlenaTheme.colors.muted.copy(alpha = .22f), 16.dp, Modifier.fillMaxWidth().height(16.dp), Alignment.CenterStart)
            else LazyRow(state = state, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                itemsIndexed(entries) { index, entry -> MoveChip(entry, index == entries.lastIndex) }
            }
        }
        Box(Modifier.size(48.dp).profileAction { scope.launch { state.animateScrollBy(260f * 2) } }.semantics { contentDescription = "Lances seguintes" }, contentAlignment = Alignment.Center) {
            Image(painterResource(R.drawable.art_arrow_next), null, Modifier.size(26.dp))
        }
    }
}
