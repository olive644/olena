package olenastudy.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import olenastudy.app.R
import olenastudy.app.domain.profile.ProfileStreak
import olenastudy.app.domain.profile.StreakKind
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.LocalHighlightSelections

internal fun StreakKind.label(): String = when (this) {
    StreakKind.Pomodoro -> "Pomodoro"
    StreakKind.Timer -> "Cronômetro"
    StreakKind.Mathematics -> "Ilhas de prática"
    StreakKind.English -> "Inglês"
    StreakKind.Daily -> "Sequência de dias"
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
    // A sequência do próprio aluno abre a tela inteira; o resto continua no detalhe flutuante.
    val openScreen = LocalOpenStreak.current.takeIf { single?.record != null }
    val description = single?.let { "${it.kind.label()}: ${it.days} ${if (it.days == 1) "dia" else "dias"}" }
        ?: "Sequências ativas: ${active.size}"
    Box {
        Row(
            Modifier.heightIn(min = 44.dp)
                .testTag("profile-streak-trigger")
                .streakPaperShadow(colors.line, 0.dp, 3.dp, RoundedCornerShape(6.dp, 14.dp))
                .background(colors.soft, RoundedCornerShape(6.dp, 14.dp, 6.dp, 14.dp))
                .profileAction(role = Role.Button, onClick = { if (openScreen != null) openScreen() else inspecting = !inspecting })
                .semantics { contentDescription = description; stateDescription = if (inspecting) "Expandido" else "Recolhido" }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (single == null) 10.dp else 6.dp),
        ) {
            if (single != null) StreakIcon(single.kind) else
                Row(Modifier.padding(end = 2.dp), horizontalArrangement = Arrangement.spacedBy((-10).dp)) {
                    active.forEach { item ->
                        Box(Modifier.size(32.dp)
                            .streakPaperShadow(colors.line, (-2).dp, 1.dp, RoundedCornerShape(5.dp, 12.dp))
                            .background(colors.soft, RoundedCornerShape(5.dp, 12.dp)),
                            contentAlignment = Alignment.Center) { StreakIcon(item.kind) }
                    }
                }
            Text((single?.days ?: active.size).toString(), fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, color = colors.text, fontSize = 12.sp)
            if (single == null) Image(painterResource(R.drawable.ic_paper_arrow), null, Modifier.size(20.dp).rotate(if (inspecting) -90f else 90f))
        }
        if (inspecting) {
            val density = LocalDensity.current
            val configuration = LocalConfiguration.current
            val gap = if (single == null) 10.dp else 8.dp
            Popup(
                popupPositionProvider = StreakDetailPositionProvider(
                    with(density) { gap.roundToPx() }, with(density) { 16.dp.roundToPx() }),
                onDismissRequest = { inspecting = false },
                properties = PopupProperties(focusable = true),
            ) {
                ProfileStreakDetail(active, Modifier
                    .width(minOf(if (single == null) 280.dp else if (single.record != null) 320.dp else 240.dp,
                        (configuration.screenWidthDp - 64).coerceAtLeast(1).dp))
                    .heightIn(max = (configuration.screenHeightDp - 32).coerceAtLeast(1).dp))
            }
        }
    }
}

/** Recorte em papel sem desfoque, com os deslocamentos do box-shadow original. */
private fun Modifier.streakPaperShadow(color: Color, x: Dp, y: Dp, shape: Shape): Modifier = drawBehind {
    val outline = shape.createOutline(size, layoutDirection, this)
    translate(x.toPx(), y.toPx()) { drawOutline(outline, color) }
}

/** Fora do fluxo do perfil para não ser recortado pela capa ou pelo scroll ancestral. */
internal class StreakDetailPositionProvider(private val gap: Int, private val margin: Int) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize,
        layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val maxX = (windowSize.width - popupContentSize.width - margin).coerceAtLeast(0)
        val maxY = (windowSize.height - popupContentSize.height - margin).coerceAtLeast(0)
        val preferredX = if (layoutDirection == LayoutDirection.Ltr) anchorBounds.left
            else anchorBounds.right - popupContentSize.width
        val below = anchorBounds.bottom + gap
        val above = anchorBounds.top - gap - popupContentSize.height
        val preferredY = when {
            below <= maxY -> below
            above >= margin -> above
            else -> below
        }
        return IntOffset(preferredX.coerceIn(minOf(margin, maxX), maxX),
            preferredY.coerceIn(minOf(margin, maxY), maxY))
    }
}

/** O grupo usa grade de ícone28px e duas linhas de texto como o CSS original. */
@Composable
internal fun ProfileStreakDetail(active: List<ProfileStreak>, modifier: Modifier = Modifier) {
    val colors = OlenaTheme.colors
    val shape = RoundedCornerShape(5.dp, 14.dp)
    val bottom = if (LocalHighlightSelections.current) Color(0xFFFACC15) else colors.line
    Column(modifier.testTag("profile-streak-detail").clip(shape).background(colors.surface)
        .border(1.dp, colors.line, shape)
        .drawWithContent {
            drawContent()
            drawRect(bottom, Offset(0f, size.height - 4.dp.toPx()), Size(size.width, 4.dp.toPx()))
        }
        .verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        active.forEach { item ->
            val days = "${item.days} ${if (item.days == 1) "dia" else "dias"}"
            if (active.size == 1) {
                val record = item.record
                val today = item.today
                if (record != null && today != null) {
                    Column(Modifier.fillMaxWidth().semantics { contentDescription = "${item.kind.label()}: $days" },
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PaperFlame(Modifier.size(56.dp, 66.dp), days = item.days)
                        StreakNumber(item.days, height = 48.dp)
                        Text(item.kind.label(), fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = colors.text)
                        DailyStreakWeek(record, today)
                    }
                } else Text("${item.kind.label()}: $days", fontFamily = ManropeFamily, fontSize = 12.sp, color = colors.text)
            } else {
                Row(Modifier.fillMaxWidth().clearAndSetSemantics {
                    text = AnnotatedString("${item.kind.label()}: $days")
                }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) { StreakIcon(item.kind) }
                    Column(Modifier.weight(1f)) {
                        Text(item.kind.label(), fontFamily = ManropeFamily, fontSize = 12.sp, color = colors.text)
                        Text(days, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = colors.text)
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
        StreakKind.Daily -> R.drawable.ic_streak_flame
    }
    Image(painterResource(art), null, Modifier.size(if (kind == StreakKind.Pomodoro) 24.dp else 28.dp))
}

/** Geometria e cores de .streak-tomato.is-active em styles.css, sem usar o tomate do mostrador. */
@Composable
private fun StreakTomato() {
    Canvas(Modifier.size(24.dp)) {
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
