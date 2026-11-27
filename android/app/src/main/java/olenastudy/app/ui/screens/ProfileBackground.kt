package olenastudy.app.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import olenastudy.app.R
import olenastudy.app.ui.OlenaTheme

/**
 * Fundo do perfil escolhido, como `data-profile-background` do site: "Papel original" é o fundo liso do cartão,
 * "Céu de papel" repete o padrão de céu (540 de largura), "Caderno geométrico" repete as linhas de 66 x 114 e os
 * demais esticam a arte do site sobre o cartão (100% x 100%).
 */
@Composable
fun Modifier.profileBackground(id: String, topDp: Float = 0f): Modifier {
    val dark = OlenaTheme.colors.isDark
    val context = LocalContext.current
    return when (id) {
        "paper" -> this
        "night" -> if (topDp > 0f) stretched(ImageBitmap.imageResource(if (dark) R.drawable.art_bg_night_tile_dark else R.drawable.art_bg_night_tile), topDp) else tiled(ImageBitmap.imageResource(if (dark) R.drawable.art_bg_night_tile_dark else R.drawable.art_bg_night_tile), tileWidthDp = 540f, widthPx = 540)
        "geometry" -> tiled(ImageBitmap.imageResource(if (dark) R.drawable.art_bg_geometry_tile_dark else R.drawable.art_bg_geometry_tile), tileWidthDp = 66f, widthPx = 132, topDp = topDp)
        else -> {
            val res = context.resources.getIdentifier("art_bg_$id", "drawable", context.packageName)
            if (res == 0) this else stretched(ImageBitmap.imageResource(res), topDp, dark)
        }
    }
}

private fun Modifier.stretched(image: ImageBitmap, topDp: Float, dark: Boolean = false): Modifier =
    drawBehind {
        val top = (topDp * density).toInt().coerceAtMost(size.height.toInt())
        drawImage(image, dstOffset = IntOffset(0, top), dstSize = IntSize(size.width.toInt(), (size.height.toInt() - top).coerceAtLeast(1)), colorFilter = if (dark) ColorFilter.tint(Color(0xFF62596B), BlendMode.Modulate) else null)
    }

private fun Modifier.tiled(image: ImageBitmap, tileWidthDp: Float, widthPx: Int, topDp: Float = 0f): Modifier =
    drawBehind {
        val tileW = (tileWidthDp * density).toInt().coerceAtLeast(1)
        val tileH = (tileW * image.height.toFloat() / widthPx.coerceAtLeast(1) * (widthPx.toFloat() / image.width)).toInt().coerceAtLeast(1)
        val top = (topDp * density).coerceAtMost(size.height)
        clipRect(top = top) {
            var y = top.toInt()
            while (y < size.height) {
                var x = 0
                while (x < size.width) {
                    drawTile(image, x, y, tileW, tileH)
                    x += tileW
                }
                y += tileH
            }
        }
    }

private fun DrawScope.drawTile(image: ImageBitmap, x: Int, y: Int, w: Int, h: Int) =
    drawImage(image, dstOffset = IntOffset(x, y), dstSize = IntSize(w, h))
