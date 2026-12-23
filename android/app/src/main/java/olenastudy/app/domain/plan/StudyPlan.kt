package olenastudy.app.domain.plan

import java.text.Normalizer
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlinx.serialization.Serializable

/** Matéria que o plano sabe montar. Os tópicos dependem da prova: ver [PlanTopics]. */
class PlanSubject(val id: String, val name: String,
    /** Matéria com prova (ENEM, vestibular...) e simulado no fim do plano. CNH e xadrez não têm. */
    val exam: Boolean = true)

object PlanSubjects {
    val all = listOf(
        PlanSubject("mathematics", "Matemática"), PlanSubject("english", "Inglês"), PlanSubject("portuguese", "Português"),
        PlanSubject("writing", "Redação"), PlanSubject("biology", "Biologia"), PlanSubject("chemistry", "Química"),
        PlanSubject("physics", "Física"), PlanSubject("history", "História"), PlanSubject("geography", "Geografia"),
        PlanSubject("programming", "Programação"), PlanSubject("health", "Saúde"), PlanSubject("law", "Direito"),
        PlanSubject("cnh", "CNH", exam = false), PlanSubject("chess", "Xadrez", exam = false),
    )

    private val Marks = Regex("\\p{M}+")
    private fun plain(text: String) = Normalizer.normalize(text, Normalizer.Form.NFD).replace(Marks, "").lowercase()

    /** Busca do modal: ignora acentos e maiúsculas. */
    fun search(topics: List<String>, query: String): List<String> {
        val wanted = plain(query.trim())
        return if (wanted.isEmpty()) topics else topics.filter { wanted in plain(it) }
    }

    fun of(id: String): PlanSubject = all.firstOrNull { it.id == id } ?: all.first()
}

/** As etapas de cada sessão, na ordem da trilha. */
enum class PlanStep { Practice, Reinforce, Master, Write, Exam }

@Serializable
data class PlanMaterial(val uri: String, val name: String)

@Serializable
data class PlanSession(val eventId: String, val date: String, val title: String, val done: List<String> = emptyList(),
    /** Só a última estrada do plano termina no simulado. */
    val last: Boolean = true) {
    val steps: List<PlanStep> get() = if (last) PlanStep.entries else PlanStep.entries - PlanStep.Exam
    // "Finish" é a última etapa dos planos antigos: a estrada que já estava concluída continua concluída.
    fun isDone(step: PlanStep) = step.name in done || "Finish" in done
    // Estradas antigas concluídas pela prova continuam concluídas.
    val finished get() = if (last) isDone(PlanStep.Exam) else isDone(PlanStep.Write) || isDone(PlanStep.Exam)
    val next: PlanStep? get() = if (finished) null else steps.firstOrNull { !isDone(it) }
    val progress get() = if (finished) steps.size else steps.count(::isDone)
}

@Serializable
data class StudyPlan(
    val id: String,
    val subjectId: String,
    val exam: String? = null,
    val examDate: String? = null,
    val topics: List<String>,
    val materials: List<PlanMaterial> = emptyList(),
    val sessions: List<PlanSession>,
    val misses: List<String> = emptyList(),
    val questions: List<MaterialQuestion> = emptyList(),
    val seen: List<String> = emptyList(),
    /** O texto lido do material, para cada estrada estudar um trecho. Fica só no aparelho. */
    val text: String = "",
    /** Quanto a pessoa sabe de cada tópico: ver [Level]. */
    val levels: Map<String, Int> = emptyMap(),
    /** Perguntas que a pessoa reportou: não voltam neste plano. */
    val reported: List<String> = emptyList(),
) {
    val subject get() = PlanSubjects.of(subjectId)

    /** Guarda o que errou, para o desafio cobrar de novo; acertar tira da lista. */
    fun answered(question: String, right: Boolean): StudyPlan =
        copy(misses = if (right) misses - question else (misses - question + question).takeLast(40))

    /** A primeira sessão ainda aberta; com tudo feito, a última. */
    val currentIndex get() = sessions.indexOfFirst { !it.finished }.let { if (it < 0) sessions.lastIndex else it }
    val finished get() = sessions.all { it.finished }

    fun complete(index: Int, step: PlanStep): StudyPlan = copy(
        sessions = sessions.mapIndexed { i, session ->
            if (i != index || session.isDone(step)) session else session.copy(done = session.done + step.name)
        },
    )
}

object PlanRules {
    const val MIN_SESSIONS = 1
    const val MAX_SESSIONS = 12
    const val MAX_TOPICS = 12
    const val MAX_MATERIALS = 6
    const val MAX_TOPIC_LENGTH = 40

    private fun daysLeft(today: LocalDate, examDate: LocalDate) = ChronoUnit.DAYS.between(today, examDate).toInt()

    /** Quanto dá para escolher: com pouco tempo cabem duas ou três por dia; com folga, até doze. */
    fun maxSessions(today: LocalDate, examDate: LocalDate?): Int {
        if (examDate == null) return MAX_SESSIONS
        val days = daysLeft(today, examDate)
        return when {
            days <= 1 -> 3
            days <= 3 -> 6
            days <= 7 -> 8
            days <= 14 -> 10
            else -> MAX_SESSIONS
        }
    }

    /** O que o app sugere: cresce com o prazo (30 dias pedem 6) e nunca deixa um tópico sem sessão própria. */
    fun suggestedCount(today: LocalDate, examDate: LocalDate?, topics: Int = 0): Int {
        val days = examDate?.let { daysLeft(today, it) }
        val byTime = when {
            days == null -> 4
            days <= 1 -> 2
            days <= 3 -> 3
            days <= 7 -> 4
            days <= 14 -> 5
            days <= 30 -> 6
            days <= 60 -> 8
            else -> 10
        }
        return maxOf(byTime, topics).coerceIn(MIN_SESSIONS, maxSessions(today, examDate))
    }

    /**
     * Datas das sessões. Sem prova são dias seguidos a partir de hoje. Com prova elas se espalham de hoje até a
     * véspera; se há mais sessões do que dias, algumas caem no mesmo dia.
     */
    fun dates(today: LocalDate, examDate: LocalDate?, count: Int): List<LocalDate> {
        if (examDate == null) return List(count) { today.plusDays(it.toLong()) }
        val days = ChronoUnit.DAYS.between(today, examDate).toInt().coerceAtLeast(1)
        return List(count) { today.plusDays((it * days / count).toLong()) }
    }

    /** Os tópicos se distribuem na ordem; sobrando sessão, volta ao começo como revisão. */
    /** Os tópicos que a sessão [index] de um plano com [count] sessões cobre. */
    fun sessionTopics(topics: List<String>, count: Int, index: Int): List<String> = when {
        topics.isEmpty() -> emptyList()
        count < topics.size -> topics.filterIndexed { i, _ -> i * count / topics.size == index }
        else -> listOf(topics[index % topics.size])
    }

    fun titles(topics: List<String>, count: Int, fresh: Map<String, Int> = emptyMap()): List<String> = List(count) { index ->
        val own = sessionTopics(topics, count, index).joinToString(", ")
        // Passou do conteúdo novo do tópico: o nome diz que é revisão, não um nível que não existe.
        val turn = if (count >= topics.size && topics.isNotEmpty()) index / topics.size else 0
        when {
            topics.isEmpty() -> "Do seu material ${index + 1}"
            turn > 0 && turn >= (fresh[own] ?: Int.MAX_VALUE) -> "Revisão: $own"
            count >= topics.size && index >= topics.size -> "$own: nível ${index / topics.size + 1}"
            else -> own
        }
    }

    fun dayLabel(today: LocalDate, date: LocalDate): String = when (ChronoUnit.DAYS.between(today, date).toInt()) {
        0 -> "Hoje"
        1 -> "Amanhã"
        2 -> "Depois de amanhã"
        -1 -> "Ontem"
        else -> "%02d/%02d".format(date.dayOfMonth, date.monthValue)
    }

    /** Os tópicos da matéria, do começo ao avançado, para um plano sem tópico escolhido. */
    fun defaultTopics(subjectId: String, exam: String?, count: Int): List<String> =
        PlanTopics.of(subjectId, exam).flatten().distinct().take(count.coerceIn(1, MAX_TOPICS))

    private fun materialTitles(materials: List<PlanMaterial>, count: Int): List<String> {
        val name = materials.first().name.substringBeforeLast('.').replace('_', ' ').trim().take(60).ifEmpty { "Do seu material" }
        return List(count) { if (count == 1) name else "$name (${it + 1})" }
    }

    /** Adição e subtração: cada estrada leva o nome do seu nível. */
    private fun staged(plan: StudyPlan) = Stages.titles(plan.sessions.size).let { titles ->
        plan.copy(sessions = plan.sessions.mapIndexed { index, session -> session.copy(title = "Adição e subtração: ${titles[index]}") })
    }

    /** Planos antigos guardaram "Sessão de estudo N": ganham o nome do assunto. */
    fun named(stored: StudyPlan): StudyPlan {
        val plan = stored.copy(sessions = stored.sessions.mapIndexed { index, session -> session.copy(last = index == stored.sessions.lastIndex && PlanSubjects.of(stored.subjectId).exam) })
        if (Stages.applies(plan)) return staged(plan)
        if (plan.sessions.none { it.title.startsWith("Sessão de estudo") }) return plan
        val topics = plan.topics.ifEmpty { if (plan.materials.isEmpty()) defaultTopics(plan.subjectId, plan.exam, plan.sessions.size) else emptyList() }
        val titles = if (topics.isEmpty()) materialTitles(plan.materials, plan.sessions.size) else titles(topics, plan.sessions.size)
        return plan.copy(topics = topics, sessions = plan.sessions.mapIndexed { index, session -> session.copy(title = titles[index]) })
    }

    fun build(
        id: String, subjectId: String, exam: String?, examDate: LocalDate?, topics: List<String>,
        materials: List<PlanMaterial>, count: Int, today: LocalDate, fresh: Map<String, Int> = emptyMap(),
    ): StudyPlan {
        val total = count.coerceIn(MIN_SESSIONS, maxSessions(today, examDate))
        val dates = dates(today, examDate, total)
        val chosen = topics.take(MAX_TOPICS).ifEmpty { if (materials.isEmpty()) defaultTopics(subjectId, exam, total) else emptyList() }
        val titles = if (chosen.isEmpty() && materials.isNotEmpty()) materialTitles(materials, total) else titles(chosen, total, fresh)
        val plan = StudyPlan(
            id, subjectId, exam, examDate?.toString(), chosen, materials.take(MAX_MATERIALS),
            List(total) { PlanSession("plano-$id-$it", dates[it].toString(), titles[it], last = it == total - 1 && PlanSubjects.of(subjectId).exam) },
        )
        return if (Stages.applies(plan)) staged(plan) else plan
    }
}
