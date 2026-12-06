package olenastudy.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import olenastudy.app.domain.profile.AvatarComposition
import olenastudy.app.sound.Cue
import kotlin.math.cos
import kotlin.math.sin

/** O que mudou no personagem: escolhe o som da troca. */
internal enum class CustomizerChange(val cue: Cue) {
    Part(Cue.AvatarPick),
    Expression(Cue.AvatarExpression),
    Sparkle(Cue.AvatarSparkle),
}

/** Classifica a troca de [before] para [after]; nulo quando nada mudou. */
internal fun customizerChange(before: AvatarComposition, after: AvatarComposition): CustomizerChange? = when {
    before == after -> null
    before.accessory != after.accessory -> CustomizerChange.Sparkle
    before.brows != after.brows || before.nose != after.nose || before.mouth != after.mouth -> CustomizerChange.Expression
    else -> CustomizerChange.Part
}

/**
 * Animação da prévia a cada troca: o personagem dá um pulinho ([bounce]) e estrelas de papel saem dele ([burst], de
 * 0 a 1). Com "Reduzir movimento" nada se mexe. [trigger] muda a cada troca; a primeira exibição não anima.
 */
internal class CustomizerMotion {
    val bounce = Animatable(1f)
    val burst = Animatable(1f)
}

@Composable
internal fun rememberCustomizerMotion(trigger: Any, reduceMotion: Boolean): CustomizerMotion {
    val motion = remember { CustomizerMotion() }
    val first = remember { booleanArrayOf(true) }
    LaunchedEffect(trigger) {
        if (first[0]) { first[0] = false; return@LaunchedEffect }
        if (reduceMotion) return@LaunchedEffect
        coroutineScope {
            launch {
                motion.bounce.snapTo(0.9f)
                motion.bounce.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow))
            }
            launch {
                motion.burst.snapTo(0f)
                motion.burst.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
            }
        }
    }
    return motion
}

private val SparkColors = listOf(Color(0xFFFACC15), Color(0xFFA879F5), Color(0xFFFFF9EF), Color(0xFFFACC15), Color(0xFF7C3AED))

/** Estrelas de papel de quatro pontas que saem do centro e somem; nada é desenhado fora da animação. */
@Composable
internal fun SparkleBurst(progress: Float, modifier: Modifier) {
    if (progress >= 1f) return
    Canvas(modifier) {
        val center = Offset(size.width / 2f, size.height * 0.55f)
        val reach = minOf(size.width, size.height) * 0.48f
        repeat(10) { index ->
            val angle = Math.toRadians(index * 36.0 + 12.0)
            val distance = reach * (0.35f + 0.65f * progress) * (if (index % 2 == 0) 1f else 0.78f)
            val point = Offset(center.x + (cos(angle) * distance).toFloat(), center.y + (sin(angle) * distance).toFloat())
            val alpha = (1f - progress).coerceIn(0f, 1f)
            val radius = (if (index % 2 == 0) 11f else 7f) * density * (1f - 0.4f * progress)
            paperStar(point, radius, SparkColors[index % SparkColors.size].copy(alpha = alpha), progress * 140f + index * 17f)
        }
    }
}

private fun DrawScope.paperStar(center: Offset, radius: Float, color: Color, degrees: Float) {
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + radius * 0.28f, center.y - radius * 0.28f)
        lineTo(center.x + radius, center.y)
        lineTo(center.x + radius * 0.28f, center.y + radius * 0.28f)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - radius * 0.28f, center.y + radius * 0.28f)
        lineTo(center.x - radius, center.y)
        lineTo(center.x - radius * 0.28f, center.y - radius * 0.28f)
        close()
    }
    rotate(degrees, center) {
        drawPath(path, color)
        // Faceta mais escura em um quarto da estrela, como o papel recortado do app.
        drawPath(Path().apply {
            moveTo(center.x, center.y); lineTo(center.x + radius, center.y)
            lineTo(center.x + radius * 0.28f, center.y + radius * 0.28f); lineTo(center.x, center.y + radius); close()
        }, Color.Black.copy(alpha = 0.12f * color.alpha))
    }
}
