package olenastudy.app.ui.plan

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import olenastudy.app.R
import olenastudy.app.domain.chess.Piece
import kotlin.math.abs

internal fun pieceName(piece: Int): String {
    if (piece == 0) return "casa vazia"
    val side = if (piece > 0) "amarela" else "roxa"
    val name = when (abs(piece)) {
        Piece.PAWN -> "peão"
        Piece.KNIGHT -> "cavalo"
        Piece.BISHOP -> "bispo"
        Piece.ROOK -> "torre"
        Piece.QUEEN -> "dama"
        else -> "rei"
    }
    return "$name $side"
}

// As suas peças são amarelas e as da Olena, roxas. As cores vêm do papel dos cartões do app.
internal val YellowSide = Color(0xFFFACC15)
internal val VioletSide = Color(0xFF6D28D9)

/** Largura e altura dos sprites de tarot: a base de cada peça fica em y = 199 de 210, com folga transparente embaixo. */
internal const val SpriteWidth = 180
internal const val SpriteHeight = 210

/** O sprite da peça (positiva é amarela, negativa é roxa). */
internal fun pieceSprite(piece: Int): Int {
    val gold = piece > 0
    return when (abs(piece)) {
        Piece.PAWN -> if (gold) R.drawable.chess_p_gold else R.drawable.chess_p_violet
        Piece.KNIGHT -> if (gold) R.drawable.chess_n_gold else R.drawable.chess_n_violet
        Piece.BISHOP -> if (gold) R.drawable.chess_b_gold else R.drawable.chess_b_violet
        Piece.ROOK -> if (gold) R.drawable.chess_r_gold else R.drawable.chess_r_violet
        Piece.QUEEN -> if (gold) R.drawable.chess_q_gold else R.drawable.chess_q_violet
        else -> if (gold) R.drawable.chess_k_gold else R.drawable.chess_k_violet
    }
}

private val PieceCodes = listOf(Piece.PAWN, Piece.KNIGHT, Piece.BISHOP, Piece.ROOK, Piece.QUEEN, Piece.KING).flatMap { listOf(it, -it) }

/** Os doze sprites já decodificados, para o tabuleiro desenhá-los no Canvas e quebrá-los em fragmentos da própria arte. */
@Composable
internal fun rememberPieceSprites(): Map<Int, ImageBitmap> {
    val resources = LocalContext.current.resources
    return remember(resources) { PieceCodes.associateWith { ImageBitmap.imageResource(resources, pieceSprite(it)) } }
}

/** A peça inteira, contida no quadrado [size], com a proporção e a folga inferior do sprite. */
@Composable
internal fun PieceArt(piece: Int, size: Dp, modifier: Modifier = Modifier) {
    Image(painterResource(pieceSprite(piece)), pieceName(piece), modifier.size(size), contentScale = ContentScale.Fit)
}
