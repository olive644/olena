package olenastudy.app.ui.agenda

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.roundToInt
import olenastudy.app.R
import olenastudy.app.domain.agenda.Agenda
import olenastudy.app.domain.agenda.AgendaDates
import olenastudy.app.domain.agenda.Calendar
import olenastudy.app.domain.agenda.durationFromDial
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.PaperButton
import olenastudy.app.ui.components.PaperButtonStyle
import olenastudy.app.ui.components.PaperCheckbox
import olenastudy.app.ui.components.PaperDigits
import olenastudy.app.ui.components.paperPanel

internal val PtBr = Locale("pt", "BR")
internal val FieldShape = RoundedCornerShape(topStart = 5.dp, topEnd = 13.dp, bottomEnd = 6.dp, bottomStart = 11.dp)
internal val Weekdays = listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom")

internal fun cssColor(value: String?, fallback: Color = Color(0xFFFACC15)): Color =
    value?.takeIf { it.length == 7 && it.startsWith("#") }?.drop(1)?.toLongOrNull(16)?.let { Color(0xFF000000 or it) } ?: fallback

internal fun brazilianDate(date: String): String =
    Agenda.parseDate(date)?.format(DateTimeFormatter.ofPattern("dd/MM/yyyy", PtBr)).orEmpty()

/** O X colorido do site: sem placa nem fundo, com área de toque. */
@Composable
fun CloseButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Image(painterResource(R.drawable.art_close), null, Modifier.size(28.dp))
    }
}

/** Janelinha de papel por cima da tela, como os `popover` do site. */
@Composable
fun AgendaSheet(title: String, onDismiss: () -> Unit, closeLabel: String = "Fechar $title", content: @Composable ColumnScope.() -> Unit) {
    val colors = OlenaTheme.colors
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.padding(16.dp).widthIn(max = 520.dp).fillMaxWidth()
                .paperPanel(colors.surface, colors.lineStrong, colors.soft, colors.line, colors.line)
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge, color = colors.text)
                CloseButton(closeLabel, onDismiss)
            }
            content()
        }
    }
}

@Composable
internal fun FieldLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = OlenaTheme.colors.text)
}

/** Campo de texto de papel, com o sublinhado amarelo quando está em uso. */
@Composable
fun AgendaTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    lines: Int = 1,
    limit: Int = 120,
    keyboard: KeyboardOptions = KeyboardOptions.Default,
    showLabel: Boolean = true,
) {
    val colors = OlenaTheme.colors
    var focused by remember { mutableStateOf(false) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (showLabel) FieldLabel(label)
        BasicTextField(
            value = value,
            onValueChange = { onValueChange(it.take(limit)) },
            singleLine = lines == 1,
            minLines = lines,
            keyboardOptions = keyboard,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.text),
            cursorBrush = SolidColor(colors.text),
            modifier = Modifier.fillMaxWidth()
                .onFocusChanged { focused = it.isFocused }
                .semantics { contentDescription = label },
            decorationBox = { inner ->
                Column(
                    Modifier.fillMaxWidth().clip(FieldShape).background(colors.page)
                        .border(1.dp, colors.lineStrong, FieldShape).heightIn(min = 48.dp),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
                        if (value.isEmpty() && placeholder.isNotEmpty()) {
                            Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = colors.muted, maxLines = 1)
                        }
                        inner()
                    }
                    if (focused) Box(Modifier.padding(horizontal = 10.dp).fillMaxWidth().height(3.dp).background(colors.yellow))
                }
            },
        )
    }
}

/** Um botão que abre a lista de opções (`PaperChoice`). */
@Composable
fun AgendaChoice(label: String, value: String, options: List<Pair<String, String>>, enabled: Boolean = true, onChange: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val current = options.firstOrNull { it.first == value }?.second ?: "Escolher"
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FieldLabel(label)
        PaperButton(current, { open = true }, Modifier.fillMaxWidth(), PaperButtonStyle.Quiet, enabled = enabled)
    }
    if (open) {
        AgendaSheet(label, { open = false }) {
            options.forEach { (option, name) ->
                PaperButton(
                    name,
                    {
                        open = false
                        onChange(option)
                    },
                    Modifier.fillMaxWidth().semantics { selected = option == value },
                    if (option == value) PaperButtonStyle.Primary else PaperButtonStyle.Quiet,
                )
            }
        }
    }
}

/** Data digitada (dd/mm/aaaa) ou escolhida no calendário (`PaperDateField`). */
@Composable
fun AgendaDateField(label: String, value: String, modifier: Modifier = Modifier, min: String? = null, optional: Boolean = false, onChange: (String) -> Unit) {
    var text by remember { mutableStateOf(brazilianDate(value)) }
    var open by remember { mutableStateOf(false) }
    LaunchedEffect(value) { if (value.isNotEmpty() || optional) text = brazilianDate(value) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FieldLabel(label)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AgendaTextField(
                value = text,
                onValueChange = { typed ->
                    val digits = typed.filter(Char::isDigit).take(8)
                    text = digits.take(2) + (if (digits.length > 2) "/" + digits.drop(2).take(2) else "") + (if (digits.length > 4) "/" + digits.drop(4) else "")
                    if (digits.length == 8) {
                        val date = "${digits.drop(4)}-${digits.drop(2).take(2)}-${digits.take(2)}"
                        if (Agenda.isValidDate(date) && (min == null || date >= min)) onChange(date)
                    } else if (digits.isEmpty() && optional) onChange("")
                },
                label = label,
                modifier = Modifier.weight(1f),
                placeholder = "dd/mm/aaaa",
                limit = 10,
                keyboard = KeyboardOptions(keyboardType = KeyboardType.Number),
                showLabel = false,
            )
            Box(
                Modifier.size(48.dp).clickable(role = Role.Button) { open = true }.semantics { contentDescription = "Abrir calendário de ${label.lowercase()}" },
                contentAlignment = Alignment.Center,
            ) {
                Image(painterResource(R.drawable.art_agenda_appointment), null, Modifier.size(32.dp))
            }
        }
    }
    if (open) {
        var month by remember { mutableStateOf(Agenda.parseDate(value) ?: min?.let(Agenda::parseDate) ?: LocalDate.now()) }
        fun choose(date: String) {
            open = false
            text = brazilianDate(date)
            onChange(date)
        }
        AgendaSheet(label, { open = false }, "Fechar calendário") {
            val colors = OlenaTheme.colors
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PaperButton("‹", { month = month.minusMonths(1) }, Modifier.semantics { contentDescription = "Mês anterior" }, PaperButtonStyle.Quiet)
                Text(
                    month.format(DateTimeFormatter.ofPattern("MMMM yyyy", PtBr)).replaceFirstChar(Char::uppercase),
                    Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = colors.text,
                )
                PaperButton("›", { month = month.plusMonths(1) }, Modifier.semantics { contentDescription = "Próximo mês" }, PaperButtonStyle.Quiet)
            }
            Row(Modifier.fillMaxWidth()) {
                Weekdays.forEach { Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Text(it, style = MaterialTheme.typography.labelMedium, color = colors.muted) } }
            }
            AgendaDates.month(month).chunked(7).forEach { week ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    week.forEach { day ->
                        val date = day.toString()
                        val picked = date == value
                        val blocked = min != null && date < min
                        Box(
                            Modifier.weight(1f).aspectRatio(1f).clip(FieldShape)
                                .background(if (picked) Color(0xFF7433E0) else colors.soft)
                                .clickable(enabled = !blocked, role = Role.Button) { choose(date) }
                                .semantics { contentDescription = brazilianDate(date); selected = picked },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (!blocked) {
                                PaperDigits(day.dayOfMonth.toString(), digitHeight = if (day.month == month.month) 16.dp else 12.dp, darkDigits = picked || colors.isDark)
                            }
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val today = LocalDate.now().toString()
                PaperButton("Hoje", { choose(today) }, Modifier.weight(1f), PaperButtonStyle.Quiet, enabled = min == null || today >= min)
                if (optional) PaperButton("Sem data final", { choose("") }, Modifier.weight(1f), PaperButtonStyle.Quiet)
            }
        }
    }
}

/** Hora digitada (HH:mm) ou escolhida (`PaperTimeField`). */
@Composable
fun AgendaTimeField(label: String, value: String, modifier: Modifier = Modifier, onChange: (String) -> Unit) {
    var text by remember { mutableStateOf(value) }
    var open by remember { mutableStateOf(false) }
    LaunchedEffect(value) { text = value }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FieldLabel(label)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AgendaTextField(
                value = text,
                onValueChange = { typed ->
                    val digits = typed.filter(Char::isDigit).take(4)
                    text = digits.take(2) + if (digits.length > 2) ":" + digits.drop(2) else ""
                    if (Calendar.validTime(text)) onChange(text)
                },
                label = label,
                modifier = Modifier.weight(1f),
                placeholder = "hh:mm",
                limit = 5,
                keyboard = KeyboardOptions(keyboardType = KeyboardType.Number),
                showLabel = false,
            )
            Box(
                Modifier.size(48.dp).clickable(role = Role.Button) { open = true }.semantics { contentDescription = "Escolher ${label.lowercase()}" },
                contentAlignment = Alignment.Center,
            ) {
                Image(painterResource(R.drawable.ic_agenda_clock), null, Modifier.size(32.dp))
            }
        }
    }
    if (open) {
        AgendaSheet(label, { open = false }) {
            val hour = value.take(2).toIntOrNull() ?: 0
            val minute = value.drop(3).toIntOrNull() ?: 0
            FieldLabel("Hora")
            NumberGrid((0..23).toList(), hour) { onChange(Calendar.formatTime(it * 60 + minute)) }
            FieldLabel("Minuto")
            NumberGrid((0..55 step 5).toList(), minute) { onChange(Calendar.formatTime(hour * 60 + it)) }
            PaperButton("Concluir", { open = false }, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun NumberGrid(values: List<Int>, selectedValue: Int, onPick: (Int) -> Unit) {
    val colors = OlenaTheme.colors
    values.chunked(6).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            row.forEach { value ->
                val picked = value == selectedValue
                Box(
                    Modifier.weight(1f).height(48.dp).clip(FieldShape).background(if (picked) Color(0xFF7433E0) else colors.soft)
                        .clickable(role = Role.Button) { onPick(value) }.semantics { selected = picked },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("%02d".format(value), style = MaterialTheme.typography.labelLarge, color = if (picked) Color.White else colors.text)
                }
            }
            repeat(6 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

private val Palette = listOf(
    "#7c3aed" to "Roxo", "#facc15" to "Amarelo", "#ef476f" to "Rosa",
    "#2d8a67" to "Verde", "#4070c9" to "Azul", "#292432" to "Grafite",
)

@Composable
fun AgendaColorPalette(label: String, value: String, onChange: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldLabel(label)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Palette.forEach { (color, name) ->
                val picked = value.equals(color, ignoreCase = true)
                Box(
                    Modifier.weight(1f).height(48.dp).clip(FieldShape).background(cssColor(color))
                        .clickable(role = Role.Button) { onChange(color) }
                        .semantics { contentDescription = "Cor $name"; selected = picked },
                    contentAlignment = Alignment.Center,
                ) {
                    if (picked) PaperCheckbox(checked = true)
                }
            }
        }
    }
}

/** Local, links ou participantes: um botão que abre o campo (`AgendaMetadataField`). */
@Composable
fun AgendaMetadataField(@DrawableRes icon: Int, label: String, value: String, hint: String, lines: Int, limit: Int, note: String? = null, onChange: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val colors = OlenaTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        PaperButton(
            label, { open = true }, Modifier.fillMaxWidth().semantics { contentDescription = "Preencher $label" }, PaperButtonStyle.Quiet,
            leading = { Image(painterResource(icon), null, Modifier.size(28.dp)) },
        )
        if (value.isNotEmpty()) Text(value, style = MaterialTheme.typography.bodyMedium, color = colors.muted)
    }
    if (open) {
        AgendaSheet(label, { open = false }) {
            AgendaTextField(value, onChange, hint, lines = lines, limit = limit, placeholder = if (lines > 1) "https://" else "")
            note?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.muted) }
            PaperButton("Concluir", { open = false }, Modifier.fillMaxWidth())
        }
    }
}

/** Relógio de duração: arraste os ponteiros ou digite (`AgendaDurationClock`). */
@Composable
fun AgendaDurationClock(value: Int, max: Int, onChange: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val hours = value / 60
    val minutes = value % 60
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FieldLabel("Duração")
        PaperButton(
            (if (hours > 0) "$hours h " else "") + "$minutes min", { open = true },
            Modifier.fillMaxWidth().semantics { contentDescription = "Ajustar duração" }, PaperButtonStyle.Quiet,
            trailing = { Image(painterResource(R.drawable.ic_agenda_clock), null, Modifier.size(26.dp)) },
        )
    }
    if (open) {
        fun change(next: Int) = onChange(next.coerceIn(1, max))
        AgendaSheet("Quanto tempo vai durar?", { open = false }, "Fechar relógio") {
            DurationDial(value, max, ::change)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NumberField("Horas", hours, Modifier.weight(1f)) { change(it * 60 + minutes) }
                NumberField("Minutos", minutes, Modifier.weight(1f)) { change(hours * 60 + it) }
            }
            PaperButton("Concluir", { open = false }, Modifier.fillMaxWidth())
        }
    }
}

@Composable
internal fun NumberField(label: String, value: Int, modifier: Modifier = Modifier, onChange: (Int) -> Unit) {
    var text by remember { mutableStateOf(value.toString()) }
    LaunchedEffect(value) { if (text.toIntOrNull() != value) text = value.toString() }
    AgendaTextField(
        value = text,
        onValueChange = {
            text = it.filter(Char::isDigit)
            text.toIntOrNull()?.let(onChange)
        },
        label = label,
        modifier = modifier,
        limit = 5,
        keyboard = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
}

@Composable
private fun DurationDial(value: Int, max: Int, onChange: (Int) -> Unit) {
    val latest by rememberUpdatedState(value)
    val outline = remember { PathParser().parsePathString("m120 6 58 17 39 39 17 58-17 58-39 39-58 17-58-17-39-39L6 120l17-58 39-39Z").toPath() }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Canvas(
            Modifier.size(240.dp)
                .semantics { contentDescription = "Relógio: ${value / 60} horas e ${value % 60} minutos" }
                .pointerInput(max) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        val center = Offset(size.width / 2f, size.height / 2f)
                        // Toque perto do centro pega o ponteiro das horas; longe, o dos minutos.
                        val hours = (down.position - center).getDistance() < size.width * 0.28f
                        var position = down.position
                        while (true) {
                            val delta = position - center
                            val angle = (atan2(delta.x.toDouble(), -delta.y.toDouble()) + PI * 2) % (PI * 2)
                            val cycle = if (hours) 12 else 60
                            val mark = (angle / (PI * 2) * cycle).roundToInt() % cycle
                            onChange(durationFromDial(latest, hours, mark, max))
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null || !change.pressed) break
                            change.consume()
                            position = change.position
                        }
                    }
                },
        ) {
            scale(size.width / 240f, pivot = Offset.Zero) {
                drawPath(outline, Color(0xFFD8CDB9))
                drawCircle(Color(0xFFFFF9EF), 105f, Offset(120f, 120f))
                repeat(12) { index ->
                    rotate(index * 30f, Offset(120f, 120f)) {
                        drawRect(Color(0xFF292432), Offset(117.5f, 22f), androidx.compose.ui.geometry.Size(5f, if (index % 3 == 0) 20f else 12f))
                    }
                }
                fun hand(degrees: Float, top: Float, main: Color, facet: Color) = rotate(degrees, Offset(120f, 120f)) {
                    drawPath(Path().apply { moveTo(110f, 120f); lineTo(116f, top); lineTo(124f, top); lineTo(130f, 120f); close() }, main)
                    drawPath(Path().apply { moveTo(116f, top); lineTo(120f, top); lineTo(120f, 120f); lineTo(110f, 120f); close() }, facet)
                }
                hand((value % 60) * 6f, 37f, Color(0xFF7C3AED), Color(0xFFA779EF))
                hand((value / 60 % 12) * 30f, 63f, Color(0xFF292432), Color(0xFF51465D))
                drawCircle(Color(0xFFFACC15), 9f, Offset(120f, 120f))
            }
        }
    }
}
