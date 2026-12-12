package olenastudy.app.domain.agenda

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull

/** A Agenda como o app guarda: compromissos, tarefas e as matérias da conta. */
data class AgendaSnapshot(
    val events: List<StudyEvent> = emptyList(),
    val tasks: List<StudyTask> = emptyList(),
    val subjects: List<WorkspaceSubject> = emptyList(),
    /** Metas criadas agora pelo formulário. A Agenda não as mostra, então o aparelho não as guarda. */
    val newGoals: List<StudyGoal> = emptyList(),
)

/** Meta de foco (`StudyGoal` do site). */
data class StudyGoal(val id: String, val subjectId: String, val title: String, val targetMinutes: Int, val deadline: String)

/** Converte entre os modelos do app e o formato gravado pelo site no espaço de estudos. */
object AgendaJson {
    private fun JsonObject.text(key: String) = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
    private fun JsonObject.int(key: String) = (this[key] as? JsonPrimitive)?.takeIf { !it.isString }?.intOrNull
    private fun JsonObject.flag(key: String) = (this[key] as? JsonPrimitive)?.takeIf { !it.isString }?.booleanOrNull
    private fun JsonObject.texts(key: String) =
        (this[key] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.takeIf { value -> value.isString }?.content }.orEmpty()
    private fun JsonObject.ints(key: String) =
        (this[key] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.takeIf { value -> !value.isString }?.intOrNull }.orEmpty()

    private fun strings(values: List<String>) = JsonArray(values.map(::JsonPrimitive))
    private fun numbers(values: List<Int>) = JsonArray(values.map { JsonPrimitive(it) })

    fun task(item: JsonObject): StudyTask? {
        return StudyTask(
            id = item.text("id") ?: return null,
            title = item.text("title") ?: return null,
            dueDate = item.text("dueDate") ?: return null,
            completed = item.flag("completed") ?: false,
            subjectId = item.text("subjectId").orEmpty(),
            color = item.text("color"),
        )
    }

    fun json(task: StudyTask): JsonObject = JsonObject(buildMap {
        put("id", JsonPrimitive(task.id))
        put("title", JsonPrimitive(task.title))
        put("subjectId", JsonPrimitive(task.subjectId))
        put("dueDate", JsonPrimitive(task.dueDate))
        task.color?.let { put("color", JsonPrimitive(it)) }
        put("completed", JsonPrimitive(task.completed))
    })

    fun event(item: JsonObject): StudyEvent? {
        val frequency = item.text("recurrenceFrequency") ?: item.text("recurrence") ?: "none"
        return StudyEvent(
            id = item.text("id") ?: return null,
            title = item.text("title") ?: return null,
            subjectId = item.text("subjectId").orEmpty(),
            date = item.text("date") ?: return null,
            time = item.text("time") ?: return null,
            durationMinutes = item.int("durationMinutes") ?: 30,
            recurrenceFrequency = Recurrence.entries.firstOrNull { it.name == frequency } ?: Recurrence.none,
            recurrenceInterval = item.int("recurrenceInterval") ?: 1,
            recurrenceDays = item.ints("recurrenceDays"),
            recurrenceUntil = item.text("recurrenceUntil")?.ifEmpty { null },
            excludedDates = item.texts("excludedDates"),
            endDate = item.text("endDate")?.ifEmpty { null },
            description = item.text("description").orEmpty(),
            kind = item.text("kind") ?: "appointment",
            reminders = item.ints("reminders"),
            color = item.text("color"),
            calendarDurationMinutes = item.int("calendarDurationMinutes"),
            endTime = item.text("endTime")?.ifEmpty { null },
            allDay = item.flag("allDay") ?: false,
            timeZone = item.text("timeZone")?.ifEmpty { null },
            location = item.text("location").orEmpty(),
            links = item.texts("links"),
            guests = item.texts("guests"),
            attachments = (item["attachments"] as? JsonArray)?.mapNotNull { row ->
                val asset = row as? JsonObject ?: return@mapNotNull null
                AgendaAttachment(
                    asset.text("id") ?: return@mapNotNull null,
                    asset.text("name").orEmpty(),
                    asset.text("mime").orEmpty(),
                    asset.text("data").orEmpty(),
                )
            }.orEmpty(),
            completedDates = item.texts("completedDates"),
        )
    }

    /** Só grava o que o validador do site aceita: campo opcional vazio fica de fora, nunca vira `null`. */
    fun json(event: StudyEvent): JsonObject = JsonObject(buildMap {
        put("id", JsonPrimitive(event.id))
        put("title", JsonPrimitive(event.title))
        put("subjectId", JsonPrimitive(event.subjectId))
        put("date", JsonPrimitive(event.date))
        put("time", JsonPrimitive(event.time))
        put("kind", JsonPrimitive(if (event.kind == "study") "study" else "appointment"))
        put("durationMinutes", JsonPrimitive(event.durationMinutes.coerceIn(1, 180)))
        event.calendarDurationMinutes?.let { put("calendarDurationMinutes", JsonPrimitive(it.coerceIn(1, 600000))) }
        put("recurrence", JsonPrimitive(if (event.recurrenceFrequency == Recurrence.weekly) "weekly" else "none"))
        put("recurrenceFrequency", JsonPrimitive(event.recurrenceFrequency.name))
        put("recurrenceUntil", JsonPrimitive(event.recurrenceUntil.orEmpty()))
        put("recurrenceInterval", JsonPrimitive(event.recurrenceInterval.coerceIn(1, 365)))
        put("recurrenceDays", numbers(event.recurrenceDays))
        if (event.excludedDates.isNotEmpty()) put("excludedDates", strings(event.excludedDates))
        event.endDate?.let { put("endDate", JsonPrimitive(it)) }
        event.endTime?.let { put("endTime", JsonPrimitive(it)) }
        put("allDay", JsonPrimitive(event.allDay))
        event.timeZone?.let { put("timeZone", JsonPrimitive(it)) }
        put("description", JsonPrimitive(event.description))
        put("location", JsonPrimitive(event.location))
        put("links", strings(event.links))
        put("guests", strings(event.guests))
        put("reminders", numbers(event.reminders.take(5)))
        put("attachments", JsonArray(event.attachments.map {
            JsonObject(mapOf("id" to JsonPrimitive(it.id), "name" to JsonPrimitive(it.name), "mime" to JsonPrimitive(it.mime), "data" to JsonPrimitive(it.data)))
        }))
        event.color?.let { put("color", JsonPrimitive(it)) }
        if (event.completedDates.isNotEmpty()) put("completedDates", strings(event.completedDates))
    })

    private fun rows(root: JsonObject, key: String) = (root[key] as? JsonArray)?.filterIsInstance<JsonObject>().orEmpty()

    fun snapshot(root: JsonObject): AgendaSnapshot = AgendaSnapshot(
        events = rows(root, "events").mapNotNull(::event),
        tasks = rows(root, "tasks").mapNotNull(::task),
        subjects = rows(root, "subjects").mapNotNull { WorkspaceSubject(it.text("id") ?: return@mapNotNull null, it.text("name").orEmpty()) },
    )

    /** O espaço de estudos como objeto, ou nulo quando o texto não tem as listas da Agenda (não mexer no que não se entende). */
    fun workspace(text: String): JsonObject? = try {
        (Json.parseToJsonElement(text) as? JsonObject)?.takeIf { it["events"] is JsonArray && it["tasks"] is JsonArray && it["subjects"] is JsonArray }
    } catch (_: SerializationException) {
        null
    }
}

/**
 * Uma mudança feita na Agenda. O app envia mudanças, nunca a cópia inteira: cada uma é aplicada em cima do que a conta
 * tem agora, então um aparelho atrasado não apaga nem desfaz o que foi feito em outro.
 */
sealed interface AgendaOp {
    val list: String
    val id: String

    /** Item novo. */
    data class Put(override val list: String, val item: JsonObject) : AgendaOp {
        override val id: String get() = (item["id"] as? JsonPrimitive)?.content.orEmpty()
    }

    /** Só os campos que mudaram. Item já excluído em outro aparelho continua excluído. */
    data class Patch(override val list: String, override val id: String, val set: JsonObject, val unset: List<String> = emptyList()) : AgendaOp

    data class Remove(override val list: String, override val id: String) : AgendaOp

    /** Marca ou desmarca um dia em `completedDates` ou `excludedDates`, sem trocar a lista inteira. */
    data class Date(override val id: String, val field: String, val date: String, val present: Boolean) : AgendaOp {
        override val list: String get() = EVENTS
    }

    companion object {
        const val EVENTS = "events"
        const val TASKS = "tasks"
        const val SUBJECTS = "subjects"
        const val GOALS = "goals"
    }
}

object AgendaOps {
    private val dateFields = listOf("completedDates", "excludedDates")

    fun apply(root: JsonObject, ops: List<AgendaOp>): JsonObject {
        val lists = mutableMapOf<String, MutableList<JsonElement>>()
        fun list(name: String) = lists.getOrPut(name) { (root[name] as? JsonArray)?.toMutableList() ?: mutableListOf() }
        fun idOf(element: JsonElement) = ((element as? JsonObject)?.get("id") as? JsonPrimitive)?.content
        for (op in ops) {
            val rows = list(op.list)
            val at = rows.indexOfFirst { idOf(it) == op.id }
            val current = rows.getOrNull(at) as? JsonObject
            when (op) {
                is AgendaOp.Put ->
                    if (current == null) rows += op.item
                    // Matéria que já existe fica como a pessoa deixou.
                    else if (op.list != AgendaOp.SUBJECTS) rows[at] = JsonObject(current + op.item)
                is AgendaOp.Patch -> if (current != null) rows[at] = JsonObject((current + op.set) - op.unset.toSet())
                is AgendaOp.Remove -> if (at >= 0) rows.removeAt(at)
                is AgendaOp.Date -> if (current != null) {
                    val dates = (current[op.field] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.content }.orEmpty()
                    val next = if (op.present) (dates + op.date).distinct() else dates - op.date
                    rows[at] = JsonObject(current + (op.field to JsonArray(next.map(::JsonPrimitive))))
                }
            }
        }
        return JsonObject(root + lists.mapValues { JsonArray(it.value) })
    }

    private fun diff(list: String, before: JsonObject, after: JsonObject): List<AgendaOp> {
        val id = (before["id"] as JsonPrimitive).content
        val set = after.filter { (key, value) -> key !in dateFields && before[key] != value }
        val unset = before.keys.filter { it !in after.keys && it !in dateFields }
        val dates = dateFields.flatMap { field ->
            val old = (before[field] as? JsonArray)?.map { (it as JsonPrimitive).content }.orEmpty()
            val new = (after[field] as? JsonArray)?.map { (it as JsonPrimitive).content }.orEmpty()
            (new - old.toSet()).map { AgendaOp.Date(id, field, it, true) } + (old - new.toSet()).map { AgendaOp.Date(id, field, it, false) }
        }
        val patch = if (set.isEmpty() && unset.isEmpty()) emptyList() else listOf(AgendaOp.Patch(list, id, JsonObject(set), unset))
        return patch + dates
    }

    /** As mudanças que levam [before] a [after]. */
    fun between(before: AgendaSnapshot, after: AgendaSnapshot): List<AgendaOp> {
        val ops = mutableListOf<AgendaOp>()
        val subjects = before.subjects.map { it.id }.toSet()
        after.subjects.filter { it.id !in subjects }.forEach {
            ops += AgendaOp.Put(AgendaOp.SUBJECTS, JsonObject(mapOf("id" to JsonPrimitive(it.id), "name" to JsonPrimitive(it.name), "color" to JsonPrimitive("#7c3aed"))))
        }
        fun <T> compare(list: String, old: List<T>, new: List<T>, id: (T) -> String, encode: (T) -> JsonObject) {
            val previous = old.associateBy(id)
            val remaining = new.map(id).toSet()
            old.filter { id(it) !in remaining }.forEach { ops += AgendaOp.Remove(list, id(it)) }
            new.forEach { item ->
                val was = previous[id(item)]
                if (was == null) ops += AgendaOp.Put(list, encode(item))
                else if (was != item) ops += diff(list, encode(was), encode(item))
            }
        }
        after.newGoals.filter { it !in before.newGoals }.forEach {
            ops += AgendaOp.Put(AgendaOp.GOALS, JsonObject(mapOf(
                "id" to JsonPrimitive(it.id), "subjectId" to JsonPrimitive(it.subjectId), "title" to JsonPrimitive(it.title),
                "targetMinutes" to JsonPrimitive(it.targetMinutes), "deadline" to JsonPrimitive(it.deadline), "completed" to JsonPrimitive(false),
            )))
        }
        compare(AgendaOp.TASKS, before.tasks, after.tasks, StudyTask::id, AgendaJson::json)
        compare(AgendaOp.EVENTS, before.events, after.events, StudyEvent::id, AgendaJson::json)
        return ops
    }

    fun encode(op: AgendaOp): JsonObject = JsonObject(
        mapOf("list" to JsonPrimitive(op.list), "id" to JsonPrimitive(op.id)) + when (op) {
            is AgendaOp.Put -> mapOf("op" to JsonPrimitive("put"), "item" to op.item)
            is AgendaOp.Patch -> mapOf("op" to JsonPrimitive("patch"), "set" to op.set, "unset" to JsonArray(op.unset.map(::JsonPrimitive)))
            is AgendaOp.Remove -> mapOf("op" to JsonPrimitive("remove"))
            is AgendaOp.Date -> mapOf("op" to JsonPrimitive("date"), "field" to JsonPrimitive(op.field), "date" to JsonPrimitive(op.date), "present" to JsonPrimitive(op.present))
        },
    )

    fun decode(item: JsonObject): AgendaOp? {
        fun text(key: String) = (item[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
        val list = text("list") ?: return null
        val id = text("id") ?: return null
        return when (text("op")) {
            "put" -> AgendaOp.Put(list, item["item"] as? JsonObject ?: return null)
            "patch" -> AgendaOp.Patch(list, id, item["set"] as? JsonObject ?: return null, (item["unset"] as? JsonArray)?.map { (it as JsonPrimitive).content }.orEmpty())
            "remove" -> AgendaOp.Remove(list, id)
            "date" -> AgendaOp.Date(id, text("field") ?: return null, text("date") ?: return null, (item["present"] as? JsonPrimitive)?.booleanOrNull ?: return null)
            else -> null
        }
    }
}
