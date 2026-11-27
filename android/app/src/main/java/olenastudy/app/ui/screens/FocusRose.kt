package olenastudy.app.ui.screens

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.ceil

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import olenastudy.app.R
import olenastudy.app.ui.LocalReduceMotion

// Medidas da web conferidas por Jairo: 193 px em 360 e 220 px em 411.
internal fun roseWidth(viewportDp: Int): Float = if (viewportDp <= 640) minOf(220f, viewportDp * .536f) else 310f

internal fun roseGrowth(progress: Double): Float = .85f + progress.coerceIn(0.0, 1.0).toFloat() * .15f

// Vértices e cores originais de src/components/focus-art.tsx e src/styles.css da web.
private fun rosePath(data: String) = PathParser().parsePathString(data).toPath()
private val dome = rosePath("M45 262V141C45 67 89 25 150 25s105 42 105 116v121")
private val domeBack = rosePath("M45 262V141C45 67 89 25 150 25s105 42 105 116v121Z")
private val shine = rosePath("M73 210v-66c0-47 18-79 49-94")
private val shadow = rosePath("m82 263 69-18 67 20-67 16Z")
private val baseDepth = rosePath("m29 272 19-18h205l19 18-18 31H48Z")
private val base = rosePath("m25 264 23-18h205l22 18-20 28H46Z")
private val baseFold = rosePath("m25 264 23-18h205l-19 18Z")
private val plant = listOf(
    "m118 211 15-116 13 3-13 116Z" to 0xFF24743D,
    "m111 211 14-118 12 4-13 117Z" to 0xFF3F9B58,
    "m119 164-56-39 10 48 45 17Z" to 0xFF58BD67,
    "m63 125 56 39-46 9Z" to 0xFF24743D,
    "m130 143 53-38-9 48-45 18Z" to 0xFF58BD67,
    "m183 105-53 38 44 10Z" to 0xFF24743D,
    "m72 77 22-43 37 27 30-36 19 47-26 28-51 2Z" to 0xFFD94176,
    "m67 74 45-18 12 47-35 25-28-29Z" to 0xFFEE5B91,
    "m124 57 43 8 22 34-31 31-39-27Z" to 0xFFC72F6A,
    "m89 82 37-24 35 27-7 42-47 5-25-28Z" to 0xFFF879A5,
    "m89 82 37 20 35-17-35-27Z" to 0xFFFF9FBD,
    "m107 82 20-11 20 14-7 24-25-2Z" to 0xFFA91F57,
).map { (path, color) -> rosePath(path) to Color(color) }

/** A planta cresce dentro da cúpula fixa, com a mesma origem e transição do SVG web. */
@Composable
internal fun FocusRose(progress: Double, wilted: Boolean, modifier: Modifier = Modifier, animated: Boolean = true) {
    val motion = animated && !LocalReduceMotion.current
    val growth by animateFloatAsState(roseGrowth(progress), tween(if (motion) 700 else 0, easing = CubicBezierEasing(.2f, .8f, .2f, 1f)), label = "rose-growth")
    val rotation by animateFloatAsState(if (wilted) 9f else 0f, tween(if (motion) 700 else 0, easing = CubicBezierEasing(.2f, .8f, .2f, 1f)), label = "rose-rotation")
    val wilt by animateFloatAsState(if (wilted) 1f else 0f, tween(if (motion) 400 else 0, easing = CubicBezierEasing(.25f, .1f, .25f, 1f)), label = "rose-wilt")
    val description = stringResource(if (wilted) R.string.focus_rose_wilted else R.string.focus_rose_growing)
    Canvas(modifier.aspectRatio(300f / 330f).semantics { contentDescription = description }) {
        drawFocusRose(growth, rotation, wilt, wilted)
    }
}

/** Mesma arte e transformação em tela e na notificação, sem depender de PNGs estáticos. */
internal fun focusRoseBitmap(context: Context, widthPx: Int, progress: Double, wilted: Boolean): Bitmap {
    val height = ceil(widthPx * 342f / 300f).toInt()
    val bitmap = Bitmap.createBitmap(widthPx, height, Bitmap.Config.ARGB_8888)
    CanvasDrawScope().draw(
        Density(context.resources.displayMetrics.density),
        LayoutDirection.Ltr,
        androidx.compose.ui.graphics.Canvas(bitmap.asImageBitmap()),
        Size(widthPx.toFloat(), widthPx * 330f / 300f),
    ) {
        drawFocusRose(roseGrowth(progress), if (wilted) 9f else 0f, if (wilted) 1f else 0f, wilted)
    }
    return bitmap
}

private fun DrawScope.drawFocusRose(growth: Float, rotation: Float, wilt: Float, wilted: Boolean) {
        withTransform({ scale(size.width / 300f, size.height / 330f, Offset.Zero) }) {
            val drawRose: DrawScope.() -> Unit = {
            drawPath(domeBack, Color(0xFF9CE0DE).copy(alpha = .18f))
            drawPath(shadow, Color(0xFF292432).copy(alpha = .15f))
            withTransform({
                translate(25f, 35f)
                val pivot = Offset(125f + if (wilted) 6.4f else 0f, 214f)
                rotate(rotation, pivot)
                scale(growth, growth, pivot)
            }) {
                plant.forEach { (path, color) ->
                    val luminance = color.red * .2126f + color.green * .7152f + color.blue * .0722f
                    val saturation = 1f - .65f * wilt
                    val brightness = 1f - .18f * wilt
                    fun channel(value: Float) = (luminance + (value - luminance) * saturation) * brightness
                    drawPath(path, Color(channel(color.red), channel(color.green), channel(color.blue)))
                }
            }
            val glassStroke = Stroke(9f, cap = StrokeCap.Round, join = StrokeJoin.Bevel)
            withTransform({ translate(0f, 7f) }) { drawPath(dome, Color(0xFF25565B).copy(alpha = .32f), style = glassStroke) }
            drawPath(dome, Color(0xFF9CDEDC), style = glassStroke)
            drawPath(shine, Color.White.copy(alpha = .72f), style = Stroke(10f, cap = StrokeCap.Round))
            drawPath(baseDepth, Color(0xFF5C2D18))
            drawPath(base, Color(0xFFB86D35))
            drawPath(baseFold, Color(0xFFE4A35F))
            }
            // CSS drop-shadow usa a silhueta composta, inclusive a transpar?ncia do vidro.
            drawContext.canvas.saveLayer(Rect(0f, 0f, 300f, 342f), Paint().apply {
                colorFilter = ColorFilter.tint(Color(0xFF292432).copy(alpha = .12f))
            })
            withTransform({ translate(0f, 12f) }) { drawRose() }
            drawContext.canvas.restore()
            drawRose()
        }
}
