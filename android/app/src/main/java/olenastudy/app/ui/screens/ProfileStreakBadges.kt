package olenastudy.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import olenastudy.app.R
import olenastudy.app.domain.profile.ProfileStreak
import olenastudy.app.domain.profile.StreakKind
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme

internal fun StreakKind.label(): String = when (this) {
    StreakKind.Pomodoro -> "Pomodoro"
    StreakKind.Timer -> "Cronômetro"
    StreakKind.Mathematics -> "Ilhas de prática"
    StreakKind.English -> "Inglês"
}

/** Só sequências reais e positivas, agrupadas quando há mais de uma, como no site. */
@Composable
internal fun ProfileStreakBadges(streaks: List<ProfileStreak>) {
    val active = streaks.filter { it.days > 0 }.distinctBy { it.kind }
    if (active.isEmpty()) return
    val key = active.joinToString { it.kind.name }
    var inspecting by rememberSaveable(key) { mutableStateOf(false) }
    val colors = OlenaTheme.colors
    val single = active.singleOrNull()
    val description = single?.let { "${it.kind.label()}: ${it.days} ${if (it.days == 1) "dia" else "dias"}" }
        ?: "Sequências ativas: ${active.size}"
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            Modifier.heightIn(min = 44.dp)
                .background(colors.soft, RoundedCornerShape(6.dp, 14.dp, 6.dp, 14.dp))
                .clickable(role = Role.Button, onClick = { inspecting = !inspecting })
                .semantics { contentDescription = description; stateDescription = if (inspecting) "Expandido" else "Recolhido" }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (single != null) StreakIcon(single.kind) else
                Row(horizontalArrangement = Arrangement.spacedBy((-10).dp)) {
                    active.forEach { item ->
                        Box(Modifier.size(32.dp).background(colors.soft, RoundedCornerShape(5.dp, 12.dp)), contentAlignment = Alignment.Center) { StreakIcon(item.kind) }
                    }
                }
            Text((single?.days ?: active.size).toString(), fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, color = colors.text, fontSize = 12.sp)
            if (single == null) Image(painterResource(R.drawable.ic_paper_arrow), null, Modifier.size(20.dp).rotate(if (inspecting) -90f else 90f))
        }
        if (inspecting) {
            Column(
                Modifier.background(colors.surface, RoundedCornerShape(5.dp, 14.dp)).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                active.forEach { item ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StreakIcon(item.kind)
                        Text("${item.kind.label()}: ${item.days} ${if (item.days == 1) "dia" else "dias"}", fontFamily = ManropeFamily, fontSize = 12.sp, color = colors.text)
                    }
                }
            }
        }
    }
}

@Composable
private fun StreakIcon(kind: StreakKind) {
    if (kind == StreakKind.Pomodoro) { StreakTomato(); return }
    val art = when (kind) {
        StreakKind.Pomodoro -> R.drawable.art_tomato_0
        StreakKind.Timer -> R.drawable.art_profile_streak_timer
        StreakKind.Mathematics -> R.drawable.art_profile_streak_math
        StreakKind.English -> R.drawable.art_profile_streak_english
    }
    Image(painterResource(art), null, Modifier.size(if (kind == StreakKind.Pomodoro) 24.dp else 28.dp))
}

/** Geometria e cores de .streak-tomato.is-active em styles.css, sem usar o tomate do mostrador. */
@Composable
private fun StreakTomato() {
    Canvas(Modifier.size(24.dp, 32.dp)) {
        scale(size.width / 30f, size.height / 40f, pivot = Offset.Zero) {
            translate(top = 8f) {
                drawRoundRect(Color(0x526F1833), Offset(0f, 9f), Size(30f, 26f), CornerRadius(13.2f, 12f))
                drawRoundRect(Color(0xFFA52C29), Offset(0f, 5f), Size(30f, 26f), CornerRadius(13.2f, 12f))
                val fill = Brush.linearGradient(0f to Color(0xFFFF8C70), 0.27f to Color(0xFFFF8C70), 0.28f to Color(0xFFED4938), 1f to Color(0xFFED4938), start = Offset.Zero, end = Offset(30f, 26f))
                drawRoundRect(fill, size = Size(30f, 26f), cornerRadius = CornerRadius(13.2f, 12f))
                rotate(12f, Offset(17f, -3f)) { drawRect(Color(0xFF5C2D18), Offset(15f, -8f), Size(4f, 10f)) }
                rotate(-4f, Offset(15.5f, 1.5f)) {
                    val leaf = Path()
                    listOf(50f to 20f, 22f to 0f, 30f to 30f, 0f to 45f, 30f to 60f, 18f to 100f, 50f to 70f, 82f to 100f, 70f to 60f, 100f to 45f, 70f to 30f, 78f to 0f).forEachIndexed { i, (x, y) ->
                        if (i == 0) leaf.moveTo(3f + x * .25f, -5f + y * .13f) else leaf.lineTo(3f + x * .25f, -5f + y * .13f)
                    }
                    leaf.close(); drawPath(leaf, Color(0xFF62BD67))
                }
            }
        }
    }
}
