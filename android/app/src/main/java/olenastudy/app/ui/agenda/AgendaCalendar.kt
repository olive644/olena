package olenastudy.app.ui.agenda

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import kotlin.math.roundToInt
import olenastudy.app.R
import olenastudy.app.domain.agenda.Agenda
import olenastudy.app.domain.agenda.AgendaDates
import olenastudy.app.domain.agenda.Calendar
import olenastudy.app.domain.agenda.DayBlock
import olenastudy.app.domain.agenda.DayLayout
import olenastudy.app.domain.agenda.Holidays
import olenastudy.app.domain.agenda.StudyEvent
import olenastudy.app.domain.agenda.StudyTask
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.PaperButton
import olenastudy.app.ui.components.PaperButtonStyle
import olenastudy.app.ui.components.PaperCheckbox
import olenastudy.app.ui.components.PaperDigits

private val Purple = Color(0xFF7433E0)

internal fun monthName(month: Int): String =
    java.time.Month.of(month).getDisplayName(TextStyle.FULL, PtBr).replaceFirstChar(Char::uppercase)

/** "Dezembro De 2026": o site capitaliza cada palavra. */
fun monthTitle(date: LocalDate): String = "${monthName(date.monthValue)} De ${date.year}"

/** "Quinta-Feira, 10 De Dezembro", como o título do dia no site. */
fun dayTitle(date: LocalDate): String =
    date.format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", PtBr)).split(" ").joinToString(" ") { part ->
        part.split("-").joinToString("-") { it.replaceFirstChar(Char::uppercase) }
    }

/** O botão do calendário, o mês visível e "Ir para hoje". */
@Composable
fun MonthHeader(date: LocalDate, today: LocalDate, onPick: (LocalDate) -> Unit) {
    val colors = OlenaTheme.colors
    var open by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        PaperButton(
            "", { open = true }, Modifier.semantics { contentDescription = "Escolher mês" }, PaperButtonStyle.Quiet, horizontalPadding = 12.dp,
            leading = { Image(painterResource(R.drawable.ic_agenda_month_art), null, Modifier.size(36.dp)) },
        )
        Text(monthTitle(date), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = colors.text)
        PaperButton("Ir para hoje", { onPick(today) }, horizontalPadding = 14.dp)
    }
    if (open) {
        var year by remember { mutableStateOf(date.year.toString()) }
        val number = year.toIntOrNull()?.coerceIn(1, 9999) ?: date.year
        fun choose(value: LocalDate) {
            open = false
            onPick(value)
        }
        AgendaSheet("Escolher mês", { open = false }, "Fechar seletor de mês") {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PaperButton("‹", { year = (number - 1).coerceAtLeast(1).toString() }, Modifier.semantics { contentDescription = "Ano anterior" }, PaperButtonStyle.Quiet)
                AgendaTextField(year, { year = it.filter(Char::isDigit) }, "Ano", Modifier.weight(1f), limit = 4, keyboard = KeyboardOptions(keyboardType = KeyboardType.Number))
                PaperButton("›", { year = (number + 1).coerceAtMost(9999).toString() }, Modifier.semantics { contentDescription = "Próximo ano" }, PaperButtonStyle.Quiet)
            }
            (1..12).chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { month ->
                        val picked = date.year == number && date.monthValue == month
                        PaperButton(
                            monthName(month).lowercase(), { choose(LocalDate.of(number, month, 1)) },
                            Modifier.weight(1f).semantics { selected = picked },
                            if (picked) PaperButtonStyle.Primary else PaperButtonStyle.Quiet,
                            horizontalPadding = 4.dp,
                        )
                    }
                }
            }
            PaperButton("Este mês", { choose(today) }, Modifier.fillMaxWidth(), PaperButtonStyle.Quiet)
        }
    }
}

/** O que cada dia da grade mostra. */
data class DayMarks(val count: Int, val colors: List<Color>, val studied: Boolean)

/**
 * Grade do mês. Um toque escolhe o dia; segurar e arrastar escolhe um intervalo, como no site.
 */
@Composable
fun MonthGrid(
    selectedDate: LocalDate,
    today: LocalDate,
    range: Pair<String, String>?,
    marks: (String) -> DayMarks,
    onTap: (String) -> Unit,
    onRange: (String, String) -> Unit,
    onRangeEnd: (String, String) -> Unit,
) {
    val colors = OlenaTheme.colors
    val days = AgendaDates.month(selectedDate)
    val latestDays by rememberUpdatedState(days)
    val change by rememberUpdatedState(onRange)
    val finish by rememberUpdatedState(onRangeEnd)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Weekdays.forEach {
                Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium, color = colors.muted)
            }
        }
        BoxWithConstraints {
            val gap = 4.dp
            val cellHeight = 52.dp
            Column(
                verticalArrangement = Arrangement.spacedBy(gap),
                modifier = Modifier.pointerInput(Unit) {
                    fun at(position: Offset): String? {
                        val column = (position.x / (size.width / 7f)).toInt().coerceIn(0, 6)
                        val row = (position.y / (cellHeight + gap).toPx()).toInt()
                        return latestDays.getOrNull(row * 7 + column)?.toString()
                    }
                    var start: String? = null
                    var end: String? = null
                    detectDragGesturesAfterLongPress(
                        onDragStart = { position ->
                            start = at(position)
                            end = start
                            start?.let { change(it, it) }
                        },
                        onDrag = { event, _ ->
                            event.consume()
                            val date = at(event.position)
                            val first = start
                            if (date != null && first != null) {
                                end = date
                                change(first, date)
                            }
                        },
                        onDragEnd = {
                            val first = start
                            val last = end
                            if (first != null && last != null) finish(first, last)
                        },
                    )
                },
            ) {
                days.chunked(7).forEach { week ->
                    Row(horizontalArrangement = Arrangement.spacedBy(gap), modifier = Modifier.fillMaxWidth()) {
                        week.forEach { day ->
                            val date = day.toString()
                            DayCell(
                                day = day,
                                inMonth = day.month == selectedDate.month,
                                isToday = day == today,
                                picked = day == selectedDate,
                                inRange = range != null && date >= range.first && date <= range.second,
                                marks = marks(date),
                                modifier = Modifier.weight(1f).height(cellHeight),
                                onClick = { onTap(date) },
                            )
                        }
                    }
                }
            }
        }
        Text("◆ Feriado nacional brasileiro", style = MaterialTheme.typography.bodyMedium, color = colors.muted)
    }
}

@Composable
private fun DayCell(day: LocalDate, inMonth: Boolean, isToday: Boolean, picked: Boolean, inRange: Boolean, marks: DayMarks, modifier: Modifier, onClick: () -> Unit) {
    val colors = OlenaTheme.colors
    val holiday = Holidays.of(day.toString())
    val filled = picked || isToday
    val description = "${dayTitle(day)}, ${marks.count} itens" + (holiday?.let { ", feriado nacional: $it" } ?: "")
    Box(
        modifier.clip(FieldShape)
            .background(if (filled) Purple else if (inRange) colors.lavender else Color.Transparent)
            .border(if (isToday && !picked) 2.dp else 1.dp, if (isToday && !picked) colors.yellow else colors.lineStrong, FieldShape)
            .drawBehind {
                if (marks.studied) drawRect(Color(0xFFFACC15), Offset(0f, size.height - 4.dp.toPx()), Size(size.width, 4.dp.toPx()))
            }
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description; selected = picked },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Box(Modifier.graphicsAlpha(if (inMonth || filled) 1f else 0.45f)) {
                PaperDigits(day.dayOfMonth.toString(), digitHeight = 20.dp, darkDigits = filled || colors.isDark)
            }
            if (marks.count > 0) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                    marks.colors.take(2).forEach { Box(Modifier.size(6.dp).background(it, FieldShape)) }
                    Text("${marks.count}", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (filled) Color.White else colors.text)
                }
            }
        }
        if (holiday != null) Box(Modifier.align(Alignment.TopEnd).padding(5.dp).size(7.dp).rotate(45f).background(Color(0xFFFACC15)))
    }
}

private fun Modifier.graphicsAlpha(value: Float): Modifier = if (value == 1f) this else this.then(Modifier.alpha(value))

/** Visão "Lista": os próximos 30 dias, ou os resultados da busca. */
@Composable
fun AgendaList(selectedDate: String, searching: Boolean, events: List<StudyEvent>, tasks: List<StudyTask>, agenda: AgendaContext, onSelect: (String) -> Unit) {
    val colors = OlenaTheme.colors
    val found = if (searching) events.associate { it.id to Calendar.searchDate(it, agenda.zone) } else emptyMap()
    val dates = if (searching) (found.values.filterNotNull() + tasks.map { it.dueDate }).distinct().sorted()
    else List(30) { Agenda.addDays(selectedDate, it.toLong()) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (searching) Text("Resultados da busca", style = MaterialTheme.typography.titleLarge, color = colors.text)
        var shownAny = false
        dates.forEach { date ->
            val dayEvents = Calendar.displayOn(events, date, agenda.zone).filter { !searching || found[it.event.id] == date }
            val dayTasks = tasks.filter { it.dueDate == date }
            if (dayEvents.isEmpty() && dayTasks.isEmpty()) return@forEach
            shownAny = true
            PaperButton(shortDay(date), { onSelect(date) }, style = PaperButtonStyle.Quiet)
            dayEvents.forEach { EventCard(it, date, agenda, share = true) }
            dayTasks.forEach { TaskCard(it, agenda) }
        }
        if (!shownAny) {
            Text(
                if (searching) "Nenhum resultado encontrado." else "Nenhum item corresponde aos filtros nos próximos 30 dias.",
                style = MaterialTheme.typography.bodyLarge, color = colors.muted,
            )
        }
    }
}

private val HourHeight = 48.dp
private val HeaderHeight = 52.dp

/**
 * Grade de horas das visões "Dia" e "Semana". Toque num horário vazio para criar; segure um bloco e arraste para
 * mover; arraste a alça de baixo para mudar a duração.
 */
@Composable
fun TimeGrid(
    week: Boolean,
    selectedDate: LocalDate,
    events: List<StudyEvent>,
    tasks: List<StudyTask>,
    agenda: AgendaContext,
    onSelect: (String) -> Unit,
    onCreate: (String, String) -> Unit,
    onMove: (id: String, from: String, to: String, time: String) -> Unit,
    onResize: (id: String, date: String, minutes: Int) -> Unit,
) {
    val colors = OlenaTheme.colors
    val days = if (week) AgendaDates.week(selectedDate).map { it.toString() } else listOf(selectedDate.toString())
    val shown = days.associateWith { Calendar.displayOn(events, it, agenda.zone) }
    val strip = (days.maxOf { date -> tasks.count { it.dueDate == date } + shown.getValue(date).count { it.event.allDay } }.coerceIn(1, 3) * 48 + 8).dp
    var hint by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            hint.ifEmpty { "Horários da conta (${agenda.zone.replace('_', ' ')}). Arraste o evento para mudar o horário." },
            style = MaterialTheme.typography.bodyMedium, color = colors.muted,
        )
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val axis = 44.dp
            val columnWidth = if (week) maxOf(90.dp, (maxWidth - axis) / 7) else maxOf(200.dp, maxWidth - axis)
            val density = LocalDensity.current
            val columnPx = with(density) { columnWidth.toPx() }
            val hourPx = with(density) { HourHeight.toPx() }
            Row {
                Column(Modifier.width(axis)) {
                    Box(Modifier.height(HeaderHeight + strip), contentAlignment = Alignment.TopStart) {
                        Text("Hora", style = MaterialTheme.typography.labelMedium, color = colors.muted)
                    }
                    repeat(24) {
                        Box(Modifier.height(HourHeight)) { Text(Calendar.formatTime(it * 60), fontSize = 11.sp, color = colors.muted) }
                    }
                }
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    days.forEachIndexed { column, date ->
                        Column(Modifier.width(columnWidth)) {
                            PaperButton(
                                shortDay(date).substringBefore(" de "), { onSelect(date) },
                                Modifier.fillMaxWidth().height(HeaderHeight - 4.dp).padding(horizontal = 2.dp),
                                if (date == selectedDate.toString()) PaperButtonStyle.Primary else PaperButtonStyle.Quiet,
                                horizontalPadding = 2.dp,
                            )
                            Column(Modifier.height(strip).padding(top = 6.dp, start = 2.dp, end = 2.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                tasks.filter { it.dueDate == date }.take(3).forEach { task ->
                                    AllDayChip(task.title, cssColor(task.color, Color(0xFF38A4AD)), task.completed, "Ver tarefa ${task.title}") { onSelect(date) }
                                }
                                shown.getValue(date).filter { it.event.allDay }.take(3).forEach { item ->
                                    AllDayChip(item.event.title, cssColor(item.event.color), false, item.event.title) { agenda.onEditEvent(item.event.id, item.occurrence) }
                                }
                            }
                            Box(Modifier.fillMaxWidth().height(HourHeight * 24)) {
                                Column {
                                    repeat(24) { hour ->
                                        val time = Calendar.formatTime(hour * 60)
                                        Box(
                                            Modifier.fillMaxWidth().height(HourHeight).border(0.5.dp, colors.line)
                                                .clickable(role = Role.Button) { onCreate(date, time) }
                                                .semantics { contentDescription = "Planejar ${shortDay(date)} às $time" },
                                        )
                                    }
                                }
                                DayLayout.of(shown.getValue(date).filter { !it.event.allDay }, date).forEach { block ->
                                    TimeBlock(
                                        block = block,
                                        columnWidth = columnWidth / block.lanes,
                                        modifier = Modifier.offset(x = columnWidth / block.lanes * block.lane, y = HourHeight * (block.start / 60f)),
                                        onOpen = { agenda.onEditEvent(block.shown.event.id, block.shown.occurrence) },
                                        onDrag = { drag ->
                                            val target = dropTarget(days, column, block, drag, columnPx, hourPx)
                                            hint = target?.let { "${shortDay(it.first)} às ${it.second}" } ?: "Solte sobre um horário da grade"
                                        },
                                        onDrop = { drag ->
                                            hint = ""
                                            dropTarget(days, column, block, drag, columnPx, hourPx)?.let { (to, time) ->
                                                onMove(block.shown.event.id, block.shown.occurrence, to, time)
                                            }
                                        },
                                        onResizing = { delta -> hint = "Duração: ${resized(block, delta, hourPx)} min" },
                                        onResized = { delta ->
                                            hint = ""
                                            onResize(block.shown.event.id, block.shown.occurrence, resized(block, delta, hourPx))
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun resized(block: DayBlock, delta: Float, hourPx: Float): Int =
    (((block.finish - block.start) + delta / hourPx * 60f) / 15f).roundToInt().times(15).coerceIn(15, 1440)

private fun dropTarget(days: List<String>, column: Int, block: DayBlock, drag: Offset, columnPx: Float, hourPx: Float): Pair<String, String>? {
    val target = days.getOrNull(column + (drag.x / columnPx).roundToInt()) ?: return null
    val minutes = ((block.start + drag.y / hourPx * 60f) / 15f).toInt() * 15
    return target to Calendar.formatTime(minutes.coerceIn(0, 1425))
}

@Composable
private fun AllDayChip(title: String, color: Color, done: Boolean, label: String, onClick: () -> Unit) {
    val colors = OlenaTheme.colors
    Row(
        Modifier.fillMaxWidth().height(44.dp).clip(FieldShape).background(colors.soft)
            .drawBehind { drawRect(color, Offset(0f, size.height - 3.dp.toPx()), Size(size.width, 3.dp.toPx())) }
            .clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = label }.padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (done) PaperCheckbox(checked = true, modifier = Modifier.size(16.dp))
        Text(title, fontSize = 12.sp, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun TimeBlock(
    block: DayBlock,
    columnWidth: androidx.compose.ui.unit.Dp,
    modifier: Modifier,
    onOpen: () -> Unit,
    onDrag: (Offset) -> Unit,
    onDrop: (Offset) -> Unit,
    onResizing: (Float) -> Unit,
    onResized: (Float) -> Unit,
) {
    val colors = OlenaTheme.colors
    val event = block.shown.event
    var drag by remember(event.id, block.start) { mutableStateOf(Offset.Zero) }
    var grow by remember(event.id, block.finish) { mutableStateOf(0f) }
    val dragNow by rememberUpdatedState(onDrag)
    val dropNow by rememberUpdatedState(onDrop)
    val resizingNow by rememberUpdatedState(onResizing)
    val resizedNow by rememberUpdatedState(onResized)
    val extra = with(LocalDensity.current) { grow.toDp() }
    val color = cssColor(event.color)
    Box(
        modifier
            .zIndex(if (drag != Offset.Zero) 1f else 0f)
            .offset { IntOffset(drag.x.roundToInt(), drag.y.roundToInt()) }
            .width(columnWidth)
            .height((block.height.dp + extra).coerceAtLeast(24.dp))
            .padding(1.dp)
            .clip(FieldShape)
            .background(if (event.kind == "study") colors.lavender else colors.soft)
            .drawBehind { drawRect(color, size = Size(4.dp.toPx(), size.height)) }
            .pointerInput(event.id, block.start) {
                detectDragGesturesAfterLongPress(
                    onDrag = { change, amount ->
                        change.consume()
                        drag += amount
                        dragNow(drag)
                    },
                    onDragEnd = {
                        val moved = drag
                        drag = Offset.Zero
                        if (moved != Offset.Zero) dropNow(moved)
                    },
                    onDragCancel = { drag = Offset.Zero },
                )
            }
            .clickable(role = Role.Button, onClick = onOpen),
    ) {
        Column(Modifier.padding(start = 8.dp, end = 4.dp, top = 3.dp)) {
            Text(event.title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("${event.time} · ${event.timeZone?.substringAfterLast('/')?.replace('_', ' ') ?: "Local"}", fontSize = 11.sp, color = colors.muted, maxLines = 1)
            event.attachments.firstOrNull { it.mime.startsWith("image/") }?.let { AttachmentThumb(it, 40.dp) }
        }
        if (Agenda.span(event) == 0) {
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(16.dp)
                    .semantics { contentDescription = "Ajustar duração de ${event.title}" }
                    .pointerInput(event.id, block.finish) {
                        detectDragGesturesAfterLongPress(
                            onDrag = { change, amount ->
                                change.consume()
                                grow += amount.y
                                resizingNow(grow)
                            },
                            onDragEnd = {
                                val delta = grow
                                grow = 0f
                                if (delta != 0f) resizedNow(delta)
                            },
                            onDragCancel = { grow = 0f },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) { Box(Modifier.size(width = 24.dp, height = 3.dp).background(colors.muted)) }
        }
    }
}
