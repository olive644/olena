package olenastudy.app.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import olenastudy.app.R
import olenastudy.app.domain.profile.AvatarComposition
import olenastudy.app.domain.profile.AvatarFraming
import olenastudy.app.domain.profile.AvatarLayers
import olenastudy.app.domain.profile.ProfileLook
import olenastudy.app.domain.qr.QrCode
import olenastudy.app.domain.qr.QrLevel
import olenastudy.app.ui.components.AvatarDrawPlan
import olenastudy.app.ui.components.drawAvatar
import olenastudy.app.ui.components.GlyphColors
import olenastudy.app.ui.components.drawPaperText
import olenastudy.app.ui.components.paperDigitRes
import olenastudy.app.ui.components.paperTextWidth
import kotlin.math.max

/**
 * PNG do cartão do perfil, no mesmo desenho da prévia: um painel grande com o header escolhido e o avatar de corpo
 * (busto) apoiado na borda de baixo, o selo de nível no canto, e embaixo o nome, o @, as etiquetas e a marca à
 * esquerda com o QR à direita. Conquistas e cartas destacadas vêm depois, com os mesmos dados da prévia.
 * Tela de 720 x 960 (1160 com cartas).
 */
object ShareCardPng {
    private const val W = 720
    private val Cream = Color.parseColor("#FFF9EF")
    private val Ink = Color.parseColor("#292432")
    private val Muted = Color.parseColor("#51465D")
    private val Purple = Color.parseColor("#7C3AED")

    /** Posições fixas do cartão, usadas também pelos testes. */
    internal val Panel = RectF(32f, 32f, 688f, 528f)
    internal const val QR_X = 456f
    internal const val QR_Y = 556f
    internal const val QR_SIZE = 224f
    /** Topo da primeira linha de etiquetas, ao lado do nome (linha de base em 604). */
    internal const val LABELS_TOP = 574f
    internal const val BRAND_TOP = 676f
    internal const val BRAND_LETTER_SVG_HEIGHT = 56f
    internal const val BRAND = "OLENASTUDY"
    internal const val ACHIEVEMENTS_TOP = 806f
    internal const val CARDS_TOP_AFTER_ACHIEVEMENTS = 906f

    fun render(context: Context, name: String, username: String, look: ProfileLook, link: String, level: Int? = null,
        details: ProfileShareDetails = ProfileShareDetails.Empty, avatar: AvatarComposition = AvatarComposition.Default,
    ): Bitmap {
        check(!details.unavailableHighlights) { "Highlight catalog unavailable" }
        // A requested real highlight must not silently disappear from the exported card.
        val cardArt = details.cards.associate { it.id to requireNotNull(loadArcanaArt(context, it, full = false)) { "Card art unavailable" } }
        val achievementArt = details.achievements.associate { it.id to requireNotNull(loadAchievementArt(context, it, full = true)) { "Achievement art unavailable" } }
        val height = details.pngHeight
        val effectiveLevel = (details.level ?: level)?.takeIf { it > 0 }
        val bitmap = Bitmap.createBitmap(W, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val res = context.resources
        val base = try { res.getFont(R.font.manrope_variable) } catch (_: Exception) { Typeface.DEFAULT }
        val smooth = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
        fun text(size: Float, weight: Int, color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).also {
            it.typeface = base
            it.fontVariationSettings = "'wght' $weight"
            it.textSize = size
            it.color = color
        }
        fun bitmapOf(@DrawableRes id: Int): Bitmap? = BitmapFactory.decodeResource(res, id)
        fun idOf(name: String): Int = res.getIdentifier(name, "drawable", context.packageName)

        canvas.drawColor(Cream)


        // Painel arredondado com o header recortado ao centro e o avatar apoiado na borda de baixo.
        val radius = 32f
        val panelClip = Path().apply { addRoundRect(Panel, radius, radius, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(panelClip)
        val coverRes = if (look.coverId == "helena") R.drawable.ic_profile_cover else idOf("art_cover_${look.coverId}").takeIf { it != 0 } ?: R.drawable.ic_profile_cover
        res.getDrawable(coverRes, context.theme)?.let { cover ->
            val natW = if (cover.intrinsicWidth > 0) cover.intrinsicWidth.toFloat() else 1200f
            val natH = if (cover.intrinsicHeight > 0) cover.intrinsicHeight.toFloat() else 320f
            val scale = max(Panel.width() / natW, Panel.height() / natH)
            val dw = natW * scale
            val dh = natH * scale
            val left = Panel.left + (Panel.width() - dw) / 2f
            val top = Panel.top + (Panel.height() - dh) / 2f
            cover.setBounds(left.toInt(), top.toInt(), (left + dw).toInt(), (top + dh).toInt())
            cover.draw(canvas)
        }
        val avatarHeight = 440f
        drawAvatarBust(canvas, context, avatar, (W - avatarHeight * AvatarLayers.BUST_WIDTH / AvatarLayers.BUST_HEIGHT) / 2f, Panel.bottom - avatarHeight, avatarHeight)
        canvas.restore()

        // Selo de nível no canto de baixo do painel: pentágono amarelo com sombra, "NV" e os dígitos de papel.
        effectiveLevel?.let { currentLevel ->
            val scale = 360f / 140f
            val digits = currentLevel.toString().toList()
            val digitHeight = 22f * scale
            val digitWidth = digitHeight * 66f / 98f
            val nv = text(0.55f * 16f * scale, 900, Ink)
            val nvWidth = nv.measureText("NV")
            val content = nvWidth + 3f * scale + digits.size * digitWidth
            val width = max(44f * scale, content + 16f * scale)
            val height = 42f * scale
            val left = Panel.right - 24f - width
            val top = Panel.bottom - 24f - height
            fun pentagon(shift: Float) = Path().apply {
                moveTo(left + width * 0.12f, top + shift)
                lineTo(left + width * 0.9f, top + shift)
                lineTo(left + width, top + height * 0.7f + shift)
                lineTo(left + width * 0.5f, top + height + shift)
                lineTo(left, top + height * 0.7f + shift)
                close()
            }
            canvas.drawPath(pentagon(3f * scale), Paint(Paint.ANTI_ALIAS_FLAG).also { it.color = Color.parseColor("#B88C13") })
            canvas.drawPath(pentagon(0f), Paint(Paint.ANTI_ALIAS_FLAG).also { it.color = Color.parseColor("#FACC15") })
            val start = left + (width - content) / 2f
            val fm = nv.fontMetrics
            canvas.drawText("NV", start, top + height / 2f - (fm.ascent + fm.descent) / 2f, nv)
            digits.forEachIndexed { index, digit ->
                bitmapOf(paperDigitRes(digit - '0', false))?.let {
                    val x = start + nvWidth + 3f * scale + index * digitWidth
                    canvas.drawBitmap(it, null, RectF(x, top + (height - digitHeight) / 2f, x + digitWidth, top + (height + digitHeight) / 2f), smooth)
                }
            }
        }

        // Nome (de 48 px até caber), com as etiquetas pequenas logo à direita dele, depois o @ e a marca.
        val textRight = QR_X - 28f
        val labelFont = 7f * 2.2f
        val labelGap = 3f * 2.2f
        val labelTracking = labelFont * .08f
        val labelHeight = labelFont * 1.2f + 4f * 2.2f
        val labelPaints = details.labels.map { text(labelFont, 900, it.ink.toInt()) }
        val labelWidths = details.labels.mapIndexed { i, label ->
            val widths = label.text.map { labelPaints[i].measureText(it.toString()) }
            widths.sum() + labelTracking * (widths.size - 1) + 10f * 2.2f
        }
        // O nome deixa lugar para pelo menos a primeira etiqueta; as outras quebram em linhas na mesma coluna.
        val reserve = if (labelWidths.isEmpty()) 0f else labelWidths.first() + 14f
        var size = 48
        var namePaint: Paint
        do {
            namePaint = text((size--).toFloat(), 800, Ink)
        } while (namePaint.measureText(name) > textRight - 40f - reserve && size > 18)
        canvas.drawText(name, 40f, 604f, namePaint)
        if (username.isNotBlank()) canvas.drawText("@$username", 40f, 642f, text(24f, 600, Muted))
        if (details.labels.isNotEmpty()) {
            val startX = 40f + namePaint.measureText(name) + 14f
            var x = startX
            var top = LABELS_TOP
            details.labels.forEachIndexed { index, label ->
                val labelPaint = labelPaints[index]
                val width = labelWidths[index]
                if (x + width > textRight && x > startX) { x = startX; top += labelHeight + labelGap }
                val save = canvas.save()
                val cut = Path().apply {
                    moveTo(x + width * .07f, top); lineTo(x + width, top); lineTo(x + width, top + labelHeight * .75f)
                    lineTo(x + width * .93f, top + labelHeight); lineTo(x, top + labelHeight)
                    lineTo(x, top + labelHeight * .25f); close()
                }
                canvas.clipPath(cut)
                canvas.drawRect(x, top, x + width, top + labelHeight, Paint().apply { color = label.face.toInt() })
                canvas.drawRect(x, top + labelHeight - 4.4f, x + width, top + labelHeight, Paint().apply { color = label.shade.toInt() })
                canvas.restoreToCount(save)
                var letterX = x + 5f * 2.2f
                val fm = labelPaint.fontMetrics
                val y = top + (labelHeight - 4.4f) / 2f - (fm.ascent + fm.descent) / 2f + 1f
                label.text.forEach { char ->
                    canvas.drawText(char.toString(), letterX, y, labelPaint)
                    letterX += labelPaint.measureText(char.toString()) + labelTracking
                }
                x += width + labelGap
            }
        }
        // OLENASTUDY em letras de papel, as mesmas do nome no perfil, alinhado à esquerda.
        val brandSvg = BRAND_LETTER_SVG_HEIGHT
        val brandWidth = paperTextWidth(BRAND, brandSvg, brandSvg * .3f)
        miniature(canvas, 40f, BRAND_TOP, brandWidth, brandSvg) { drawPaperText(BRAND, brandWidth / 2f, 0f, brandSvg, brandSvg * .3f, BrandLettering) }

        drawQr(canvas, context, link)

        details.achievements.forEachIndexed { index, entry ->
            miniature(canvas, 40f + index * 98f, ACHIEVEMENTS_TOP, 88f, 88f) { drawAchievementPlate(entry, achievementArt.getValue(entry.id)) }
        }
        val cardsTop = if (details.achievements.isEmpty()) ACHIEVEMENTS_TOP else CARDS_TOP_AFTER_ACHIEVEMENTS
        details.cards.forEachIndexed { index, card ->
            val x = 40f + index * 108f
            val cardHeight = 90f * 598f / 348f
            canvas.drawRect(x + 1f, cardsTop + 4f, x + 91f, cardsTop + 4f + cardHeight, Paint().apply { color = Color.parseColor("#6D28D9") })
            miniature(canvas, x, cardsTop, 90f, cardHeight) { drawArcanaCard(card, cardArt.getValue(card.id), thumbnail = true) }
        }
        return bitmap
    }

    /**
     * Painel arredondado com o header escolhido recortado ao centro e o avatar de corpo subindo da borda de baixo,
     * cortado no limite do header (o mesmo desenho do cartão do perfil).
     */
    internal fun drawCoverPanel(canvas: Canvas, context: Context, look: ProfileLook, avatar: AvatarComposition, panel: RectF, avatarHeight: Float) {
        val res = context.resources
        val radius = 32f
        canvas.save()
        canvas.clipPath(Path().apply { addRoundRect(panel, radius, radius, Path.Direction.CW) })
        val coverRes = if (look.coverId == "helena") R.drawable.ic_profile_cover
            else res.getIdentifier("art_cover_${look.coverId}", "drawable", context.packageName).takeIf { it != 0 } ?: R.drawable.ic_profile_cover
        res.getDrawable(coverRes, context.theme)?.let { cover ->
            val natW = if (cover.intrinsicWidth > 0) cover.intrinsicWidth.toFloat() else 1200f
            val natH = if (cover.intrinsicHeight > 0) cover.intrinsicHeight.toFloat() else 320f
            val scale = max(panel.width() / natW, panel.height() / natH)
            val dw = natW * scale
            val dh = natH * scale
            val left = panel.left + (panel.width() - dw) / 2f
            val top = panel.top + (panel.height() - dh) / 2f
            cover.setBounds(left.toInt(), top.toInt(), (left + dw).toInt(), (top + dh).toInt())
            cover.draw(canvas)
        }
        val avatarWidth = avatarHeight * AvatarLayers.BUST_WIDTH / AvatarLayers.BUST_HEIGHT
        drawAvatarBust(canvas, context, avatar, panel.centerX() - avatarWidth / 2f, panel.bottom - avatarHeight, avatarHeight)
        canvas.restore()
    }

    /** Largura da marca: favicon, espaço e OLENASTUDY em letras de papel com [letterHeight] de altura de SVG. */
    internal fun brandWidth(letterHeight: Float): Float = letterHeight * 1.15f + letterHeight * .3f + paperTextWidth(BRAND, letterHeight, letterHeight * .3f)

    /** A marca do site: o favicon da Olena à esquerda e OLENASTUDY nas letras de papel originais, começando em [left]. */
    internal fun drawBrand(canvas: Canvas, context: Context, left: Float, top: Float, letterHeight: Float) {
        val icon = letterHeight * 1.15f
        val iconTop = top + (letterHeight - icon) / 2f
        BitmapFactory.decodeResource(context.resources, R.drawable.art_olena_favicon)?.let { favicon ->
            val rect = RectF(left, iconTop, left + icon, iconTop + icon)
            canvas.save()
            canvas.clipPath(Path().apply { addRoundRect(rect, icon * .22f, icon * .22f, Path.Direction.CW) })
            canvas.drawBitmap(favicon, null, rect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
            favicon.recycle()
        }
        val textLeft = left + icon + letterHeight * .3f
        val width = paperTextWidth(BRAND, letterHeight, letterHeight * .3f)
        miniature(canvas, textLeft, top, width, letterHeight) { drawPaperText(BRAND, width / 2f, 0f, letterHeight, letterHeight * .3f, BrandLettering) }
    }

    /** Avatar de corpo (busto) com o canto de cima à esquerda em ([left], [top]) e a altura dada, sem distorcer. */
    internal fun drawAvatarBust(canvas: Canvas, context: Context, avatar: AvatarComposition, left: Float, top: Float, height: Float) {
        val plan = AvatarDrawPlan.load(context, avatar, AvatarFraming.Bust)
        miniature(canvas, left, top, height * AvatarLayers.BUST_WIDTH / AvatarLayers.BUST_HEIGHT, height) { drawAvatar(plan) }
    }

    /** The same DrawScope functions as preview/gallery, at CSS pixel density. */
    private fun miniature(canvas: Canvas, x: Float, y: Float, width: Float, height: Float, draw: DrawScope.() -> Unit) {
        val saved = canvas.save()
        try {
            canvas.translate(x, y)
            CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, ComposeCanvas(canvas), Size(width, height), draw)
        } finally { canvas.restoreToCount(saved) }
    }

    /** QR em ([QR_X], [QR_Y]): células arredondadas, três finders de papel e a estrela no centro. */
    private fun drawQr(canvas: Canvas, context: Context, link: String) {
        val matrix = QrCode.encode(link, QrLevel.H)
        val count = matrix.size
        val total = QR_SIZE
        val quiet = total * 4f / (count + 8)
        val cell = (total - quiet * 2f) / count
        val ox = QR_X
        val oy = QR_Y
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = Cream
        canvas.drawRect(ox, oy, ox + total, oy + total, paint)
        paint.color = Ink
        for (row in 0 until count) for (column in 0 until count) {
            val inFinder = (row < 7 && column < 7) || (row < 7 && column >= count - 7) || (row >= count - 7 && column < 7)
            if (inFinder || !matrix.dark(row, column)) continue
            val x = ox + quiet + column * cell
            val y = oy + quiet + row * cell
            canvas.drawRoundRect(RectF(x, y, x + cell, y + cell), cell * 0.18f, cell * 0.18f, paint)
        }
        for ((column, row) in listOf(0 to 0, count - 7 to 0, 0 to count - 7)) {
            val x = ox + quiet + column * cell
            val y = oy + quiet + row * cell
            fun square(dx: Float, dy: Float, side: Float, color: Int, radius: Float) {
                paint.color = color
                canvas.drawRoundRect(RectF(x + dx, y + dy, x + dx + side, y + dy + side), radius, radius, paint)
            }
            square(0f, 0f, cell * 7, Color.parseColor("#0B5C66"), cell * 0.12f)
            square(cell, cell, cell * 5, Cream, cell * 0.1f)
            square(cell * 2, cell * 2, cell * 3, Ink, cell * 0.08f)
        }
        val logoSize = total * (1f - 8f / (count + 8)) * 0.24f
        BitmapFactory.decodeResource(context.resources, R.drawable.art_friends_logo)?.let {
            val left = ox + (total - logoSize) / 2f
            val top = oy + (total - logoSize) / 2f
            canvas.drawBitmap(it, null, RectF(left, top, left + logoSize, top + logoSize), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        }
    }
}

/** Cores da marca OLENASTUDY em letras de papel: face roxa da marca e profundidade escura, no cartão e no PNG. */
internal val BrandLettering = GlyphColors(androidx.compose.ui.graphics.Color(0xFF7C3AED), androidx.compose.ui.graphics.Color(0xFF17151C))
