package olenastudy.app.ui.agenda

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt
import olenastudy.app.R
import olenastudy.app.domain.agenda.Agenda
import olenastudy.app.domain.agenda.ChartItem
import olenastudy.app.domain.agenda.Dashboard
import olenastudy.app.domain.agenda.StudyCategory
import olenastudy.app.domain.agenda.StudyData
import olenastudy.app.domain.agenda.StudyPractice
import olenastudy.app.domain.agenda.StudyRules
import olenastudy.app.domain.agenda.WeekDay
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.PaperButton
import olenastudy.app.ui.components.PaperButtonStyle
import olenastudy.app.ui.components.PaperCard
import olenastudy.app.ui.components.PaperDigits
import olenastudy.app.ui.math.placeArt

private val SliceColors = listOf(0xFFFACC15, 0xFF38A4AD, 0xFFE55670, 0xFF7C3AED, 0xFFE8A43B).map { Color(it) }
private val SliceDepths = listOf(0xFFB58B15, 0xFF256B74, 0xFFA73750, 0xFF51259B, 0xFFA56B25).map { Color(it) }

private data class Place(val id: String, val title: String, val subject: String)

private val Places = listOf(
    Place("foundations", "Pátio das Primeiras Contas", "Ensino fundamental"),
    Place("school", "Oficina das Equações", "Ensino médio"),
    Place("advanced", "Torre das Funções", "Pré-cálculo"),
    Place("calculus1", "Ponte das Tangentes", "Cálculo I"),
    Place("calculus2", "Porto das Integrais", "Cálculo II"),
    Place("calculus3", "Mirante dos Vetores", "Cálculo III"),
)

private fun rangeDate(date: String): String =
    Agenda.parseDate(date)?.format(DateTimeFormatter.ofPattern("d MMM", PtBr)).orEmpty()

/** O painel "Meu estudo": o que foi feito no período escolhido no calendário. */
@Composable
fun AgendaStudyPanel(study: StudyData, range: Pair<String, String>, zone: ZoneId) {
    val colors = OlenaTheme.colors
    var section by remember { mutableStateOf("focus") }
    var pomodoro by remember { mutableStateOf(false) }
    var islandId by remember { mutableStateOf<String?>(null) }
    val category = when (section) {
        "notes" -> StudyCategory.Notes
        "islands" -> StudyCategory.Islands
        else -> if (pomodoro) StudyCategory.Pomodoro else StudyCategory.Timer
    }
    val practice = study.practice.filter { StudyRules.day(it.completedAt, zone).let { day -> day >= range.first && day <= range.second } }
    val available = Places.filter { place -> practice.any { it.islandId == "mathematics:${place.id}" } }
    val activeIsland = available.firstOrNull { "mathematics:${it.id}" == islandId } ?: available.firstOrNull()
    val data = if (category == StudyCategory.Islands && activeIsland != null) {
        study.copy(practice = practice.filter { it.islandId == "mathematics:${activeIsland.id}" })
    } else study
    val dashboard = StudyRules.dashboard(data, range, category, zone)
    val total = dashboard.pie.sumOf { it.value }

    PaperCard(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Meu estudo", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, color = colors.text)
                Text(
                    rangeDate(range.first) + if (range.first != range.second) " a ${rangeDate(range.second)}" else "",
                    style = MaterialTheme.typography.bodyMedium, color = colors.muted,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    Triple("focus", "Foco", R.drawable.ic_nav_focus_claro to R.drawable.ic_nav_focus_escuro),
                    Triple("notes", "Caderno", R.drawable.ic_nav_library_claro to R.drawable.ic_nav_library_escuro),
                    Triple("islands", "Praticar", R.drawable.ic_nav_gamepad_claro to R.drawable.ic_nav_gamepad_escuro),
                ).forEach { (id, label, icons) ->
                    val picked = section == id
                    PaperButton(
                        label, { section = id }, Modifier.weight(1f).semantics { selected = picked },
                        if (picked) PaperButtonStyle.Primary else PaperButtonStyle.Quiet,
                        horizontalPadding = 6.dp,
                        leading = { Image(painterResource(if (picked || colors.isDark) icons.second else icons.first), null, Modifier.size(22.dp)) },
                    )
                }
            }
            if (section == "focus") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(false to "Cronômetro", true to "Pomodoro").forEach { (value, label) ->
                        val picked = pomodoro == value
                        PaperButton(
                            label, { pomodoro = value }, Modifier.weight(1f).semantics { selected = picked },
                            if (picked) PaperButtonStyle.Primary else PaperButtonStyle.Quiet,
                        )
                    }
                }
            }
            if (total > 0) {
                Column {
                    Text("$total ${dashboard.unit}", style = MaterialTheme.typography.titleMedium, color = colors.text)
                    val legacy = when (dashboard.legacy) {
                        0 -> ""
                        1 -> " 1 sessão antiga sem modalidade, fora destes gráficos."
                        else -> " ${dashboard.legacy} sessões antigas sem modalidade, fora destes gráficos."
                    }
                    Text(dashboard.note + legacy, style = MaterialTheme.typography.bodyMedium, color = colors.muted)
                }
                Charts(dashboard, "$category${range.first}${range.second}${activeIsland?.id}")
            } else {
                Text(
                    when (category) {
                        StudyCategory.Islands -> "Nenhuma resposta registrada nas ilhas neste período. O progresso antigo sem data não entra neste filtro."
                        StudyCategory.Notes -> "Nenhum caderno, pasta ou Note criado neste período. Os seus itens continuam na estante."
                        StudyCategory.Timer -> "Nenhuma sessão de cronômetro concluída neste período."
                        StudyCategory.Pomodoro -> "Nenhuma sessão de Pomodoro concluída neste período."
                    },
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodyLarge, color = colors.muted,
                )
            }
            if (category == StudyCategory.Notes) {
                dashboard.entries.forEach { entry ->
                    Column {
                        Text(entry.title.ifEmpty { "Sem título" }, style = MaterialTheme.typography.titleSmall, color = colors.text)
                        Text("${entry.label} · ${rangeDate(entry.date)}", style = MaterialTheme.typography.bodyMedium, color = colors.muted)
                    }
                }
            }
            if (section == "focus") {
                val mode = if (pomodoro) "pomodoro" else "timer"
                val (days, longest) = StudyRules.focusDays(study.sessions, mode, range, zone)
                if (days > 0) {
                    Text(
                        "$days ${if (days == 1) "dia" else "dias"} de foco no período" + if (longest > 1) " · $longest dias consecutivos" else "",
                        style = MaterialTheme.typography.bodyMedium, color = colors.text,
                    )
                }
                val active = study.sessions.filter { it.mode == mode }.map { StudyRules.day(it.completedAt, zone) }.toSet()
                FocusWeek(StudyRules.week(active, range), pomodoro)
            }
            if (category == StudyCategory.Islands && activeIsland != null) {
                IslandProgress(available, activeIsland, practice) { islandId = "mathematics:${it.id}" }
            }
        }
    }
}

/** Barras por período e a rosca por grupo. Tocar numa barra, fatia ou legenda mostra o valor exato. */
@Composable
private fun Charts(data: Dashboard, key: String) {
    val colors = OlenaTheme.colors
    val bars = data.bars.filter { it.value > 0 }
    val slices = data.pie.filter { it.value > 0 }
    val barTotal = bars.sumOf { it.value }
    val total = slices.sumOf { it.value }
    var inspected by remember(key) { mutableStateOf<Pair<ChartItem, Int>?>(null) }
    if (bars.isNotEmpty()) {
        val maximum = bars.maxOf { it.value }
        Text(data.barTitle, style = MaterialTheme.typography.titleSmall, color = colors.text)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
            bars.forEach { item ->
                Column(
                    Modifier.weight(1f).clickable(role = Role.Button) { inspected = item to barTotal }
                        .semantics { contentDescription = "${item.label}: ${item.value} ${data.unit}" },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    PaperDigits(item.value.toString(), digitHeight = 16.dp)
                    Box(Modifier.height(80.dp).width(22.dp), contentAlignment = Alignment.BottomCenter) {
                        Box(Modifier.width(22.dp).height((80 * item.value / maximum).coerceAtLeast(4).dp).clip(FieldShape).background(SliceColors[3]))
                    }
                    Text(item.label, fontSize = 10.sp, color = colors.muted, textAlign = TextAlign.Center)
                }
            }
        }
    }
    if (total > 0) {
        Text(data.pieTitle, style = MaterialTheme.typography.titleSmall, color = colors.text)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(120.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(120.dp).semantics { contentDescription = data.pieTitle + ": " + slices.joinToString { "${it.label}: ${it.value} ${data.unit}" } }) {
                    val width = 18.dp.toPx()
                    val arc = Size(size.width - width, size.height - width - 5.dp.toPx())
                    var start = -90f
                    slices.forEachIndexed { index, item ->
                        val sweep = 360f * item.value / total
                        val gap = if (slices.size == 1) 0f else minOf(3f, sweep / 5)
                        drawArc(SliceDepths[index], start + gap / 2, sweep - gap, false, Offset(width / 2, width / 2 + 5.dp.toPx()), arc, style = Stroke(width))
                        drawArc(SliceColors[index], start + gap / 2, sweep - gap, false, Offset(width / 2, width / 2), arc, style = Stroke(width))
                        start += sweep
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    PaperDigits(total.toString(), digitHeight = 20.dp)
                    Text(data.unit, fontSize = 11.sp, color = colors.muted)
                }
            }
            Column(Modifier.weight(1f)) {
                slices.forEachIndexed { index, item ->
                    Row(
                        Modifier.fillMaxWidth().clickable(role = Role.Button) { inspected = item to total }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(Modifier.size(10.dp).background(SliceColors[index], FieldShape))
                        Text(item.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = colors.text)
                        Text("${item.value} ${data.unit}", style = MaterialTheme.typography.labelLarge, color = colors.text)
                    }
                }
            }
        }
        if (slices.size == 1) Text("Um grupo registrado: 100% do total.", style = MaterialTheme.typography.bodyMedium, color = colors.muted)
    }
    Text(
        inspected?.let { (item, base) -> "${item.label}: ${item.value} ${data.unit} · ${(item.value * 100.0 / base.coerceAtLeast(1)).roundToInt()}% do total" }
            ?: "Toque nas barras ou fatias para inspecionar.",
        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.bodyMedium, color = colors.muted,
    )
}

@Composable
private fun FocusWeek(week: List<WeekDay>, pomodoro: Boolean) {
    val colors = OlenaTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(if (pomodoro) "Sua semana de Pomodoro" else "Seu jardim de foco", style = MaterialTheme.typography.titleSmall, color = colors.text)
        Row(Modifier.fillMaxWidth()) {
            week.forEach { day ->
                Column(
                    Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = "${day.label}, ${day.key}: ${if (day.active) "concluído" else "sem registro no filtro"}" },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(day.label, fontSize = 12.sp, color = colors.muted)
                    if (pomodoro) {
                        Image(painterResource(R.drawable.art_tomato_0), null, Modifier.size(34.dp).alpha(if (day.active) 1f else 0.3f))
                    } else {
                        Image(
                            painterResource(if (day.active) R.drawable.art_streak_flower_active else R.drawable.art_streak_flower_inactive),
                            null, Modifier.size(width = 34.dp, height = 44.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IslandProgress(places: List<Place>, active: Place, practice: List<StudyPractice>, onSelect: (Place) -> Unit) {
    val colors = OlenaTheme.colors
    val index = places.indexOf(active).coerceAtLeast(0)
    val rows = practice.filter { it.islandId == "mathematics:${active.id}" }
    val visit by rememberUpdatedState { step: Int -> places.getOrNull(index + step)?.let(onSelect) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        PaperButton(
            "‹", { visit(-1) }, Modifier.semantics { contentDescription = "Ilha anterior" }, PaperButtonStyle.Quiet,
            enabled = index > 0, horizontalPadding = 12.dp,
        )
        Column(
            Modifier.weight(1f).pointerInput(Unit) {
                var moved = 0f
                detectHorizontalDragGestures(
                    onDragStart = { moved = 0f },
                    onDragEnd = { if (moved > 40.dp.toPx()) visit(-1) else if (moved < -40.dp.toPx()) visit(1) },
                ) { change, amount ->
                    change.consume()
                    moved += amount
                }
            },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(painterResource(placeArt(active.id)), "Ilha ${active.title}", Modifier.size(180.dp))
            Text("${active.subject} · ${index + 1}/${places.size}", style = MaterialTheme.typography.bodyMedium, color = colors.muted)
            Text(active.title, style = MaterialTheme.typography.titleMedium, color = colors.text, textAlign = TextAlign.Center)
            val answers = rows.sumOf { it.answers }
            val correct = rows.sumOf { it.correct }
            if (answers > 0) Text("$answers respostas no período", style = MaterialTheme.typography.bodyMedium, color = colors.text)
            if (correct > 0) Text("$correct acertos no período", style = MaterialTheme.typography.bodyMedium, color = colors.text)
        }
        PaperButton(
            "›", { visit(1) }, Modifier.semantics { contentDescription = "Próxima ilha" }, PaperButtonStyle.Quiet,
            enabled = index < places.lastIndex, horizontalPadding = 12.dp,
        )
    }
}
