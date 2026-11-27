package olenastudy.app.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import olenastudy.app.data.achievements.AchievementEntry
import olenastudy.app.ui.components.GlyphColors
import olenastudy.app.ui.components.drawPaperDigit

private val NumberColors = GlyphColors(face = Color(0xFF292432), depth = Color(0xFF17131D), fold = Color(0xFF51465D), edge = Color(0xFF211B29))

/** Decodifica a arte da conquista (pode rodar fora da tela principal): miniatura de 256 px ou completa de 512 px. */
internal fun loadAchievementArt(context: android.content.Context, entry: AchievementEntry, full: Boolean): ImageBitmap? =
    try {
        context.assets.open((if (full) "ach-art/" else "ach-art-thumb/") + entry.tab + "/" + entry.art + ".webp").use { BitmapFactory.decodeStream(it) }?.asImageBitmap()
    } catch (_: Exception) {
        null
    }

/** Arte da conquista: miniatura de 256 px na galeria ou a completa de 512 px na inspeção. */
@Composable
internal fun rememberAchievementArt(entry: AchievementEntry, full: Boolean): ImageBitmap? {
    val context = LocalContext.current
    return remember(entry.id, full) { loadAchievementArt(context, entry, full) }
}

/**
 * `AchievementArt` do site: a placa de 160 x 160 com o número da meta desenhado em dígitos de papel por cima.
 * Gerais usam dígitos de 12 x 18 na altura 109; as demais, 14 x 21 na altura do catálogo (115 em matemática, a
 * altura da placa em inglês). [locked] é a conquista ainda não obtida: cinza e opacidade 0,36, como no site.
 */
@Composable
internal fun AchievementArtView(entry: AchievementEntry, art: ImageBitmap?, modifier: Modifier = Modifier, locked: Boolean = false) {
    Canvas(modifier.aspectRatio(1f)) {
        if (locked) {
            val layer = Paint().apply {
                alpha = .36f
                colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
            }
            drawContext.canvas.saveLayer(Rect(0f, 0f, size.width, size.height), layer)
            drawAchievementPlate(entry, art)
            drawContext.canvas.restore()
        } else {
            drawAchievementPlate(entry, art)
        }
    }
}

/** A placa de 160 x 160 e o número no tamanho do [DrawScope]; usada pelo [AchievementArtView] e pelo PNG de compartilhar. */
internal fun DrawScope.drawAchievementPlate(entry: AchievementEntry, art: ImageBitmap?) {
    val unit = size.width / 160f
    if (art != null) {
        // Cabe inteira e centrada (preserveAspectRatio meet); as placas são quadradas.
        val side = minOf(size.width, size.height)
        drawImage(
            image = art,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(art.width, art.height),
            dstOffset = IntOffset(((size.width - side) / 2f).toInt(), ((size.height - side) / 2f).toInt()),
            dstSize = IntSize(side.toInt(), side.toInt()),
            filterQuality = FilterQuality.High,
        )
    }
    val general = entry.tab == "general"
    val digits = entry.target.toString()
    // O <use> do site é largura x altura 12 x 18 (gerais) ou 14 x 21 e encaixa o dígito de 66 x 98 pela largura.
    val width = if (general) 12f else 14f
    val height = width * 98f / 66f
    digits.forEachIndexed { index, digit ->
        val x = if (general) 80f - digits.length * 6f + index * 12f else 80f - digits.length * 7f + index * 14f
        drawPaperDigit(digit, x * unit, entry.numberY * unit, height * unit, NumberColors)
    }
}
