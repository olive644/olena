package olenastudy.app.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import java.time.ZoneId
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import olenastudy.app.R
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.data.auth.AccountState
import olenastudy.app.data.account.Loadable
import olenastudy.app.data.home.IslandMemory
import olenastudy.app.data.math.MathLocalStore
import olenastudy.app.data.practice.PracticeQueue
import olenastudy.app.data.practice.practiceStorage
import olenastudy.app.domain.agenda.StudyEvent
import olenastudy.app.domain.agenda.StudyTask
import olenastudy.app.domain.focus.FlowerState
import olenastudy.app.domain.home.IslandChoice
import olenastudy.app.domain.home.LastIsland
import olenastudy.app.domain.home.PracticeHero
import olenastudy.app.domain.home.PracticeSummary
import olenastudy.app.domain.math.MATH_COURSE_IDS
import olenastudy.app.domain.practice.PracticeIslands
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.PaperDigits
import olenastudy.app.ui.components.paperPanel
import olenastudy.app.ui.english.EnglishPartArt
import olenastudy.app.ui.home.HeroCarousel
import olenastudy.app.ui.math.MathPlaceScene

/** Dados do "Espaço do aluno" que vêm do aparelho. */
data class HomeData(
    /** Tarefas ainda não concluídas, de qualquer dia. */
    val todayEvents: List<StudyEvent>,
    val focusMinutesToday: Int,
    val flower: FlowerState,
    /** Estágio do tomate quando o modo de foco é o Pomodoro; nulo mostra a flor. */
    val tomatoStage: Int?,
    val today: String,
)

data class HomeActions(
    val onEnterIsland: (IslandChoice) -> Unit,
    val onFocus: () -> Unit,
)

private val EnglishPartNames = listOf("welcome", "habits", "memories", "plans", "ideas", "meaning", "market", "archive")
private val StudentShape = RoundedCornerShape(topStart = 5.dp, topEnd = 13.dp, bottomEnd = 6.dp, bottomStart = 11.dp)

/** Cartão do Espaço do aluno: base de 4 na cor da linha e cantos de papel; [pattern] liga o céu recortado de fundo. */
@Composable
private fun Modifier.studentCard(facet: Color? = null, pattern: Boolean = false): Modifier {
    val colors = OlenaTheme.colors
    val corner = facet?.copy(alpha = 0.18f) ?: colors.soft
    val card = paperPanel(
        fill = colors.surface,
        base = colors.line,
        facetLight = corner,
        facetDark = corner,
        border = colors.line,
        shape = StudentShape,
        radius = 13.dp,
        facet = 31.dp,
        shift = 4.dp,
    )
    if (!pattern) return card
    val sky = ImageBitmap.imageResource(if (colors.isDark) R.drawable.art_sky_pattern_dark else R.drawable.art_sky_pattern_light)
    return card.drawBehind {
        val width = 340.dp.toPx()
        val height = width * sky.height / sky.width
        val x = (size.width - width) * 0.75f
        var y = (size.height - height) * 0.3f
        while (y > 0f) y -= height
        while (y < size.height) {
            drawImage(sky, dstOffset = IntOffset(x.toInt(), y.toInt()), dstSize = IntSize(width.toInt(), height.toInt()), alpha = 0.055f)
            y += height
        }
    }
}

/** Surge subindo 10 px em 280 ms, como `student-reveal`. */
@Composable
private fun Modifier.reveal(delayMillis: Int = 0): Modifier {
    val reduce = LocalReduceMotion.current
    val shown = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (reduce) shown.snapTo(1f) else shown.animateTo(1f, tween(280, delayMillis, LinearOutSlowInEasing))
    }
    return graphicsLayer {
        alpha = shown.value
        translationY = (1f - shown.value) * 10.dp.toPx()
    }
}

@Composable
private fun rememberNow(): Long {
    val owner = LocalLifecycleOwner.current
    val now by produceState(System.currentTimeMillis(), owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (isActive) {
                value = System.currentTimeMillis()
                delay(60_000L - value % 60_000L)
            }
        }
    }
    return now
}

/** Práticas da conta somadas ao que ainda está na fila deste aparelho. */
@Composable
private fun rememberPractice(): Pair<PracticeSummary, ZoneId> {
    val context = LocalContext.current
    val store = remember { MathLocalStore(context) }
    val queue = remember { PracticeQueue(store.practiceStorage()) }
    val revision by MathLocalStore.rewardsRevision.collectAsStateWithLifecycle()
    val runtime = LocalAccountRuntime.current
    if (runtime == null) {
        return remember(revision) { PracticeSummary.of(queue.pending("")) to ZoneId.systemDefault() }
    }
    val session by runtime.session.state.collectAsStateWithLifecycle()
    val snapshot by runtime.snapshot.collectAsStateWithLifecycle()
    val uid = (session as? AccountState.SignedIn)?.uid
    val account = ((snapshot as? Loadable.Ready)?.value?.takeIf { it.uid == uid }?.streaks as? AccountResult.Ok)?.value
    return remember(uid, account, revision) {
        val pending = PracticeSummary.of(queue.pending(uid.orEmpty()))
        ((account?.practiceSummary ?: PracticeSummary()) + pending) to (account?.zone ?: ZoneId.systemDefault())
    }
}

/** Início do app, igual ao Espaço do aluno do site: carrossel de prática, atalhos, contadores, tarefas e agenda. */
@Composable
fun HomeScreen(data: HomeData, actions: HomeActions) {
    val context = LocalContext.current
    val now = rememberNow()
    val (practice, zone) = rememberPractice()
    val priority = PracticeHero.priority(practice, now, zone)
    val entered = remember(now) { IslandMemory(context).read(MathLocalStore(context).syncOwner()) }
    val destination = LastIsland.of(practice, now, entered, MATH_COURSE_IDS)
    val shortcutHeight = (LocalConfiguration.current.screenWidthDp * 0.38f).dp.coerceIn(130.dp, 200.dp)
    val goalMinutes = rememberSettingsState().choice(olenastudy.app.data.settings.SettingChoices.DailyGoal).toIntOrNull()?.takeIf { it > 0 }

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 24.dp),
    ) {
        HeroCarousel(
            priority,
            // O botão de Matemática do carrossel entra na primeira ilha, como no site.
            onPractice = { actions.onEnterIsland(IslandChoice.Mathematics(MATH_COURSE_IDS.first())) },
            onEnglishPractice = { actions.onEnterIsland(IslandChoice.English(0)) },
        )
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth().reveal(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Destination("Explorar as ilhas", Color(0xFF26BDD3), shortcutHeight, Modifier.weight(1f), { actions.onEnterIsland(destination) }) { art ->
                when (destination) {
                    is IslandChoice.English ->
                        Image(painterResource(EnglishPartArt.getValue(EnglishPartNames[destination.part])), null, Modifier.size(art), contentScale = ContentScale.Fit)
                    is IslandChoice.Mathematics -> MathPlaceScene(destination.course, active = true, animate = true, modifier = Modifier.size(art))
                }
            }
            Destination("Hora de focar", Color(0xFFFACC15), shortcutHeight, Modifier.weight(1f), actions.onFocus) { art ->
                val stage = data.tomatoStage
                if (stage != null) FocusTomato(stage, TomatoStages[stage], Modifier.size(art * 0.6f))
                else FocusRose(data.flower.progress, data.flower.wilted, Modifier.size(art))
            }
        }
        Spacer(Modifier.height(20.dp))
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Max).reveal().semantics { contentDescription = "Resumo de hoje" },
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val cell = Modifier.weight(1f).fillMaxHeight()
            // No celular o site esconde as legendas; só a da meta diária aparece.
            Metric(R.drawable.ic_student_focus, "Foco", data.focusMinutesToday, goalMinutes?.let { "${data.focusMinutesToday} de $it minutos da meta diária" }, cell)
        }
    }
}

@Composable
private fun Destination(label: String, facet: Color, height: Dp, modifier: Modifier, onClick: () -> Unit, art: @Composable (Dp) -> Unit) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    BoxWithConstraints(
        modifier.height(height)
            .studentCard(facet, pattern = true)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        art(min(maxWidth * 0.8f, 160.dp))
        if (focused) FocusUnderline(Modifier.align(Alignment.BottomCenter))
    }
}

/** Foco de teclado em papel: sublinhado amarelo, sem moldura. */
@Composable
private fun FocusUnderline(modifier: Modifier) {
    Box(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).height(3.dp).background(OlenaTheme.colors.yellow))
}

@Composable
private fun Metric(@DrawableRes icon: Int, label: String, value: Int, hint: String?, modifier: Modifier) {
    val colors = OlenaTheme.colors
    Column(modifier.studentCard().padding(15.dp)) {
        Image(painterResource(icon), null, Modifier.size(32.dp))
        Spacer(Modifier.height(2.dp))
        Text(label.uppercase(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, fontSize = 9.3.sp, lineHeight = 13.sp, letterSpacing = 0.37.sp, maxLines = 1, color = colors.muted)
        Spacer(Modifier.height(3.dp))
        PaperDigits(value.coerceIn(0, 9999).toString(), digitHeight = 40.dp)
        if (hint != null) {
            Spacer(Modifier.height(4.dp))
            Text(hint, style = MaterialTheme.typography.bodySmall, fontSize = 11.sp, lineHeight = 15.sp, color = colors.muted)
        }
    }
}

@Composable
private fun PanelHeading(label: String, title: String, @DrawableRes icon: Int, action: (@Composable () -> Unit)? = null) {
    val colors = OlenaTheme.colors
    Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text(label.uppercase(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, letterSpacing = 0.9.sp, color = colors.violetDark)
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Image(painterResource(icon), null, Modifier.size(28.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontSize = 18.sp, color = colors.text, modifier = Modifier.semantics { heading() })
            }
        }
        action?.invoke()
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
}

/** Cores de `agendaItemColor`: tarefa em verde-água, estudo em violeta, compromisso em amarelo. */
private fun eventColor(event: StudyEvent) = if (event.kind == "study") Color(0xFFA779EF) else Color(0xFFFACC15)
private val TaskColor = Color(0xFF38A4AD)

private fun subjectName(id: String): String =
    PracticeIslands.all.firstOrNull { id == "subject-island-${it.id}" || (it.id == "english" && id == "subject-english") }?.subject ?: "Sem matéria"

@Composable
private fun CheckButton(checked: Boolean, label: String, onClick: () -> Unit) {
    val colors = OlenaTheme.colors
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shape = RoundedCornerShape(topStart = 4.dp, topEnd = 12.dp, bottomEnd = 4.dp, bottomStart = 9.dp)
    val fill = if (checked) Color(0xFFFACC15) else if (colors.isDark) Color(0xFF292432) else Color(0xFFFFFDF8)
    val edge = if (checked) Color(0xFFB99100) else if (colors.isDark) Color(0xFF51465D) else Color(0xFFD8CDB9)
    val ink = if (checked || !colors.isDark) Color(0xFF292432) else colors.text
    Box(
        Modifier.size(44.dp)
            .paperPanel(fill, edge, Color.Transparent, Color.Transparent, edge, shape, radius = 12.dp, facet = 0.dp, shift = 3.dp)
            .clickable(interactionSource = source, indication = null, role = Role.Checkbox, onClick = onClick)
            .semantics { contentDescription = label; selected = checked },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(24.dp)) {
            val unit = size.width / 24f
            val tick = Path().apply {
                moveTo(4f * unit, 12.5f * unit)
                lineTo(9.5f * unit, 18f * unit)
                lineTo(20f * unit, 6.5f * unit)
            }
            drawPath(tick, ink.copy(alpha = if (checked) 1f else 0.45f), style = Stroke(3.5f * unit))
        }
        if (focused) FocusUnderline(Modifier.align(Alignment.BottomCenter))
    }
}
