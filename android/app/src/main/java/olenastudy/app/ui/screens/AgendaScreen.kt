package olenastudy.app.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import olenastudy.app.R
import olenastudy.app.data.agenda.AgendaRepository
import olenastudy.app.data.agenda.AgendaSyncStatus
import olenastudy.app.data.agenda.TaskRepository
import olenastudy.app.data.agenda.agendaData
import olenastudy.app.data.ReadState
import olenastudy.app.data.focus.FocusMode
import olenastudy.app.domain.agenda.AgendaDates
import olenastudy.app.domain.agenda.AgendaDraft
import olenastudy.app.domain.agenda.AgendaEditing
import olenastudy.app.domain.agenda.AgendaSnapshot
import olenastudy.app.domain.agenda.AgendaSubjects
import olenastudy.app.domain.agenda.AgendaZones
import olenastudy.app.domain.agenda.Calendar
import olenastudy.app.domain.agenda.DraftKind
import olenastudy.app.domain.agenda.DraftSave
import olenastudy.app.domain.agenda.Holidays
import olenastudy.app.domain.agenda.StudyData
import olenastudy.app.domain.agenda.StudyEvent
import olenastudy.app.domain.agenda.StudyRules
import olenastudy.app.domain.agenda.StudySession
import olenastudy.app.domain.agenda.StudyTask
import olenastudy.app.focus.FocusController
import olenastudy.app.olenaApp
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.agenda.AgendaContext
import olenastudy.app.ui.agenda.AgendaForm
import olenastudy.app.ui.agenda.AgendaList
import olenastudy.app.ui.agenda.AgendaStudyPanel
import olenastudy.app.ui.agenda.AgendaToolbar
import olenastudy.app.ui.agenda.DayMarks
import olenastudy.app.ui.agenda.DayPanel
import olenastudy.app.ui.agenda.MonthGrid
import olenastudy.app.ui.agenda.MonthHeader
import olenastudy.app.ui.agenda.OverduePanel
import olenastudy.app.ui.agenda.TimeGrid
import olenastudy.app.ui.agenda.cssColor
import olenastudy.app.ui.components.PaperButton
import olenastudy.app.ui.components.PaperButtonStyle
import olenastudy.app.ui.components.PaperCard

import olenastudy.app.ui.components.ReadStateContent
import olenastudy.app.ui.components.rememberReadState

enum class AgendaView { Day, Week, Month, List }

/** A Agenda ligada aos dados: o cache do aparelho, a conta e o Foco. */
@Composable
fun AgendaScreen(repository: AgendaRepository, taskRepository: TaskRepository, focusController: FocusController? = null, onOpenFocus: () -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val account = remember(context) { context.olenaApp.agenda }
    val read = rememberReadState(remember(repository, taskRepository) { agendaData(repository, taskRepository) })
    val status by account.status.collectAsState()
    val study by account.study.collectAsState()
    val accountZone by account.zone.collectAsState()
    val focus = focusController?.state?.collectAsState()?.value
    val focusNow = (focus as? ReadState.Ready)?.value
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(account) { account.sync() }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            now = System.currentTimeMillis()
        }
    }
    val zone = AgendaZones.resolve(accountZone, ZoneId.systemDefault().id)
    // Sessões feitas neste aparelho aparecem junto das da conta, sem contar duas vezes.
    val sessions = study.sessions + focusNow?.records.orEmpty()
        .filter { record -> study.sessions.none { it.mode == record.mode && abs(it.completedAt - record.completedAtMs) < 60_000 } }
        .map { StudySession(it.completedAtMs, it.durationMinutes, it.mode) }

    ReadStateContent(read.state, read.retry, stringResource(R.string.loading_agenda)) { data ->
        val subjects = remember(data, study) { account.subjects() }
        AgendaContent(
            snapshot = AgendaSnapshot(data.events, data.tasks, subjects),
            zone = zone,
            now = now,
            status = status,
            study = study.copy(sessions = sessions),
            onChange = { transform -> scope.launch { account.change(transform) } },
            onStartStudy = { event, date ->
                when {
                    Calendar.occurrenceDuration(event, date) > 180 ->
                        "Este estudo passa de 180 minutos. Divida a reserva em sessões menores antes de iniciar o Foco."
                    focusNow != null && (
                        focusNow.stopwatch.running || focusNow.stopwatch.accumulatedMs > 0 || focusNow.pomodoro.running ||
                            focusNow.pomodoro.remainingMs < focusNow.pomodoro.durationMinutes * 60_000L
                        ) -> "Você já tem uma sessão em andamento. Encerre ou registre no Foco antes de começar outra."
                    else -> {
                        focusController?.setMode(FocusMode.Timer)
                        onOpenFocus()
                        null
                    }
                }
            },
        )
    }
}

/** Imagem estática para os testes de tela: mesmo conteúdo, sem banco nem conta. */
@Composable
fun AgendaPreview(events: List<StudyEvent>, today: LocalDate, view: AgendaView, tasks: List<StudyTask> = emptyList()) =
    AgendaContent(
        snapshot = AgendaSnapshot(events, tasks),
        zone = "America/Sao_Paulo",
        now = today.atTime(9, 0).atZone(ZoneId.of("America/Sao_Paulo")).toInstant().toEpochMilli(),
        status = AgendaSyncStatus.SignedOut,
        study = StudyData(),
        initialView = view,
    )

/** A tela do planejador do site (src/views/planner-view.tsx), na mesma ordem do celular. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AgendaContent(
    snapshot: AgendaSnapshot,
    zone: String,
    now: Long,
    status: AgendaSyncStatus,
    study: StudyData,
    initialView: AgendaView = AgendaView.Month,
    onChange: ((AgendaSnapshot) -> AgendaSnapshot) -> Unit = {},
    onStartStudy: (StudyEvent, String) -> String? = { _, _ -> null },
) {
    val colors = OlenaTheme.colors
    val zoneId = ZoneId.of(zone)
    val today = Instant.ofEpochMilli(now).atZone(zoneId).toLocalDate()
    var selected by rememberSaveable { mutableStateOf(today.toString()) }
    var viewName by rememberSaveable { mutableStateOf(initialView.name) }
    var rangeStart by rememberSaveable { mutableStateOf<String?>(null) }
    var rangeEnd by rememberSaveable { mutableStateOf<String?>(null) }
    var intervalMode by rememberSaveable { mutableStateOf(false) }
    var intervalStart by rememberSaveable { mutableStateOf<String?>(null) }
    var dayOpen by rememberSaveable { mutableStateOf(false) }
    var dayRequest by remember { mutableIntStateOf(0) }
    var notice by remember { mutableStateOf("") }
    var draft by remember { mutableStateOf<AgendaDraft?>(null) }
    var formError by remember { mutableStateOf<String?>(null) }
    val dayView = remember { BringIntoViewRequester() }
    LaunchedEffect(dayRequest) { if (dayRequest > 0) dayView.bringIntoView() }

    val view = AgendaView.valueOf(viewName)
    val date = LocalDate.parse(selected)
    val range = rangeStart?.let { start -> rangeEnd?.let { start to it } }
    val events = snapshot.events
    val tasks = snapshot.tasks

    fun setRange(value: Pair<String, String>?) {
        rangeStart = value?.first
        rangeEnd = value?.second
    }
    fun resetDate(value: LocalDate) {
        selected = value.toString()
        setRange(null)
        intervalStart = null
        intervalMode = false
        dayOpen = false
    }
    fun openDay() {
        dayOpen = true
        dayRequest++
    }
    fun chooseDate(value: String) {
        selected = value
        if (intervalMode) {
            val first = intervalStart
            if (first == null) {
                intervalStart = value
                setRange(value to value)
            } else {
                setRange(AgendaDates.orderedRange(first, value))
                intervalMode = false
                intervalStart = null
            }
        } else {
            setRange(null)
            openDay()
        }
    }
    fun open(next: AgendaDraft) {
        formError = null
        draft = next
    }
    fun create(kind: DraftKind, day: String = selected, time: String = "18:00") =
        open(AgendaDraft.new(kind, day, time, AgendaSubjects.options(snapshot.subjects).firstOrNull()?.value.orEmpty(), zone))
    fun fromGrid(edit: (AgendaSnapshot) -> DraftSave) {
        val result = edit(snapshot)
        val error = result.error
        if (error != null) {
            notice = error
        } else {
            onChange { edit(it).snapshot ?: it }
            result.day?.let { selected = it }
        }
    }

    val agenda = AgendaContext(
        today = today.toString(),
        zone = zone,
        now = now,
        events = snapshot.events,
        subjects = snapshot.subjects,
        sessions = study.sessions,
        onToggleTask = { id -> onChange { AgendaEditing.toggleTask(it, id) } },
        onToggleEvent = { id, day -> onChange { AgendaEditing.toggleEvent(it, id, day) } },
        onEditTask = { open(AgendaDraft.edit(it, zone)) },
        onEditEvent = { id, occurrence ->
            snapshot.events.firstOrNull { it.id == id }?.let { open(AgendaDraft.edit(it, occurrence, zone)) }
        },
        onStartStudy = { event, day -> onStartStudy(event, day)?.let { notice = it } },
    )

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        if (notice.isNotEmpty()) {
            Text(notice, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodyLarge, color = colors.text)
        }
        AgendaToolbar(status, view) { viewName = it.name }

        PaperCard(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                MonthHeader(date, today, ::resetDate)
                when (view) {
                    AgendaView.Month -> {
                        PaperButton(
                            if (!intervalMode) "Selecionar intervalo" else if (intervalStart == null) "Escolher início" else "Escolher fim",
                            {
                                dayOpen = false
                                intervalMode = !intervalMode
                                intervalStart = null
                            },
                            style = if (intervalMode) PaperButtonStyle.Primary else PaperButtonStyle.Quiet,
                        )
                        if (range != null) {
                            PaperButton(
                                "Limpar intervalo",
                                {
                                    setRange(null)
                                    intervalStart = null
                                    intervalMode = false
                                },
                                style = PaperButtonStyle.Quiet,
                            )
                        }
                        Text(
                            "Segure por um instante e arraste para selecionar um intervalo. Você também pode usar Selecionar intervalo.",
                            style = MaterialTheme.typography.bodyMedium, color = colors.muted,
                        )
                        val focused = study.sessions.map { StudyRules.day(it.completedAt, zoneId) }.toSet()
                        MonthGrid(
                            selectedDate = date,
                            today = today,
                            range = range,
                            marks = { day ->
                                val dayEvents = Calendar.displayOn(events, day, zone)
                                val dayTasks = tasks.filter { it.dueDate == day && !it.completed }
                                DayMarks(
                                    dayEvents.size + dayTasks.size,
                                    dayEvents.map { cssColor(AgendaSubjects.color(it.event)) } + dayTasks.map { cssColor(AgendaSubjects.color(it)) },
                                    day in focused,
                                )
                            },
                            onTap = ::chooseDate,
                            onRange = { first, last -> setRange(AgendaDates.orderedRange(first, last)) },
                            onRangeEnd = { first, last ->
                                selected = last
                                if (first == last) {
                                    setRange(null)
                                    openDay()
                                } else {
                                    setRange(AgendaDates.orderedRange(first, last))
                                    dayOpen = false
                                }
                            },
                        )
                    }
                    AgendaView.List -> AgendaList(selected, false, events, tasks, agenda, ::chooseDate)
                    else -> TimeGrid(
                        week = view == AgendaView.Week,
                        selectedDate = date,
                        events = events,
                        tasks = tasks,
                        agenda = agenda,
                        onSelect = ::chooseDate,
                        onCreate = { day, time -> create(DraftKind.Appointment, day, time) },
                        onMove = { id, from, to, time -> fromGrid { AgendaEditing.move(it, id, from, to, time, zone) } },
                        onResize = { id, day, minutes -> fromGrid { AgendaEditing.resize(it, id, day, minutes) } },
                    )
                }
            }
        }

        AgendaStudyPanel(study, range ?: (selected to selected), zoneId)

        DayPanel(
            date = date,
            holiday = Holidays.of(selected),
            events = Calendar.displayOn(events, selected, zone),
            tasks = tasks.filter { it.dueDate == selected },
            agenda = agenda,
            open = dayOpen,
            onClose = { dayOpen = false },
            onCreate = { create(it) },
            modifier = Modifier.bringIntoViewRequester(dayView),
        )

        OverduePanel(AgendaDates.overdue(snapshot.tasks, today.toString())) { task ->
            onChange { current -> current.copy(tasks = current.tasks.map { if (it.id == task.id) it.copy(dueDate = today.toString()) else it }) }
            notice = "Tarefa movida para hoje."
        }
    }

    draft?.let { current ->
        AgendaForm(
            draft = current,
            original = snapshot.events.firstOrNull { it.id == current.id },
            subjects = snapshot.subjects,
            error = formError,
            onChange = { draft = it },
            onSave = {
                val result = AgendaEditing.save(snapshot, current, zone, selected)
                if (result.error != null) {
                    formError = result.error
                } else {
                    onChange { AgendaEditing.save(it, current, zone, selected).snapshot ?: it }
                    result.day?.let {
                        selected = it
                        setRange(null)
                        openDay()
                    }
                    notice = ""
                    draft = null
                }
            },
            onDelete = {
                onChange { AgendaEditing.delete(it, current) }
                notice = "Item removido da agenda. O histórico de foco foi preservado."
                draft = null
            },
            onDismiss = { draft = null },
        )
    }
}
