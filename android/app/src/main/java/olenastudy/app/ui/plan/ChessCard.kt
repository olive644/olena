package olenastudy.app.ui.plan

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import olenastudy.app.R
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import olenastudy.app.ui.components.GlyphColors
import olenastudy.app.ui.components.drawPaperText
import olenastudy.app.ui.screens.ShareCardPng
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** O que o card de fim de partida mostra: o resultado, os dois jogadores com o nome em cima, o tabuleiro final e o Elo. */
internal class ChessCardInfo(
    val result: Int,
    val friend: Boolean,
    val levelLabel: String,
    val moves: Int,
    val board: IntArray,
    val elo: Int?,
    val delta: Int?,
    val date: Long,
    val title: String,
    /** O @ de quem joga (sem o arroba); vazio mostra "VOCÊ". */
    val username: String = "",
    val avatar: olenastudy.app.domain.profile.AvatarComposition = olenastudy.app.domain.profile.AvatarComposition.Default,
    /** O header do perfil de quem joga, que vira o fundo do card contra a Olena. */
    val look: olenastudy.app.domain.profile.ProfileLook = olenastudy.app.domain.profile.ProfileLook(),
)

/** O card de uma partida guardada na ilha: o tabuleiro vem de rejogar os lances. */
internal fun chessCardOf(record: ChessGameRecord, username: String, avatar: olenastudy.app.domain.profile.AvatarComposition, look: olenastudy.app.domain.profile.ProfileLook = olenastudy.app.domain.profile.ProfileLook()): ChessCardInfo {
    val moves = parseMoves(record.moves)
    return ChessCardInfo(
        result = record.result, friend = false, levelLabel = "Olena, Elo ${record.rating}", moves = moves.size, board = positionsOf(moves).last().board.copyOf(),
        elo = record.eloAfter, delta = record.eloDelta, date = record.date,
        title = when { record.result > 0 -> "Vitória"; record.result == 0 -> "Empate"; else -> "Derrota" }, username = username, avatar = avatar, look = look,
    )
}

/** A janela de compartilhar do card da partida (a mesma do resto do app), usada no fim da partida e no histórico. */
@androidx.compose.runtime.Composable
internal fun ChessCardShare(info: ChessCardInfo, onDismiss: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    olenastudy.app.ui.screens.CardShareDialog(
        heading = "Compartilhar partida", previewLabel = "Card da partida de xadrez", shareTitle = "Compartilhar a partida",
        shareText = if (info.friend) "Joguei xadrez com um amigo no OlenaStudy!" else "Joguei xadrez com a Olena no OlenaStudy!", fileName = "olena-xadrez.png", username = info.username,
        renderKey = listOf(info.title, info.moves, info.elo ?: 0, info.date, info.username), render = { ChessCardPng.render(context, info) }, fallback = null,
        onDismiss = onDismiss,
    )
}

/** O @ da conta, sem o arroba, ou vazio sem login. */
@androidx.compose.runtime.Composable
internal fun rememberChessUsername(): String {
    val runtime = olenastudy.app.ui.screens.LocalAccountRuntime.current
    val snapshot = runtime?.snapshot?.collectAsStateWithLifecycle()?.value
    return (((snapshot as? olenastudy.app.data.account.Loadable.Ready)?.value?.profile as? olenastudy.app.data.auth.AccountResult.Ok)?.value?.username).orEmpty()
}

/**
 * O card de vitória (ou derrota, ou empate) para compartilhar: no desenho dos cartões do app, os dois jogadores na faixa roxa
 * (você e a Olena, ou você e o amigo) com o nome em cima de cada um, VS e o resultado em letras de papel originais, o tabuleiro
 * final, os números da partida e a marca OLENASTUDY embaixo, sem nada por cima do tabuleiro.
 */
internal object ChessCardPng {
    private const val W = 720
    private const val H = 1260
    private val Cream = android.graphics.Color.parseColor("#FFF9EF")
    private val Ink = android.graphics.Color.parseColor("#292432")
    private val Muted = android.graphics.Color.parseColor("#51465D")
    private val Violet = android.graphics.Color.parseColor("#6D28D9")
    private val VioletFold = android.graphics.Color.parseColor("#8D57E1")
    private val VioletEdge = android.graphics.Color.parseColor("#4E1D9C")
    private val Gold = android.graphics.Color.parseColor("#FACC15")
    private val Light = android.graphics.Color.parseColor("#FFF4D9")
    private val Dark = android.graphics.Color.parseColor("#AC8BD8")

    /** Texto nas letras de papel originais, centrado em [cx], com o topo em [top] e a altura de SVG [height]; encolhe para caber em [maxWidth]. */
    internal fun paper(canvas: Canvas, text: String, cx: Float, top: Float, height: Float, face: Int, depth: Int, maxWidth: Float = W - 64f): Float {
        val ratio = olenastudy.app.ui.components.paperTextWidth(text, 1f, .3f)
        val fitted = minOf(height, maxWidth / ratio)
        val saved = canvas.save()
        try {
            canvas.translate(cx, top + (height - fitted) / 2f)
            CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(canvas), Size(1f, 1f)) {
                drawPaperText(text, 0f, 0f, fitted, fitted * .3f, GlyphColors(Color(face), Color(depth)))
            }
        } finally { canvas.restoreToCount(saved) }
        return fitted
    }

    fun render(context: Context, info: ChessCardInfo): Bitmap {
        val res = context.resources
        val bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val base = try { res.getFont(R.font.manrope_variable) } catch (_: Exception) { Typeface.DEFAULT }
        fun text(size: Float, weight: Int, color: Int, align: Paint.Align = Paint.Align.LEFT) = Paint(Paint.ANTI_ALIAS_FLAG).also {
            it.typeface = base; it.fontVariationSettings = "'wght' $weight"; it.textSize = size; it.color = color; it.textAlign = align
        }
        fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).also { it.color = color; it.style = Paint.Style.FILL }
        fun poly(vararg p: Float) = Path().apply { moveTo(p[0], p[1]); for (i in 2 until p.size step 2) lineTo(p[i], p[i + 1]); close() }
        canvas.drawColor(Cream)
        // A faixa roxa com as facetas do cartão e os dois jogadores saindo de baixo.
        val panel = RectF(32f, 32f, 688f, 432f)
        canvas.save()
        canvas.clipPath(Path().apply { addRoundRect(panel, 22f, 22f, Path.Direction.CW) })
        canvas.drawRect(panel, fill(Violet))
        canvas.drawPath(poly(panel.left, panel.top, panel.left + panel.width() * .4f, panel.top, panel.left, panel.top + panel.height() * .64f), fill(VioletFold))
        canvas.drawPath(poly(panel.right, panel.top + panel.height() * .34f, panel.right, panel.bottom, panel.left + panel.width() * .2f, panel.bottom), fill(VioletEdge))
        val mine = info.username.trim().removePrefix("@")
        // O nome em letras de papel; o @ vem na letra comum, porque o alfabeto de papel não tem arroba.
        fun name(label: String, cx: Float, handle: Boolean, half: Float) {
            val top = panel.top + 26f
            if (!handle) { paper(canvas, label, cx, top, 40f, Gold, VioletEdge, half); return }
            val ratio = olenastudy.app.ui.components.paperTextWidth(label, 1f, .3f)
            val at = text(30f, 900, Gold, Paint.Align.LEFT)
            val atWidth = at.measureText("@") + 6f
            val fitted = minOf(40f, (half - atWidth) / ratio)
            val total = atWidth + ratio * fitted
            canvas.drawText("@", cx - total / 2f, top + 34f, at.also { it.setShadowLayer(0f, 2f, 3f, VioletEdge) })
            paper(canvas, label, cx + atWidth / 2f, top, 40f, Gold, VioletEdge, half - atWidth)
        }
        if (info.friend) {
            // Entre amigos: os dois lados, cada um com o nome em cima, e o VS no meio.
            val bustHeight = 290f
            val bustWidth = bustHeight * olenastudy.app.domain.profile.AvatarLayers.BUST_WIDTH / olenastudy.app.domain.profile.AvatarLayers.BUST_HEIGHT
            val leftCx = 190f
            val rightCx = W - 190f
            ShareCardPng.drawAvatarBust(canvas, context, info.avatar, leftCx - bustWidth / 2f, panel.bottom - bustHeight, bustHeight)
            res.getDrawable(pieceSprite(-olenastudy.app.domain.chess.Piece.KING), context.theme)?.let { d ->
                val h = 250f
                val w = h * SpriteWidth / SpriteHeight
                d.setBounds((rightCx - w / 2f).toInt(), (panel.bottom - h - 6f).toInt(), (rightCx + w / 2f).toInt(), (panel.bottom - 6f).toInt())
                d.draw(canvas)
            }
            if (mine.isEmpty()) name("você", leftCx, false, 300f) else name(mine, leftCx, true, 300f)
            name("amigo", rightCx, false, 300f)
            paper(canvas, "vs", W / 2f, panel.top + 150f, 78f, Gold, VioletEdge, 120f)
            canvas.restore()
        } else {
            // Contra a Olena: só quem joga, de corpo, sobre o header que usa no perfil, com o nome centralizado em cima.
            canvas.restore()
            ShareCardPng.drawCoverPanel(canvas, context, info.look, info.avatar, panel, 330f)
            canvas.drawRoundRect(RectF(W / 2f - 250f, panel.top + 18f, W / 2f + 250f, panel.top + 78f), 22f, 22f, fill(android.graphics.Color.parseColor("#8C1B1428")))
            if (mine.isEmpty()) name("você", W / 2f, false, 440f) else name(mine, W / 2f, true, 440f)
        }
        // O resultado em letras de papel grandes.
        paper(canvas, info.title, W / 2f, 452f, 88f, if (info.result != 0 || info.friend) Gold else Ink, if (info.result != 0 || info.friend) VioletEdge else Muted)
        // O tabuleiro final.
        val cell = 62f
        val left = (W - cell * 8) / 2f
        val top = 560f
        for (rank in 0..7) for (file in 0..7) {
            val x = left + file * cell
            val y = top + (7 - rank) * cell
            canvas.drawRect(x, y, x + cell, y + cell, fill(if ((file + rank) % 2 == 0) Dark else Light))
            val piece = info.board[rank * 8 + file]
            if (piece != 0) res.getDrawable(pieceSprite(piece), context.theme)?.let { d ->
                val h = cell
                val w = h * SpriteWidth / SpriteHeight
                d.setBounds((x + (cell - w) / 2f).toInt(), y.toInt(), (x + (cell + w) / 2f).toInt(), (y + h).toInt())
                d.draw(canvas)
            }
        }
        // Os números da partida, abaixo do tabuleiro e acima da marca.
        val boardBottom = top + cell * 8
        val lines = buildList {
            if (info.elo != null) add("ELO ${info.elo}" + (info.delta?.let { " (${if (it >= 0) "+" else ""}$it)" } ?: ""))
            add(info.levelLabel)
            add("${info.moves} lances")
        }
        canvas.drawText(lines.joinToString("   ·   "), W / 2f, boardBottom + 52f, text(28f, 800, Ink, Paint.Align.CENTER))
        canvas.drawText(SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR")).format(Date(info.date)), W / 2f, boardBottom + 90f, text(24f, 500, Muted, Paint.Align.CENTER))
        ShareCardPng.drawBrand(canvas, context, (W - ShareCardPng.brandWidth(44f)) / 2f, H - 96f, 44f)
        return bitmap
    }
}
