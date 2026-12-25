package olenastudy.app.ui.plan

import olenastudy.app.data.practice.practiceStorage
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import java.time.LocalDate
import kotlinx.coroutines.launch
import androidx.compose.runtime.remember
import olenastudy.app.data.math.MathLocalStore
import olenastudy.app.data.notifications.NoticeNotifier
import olenastudy.app.data.plan.PlanStore
import olenastudy.app.domain.home.IslandChoice
import olenastudy.app.domain.plan.PlanRules
import olenastudy.app.domain.plan.StudyPlan
import olenastudy.app.sound.CuePlayer

/** O assistente do plano: cria um novo ou, com [editing], refaz o que está aberto. */
@Composable
fun StudyPlanHost(store: PlanStore, open: Boolean, editing: Boolean, onClose: () -> Unit, onBuilt: () -> Unit) {
    val scope = rememberCoroutineScope()
    if (!open) return
    val plan = store.plan.takeIf { editing }
    val context = androidx.compose.ui.platform.LocalContext.current
    val study = (context.applicationContext as? olenastudy.app.OlenaApplication)?.accountServices?.study
    PlanFlow(initial = plan, onClose = onClose, ask = study?.let { api -> { capability, prompt, sources -> api.ask(capability, prompt, sources) } }, aiWait = { study?.waitMillis() ?: 0L }) { draft, made, text ->
        val fresh = olenastudy.app.domain.plan.Lessons.fresh(planLessonsOf(context, draft.subject, draft.exam), draft.topics)
        val built = PlanRules.build(
            plan?.id ?: store.newId(), draft.subject, draft.exam, draft.date?.let(LocalDate::parse), draft.topics, draft.materials, draft.count, LocalDate.now(), fresh,
        )
        // Editar mantém as etapas já feitas das sessões que continuam com o mesmo assunto.
        val kept = if (plan == null) built else built.copy(sessions = built.sessions.mapIndexed { index, session ->
            val old = plan.takeIf { it.subjectId == built.subjectId }?.sessions?.getOrNull(index)
            if (old != null && old.title == session.title) session.copy(done = old.done) else session
        })
        val old = plan?.takeIf { it.subjectId == kept.subjectId }
        val saved = kept.copy(
            misses = old?.misses.orEmpty(), seen = old?.seen.orEmpty(), reported = old?.reported.orEmpty(),
            levels = draft.levels.filterKeys { it in kept.topics },
            questions = if (kept.materials.isEmpty()) emptyList() else made.ifEmpty { old?.questions.orEmpty() },
            text = if (kept.materials.isEmpty()) "" else text.ifEmpty { old?.text.orEmpty() },
        )
        store.save(saved)
        scope.launch { store.publish(plan, kept) }
        onBuilt()
    }
}

/** A trilha do plano aberto, dentro do Espaço do aluno. */
@Composable
fun PlanHome(
    store: PlanStore, name: String, player: CuePlayer, birth: Boolean, onBorn: () -> Unit, onNew: () -> Unit, onEdit: () -> Unit,
    onPractice: (IslandChoice) -> Unit, onFocus: () -> Unit, modifier: Modifier = Modifier,
) {
    val plan: StudyPlan = store.plan ?: return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val island = when (plan.subjectId) {
        "mathematics" -> IslandChoice.Mathematics(olenastudy.app.domain.math.MATH_COURSE_IDS.first())
        "english" -> IslandChoice.English(0)
        else -> null
    }
    val xpStore = remember { MathLocalStore(context.applicationContext) }
    val studyDays = remember { olenastudy.app.data.practice.StudyDays(xpStore.practiceStorage()) }
    val study = (context.applicationContext as? olenastudy.app.OlenaApplication)?.accountServices?.study
    PlanScreenContent(
        plan, player,
        PlanActions(
            complete = { session, step -> store.save(plan.complete(session, step)) },
            newPlan = onNew,
            edit = onEdit,
            attach = { uri: Uri ->
                val material = keepMaterial(context, uri)
                store.save(plan.copy(materials = (plan.materials + material).distinctBy { it.uri }.take(PlanRules.MAX_MATERIALS)))
            },
            removeMaterial = { uri -> store.save(plan.copy(materials = plan.materials.filterNot { it.uri == uri })) },
            delete = { store.remove(plan.id); scope.launch { store.publish(plan, null) } },
            ask = study?.let { api -> { capability, prompt, sources -> api.ask(capability, prompt, sources) } },
            aiWait = { study?.waitMillis() ?: 0L },
            materialText = { text -> store.plans.firstOrNull { it.id == plan.id }?.let { store.save(it.copy(text = text)) } },
            material = { questions -> store.plans.firstOrNull { it.id == plan.id }?.let { store.save(it.copy(questions = questions)) } },
            report = { text -> store.plans.firstOrNull { it.id == plan.id }?.let { if (text !in it.reported) store.save(it.copy(reported = (it.reported + text).takeLast(200))) } },
            right = { key -> store.plans.firstOrNull { it.id == plan.id }?.let { if (key !in it.seen) store.save(it.copy(seen = (it.seen + key).takeLast(600))) } },
            practice = island?.let { choice -> { onPractice(choice) } },
            focus = onFocus,
            answered = { question, right ->
                // Responder uma questão da estrada já é estudar: o fogo do dia acende.
                studyDays.mark()
                if (right) store.plans.filter { it.id != plan.id && question in it.misses }.forEach { store.save(it.answered(question, true)) }
                store.plans.firstOrNull { it.id == plan.id }?.let { store.save(it.answered(question, right)) }
            },
            earned = { receipt -> xpStore.raw(MathLocalStore.XP_LEDGER_KEY)?.contains("\"$receipt\"") == true },
            reward = { receipt, xp, step ->
                // Cada etapa paga XP uma vez só; o recibo no livro de XP da conta impede contar de novo.
                if (xp > 0 && runCatching { xpStore.recordXp(receipt, xp, System.currentTimeMillis()) }.getOrDefault(false)) {
                    NoticeNotifier.show(context, 7301, "+$xp XP", "Etapa ${stepName(step, plan.subjectId)} concluída no plano de ${plan.subject.name}.")
                }
            },
        ),
        birth = birth, onBorn = onBorn, name = name, plans = store.plans, onSelect = store::select, modifier = modifier,
    )
}
