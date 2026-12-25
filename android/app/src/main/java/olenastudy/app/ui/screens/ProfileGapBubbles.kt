package olenastudy.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.delay
import olenastudy.app.domain.profile.ProfileGap
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.ManropeFamily

private class GapLook(val text: String, val spoken: String, val face: Color, val light: Color, val edge: Color)

private fun lookOf(gap: ProfileGap) = when (gap) {
    ProfileGap.Username -> GapLook("Crie\nseu @", "Criar seu @", Color(0xFFFFE58A), Color(0xFFFFF3C4), Color(0xFFD9A514))
    ProfileGap.Pronouns -> GapLook("Seus\npronomes", "Completar seus pronomes", Color(0xFFFFD0E2), Color(0xFFFFE8F1), Color(0xFFD9779F))
    ProfileGap.Bio -> GapLook("Conte\nsobre você", "Escrever sua bio", Color(0xFFC5EBD0), Color(0xFFE4F7E9), Color(0xFF5FAE7A))
}

/** Balões do personagem pedindo o que falta no perfil. Somem um a um conforme cada parte é preenchida. */
@Composable
internal fun ProfileGapBubbles(gaps: List<ProfileGap>, onOpen: (ProfileGap) -> Unit, modifier: Modifier = Modifier) {
    if (gaps.isEmpty()) return
    // Letra grande: um embaixo do outro, para nada ser cortado.
    if (LocalDensity.current.fontScale > 1.3f) Column(modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally) {
        gaps.forEachIndexed { i, gap -> GapBubble(gap, i, gaps.size, Modifier.fillMaxWidth()) { onOpen(gap) } }
    } else Row(modifier.fillMaxWidth().height(IntrinsicSize.Min), Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally)) {
        gaps.forEachIndexed { i, gap -> GapBubble(gap, i, gaps.size, Modifier.weight(1f, fill = false).widthIn(max = 150.dp).fillMaxHeight()) { onOpen(gap) } }
    }
}

@Composable
private fun GapBubble(gap: ProfileGap, index: Int, count: Int, modifier: Modifier, onClick: () -> Unit) {
    val look = lookOf(gap)
    val reduce = LocalReduceMotion.current
    val pop = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) { if (!reduce) { delay(260L + 140 * index); pop.animateTo(1f, spring(.5f, Spring.StiffnessMediumLow)) } }
    // Um balão por vez chama a atenção; os outros esperam a vez.
    val phase = if (reduce) 0f else rememberInfiniteTransition(label = "gap").animateFloat(0f, count.toFloat(), infiniteRepeatable(tween(2600 * count, easing = LinearEasing), RepeatMode.Restart), label = "gap-turn").value - index
    val turn = if (phase in 0f..1f) phase else 0f
    val beat = sin(turn * PI.toFloat()).let { it * it }
    Row(
        modifier
            .graphicsLayer {
                transformOrigin = TransformOrigin(.5f, 0f)
                scaleX = pop.value; scaleY = pop.value
                rotationZ = sin(turn * 4f * PI.toFloat()) * 3f * beat
                translationY = 3.dp.toPx() * beat
            }
            .testTag("profile-gap-${gap.name.lowercase()}")
            .profileAction(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = look.spoken }
            .drawBehind { sheet(look, index, count) }
            .heightIn(min = 58.dp)
            .padding(start = 9.dp, end = 9.dp, top = 15.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
    ) {
        Canvas(Modifier.size(28.dp)) { art(gap, turn) }
        Text(look.text, fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 11.5.sp, lineHeight = 13.5.sp, color = Color(0xFF292432))
    }
}

/** Folha de cantos cortados com a ponta para cima, virada para o personagem. */
private fun DrawScope.sheet(look: GapLook, index: Int, count: Int) {
    val u = 1.dp.toPx(); val w = size.width; val h = size.height - 4 * u; val top = 9 * u
    val lean = index - (count - 1) / 2f
    val foot = w / 2f - lean * w * .22f; val tip = foot - lean * 9 * u
    fun cut(color: Color, down: Float, vararg p: Float) = drawPath(Path().apply {
        moveTo(p[0], p[1] + down); for (i in 2 until p.size step 2) lineTo(p[i], p[i + 1] + down); close()
    }, color)
    val body = floatArrayOf(7 * u, top + u, foot - 8 * u, top, tip, 0f, foot + 8 * u, top, w - 11 * u, top + u, w, top + 10 * u, w - 2 * u, h - 8 * u, w - 10 * u, h, 8 * u, h - u, 0f, h - 11 * u, 2 * u, top + 9 * u)
    cut(look.edge, 4 * u, *body)
    cut(look.face, 0f, *body)
    cut(look.light, 0f, 7 * u, top + u, w * .62f, top + u * .6f, 16 * u, top + 11 * u, u, h * .72f, 2 * u, top + 9 * u)
}

private fun DrawScope.art(gap: ProfileGap, turn: Float) {
    val u = size.width / 28f
    val hop = sin(turn * 2f * PI.toFloat()) * 1.4f * u
    when (gap) {
        // Etiqueta roxa com furo e a arroba recortada.
        ProfileGap.Username -> translate(0f, -hop.coerceAtLeast(0f)) {
            facet(Color(0xFF4C1D95), u, 1f, 15f, 9f, 5f, 27f, 5f, 27f, 26f, 9f, 26f)
            facet(Color(0xFF7C3AED), u, 1f, 13f, 9f, 3f, 27f, 3f, 27f, 23f, 9f, 23f)
            facet(Color(0xFFA47CF3), u, 1f, 13f, 9f, 3f, 20f, 3f, 9f, 12f)
            drawCircle(Color(0xFFFFF9EF), 1.5f * u, androidx.compose.ui.geometry.Offset(6f * u, 13f * u))
            val ink = Color(0xFFFFF9EF); val line = androidx.compose.ui.graphics.drawscope.Stroke(1.9f * u)
            drawCircle(ink, 2.7f * u, androidx.compose.ui.geometry.Offset(17.5f * u, 13f * u), style = line)
            drawArc(ink, 35f, -325f, false, androidx.compose.ui.geometry.Offset(10.9f * u, 6.4f * u), androidx.compose.ui.geometry.Size(13.2f * u, 13.2f * u), style = line)
            facet(ink, u, 19.4f, 9.6f, 21.2f, 9.6f, 21.2f, 14.4f, 24.8f, 13.2f, 24f, 16f, 20.4f, 16.8f, 19.4f, 15f)
        }
        // Dois recortes de pessoa, lado a lado, um de cada cor.
        ProfileGap.Pronouns -> {
            fun person(x: Float, y: Float, base: Color, face: Color, light: Color) {
                facet(base, u, x + 1f, y + 25f, x + 2f, y + 16f, x + 7f, y + 12f, x + 12f, y + 16f, x + 13f, y + 25f)
                facet(face, u, x + 1f, y + 23f, x + 2f, y + 14f, x + 7f, y + 11f, x + 12f, y + 14f, x + 13f, y + 23f)
                facet(light, u, x + 1f, y + 23f, x + 2f, y + 14f, x + 7f, y + 11f, x + 6f, y + 17f)
                facet(base, u, x + 7f, y + 1f, x + 11.5f, y + 4f, x + 11f, y + 9f, x + 7f, y + 11.5f, x + 3f, y + 9f, x + 2.5f, y + 4f)
                facet(light, u, x + 7f, y + .4f, x + 10.6f, y + 3.6f, x + 10f, y + 8f, x + 7f, y + 10f, x + 3.6f, y + 8f, x + 3.2f, y + 3.6f)
            }
            translate(0f, -hop.coerceAtLeast(0f)) { person(13.5f, 1f, Color(0xFF0F766E), Color(0xFF14B8A6), Color(0xFF7FE3D6)) }
            translate(0f, hop.coerceAtMost(0f)) { person(0f, 2f, Color(0xFF9D174D), Color(0xFFEC4899), Color(0xFFF9A8D4)) }
        }
        // Folha escrita, com o lápis andando na linha.
        ProfileGap.Bio -> {
            facet(Color(0xFF2F7D4B), u, 2f, 4f, 20f, 2f, 23f, 6f, 23f, 27f, 3f, 27f)
            facet(Color(0xFFFFF9EF), u, 2f, 2f, 19f, 1f, 23f, 5f, 22f, 25f, 3f, 25f)
            facet(Color(0xFFE8DDC6), u, 19f, 1f, 23f, 5f, 18.6f, 5.4f)
            facet(Color(0xFF9FB8A7), u, 6f, 8f, 16f, 7.4f, 16f, 9f, 6f, 9.6f)
            facet(Color(0xFF9FB8A7), u, 6f, 12.4f, 18f, 11.8f, 18f, 13.4f, 6f, 14f)
            facet(Color(0xFF9FB8A7), u, 6f, 16.8f, 12f, 16.5f, 12f, 18.1f, 6f, 18.4f)
            translate(hop * 1.6f, 0f) {
                facet(Color(0xFF292432), u, 11f, 22f, 12f, 18.6f, 14.4f, 21f)
                facet(Color(0xFFF97316), u, 12f, 18.6f, 22.6f, 8f, 25f, 10.4f, 14.4f, 21f)
                facet(Color(0xFFFDBA74), u, 12f, 18.6f, 22.6f, 8f, 23.8f, 9.2f, 13.2f, 19.8f)
                facet(Color(0xFFEC4899), u, 22.6f, 8f, 24.4f, 6.2f, 26.8f, 8.6f, 25f, 10.4f)
            }
        }
    }
}
