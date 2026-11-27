package olenastudy.app.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import olenastudy.app.R
import olenastudy.app.ui.OlenaTheme
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Fundo do perfil escolhido, como `data-profile-background` do site: "Papel original" é o fundo liso do cartão,
 * Capa e prévia usam o viewport CSS 100% x 100%; o SVG do céu preserva sua proporção interna.
 * Apenas as amostras repetem céu a 540 dp e geometria a 66 x 114 dp.
 */
@Composable
fun Modifier.profileBackground(id: String, topDp: Float = 0f, repeatPattern: Boolean = false, shareCard: Boolean = false): Modifier {
    val dark = OlenaTheme.colors.isDark && !shareCard
    // A exceção .social-share-card mantém papel claro e blend normal em ambos os temas.
    val surface = if (shareCard) Color(0xFFFFF9EF) else OlenaTheme.colors.surface
    val line = OlenaTheme.colors.line
    val context = LocalContext.current
    return when (id) {
        "paper" -> this
        "night" -> {
            val image = ImageBitmap.imageResource(if (OlenaTheme.colors.isDark) R.drawable.art_bg_night_tile_dark else R.drawable.art_bg_night_tile)
            val filter = if (dark) ColorFilter.tint(surface, BlendMode.Modulate) else null
            if (repeatPattern) tiled(image, tileWidthDp = 540f, widthPx = 540, topDp = topDp, base = surface, filter = filter)
            else stretched(image, topDp, base = surface, filter = filter, preserveAspect = true)
        }
        "geometry" -> geometryBackground(topDp, repeatPattern, surface, line, dark)
        else -> {
            val res = context.resources.getIdentifier("art_bg_$id", "drawable", context.packageName)
            if (res == 0) this else stretched(ImageBitmap.imageResource(res), topDp,
                base = if (dark) Color(0xFF62596B) else surface,
                filter = if (dark) ColorFilter.tint(Color(0xFF62596B), BlendMode.Modulate) else null)
        }
    }
}

private fun Modifier.stretched(image: ImageBitmap, topDp: Float, base: Color, filter: ColorFilter?, preserveAspect: Boolean = false): Modifier =
    drawBehind {
        drawRect(base)
        val top = (topDp * density).toInt().coerceIn(0, size.height.toInt())
        if (top < size.height.toInt() && size.width > 0f) {
            val areaHeight = size.height.toInt() - top
            val scale = minOf(size.width / image.width, areaHeight.toFloat() / image.height)
            val target = if (preserveAspect) IntSize((image.width * scale).toInt().coerceAtLeast(1), (image.height * scale).toInt().coerceAtLeast(1))
                else IntSize(size.width.toInt(), areaHeight)
            val offset = IntOffset((size.width.toInt() - target.width) / 2, top + (areaHeight - target.height) / 2)
            drawImage(image, dstOffset = offset, dstSize = target, colorFilter = filter)
        }
    }

private fun Modifier.tiled(image: ImageBitmap, tileWidthDp: Float, widthPx: Int, topDp: Float = 0f, base: Color, filter: ColorFilter?): Modifier =
    drawBehind {
        drawRect(base)
        val tileW = (tileWidthDp * density).toInt().coerceAtLeast(1)
        val tileH = (tileW * image.height.toFloat() / widthPx.coerceAtLeast(1) * (widthPx.toFloat() / image.width)).toInt().coerceAtLeast(1)
        val top = (topDp * density).coerceIn(0f, size.height)
        clipRect(top = top) {
            var y = top.toInt()
            while (y < size.height) {
                var x = 0
                while (x < size.width) {
                    drawImage(image, dstOffset = IntOffset(x, y), dstSize = IntSize(tileW, tileH), colorFilter = filter)
                    x += tileW
                }
                y += tileH
            }
        }
    }

/** Mesmos dois linear-gradient(30deg/150deg) do CSS, incluindo multiply no tema escuro. */
private fun Modifier.geometryBackground(topDp: Float, repeat: Boolean, surface: Color, line: Color, dark: Boolean): Modifier = drawBehind {
    drawRect(surface)
    val top = (topDp * density).coerceIn(0f, size.height)
    val w = if (repeat) 66f * density else size.width
    val h = if (repeat) 114f * density else size.height - top
    if (w <= 0f || h <= 0f) return@drawBehind
    clipRect(top = top) {
        var y = top
        while (y < size.height) {
            var x = 0f
            while (x < size.width) {
                clipRect(x, y, minOf(x + w, size.width), minOf(y + h, size.height)) {
                    drawGeometryCell(Offset(x, y), Size(w, h), line, dark)
                }
                x += w
            }
            y += h
        }
    }
}

private fun DrawScope.drawGeometryCell(origin: Offset, cell: Size, line: Color, dark: Boolean) {
    for (dy in listOf(-sqrt(3f) / 2f, sqrt(3f) / 2f)) {
        val direction = Offset(0.5f, dy)
        val halfLength = (abs(direction.x) * cell.width + abs(direction.y) * cell.height) / 2f
        val center = origin + Offset(cell.width / 2f, cell.height / 2f)
        // Branco opaco e Modulate reproduzem multiply sem apagar o destino nas áreas transparentes.
        val outside = if (dark) Color.White else Color.Transparent
        val brush = Brush.linearGradient(
            0f to outside, 0.49f to outside, 0.495f to line,
            0.505f to line, 0.51f to outside, 1f to outside,
            start = center - direction * halfLength, end = center + direction * halfLength,
        )
        drawRect(brush, origin, cell, blendMode = if (dark) BlendMode.Modulate else BlendMode.SrcOver)
    }
}
