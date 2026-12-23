package olenastudy.app.ui.math

import androidx.compose.runtime.State
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import olenastudy.app.R
import olenastudy.app.ui.ManropeFamily

/** Cores de um lugar (MATH_COURSES): --math-color, --math-shade, --math-light. */
internal data class CourseTone(val color: Color, val shade: Color, val light: Color)

internal fun hexColor(hex: String): Color = Color(android.graphics.Color.parseColor(hex))

@DrawableRes
internal fun placeArt(course: String): Int = when (course) {
    "school" -> R.drawable.math_place_school
    "advanced" -> R.drawable.math_place_advanced
    "calculus1" -> R.drawable.math_place_calculus1
    "calculus2" -> R.drawable.math_place_calculus2
    "calculus3" -> R.drawable.math_place_calculus3
    else -> R.drawable.math_place_foundations
}

/**
 * PracticeUserPortrait com a moldura do jogo: borda creme de 4, sombra sólida 5 abaixo e o anel
 * amarelo de 3 por fora (`.math-user-avatar` e `.math-journey-avatar`).
 */
/** Curva e tempo da troca de ilhas da tela Praticar, usados também dentro das ilhas. */
internal val CarouselEasing = CubicBezierEasing(0.22f, 0.75f, 0.25f, 1f)
internal const val CAROUSEL_MS = 550

/** Posição do carrossel (em ilhas) e deslocamento do dedo (px): acompanha o arrasto e volta deslizando ao soltar. */
@Composable
internal fun rememberCarouselMotion(index: Int, drag: Float, reduce: Boolean): Pair<State<Float>, State<Float>> {
    val scroll = animateFloatAsState(index.toFloat(), tween(if (reduce) 0 else CAROUSEL_MS, easing = CarouselEasing), label = "carousel")
    val shift = animateFloatAsState(drag, if (reduce || drag != 0f) snap() else tween(CAROUSEL_MS, easing = CarouselEasing), label = "carousel-drag")
    return scroll to shift
}

/** Opacidade de uma ilha do carrossel pela distância ao centro, contínua enquanto desliza. */
internal fun carouselAlpha(distance: Float, locked: Boolean): Float {
    val alpha = if (distance <= 1f) 1f - 0.76f * distance else (0.24f * (2f - distance)).coerceAtLeast(0f)
    return if (locked) minOf(alpha, 0.38f) else alpha
}

@Composable
internal fun MathPortrait(avatarId: String, size: Dp, modifier: Modifier = Modifier, border: Color = Color(0xFFFFF4CC), shadow: Color = Color(0xFFAD853F)) {
    Box(modifier.size(size)) {
        Canvas(Modifier.size(size)) {
            val r = this.size.width / 2
            drawCircle(shadow, r + 3.dp.toPx(), Offset(r, r + 5.dp.toPx()))
            drawCircle(Color(0xFFFACC15), r + 3.dp.toPx(), Offset(r, r))
        }
        Box(Modifier.size(size).clip(CircleShape).background(Color(0xFFFFF7DF)).border(4.dp, border, CircleShape), contentAlignment = Alignment.Center) {
            olenastudy.app.ui.screens.OwnAvatarImage(avatarId, Modifier.fillMaxSize().padding(size * 0.1f))
        }
    }
}

private val BackShape = RoundedCornerShape(topStart = 6.dp, topEnd = 16.dp, bottomEnd = 4.dp, bottomStart = 6.dp)

/** `.math-world-back`: "Voltar às ilhas" em papel creme, com a seta virada. */
@Composable
internal fun WorldBackButton(text: String, enabled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Box(
        modifier
            .drawBehind {
                val shape = BackShape.createOutline(size, layoutDirection, this)
                translate(0f, 5.dp.toPx()) { drawOutline(shape, Color(0xFFD5C8B0)) }
            }
            .clip(BackShape)
            .background(Color(0xFFFFF9EF))
            .border(1.dp, Color(0xFFD5C8B0), BackShape)
            .clickable(enabled = enabled, interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Image(painterResource(R.drawable.ic_paper_arrow), null, Modifier.size(25.dp).graphicsLayer { rotationZ = 180f })
            Text(text, fontFamily = ManropeFamily, fontWeight = FontWeight(750), fontSize = 12.sp, lineHeight = 25.sp, color = Color(0xFF292432))
        }
    }
}

/** PaperArrow (seta de papel amarela) para os botões de continuar. */
@Composable
internal fun PaperArrowIcon(modifier: Modifier = Modifier.size(24.dp)) = Image(painterResource(R.drawable.ic_paper_arrow), null, modifier)

internal fun Modifier.noRippleClick(enabled: Boolean = true, onClick: () -> Unit): Modifier = this.then(
    Modifier.composed { clickable(enabled = enabled, interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onClick) },
)

internal val Dp.half: Dp get() = this / 2

internal fun Modifier.heightDp(v: Float) = this.height(v.dp)

/** Ícones da barra de status: escuros (true) sobre papel claro, claros sobre o cenário escuro do jogo. */
internal val LocalMathStatusIcons = androidx.compose.runtime.compositionLocalOf<(Boolean) -> Unit> { {} }
