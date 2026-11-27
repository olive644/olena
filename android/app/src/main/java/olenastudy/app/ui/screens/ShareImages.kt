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
import androidx.core.content.ContextCompat
import olenastudy.app.R
import olenastudy.app.data.achievements.AchievementEntry
import olenastudy.app.data.arcana.ArcanaCard
import olenastudy.app.data.arcana.ArcanaDates
import olenastudy.app.ui.components.GlyphColors
import olenastudy.app.ui.components.drawPaperWord
import androidx.compose.ui.graphics.Canvas as ComposeCanvas

/** Tema visual do card de compartilhar de uma conquista (`ACHIEVEMENT_THEMES` do site). */
internal data class ShareTheme(val label: String, val face: Int, val depth: Int)

/**
 * Os PNGs de compartilhar do site, de 1080 x 1350: `arcanaSharePng` (arcana-share-png.ts) e `achievementPng`
 * (achievement-png.ts), com as mesmas medidas, cores e textos. A carta e a placa são as mesmas funções de desenho da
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

    /** Raridade para o texto do card do Arcano: o rótulo do catálogo ("Comum", "Épica", "Lendária"). */
    fun arcana(context: Context, card: ArcanaCard, art: ImageBitmap?, owner: String, earnedAtMs: Long?): Bitmap {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        draw(bitmap, canvas, 1f) {
            drawRect(Color(0xFF17151C), Offset.Zero, Size(WIDTH.toFloat(), HEIGHT.toFloat()))
            fun cut(points: List<Pair<Float, Float>>, color: Color) {
                val path = Path().apply {
                    points.forEachIndexed { i, (x, y) -> if (i == 0) moveTo(x, y) else lineTo(x, y) }
                    close()
                }
                drawPath(path, color)
            }
            cut(listOf(0f to 0f, 310f to 0f, 0f to 300f), Color(0xFF51259B))
            cut(listOf(0f to 0f, 155f to 0f, 0f to 150f), Color(0xFF8B5CF6))
            cut(listOf(1080f to 1050f, 1080f to 1350f, 770f to 1350f), Color(0xFF51259B))
            cut(listOf(1080f to 1200f, 1080f to 1350f, 925f to 1350f), Color(0xFF6D28D9))
            for ((x, y, size) in listOf(Triple(136f, 415f, 20f), Triple(937f, 670f, 26f), Triple(149f, 902f, 15f), Triple(928f, 245f, 17f))) {
                cut(
                    listOf(
                        x to y - size, x + size * .3f to y - size * .3f, x + size to y, x + size * .3f to y + size * .3f,
                        x to y + size, x - size * .3f to y + size * .3f, x - size to y, x - size * .3f to y - size * .3f,
                    ),
                    Color(0xFFFACC15),
                )
            }
            // A carta de 500 de largura com a sombra deslocada (4, 9), no mesmo enquadramento do site.
            val width = 500f
            val height = width * 598f / 348f
            val x = (WIDTH - width) / 2f
            val y = 126f
            drawRect(Color(0xFF6D28D9), Offset(x + 4f, y + 9f), Size(width, height))
            drawNested(canvas, x, y, width, height, density = width / 310f) { drawArcanaCard(card, art) }
            drawNested(canvas, 325f, 1219f, 530f, 84f, density = 1f) {
                val scale = minOf(530f / 660f, 84f / 104f)
                drawPaperWord("OLENASTUDY", 0f, 0f, scale, GlyphColors(face = Color(0xFFFACC15), depth = Color(0xFF6D28D9)))
            }
        }
        val paints = Paints(context)
        paints.center(canvas, card.rarityLabel, 540f, 1050f, 30f, 800, 0xFFFACC15.toInt())
        if (owner.isNotBlank()) paints.center(canvas, owner.take(80), 540f, 1103f, 28f, 700, 0xFFFFF9EF.toInt(), maxWidth = 840f)
        val date = dateText(earnedAtMs) ?: context.getString(R.string.arcana_date_missing)
        paints.center(canvas, context.getString(R.string.arcana_obtained_on) + ": " + date, 540f, 1143f, 23f, 500, 0xFFFFF9EF.toInt(), maxWidth = 840f)
        drawIcon(context, canvas, 222f, 1211f, 78f)
        return bitmap
    }

    fun achievement(context: Context, entry: AchievementEntry, art: ImageBitmap?, owner: String, earnedAtMs: Long?): Bitmap {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val theme = theme(entry.theme)
        val backgroundId = context.resources.getIdentifier("art_share_bg_" + entry.theme.ifBlank { "mathematics" }, "drawable", context.packageName)
        ContextCompat.getDrawable(context, if (backgroundId != 0) backgroundId else R.drawable.art_share_bg_mathematics)?.apply {
            setBounds(0, 0, WIDTH, HEIGHT)
            draw(canvas)
        }
        draw(bitmap, canvas, 1f) {
            drawNested(canvas, 270f, 190f, 540f, 540f, density = 1f) { drawAchievementPlate(entry, art) }
            drawNested(canvas, 330f, 1170f, 530f, 84f, density = 1f) {
                val scale = minOf(530f / 660f, 84f / 104f)
                drawPaperWord("OLENASTUDY", 0f, 0f, scale, GlyphColors(face = Color(theme.face), depth = Color(theme.depth)))
            }
        }
        val paints = Paints(context)
        paints.left(canvas, theme.label, 55f, 70f, 28f, 700, 0xFFFFF9EF.toInt())
        val ink = 0xFF292432.toInt()
        paints.center(canvas, context.getString(R.string.achievements_share_reached), 540f, 820f, 40f, 700, ink, maxWidth = 920f)
        paints.center(canvas, achievementTitle(entry), 540f, 895f, 48f, 800, ink, maxWidth = 920f)
        paints.center(canvas, entry.description.replace("{0}", entry.target.toString()), 540f, 965f, 28f, 500, ink, maxWidth = 920f)
        if (owner.isNotBlank()) paints.center(canvas, owner.take(80), 540f, 1030f, 30f, 700, ink, maxWidth = 920f)
        dateText(earnedAtMs)?.let { paints.center(canvas, it, 540f, 1080f, 26f, 500, ink, maxWidth = 920f) }
        drawIcon(context, canvas, 220f, 1162f, 90f)
        return bitmap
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

    /** O ícone do app (o `olena-favicon-180.png` do site) no quadrado de [side] com o canto em ([x], [y]). */
    private fun drawIcon(context: Context, canvas: Canvas, x: Float, y: Float, side: Float) {
        val icon = try {
            context.packageManager.getApplicationIcon(context.packageName)
        } catch (_: Exception) {
            null
        } ?: return
        icon.setBounds(x.toInt(), y.toInt(), (x + side).toInt(), (y + side).toInt())
        icon.draw(canvas)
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

        fun left(canvas: Canvas, text: String, x: Float, y: Float, size: Float, weight: Int, color: Int) {
            canvas.drawText(text, x, y, paint(size, weight, color))
        }
    }
}
