package olenastudy.app.data.plan

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.UUID
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import olenastudy.app.OlenaApplication
import olenastudy.app.domain.agenda.StudyEvent
import olenastudy.app.domain.plan.PlanRules
import olenastudy.app.domain.plan.StudyPlan

/**
 * O plano de estudos deste aparelho, separado por conta. As sessões também entram na Agenda, que é da conta e
 * sincroniza; o desenho da trilha (etapas feitas e anexos) fica só aqui, e a tela diz isso.
 */
class PlanStore(context: Context, private val owner: String) {
    companion object { const val MAX_PLANS = 10 }
    private val app = context.applicationContext
    private val preferences = app.getSharedPreferences("helena.plan.$owner", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    var plans by mutableStateOf(read())
        private set
    private val trail = olenastudy.app.data.achievements.TrailLedger(app, owner).also { it.roads(plans) }
    private var activeId by mutableStateOf(preferences.getString("active", null))

    /** O plano que aparece no Espaço do aluno. */
    val plan: StudyPlan? get() = plans.firstOrNull { it.id == activeId } ?: plans.firstOrNull()

    private fun read(): List<StudyPlan> {
        val saved = preferences.getString("plans", null)
        val stored = if (saved != null) runCatching { json.decodeFromString(ListSerializer(StudyPlan.serializer()), saved) }.getOrNull().orEmpty()
        // Antes havia um plano só: ele vira o primeiro da lista.
        else listOfNotNull(preferences.getString("plan", null)?.let { runCatching { json.decodeFromString(StudyPlan.serializer(), it) }.getOrNull() })
        val found = stored.map(PlanRules::named)
        return found.filter { it.sessions.isNotEmpty() }
    }

    /** Guarda um plano novo ou alterado e passa a mostrá-lo. */
    fun save(value: StudyPlan) {
        plans = if (plans.any { it.id == value.id }) plans.map { if (it.id == value.id) value else it }
        else (listOf(value) + plans).take(MAX_PLANS)
        activeId = value.id
        write()
    }

    fun select(id: String) { activeId = id; write() }

    fun remove(id: String) {
        plans = plans.filterNot { it.id == id }
        activeId = plans.firstOrNull()?.id
        write()
    }

    private fun write() {
        trail.roads(plans)
        preferences.edit().putString("plans", json.encodeToString(ListSerializer(StudyPlan.serializer()), plans))
            .putString("active", activeId).remove("plan").apply()
    }

    fun newId(): String = UUID.randomUUID().toString().take(8)

    /** Troca os compromissos do plano anterior pelos do novo, sem tocar nos outros. */
    suspend fun publish(before: StudyPlan?, after: StudyPlan?) {
        val agenda = (app as? OlenaApplication)?.agenda ?: return
        val old = before?.sessions?.map { it.eventId }?.toSet().orEmpty()
        val events = after?.sessions?.map { session ->
            StudyEvent(
                id = session.eventId, title = "Estudar ${after.subject.name}: ${session.title}".take(120),
                date = session.date, time = "18:00", durationMinutes = 30, kind = "study", reminders = emptyList(),
            )
        }.orEmpty()
        val new = events.map { it.id }.toSet()
        agenda.change { snapshot ->
            snapshot.copy(events = snapshot.events.filterNot { it.id in old || it.id in new } + events)
        }
    }
}
