package olenastudy.app.ui.plan

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import olenastudy.app.domain.plan.PlanRules
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay
import olenastudy.app.R
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.paperPanel
import olenastudy.app.ui.screens.profileAction

/** Cada matéria tem a sua cor de papel e o seu recorte. */
internal fun subjectColor(id: String): Color = when (id) {
    "mathematics" -> Color(0xFF1F9D55)
    "english" -> Color(0xFF2563EB)
    "portuguese" -> Color(0xFF7C3AED)
    "writing" -> Color(0xFFE11D74)
    "biology" -> Color(0xFF65A30D)
    "chemistry" -> Color(0xFF0E9CA0)
    "physics" -> Color(0xFF4F46E5)
    "history" -> Color(0xFFB45309)
    "geography" -> Color(0xFF0284C7)
    "programming" -> Color(0xFF475569)
    "health" -> Color(0xFFDC2626)
    "cnh" -> Color(0xFFF59E0B)
    "chess" -> Color(0xFF334155)
    else -> Color(0xFFEA580C)
}

/** Uma cor por sessão, sem repetir até a décima segunda: roxo, amarelo, rosa, azul e assim por diante. */
internal val TopicColors = listOf(Color(0xFF7C3AED), Color(0xFFFACC15), Color(0xFFE11D74), Color(0xFF2563EB), Color(0xFF22A559), Color(0xFFEA580C),
    Color(0xFF0E9CA0), Color(0xFFDC2626), Color(0xFF4F46E5), Color(0xFF65A30D), Color(0xFFC026D3), Color(0xFF0284C7))

internal fun sessionColor(session: Int): Color = TopicColors[session % TopicColors.size]

/** Tinta que se lê em cima da cor: escura no amarelo, clara nas outras. */
internal fun inkOn(color: Color): Color = if (color.luminance() > .45f) Color(0xFF2A2006) else Color(0xFFFFF9EF)

/** O recorte da matéria, desenhado em papel e na cor própria dela, sem placa atrás. */
@Composable
internal fun SubjectTile(id: String, size: Dp = 46.dp) {
    val color = subjectColor(id)
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size * .9f)) { subjectGlyph(id, color) }
    }
}

private fun DrawScope.subjectGlyph(id: String, c: Color) {
    val hi = lerp(c, Color.White, .38f)
    val lo = lerp(c, Color.Black, .32f)
    val paper = Color(0xFFFFF4DA)
    val u = size.width / 40f
    fun dot(color: Color, x: Float, y: Float, r: Float) = drawCircle(color, r * u, Offset(x * u, y * u))
    when (id) {
        "mathematics" -> {
            shape(lo, 6f, 7f, 37f, 38f, 6f, 38f)
            shape(c, 5f, 4f, 36f, 35f, 5f, 35f)
            shape(hi, 5f, 4f, 11f, 11f, 5f, 35f)
            shape(paper, 11f, 19f, 22f, 30f, 11f, 30f)
            for (k in 0..3) shape(lo, 15f + k * 5.2f, 15f + k * 5.2f, 17.4f + k * 5.2f, 12.6f + k * 5.2f, 18.6f + k * 5.2f, 13.8f + k * 5.2f, 16.2f + k * 5.2f, 16.2f + k * 5.2f)
        }
        "english" -> {
            shape(lo, 6f, 10f, 37f, 8f, 39f, 29f, 20f, 31f, 12f, 38f, 13f, 31f, 7f, 30f)
            shape(c, 4f, 7f, 35f, 5f, 37f, 26f, 18f, 28f, 10f, 35f, 11f, 28f, 5f, 27f)
            shape(hi, 4f, 7f, 35f, 5f, 34f, 9f, 5f, 12f)
            shape(paper, 13f, 22f, 18f, 9f, 22f, 9f, 28f, 22f, 24f, 22f, 23f, 19f, 18f, 19f, 17f, 22f)
            shape(c, 18.5f, 16f, 22.5f, 16f, 23f, 18f, 18f, 18f)
        }
        "portuguese" -> {
            shape(lo, 3f, 12f, 20f, 14f, 20f, 36f, 3f, 34f)
            shape(c, 3f, 9f, 19f, 11f, 19f, 33f, 3f, 31f)
            shape(hi, 21f, 11f, 37f, 9f, 37f, 31f, 21f, 33f)
            shape(lo, 19f, 11f, 21f, 11f, 21f, 33f, 19f, 33f)
            for (k in 0..3) { shape(paper, 6f, 15f + k * 4.4f, 16f, 16f + k * 4.4f, 16f, 17.6f + k * 4.4f, 6f, 16.6f + k * 4.4f); shape(paper, 24f, 15f + k * 4.4f, 34f, 14f + k * 4.4f, 34f, 15.6f + k * 4.4f, 24f, 16.6f + k * 4.4f) }
            shape(Color(0xFFFACC15), 28f, 9f, 32f, 8f, 32f, 20f, 30f, 17f, 28f, 20f)
        }
        "writing" -> {
            shape(c, 8f, 28f, 26f, 6f, 32f, 12f, 14f, 34f)
            shape(hi, 8f, 28f, 26f, 6f, 28f, 8f, 10f, 30f)
            shape(Color(0xFFF3D9A4), 5f, 36f, 8f, 28f, 14f, 34f)
            shape(Color(0xFF3A3340), 5f, 36f, 6.4f, 32f, 9f, 34.6f)
            shape(Color(0xFFFFB3C8), 26f, 6f, 30f, 2f, 36f, 8f, 32f, 12f)
            shape(Color(0xFFB8B3C2), 24f, 8f, 26f, 6f, 32f, 12f, 30f, 14f)
        }
        "biology" -> {
            shape(lo, 6f, 36f, 7f, 15f, 21f, 5f, 36f, 6f, 35f, 23f, 23f, 36f)
            shape(c, 5f, 34f, 6f, 13f, 20f, 3f, 35f, 4f, 34f, 21f, 22f, 34f)
            shape(hi, 6f, 13f, 20f, 3f, 35f, 4f, 30f, 8f, 12f, 14f)
            shape(paper, 6f, 35f, 9f, 31f, 31f, 8f, 33f, 10f, 10f, 34f)
            for (k in 0..2) shape(paper, 14f + k * 5f, 25f - k * 5f, 17f + k * 5f, 24f - k * 5f, 15f + k * 5f, 29f - k * 5f)
        }
        "chemistry" -> {
            shape(c, 15f, 3f, 25f, 3f, 25f, 14f, 15f, 14f)
            shape(lo, 13f, 2f, 27f, 2f, 27f, 6f, 13f, 6f)
            shape(c, 14f, 13f, 26f, 13f, 37f, 33f, 3f, 33f)
            shape(hi, 14f, 13f, 18f, 13f, 7f, 33f, 3f, 33f)
            shape(lerp(c, Color(0xFFFACC15), .55f), 10f, 24f, 30f, 24f, 37f, 33f, 3f, 33f)
            dot(Color.White.copy(alpha = .9f), 15f, 21f, 2.2f); dot(Color.White.copy(alpha = .9f), 22f, 17f, 1.6f); dot(Color.White.copy(alpha = .9f), 24f, 27f, 2f)
            shape(lo, 3f, 33f, 37f, 33f, 38f, 36f, 2f, 36f)
        }
        "physics" -> {
            val pivot = Offset(20f * u, 20f * u)
            listOf(0f to c, 60f to hi, 120f to lo).forEach { (deg, tone) ->
                rotate(deg, pivot) { drawOval(tone, Offset(3f * u, 12.5f * u), androidx.compose.ui.geometry.Size(34f * u, 15f * u), style = androidx.compose.ui.graphics.drawscope.Stroke(3.2f * u)) }
            }
            dot(lo, 20.8f, 21f, 5f); dot(Color(0xFFFACC15), 20f, 20f, 4.6f); dot(Color.White.copy(alpha = .6f), 18.6f, 18.4f, 1.4f)
        }
        "history" -> {
            shape(lo, 3f, 15f, 20f, 4f, 37f, 15f)
            shape(c, 4f, 13f, 20f, 3f, 36f, 13f)
            dot(paper, 20f, 10f, 2.2f)
            shape(lo, 5f, 15f, 35f, 15f, 35f, 18.5f, 5f, 18.5f)
            for (x in listOf(7f, 14.5f, 22f, 29.5f)) { shape(hi, x, 19f, x + 4f, 19f, x + 4f, 31f, x, 31f); shape(c, x + 2.6f, 19f, x + 4f, 19f, x + 4f, 31f, x + 2.6f, 31f) }
            shape(c, 3f, 31f, 37f, 31f, 37f, 36f, 3f, 36f)
            shape(lo, 3f, 34f, 37f, 34f, 37f, 36f, 3f, 36f)
        }
        "geography" -> {
            dot(lo, 20.6f, 21f, 16f); dot(c, 20f, 19.6f, 15.6f)
            shape(Color(0xFF22A559), 9f, 12f, 17f, 8f, 23f, 12f, 21f, 17f, 15f, 21f, 10f, 19f)
            shape(Color(0xFF22A559), 23f, 22f, 31f, 19f, 32f, 27f, 26f, 32f, 22f, 28f)
            shape(hi.copy(alpha = .75f), 8f, 25f, 15f, 25f, 17f, 30f, 11f, 31f)
            drawOval(hi.copy(alpha = .8f), Offset(12f * u, 5f * u), androidx.compose.ui.geometry.Size(16f * u, 29.2f * u), style = androidx.compose.ui.graphics.drawscope.Stroke(1.5f * u))
            shape(hi.copy(alpha = .8f), 5f, 18.8f, 35f, 18.8f, 35f, 20.4f, 5f, 20.4f)
            shape(Color.White.copy(alpha = .3f), 9f, 9f, 16f, 6f, 12f, 14f)
            shape(lo, 15f, 35f, 25f, 35f, 27f, 39f, 13f, 39f)
        }
        "programming" -> {
            shape(lo, 4f, 9f, 38f, 8f, 38f, 35f, 4f, 36f)
            shape(c, 3f, 6f, 37f, 5f, 37f, 32f, 3f, 33f)
            shape(lo, 3f, 6f, 37f, 5f, 37f, 11f, 3f, 12f)
            dot(Color(0xFFFF6B6B), 7f, 8.6f, 1.3f); dot(Color(0xFFFACC15), 11f, 8.5f, 1.3f); dot(Color(0xFF5EEAD4), 15f, 8.4f, 1.3f)
            shape(Color(0xFF5EEAD4), 15f, 17f, 17.4f, 19f, 12.4f, 23f, 17.4f, 27f, 15f, 29f, 7f, 23f)
            shape(Color(0xFF5EEAD4), 25f, 17f, 33f, 23f, 25f, 29f, 22.6f, 27f, 27.6f, 23f, 22.6f, 19f)
            shape(Color(0xFFFACC15), 20.6f, 15f, 23f, 15f, 19.4f, 31f, 17f, 31f)
        }
        "health" -> {
            shape(lo, 20f, 38f, 4f, 22f, 3f, 14f, 8f, 8f, 15f, 8f, 20f, 13f, 25f, 8f, 32f, 8f, 37f, 14f, 36f, 22f)
            shape(c, 20f, 35f, 4f, 19f, 3f, 12f, 8f, 6f, 15f, 6f, 20f, 11f, 25f, 6f, 32f, 6f, 37f, 12f, 36f, 19f)
            shape(hi, 4f, 19f, 3f, 12f, 8f, 6f, 15f, 6f, 20f, 11f, 12f, 12f)
            shape(paper, 18f, 13f, 22f, 13f, 22f, 18f, 27f, 18f, 27f, 22f, 22f, 22f, 22f, 27f, 18f, 27f, 18f, 22f, 13f, 22f, 13f, 18f, 18f, 18f)
        }
        "cnh" -> {
            shape(lo, 18.5f, 33f, 21.5f, 33f, 22f, 39f, 18f, 39f)
            shape(lo, 21.6f, 3.6f, 37.6f, 19.6f, 21.6f, 35.6f, 5.6f, 19.6f)
            shape(c, 20f, 2f, 36f, 18f, 20f, 34f, 4f, 18f)
            shape(hi, 20f, 2f, 36f, 18f, 29f, 18f, 20f, 9f)
            shape(paper, 18f, 26f, 18f, 18f, 14f, 18f, 20f, 10f, 26f, 18f, 22f, 18f, 22f, 26f)
        }
        "chess" -> {
            shape(lo, 10.5f, 34.8f, 11.5f, 25.8f, 16.5f, 18.8f, 13.5f, 15.8f, 7.5f, 15.8f, 5.5f, 11.8f, 14.5f, 4.8f, 16.5f, 3.5f, 19.5f, 5.5f, 27.5f, 8.5f, 31.5f, 19.5f, 30.5f, 34.8f)
            shape(c, 9f, 33f, 10f, 24f, 15f, 17f, 12f, 14f, 6f, 14f, 4f, 10f, 13f, 3f, 15f, 1.8f, 18f, 4f, 26f, 7f, 30f, 18f, 29f, 33f)
            shape(hi, 13f, 3f, 18f, 4f, 26f, 7f, 22f, 10f, 16f, 9f)
            dot(paper, 17f, 8f, 1.5f)
            shape(lo, 6f, 34f, 34f, 34f, 36f, 38.6f, 4f, 38.6f)
            shape(c, 6f, 33f, 34f, 33f, 35f, 36.4f, 5f, 36.4f)
        }
        else -> {
            shape(lo, 18f, 6f, 22f, 6f, 23f, 36f, 17f, 36f)
            shape(c, 17f, 4f, 21f, 4f, 22f, 34f, 16f, 34f)
            shape(c, 3f, 9f, 37f, 7f, 37f, 11f, 3f, 13f)
            shape(lo, 9f, 35f, 29f, 34f, 31f, 39f, 7f, 39f)
            shape(hi, 6f, 12f, 13f, 26f, 0f, 27f); shape(hi, 34f, 10f, 41f, 24f, 27f, 25f)
            dot(Color(0xFFFACC15), 20f, 6f, 2.6f)
        }
    }
}

private fun DrawScope.shape(color: Color, vararg points: Float) {
    val u = size.width / 40f
    drawPath(Path().apply {
        moveTo(points[0] * u, points[1] * u)
        for (i in 2 until points.size step 2) lineTo(points[i] * u, points[i + 1] * u)
        close()
    }, color)
}

private fun DrawScope.cross(color: Color) {
    shape(color, 14f, 3f, 27f, 2f, 26f, 13f, 37f, 14f, 38f, 27f, 26f, 26f, 27f, 37f, 14f, 38f, 13f, 27f, 3f, 26f, 2f, 14f, 13f, 14f)
    shape(lerp(color, Color.White, .4f), 14f, 3f, 27f, 2f, 20f, 20f, 13f, 14f)
}

private fun DrawScope.scales(color: Color) {
    shape(color, 18f, 4f, 22f, 4f, 23f, 34f, 17f, 34f)
    shape(color, 4f, 9f, 36f, 7f, 36f, 11f, 4f, 13f)
    shape(lerp(color, Color.Black, .3f), 10f, 34f, 30f, 33f, 32f, 39f, 8f, 39f)
    shape(lerp(color, Color.White, .35f), 7f, 12f, 14f, 26f, 0f, 27f)
    shape(lerp(color, Color.White, .35f), 33f, 10f, 40f, 25f, 26f, 26f)
}

/** Entrada em cascata: sobe, cresce e aparece. */
internal fun Modifier.enter(index: Int, key: Any? = Unit): Modifier = composed {
    val still = LocalReduceMotion.current || LocalInspectionMode.current
    val amount = remember(key) { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(key, still) {
        if (!still) { delay(index * 55L); amount.animateTo(1f, spring(dampingRatio = .66f, stiffness = 260f)) }
    }
    graphicsLayer {
        alpha = amount.value.coerceIn(0f, 1f)
        translationY = (1f - amount.value) * 34.dp.toPx()
        scaleX = .92f + .08f * amount.value
        scaleY = scaleX
    }
}

/** Uma opção em cartão de papel, com o recorte à esquerda e um texto opcional à direita. */
@Composable
internal fun PlanChoice(
    title: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    selected: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    val colors = OlenaTheme.colors
    val dark = colors.isDark
    val line = if (selected) Color(0xFF7C3AED) else if (dark) Color(0xFF35313E) else Color(0xFFE6DDC9)
    val press by animateFloatAsState(if (selected) 1.02f else 1f, spring(dampingRatio = .5f), label = "choice")
    Row(
        modifier.fillMaxWidth()
            .graphicsLayer { scaleX = press; scaleY = press }
            .paperPanel(
                if (selected) (if (dark) Color(0xFF342A52) else Color(0xFFEFE6FF)) else if (dark) Color(0xFF201D26) else Color.White,
                line, if (dark) Color(0xFF292532) else Color(0xFFFBF2E2), Color.Transparent, line,
                RoundedCornerShape(8.dp, 22.dp, 8.dp, 18.dp), 14.dp, 20.dp, 4.dp,
            )
            .profileAction(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { this.selected = selected }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) { leading(); Spacer(Modifier.width(14.dp)) }
        Text(title, Modifier.weight(1f), color = colors.text, fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
        if (detail != null) Text(detail, color = colors.muted, fontFamily = ManropeFamily, fontSize = 14.sp)
    }
}

/** Voltar (seta de papel), andamento e o X original do app. */
@Composable
internal fun PlanTopBar(progress: Float?, onBack: (() -> Unit)?, onClose: () -> Unit) {
    val amount by animateFloatAsState(progress ?: 0f, spring(dampingRatio = .72f, stiffness = 140f), label = "plan-progress")
    Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            Box(Modifier.size(48.dp).profileAction(onClick = onBack).semantics { contentDescription = "Voltar" }, contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.ic_paper_arrow), null, Modifier.size(30.dp).graphicsLayer { scaleX = -1f })
            }
        } else Spacer(Modifier.width(48.dp))
        Box(Modifier.weight(1f).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
            if (progress != null) {
                val track = if (OlenaTheme.colors.isDark) Color(0xFF2B2734) else Color(0xFFEADFC9)
                Canvas(Modifier.fillMaxWidth().height(16.dp).semantics { contentDescription = "Andamento do plano" }) {
                    fun bar(width: Float, color: Color) = drawPath(Path().apply {
                        moveTo(4f, 0f); lineTo(width, size.height * .08f); lineTo(width - 6f, size.height); lineTo(0f, size.height * .9f); close()
                    }, color)
                    bar(size.width, track)
                    val filled = (size.width * amount.coerceIn(0f, 1f)).coerceAtLeast(28f)
                    bar(filled, Color(0xFF7C3AED))
                    drawRect(Color(0xFFA67BF1), Offset(10f, 3f), Size((filled - 22f).coerceAtLeast(0f), size.height * .22f))
                }
            }
        }
        Box(Modifier.size(48.dp).profileAction(onClick = onClose).semantics { contentDescription = "Fechar" }, contentAlignment = Alignment.Center) {
            Image(painterResource(R.drawable.art_close), null, Modifier.size(30.dp))
        }
    }
}

/** A Olena flutuando: respira e balança de leve. */
@Composable
internal fun FloatingOlena(art: Int, size: Dp, modifier: Modifier = Modifier) {
    val still = LocalReduceMotion.current || LocalInspectionMode.current
    val wave = if (still) 0f else {
        val value by rememberInfiniteTransition(label = "olena").animateFloat(
            0f, (2 * Math.PI).toFloat(), infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart), label = "breath",
        )
        value
    }
    Image(painterResource(art), null, modifier.size(size).graphicsLayer {
        translationY = sin(wave) * 4.dp.toPx()
        rotationZ = sin(wave + 1.3f) * 2f
        scaleY = 1f + sin(wave) * .015f
    })
}

/** A Olena faz a pergunta: o balão de papel abre e o texto é escrito. */
@Composable
internal fun OlenaBubble(text: String, art: Int) {
    val colors = OlenaTheme.colors
    val still = LocalReduceMotion.current || LocalInspectionMode.current
    var shown by remember(text) { mutableIntStateOf(if (still) text.length else 0) }
    LaunchedEffect(text) { while (shown < text.length) { delay(18L); shown++ } }
    val surface = if (colors.isDark) Color(0xFF26222F) else Color.White
    val line = if (colors.isDark) Color(0xFF3B3548) else Color(0xFFE6DDC9)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        FloatingOlena(art, 108.dp, Modifier.enter(0, art))
        Box(
            Modifier.weight(1f).enter(2, text).drawBehind {
                val y = size.height / 2f
                drawPath(Path().apply { moveTo(-9.dp.toPx(), y); lineTo(2f, y - 10.dp.toPx()); lineTo(2f, y + 10.dp.toPx()); close() }, surface)
            }.padding(start = 0.dp)
                .paperPanel(surface, line, lerp(surface, Color(0xFF7C3AED), .12f), Color.Transparent, line,
                    RoundedCornerShape(10.dp, 24.dp, 10.dp, 20.dp), 16.dp, 24.dp, 4.dp)
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .semantics(mergeDescendants = true) { contentDescription = text },
        ) {
            // O texto inteiro reserva o espaço; o visível é escrito por cima.
            Text(text, color = Color.Transparent, fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, lineHeight = 24.sp)
            Text(text.take(shown), color = colors.text, fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, lineHeight = 24.sp)
        }
    }
}

private val Confetti = listOf(Color(0xFFFACC15), Color(0xFF7C3AED), Color(0xFFE11D74), Color(0xFF22A559), Color(0xFF38BDF8), Color(0xFFFF8A3D))

/** Estouro de recortes de papel e estrelas, uma vez a cada [burst] maior que zero. */
@Composable
internal fun PaperBurst(burst: Int, modifier: Modifier) {
    if (LocalReduceMotion.current) return
    val amount = remember { Animatable(1f) }
    LaunchedEffect(burst) { if (burst > 0) { amount.snapTo(0f); amount.animateTo(1f, tween(1500, easing = LinearEasing)) } }
    Canvas(modifier) {
        val t = amount.value
        if (t >= 1f) return@Canvas
        val random = Random(burst * 7919)
        repeat(70) { i ->
            val angle = random.nextFloat() * 6.283f
            val speed = .25f + random.nextFloat() * .75f
            val x = center.x + cos(angle) * speed * size.width * .62f * (1f - (1f - t) * (1f - t))
            val y = center.y + sin(angle) * speed * size.width * .62f * t - size.height * .12f * t + size.height * .42f * t * t
            val side = (5f + random.nextFloat() * 8f).dp.toPx()
            val color = Confetti[i % Confetti.size].copy(alpha = ((1f - t) * 2.2f).coerceIn(0f, 1f))
            rotate(random.nextFloat() * 360f + t * 720f * if (i % 2 == 0) 1 else -1, Offset(x, y)) {
                drawPath(Path().apply {
                    moveTo(x - side / 2, y - side / 2); lineTo(x + side / 2, y - side / 3)
                    if (i % 3 != 0) lineTo(x + side / 3, y + side / 2)
                    lineTo(x - side / 2.5f, y + side / 3); close()
                }, color)
            }
        }
    }
}

/** Folha que sobe de baixo, com véu; tocar fora fecha. */
@Composable
internal fun BottomSheet(visible: Boolean, onDismiss: () -> Unit, scroll: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    val colors = OlenaTheme.colors
    val still = LocalReduceMotion.current
    val drag = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(visible) { if (visible) drag.snapTo(0f) }
    if (visible) BackHandler(onBack = onDismiss)
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(visible, enter = fadeIn(tween(if (still) 0 else 220)), exit = fadeOut(tween(if (still) 0 else 200))) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .55f))
                .clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = "Fechar", onClick = onDismiss))
        }
        AnimatedVisibility(
            visible, Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(spring(dampingRatio = .78f, stiffness = 320f)) { if (still) 0 else it },
            exit = slideOutVertically(tween(if (still) 0 else 220)) { it },
        ) {
            Column(
                Modifier.fillMaxWidth().offset { IntOffset(0, drag.value.roundToInt()) }.background(if (colors.isDark) Color(0xFF1B1822) else Color(0xFFFFF9EF), RoundedCornerShape(26.dp, 34.dp, 0.dp, 0.dp))
                    .clickable(remember { MutableInteractionSource() }, indication = null) {}
                    .navigationBarsPadding().imePadding().then(if (scroll) Modifier.verticalScroll(rememberScrollState()) else Modifier).padding(horizontal = 18.dp, vertical = 12.dp),
            ) {
                // A barrinha é uma alça: arrastar move a folha, soltar longe fecha, soltar perto devolve.
                Box(
                    Modifier.fillMaxWidth().height(32.dp).pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragEnd = { scope.launch { if (drag.value > 140.dp.toPx()) onDismiss() else drag.animateTo(0f, spring(dampingRatio = .7f, stiffness = 380f)) } },
                            onDragCancel = { scope.launch { drag.animateTo(0f) } },
                        ) { change, delta ->
                            change.consume()
                            val next = drag.value + delta * (if (drag.value + delta < 0f) .3f else 1f)
                            scope.launch { drag.snapTo(next.coerceIn(-48.dp.toPx(), 900.dp.toPx())) }
                        }
                    }.semantics { contentDescription = "Arraste para baixo para fechar" },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(52.dp, 6.dp).background(colors.muted.copy(alpha = .5f), RoundedCornerShape(1.dp, 6.dp, 1.dp, 6.dp)))
                }
                Spacer(Modifier.height(4.dp))
                content()
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

/** O menos e o mais em papel recortado: disco facetado que afunda ao toque, com o sinal também recortado. */
@Composable
internal fun PaperStepper(plus: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val focused by source.collectIsFocusedAsState()
    val sink by animateFloatAsState(if (pressed) 1f else 0f, spring(dampingRatio = .45f, stiffness = 500f), label = "sink")
    val dark = OlenaTheme.colors.isDark
    val face = if (!enabled) (if (dark) Color(0xFF39343F) else Color(0xFFE6DDC9)) else if (plus) Color(0xFF7C3AED) else Color(0xFFEC3F7A)
    Canvas(
        Modifier.size(64.dp)
            .clickable(source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = if (plus) "Mais sessões" else "Menos sessões" },
    ) {
        val u = size.width / 64f
        fun shape(color: Color, vararg p: Float) = drawPath(Path().apply {
            moveTo(p[0] * u, p[1] * u)
            for (i in 2 until p.size step 2) lineTo(p[i] * u, p[i + 1] * u)
            close()
        }, color)
        val down = 5f * sink.coerceIn(0f, 1f)
        fun disc(color: Color, y: Float) = shape(color, 19f, 2f + y, 46f, 3f + y, 61f, 18f + y, 60f, 42f + y, 45f, 57f + y, 18f, 56f + y, 3f, 41f + y, 4f, 17f + y)
        disc(lerp(face, Color.Black, .38f), 6f)
        disc(face, down)
        shape(lerp(face, Color.White, .3f), 19f, 2f + down, 46f, 3f + down, 4f, 40f + down, 4f, 17f + down)
        shape(lerp(face, Color.Black, .14f), 61f, 30f + down, 60f, 42f + down, 45f, 57f + down, 28f, 57f + down)
        val sign = if (enabled) Color(0xFFFFF4DA) else (if (dark) Color(0xFF6B6474) else Color(0xFFB7AC96))
        val shadow = lerp(face, Color.Black, .3f)
        fun bar(color: Color, o: Float) {
            if (plus) shape(color, 27f + o, 16f + down + o, 37f + o, 15f + down + o, 37f + o, 25f + down + o, 47f + o, 25f + down + o, 46f + o, 34f + down + o,
                37f + o, 34f + down + o, 37f + o, 44f + down + o, 27f + o, 43f + down + o, 28f + o, 34f + down + o, 17f + o, 34f + down + o, 18f + o, 25f + down + o, 27f + o, 25f + down + o)
            else shape(color, 17f + o, 25f + down + o, 47f + o, 24f + down + o, 46f + o, 34f + down + o, 18f + o, 35f + down + o)
        }
        bar(shadow, 2f)
        bar(sign, 0f)
        // Foco de teclado: sublinhado amarelo, sem moldura.
        if (focused) shape(Color(0xFFFACC15), 14f, 60f, 50f, 59f, 49f, 64f, 15f, 64f)
    }
}

@Composable
internal fun PlanTitle(text: String) {
    Column(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 8.dp)) {
        Text(text, color = OlenaTheme.colors.muted, fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
    }
}
