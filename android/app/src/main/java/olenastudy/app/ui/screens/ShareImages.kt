package olenastudy.app.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import olenastudy.app.R
import olenastudy.app.data.achievements.AchievementEntry
import olenastudy.app.data.arcana.ArcanaCard
import olenastudy.app.data.arcana.ArcanaDates
import olenastudy.app.ui.components.GlyphColors
import olenastudy.app.ui.components.drawPaperText
import olenastudy.app.ui.components.paperTextWidth
import androidx.compose.ui.graphics.Canvas as ComposeCanvas

/** Tema visual do card de compartilhar de uma conquista (`ACHIEVEMENT_THEMES` do site). */
internal data class ShareTheme(val label: String, val face: Int, val depth: Int)

/**
 * Os cartões de compartilhar de conquistas e de arcanos, de 1080 x 1350, em papel recortado. A carta e a placa são as mesmas funções de desenho da
 * galeria, então o PNG não diverge da tela. Nada sai do aparelho aqui: só se monta o bitmap.
 */
object ShareImages {
    const val WIDTH = 1080
    const val HEIGHT = 1350

    private val themes = mapOf(
        "english" to ShareTheme("Inglês", 0xFF147D89.toInt(), 0xFF10505F.toInt()),
        "mathematics" to ShareTheme("Matemática", 0xFF1264E8.toInt(), 0xFF103E9A.toInt()),
        "focus" to ShareTheme("Foco", 0xFFEF4F3C.toInt(), 0xFFA62F27.toInt()),
        "notebooks" to ShareTheme("Cadernos", 0xFF7433E0.toInt(), 0xFF51259B.toInt()),
        "friends" to ShareTheme("Amigos", 0xFF138A91.toInt(), 0xFF0D626B.toInt()),
        "routine" to ShareTheme("Rotina", 0xFFB67415.toInt(), 0xFF765014.toInt()),
    )

    internal fun theme(id: String): ShareTheme = themes[id] ?: themes.getValue("mathematics")

    /** Nome do arquivo de [id], como `olenastudy-arcano-<id>.png` e `olena-conquista-<id>.png` do site. */
    fun arcanaFileName(id: String) = "olenastudy-arcano-$id.png"

    fun achievementFileName(id: String) = "olena-conquista-$id.png"

    /** Data como o site mostra: numérica, com ano de quatro dígitos. */
    internal fun dateText(epochMs: Long?): String? = epochMs?.let { ArcanaDates.numeric(it) }

    private fun DrawScope.cut(color: Color, vararg p: Float) = drawPath(Path().apply {
        moveTo(p[0], p[1])
        for (i in 2 until p.size step 2) lineTo(p[i], p[i + 1])
        close()
    }, color)

    private fun DrawScope.spark(x: Float, y: Float, size: Float, color: Color) =
        cut(color, x, y - size, x + size * .28f, y - size * .28f, x + size, y, x + size * .28f, y + size * .28f, x, y + size, x - size * .28f, y + size * .28f, x - size, y, x - size * .28f, y - size * .28f)

    /** Uma linha em letras de papel no meio do cartão, com até [tall] de altura e até [room] de largura. */
    private fun DrawScope.lettering(text: String, top: Float, tall: Float, room: Float, face: Color, depth: Color) {
        val height = tall * minOf(1f, room / paperTextWidth(text, tall, tall * .32f))
        drawPaperText(text, WIDTH / 2f, top + (tall - height) / 2f, height, height * .32f, GlyphColors(face, depth))
    }

    /** O título em uma linha, ou em duas quando em uma só ficaria miúdo. */
    private fun DrawScope.title(text: String, top: Float, face: Color, depth: Color) {
        val words = text.split(" ")
        if (words.size < 2 || paperTextWidth(text, 92f, 29f) <= 940f * 1.25f) return lettering(text, top + 40f, 92f, 940f, face, depth)
        val at = (1 until words.size).minBy { kotlin.math.abs(words.take(it).joinToString(" ").length - words.drop(it).joinToString(" ").length) }
        lettering(words.take(at).joinToString(" "), top, 84f, 940f, face, depth)
        lettering(words.drop(at).joinToString(" "), top + 100f, 84f, 940f, face, depth)
    }

    /** A carta grande no céu da noite, com a raridade em letras de papel e a marca embaixo. */
    fun arcana(context: Context, card: ArcanaCard, art: ImageBitmap?, owner: String, earnedAtMs: Long?): Bitmap {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val gold = Color(0xFFFACC15)
        draw(bitmap, canvas, 1f) {
            drawRect(Color(0xFF1B1428), Offset.Zero, Size(WIDTH.toFloat(), HEIGHT.toFloat()))
            // Os raios de papel saem de trás da carta.
            for (i in 0 until 12) {
                val a = Math.toRadians(i * 30.0 + 7)
                val b = Math.toRadians(i * 30.0 + 21)
                cut(if (i % 2 == 0) Color(0xFF2F2148) else Color(0xFF261B3B), 540f, 540f, 540f + 1400f * kotlin.math.cos(a).toFloat(), 540f + 1400f * kotlin.math.sin(a).toFloat(), 540f + 1400f * kotlin.math.cos(b).toFloat(), 540f + 1400f * kotlin.math.sin(b).toFloat())
            }
            cut(Color(0xFF3B1F75), 0f, 1040f, 250f, 930f, 470f, 1080f, 720f, 950f, 1080f, 1070f, 1080f, 1350f, 0f, 1350f)
            cut(Color(0xFF51259B), 0f, 1130f, 330f, 1040f, 610f, 1130f, 860f, 1050f, 1080f, 1120f, 1080f, 1350f, 0f, 1350f)
            cut(Color(0xFF6D28D9), 0f, 1130f, 330f, 1040f, 250f, 1350f, 0f, 1350f)
            for ((x, y, s) in listOf(Triple(110f, 190f, 26f), Triple(168f, 470f, 15f), Triple(92f, 760f, 20f), Triple(970f, 130f, 18f), Triple(925f, 400f, 28f), Triple(990f, 690f, 16f))) spark(x, y, s, gold)
            // A lua recortada, no alto.
            cut(Color(0xFFFFE88D), 948f, 214f, 1010f, 236f, 1034f, 296f, 1008f, 352f, 950f, 372f, 988f, 330f, 992f, 270f)
            val width = 540f
            val height = width * 598f / 348f
            val x = (WIDTH - width) / 2f
            drawRect(Color(0xFF0F0A1A), Offset(x + 12f, 78f), Size(width, height))
            drawRect(gold, Offset(x - 7f, 57f), Size(width + 14f, height + 14f))
            drawNested(canvas, x, 64f, width, height, density = width / 310f) { drawArcanaCard(card, art) }
            lettering(card.rarityLabel, 1030f, 74f, 900f, gold, Color(0xFF2A1458))
        }
        val paints = Paints(context)
        val cream = 0xFFFFF9EF.toInt()
        val date = dateText(earnedAtMs) ?: context.getString(R.string.arcana_date_missing)
        if (owner.isNotBlank()) paints.center(canvas, owner.take(80), 540f, 1166f, 36f, 800, cream, maxWidth = 900f)
        paints.center(canvas, context.getString(R.string.arcana_obtained_on) + ": " + date, 540f, 1210f, 27f, 600, cream, maxWidth = 900f)
        brand(canvas, context, 1250f)
        return bitmap
    }

    /** A conquista na ilha dela: a arte grande, o nome em letras de papel e, embaixo, quem ganhou e quando. */
    fun achievement(context: Context, entry: AchievementEntry, art: ImageBitmap?, owner: String, earnedAtMs: Long?): Bitmap {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val theme = theme(entry.theme)
        val face = Color(theme.face)
        val depth = Color(theme.depth)
        fun mix(a: Color, b: Color, t: Float) = androidx.compose.ui.graphics.lerp(a, b, t)
        draw(bitmap, canvas, 1f) {
            val cream = Color(0xFFFFF9EF)
            drawRect(mix(cream, face, .16f), Offset.Zero, Size(WIDTH.toFloat(), HEIGHT.toFloat()))
            for (i in 0 until 16 step 2) {
                val a = Math.toRadians(i * 22.5 - 5)
                val b = Math.toRadians(i * 22.5 + 17.5)
                cut(mix(cream, face, .26f), 540f, 400f, 540f + 1500f * kotlin.math.cos(a).toFloat(), 400f + 1500f * kotlin.math.sin(a).toFloat(), 540f + 1500f * kotlin.math.cos(b).toFloat(), 400f + 1500f * kotlin.math.sin(b).toFloat())
            }
            for ((x, y, s) in listOf(Triple(120f, 150f, 24f), Triple(955f, 210f, 30f), Triple(90f, 520f, 16f), Triple(985f, 560f, 18f))) spark(x, y, s, Color(0xFFFACC15))
            // A folha de baixo, com a dobra clara e a espessura.
            cut(depth, 0f, 742f, 300f, 700f, 800f, 748f, 1080f, 704f, 1080f, 1350f, 0f, 1350f)
            cut(face, 0f, 762f, 300f, 720f, 800f, 768f, 1080f, 724f, 1080f, 1350f, 0f, 1350f)
            cut(mix(face, Color.White, .14f), 0f, 762f, 300f, 720f, 470f, 736f, 150f, 1350f, 0f, 1350f)
            cut(depth.copy(alpha = .55f), 1080f, 1010f, 1080f, 1350f, 760f, 1350f)
            drawNested(canvas, 220f, 60f, 640f, 640f, density = 1f) { drawAchievementPlate(entry, art) }
            title(achievementTitle(entry), 800f, cream, mix(depth, Color.Black, .35f))
        }
        val paints = Paints(context)
        val cream = 0xFFFFF9EF.toInt()
        paints.center(canvas, entry.description.replace("{0}", entry.target.toString()), 540f, 1052f, 33f, 700, cream, maxWidth = 940f)
        val who = listOfNotNull(owner.take(80).takeIf { it.isNotBlank() }, dateText(earnedAtMs)).joinToString(", em ")
        if (who.isNotBlank()) paints.center(canvas, "Conquistado por $who".takeIf { owner.isNotBlank() } ?: "Conquistado em $who", 540f, 1112f, 29f, 600, cream, maxWidth = 940f)
        brand(canvas, context, 1212f)
        return bitmap
    }

    /** A plaquinha creme com o ícone da Olena e OLENASTUDY, no meio e perto do fim do cartão. */
    private fun brand(canvas: Canvas, context: Context, top: Float) {
        val tall = 48f
        val width = ShareCardPng.brandWidth(tall)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, ComposeCanvas(canvas), Size(WIDTH.toFloat(), HEIGHT.toFloat())) {
            val l = (WIDTH - width) / 2f - 30f
            val r = (WIDTH + width) / 2f + 30f
            fun plate(dy: Float, color: Color) = cut(color, l + 12f, top - 16f + dy, r, top - 16f + dy, r, top + tall + 6f + dy, r - 12f, top + tall + 18f + dy, l, top + tall + 18f + dy, l, top - 4f + dy)
            plate(7f, Color(0xFFCDB391))
            plate(0f, Color(0xFFFFF9EF))
        }
        ShareCardPng.drawBrand(canvas, context, (WIDTH - width) / 2f, top, tall)
    }

    /** Desenha com a API de desenho do Compose direto no bitmap, na densidade [density] (1 dp = 1 px do CSS do site). */
    private fun draw(bitmap: Bitmap, canvas: Canvas, density: Float, block: DrawScope.() -> Unit) {
        CanvasDrawScope().draw(Density(density), LayoutDirection.Ltr, ComposeCanvas(canvas), Size(bitmap.width.toFloat(), bitmap.height.toFloat()), block)
    }

    /** Um desenho de [width] x [height] com o canto em ([x], [y]), numa densidade própria (a carta é ampliada de 310 para 500). */
    private fun drawNested(canvas: Canvas, x: Float, y: Float, width: Float, height: Float, density: Float, block: DrawScope.() -> Unit) {
        canvas.save()
        canvas.translate(x, y)
        CanvasDrawScope().draw(Density(density), LayoutDirection.Ltr, ComposeCanvas(canvas), Size(width, height), block)
        canvas.restore()
    }

    /** Textos em Manrope no peso pedido, com o `maxWidth` do canvas do site (o texto se comprime para caber). */
    private class Paints(context: Context) {
        private val base: Typeface = try { context.resources.getFont(R.font.manrope_variable) } catch (_: Exception) { Typeface.DEFAULT }

        private fun paint(size: Float, weight: Int, color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).also {
            it.typeface = base
            it.fontVariationSettings = "'wght' $weight"
            it.textSize = size
            it.color = color
        }

        private fun fit(p: Paint, text: String, maxWidth: Float?) {
            if (maxWidth != null) {
                val width = p.measureText(text)
                if (width > maxWidth) p.textScaleX = maxWidth / width
            }
        }

        fun center(canvas: Canvas, text: String, x: Float, y: Float, size: Float, weight: Int, color: Int, maxWidth: Float? = null) {
            val p = paint(size, weight, color).also { it.textAlign = Paint.Align.CENTER }
            fit(p, text, maxWidth)
            canvas.drawText(text, x, y, p)
        }
    }
}
