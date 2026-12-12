package olenastudy.app.ui.agenda

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.Image
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import olenastudy.app.R
import olenastudy.app.domain.agenda.Agenda
import olenastudy.app.domain.agenda.DisplayEvent
import olenastudy.app.domain.agenda.DraftKind
import olenastudy.app.domain.agenda.StudyTask
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.PaperButton
import olenastudy.app.ui.components.PaperButtonStyle
import olenastudy.app.ui.components.PaperCard

/** O painel do dia escolhido: criar e ver o que está marcado. */
@Composable
fun DayPanel(
    date: LocalDate,
    holiday: String?,
    events: List<DisplayEvent>,
    tasks: List<StudyTask>,
    agenda: AgendaContext,
    open: Boolean,
    onClose: () -> Unit,
    onCreate: (DraftKind) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = OlenaTheme.colors
    val day = date.toString()
    PaperCard(modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(dayTitle(date), Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.headlineMedium, color = colors.text)
                if (open) CloseButton("Voltar ao calendário", onClose)
            }
            holiday?.let { Text("Feriado nacional: $it", style = MaterialTheme.typography.bodyLarge, color = colors.text) }
            PaperButton("+ Criar tarefa", { onCreate(DraftKind.Task) }, Modifier.fillMaxWidth(), PaperButtonStyle.Quiet)
            PaperButton(
                "Reservar estudo", { onCreate(DraftKind.Study) }, Modifier.fillMaxWidth(),
                leading = { Image(painterResource(R.drawable.art_agenda_study), null, Modifier.size(26.dp)) },
            )
            PaperButton(
                "Criar compromisso", { onCreate(DraftKind.Appointment) }, Modifier.fillMaxWidth(), PaperButtonStyle.Quiet,
                leading = { Image(painterResource(R.drawable.art_agenda_appointment), null, Modifier.size(26.dp)) },
            )
            val whole = events.filter { it.event.allDay }
            val timed = events.filter { !it.event.allDay }
            if (whole.isNotEmpty()) {
                SectionTitle("Dia inteiro")
                whole.forEach { EventCard(it, day, agenda) }
            }
            if (timed.isNotEmpty()) {
                SectionTitle("Com horário")
                timed.forEach { EventCard(it, day, agenda) }
            }
            if (tasks.isNotEmpty()) {
                SectionTitle("No seu ritmo")
                tasks.forEach { TaskCard(it, agenda) }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium, color = OlenaTheme.colors.text)
}

/** "Retomar com calma": tarefas vencidas, sem cobrança. */
@Composable
fun OverduePanel(tasks: List<StudyTask>, onMoveToToday: (StudyTask) -> Unit) {
    if (tasks.isEmpty()) return
    val colors = OlenaTheme.colors
    PaperCard(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Retomar com calma", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge, color = colors.text)
            tasks.forEach { task ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(task.title, style = MaterialTheme.typography.titleMedium, color = colors.text)
                    val due = Agenda.parseDate(task.dueDate)?.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")).orEmpty()
                    Text("Prazo: $due", style = MaterialTheme.typography.bodyMedium, color = colors.muted)
                    PaperButton(
                        "Mover para hoje ›", { onMoveToToday(task) },
                        Modifier.semantics { contentDescription = "Mover ${task.title} para hoje" }, PaperButtonStyle.Quiet,
                    )
                }
            }
        }
    }
}
