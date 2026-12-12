package olenastudy.app.ui.agenda

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.util.Base64
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import olenastudy.app.R
import olenastudy.app.agenda.ReminderStepSlider
import olenastudy.app.domain.agenda.AgendaAttachment
import olenastudy.app.domain.agenda.AgendaDraft
import olenastudy.app.domain.agenda.AgendaSubjects
import olenastudy.app.domain.agenda.DraftKind
import olenastudy.app.domain.agenda.EventScope
import olenastudy.app.domain.agenda.Recurrence
import olenastudy.app.domain.agenda.StudyEvent
import olenastudy.app.domain.agenda.SubjectOption
import olenastudy.app.domain.agenda.WorkspaceSubject
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.PaperButton
import olenastudy.app.ui.components.PaperButtonStyle
import olenastudy.app.ui.components.PaperCheckbox

internal fun recurrenceLabel(value: Recurrence): String = when (value) {
    Recurrence.none -> "Não repetir"
    Recurrence.daily -> "Diariamente"
    Recurrence.weekly -> "Semanalmente"
    Recurrence.monthly -> "Mensalmente"
    Recurrence.yearly -> "Anualmente"
}

private const val MAX_ATTACHMENT = 300_000
private const val MAX_ATTACHMENTS = 3

/** O tipo vem do conteúdo do arquivo, nunca do nome: só PNG, JPEG, WebP e PDF entram. */
internal fun attachmentMime(bytes: ByteArray): String? {
    fun starts(vararg values: Int, from: Int = 0) =
        bytes.size >= from + values.size && values.indices.all { bytes[from + it] == values[it].toByte() }
    return when {
        starts(0x25, 0x50, 0x44, 0x46, 0x2D) -> "application/pdf"
        starts(0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A) -> "image/png"
        starts(0xFF, 0xD8, 0xFF) -> "image/jpeg"
        starts(0x52, 0x49, 0x46, 0x46) && starts(0x57, 0x45, 0x42, 0x50, from = 8) -> "image/webp"
        else -> null
    }
}

private fun readAttachment(context: Context, uri: Uri): AgendaAttachment? {
    val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
        if (it.moveToFirst()) it.getString(0) else null
    } ?: "anexo"
    val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
        val buffer = ByteArray(MAX_ATTACHMENT + 1)
        var total = 0
        while (total < buffer.size) {
            val read = stream.read(buffer, total, buffer.size - total)
            if (read < 0) break
            total += read
        }
        buffer.copyOf(total)
    } ?: return null
    if (bytes.size > MAX_ATTACHMENT) return null
    val mime = attachmentMime(bytes) ?: return null
    return AgendaAttachment(UUID.randomUUID().toString(), name.take(200), mime, "data:$mime;base64," + Base64.getEncoder().encodeToString(bytes))
}

/** O formulário "Adicionar à agenda" e "Editar", com os mesmos campos e a mesma ordem do site. */
@Composable
fun AgendaForm(
    draft: AgendaDraft,
    original: StudyEvent?,
    subjects: List<WorkspaceSubject>,
    error: String?,
    onChange: (AgendaDraft) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = OlenaTheme.colors
    var deleteRequested by remember { mutableStateOf(false) }
    val options = AgendaSubjects.options(subjects).let { base ->
        val extra = subjects.firstOrNull { it.id == draft.subjectId }
        if (extra != null && base.none { it.value == extra.id }) base + SubjectOption(extra.id, extra.name) else base
    }
    AgendaSheet(if (draft.id != null) "Editar" else "Adicionar à agenda", onDismiss, "Fechar formulário") {
        AgendaChoice("Tipo", draft.kind.name, DraftKind.entries.map { it.name to it.label }, enabled = draft.id == null) {
            onChange(draft.withKind(DraftKind.valueOf(it)))
        }
        AgendaTextField(
            draft.title, { onChange(draft.copy(title = it)) }, if (draft.kind == DraftKind.Subject) "Nome da matéria" else "Título",
            placeholder = if (draft.kind == DraftKind.Study) "Ex.: Revisar frações" else "O que você quer organizar?",
        )
        if (draft.kind != DraftKind.Subject) {
            AgendaChoice("Matéria", draft.subjectId, options.map { it.value to it.label }) { onChange(draft.copy(subjectId = it)) }
            val deadline = draft.kind == DraftKind.Task || draft.kind == DraftKind.Goal
            AgendaDateField(if (deadline) "Prazo" else "Data", draft.date) { onChange(draft.withDate(it)) }
            if (draft.kind.isEvent && !draft.allDay) AgendaTimeField("Horário", draft.time) { onChange(draft.withTime(it)) }
            if (draft.kind == DraftKind.Task) AgendaColorPalette("Cor da tarefa", draft.color) { onChange(draft.copy(color = it)) }
            if (draft.kind != DraftKind.Task && !draft.allDay) {
                val max = when (draft.kind) {
                    DraftKind.Goal -> 10000
                    DraftKind.Study -> 180
                    else -> 527040
                }
                AgendaDurationClock(draft.minutes, max) { onChange(draft.withMinutes(it)) }
            }
            if (draft.kind.isEvent) {
                EventFields(draft, onChange)
                if (draft.recurrence != Recurrence.none) {
                    AgendaDateField("Repetir até (opcional)", draft.until, min = draft.date, optional = true) { onChange(draft.copy(until = it)) }
                }
                if (original != null && original.recurrenceFrequency != Recurrence.none) {
                    AgendaChoice(
                        "Aplicar alteração ou exclusão", draft.scope.name,
                        listOf(EventScope.All.name to "Toda a série", EventScope.This.name to "Só este evento", EventScope.Following.name to "Este e os próximos"),
                    ) { onChange(draft.withScope(EventScope.valueOf(it), original)) }
                }
            }
        }
        error?.let { Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Assertive }, style = MaterialTheme.typography.bodyLarge, color = colors.text) }
        if (deleteRequested) {
            val reach = when (draft.scope) {
                EventScope.This -> "Só esta ocorrência."
                EventScope.Following -> "Esta ocorrência e as próximas."
                EventScope.All -> "Toda a série."
            }
            Text("Excluir ${draft.title}? $reach O histórico de estudo será preservado.", style = MaterialTheme.typography.bodyLarge, color = colors.text)
            PaperButton("Cancelar exclusão", { deleteRequested = false }, Modifier.fillMaxWidth(), PaperButtonStyle.Quiet)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (draft.id != null) {
                PaperButton(
                    if (deleteRequested) "Confirmar" else "",
                    { if (deleteRequested) onDelete() else deleteRequested = true },
                    Modifier.semantics { contentDescription = if (deleteRequested) "Confirmar exclusão" else "Excluir" },
                    PaperButtonStyle.Quiet,
                    leading = { Image(painterResource(R.drawable.art_agenda_trash), null, Modifier.size(26.dp)) },
                )
            }
            PaperButton(if (draft.id != null) "Salvar alterações" else "Adicionar", onSave, Modifier.weight(1f))
        }
    }
}

@Composable
private fun EventFields(draft: AgendaDraft, onChange: (AgendaDraft) -> Unit) {
    val colors = OlenaTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val latest by rememberUpdatedState(draft)
    var attachmentError by remember { mutableStateOf<String?>(null) }
    var reading by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        reading = true
        attachmentError = null
        scope.launch {
            for (uri in uris) {
                if (latest.attachments.size >= MAX_ATTACHMENTS) {
                    attachmentError = "Máximo de 3 anexos por evento."
                    break
                }
                val asset = withContext(Dispatchers.IO) { runCatching { readAttachment(context, uri) }.getOrNull() }
                if (asset == null) attachmentError = "Escolha imagem ou PDF de até 300 KB. Máximo de 3 anexos."
                else onChange(latest.copy(attachments = latest.attachments + asset))
            }
            reading = false
        }
    }

    FieldLabel("Repetição")
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(Triple(Recurrence.none, R.drawable.art_agenda_once, "Não repetir"), Triple(Recurrence.weekly, R.drawable.art_agenda_weekly, "Repetir semanalmente"))
            .forEach { (value, icon, label) ->
                val picked = draft.recurrence == value
                PaperButton(
                    "", { onChange(draft.copy(recurrence = value)) },
                    Modifier.weight(1f).semantics { contentDescription = label; selected = picked },
                    if (picked) PaperButtonStyle.Primary else PaperButtonStyle.Quiet,
                    leading = { Image(painterResource(icon), null, Modifier.size(34.dp)) },
                )
            }
    }
    AgendaChoice("Frequência", draft.recurrence.name, Recurrence.entries.map { it.name to recurrenceLabel(it) }) {
        onChange(draft.copy(recurrence = Recurrence.valueOf(it)))
    }
    if (draft.kind == DraftKind.Appointment) {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Checkbox) { onChange(draft.copy(allDay = !draft.allDay)) }
                .semantics { selected = draft.allDay }.padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PaperCheckbox(checked = draft.allDay)
            Text("Dia inteiro", style = MaterialTheme.typography.bodyLarge, color = colors.text)
        }
    }
    AgendaDateField("Data de término", draft.endDate, min = draft.date) { onChange(draft.withEnd(date = it)) }
    if (!draft.allDay) AgendaTimeField("Término", draft.endTime) { onChange(draft.withEnd(time = it)) }
    if (draft.recurrence != Recurrence.none) {
        NumberField("Repetir a cada", draft.interval) { onChange(draft.copy(interval = it)) }
        Text(recurrenceLabel(draft.recurrence), style = MaterialTheme.typography.bodyMedium, color = colors.muted)
        if (draft.recurrence == Recurrence.weekly) {
            // Domingo é 0, como no site.
            listOf("Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb").mapIndexed { index, name -> index to name }.chunked(4).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { (index, name) ->
                        val picked = index in draft.weekdays
                        PaperButton(
                            name,
                            { onChange(draft.copy(weekdays = if (picked) draft.weekdays - index else draft.weekdays + index)) },
                            Modifier.weight(1f).semantics { selected = picked },
                            if (picked) PaperButtonStyle.Primary else PaperButtonStyle.Quiet,
                            horizontalPadding = 4.dp,
                        )
                    }
                    repeat(4 - row.size) { Box(Modifier.weight(1f)) }
                }
            }
        }
    }
    AgendaTextField(draft.description, { onChange(draft.copy(description = it)) }, "Descrição", lines = 3, limit = 4000, keyboard = KeyboardOptions(keyboardType = KeyboardType.Text))
    AgendaColorPalette("Cor do evento", draft.color) { onChange(draft.copy(color = it)) }
    AgendaMetadataField(R.drawable.ic_agenda_location, "Local", draft.location, "Onde será?", 1, 300) { onChange(draft.copy(location = it)) }
    AgendaMetadataField(R.drawable.ic_agenda_links, "Links", draft.links, "Um link por linha", 4, 4000) { onChange(draft.copy(links = it)) }
    AgendaMetadataField(
        R.drawable.ic_agenda_guests, "Participantes", draft.guests, "E-mails separados por vírgula", 1, 1000,
        "Nenhum convite é enviado automaticamente.",
    ) { onChange(draft.copy(guests = it)) }
    ReminderStepSlider(draft.reminders.maxOrNull() ?: 0) { onChange(draft.copy(reminders = if (it == 0) listOf(0) else listOf(0, it))) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Image(painterResource(R.drawable.ic_agenda_attachment), null, Modifier.size(30.dp))
            FieldLabel("Anexos")
        }
        PaperButton(
            if (reading) "Lendo anexos" else "Selecionar arquivos",
            { picker.launch(arrayOf("application/pdf", "image/png", "image/jpeg", "image/webp")) },
            Modifier.fillMaxWidth(), PaperButtonStyle.Quiet, enabled = !reading && draft.attachments.size < MAX_ATTACHMENTS,
        )
        Text("Até 3 arquivos de 300 KB cada. Sincronizados com a conta, não incluídos no .ics.", style = MaterialTheme.typography.bodyMedium, color = colors.muted)
        draft.attachments.forEach { asset ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AttachmentThumb(asset, 44.dp)
                Text(asset.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = colors.text)
                PaperButton(
                    "Remover", { onChange(draft.copy(attachments = draft.attachments.filter { it.id != asset.id })) },
                    Modifier.semantics { contentDescription = "Remover anexo ${asset.name}" }, PaperButtonStyle.Quiet,
                )
            }
        }
        attachmentError?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = colors.text) }
    }
}
