package olenastudy.app.domain.agenda

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID

/** O que o formulário cria. Meta e matéria ficam no espaço de estudos junto com a Agenda. */
enum class DraftKind(val label: String) {
    Task("Tarefa"), Appointment("Compromisso"), Study("Sessão de estudo"), Subject("Matéria"), Goal("Meta de foco");

    val isEvent: Boolean get() = this == Appointment || this == Study
}

/** O formulário "Adicionar à agenda" do site (`Draft` de src/views/planner-view.tsx). */
data class AgendaDraft(
    val kind: DraftKind,
    val id: String? = null,
    val title: String = "",
    val date: String,
    val time: String = "18:00",
    val subjectId: String,
    val minutes: Int = 25,
    val recurrence: Recurrence = Recurrence.none,
    val until: String = "",
    val endDate: String,
    val endTime: String,
    val allDay: Boolean = false,
    val timeZone: String,
    val description: String = "",
    val location: String = "",
    val links: String = "",
    val guests: String = "",
    val reminders: List<Int> = listOf(0),
    val attachments: List<AgendaAttachment> = emptyList(),
    val interval: Int = 1,
    val weekdays: List<Int> = emptyList(),
    val scope: EventScope = EventScope.All,
    val occurrence: String,
    val color: String = "#facc15",
) {
    private fun endAfter(date: String, time: String, minutes: Int): DateAndTime =
        Calendar.end(StudyEvent("", "", date = date, time = time, durationMinutes = minutes))

    /** Mudar a data leva o término junto, mantendo a mesma distância. */
    fun withDate(value: String): AgendaDraft {
        val old = Agenda.parseDate(date)
        val new = Agenda.parseDate(value)
        val end = Agenda.parseDate(endDate)
        val moved = if (old != null && new != null && end != null) end.plusDays(ChronoUnit.DAYS.between(old, new)).toString() else value
        return copy(date = value, endDate = moved)
    }

    fun withTime(value: String): AgendaDraft {
        val end = endAfter(date, value, minutes)
        return copy(time = value, endDate = end.date, endTime = end.time)
    }

    fun withMinutes(value: Int): AgendaDraft {
        val end = endAfter(date, time, value)
        return copy(minutes = value, endDate = end.date, endTime = end.time)
    }

    /** Mudar o término recalcula a duração mostrada no relógio. */
    fun withEnd(date: String = endDate, time: String = endTime): AgendaDraft {
        val next = copy(endDate = date, endTime = time)
        val finish = Calendar.instant(date, time, timeZone)
        val start = Calendar.instant(this.date, this.time, timeZone)
        val total = if (finish != null && start != null) Math.round((finish - start) / 60000.0).toInt() else 0
        return if (total > 0) next.copy(minutes = total) else next
    }

    /** Trocar o tipo volta a duração ao padrão dele. */
    fun withKind(value: DraftKind): AgendaDraft = copy(kind = value, minutes = if (value == DraftKind.Goal) 300 else 25)

    fun withScope(value: EventScope, original: StudyEvent): AgendaDraft {
        val start = if (value == EventScope.All) original.date else occurrence
        return copy(scope = value, date = start, endDate = Agenda.addDays(start, Agenda.span(original).toLong()))
    }

    companion object {
        fun new(kind: DraftKind, date: String, time: String, subjectId: String, zone: String): AgendaDraft {
            val end = Calendar.end(StudyEvent("", "", date = date, time = time, durationMinutes = 25))
            return AgendaDraft(
                kind = kind, date = date, time = time, subjectId = subjectId, endDate = end.date, endTime = end.time,
                timeZone = zone, occurrence = date,
            )
        }

        fun edit(task: StudyTask, zone: String): AgendaDraft = AgendaDraft(
            kind = DraftKind.Task, id = task.id, title = task.title, date = task.dueDate, subjectId = task.subjectId,
            endDate = task.dueDate, endTime = "18:25", timeZone = zone, occurrence = task.dueDate, color = task.color ?: "#facc15",
        )

        /** Abre um compromisso convertido para o fuso de quem está editando. */
        fun edit(event: StudyEvent, occurrence: String, zone: String): AgendaDraft {
            var item = event
            val from = event.timeZone
            if (!event.allDay && !from.isNullOrEmpty() && from != zone) {
                val start = Calendar.instant(event.date, event.time, from)
                val end = Calendar.end(event)
                val finish = Calendar.instant(end.date, end.time, from)
                if (start != null && finish != null) {
                    val first = Calendar.zoned(start, zone)
                    val last = Calendar.zoned(finish, zone)
                    item = event.copy(date = first.date, time = first.time, endDate = last.date, endTime = last.time, timeZone = zone)
                }
            }
            val end = Calendar.end(item)
            return AgendaDraft(
                kind = if (item.kind == "study") DraftKind.Study else DraftKind.Appointment,
                id = item.id, title = item.title, date = item.date, time = item.time, subjectId = item.subjectId,
                minutes = Calendar.occurrenceDuration(item), recurrence = item.recurrenceFrequency, until = item.recurrenceUntil.orEmpty(),
                endDate = end.date, endTime = end.time, allDay = item.allDay, timeZone = item.timeZone ?: zone,
                description = item.description, location = item.location, links = item.links.joinToString("\n"),
                guests = item.guests.joinToString(", "), reminders = item.reminders.ifEmpty { listOf(0) }, attachments = item.attachments,
                interval = item.recurrenceInterval, weekdays = item.recurrenceDays, occurrence = occurrence,
                color = item.color ?: if (item.kind == "study") "#7c3aed" else "#facc15",
            )
        }
    }
}

/** Resultado de salvar: a Agenda nova e o dia para mostrar, ou a mensagem de erro. */
data class DraftSave(val snapshot: AgendaSnapshot? = null, val day: String? = null, val error: String? = null)

object AgendaEditing {
    /** A matéria escolhida passa a existir no espaço de estudos, se ainda não existia. */
    fun withSubject(snapshot: AgendaSnapshot, id: String): AgendaSnapshot {
        if (snapshot.subjects.any { it.id == id }) return snapshot
        val option = AgendaSubjects.options(snapshot.subjects).firstOrNull { it.value == id } ?: return snapshot
        return snapshot.copy(subjects = snapshot.subjects + WorkspaceSubject(option.value, option.label))
    }

    fun apply(snapshot: AgendaSnapshot, change: SeriesChange): AgendaSnapshot =
        snapshot.copy(events = snapshot.events.filter { it.id !in change.removeIds } + change.events)

    fun save(
        snapshot: AgendaSnapshot,
        draft: AgendaDraft,
        viewZone: String,
        selected: String,
        newId: () -> String = { UUID.randomUUID().toString() },
    ): DraftSave {
        val title = draft.title.trim()
        if (title.isEmpty()) return DraftSave(error = "Confira título, data e horário.")
        if (draft.kind == DraftKind.Subject) {
            return DraftSave(snapshot.copy(subjects = snapshot.subjects + WorkspaceSubject("subject-${newId()}", title)))
        }
        val known = snapshot.subjects.any { it.id == draft.subjectId } ||
            AgendaSubjects.options(snapshot.subjects).any { it.value == draft.subjectId }
        if (!known) return DraftSave(error = "Escolha uma matéria das ilhas.")
        val base = withSubject(snapshot, draft.subjectId)
        if (draft.kind == DraftKind.Goal) {
            if (!Agenda.isValidDate(draft.date)) return DraftSave(error = "Confira título, data e horário.")
            return DraftSave(base.copy(newGoals = listOf(StudyGoal("goal-${newId()}", draft.subjectId, title, draft.minutes, draft.date))))
        }
        if (draft.kind == DraftKind.Task) {
            if (!Agenda.isValidDate(draft.date)) return DraftSave(error = "Confira título, data e horário.")
            val existing = base.tasks.firstOrNull { it.id == draft.id }
            val task = (existing ?: StudyTask("task-${newId()}", title, draft.date))
                .copy(title = title, subjectId = draft.subjectId, dueDate = draft.date, color = draft.color)
            val tasks = if (existing == null) base.tasks + task else base.tasks.map { if (it.id == task.id) task else it }
            return DraftSave(base.copy(tasks = tasks), draft.date)
        }
        var event = StudyEvent(
            id = draft.id ?: newId(),
            title = title,
            subjectId = draft.subjectId,
            date = draft.date,
            time = draft.time,
            kind = if (draft.kind == DraftKind.Study) "study" else "appointment",
            durationMinutes = draft.minutes,
            recurrenceFrequency = draft.recurrence,
            recurrenceUntil = if (draft.recurrence == Recurrence.none) null else draft.until.ifEmpty { null },
            recurrenceInterval = draft.interval,
            recurrenceDays = draft.weekdays,
            endDate = draft.endDate,
            endTime = draft.endTime,
            allDay = draft.allDay && draft.kind == DraftKind.Appointment,
            timeZone = draft.timeZone,
            description = draft.description,
            location = draft.location,
            links = draft.links.split(Regex("\\r?\\n")).map { it.trim() }.filter { it.isNotEmpty() },
            guests = draft.guests.split(",").map { it.trim() }.filter { it.isNotEmpty() },
            reminders = draft.reminders,
            attachments = draft.attachments,
            color = draft.color,
        )
        Calendar.validate(event)?.let { return DraftSave(error = it) }
        val total = if (event.allDay) {
            (ChronoUnit.DAYS.between(LocalDate.parse(draft.date), LocalDate.parse(draft.endDate)).toInt() + 1) * 1440
        } else {
            val end = Calendar.end(event)
            val finish = Calendar.instant(end.date, end.time, draft.timeZone)
            val start = Calendar.instant(draft.date, draft.time, draft.timeZone)
            if (finish == null || start == null) return DraftSave(error = "Confira título, data e horário.")
            Math.round((finish - start) / 60000.0).toInt()
        }
        if (draft.kind == DraftKind.Study && total > 180) {
            return DraftSave(error = "Reserve estudos em sessões de até 180 minutos. Para períodos maiores, use um compromisso.")
        }
        // Aparelhos antigos leem a duração até 180; os campos de término guardam o horário completo.
        event = event.copy(calendarDurationMinutes = total, durationMinutes = total.coerceAtMost(180))
        val original = base.events.firstOrNull { it.id == draft.id }
        val change = if (original != null) Calendar.changeSeries(original, draft.occurrence, draft.scope, event, newId)
        else SeriesChange(emptyList(), listOf(event))
        val local = if (draft.allDay) draft.date else
            Calendar.instant(draft.date, draft.time, draft.timeZone)?.let { Calendar.zoned(it, viewZone).date } ?: draft.date
        val day = if (original != null && draft.scope == EventScope.All && original.date == draft.date) selected else local
        return DraftSave(apply(base, change), day)
    }

    fun delete(snapshot: AgendaSnapshot, draft: AgendaDraft): AgendaSnapshot {
        if (draft.kind == DraftKind.Task) return snapshot.copy(tasks = snapshot.tasks.filter { it.id != draft.id })
        val original = snapshot.events.firstOrNull { it.id == draft.id } ?: return snapshot
        return apply(snapshot, Calendar.changeSeries(original, draft.occurrence, draft.scope, null))
    }

    fun toggleTask(snapshot: AgendaSnapshot, id: String): AgendaSnapshot =
        snapshot.copy(tasks = snapshot.tasks.map { if (it.id == id) it.copy(completed = !it.completed) else it })

    fun toggleEvent(snapshot: AgendaSnapshot, id: String, date: String): AgendaSnapshot = snapshot.copy(
        events = snapshot.events.map {
            if (it.id != id) it
            else it.copy(completedDates = if (date in it.completedDates) it.completedDates - date else it.completedDates + date)
        },
    )

    /** Mover ou redimensionar na grade: numa série, só aquela ocorrência muda. */
    fun saveFromGrid(snapshot: AgendaSnapshot, original: StudyEvent, occurrence: String, changes: StudyEvent): DraftSave {
        val single = original.recurrenceFrequency == Recurrence.none
        val adjusted = if (single) changes else changes.copy(recurrenceFrequency = Recurrence.none, recurrenceUntil = null)
        val error = Calendar.validate(adjusted)
        if (error != null || (changes.kind == "study" && (changes.calendarDurationMinutes ?: 25) > 180)) {
            return DraftSave(error = error ?: "Reserve estudos em sessões de até 180 minutos.")
        }
        val change = Calendar.changeSeries(original, occurrence, if (single) EventScope.All else EventScope.This, adjusted)
        return DraftSave(apply(snapshot, change))
    }

    /** Arrasta um compromisso para outro dia e hora, no fuso de quem está olhando. */
    fun move(snapshot: AgendaSnapshot, id: String, from: String, to: String, time: String, viewZone: String): DraftSave {
        val original = snapshot.events.firstOrNull { it.id == id } ?: return DraftSave()
        val at = Calendar.instant(to, time, viewZone) ?: return DraftSave()
        val moved = Calendar.zoned(at, original.timeZone ?: viewZone)
        val changes = original.copy(
            date = moved.date, time = moved.time, calendarDurationMinutes = Calendar.occurrenceDuration(original, from),
            endDate = null, endTime = null,
        )
        val end = Calendar.end(changes)
        return saveFromGrid(snapshot, original, from, changes.copy(endDate = end.date, endTime = end.time)).copy(day = to)
    }

    fun resize(snapshot: AgendaSnapshot, id: String, date: String, minutes: Int): DraftSave {
        val original = snapshot.events.firstOrNull { it.id == id } ?: return DraftSave()
        val changes = original.copy(
            date = date, durationMinutes = minutes.coerceAtMost(180), calendarDurationMinutes = minutes, endDate = null, endTime = null,
        )
        val end = Calendar.end(changes)
        return saveFromGrid(snapshot, original, date, changes.copy(endDate = end.date, endTime = end.time))
    }
}
