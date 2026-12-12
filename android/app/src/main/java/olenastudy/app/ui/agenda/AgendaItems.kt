package olenastudy.app.ui.agenda

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.time.format.DateTimeFormatter
import java.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import olenastudy.app.R
import olenastudy.app.domain.agenda.Agenda
import olenastudy.app.domain.agenda.AgendaAttachment
import olenastudy.app.domain.agenda.AgendaSubjects
import olenastudy.app.domain.agenda.Calendar
import olenastudy.app.domain.agenda.DisplayEvent
import olenastudy.app.domain.agenda.Recurrence
import olenastudy.app.domain.agenda.StudyEvent
import olenastudy.app.domain.agenda.StudySession
import olenastudy.app.domain.agenda.StudyTask
import olenastudy.app.domain.agenda.WorkspaceSubject
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.PaperButton
import olenastudy.app.ui.components.PaperButtonStyle
import olenastudy.app.ui.components.PaperCheckbox
import olenastudy.app.ui.components.PaperDigits

/** O que os cartões da Agenda precisam saber e fazer. */
class AgendaContext(
    val today: String,
    val zone: String,
    val now: Long,
    val events: List<StudyEvent>,
    val subjects: List<WorkspaceSubject>,
    val sessions: List<StudySession>,
    val onToggleTask: (String) -> Unit,
    val onToggleEvent: (String, String) -> Unit,
    val onEditTask: (StudyTask) -> Unit,
    val onEditEvent: (String, String) -> Unit,
    val onStartStudy: (StudyEvent, String) -> Unit,
)

internal fun shortDay(date: String): String =
    Agenda.parseDate(date)?.format(DateTimeFormatter.ofPattern("EEE, d 'de' MMM", PtBr)).orEmpty()

private fun bytesOf(asset: AgendaAttachment): ByteArray? =
    runCatching { Base64.getDecoder().decode(asset.data.substringAfter("base64,", "")) }.getOrNull()

/** Miniatura do anexo: a imagem, ou "PDF". */
@Composable
fun AttachmentThumb(asset: AgendaAttachment, size: Dp) {
    val bitmap: ImageBitmap? = remember(asset.id) {
        if (!asset.mime.startsWith("image/")) null else bytesOf(asset)?.let { bytes ->
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 512) sample *= 2
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
        }
    }
    if (bitmap != null) {
        Image(bitmap, asset.name, Modifier.size(size).clip(FieldShape), contentScale = ContentScale.Crop)
    } else {
        Box(Modifier.size(size).clip(FieldShape).background(OlenaTheme.colors.soft), contentAlignment = Alignment.Center) {
            Text("PDF", style = MaterialTheme.typography.labelMedium, color = OlenaTheme.colors.text)
        }
    }
}

private fun write(context: Context, uri: Uri, bytes: ByteArray) {
    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
}

/** O botão com o nome do anexo salva uma cópia onde a pessoa escolher, como o download do site. */
@Composable
private fun AttachmentDownload(asset: AgendaAttachment) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var failed by remember { mutableStateOf(false) }
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(asset.mime.ifEmpty { "application/octet-stream" })) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            failed = withContext(Dispatchers.IO) { runCatching { write(context, uri, bytesOf(asset)!!) }.isFailure }
        }
    }
    PaperButton(asset.name, { saver.launch(asset.name) }, style = PaperButtonStyle.Quiet, leading = { AttachmentThumb(asset, 28.dp) })
    if (failed) Text("Não foi possível salvar o arquivo.", style = MaterialTheme.typography.bodyMedium, color = OlenaTheme.colors.text)
}

private fun Modifier.itemSurface(background: Color, edge: Color): Modifier =
    this.clip(FieldShape).background(background).drawBehind { drawRect(edge, size = Size(4.dp.toPx(), size.height)) }

@Composable
private fun CheckButton(checked: Boolean, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clickable(role = Role.Checkbox, onClick = onClick).semantics { contentDescription = label; selected = checked },
        contentAlignment = Alignment.Center,
    ) { PaperCheckbox(checked = checked) }
}

@Composable
private fun EditButton(label: String, onClick: () -> Unit) {
    PaperButton(
        "", onClick, Modifier.semantics { contentDescription = label }, horizontalPadding = 12.dp,
        leading = { Image(painterResource(R.drawable.art_agenda_edit), null, Modifier.size(26.dp)) },
    )
}

@Composable
fun TaskCard(task: StudyTask, agenda: AgendaContext) {
    val colors = OlenaTheme.colors
    Row(
        Modifier.fillMaxWidth().itemSurface(colors.soft, cssColor(AgendaSubjects.color(task))).padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CheckButton(task.completed, (if (task.completed) "Reabrir " else "Concluir ") + task.title) { agenda.onToggleTask(task.id) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                task.title,
                style = MaterialTheme.typography.titleMedium,
                color = if (task.completed) colors.muted else colors.text,
                textDecoration = if (task.completed) TextDecoration.LineThrough else null,
            )
            Text("${AgendaSubjects.name(agenda.subjects, task.subjectId)} · Sem horário", style = MaterialTheme.typography.bodyMedium, color = colors.muted)
        }
        EditButton("Editar ${task.title}") { agenda.onEditTask(task) }
    }
}

/** Cartão de um compromisso num dia (`eventCard` do site). */
@Composable
fun EventCard(shown: DisplayEvent, date: String, agenda: AgendaContext, share: Boolean = false) {
    val colors = OlenaTheme.colors
    val uriHandler = LocalUriHandler.current
    val event = shown.event
    val original = agenda.events.firstOrNull { it.id == event.id } ?: event
    val occurrence = shown.occurrence
    val planned = Calendar.occurrenceDuration(original, occurrence)
    val complete = occurrence in original.completedDates
    val start = Calendar.instant(occurrence, if (original.allDay) "09:00" else original.time, original.timeZone)
    val minutesAway = start?.let { Math.round((it - agenda.now) / 60000.0).toInt() }
    val soon = !event.allDay && date == agenda.today && !complete && minutesAway != null && minutesAway in 0..15
    val study = event.kind == "study"
    Column(
        Modifier.fillMaxWidth().itemSurface(if (soon) colors.lavender else colors.soft, cssColor(AgendaSubjects.color(event))).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (event.allDay) Text("Dia inteiro", style = MaterialTheme.typography.labelLarge, color = colors.text)
        else PaperDigits(event.time, digitHeight = 18.dp)
        Text(
            event.title,
            style = MaterialTheme.typography.titleMedium,
            color = if (complete) colors.muted else colors.text,
            textDecoration = if (complete) TextDecoration.LineThrough else null,
        )
        val repeat = if (original.recurrenceFrequency != Recurrence.none) " · " + recurrenceLabel(original.recurrenceFrequency) else ""
        val kind = if (study) "$planned min de estudo" else "Compromisso"
        Text("${AgendaSubjects.name(agenda.subjects, event.subjectId)} · $kind$repeat", style = MaterialTheme.typography.bodyMedium, color = colors.muted)
        original.timeZone?.let { Text("Hora local · evento em ${it.replace('_', ' ')}", style = MaterialTheme.typography.bodyMedium, color = colors.muted) }
        event.endDate?.let { end ->
            val parts = listOfNotNull(
                if (event.allDay) "Até" else "Termina",
                if (end == date) null else shortDay(end),
                if (event.allDay) null else event.endTime,
            )
            Text(parts.joinToString(" "), style = MaterialTheme.typography.bodyMedium, color = colors.muted)
        }
        if (event.description.isNotEmpty()) Text(event.description, style = MaterialTheme.typography.bodyMedium, color = colors.text)
        if (event.location.isNotEmpty()) Text("Local: ${event.location}", style = MaterialTheme.typography.bodyMedium, color = colors.text)
        event.links.filter(Calendar::safeWebLink).forEach { link ->
            Text(
                link,
                Modifier.clickable(role = Role.Button) { runCatching { uriHandler.openUri(link) } }.padding(vertical = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.text,
                textDecoration = TextDecoration.Underline,
            )
        }
        if (event.guests.isNotEmpty()) Text("Participantes: ${event.guests.joinToString(", ")}", style = MaterialTheme.typography.bodyMedium, color = colors.text)
        event.attachments.forEach { AttachmentDownload(it) }
        if (soon) Text(if (minutesAway == 0) "Está na hora" else "Começa em $minutesAway min", style = MaterialTheme.typography.labelLarge, color = colors.text)
        if (complete) Text("Concluído", style = MaterialTheme.typography.bodyMedium, color = colors.muted)
        val recorded = agenda.sessions.filter { it.eventId == event.id && it.agendaDate == date && it.subjectId == event.subjectId }.sumOf { it.minutes }
        if (study && recorded > 0) Text("$recorded/$planned min registrados", style = MaterialTheme.typography.bodyMedium, color = colors.muted)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (share) ShareEventButton(event, date, AgendaSubjects.name(agenda.subjects, event.subjectId))
            if (study && !complete) {
                PaperButton("Começar ›", { agenda.onStartStudy(original, occurrence) }, Modifier.semantics { contentDescription = "Começar estudo ${event.title}" })
            }
            EditButton("Editar ${event.title}") { agenda.onEditEvent(event.id, occurrence) }
            if (!study) CheckButton(complete, (if (complete) "Reabrir " else "Concluir ") + event.title) { agenda.onToggleEvent(event.id, occurrence) }
        }
    }
}
