package olenastudy.app.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** Analisa a capa atrás do relógio e dos ícones, incluindo o recorte central da imagem. */
@Composable
internal fun profileCoverHasDarkStatus(coverId: String, width: Dp, height: Dp, inset: Dp, background: Color, opacity: Float = 1f): Boolean {
    val context = LocalContext.current
    val resource = coverArt(coverId)
    val dark by produceState(true, resource, width, height, inset, background, opacity) {
        value = withContext(Dispatchers.Default) {
            val drawable = ContextCompat.getDrawable(context, resource)?.mutate() ?: return@withContext true
            val w = 120
            val h = (w * height.value / width.value.coerceAtLeast(1f)).roundToInt().coerceAtLeast(1)
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            try {
                val canvas = Canvas(bitmap)
                canvas.drawColor(background.toArgb())
                drawable.alpha = (opacity.coerceIn(0f, 1f) * 255).roundToInt()
                val scale = maxOf(w.toFloat() / drawable.intrinsicWidth.coerceAtLeast(1), h.toFloat() / drawable.intrinsicHeight.coerceAtLeast(1))
                val dw = (drawable.intrinsicWidth * scale).roundToInt()
                val dh = (drawable.intrinsicHeight * scale).roundToInt()
                drawable.setBounds((w - dw) / 2, (h - dh) / 2, (w + dw) / 2, (h + dh) / 2)
                drawable.draw(canvas)
                val rows = (h * inset.value / height.value.coerceAtLeast(1f)).roundToInt().coerceIn(1, h)
                var luminance = 0.0
                var count = 0
                for (py in 0 until rows) for (px in 0 until w) {
                    if (px < w * .32f || px > w * .68f) {
                        luminance += ColorUtils.calculateLuminance(bitmap.getPixel(px, py)); count++
                    }
                }
                luminance / count.coerceAtLeast(1) < .45
            } finally { bitmap.recycle() }
        }
    }
    return dark
}
