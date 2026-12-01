package olenastudy.app.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import olenastudy.app.data.arcana.ArcanaCard
import olenastudy.app.data.arcana.ArcanaCatalog
import olenastudy.app.ui.components.GlyphColors
import olenastudy.app.ui.components.drawPaperDigits
import olenastudy.app.ui.components.drawPaperText
import olenastudy.app.ui.components.paperTextWidth

/** Proporção da carta do site (`.arcana-paper`: 348 x 598). */
internal const val ARCANA_CARD_ASPECT = 348f / 598f

private val CardYellow = Color(0xFFFACC15)
private val CardPurple = Color(0xFF6D28D9)
private val CardInk = Color(0xFF17151C)

/** Decodifica a arte ink da carta (pode rodar fora da tela principal): miniatura de 360 x 540 ou completa de 900 x 1350. */
internal fun loadArcanaArt(context: android.content.Context, card: ArcanaCard, full: Boolean): ImageBitmap? =
    try {
        context.assets.open(ArcanaCatalog.inkPath(card, full)).use { BitmapFactory.decodeStream(it) }?.asImageBitmap()
    } catch (_: Exception) {
        null
    }

/** Arte ink da carta como bitmap: a miniatura de 360 x 540 na galeria, a completa de 900 x 1350 na inspeção. */
@Composable
internal fun rememberArcanaArt(card: ArcanaCard, full: Boolean): ImageBitmap? {
    val context = LocalContext.current
    return remember(card.id, full) { loadArcanaArt(context, card, full) }
}

/**
 * A carta de Arcano do site (`ArcanaCardPrototype`), desenhada no app: moldura de papel amarela com a sombra roxa,
 * a arte ink recortada em cobertura, o número (ou algarismo romano) com o losango roxo, o nome com as estrelas e o
 * canto dobrado. Medidas em dp = px do CSS (`arcana-card-prototype.css`); em miniatura valem as de
 * `profile-cards.css` (3 dp de borda, índice e título proporcionais à largura, como `cqw`).
 *
 * [muted] é a carta ainda não obtida: opacidade 0,45 e saturação 0,3, como no site. [back] mostra o verso.
 */
@Composable
internal fun ArcanaCardView(
    card: ArcanaCard,
    art: ImageBitmap?,
    modifier: Modifier = Modifier,
    thumbnail: Boolean = false,
    muted: Boolean = false,
    back: Boolean = false,
    describe: Boolean = true,
) {
    Canvas(
        modifier
            .aspectRatio(ARCANA_CARD_ASPECT)
            .then(if (describe) Modifier.semantics { contentDescription = if (back) "Verso das cartas de arcano Olena" else "${card.mark}, ${card.name}." } else Modifier),
    ) {
        if (muted) {
            val layer = Paint().apply {
                alpha = .45f
                colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(.3f) })
            }
            drawContext.canvas.saveLayer(Rect(-8.dp.toPx(), -8.dp.toPx(), size.width + 8.dp.toPx(), size.height + 12.dp.toPx()), layer)
            drawArcanaCard(card, art, thumbnail, back)
            drawContext.canvas.restore()
        } else {
            drawArcanaCard(card, art, thumbnail, back)
        }
    }
}

/** A carta inteira no tamanho do [DrawScope]; usada pelo [ArcanaCardView] e pelo PNG de compartilhar. */
internal fun DrawScope.drawArcanaCard(card: ArcanaCard, art: ImageBitmap?, thumbnail: Boolean = false, back: Boolean = false) {
    val d = 1.dp.toPx()
    val w = size.width
    val h = size.height
    val shadowY = (if (thumbnail) 3f else 4f) * d
    val corners = RoundRect(Rect(0f, 0f, w, h), CornerRadius(3 * d), CornerRadius(11 * d), CornerRadius(3 * d), CornerRadius(8 * d))
    val shape = Path().apply { addRoundRect(corners) }
    // Sombra de 1 x 4 dp (3 em miniatura) na cor do roxo, e o papel amarelo por cima.
    withTransform({ translate(1 * d, shadowY) }) { drawPath(shape, CardPurple) }
    drawPath(shape, CardYellow)
    val pad = (if (thumbnail) 3f else 10f) * d
    if (back) {
        drawBack(pad, w, h, d)
    } else {
        drawFront(card, art, thumbnail, pad, w, h, d)
    }
    // Canto dobrado: 17 dp (6 em miniatura), roxo, no canto inferior direito.
    val fold = (if (thumbnail) 6f else 17f) * d
    drawPath(Path().apply { moveTo(w, h - fold); lineTo(w, h); lineTo(w - fold, h); close() }, CardPurple)
}

private fun DrawScope.drawFront(card: ArcanaCard, art: ImageBitmap?, thumbnail: Boolean, pad: Float, w: Float, h: Float, d: Float) {
    val titleHeight = if (thumbnail) .15f * w else 49f * d
    val scene = Rect(pad, pad, w - pad, h - titleHeight)
    val sceneShape = Path().apply { addRoundRect(RoundRect(scene, CornerRadius(3 * d), CornerRadius(5 * d), CornerRadius(0f), CornerRadius(0f))) }
    drawPath(sceneShape, CardInk)
    clipPath(sceneShape) {
        if (art != null) drawCover(art, scene)
        drawIndex(card.mark, thumbnail, scene, w, d)
    }
    // Título: estrela roxa, nome em letras de papel (altura min(26, 430/letras) dp), estrela roxa.
    val ink = GlyphColors(face = CardInk, depth = CardPurple, fold = CardPurple, edge = CardInk)
    val letters = (if (thumbnail) .05f * w else (minOf(26f, 430f / card.name.length.coerceAtLeast(1))) * d)
    val starSize = (if (thumbnail) .04f * w else 13f * d)
    val gap = if (thumbnail) .02f * w else 15f * d
    val wordGap = 8f * d
    val textWidth = paperTextWidth(card.name, letters, wordGap)
    val centerY = h - titleHeight / 2f
    val total = starSize + gap + textWidth + gap + starSize
    val left = w / 2f - total / 2f
    drawStar(left + starSize / 2f, centerY, starSize)
    drawPaperText(card.name, left + starSize + gap + textWidth / 2f, centerY - letters / 2f, letters, wordGap, ink)
    drawStar(left + total - starSize / 2f, centerY, starSize)
}

/** A arte cobre a cena (`object-fit: cover`, centrada): recorta o excesso da imagem, sem esticar. */
private fun DrawScope.drawCover(art: ImageBitmap, target: Rect) {
    val targetRatio = target.width / target.height
    val imageRatio = art.width.toFloat() / art.height.toFloat()
    val srcWidth: Int
    val srcHeight: Int
    if (imageRatio > targetRatio) {
        srcHeight = art.height
        srcWidth = (art.height * targetRatio).toInt()
    } else {
        srcWidth = art.width
        srcHeight = (art.width / targetRatio).toInt()
    }
    drawImage(
        image = art,
        srcOffset = IntOffset((art.width - srcWidth) / 2, (art.height - srcHeight) / 2),
        srcSize = IntSize(srcWidth, srcHeight),
        dstOffset = IntOffset(target.left.toInt(), target.top.toInt()),
        dstSize = IntSize(target.width.toInt(), target.height.toInt()),
        filterQuality = FilterQuality.High,
    )
}

/** Número ou algarismo romano no topo da cena, com o losango roxo de 30 x 2 dp embaixo. */
private fun DrawScope.drawIndex(mark: String, thumbnail: Boolean, scene: Rect, w: Float, d: Float) {
    val isNumber = mark.isNotEmpty() && mark.all { it in '0'..'9' }
    val topPad = (if (thumbnail) 2f else 7f) * d
    val top = scene.top + (if (thumbnail) 2f else 8f) * d + topPad
    val centerX = (scene.left + scene.right) / 2f
    // Em número a altura é a do dígito; em letras é a do SVG do título (altura 23 dp, ou 7% da largura).
    val height = if (thumbnail) .07f * w else 23f * d
    val colors = GlyphColors(face = CardYellow, depth = CardPurple, fold = CardYellow, edge = CardPurple)
    if (isNumber) drawPaperDigits(mark, centerX, top, height, colors) else drawPaperText(mark, centerX, top, height, 0f, colors)
    val lineTop = top + height + 5f * d
    val line = Path().apply {
        moveTo(centerX - 15 * d, lineTop + 1 * d)
        lineTo(centerX, lineTop)
        lineTo(centerX + 15 * d, lineTop + 1 * d)
        lineTo(centerX, lineTop + 2 * d)
        close()
    }
    drawPath(line, CardPurple)
}

/** Estrela de quatro pontas "✦" do título, em roxo. */
private fun DrawScope.drawStar(cx: Float, cy: Float, size: Float) {
    val r = size / 2f
    val k = r * .28f
    val star = Path().apply {
        moveTo(cx, cy - r)
        lineTo(cx + k, cy - k)
        lineTo(cx + r, cy)
        lineTo(cx + k, cy + k)
        lineTo(cx, cy + r)
        lineTo(cx - k, cy + k)
        lineTo(cx - r, cy)
        lineTo(cx - k, cy - k)
        close()
    }
    drawPath(star, CardPurple)
}

private val backMoonTop by lazy { PathParser().parsePathString("M167 91c-60 0-85 76-38 112-27-11-45-37-45-66 0-45 36-81 81-81 45 0 81 36 81 81 0 29-18 55-45 66 47-36 22-112-34-112Z").toPath() }
private val backMoonBottom by lazy { PathParser().parsePathString("M167 493c-60 0-85-76-38-112-27 11-45 37-45 66 0 45 36 81 81 81 45 0 81-36 81-81 0-29-18-55-45-66 47 36 22 112-34 112Z").toPath() }
private val backStar by lazy { PathParser().parsePathString("m167 243 10 34 35-20-20 35 34 10-34 10 20 35-35-20-10 34-10-34-35 20 20-35-34-10 34-10-20-35 35 20Z").toPath() }
private val backFrame by lazy { PathParser().parsePathString("M13 13h308v558H13Z").toPath() }
private val backFrameInner by lazy { PathParser().parsePathString("M23 23h288v538H23Z").toPath() }
private val backDiamond by lazy { PathParser().parsePathString("m167 218 74 74-74 74-74-74Z").toPath() }
private val backCore by lazy { PathParser().parsePathString("m167 282 10 20-10 20-10-20Z").toPath() }

/** Verso simétrico com luas e estrela de papel (o SVG de 334 x 584 do site). */
private fun DrawScope.drawBack(pad: Float, w: Float, h: Float, d: Float) {
    val inner = Rect(pad, pad, w - pad, h - pad)
    val scale = minOf(inner.width / 334f, inner.height / 584f)
    val shape = Path().apply { addRoundRect(RoundRect(inner, CornerRadius(3 * d), CornerRadius(5 * d), CornerRadius(3 * d), CornerRadius(5 * d))) }
    clipPath(shape) {
        withTransform({
            translate(inner.left + (inner.width - 334f * scale) / 2f, inner.top + (inner.height - 584f * scale) / 2f)
            scale(scale, scale, Offset.Zero)
        }) {
            drawRect(CardInk, Offset.Zero, Size(334f, 584f))
            drawPath(backFrame, CardPurple, style = Stroke(2f))
            drawPath(backFrameInner, CardYellow, style = Stroke(1f))
            drawPath(backMoonTop, CardPurple)
            drawPath(backMoonBottom, CardPurple)
            drawPath(backDiamond, Color(0xFF8B5CF6), style = Stroke(2f))
            drawPath(backStar, CardYellow)
            drawPath(backCore, CardInk)
        }
    }
}
